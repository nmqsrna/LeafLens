//date: 07_12_2026
//updated: Room session -> Firebase session (with role)
//updated 19_12_2026: role values follow the SDD data dictionary (grower / manager)

package com.leaflens.app.utils;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class SessionManager {

    //role values: must match "role" in firestore users collection
    public static final String ROLE_GROWER = "grower";
    public static final String ROLE_MANAGER = "manager";

    private static final String PREF_NAME = "leaflens_session";
    private static final String KEY_UID = "uid";
    private static final String KEY_ROLE = "role";
    private static final String KEY_NAME = "name";

    private final SharedPreferences prefs;

    public SessionManager(Context context){
        prefs = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    //called after success login AND role check
    //saves firebase uid, role and name
    public void createSession(String uid, String role, String name){
        prefs.edit()
                .putString(KEY_UID, uid)
                .putString(KEY_ROLE, role)
                .putString(KEY_NAME, name)
                .apply();
    }

    //true if firebase has a signed in user AND it matches the saved session
    //(firebase handles the session token, no need for our own 7 days expiry)
    public boolean isLoggedIn(){
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String savedUid = prefs.getString(KEY_UID, null);
        return user != null
                && savedUid != null
                && savedUid.equals(user.getUid())
                && getRole() != null;
    }

    //return firebase uid, or null if nobody is logged in
    @Nullable
    public String getUid(){
        return prefs.getString(KEY_UID, null);
    }

    //return "grower" or "manager", or null if nobody is logged in
    @Nullable
    public String getRole(){
        return prefs.getString(KEY_ROLE, null);
    }

    //return user's name (for home greeting)
    public String getName(){
        return prefs.getString(KEY_NAME, "");
    }

    //quick check to open the right home after app start
    public boolean isManager(){
        return ROLE_MANAGER.equals(getRole());
    }

    //end session (logout button): sign out of firebase AND clear saved data
    public void logout(){
        FirebaseAuth.getInstance().signOut();
        prefs.edit().clear().apply();
    }
}