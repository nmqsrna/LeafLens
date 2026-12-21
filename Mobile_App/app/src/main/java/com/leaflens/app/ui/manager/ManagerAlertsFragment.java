//date: 09_12_2026
//supervisor alerts tab (UC-04 steps 3, 3a / FR-MON-02)
//choose ONE active staff, write a short message, send; cancel = no alert
//sent alerts show read / not read (staff tap "got it" on their home)

package com.leaflens.app.ui.manager;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.leaflens.app.R;
import com.leaflens.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public class ManagerAlertsFragment extends Fragment {

    //no reply from firestore after this > probably offline, the alert is sent later (same as save)
    private static final long OFFLINE_WAIT_MS = 3000;
    //views
    private ChipGroup chipGroupStaff;
    private TextView tvNoStaff, tvNone;
    private TextInputLayout tilMessage;
    private TextInputEditText etMessage;
    private MaterialButton btnSend;
    private AlertAdapter adapter;

    //live data
    private ListenerRegistration staffListener, alertsListener;
    private final Map<String, String> staffNames = new LinkedHashMap<>();   //active staff: uid > name
    private final List<AlertAdapter.SvAlert> sentAlerts = new ArrayList<>();

    //staff to select after loading (from results "send alert")
    private String wantedUid = null;

    public ManagerAlertsFragment(){
        super(R.layout.fragment_sv_alerts);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState){
        super.onViewCreated(view, savedInstanceState);

        chipGroupStaff = view.findViewById(R.id.chipGroupSvAlertStaff);
        tvNoStaff = view.findViewById(R.id.tvSvAlertNoStaff);
        tvNone = view.findViewById(R.id.tvSvAlertsNone);
        tilMessage = view.findViewById(R.id.tilSvAlertMessage);
        etMessage = view.findViewById(R.id.etSvAlertMessage);
        btnSend = view.findViewById(R.id.btnSvAlertSend);

        RecyclerView recycler = view.findViewById(R.id.recyclerSvAlerts);
        adapter = new AlertAdapter();
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);

        //quick messages fill the box
        view.findViewById(R.id.chipSvTplInspect).setOnClickListener(v -> useTemplate(R.string.sv_tpl_inspect_text));
        view.findViewById(R.id.chipSvTplRemove).setOnClickListener(v -> useTemplate(R.string.sv_tpl_remove_text));
        view.findViewById(R.id.chipSvTplSpray).setOnClickListener(v -> useTemplate(R.string.sv_tpl_spray_text));

        //clear errors when choosing / typing
        chipGroupStaff.setOnCheckedStateChangeListener((group, ids) -> tilMessage.setError(null));

        view.findViewById(R.id.btnSvAlertCancel).setOnClickListener(v -> clearForm());   //3a: no alert sent
        btnSend.setOnClickListener(v -> attemptSend());

        listen();
    }

    @Override
    public void onResume(){
        super.onResume();
        //opened from results "send alert"? preselect that staff
        if(getActivity() instanceof ManagerHomeActivity){
            String uid = ((ManagerHomeActivity) getActivity()).consumePendingAlertUid();
            if(uid != null){
                wantedUid = uid;
                selectWanted();
            }
        }
    }

    @Override
    public void onDestroyView(){
        super.onDestroyView();
        if(staffListener != null) staffListener.remove();
        if(alertsListener != null) alertsListener.remove();
        staffListener = null;
        alertsListener = null;
    }

    //--------load (live)--------

    private void listen(){
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String myUid = new SessionManager(requireContext()).getUid();

        //active staff > chips
        staffListener = db.collection("users")
                .whereEqualTo("role", SessionManager.ROLE_GROWER)
                .whereEqualTo("isActive", true)
                .addSnapshotListener((snapshot, error) -> {
                    if(!isAdded() || error != null || snapshot == null) return;

                    List<DocumentSnapshot> docs = new ArrayList<>(snapshot.getDocuments());
                    docs.sort((a, b) -> nameOf(a).compareToIgnoreCase(nameOf(b)));

                    staffNames.clear();
                    for(DocumentSnapshot doc : docs) staffNames.put(doc.getId(), nameOf(doc));
                    buildStaffChips();
                    showSentAlerts();   //names may have changed
                });

        //alerts I sent, newest first
        alertsListener = db.collection("alerts")
                .whereEqualTo("managerId", myUid)
                .addSnapshotListener((snapshot, error) -> {
                    if(!isAdded() || error != null || snapshot == null) return;
                    sentAlerts.clear();
                    for(DocumentSnapshot doc : snapshot.getDocuments()){
                        sentAlerts.add(AlertAdapter.SvAlert.fromDoc(doc));
                    }
                    //newest first, alerts with no date go to the bottom
                    sentAlerts.sort((a, b) -> {
                        if(a.createdAt == null && b.createdAt == null) return 0;
                        if(a.createdAt == null) return 1;
                        if(b.createdAt == null) return -1;
                        return b.createdAt.compareTo(a.createdAt);
                    });
                    showSentAlerts();
                });
    }

    private String nameOf(DocumentSnapshot doc){
        String name = doc.getString("name");
        return name != null ? name : "?";
    }

    //one chip per active staff (keeps current choice)
    private void buildStaffChips(){
        String selected = selectedUid();
        chipGroupStaff.removeAllViews();

        for(Map.Entry<String, String> e : staffNames.entrySet()){
            Chip chip = (Chip) LayoutInflater.from(requireContext())
                    .inflate(R.layout.item_sv_staff_chip, chipGroupStaff, false);
            chip.setId(View.generateViewId());
            chip.setText(e.getValue());
            chip.setTag(e.getKey());   //uid
            chipGroupStaff.addView(chip);
            if(e.getKey().equals(selected)) chip.setChecked(true);
        }

        boolean none = staffNames.isEmpty();
        tvNoStaff.setVisibility(none ? View.VISIBLE : View.GONE);
        btnSend.setEnabled(!none);
        selectWanted();
    }

    private void showSentAlerts(){
        adapter.submit(new ArrayList<>(sentAlerts), new HashMap<>(staffNames));
        tvNone.setVisibility(sentAlerts.isEmpty() ? View.VISIBLE : View.GONE);
    }

    //--------form--------

    @Nullable
    private String selectedUid(){
        int id = chipGroupStaff.getCheckedChipId();
        if(id == View.NO_ID) return null;
        Chip chip = chipGroupStaff.findViewById(id);
        return chip != null ? (String) chip.getTag() : null;
    }

    //select the staff asked by results tab (once chips exist)
    private void selectWanted(){
        if(wantedUid == null || chipGroupStaff == null) return;
        for(int i = 0; i < chipGroupStaff.getChildCount(); i++){
            Chip chip = (Chip) chipGroupStaff.getChildAt(i);
            if(wantedUid.equals(chip.getTag())){
                chip.setChecked(true);
                wantedUid = null;
                return;
            }
        }
    }

    private void useTemplate(int textRes){
        etMessage.setText(textRes);
        if(etMessage.getText() != null) etMessage.setSelection(etMessage.getText().length());
        tilMessage.setError(null);
    }

    //3a: supervisor decides no alert is needed
    private void clearForm(){
        chipGroupStaff.clearCheck();
        etMessage.setText("");
        tilMessage.setError(null);
    }

    //--------send (FR-MON-02)--------

    private void attemptSend(){
        String toUid = selectedUid();
        String message = etMessage.getText() == null ? "" : etMessage.getText().toString().trim();

        if(toUid == null){
            Toast.makeText(requireContext(), R.string.sv_alerts_err_choose_staff, Toast.LENGTH_SHORT).show();
            return;
        }
        if(message.isEmpty()){
            tilMessage.setError(getString(R.string.sv_alerts_err_message));
            return;
        }

        String name = staffNames.get(toUid);
        Map<String, Object> alert = new HashMap<>();
        alert.put("growerId", toUid);
        alert.put("managerId", new SessionManager(requireContext()).getUid());
        alert.put("message", message);
        alert.put("isRead", false);
        alert.put("dateTime", FieldValue.serverTimestamp());

        btnSend.setEnabled(false);
        AtomicBoolean answered = new AtomicBoolean(false);   //only the first answer counts
        Handler handler = new Handler(Looper.getMainLooper());

        //no reply after 3 s = offline: firestore keeps the alert and sends it when online
        Runnable offline = () -> {
            if(!answered.compareAndSet(false, true)) return;
            if(!isAdded()) return;
            btnSend.setEnabled(true);
            clearForm();
            Toast.makeText(requireContext(), R.string.msg_saved_offline, Toast.LENGTH_LONG).show();
        };
        handler.postDelayed(offline, OFFLINE_WAIT_MS);

        FirebaseFirestore.getInstance().collection("alerts").add(alert)
                .addOnSuccessListener(ref -> {
                    if(!answered.compareAndSet(false, true)) return;
                    handler.removeCallbacks(offline);
                    if(!isAdded()) return;
                    btnSend.setEnabled(true);
                    clearForm();
                    Toast.makeText(requireContext(), getString(R.string.sv_alerts_sent_ok, name), Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    if(!answered.compareAndSet(false, true)) return;
                    handler.removeCallbacks(offline);
                    if(!isAdded()) return;
                    btnSend.setEnabled(true);
                    Toast.makeText(requireContext(), R.string.sv_alerts_err_send, Toast.LENGTH_LONG).show();
                });
    }
}