//date: 09_12_2026
//checks one photo from the gallery with the same model as the live camera
//(runs in background, answers on main thread)

package com.leaflens.app.detection;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class GalleryAnalyzer {

    private static final int MODEL_INPUT_SIZE = 224;   //same as live camera
    private static final int MAX_DECODE_SIZE = 1024;   //don't load huge photos into memory
    private static final int PHOTO_MAX_SIZE = 720;     //saved photo size (same as live camera)

    public interface Callback {
        void onIdentified(Prediction prediction, String photoPath);   //clear result: open result screen
        void onCannotIdentify();                                      //below 80%: cannot be saved
        void onNoConnection();                                        //server not reachable
        void onCannotRead();                                          //photo could not be opened
    }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private GalleryAnalyzer(){}

    public static void analyze(Context context, Uri uri, Callback cb){
        Context app = context.getApplicationContext();

        EXECUTOR.execute(() -> {
            //1. open the photo (upright, not too big)
            Bitmap photo;
            try{
                photo = decodeUpright(app, uri);
            }catch(Exception e){
                photo = null;
            }
            if(photo == null){
                MAIN.post(cb::onCannotRead);
                return;
            }

            //2. same preparation as training: whole photo resized to 224 x 224
            Bitmap input = Bitmap.createScaledBitmap(photo, MODEL_INPUT_SIZE, MODEL_INPUT_SIZE, true);

            //3. ask the model
            Prediction prediction;
            try{
                prediction = Classifiers.get(app).classify(input);
            }catch(Exception e){
                MAIN.post(cb::onNoConnection);
                return;
            }

            if(prediction == null || !prediction.isIdentified() || prediction.leafCondition == null){
                MAIN.post(cb::onCannotIdentify);
                return;
            }

            //4. keep a smaller copy for the result screen (saved for real only if user taps Save)
            String path = savePhoto(app, shrink(photo));
            if(path == null){
                MAIN.post(cb::onCannotRead);
                return;
            }
            MAIN.post(() -> cb.onIdentified(prediction, path));
        });
    }

    //--------helpers--------

    //decode with a small sample size, then rotate using the photo's EXIF orientation
    private static Bitmap decodeUpright(Context context, Uri uri) throws Exception {
        //a. read size only
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try(InputStream in = context.getContentResolver().openInputStream(uri)){
            BitmapFactory.decodeStream(in, null, bounds);
        }

        //b. decode at a reasonable size
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while(Math.max(bounds.outWidth, bounds.outHeight) / (options.inSampleSize * 2) >= MAX_DECODE_SIZE){
            options.inSampleSize *= 2;
        }
        Bitmap bitmap;
        try(InputStream in = context.getContentResolver().openInputStream(uri)){
            bitmap = BitmapFactory.decodeStream(in, null, options);
        }
        if(bitmap == null) return null;

        //c. turn upright (phone photos are often stored sideways)
        int degrees = 0;
        try(InputStream in = context.getContentResolver().openInputStream(uri)){
            int orientation = new ExifInterface(in).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            if(orientation == ExifInterface.ORIENTATION_ROTATE_90) degrees = 90;
            else if(orientation == ExifInterface.ORIENTATION_ROTATE_180) degrees = 180;
            else if(orientation == ExifInterface.ORIENTATION_ROTATE_270) degrees = 270;
        }catch(Exception ignored){ }

        if(degrees == 0) return bitmap;
        Matrix matrix = new Matrix();
        matrix.postRotate(degrees);
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
    }

    //longest side at most PHOTO_MAX_SIZE, keeps the shape
    private static Bitmap shrink(Bitmap photo){
        int longest = Math.max(photo.getWidth(), photo.getHeight());
        if(longest <= PHOTO_MAX_SIZE) return photo;
        float scale = PHOTO_MAX_SIZE / (float) longest;
        return Bitmap.createScaledBitmap(photo,
                Math.round(photo.getWidth() * scale), Math.round(photo.getHeight() * scale), true);
    }

    //temporary file for the result screen
    private static String savePhoto(Context context, Bitmap photo){
        File file = new File(context.getCacheDir(), "capture.jpg");
        try(FileOutputStream out = new FileOutputStream(file)){
            photo.compress(Bitmap.CompressFormat.JPEG, 90, out);
            return file.getAbsolutePath();
        }catch(Exception e){
            return null;
        }
    }
}