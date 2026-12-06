package com.leaflens.app.detection;

import android.graphics.Bitmap;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * REAL predictions: sends the leaf image to the Flask server (POST /predict)
 * and reads the trained MobileNetV2 model's answer.
 *
 * Runs on a background thread (called from the camera analysis thread).
 */
public class FlaskApiClassifier implements LeafClassifier {

    private static final MediaType JPEG = MediaType.get("image/jpeg");
    private static final int JPEG_QUALITY = 90;

    // Short timeouts: if the server can't be reached, fail quickly and try the next frame
    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build();

    @Override
    public Prediction classify(Bitmap image) throws Exception {
        // 1. Turn the 224 x 224 image into JPEG bytes (small, quick to send)
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        image.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out);
        byte[] jpegBytes = out.toByteArray();

        // 2. Build the request: form field "image", same as curl -F "image=@..."
        RequestBody body = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("image", "leaf.jpg", RequestBody.create(jpegBytes, JPEG))
                .build();

        Request request = new Request.Builder()
                .url(ServerConfig.PREDICT_URL)
                .post(body)
                .build();

        // 3. Send it and wait for the answer
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IOException("Server error: " + response.code());
            }

            // 4. Read the JSON reply, e.g.
            //    {"status":"Predicted","class_name":"Curl_Virus","score":0.93}
            //    {"status":"Cannot identify","class_name":null,"score":0.58}
            JSONObject json = new JSONObject(response.body().string());
            float score = (float) json.getDouble("score");

            LeafClass leafClass = null;
            if (!json.isNull("class_name")) {
                leafClass = LeafClass.fromKey(json.getString("class_name"));
            }

            // isSample = false -> this is a REAL model result
            return new Prediction(leafClass, score, false);
        }
    }
}