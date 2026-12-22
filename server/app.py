"""
LeafLens staff management API (UC-005).
Lets a logged in Farm Manager create, edit, reset and delete Chilli Grower accounts
with the Firebase Admin SDK. Field names follow the SDD data dictionary (Table 3.2).

Leaf detection is NOT done here: the MobileNetV2 model runs on the phone (TensorFlow Lite).
updated 19_12_2026: prediction removed, role grower/manager, phoneNumber, isActive
"""
import os
import re
from functools import wraps

import firebase_admin
from firebase_admin import auth as fb_auth
from firebase_admin import credentials, firestore
from flask import Flask, g, jsonify, request

# ---------------------------------------------------------------
# 1. Firebase admin (the key file is secret: never put it in github)
#    - online (Render): uploaded as a Secret File, found at /etc/secrets/
#    - on the laptop: serviceAccountKey.json next to this file
# ---------------------------------------------------------------
LOCAL_KEY = os.path.join(os.path.dirname(os.path.abspath(__file__)), "serviceAccountKey.json")
RENDER_KEY = "/etc/secrets/serviceAccountKey.json"
KEY_PATH = RENDER_KEY if os.path.exists(RENDER_KEY) else LOCAL_KEY
firebase_admin.initialize_app(credentials.Certificate(KEY_PATH))
db = firestore.client()
print("Firebase admin ready")

# role values: must match SessionManager in the app and the "role" field in firestore
ROLE_MANAGER = "manager"
ROLE_GROWER = "grower"

# ---------------------------------------------------------------
# 2. The web server
# ---------------------------------------------------------------
app = Flask(__name__)
app.config["MAX_CONTENT_LENGTH"] = 16 * 1024   # staff requests are tiny JSON (max 16 KB)


@app.get("/health")
def health():
    """Quick check that the server is running (open it in a browser)."""
    return jsonify({"status": "ok", "service": "LeafLens staff API"})


# ---------------------------------------------------------------
# 3. Staff accounts (UC-005): only a Farm Manager may call these
# ---------------------------------------------------------------
PHONE_RE = re.compile(r"^01\d{8,9}$")
STRONG_PW_RE = re.compile(r"^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9]).{8,}$")


def require_manager(f):
    """only a logged in Farm Manager can call the wrapped endpoint"""
    @wraps(f)
    def wrapper(*args, **kwargs):
        # 1. app must send: Authorization: Bearer <firebase id token>
        header = request.headers.get("Authorization", "")
        if not header.startswith("Bearer "):
            return fail("no_token", 401)
        token = header[len("Bearer "):].strip()

        # 2. google checks the token is real, not expired, not revoked
        try:
            decoded = fb_auth.verify_id_token(token, check_revoked=True)
        except Exception:
            return fail("invalid_token", 401)

        # 3. firestore: role must be manager
        #    (isActive only exists in grower documents, see the data dictionary)
        uid = decoded["uid"]
        doc = db.collection("users").document(uid).get()
        data = doc.to_dict() if doc.exists else {}
        if data.get("role") != ROLE_MANAGER:
            return fail("not_manager", 403)

        g.manager_uid = uid   # who is making the change
        return f(*args, **kwargs)
    return wrapper


def fail(code, http_status):
    """same error shape for every staff endpoint"""
    return jsonify({"status": "error", "code": code}), http_status


def normalize_phone(raw):
    """'012-345 6789' or '+60123456789' > '0123456789'; invalid > None (same rule as the app)"""
    digits = re.sub(r"\D", "", raw or "")
    if digits.startswith("60"):
        digits = "0" + digits[2:]
    return digits if PHONE_RE.match(digits) else None


def phone_to_email(phone):
    """0123456789 > 60123456789@leaflens.app (hidden login email)"""
    return "60" + phone[1:] + "@leaflens.app"


def get_active_grower(uid):
    """firestore profile of an active Chilli Grower account, or None"""
    doc = db.collection("users").document(uid).get()
    data = doc.to_dict() if doc.exists else None
    if not data or data.get("role") != ROLE_GROWER or data.get("isActive") is not True:
        return None
    return data


@app.route("/staff/ping", methods=["GET"])
@require_manager
def staff_ping():
    """test only: proves the manager check works"""
    return jsonify({"status": "ok", "manager_uid": g.manager_uid})


