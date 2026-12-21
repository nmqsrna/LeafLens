//date: 09_12_2026
//staff history tab: my saved results (newest first), delete (record + photo)
//updated 21_12_2026: search bar + filter dropdown, list grouped by date,
//method names follow the class diagram (listRecords, displayDetails, deleteRecord)
//updated 21_12_2026: count line removed, white dropdown, soft grey filter button

package com.leaflens.app.ui.history;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.view.ContextThemeWrapper;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.leaflens.app.R;
import com.leaflens.app.detection.ConditionInformation;
import com.leaflens.app.ui.detect.ScanResultActivity;
import com.leaflens.app.utils.ScanStorage;
import com.leaflens.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
public class HistoryFragment extends Fragment {

    //no reply from firestore after this > probably offline, the delete is sent later (same as save)
    private static final long OFFLINE_WAIT_MS = 3000;
    private TextView tvEmptyTitle, tvEmptyBody;
    private RecyclerView recycler;
    private ProgressBar progress;
    private LinearLayout layoutEmpty;
    private TextInputEditText etSearch;
    private MaterialButton btnFilter;

    private HistoryAdapter adapter;
    private ListenerRegistration historyListener;

    //all my saved results (newest first), before search and filter
    private final List<HistoryItem> allItems = new ArrayList<>();
    private boolean loaded = false;

    //current search text and dropdown choice
    private String keyword = "";
    private int filterId = R.id.filterAll;

    public HistoryFragment(){
        super(R.layout.fragment_history);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState){
        super.onViewCreated(view, savedInstanceState);

        recycler = view.findViewById(R.id.recyclerHistory);
        progress = view.findViewById(R.id.progressHistory);
        layoutEmpty = view.findViewById(R.id.layoutHistoryEmpty);
        tvEmptyTitle = view.findViewById(R.id.tvHistoryEmptyTitle);
        tvEmptyBody = view.findViewById(R.id.tvHistoryEmptyBody);
        etSearch = view.findViewById(R.id.etHistorySearch);
        btnFilter = view.findViewById(R.id.btnHistoryFilter);

        //delete button + grey date bars
        adapter = new HistoryAdapter(new HistoryAdapter.Listener() {
            @Override
            public void onOpen(HistoryItem item){
                displayDetails(item);
            }

            @Override
            public void onDelete(HistoryItem item){
                confirmDelete(item);
            }
        });
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);

        setupSearch();
        btnFilter.setOnClickListener(v -> showFilterMenu());
        updateFilterButton();

