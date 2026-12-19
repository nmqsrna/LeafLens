//date: 09_12_2026
//disease info for each model class (EN/BM text lives in strings.xml)

package com.leaflens.app.detection;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.leaflens.app.R;

public enum ConditionInformation {

    //key = class name from the model / flask server
    BACTERIAL_SPOT("Bacterial_Spot", R.string.class_bacterial_spot, false,
            R.string.info_bacterial_spot_desc, R.string.info_bacterial_spot_symptoms,
            R.string.info_bacterial_spot_causes, R.string.info_bacterial_spot_treatment,
            R.string.info_bacterial_spot_prevention),

    CERCOSPORA_LEAF_SPOT("Cercospora_Leaf_Spot", R.string.class_cercospora_leaf_spot, false,
            R.string.info_cercospora_desc, R.string.info_cercospora_symptoms,
            R.string.info_cercospora_causes, R.string.info_cercospora_treatment,
            R.string.info_cercospora_prevention),

    CURL_VIRUS("Curl_Virus", R.string.class_curl_virus, false,
            R.string.info_curl_virus_desc, R.string.info_curl_virus_symptoms,
            R.string.info_curl_virus_causes, R.string.info_curl_virus_treatment,
            R.string.info_curl_virus_prevention),

    HEALTHY_LEAF("Healthy_Leaf", R.string.class_healthy_leaf, true,
            R.string.info_healthy_desc, R.string.info_healthy_symptoms,
            R.string.info_healthy_causes, R.string.info_healthy_treatment,
            R.string.info_healthy_prevention),

    POWDERY_MILDEW("Powdery_Mildew", R.string.class_powdery_mildew, false,
            R.string.info_powdery_mildew_desc, R.string.info_powdery_mildew_symptoms,
            R.string.info_powdery_mildew_causes, R.string.info_powdery_mildew_treatment,
            R.string.info_powdery_mildew_prevention);

    public final String key;
    @StringRes public final int nameRes;
    public final boolean healthy;
    @StringRes public final int descRes, symptomsRes, causesRes, treatmentRes, preventionRes;

    ConditionInformation(String key, int nameRes, boolean healthy,
                         int descRes, int symptomsRes, int causesRes, int treatmentRes, int preventionRes){
        this.key = key;
        this.nameRes = nameRes;
        this.healthy = healthy;
        this.descRes = descRes;
        this.symptomsRes = symptomsRes;
        this.causesRes = causesRes;
        this.treatmentRes = treatmentRes;
        this.preventionRes = preventionRes;
    }

    //"Curl_Virus", "CURL_VIRUS" or "curlvirus" > CURL_VIRUS (null if unknown)
    @Nullable
    public static ConditionInformation fromKey(String key){
        if(key == null) return null;
        String wanted = key.replace("_", "").toLowerCase(java.util.Locale.ROOT);
        for(ConditionInformation info : values()){
            if(info.key.replace("_", "").toLowerCase(java.util.Locale.ROOT).equals(wanted)) return info;
        }
        return null;
    }
}