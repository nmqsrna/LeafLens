package com.leaflens.app.detection;


import android.graphics.Bitmap;

/**
 * Anything that can look at a leaf image and return a Prediction.
 * Implemented by SampleClassifier now, and by a Flask API classifier later.
 *
 * Always called on a BACKGROUND thread (it may be slow, e.g. a network call).
 */

public interface LeafClassifier {

    Prediction classify(Bitmap image) throws Exception;
}
