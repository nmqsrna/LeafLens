//date: 09_12_2026
//staff history tab: my saved results (newest first), delete (record + photo)

package com.leaflens.app.ui.history;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.leaflens.app.R;
import com.leaflens.app.ui.detect.ScanResultActivity;
import com.leaflens.app.utils.ScanStorage;
import com.leaflens.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class HistoryFragment extends Fragment {

    private TextView tvCount, tvEmptyTitle, tvEmptyBody;
    private RecyclerView recycler;
    private ProgressBar progress;
    private LinearLayout layoutEmpty;

    private HistoryAdapter adapter;
    private ListenerRegistration historyListener;

    public HistoryFragment(){
        super(R.layout.fragment_history);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState){
        super.onViewCreated(view, savedInstanceState);

        tvCount = view.findViewById(R.id.tvHistoryCount);
        recycler = view.findViewById(R.id.recyclerHistory);
        progress = view.findViewById(R.id.progressHistory);
        layoutEmpty = view.findViewById(R.id.layoutHistoryEmpty);
        tvEmptyTitle = view.findViewById(R.id.tvHistoryEmptyTitle);
        tvEmptyBody = view.findViewById(R.id.tvHistoryEmptyBody);

        adapter = new HistoryAdapter(new HistoryAdapter.Listener() {
            @Override
            public void onOpen(HistoryItem item){
                //view saved result again (photo, prediction, row, date, disease info)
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

            @Override
            public void onDelete(HistoryItem item){
                confirmDelete(item);
            }
        });
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);

        listenForHistory();
    }

    @Override
    public void onDestroyView(){
        super.onDestroyView();
        if(historyListener != null){
            historyListener.remove();
            historyListener = null;
        }
    }

    //--------load (live)--------

    //only my own results (firestore rules also allow only this)
    private void listenForHistory(){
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
                        showMessage(getString(R.string.history_load_error), "");
                        tvCount.setText("");
                        return;
                    }

                    List<HistoryItem> items = new ArrayList<>();
                    for(DocumentSnapshot doc : snapshot.getDocuments()){
                        items.add(HistoryItem.fromDoc(doc));
                    }

                    //newest first
                    Collections.sort(items, (a, b) -> {
                        if(a.createdAt == null || b.createdAt == null) return 0;
                        return b.createdAt.compareTo(a.createdAt);
                    });

                    showItems(items);
                });
    }

    private void showItems(List<HistoryItem> items){
        adapter.submit(items);
        tvCount.setText(getResources().getQuantityString(
                R.plurals.history_count, items.size(), items.size()));

        if(items.isEmpty()){
            showMessage(getString(R.string.history_empty_title), getString(R.string.history_empty_body));
        }else{
            layoutEmpty.setVisibility(View.GONE);
            recycler.setVisibility(View.VISIBLE);
        }
    }

    private void showMessage(String title, String body){
        recycler.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.VISIBLE);
        tvEmptyTitle.setText(title);
        tvEmptyBody.setText(body);
        tvEmptyBody.setVisibility(body.isEmpty() ? View.GONE : View.VISIBLE);
    }

    //--------delete--------

    private void confirmDelete(HistoryItem item){
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_delete_result_title)
                .setMessage(R.string.dialog_delete_result_message)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_delete_result, (d, w) -> deleteItem(item))
                .show();
    }

    //remove the record (firestore) and the photo (this phone)
    private void deleteItem(HistoryItem item){
        FirebaseFirestore.getInstance().collection("detectionRecords").document(item.id).delete();
        ScanStorage.deletePhoto(requireContext(), item.id);
        Toast.makeText(requireContext(), R.string.msg_result_deleted, Toast.LENGTH_SHORT).show();
        //list updates by itself (live listener)
    }
}