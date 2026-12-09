//date: 09_12_2026
//leaf photos are kept on this phone only: files/scans/<detectionId>.jpg
//(not uploaded anywhere; firestore keeps only the result record)

package com.leaflens.app.utils;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public final class ScanStorage {

    private static final String FOLDER = "scans";

    private ScanStorage(){}

    //where the photo of a detection lives
    public static File photoFile(Context context, String detectionId){
        File dir = new File(context.getFilesDir(), FOLDER);
        if(!dir.exists()) dir.mkdirs();
        return new File(dir, detectionId + ".jpg");
    }

    //copy the captured photo into the scans folder (true = ok)
    public static boolean savePhoto(Context context, String detectionId, String sourcePath){
        if(sourcePath == null) return false;
        File source = new File(sourcePath);
        if(!source.exists()) return false;

        try(InputStream in = new FileInputStream(source);
            OutputStream out = new FileOutputStream(photoFile(context, detectionId))){
            byte[] buffer = new byte[8192];
            int read;
            while((read = in.read(buffer)) != -1){
                out.write(buffer, 0, read);
            }
            return true;
        }catch(Exception e){
            return false;
        }
    }

    //remove the photo (when a record is deleted or saving failed)
    public static void deletePhoto(Context context, String detectionId){
        File file = photoFile(context, detectionId);
        if(file.exists()) file.delete();
    }
}