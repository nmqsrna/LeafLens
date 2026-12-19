//date: 11_12_2026
//after a photo is picked: check type > "checking..." > result screen, or a clear message (used by home + detect)

package com.leaflens.app.ui.detect;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.leaflens.app.R;
import com.leaflens.app.detection.GalleryAnalyzer;
import com.leaflens.app.detection.Prediction;

import java.util.concurrent.atomic.AtomicBoolean;

public final class GalleryFlow {

    //analysis longer than 10 seconds = cannot analyse (FR-007)
    private static final long TIME_LIMIT_MS = 10_000;

    private GalleryFlow(){}

    //chooseAnother = open the photo picker again
    public static void check(Context context, Uri uri, Runnable chooseAnother){

        //only jpg or png photos are accepted (FR-006)
        if(!isJpgOrPng(context, uri)){
            new MaterialAlertDialogBuilder(context)
                    .setMessage(R.string.gallery_wrong_type)
                    .setNegativeButton(R.string.btn_cancel, null)
                    .setPositiveButton(R.string.btn_choose_another, (d, w) -> chooseAnother.run())
                    .show();
            return;
        }

        AlertDialog progress = new MaterialAlertDialogBuilder(context)
                .setMessage(R.string.gallery_checking)
                .setCancelable(false)
                .show();

        //only the first answer counts: the result, an error, or the time limit
        AtomicBoolean answered = new AtomicBoolean(false);
        Handler handler = new Handler(Looper.getMainLooper());

        //time limit reached before the model answered
        Runnable timeLimit = () -> {
            if(!answered.compareAndSet(false, true)) return;
            if(!close(context, progress)) return;
            showCannotAnalyse(context, uri, chooseAnother);
        };
        handler.postDelayed(timeLimit, TIME_LIMIT_MS);

        GalleryAnalyzer.analyze(context, uri, new GalleryAnalyzer.Callback() {
            @Override
            public void onIdentified(Prediction prediction, String photoPath){
                if(!firstAnswer(answered, handler, timeLimit)) return;
                if(!close(context, progress)) return;
                //same result screen as the live camera
                Intent intent = new Intent(context, ScanResultActivity.class);
                intent.putExtra(ScanResultActivity.EXTRA_CLASS_KEY, prediction.leafCondition.name());
                intent.putExtra(ScanResultActivity.EXTRA_CONFIDENCE, prediction.confidencePercent() / 100f);
                intent.putExtra(ScanResultActivity.EXTRA_IMAGE_PATH, photoPath);
                context.startActivity(intent);
            }

            @Override
            public void onCannotIdentify(){
                if(!firstAnswer(answered, handler, timeLimit)) return;
                if(!close(context, progress)) return;
                //below 80% or not a leaf: cannot be saved (same rule as live camera)
                new MaterialAlertDialogBuilder(context)
                        .setTitle(R.string.gallery_cannot_identify_title)
                        .setMessage(R.string.gallery_cannot_identify_message)
                        .setNegativeButton(R.string.btn_cancel, null)
                        .setPositiveButton(R.string.btn_choose_another, (d, w) -> chooseAnother.run())
                        .show();
            }

            @Override
            public void onNoConnection(){
                //the model failed on this photo
                if(!firstAnswer(answered, handler, timeLimit)) return;
                if(!close(context, progress)) return;
                showCannotAnalyse(context, uri, chooseAnother);
            }

            @Override
            public void onCannotRead(){
                if(!firstAnswer(answered, handler, timeLimit)) return;
                if(!close(context, progress)) return;
                Toast.makeText(context, R.string.gallery_error_read, Toast.LENGTH_LONG).show();
            }
        });
    }

    //"cannot analyse" with try again (same photo) or cancel (FR-007)
    private static void showCannotAnalyse(Context context, Uri uri, Runnable chooseAnother){
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.status_no_connection)
                .setMessage(R.string.gallery_cannot_analyse_message)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_try_again, (d, w) -> check(context, uri, chooseAnother))
                .show();
    }

    //true only for the first answer, also stops the time limit
    private static boolean firstAnswer(AtomicBoolean answered, Handler handler, Runnable timeLimit){
        if(!answered.compareAndSet(false, true)) return false;   //time limit already shown, ignore late result
        handler.removeCallbacks(timeLimit);
        return true;
    }

    //android gives the real file type of the picked photo (image/jpeg, image/png, image/webp, image/heic...)
    private static boolean isJpgOrPng(Context context, Uri uri){
        String type = context.getContentResolver().getType(uri);
        return "image/jpeg".equals(type) || "image/png".equals(type);
    }

    //hide "checking..." (false if the screen was already closed)
    private static boolean close(Context context, AlertDialog progress){
        if(context instanceof Activity && (((Activity) context).isFinishing() || ((Activity) context).isDestroyed())){
            return false;
        }
        if(progress.isShowing()) progress.dismiss();
        return true;
    }
}