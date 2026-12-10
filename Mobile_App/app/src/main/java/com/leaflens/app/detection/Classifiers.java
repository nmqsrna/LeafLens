package com.leaflens.app.detection;

import android.content.Context;
import android.util.Log;

/**
 * The ONE place that decides which classifier the app uses.
 * To switch between the phone model, the Flask server and sample results,
 * change only the marked line.
 */
public final class Classifiers {

    private static LeafClassifier instance;

    private Classifiers() {
    }

    public static synchronized LeafClassifier get(Context context) {
        if (instance == null) {
            //instance = new FlaskApiClassifier();                    // real MobileNetV2 via Flask (laptop)
             instance = createOnDevice(context);                  // real MobileNetV2 on the phone (TFLite)
            // instance = new SampleClassifier();                   // sample results (no model needed)
        }
        return instance;
    }

    // phone model; if it cannot load, fall back to the Flask server
    private static LeafClassifier createOnDevice(Context context) {
        try {
            return new TfLiteClassifier(context);
        } catch (Exception e) {
            Log.e("Classifiers", "Could not load the TFLite model, using Flask instead", e);
            return new FlaskApiClassifier();
        }
    }
}