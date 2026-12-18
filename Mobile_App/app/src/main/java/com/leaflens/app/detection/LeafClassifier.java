package com.leaflens.app.detection;


import android.graphics.Bitmap;

/**
 * Anything that can look at a leaf image and return a Prediction.
 * Implemented by TfLiteClassifier, which runs the MobileNetV2 model on the phone.
 *
 * Always called on a BACKGROUND thread, so the screen does not freeze.
 */

public interface LeafClassifier {

    Prediction classify(Bitmap image) throws Exception;
}