package com.leaflens.app.detection;

/**
 * The ONE place that decides which classifier the app uses.
 * To switch between the real model and sample results, change only the marked line.
 */
public final class Classifiers {

    private static LeafClassifier instance;

    private Classifiers() {
    }

    public static synchronized LeafClassifier get() {
        if (instance == null) {
            instance = new FlaskApiClassifier();      // real MobileNetV2 via Flask
            // instance = new SampleClassifier();     // sample results (no server needed)
        }
        return instance;
    }
}