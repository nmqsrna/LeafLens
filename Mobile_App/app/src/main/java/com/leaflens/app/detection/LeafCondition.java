package com.leaflens.app.detection;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.leaflens.app.R;

public enum LeafCondition {

    BACTERIAL_SPOT("Bacterial_Spot", R.string.class_bacterial_spot, true),
    CERCOSPORA_LEAF_SPOT("Cercospora_Leaf_Spot", R.string.class_cercospora_leaf_spot, true),
    CURL_VIRUS("Curl_Virus", R.string.class_curl_virus, true),
    HEALTHY_LEAF("Healthy_Leaf", R.string.class_healthy_leaf, false),
    POWDERY_MILDEW("Powdery_Mildew", R.string.class_powdery_mildew, true);

    public final String key; // ex: "Curl_Virus" (model / API)
    @StringRes public final int nameRes; // ex: "Leaf curl virus" / "Virus keriting daun"
    public final boolean isDisease; // false only for Healthy_Leaf

    LeafCondition(String key, @StringRes int nameRes, boolean isDisease){
        this.key = key;
        this.nameRes = nameRes;
        this.isDisease = isDisease;
    }

    //finds a class from its key > ex: "Curl_Virus" -> CURL_VIRUS. Returns null if unknown.
    @Nullable
    public static LeafCondition fromKey(String key){
        for (LeafCondition c : values()) {
            if(c.key.equals(key)) return c;
        }
        return null;
    }
}
