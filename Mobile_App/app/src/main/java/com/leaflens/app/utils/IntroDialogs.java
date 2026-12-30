package com.leaflens.app.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;

import androidx.annotation.StringRes;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.leaflens.app.R;

public class IntroDialogs {

    //separate from the session, so these choices are kept after logout
    private static final String PREF_NAME = "leaflens_settings";
    private static final String KEY_SKIP_CAMERA = "skip_camera_intro";
    private static final String KEY_SKIP_GALLERY = "skip_gallery_intro";

    private IntroDialogs(){}

    //before open camera
    public static void showCameraIntro(Context context, Runnable onContinue){
        show(context, KEY_SKIP_CAMERA,
                R.string.dialog_camera_title,
                R.string.dialog_camera_message,
                R.string.btn_continue,
                onContinue);
    }

    //before open gallery
    public static void showGalleryIntro(Context context, Runnable onContinue){
        show(context, KEY_SKIP_GALLERY,
                R.string.dialog_gallery_title,
                R.string.dialog_gallery_message,
                R.string.btn_choose_photo,
                onContinue);
    }

    //show both intro again for this user > for future option in settings
    public static void resetAll(Context context){
        prefs(context).edit()
                .remove(userKey(context, KEY_SKIP_CAMERA))
                .remove(userKey(context, KEY_SKIP_GALLERY))
                .apply();
    }

    //---
    private static void show(Context context, String skipKey,
                             @StringRes int title, @StringRes int message,
                             @StringRes int positiveButton, Runnable onContinue){

        SharedPreferences prefs = prefs(context);
        String key = userKey(context, skipKey);

        //this user chose don't show again > go straight ahead
        if(prefs.getBoolean(key, false)){
            onContinue.run();
            return;
        }

        View checkboxView = LayoutInflater.from(context)
                .inflate(R.layout.dialog_dont_show_again, null);
        CheckBox checkBox = checkboxView.findViewById(R.id.checkDontShowAgain);

        new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setMessage(message)
                .setView(checkboxView)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(positiveButton, (dialog, which) -> {
                    if(checkBox.isChecked()){
                        prefs.edit().putBoolean(key, true).apply();
                    }
                    onContinue.run();
                })
                .show();
    }

    //one saved choice per user, e.g. skip_camera_intro_<uid>
    private static String userKey(Context context, String key){
        return key + "_" + new SessionManager(context).getUid();
    }

    private static SharedPreferences prefs(Context context){
        return context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }
}