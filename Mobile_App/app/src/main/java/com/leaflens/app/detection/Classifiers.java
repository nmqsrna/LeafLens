package com.leaflens.app.detection;

/**
 * The ONE place that decides which classifier the app uses.
 * To use the real model later, change only the marked line.
 */
public final class Classifiers {

    private static LeafClassifier instance;

    private Classifiers() { }

    public static synchronized LeafClassifier get() {
        if (instance == null) {
            instance = new SampleClassifier();   // <- later: new FlaskApiClassifier(...)
        }
        return instance;
    }
}