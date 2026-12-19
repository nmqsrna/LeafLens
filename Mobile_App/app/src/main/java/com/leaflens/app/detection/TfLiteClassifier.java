//date: 10_12_2026
//REAL predictions ON THE PHONE: runs the trained MobileNetV2 (tensorflow lite / LiteRT)
//same preparation as training: 224 x 224 RGB, pixels scaled to -1..1 (mobilenet_v2 preprocess_input)
//verified in colab: 100% same predictions as the original keras model on 1,028 test images

package com.leaflens.app.detection;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;

import org.tensorflow.lite.Interpreter;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public class TfLiteClassifier implements LeafClassifier {

    //model file inside app/src/main/assets
    private static final String MODEL_FILE = "leaflens_model_fp32.tflite";
    private static final int INPUT_SIZE = 224;

    //same class order as training (prediction_rule.json)
    private static final String[] CLASS_KEYS = {
            "Bacterial_Spot", "Cercospora_Leaf_Spot", "Curl_Virus", "Healthy_Leaf", "Powdery_Mildew"};

    private final Interpreter interpreter;
    private final ByteBuffer input;                                   //1 x 224 x 224 x 3 floats
    private final float[][] output = new float[1][CLASS_KEYS.length]; //1 x 5 scores
    private final int[] pixels = new int[INPUT_SIZE * INPUT_SIZE];

    public TfLiteClassifier(Context context) throws Exception {
        //load the model once (8.5 MB) from assets
        ByteBuffer model = loadModel(context.getApplicationContext());

        Interpreter.Options options = new Interpreter.Options();
        options.setNumThreads(2);   //use 2 cpu cores, fast enough for 2 frames per second
        interpreter = new Interpreter(model, options);

        input = ByteBuffer.allocateDirect(4 * INPUT_SIZE * INPUT_SIZE * 3);
        input.order(ByteOrder.nativeOrder());
    }

    //synchronized: camera and gallery may ask at the same time, the interpreter does one at a time
    @Override
    public synchronized Prediction classify(Bitmap image) throws Exception {

        //no leaf colour in the picture = skip the model, app keeps showing scanning
        if (!looksLikeLeaf(image)) {
            return new Prediction(null, 0f, false);
        }

        //1. make sure the image is 224 x 224 (camera and gallery already send 224)
        Bitmap bitmap = (image.getWidth() == INPUT_SIZE && image.getHeight() == INPUT_SIZE)
                ? image
                : Bitmap.createScaledBitmap(image, INPUT_SIZE, INPUT_SIZE, true);

        //2. pixels > floats in -1..1 (same as preprocess_input: value / 127.5 - 1)
        bitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE);
        input.rewind();
        for(int p : pixels){
            input.putFloat(((p >> 16) & 0xFF) / 127.5f - 1f);   //red
            input.putFloat(((p >> 8) & 0xFF) / 127.5f - 1f);    //green
            input.putFloat((p & 0xFF) / 127.5f - 1f);           //blue
        }
        input.rewind();

        //3. run the model: 5 scores (softmax, add up to 1)
        interpreter.run(input, output);
        float[] scores = output[0];

        //4. best class and its score
        int best = 0;
        for(int i = 1; i < scores.length; i++){
            if(scores[i] > scores[best]) best = i;
        }
        float score = scores[best];

        //5. same rule as the flask server: class only when score >= 0.80
        LeafCondition leafCondition = (score >= Prediction.CONFIDENCE_THRESHOLD)
                ? LeafCondition.fromKey(CLASS_KEYS[best])
                : null;

        //isSample = false > real model result
        return new Prediction(leafCondition, score, false);
    }

    //read the whole .tflite file into memory
    private static ByteBuffer loadModel(Context context) throws Exception {
        try(InputStream in = context.getAssets().open(MODEL_FILE);
            ByteArrayOutputStream out = new ByteArrayOutputStream()){
            byte[] buffer = new byte[16 * 1024];
            int read;
            while((read = in.read(buffer)) != -1){
                out.write(buffer, 0, read);
            }
            byte[] bytes = out.toByteArray();
            ByteBuffer model = ByteBuffer.allocateDirect(bytes.length);
            model.order(ByteOrder.nativeOrder());
            model.put(bytes);
            model.rewind();
            return model;
        }
    }

    //quick colour check: at least 25% of the picture must be leaf colour (yellow-green to green)
    //no leaf = returns confidence 0, so the detect screen shows "scanning" (not "cannot identify")
    private boolean looksLikeLeaf(Bitmap bitmap) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int[] pixels = new int[width * height];
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height);

        float[] hsv = new float[3];
        int leafPixels = 0;
        int checked = 0;

        //check every 4th pixel to stay fast
        for (int i = 0; i < pixels.length; i += 4) {
            Color.colorToHSV(pixels[i], hsv);
            checked++;

            //hue 45-165 = yellow-green to green (brown, beige, orange, grey, white and black are skipped)
            if (hsv[0] >= 45f && hsv[0] <= 165f && hsv[1] >= 0.25f && hsv[2] >= 0.20f) {
                leafPixels++;
            }
        }
        return checked > 0 && (leafPixels / (float) checked) >= 0.25f;
    }
}