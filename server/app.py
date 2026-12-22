@app.route("/staff", methods=["POST"])
@require_manager
def create_staff():
    """UC-005: register a Chilli Grower with name, phone number and temporary password
    updated 22_12_2026: a phone number of a deleted (inactive) grower brings back the same account,
    so the old detection records stay with that person"""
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

    old_uid = None   # uid of a deleted grower to bring back
    if existing_login is not None:
        # login exists: only allowed if it belongs to a deleted grower (left over login)
        doc = db.collection("users").document(existing_login.uid).get()
        data = doc.to_dict() if doc.exists else None
        if data and data.get("role") == ROLE_GROWER and data.get("isActive") is False:
            old_uid = existing_login.uid
        else:
            return fail("phone_taken", 409)   # active staff or the manager
    else:
        # no login: look for a deleted grower profile with this phone number
        for doc in db.collection("users").where("phoneNumber", "==", phone).stream():
            data = doc.to_dict() or {}
            if data.get("role") == ROLE_GROWER and data.get("isActive") is False:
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