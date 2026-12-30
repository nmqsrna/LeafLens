//date: 09_12_2026
//supervisor detection results (UC-04)
//by staff: count per disease class for each staff (FR-MON-01, step 1)
//by farm row: count per disease class for each row (FR-MON-04, step 2)
//no saved results: message (1a)

package com.leaflens.app.ui.manager;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.tabs.TabLayout;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.leaflens.app.R;
import com.leaflens.app.utils.NameUtils;
import com.leaflens.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ManagerResultsFragment extends Fragment {

    //class order = legend order (healthy first, then the 4 diseases)
    private static final String[] CLASS_KEYS = {
            "Healthy_Leaf", "Bacterial_Spot", "Cercospora_Leaf_Spot", "Curl_Virus", "Powdery_Mildew"};
    private static final int HEALTHY = 0;

    //views
    private TabLayout toggle;
    private ProgressBar progress;
    private View cardEmpty, cardResults;
    private TextView tvEmptyTitle, tvEmptyBody, tvTotalLabel, tvTotal;
    private LinearLayout layoutBlocks;

    //live data
    private ListenerRegistration staffListener, detectionsListener;
    private final Map<String, StaffInfo> staffByUid = new HashMap<>();   //uid > name, active
    private final List<DocumentSnapshot> detections = new ArrayList<>();
    private boolean staffLoaded = false, detectionsLoaded = false;

    //staff name + still active (deleted staff keep their old results)
    private static class StaffInfo {
        final String name;
        final boolean active;
        StaffInfo(String name, boolean active){ this.name = name; this.active = active; }
    }

    //one staff member or one row with counts per class
    private static class Group {
        final String key;        //uid or row ("B3")
        final String title;      //name or "Row B3"
        final String badge;      //initials or "B3"
        final boolean canAlert;  //active staff only
        final int[] counts = new int[CLASS_KEYS.length];

        Group(String key, String title, String badge, boolean canAlert){
            this.key = key; this.title = title; this.badge = badge; this.canAlert = canAlert;
        }

        int total(){
            int sum = 0;
            for(int c : counts) sum += c;
            return sum;
        }
    }

    public ManagerResultsFragment(){
        super(R.layout.fragment_sv_results);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState){
        super.onViewCreated(view, savedInstanceState);

        toggle = view.findViewById(R.id.toggleSvResults);
        progress = view.findViewById(R.id.progressSvResults);
        cardEmpty = view.findViewById(R.id.cardSvResultsEmpty);
        cardResults = view.findViewById(R.id.cardSvResults);
        tvEmptyTitle = view.findViewById(R.id.tvSvResultsEmptyTitle);
        tvEmptyBody = view.findViewById(R.id.tvSvResultsEmptyBody);
        tvTotalLabel = view.findViewById(R.id.tvSvResultsTotalLabel);
        tvTotal = view.findViewById(R.id.tvSvResultsTotal);
        layoutBlocks = view.findViewById(R.id.layoutSvResultBlocks);


        layoutBlocks = view.findViewById(R.id.layoutSvResultBlocks);

        //0 = by staff (selected first), 1 = by farm row
        toggle.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab){ render(); }

            @Override
            public void onTabUnselected(TabLayout.Tab tab){ }

            @Override
            public void onTabReselected(TabLayout.Tab tab){ }
        });

        progress.setVisibility(View.VISIBLE);
        listen();
    }

    @Override
    public void onDestroyView(){
        super.onDestroyView();
        if(staffListener != null) staffListener.remove();
        if(detectionsListener != null) detectionsListener.remove();
        staffListener = null;
        detectionsListener = null;
    }

    //--------load (live, supervisor can read all: firestore rules)--------

    private void listen(){
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        //all staff (also deleted ones, so their old results still have a name)
        staffListener = db.collection("users")
                .whereEqualTo("role", SessionManager.ROLE_GROWER)
                .addSnapshotListener((snapshot, error) -> {
                    if(!isAdded()) return;
                    if(error != null || snapshot == null){ showError(); return; }
                    staffByUid.clear();
                    for(DocumentSnapshot doc : snapshot.getDocuments()){
                        String name = doc.getString("name");
                        staffByUid.put(doc.getId(), new StaffInfo(
                                name != null ? name : "?",
                                Boolean.TRUE.equals(doc.getBoolean("isActive"))));
                    }
                    staffLoaded = true;
                    render();
                });

        //all saved detection results
        detectionsListener = db.collection("detectionRecords")
                .addSnapshotListener((snapshot, error) -> {
                    if(!isAdded()) return;
                    if(error != null || snapshot == null){ showError(); return; }
                    detections.clear();
                    detections.addAll(snapshot.getDocuments());
                    detectionsLoaded = true;
                    render();
                });
    }

    //--------count and show--------

    private void render(){
        if(!staffLoaded || !detectionsLoaded || !isAdded()) return;
        progress.setVisibility(View.GONE);

        //1a: no saved results at all
        if(detections.isEmpty()){
            cardResults.setVisibility(View.GONE);
            showMessage(getString(R.string.sv_results_empty_title), getString(R.string.sv_results_empty_body));
            return;
        }
        cardEmpty.setVisibility(View.GONE);
        cardResults.setVisibility(View.VISIBLE);

        boolean byStaff = toggle.getSelectedTabPosition() != 1;
        List<Group> groups = byStaff ? groupByStaff() : groupByRow();

        //draw blocks
        layoutBlocks.removeAllViews();
        int total = 0, diseased = 0;
        for(Group g : groups){
            addBlock(g);
            total += g.total();
            diseased += g.total() - g.counts[HEALTHY];
        }

        tvTotalLabel.setText(byStaff ? R.string.sv_results_all_staff : R.string.sv_results_all_rows);
        tvTotal.setText(getString(R.string.sv_results_total, total, diseased));
    }

    //FR-MON-01: every active staff (even with 0 results) + deleted staff who have results
    private List<Group> groupByStaff(){
        Map<String, Group> map = new HashMap<>();
        for(Map.Entry<String, StaffInfo> e : staffByUid.entrySet()){
            if(e.getValue().active){
                map.put(e.getKey(), new Group(e.getKey(), e.getValue().name,
                        NameUtils.initials(e.getValue().name), true));
            }
        }

        for(DocumentSnapshot doc : detections){
            String uid = doc.getString("growerId");
            int index = classIndex(doc.getString("conditionId"));
            if(uid == null || index < 0) continue;

            Group g = map.get(uid);
            if(g == null){
                StaffInfo info = staffByUid.get(uid);
                String name = info != null ? info.name : "?";
                g = new Group(uid, name, NameUtils.initials(name), false);   //deleted staff: no alert
                map.put(uid, g);
            }
            g.counts[index]++;
        }

        //most results first, then a > z
        List<Group> list = new ArrayList<>(map.values());
        list.sort((a, b) -> a.total() != b.total()
                ? Integer.compare(b.total(), a.total())
                : a.title.compareToIgnoreCase(b.title));
        return list;
    }

    //FR-MON-04: each farm row that has results
    private List<Group> groupByRow(){
        Map<String, Group> map = new HashMap<>();
        for(DocumentSnapshot doc : detections){
            String row = doc.getString("rowId");
            int index = classIndex(doc.getString("conditionId"));
            if(row == null || index < 0) continue;

            Group g = map.get(row);
            if(g == null){
                g = new Group(row, getString(R.string.sv_results_row, row), row, false);
                map.put(row, g);
            }
            g.counts[index]++;
        }

        //A1, A2 ... A10, B1 (letter first, then number)
        List<Group> list = new ArrayList<>(map.values());
        list.sort((a, b) -> {
            int letter = Character.compare(a.key.charAt(0), b.key.charAt(0));
            if(letter != 0) return letter;
            return Integer.compare(rowNumber(a.key), rowNumber(b.key));
        });
        return list;
    }

    //add one block (title, count, bar, 5 numbers)
    private void addBlock(Group g){
        View block = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_sv_result_block, layoutBlocks, false);

        ((TextView) block.findViewById(R.id.tvBlockInitials)).setText(g.badge);
        ((TextView) block.findViewById(R.id.tvBlockTitle)).setText(g.title);

        int total = g.total();
        ((TextView) block.findViewById(R.id.tvBlockSubtitle)).setText(total == 0
                ? getString(R.string.sv_results_no_scans_yet)
                : getResources().getQuantityString(R.plurals.sv_results_count, total, total));

        //send alert (active staff only) > alerts tab (G2 will preselect this staff)
        View btnAlert = block.findViewById(R.id.btnBlockAlert);
        btnAlert.setVisibility(g.canAlert ? View.VISIBLE : View.GONE);
        btnAlert.setOnClickListener(v -> {
            if(getActivity() instanceof ManagerHomeActivity){
                ((ManagerHomeActivity) getActivity()).openAlertsFor(g.key);
            }
        });

        //bar: each part as wide as its count
        int[] barIds = {R.id.barHealthy, R.id.barBacterialSpot, R.id.barCercospora,
                R.id.barCurlVirus, R.id.barPowderyMildew};
        int[] countIds = {R.id.countHealthy, R.id.countBacterialSpot, R.id.countCercospora,
                R.id.countCurlVirus, R.id.countPowderyMildew};

        block.findViewById(R.id.cardBlockBar).setVisibility(total == 0 ? View.GONE : View.VISIBLE);
        block.findViewById(R.id.layoutBlockCounts).setVisibility(total == 0 ? View.GONE : View.VISIBLE);

        for(int i = 0; i < CLASS_KEYS.length; i++){
            View part = block.findViewById(barIds[i]);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) part.getLayoutParams();
            lp.weight = g.counts[i];
            part.setLayoutParams(lp);
            part.setVisibility(g.counts[i] == 0 ? View.GONE : View.VISIBLE);

            TextView count = block.findViewById(countIds[i]);
            count.setText(String.valueOf(g.counts[i]));
            count.setTextColor(ContextCompat.getColor(requireContext(),
                    g.counts[i] == 0 ? R.color.sv_nav_icon : R.color.sv_dark));
        }

        layoutBlocks.addView(block);
    }

    //--------helpers--------

    private int classIndex(String key){
        if(key == null) return -1;
        for(int i = 0; i < CLASS_KEYS.length; i++){
            if(CLASS_KEYS[i].equals(key)) return i;
        }
        return -1;
    }

    //"B12" > 12
    private int rowNumber(String row){
        try{
            return Integer.parseInt(row.substring(1));
        }catch(Exception e){
            return 0;
        }
    }

    private void showError(){
        progress.setVisibility(View.GONE);
        cardResults.setVisibility(View.GONE);
        showMessage(getString(R.string.sv_results_load_error), "");
    }

    private void showMessage(String title, String body){
        cardEmpty.setVisibility(View.VISIBLE);
        tvEmptyTitle.setText(title);
        tvEmptyBody.setText(body);
        tvEmptyBody.setVisibility(body.isEmpty() ? View.GONE : View.VISIBLE);
    }
}