        listRecords();
    }

    @Override
    public void onDestroyView(){
        super.onDestroyView();
        if(historyListener != null){
            historyListener.remove();
            historyListener = null;
        }
    }

    //--------listRecords (class diagram: Detection Record)--------

    //only my own results, live (firestore rules also allow only this)
    private void listRecords(){
        String uid = new SessionManager(requireContext()).getUid();
        if(uid == null) return;

        progress.setVisibility(View.VISIBLE);
        historyListener = FirebaseFirestore.getInstance()
                .collection("detectionRecords")
                .whereEqualTo("growerId", uid)
                .addSnapshotListener(MetadataChanges.INCLUDE, (snapshot, error) -> {
                    if(!isAdded()) return;
                    progress.setVisibility(View.GONE);

                    if(error != null || snapshot == null){
                        loaded = false;
                        showMessage(getString(R.string.history_load_error), "");
                        return;
                    }

                    allItems.clear();
                    for(DocumentSnapshot doc : snapshot.getDocuments()){
                        allItems.add(HistoryItem.fromDoc(doc));
                    }

                    //newest first, records with no date go to the bottom
                    Collections.sort(allItems, (a, b) -> {
                        if(a.createdAt == null && b.createdAt == null) return 0;
                        if(a.createdAt == null) return 1;
                        if(b.createdAt == null) return -1;
                        return b.createdAt.compareTo(a.createdAt);
                    });

                    loaded = true;
                    applySearchAndFilter();
                });
    }

    //--------search and filter (display only, on top of listRecords)--------

    //list updates while typing
    private void setupSearch(){
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after){ }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count){ }

            @Override
            public void afterTextChanged(Editable s){
                keyword = s.toString().trim().toLowerCase(appLocale());
                applySearchAndFilter();
            }
        });

        //search key on the keyboard: close the keyboard (list is already updated)
        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if(actionId == EditorInfo.IME_ACTION_SEARCH){
                hideKeyboard();
                etSearch.clearFocus();
                return true;
            }
            return false;
        });
    }

    //white dropdown under the filter button, chosen option in bold green
    private void showFilterMenu(){
        hideKeyboard();

        //ThemeOverlay.LeafLens.FilterMenu (themes.xml) makes the dropdown white instead of purple
        Context menuContext = new ContextThemeWrapper(requireContext(), R.style.ThemeOverlay_LeafLens_FilterMenu);
        PopupMenu menu = new PopupMenu(menuContext, btnFilter);
        menu.getMenuInflater().inflate(R.menu.menu_history_filter, menu.getMenu());

        int green = ContextCompat.getColor(requireContext(), R.color.sv_green);
        MenuItem chosen = menu.getMenu().findItem(filterId);
        if(chosen != null){
            SpannableString title = new SpannableString(chosen.getTitle());
            title.setSpan(new StyleSpan(Typeface.BOLD), 0, title.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            title.setSpan(new ForegroundColorSpan(green), 0, title.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            chosen.setTitle(title);
        }

        menu.setOnMenuItemClickListener(item -> {
            filterId = item.getItemId();
            updateFilterButton();
            applySearchAndFilter();
            return true;
        });
        menu.show();
    }

    //filter on > soft green button with green icon (same greens as the healthy tag)
    //"all results" > soft grey button with grey icon (same as the search bar)
    private void updateFilterButton(){
        boolean on = (filterId != R.id.filterAll);
        int bg = ContextCompat.getColor(requireContext(), on ? R.color.sv_green_soft : R.color.sv_bg);
        int icon = ContextCompat.getColor(requireContext(), on ? R.color.sv_green : R.color.sv_text_muted);
        btnFilter.setBackgroundTintList(ColorStateList.valueOf(bg));
        btnFilter.setIconTint(ColorStateList.valueOf(icon));
    }

    //keep only results that match the search text AND the dropdown choice
    private void applySearchAndFilter(){
        if(!loaded) return;

        List<HistoryItem> shown = new ArrayList<>();
        for(HistoryItem item : allItems){
            if(matchesFilter(item) && matchesKeyword(item)){
                shown.add(item);
            }
        }
        adapter.submit(shown);

        if(allItems.isEmpty()){
            showMessage(getString(R.string.history_empty_title), getString(R.string.history_empty_body));
        }else if(shown.isEmpty()){
            showMessage(getString(R.string.history_no_match_title), getString(R.string.history_no_match_body));
        }else{
            layoutEmpty.setVisibility(View.GONE);
            recycler.setVisibility(View.VISIBLE);
        }
    }

    //search: disease name (current language), farm row, or the date shown in the grey bar
    private boolean matchesKeyword(HistoryItem item){
        if(keyword.isEmpty()) return true;

        StringBuilder text = new StringBuilder();
        ConditionInformation info = ConditionInformation.fromKey(item.diseaseKey);
        if(info != null) text.append(getString(info.nameRes)).append(' ');
        text.append(item.row).append(' ');
        if(item.createdAt != null){
            text.append(HistoryAdapter.dateText(requireContext(), item.createdAt));
        }
        return text.toString().toLowerCase(appLocale()).contains(keyword);
    }

    //dropdown: date range or healthy / diseased
    private boolean matchesFilter(HistoryItem item){
        if(filterId == R.id.filterAll) return true;

        if(filterId == R.id.filterHealthy || filterId == R.id.filterDiseased){
            ConditionInformation info = ConditionInformation.fromKey(item.diseaseKey);
            if(info == null) return false;
            return (filterId == R.id.filterHealthy) == info.healthy;
        }

        //date options: results with no date are not shown
        Date date = item.createdAt;
        if(date == null) return false;

        Calendar from = Calendar.getInstance();   //start of today, 00:00
        from.set(Calendar.HOUR_OF_DAY, 0);
        from.set(Calendar.MINUTE, 0);
        from.set(Calendar.SECOND, 0);
        from.set(Calendar.MILLISECOND, 0);

        if(filterId == R.id.filterWeek){
            from.add(Calendar.DAY_OF_MONTH, -6);   //today + 6 days before = 7 days
        }else if(filterId == R.id.filterMonth){
            from.set(Calendar.DAY_OF_MONTH, 1);    //1st of this month
        }
        return !date.before(from.getTime());
    }

    //--------show--------

    private void showMessage(String title, String body){
        recycler.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.VISIBLE);
        tvEmptyTitle.setText(title);
        tvEmptyBody.setText(body);
        tvEmptyBody.setVisibility(body.isEmpty() ? View.GONE : View.VISIBLE);
    }

    //--------displayDetails (class diagram: Detection Record)--------

    //view saved result again (photo, prediction, row, date, disease info)
    private void displayDetails(HistoryItem item){
        Intent intent = new Intent(requireContext(), ScanResultActivity.class);
        intent.putExtra(ScanResultActivity.EXTRA_CLASS_KEY, item.diseaseKey);
        intent.putExtra(ScanResultActivity.EXTRA_CONFIDENCE, (float) item.confidence);
        intent.putExtra(ScanResultActivity.EXTRA_VIEW_ID, item.id);
        intent.putExtra(ScanResultActivity.EXTRA_ROW, item.row);
        if(item.createdAt != null){
            intent.putExtra(ScanResultActivity.EXTRA_SAVED_AT, item.createdAt.getTime());
        }
        startActivity(intent);
    }

    //--------deleteRecord (class diagram: Detection Record)--------

    private void confirmDelete(HistoryItem item){
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_delete_result_title)
                .setMessage(R.string.dialog_delete_result_message)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_delete_result, (d, w) -> deleteRecord(item))
                .show();
    }

    //remove the record (firestore) first, then the photo (this phone)
    //the photo is removed only after firestore accepts, so a failed delete keeps both
    private void deleteRecord(HistoryItem item){
        Context app = requireContext().getApplicationContext();   //still works if the tab is closed
        AtomicBoolean answered = new AtomicBoolean(false);        //only the first answer counts
        Handler handler = new Handler(Looper.getMainLooper());

        //no reply after 3 s = offline: firestore keeps the delete and sends it when online
        Runnable offline = () -> {
            if(!answered.compareAndSet(false, true)) return;
            ScanStorage.deletePhoto(app, item.id);
            Toast.makeText(app, R.string.msg_result_deleted, Toast.LENGTH_SHORT).show();
        };
        handler.postDelayed(offline, OFFLINE_WAIT_MS);

        FirebaseFirestore.getInstance().collection("detectionRecords").document(item.id).delete()
                .addOnSuccessListener(unused -> {
                    if(!answered.compareAndSet(false, true)) return;
                    handler.removeCallbacks(offline);
                    ScanStorage.deletePhoto(app, item.id);
                    Toast.makeText(app, R.string.msg_result_deleted, Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    if(!answered.compareAndSet(false, true)) return;
                    handler.removeCallbacks(offline);
                    Toast.makeText(app, R.string.error_generic, Toast.LENGTH_LONG).show();
                });
        //list updates by itself (live listener)
    }

    //--------helpers--------

    private Locale appLocale(){
        return getResources().getConfiguration().getLocales().get(0);
    }

    private void hideKeyboard(){
        InputMethodManager imm = (InputMethodManager)
                requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if(imm != null) imm.hideSoftInputFromWindow(etSearch.getWindowToken(), 0);
    }
}