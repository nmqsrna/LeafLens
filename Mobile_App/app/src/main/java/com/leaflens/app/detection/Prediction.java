package com.leaflens.app.detection;

import androidx.annotation.Nullable;

public class Prediction {

    public static final float CONFIDENCE_THRESHOLD = 0.80f;

    @Nullable public final LeafClass leafClass;
    public final float confidence;
    public final boolean isSample;

    public Prediction(@Nullable LeafClass leafClass, float confidence, boolean isSample){
        this.leafClass = leafClass;
        this.confidence = confidence;
        this.isSample = isSample;
    }

    //true id model is confident enuff to show the class name
    public boolean isIdentified(){
        return leafClass != null && confidence >= CONFIDENCE_THRESHOLD;
    }

    //confidence as a whole percentage > ex: 0.914 --> 91
    public int confidencePercent(){
        return Math.round(confidence * 100);
    }
}
