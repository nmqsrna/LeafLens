package com.leaflens.app.detection;

import android.content.Context;
import android.util.Log;

/**
 * The ONE place that creates the classifier the app uses.
 * LeafLens runs the trained MobileNetV2 model on the phone (TensorFlow Lite),
 * so detection works without an internet connection.
 */
public final class Classifiers {

    private static LeafClassifier instance;

    private Classifiers() {
    }

    public static synchronized LeafClassifier get(Context context) {
        if (instance == null) {
            try {
                instance = new TfLiteClassifier(context);   // real MobileNetV2 on the phone (TFLite)
            } catch (Exception e) {
                //model file could not be loaded: every analysis fails,
                //so the Detect screen shows "Cannot analyse" (FR-007)
                Log.e("Classifiers", "Could not load the TFLite model", e);
                return image -> {
                    throw new Exception("TFLite model not loaded");
                };
            }
        }
        return instance;
    }
}