package com.leaflens.app.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;

import androidx.annotation.StringRes;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.leaflens.app.R;

import java.net.ContentHandler;
import java.security.PrivateKey;

public class IntroDialogs {

    //separate from the session, so these choice are kept after logout
    private static final String PREF_NAME = "leaflens_settings";
    private static final String KEY_SKIP_CAMERA = "skip_camera_intro";
    private static final String KEY_SKIP_GALLERY = "skip_gallery_intro";

    private IntroDialogs(){}

    //before open camera
    public static void  showCameraIntro(Context context, Runnable onContinue){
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

    //show both intro again > for future option in settings
    public static void resetAll(Context context){
        prefs(context).edit()
                .remove(KEY_SKIP_CAMERA)
                .remove(KEY_SKIP_GALLERY)
                .apply();
    }

    //---
    private static void show(Context context, String skipKey,
                             @StringRes int title, @StringRes int message,
                             @StringRes int positionButton, Runnable onContinue){

        SharedPreferences prefs = prefs(context);

        //user chose don't show this again > go straight ahead
        if(prefs.getBoolean(skipKey, false)){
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
                .setPositiveButton(positionButton, (dialog, which) ->  {
                    if(checkBox.isChecked()) {
                        prefs.edit().putBoolean(skipKey, true).apply();
                    }
                    onContinue.run();
                })
                .show();
        }

        private static SharedPreferences prefs(Context context){
            return context.getApplicationContext()
                    .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        }
}
