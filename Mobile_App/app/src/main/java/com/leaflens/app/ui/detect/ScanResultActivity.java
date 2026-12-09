//date: 09_12_2026
//updated: save > photo on this phone + record in firestore with farm row (UC-03)

package com.leaflens.app.ui.detect;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.leaflens.app.R;
import com.leaflens.app.detection.LeafInfo;
import com.leaflens.app.utils.ScanStorage;
import com.leaflens.app.utils.SessionManager;

import java.util.HashMap;
import java.util.Map;

public class ScanResultActivity extends AppCompatActivity {

    //sent from detect screen
    public static final String EXTRA_CLASS_KEY = "extra_class_key";     //e.g. "Curl_Virus"
    public static final String EXTRA_CONFIDENCE = "extra_confidence";   //0.0 to 1.0
    public static final String EXTRA_IMAGE_PATH = "extra_image_path";   //captured frame (jpg)

    //farm rows: block letter + row number (e.g. "B3"), must match firestore rules
    private static final String[] BLOCKS = {"A", "B", "C", "D", "E", "F", "G", "H", "I", "J"};
    private static final int MAX_ROW = 30;

    //remember last row used
    private static final String PREFS = "leaflens_prefs";
    private static final String KEY_LAST_BLOCK = "last_block";
    private static final String KEY_LAST_ROW = "last_row";

    //no reply from firestore after this > probably offline, it will sync later
    private static final long OFFLINE_WAIT_MS = 3000;

    private LeafInfo info;
    private float confidence;
    private String imagePath;

    private TextInputLayout tilBlock, tilRowNo;
    private MaterialAutoCompleteTextView actvBlock, actvRowNo;
    private Button btnSave, btnScanAgain;

