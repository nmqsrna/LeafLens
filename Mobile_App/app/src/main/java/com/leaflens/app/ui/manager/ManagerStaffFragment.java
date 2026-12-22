//date: 09_12_2026
//supervisor staff tab: live list of staff accounts from firestore (UC-05 step 1, FR-STF-03)

package com.leaflens.app.ui.manager;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.leaflens.app.R;
import com.leaflens.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class ManagerStaffFragment extends Fragment {

    //views
    private TextView tvCount, tvEmptyTitle, tvEmptyBody;
    private TextInputEditText etSearch;
    private RecyclerView recycler;
    private ProgressBar progress;
    private LinearLayout layoutEmpty;

    private StaffAdapter adapter;

    //all staff from firestore (search filters a copy of this)
    private final List<StaffMember> allStaff = new ArrayList<>();

    //live firestore listener (removed when page closes)
    private ListenerRegistration staffListener;

    public ManagerStaffFragment(){
        super(R.layout.fragment_sv_staff);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState){
        super.onViewCreated(view, savedInstanceState);

        bindViews(view);
        setupList();
        setupSearch();

        //add staff > open add staff screen (list updates by itself after creating)
        view.findViewById(R.id.btnSvAddStaff).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ManagerAddStaffActivity.class)));

        listenForStaff();

        //wake up the online staff server now, so it is ready when the manager saves
        new StaffApiClient().wakeUp();
    }

    @Override
    public void onDestroyView(){
        super.onDestroyView();
        //stop listening when the page is closed (saves data and battery)
        if(staffListener != null){
            staffListener.remove();
            staffListener = null;
        }
    }

    //--------setup--------

    private void bindViews(View view){
        tvCount = view.findViewById(R.id.tvSvStaffCount);
        etSearch = view.findViewById(R.id.etSvStaffSearch);
        recycler = view.findViewById(R.id.recyclerSvStaff);
        progress = view.findViewById(R.id.progressSvStaff);
        layoutEmpty = view.findViewById(R.id.layoutSvStaffEmpty);
        tvEmptyTitle = view.findViewById(R.id.tvSvStaffEmptyTitle);
        tvEmptyBody = view.findViewById(R.id.tvSvStaffEmptyBody);
    }

    private void setupList(){
        //tap a card > staff details (edit, reset password, delete)
        adapter = new StaffAdapter(staff -> {
            Intent intent = new Intent(requireContext(), ManagerStaffDetailActivity.class);
            intent.putExtra(ManagerStaffDetailActivity.EXTRA_UID, staff.uid);
            startActivity(intent);
        });

        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);
    }

    //filter as the supervisor types
    private void setupSearch(){
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after){}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count){}
            @Override public void afterTextChanged(Editable s){
                showFiltered();
            }
        });
    }

    //--------load staff (firestore)--------

    //live query: all grower accounts, active and inactive (deleted)
    //(updates by itself when a staff account is added, edited or deleted)
    private void listenForStaff(){
        progress.setVisibility(View.VISIBLE);
        layoutEmpty.setVisibility(View.GONE);

        staffListener = FirebaseFirestore.getInstance()
                .collection("users")
                .whereEqualTo("role", SessionManager.ROLE_GROWER)
                .addSnapshotListener((snapshot, error) -> {
                    if(!isAdded()) return;   //page already closed
                    progress.setVisibility(View.GONE);

                    if(error != null || snapshot == null){
                        showLoadError();
                        return;
                    }
                    onStaffLoaded(snapshot);
                });
    }

    private void onStaffLoaded(QuerySnapshot snapshot){
        allStaff.clear();
        for(DocumentSnapshot doc : snapshot.getDocuments()){
            allStaff.add(StaffMember.fromDoc(doc));
        }

        //active staff first, inactive (deleted) at the bottom; each group a > z by name
        Collections.sort(allStaff, (a, b) -> {
            if(a.active != b.active) return a.active ? -1 : 1;
            return a.name.compareToIgnoreCase(b.name);
        });

        //e.g. "3 staff accounts" (active only)
        int activeCount = 0;
        for(StaffMember staff : allStaff){
            if(staff.active) activeCount++;
        }
        tvCount.setText(getResources().getQuantityString(
                R.plurals.sv_staff_count, activeCount, activeCount));

        showFiltered();
    }

    //--------show list / messages--------

    //apply search text (name or phone) and update the list
    private void showFiltered(){
        String query = etSearch.getText() == null ? ""
                : etSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        String queryDigits = query.replaceAll("\\D", "");   //"012-345" > "012345"

        List<StaffMember> shown = new ArrayList<>();
        for(StaffMember staff : allStaff){
            boolean nameMatch = staff.name.toLowerCase(Locale.ROOT).contains(query);
            boolean phoneMatch = !queryDigits.isEmpty() && staff.phone.contains(queryDigits);
            if(query.isEmpty() || nameMatch || phoneMatch){
                shown.add(staff);
            }
        }
        adapter.submit(shown);

        //which message (if any) to show
        if(allStaff.isEmpty()){
            showMessage(getString(R.string.sv_staff_empty_title), getString(R.string.sv_staff_empty_body));
        }else if(shown.isEmpty()){
            showMessage(getString(R.string.sv_staff_no_match), "");
        }else{
            layoutEmpty.setVisibility(View.GONE);
            recycler.setVisibility(View.VISIBLE);
        }
    }

    private void showLoadError(){
        adapter.submit(new ArrayList<>());
        tvCount.setText("");
        showMessage(getString(R.string.sv_staff_load_error), "");
    }

    private void showMessage(String title, String body){
        recycler.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.VISIBLE);
        tvEmptyTitle.setText(title);
        tvEmptyBody.setText(body);
        tvEmptyBody.setVisibility(body.isEmpty() ? View.GONE : View.VISIBLE);
    }
}