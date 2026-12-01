package com.leaflens.app.detection;

import android.graphics.Bitmap;

import java.util.Random;

/**
 * SAMPLE predictions for the prototype (before the real model is connected).
 * Results are marked isSample = true, so the app labels them "Sample result"
 * and never presents them as real AI output.
 */
public class SampleClassifier implements LeafClassifier {

    private static final long FAKE_DELAY_MS = 600;   // pretend network + model time
    private static final int CHANGE_EVERY = 6;       // keep the same class for ~6 results

    private final Random random = new Random();
    private LeafClass current = LeafClass.HEALTHY_LEAF;
    private int count = 0;

    @Override
    public synchronized Prediction classify(Bitmap image) throws Exception {
        Thread.sleep(FAKE_DELAY_MS);

        // Switch to another class now and then, so the demo looks natural
        count++;
        if (count > CHANGE_EVERY) {
            LeafClass[] all = LeafClass.values();
            current = all[random.nextInt(all.length)];
            count = 0;
        }

        // About 1 in 5 results is uncertain -> the app shows "Cannot identify"
        float confidence;
        if (random.nextFloat() < 0.2f) {
            confidence = 0.40f + random.nextFloat() * 0.35f;   // 40% to 75%
        } else {
            confidence = 0.82f + random.nextFloat() * 0.16f;   // 82% to 98%
        }

        return new Prediction(current, confidence, true);
    }
}