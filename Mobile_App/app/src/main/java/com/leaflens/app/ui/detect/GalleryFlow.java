//date: 09_12_2026
//after a photo is picked: "checking..." > result screen, or a clear message (used by home + detect)

package com.leaflens.app.ui.detect;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.leaflens.app.R;
import com.leaflens.app.detection.GalleryAnalyzer;
import com.leaflens.app.detection.Prediction;

public final class GalleryFlow {

    private GalleryFlow(){}

    //chooseAnother = open the photo picker again
    public static void check(Context context, Uri uri, Runnable chooseAnother){
        AlertDialog progress = new MaterialAlertDialogBuilder(context)
                .setMessage(R.string.gallery_checking)
                .setCancelable(false)
                .show();

        GalleryAnalyzer.analyze(context, uri, new GalleryAnalyzer.Callback() {
            @Override
            public void onIdentified(Prediction prediction, String photoPath){
                if(!close(context, progress)) return;
                //same result screen as the live camera
                Intent intent = new Intent(context, ScanResultActivity.class);
                intent.putExtra(ScanResultActivity.EXTRA_CLASS_KEY, prediction.leafClass.name());
                intent.putExtra(ScanResultActivity.EXTRA_CONFIDENCE, prediction.confidencePercent() / 100f);
                intent.putExtra(ScanResultActivity.EXTRA_IMAGE_PATH, photoPath);
                context.startActivity(intent);
            }

            @Override
            public void onCannotIdentify(){
                if(!close(context, progress)) return;
                //below 80%: cannot be saved (same rule as live camera)
                new MaterialAlertDialogBuilder(context)
                        .setTitle(R.string.gallery_cannot_identify_title)
                        .setMessage(R.string.gallery_cannot_identify_message)
                        .setNegativeButton(R.string.btn_cancel, null)
                        .setPositiveButton(R.string.btn_choose_another, (d, w) -> chooseAnother.run())
                        .show();
            }

            @Override
            public void onNoConnection(){
                if(!close(context, progress)) return;
                new MaterialAlertDialogBuilder(context)
                        .setTitle(R.string.status_no_connection)
                        .setMessage(R.string.status_no_connection_hint)
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
            }

            @Override
            public void onCannotRead(){
                if(!close(context, progress)) return;
                Toast.makeText(context, R.string.gallery_error_read, Toast.LENGTH_LONG).show();
            }
        });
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