    private boolean saveDone = false;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);

        //1. read what the detect screen sent
        info = LeafInfo.fromKey(getIntent().getStringExtra(EXTRA_CLASS_KEY));
        confidence = getIntent().getFloatExtra(EXTRA_CONFIDENCE, 0f);
        imagePath = getIntent().getStringExtra(EXTRA_IMAGE_PATH);
        if(info == null){
            finish();   //unknown class: nothing to show
            return;
        }

        //2. show the screen
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_scan_result);
        applyWindowInsets();

        btnSave = findViewById(R.id.btnResultSave);
        btnScanAgain = findViewById(R.id.btnResultScanAgain);

        showPhoto();
        showPrediction();
        showDiseaseInfo();
        setupRowPicker();

        findViewById(R.id.btnResultBack).setOnClickListener(v -> finish());
        btnScanAgain.setOnClickListener(v -> finish());   //back to live camera
        btnSave.setOnClickListener(v -> attemptSave());
    }

    @Override
    protected void onDestroy(){
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
    }

    //--------show--------

    private void applyWindowInsets(){
        View root = findViewById(R.id.main);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    private void showPhoto(){
        if(imagePath == null) return;
        Bitmap bitmap = BitmapFactory.decodeFile(imagePath);
        if(bitmap != null){
            ((ImageView) findViewById(R.id.ivResultPhoto)).setImageBitmap(bitmap);
        }
    }

    private void showPrediction(){
        //tag: green "healthy" or red "disease"
        TextView tvTag = findViewById(R.id.tvResultTag);
        int textColor = ContextCompat.getColor(this, info.healthy ? R.color.sv_green : R.color.sv_red);
        int bgColor = ContextCompat.getColor(this, info.healthy ? R.color.sv_green_soft : R.color.sv_red_soft);
        tvTag.setText(info.healthy ? R.string.tag_healthy : R.string.tag_disease);
        tvTag.setTextColor(textColor);
        ViewCompat.setBackgroundTintList(tvTag, ColorStateList.valueOf(bgColor));

        ((TextView) findViewById(R.id.tvResultName)).setText(info.nameRes);

        //confidence: 0.96 > "Confidence: 96%" + bar
        int percent = Math.round(confidence * 100);
        ((TextView) findViewById(R.id.tvResultConfidence))
                .setText(getString(R.string.result_confidence, percent));
        LinearProgressIndicator bar = findViewById(R.id.progressResultConfidence);
        bar.setProgressCompat(percent, false);
        bar.setIndicatorColor(textColor);
    }

    private void showDiseaseInfo(){
        ((TextView) findViewById(R.id.tvInfoDescription)).setText(info.descRes);
        ((TextView) findViewById(R.id.tvInfoSymptoms)).setText(info.symptomsRes);
        ((TextView) findViewById(R.id.tvInfoCauses)).setText(info.causesRes);
        ((TextView) findViewById(R.id.tvInfoTreatment)).setText(info.treatmentRes);
        ((TextView) findViewById(R.id.tvInfoPrevention)).setText(info.preventionRes);
    }

    //--------farm row--------

    private void setupRowPicker(){
        tilBlock = findViewById(R.id.tilResultBlock);
        tilRowNo = findViewById(R.id.tilResultRowNo);
        actvBlock = findViewById(R.id.actvResultBlock);
        actvRowNo = findViewById(R.id.actvResultRowNo);

        String[] rows = new String[MAX_ROW];
        for(int i = 0; i < MAX_ROW; i++) rows[i] = String.valueOf(i + 1);

        actvBlock.setSimpleItems(BLOCKS);
        actvRowNo.setSimpleItems(rows);

        //prefill last row used (saves time when scanning the same row)
        SharedPreferences prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        actvBlock.setText(prefs.getString(KEY_LAST_BLOCK, ""), false);
        actvRowNo.setText(prefs.getString(KEY_LAST_ROW, ""), false);

        //clear error once chosen
        actvBlock.setOnItemClickListener((p, v, pos, id) -> tilBlock.setError(null));
        actvRowNo.setOnItemClickListener((p, v, pos, id) -> tilRowNo.setError(null));
    }

    //"B" + "3" > "B3" (null if not chosen)
    private String selectedRow(){
        String block = actvBlock.getText() == null ? "" : actvBlock.getText().toString();
        String rowNo = actvRowNo.getText() == null ? "" : actvRowNo.getText().toString();
        boolean ok = true;
        if(block.isEmpty()){
            tilBlock.setError(" ");
            ok = false;
        }
        if(rowNo.isEmpty()){
            tilRowNo.setError(" ");
            ok = false;
        }
        if(!ok){
            Toast.makeText(this, R.string.error_row_required, Toast.LENGTH_SHORT).show();
            return null;
        }
        return block + rowNo;
    }

    //--------save (UC-03)--------

    private void attemptSave(){
        String row = selectedRow();
        if(row == null) return;

        String uid = new SessionManager(this).getUid();
        if(uid == null){
            Toast.makeText(this, R.string.error_session_expired, Toast.LENGTH_LONG).show();
            return;
        }

        //remember this row for the next scan
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_LAST_BLOCK, actvBlock.getText().toString())
                .putString(KEY_LAST_ROW, actvRowNo.getText().toString())
                .apply();

        setSaving(true);

        //new firestore id = photo file name (links the two)
        DocumentReference doc = FirebaseFirestore.getInstance().collection("detections").document();
        String detectionId = doc.getId();

        //1. photo stays on this phone: files/scans/<id>.jpg
        if(!ScanStorage.savePhoto(this, detectionId, imagePath)){
            setSaving(false);
            Toast.makeText(this, R.string.error_save_failed, Toast.LENGTH_LONG).show();
            return;
        }

        //2. result record in firestore (checked by the security rules)
        Map<String, Object> data = new HashMap<>();
        data.put("userId", uid);
        data.put("disease", info.key);                     //e.g. "Curl_Virus"
        data.put("confidence", Math.round(confidence * 100) / 100.0);   //e.g. 0.94
        data.put("row", row);                              //e.g. "B3"
        data.put("createdAt", FieldValue.serverTimestamp());

        doc.set(data)
                .addOnSuccessListener(unused -> onSaved(false))
                .addOnFailureListener(e -> {
                    saveDone = true;
                    ScanStorage.deletePhoto(this, detectionId);   //undo: no record, no photo
                    if(isFinishing() || isDestroyed()) return;
                    setSaving(false);
                    Toast.makeText(this, R.string.error_save_failed, Toast.LENGTH_LONG).show();
                });

        //no internet: firestore keeps the record on the phone and uploads it later
        handler.postDelayed(() -> {
            if(!saveDone) onSaved(true);
        }, OFFLINE_WAIT_MS);
    }

    private void onSaved(boolean offline){
        if(saveDone || isFinishing() || isDestroyed()) return;
        saveDone = true;
        Toast.makeText(this, offline ? R.string.msg_saved_offline : R.string.msg_result_saved,
                Toast.LENGTH_SHORT).show();
        finish();   //back to live camera for the next leaf
    }

    private void setSaving(boolean saving){
        btnSave.setEnabled(!saving);
        btnScanAgain.setEnabled(!saving);
        btnSave.setText(saving ? R.string.msg_saving : R.string.btn_save_result);
    }
}