@app.route("/staff", methods=["POST"])
@require_manager
def create_staff():
    """UC-005: register a Chilli Grower with name, phone number and temporary password
    updated 22_12_2026: phone number of a deleted (inactive) grower
    - same name   > bring back the same account (old detection records stay with that person)
    - other name  > new account (old person stays inactive with their own records)"""
    body = request.get_json(silent=True) or {}
    name = (body.get("name") or "").strip()
    phone = normalize_phone(body.get("phoneNumber"))
    password = body.get("password") or ""

    # blank or invalid fields (data dictionary: name 2 to 50 characters)
    if len(name) < 2 or len(name) > 50:
        return fail("invalid_name", 400)
    if phone is None:
        return fail("invalid_phone", 400)
    if not STRONG_PW_RE.match(password):
        return fail("weak_password", 400)

    email = phone_to_email(phone)

    # 1. is this phone number already used?
    try:
        existing_login = fb_auth.get_user_by_email(email)
    except fb_auth.UserNotFoundError:
        existing_login = None
    except Exception:
        return fail("server_error", 500)

    old_uid = None   # uid of a deleted grower to bring back (same person)
    if existing_login is not None:
        # login exists: only allowed if it belongs to a deleted grower (left over login)
        doc = db.collection("users").document(existing_login.uid).get()
        data = doc.to_dict() if doc.exists else None
        if not (data and data.get("role") == ROLE_GROWER and data.get("isActive") is False):
            return fail("phone_taken", 409)   # active staff or the manager
        if same_name(data.get("name"), name):
            old_uid = existing_login.uid       # same person: bring back
        else:
            try:
                fb_auth.delete_user(existing_login.uid)   # other person: free the number
            except Exception:
                return fail("server_error", 500)
    else:
        # no login: look for a deleted grower with this phone number AND the same name
        for doc in db.collection("users").where("phoneNumber", "==", phone).stream():
            data = doc.to_dict() or {}
            if (data.get("role") == ROLE_GROWER and data.get("isActive") is False
                    and same_name(data.get("name"), name)):
                old_uid = doc.id
                break

    # 2a. bring back the deleted grower (same uid, so old records stay with them)
    if old_uid is not None:
        try:
            if existing_login is not None:
                fb_auth.update_user(old_uid, password=password, display_name=name, disabled=False)
            else:
                fb_auth.create_user(uid=old_uid, email=email, password=password, display_name=name)

            db.collection("users").document(old_uid).update({
                "name": name,
                "phoneNumber": phone,
                "mustChangePassword": True,   # must set own password at first login
                "isActive": True,
            })
        except Exception:
            return fail("server_error", 500)
        return jsonify({"status": "ok", "uid": old_uid, "restored": True}), 201

    # 2b. new grower: create the login (firebase auth)
    try:
        user = fb_auth.create_user(email=email, password=password, display_name=name)
    except fb_auth.EmailAlreadyExistsError:
        return fail("phone_taken", 409)   # registered at the same moment by another request
    except Exception:
        return fail("server_error", 500)

    # 3. create the profile (firestore users collection, Table 3.2); undo the login if this fails
    try:
        db.collection("users").document(user.uid).set({
            "name": name,
            "phoneNumber": phone,
            "role": ROLE_GROWER,
            "mustChangePassword": True,   # must set own password at first login
            "isActive": True,
        })
    except Exception:
        fb_auth.delete_user(user.uid)
        return fail("server_error", 500)

    return jsonify({"status": "ok", "uid": user.uid}), 201


def same_name(a, b):
    """same person check: names equal, ignoring capital letters and extra spaces"""
    def clean(s):
        return " ".join((s or "").split()).lower()
    return clean(a) == clean(b)


@app.route("/staff/<uid>", methods=["PUT"])
@require_manager
def update_staff(uid):
    """UC-005: change name and/or phone number of a Chilli Grower account"""
    current = get_active_grower(uid)
    if current is None:
        return fail("not_found", 404)

    body = request.get_json(silent=True) or {}
    name = (body.get("name") or "").strip()
    phone = normalize_phone(body.get("phoneNumber"))

    if len(name) < 2 or len(name) > 50:
        return fail("invalid_name", 400)
    if phone is None:
        return fail("invalid_phone", 400)

    # phone changed > change login email too (grower logs in with the new number)
    auth_changes = {"display_name": name}
    if phone != current.get("phoneNumber"):
        auth_changes["email"] = phone_to_email(phone)

    try:
        fb_auth.update_user(uid, **auth_changes)
    except fb_auth.EmailAlreadyExistsError:
        return fail("phone_taken", 409)
    except Exception:
        return fail("server_error", 500)

    db.collection("users").document(uid).update({"name": name, "phoneNumber": phone})
    return jsonify({"status": "ok"})


@app.route("/staff/<uid>/reset-password", methods=["POST"])
@require_manager
def reset_staff_password(uid):
    """UC-005: give a Chilli Grower account a new temporary password"""
    if get_active_grower(uid) is None:
        return fail("not_found", 404)

    body = request.get_json(silent=True) or {}
    password = body.get("password") or ""
    if not STRONG_PW_RE.match(password):
        return fail("weak_password", 400)

    try:
        fb_auth.update_user(uid, password=password)
        fb_auth.revoke_refresh_tokens(uid)   # log out the grower's phone
    except Exception:
        return fail("server_error", 500)

    # the grower must set their own password again at next login
    db.collection("users").document(uid).update({"mustChangePassword": True})
    return jsonify({"status": "ok"})


@app.route("/staff/<uid>", methods=["DELETE"])
@require_manager
def delete_staff(uid):
    """UC-005: delete a Chilli Grower account (login removed, records kept for UC-004)"""
    if get_active_grower(uid) is None:
        return fail("not_found", 404)

    # 1. remove the login: the grower can no longer log in
    try:
        fb_auth.delete_user(uid)
    except fb_auth.UserNotFoundError:
        pass   # login already gone, still hide the profile below
    except Exception:
        return fail("server_error", 500)

    # 2. soft delete the profile: hidden from the staff list, detection records stay
    db.collection("users").document(uid).update({"isActive": False})
    return jsonify({"status": "ok"})


# ---------------------------------------------------------------
# 4. Start the server
#    - online (Render): started by gunicorn, see the start command "gunicorn app:app"
#    - on the laptop: python app.py
# ---------------------------------------------------------------
if __name__ == "__main__":
    app.run(host="0.0.0.0", port=5000, debug=False)