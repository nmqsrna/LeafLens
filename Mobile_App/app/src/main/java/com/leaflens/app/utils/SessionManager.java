//date: 24_11_2026

package com.leaflens.app.utils;

import android.content.Context;
import android.content.SharedPreferences;

public class SessionManager {
    private static final String PREF_NAME = "leaflens_session";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_LONG_TIME = "login_time";

    //session exp after 7days : user must login again
    private static final long SESSION_DURATION_MS = 7L * 24 * 60 * 60 * 1000;

    private static final int NO_USER = -1;

    private final SharedPreferences prefs;

    public SessionManager(Context context){
        prefs = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);

    }

    //called after success login
    //saves who login in and when
    public void createSession(int userId){
        prefs.edit()
                .putInt(KEY_USER_ID, userId)
                .putLong(KEY_LONG_TIME, System.currentTimeMillis())
                .apply();
    }

    //true if user logged in AND session has not exp
    public boolean isLoggedIn(){
        int userId = prefs.getInt(KEY_USER_ID, NO_USER);
        long loginTime = prefs.getLong(KEY_LONG_TIME, 0);

        if (userId == NO_USER){
            return false;
        }

        boolean expired = System.currentTimeMillis() - loginTime > SESSION_DURATION_MS;
        if(expired){
            logout(); //clear the old session
            return false;
        }
        return true;
    }

    //return logged in user's id or -1 if nobody is logged in
    public int getUserId(){
        return prefs.getInt(KEY_USER_ID,NO_USER);
    }

    //end session (logout button / session expired)
    public void logout(){
        prefs.edit().clear().apply();
    }
}
