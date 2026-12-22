//date: 22_12_2026
//farm manager home tab (dashboard): greeting, 3 number cards (total scans, diseased, active staff)
//and a last 7 days graph with one bar per condition (same colours as detection results)
//shown inside ManagerHomeActivity (the screen with the bottom bar), like the other manager tabs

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

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.leaflens.app.R;
import com.leaflens.app.utils.SessionManager;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ManagerDashboardFragment extends Fragment {

    //same order and colours as the detection results tab
    private static final String[] CLASS_KEYS = {
            "Healthy_Leaf", "Bacterial_Spot", "Cercospora_Leaf_Spot", "Curl_Virus", "Powdery_Mildew"};
    private static final int[] CLASS_NAMES = {
            R.string.class_healthy_leaf, R.string.class_bacterial_spot, R.string.class_cercospora_leaf_spot,
            R.string.class_curl_virus, R.string.class_powdery_mildew};
    private static final int[] CLASS_COLORS = {
            R.color.class_healthy, R.color.class_bacterial_spot, R.color.class_cercospora,
            R.color.class_curl_virus, R.color.class_powdery_mildew};
    private static final int HEALTHY = 0;

    //graph period: today + 6 days before
    private static final int GRAPH_DAYS = 7;

    private TextView tvTotal, tvDiseased, tvActiveStaff, tvChartSummary;
    private LinearLayout layoutChartBars;
    private ProgressBar progress;

    private ListenerRegistration staffListener, recordsListener;

    public ManagerDashboardFragment(){
        super(R.layout.fragment_manager_dashboard);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState){
        super.onViewCreated(view, savedInstanceState);

        tvTotal = view.findViewById(R.id.tvMgrTotal);
        tvDiseased = view.findViewById(R.id.tvMgrDiseased);
        tvActiveStaff = view.findViewById(R.id.tvMgrActiveStaff);
        tvChartSummary = view.findViewById(R.id.tvMgrChartSummary);
        layoutChartBars = view.findViewById(R.id.layoutMgrChartBars);
        progress = view.findViewById(R.id.progressMgrHome);

        showGreeting(view);
        listen();
    }

    @Override
    public void onDestroyView(){
        super.onDestroyView();
        if(staffListener != null) staffListener.remove();
        if(recordsListener != null) recordsListener.remove();
        staffListener = null;
        recordsListener = null;
    }

    //--------greeting--------

    //"Good morning," + manager name + "Tuesday, 22 December 2026" (app language)
    private void showGreeting(View view){
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        int greeting = hour < 12 ? R.string.greeting_morning
                : hour < 19 ? R.string.greeting_afternoon
                : R.string.greeting_evening;
        ((TextView) view.findViewById(R.id.tvMgrGreeting)).setText(greeting);
        ((TextView) view.findViewById(R.id.tvMgrName)).setText(new SessionManager(requireContext()).getName());

        Locale locale = getResources().getConfiguration().getLocales().get(0);
        ((TextView) view.findViewById(R.id.tvMgrDate)).setText(
                new SimpleDateFormat("EEEE, d MMMM yyyy", locale).format(new Date()));
    }

    //--------load (live)--------

    private void listen(){
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        progress.setVisibility(View.VISIBLE);

        //active staff: grower accounts not deleted
        staffListener = db.collection("users")
                .whereEqualTo("role", SessionManager.ROLE_GROWER)
                .whereEqualTo("isActive", true)
                .addSnapshotListener((snapshot, error) -> {
                    if(!isAdded() || error != null || snapshot == null) return;
                    tvActiveStaff.setText(String.valueOf(snapshot.size()));
                });

        //all detection records (same data as the detection results tab)
        recordsListener = db.collection("detectionRecords")
                .addSnapshotListener((snapshot, error) -> {
                    if(!isAdded()) return;
                    progress.setVisibility(View.GONE);

                    if(error != null || snapshot == null){
                        tvChartSummary.setText(R.string.sv_results_load_error);
                        layoutChartBars.removeAllViews();
                        return;
                    }
                    countAndShow(snapshot.getDocuments());
                });
    }

    //--------count and show--------

    private void countAndShow(List<DocumentSnapshot> records){
        Date from = startOfGraph();

        int total = 0, diseased = 0;                 //all time (number cards)
        int[] counts = new int[CLASS_KEYS.length];   //last 7 days (graph)
        int weekTotal = 0, weekDiseased = 0;

        for(DocumentSnapshot doc : records){
            int index = classIndex(doc.getString("conditionId"));
            if(index < 0) continue;   //unknown class: not counted anywhere

            total++;
            if(index != HEALTHY) diseased++;

            //estimate = phone time until the server time arrives (offline saves)
            Timestamp ts = doc.getTimestamp("dateTime", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
            if(ts != null && !ts.toDate().before(from)){
                counts[index]++;
                weekTotal++;
                if(index != HEALTHY) weekDiseased++;
            }
        }

        tvTotal.setText(String.valueOf(total));
        tvDiseased.setText(String.valueOf(diseased));
        showGraph(counts, weekTotal, weekDiseased);
    }

    //one bar per condition, length = its share of the week's scans
    private void showGraph(int[] counts, int weekTotal, int weekDiseased){
        layoutChartBars.removeAllViews();

        if(weekTotal == 0){
            tvChartSummary.setText(R.string.sv_chart_empty);   //"No scans in the last 7 days"
            return;
        }

        //"24 scans · 9 diseased (38%)"
        int percent = Math.round(weekDiseased * 100f / weekTotal);
        tvChartSummary.setText(getString(R.string.sv_chart_summary, weekTotal, weekDiseased, percent));

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for(int i = 0; i < CLASS_KEYS.length; i++){
            View row = inflater.inflate(R.layout.item_chart_bar, layoutChartBars, false);

            ((TextView) row.findViewById(R.id.tvBarLabel)).setText(CLASS_NAMES[i]);
            ((TextView) row.findViewById(R.id.tvBarCount)).setText(String.valueOf(counts[i]));

            LinearProgressIndicator bar = row.findViewById(R.id.progressBar);
            bar.setIndicatorColor(ContextCompat.getColor(requireContext(), CLASS_COLORS[i]));
            bar.setProgressCompat(Math.round(counts[i] * 100f / weekTotal), false);

            layoutChartBars.addView(row);
        }
    }

    //--------helpers--------

    //00:00 six days ago (today + 6 days before = 7 days)
    private Date startOfGraph(){
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_MONTH, -(GRAPH_DAYS - 1));
        return c.getTime();
    }

    private int classIndex(String key){
        if(key == null) return -1;
        for(int i = 0; i < CLASS_KEYS.length; i++){
            if(CLASS_KEYS[i].equals(key)) return i;
        }
        return -1;
    }
}