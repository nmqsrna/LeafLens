//date: 09_12_2026
//one staff account read from firestore users/{uid}

package com.leaflens.app.ui.manager;

import androidx.annotation.NonNull;

import com.google.firebase.firestore.DocumentSnapshot;

public class StaffMember {

    public final String uid;
    public final String name;
    public final String phone;
    public final boolean mustChangePassword;   //true = still using temp password

    public StaffMember(String uid, String name, String phone, boolean mustChangePassword){
        this.uid = uid;
        this.name = name;
        this.phone = phone;
        this.mustChangePassword = mustChangePassword;
    }

    //build from a firestore document (missing fields > safe defaults)
    public static StaffMember fromDoc(@NonNull DocumentSnapshot doc){
        String name = doc.getString("name");
        String phone = doc.getString("phoneNumber");
        Boolean mustChange = doc.getBoolean("mustChangePassword");

        return new StaffMember(
                doc.getId(),
                name != null ? name : "",
                phone != null ? phone : "",
                Boolean.TRUE.equals(mustChange));
    }
}