//date: 09_12_2026
//one saved result read from firestore detections/{id}

package com.leaflens.app.ui.history;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.Date;

public class HistoryItem {

    public final String id;            //same as photo file name
    public final String diseaseKey;    //e.g. "Curl_Virus"
    public final double confidence;    //0.80 - 1.0
    public final String row;           //e.g. "B3"
    @Nullable public final Date createdAt;
    public final boolean pending;      //saved offline, not uploaded yet

    public HistoryItem(String id, String diseaseKey, double confidence, String row,
                       @Nullable Date createdAt, boolean pending){
        this.id = id;
        this.diseaseKey = diseaseKey;
        this.confidence = confidence;
        this.row = row;
        this.createdAt = createdAt;
        this.pending = pending;
    }

    public static HistoryItem fromDoc(@NonNull DocumentSnapshot doc){
        //estimate = show phone time until the server time arrives (offline saves)
        Timestamp ts = doc.getTimestamp("dateTime", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
        Double conf = doc.getDouble("confidence");
        String disease = doc.getString("conditionId");
        String row = doc.getString("rowId");

        return new HistoryItem(
                doc.getId(),
                disease != null ? disease : "",
                conf != null ? conf : 0,
                row != null ? row : "-",
                ts != null ? ts.toDate() : null,
                doc.getMetadata().hasPendingWrites());
    }
}