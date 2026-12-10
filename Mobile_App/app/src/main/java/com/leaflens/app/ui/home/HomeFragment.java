//date: 07_12_2026
//updated 09_12_2026: recent scans shows newest 3 saved results (tap > view, see all > history)

package com.leaflens.app.ui.home;
import com.google.firebase.Timestamp;
import java.text.DateFormat;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.MarginPageTransformer;
import androidx.viewpager2.widget.ViewPager2;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import com.leaflens.app.ui.detect.GalleryFlow;

import com.google.android.material.color.MaterialColors;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.leaflens.app.MainActivity;
import com.leaflens.app.R;
import com.leaflens.app.ui.detect.DetectActivity;
import com.leaflens.app.ui.detect.ScanResultActivity;
import com.leaflens.app.ui.history.HistoryAdapter;
import com.leaflens.app.ui.history.HistoryItem;
import com.leaflens.app.utils.IntroDialogs;
import com.leaflens.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class HomeFragment extends Fragment {


    //how many results to show on home
    private static final int RECENT_LIMIT = 3;

    //photo picker (android's own picker: no storage permission needed)
    private final ActivityResultLauncher<PickVisualMediaRequest> pickPhoto =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if(uri != null) GalleryFlow.check(requireContext(), uri, this::launchPicker);
            });

    private TextView tvGreeting, tvUserName, tvAvatarInitial;

    private ViewPager2 pagerTips;
    private LinearLayout layoutDots;

    //recent scans
    private RecyclerView recyclerRecent;
    private View cardEmptyRecent, btnSeeAll;
    private HistoryAdapter recentAdapter;
    private ListenerRegistration recentListener;


    //alert from supervisor (FR-MON-03)
    private View cardAlert;
    private TextView tvAlertTime, tvAlertMessage, tvAlertBadge;
    private ListenerRegistration alertListener;
    private String shownAlertId;

    public HomeFragment(){
        super(R.layout.fragment_home);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState){
        super.onViewCreated(view, savedInstanceState);

        tvGreeting = view.findViewById(R.id.tvGreeting);
        tvUserName = view.findViewById(R.id.tvUserName);
        tvAvatarInitial = view.findViewById(R.id.tvAvatarInitial);

        tvGreeting.setText(greetingForNow());
        loadUserName();

        //scan card buttons: scan now > camera, upload > gallery (coming soon)
        view.findViewById(R.id.btnScanNow).setOnClickListener(v ->
                IntroDialogs.showCameraIntro(requireContext(), this::openCamera));
        view.findViewById(R.id.btnUpload).setOnClickListener(v ->
                IntroDialogs.showGalleryIntro(requireContext(), this::launchPicker));

        setupTips(view);
        setupRecentScans(view);
        setupAlertCard(view);
    }

    @Override
    public void onDestroyView(){
        super.onDestroyView();
        if(recentListener != null){
            recentListener.remove();
            recentListener = null;
        }

        if(alertListener != null){
            alertListener.remove();
            alertListener = null;
        }
    }

    //picks good morning, afternoon, evening > from the phone clock
    private int greetingForNow(){
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if(hour < 12) return R.string.greeting_morning;
        if(hour < 19) return R.string.greeting_afternoon;
        return R.string.greeting_evening;
    }

    //show logged in user's first name and initial (name saved at login)
    private void loadUserName(){
        String firstName = firstNameOf(new SessionManager(requireContext()).getName());
        tvUserName.setText(firstName);
        tvAvatarInitial.setText(firstName.substring(0, 1).toUpperCase(Locale.ROOT));
    }

    //titles to skip so greeting shows real name (e.g. "Encik Ali Ahmad" > "Ali")
    private static final Set<String> TITLES = new HashSet<>(Arrays.asList(
            "encik", "en", "en.", "puan", "pn", "pn.", "cik", "tuan", "tn", "tn.",
            "haji", "hj", "hj.", "hajah", "hjh", "hjh.",
            "dr", "dr.", "mr", "mr.", "mrs", "mrs.", "ms", "ms.",
            "dato", "dato'", "datuk", "datin"));

    //first real name, skipping titles > "Encik Ali Ahmad" > "Ali", "Nur Aliah binti Ahmad" > "Nur"
    private String firstNameOf(String fullName){
        String trimmed = fullName.trim();
        if(trimmed.isEmpty()) return "?";

        String[] words = trimmed.split("\\s+");
        for(String word : words){
            if(!TITLES.contains(word.toLowerCase(Locale.ROOT))){
                return word;
            }
        }
        return words[0];   //name is only titles? just use first word
    }

    private void showComingSoon(){
        Toast.makeText(requireContext(), R.string.placeholder_coming_soon, Toast.LENGTH_SHORT).show();
    }

    //open the photo picker (images only)
    private void launchPicker(){
        pickPhoto.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build());
    }

    private void openCamera(){
        startActivity(new Intent(requireContext(), DetectActivity.class));
    }

    //--------Alert from supervisor (FR-MON-03)--------

    private void setupAlertCard(View view){
        cardAlert = view.findViewById(R.id.cardHomeAlert);
        tvAlertTime = view.findViewById(R.id.tvHomeAlertTime);
        tvAlertMessage = view.findViewById(R.id.tvHomeAlertMessage);
        tvAlertBadge = view.findViewById(R.id.tvHomeAlertBadge);

        //got it > mark as read (supervisor sees "read")
        view.findViewById(R.id.btnHomeAlertGotIt).setOnClickListener(v -> {
            if(shownAlertId == null) return;
            FirebaseFirestore.getInstance().collection("alerts")
                    .document(shownAlertId).update("read", true);
            //card updates by itself: next unread alert, or hidden
        });

        String uid = new SessionManager(requireContext()).getUid();
        if(uid == null) return;

        //my unread alerts (rules: staff can only read alerts sent to them)
        alertListener = FirebaseFirestore.getInstance()
                .collection("alerts")
                .whereEqualTo("toUserId", uid)
                .whereEqualTo("read", false)
                .addSnapshotListener((snapshot, error) -> {
                    if(!isAdded() || error != null || snapshot == null) return;

                    //newest unread first
                    DocumentSnapshot newest = null;
                    for(DocumentSnapshot doc : snapshot.getDocuments()){
                        if(newest == null || timeOf(doc) > timeOf(newest)) newest = doc;
                    }
                    showAlert(newest, snapshot.size());
                });
    }

    private void showAlert(@Nullable DocumentSnapshot doc, int unreadCount){
        if(doc == null){
            shownAlertId = null;
            cardAlert.setVisibility(View.GONE);
            return;
        }
        shownAlertId = doc.getId();

        String message = doc.getString("message");
        tvAlertMessage.setText(message != null ? message : "");

        long millis = timeOf(doc);
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        tvAlertTime.setText(millis == 0 ? "" :
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
                        .format(new java.util.Date(millis)));

        //"New" for one alert, "+2 more" when there are others waiting
        tvAlertBadge.setText(unreadCount > 1
                ? getString(R.string.home_alert_more, unreadCount - 1)
                : getString(R.string.home_alert_new));

        cardAlert.setVisibility(View.VISIBLE);
    }

    private long timeOf(DocumentSnapshot doc){
        Timestamp ts = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
        return ts != null ? ts.toDate().getTime() : 0;
    }

    //--------Recent scans--------

    private void setupRecentScans(View view){
        recyclerRecent = view.findViewById(R.id.recyclerRecent);
        cardEmptyRecent = view.findViewById(R.id.cardEmptyRecent);
        btnSeeAll = view.findViewById(R.id.btnSeeAll);

        //same cards as history, without delete button
        recentAdapter = new HistoryAdapter(new HistoryAdapter.Listener() {
            @Override
            public void onOpen(HistoryItem item){
                openSavedResult(item);
            }

            @Override
            public void onDelete(HistoryItem item){ }   //no delete on home
        }, false);

        recyclerRecent.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerRecent.setAdapter(recentAdapter);

        //see all > history tab
        btnSeeAll.setOnClickListener(v -> {
            if(getActivity() instanceof MainActivity){
                ((MainActivity) getActivity()).openTab(R.id.nav_history);
            }
        });

        listenForRecent();
    }

    //my saved results, live (updates after saving or deleting)
    private void listenForRecent(){
        String uid = new SessionManager(requireContext()).getUid();
        if(uid == null) return;

        recentListener = FirebaseFirestore.getInstance()
                .collection("detections")
                .whereEqualTo("userId", uid)
                .addSnapshotListener(MetadataChanges.INCLUDE, (snapshot, error) -> {
                    if(!isAdded() || error != null || snapshot == null) return;

                    List<HistoryItem> items = new ArrayList<>();
                    for(DocumentSnapshot doc : snapshot.getDocuments()){
                        items.add(HistoryItem.fromDoc(doc));
                    }

                    //newest first, keep only the top 3
                    Collections.sort(items, (a, b) -> {
                        if(a.createdAt == null || b.createdAt == null) return 0;
                        return b.createdAt.compareTo(a.createdAt);
                    });
                    showRecent(items.size() > RECENT_LIMIT ? items.subList(0, RECENT_LIMIT) : items);
                });
    }

    private void showRecent(List<HistoryItem> items){
        boolean empty = items.isEmpty();
        cardEmptyRecent.setVisibility(empty ? View.VISIBLE : View.GONE);
        recyclerRecent.setVisibility(empty ? View.GONE : View.VISIBLE);
        btnSeeAll.setVisibility(empty ? View.GONE : View.VISIBLE);
        recentAdapter.submit(new ArrayList<>(items));
    }

    //open a saved result in view mode (same as history)
    private void openSavedResult(HistoryItem item){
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

    //--------Tips Slides--------

    private void setupTips(View view){
        pagerTips = view.findViewById(R.id.pagerTips);
        layoutDots = view.findViewById(R.id.layoutDots);

        List<Tip> tips = Arrays.asList(
                //how to scan > sage
                new Tip(R.drawable.ic_nav_detect,
                        R.string.tip_scan_title, R.string.tip_scan_body,
                        com.google.android.material.R.attr.colorSecondaryContainer,
                        com.google.android.material.R.attr.colorOnSecondaryContainer),
                //chilli tip > light chilli red
                new Tip(R.drawable.ic_chilli,
                        R.string.tip_chilli_title, R.string.tip_chilli_body,
                        com.google.android.material.R.attr.colorTertiaryContainer,
                        com.google.android.material.R.attr.colorOnTertiaryContainer),
                //premium > soft neutral
                new Tip(R.drawable.ic_nav_premium,
                        R.string.tip_premium_title, R.string.tip_premium_body,
                        com.google.android.material.R.attr.colorSurfaceVariant,
                        com.google.android.material.R.attr.colorOnSurfaceVariant)
        );

        pagerTips.setAdapter(new TipsAdapter(tips));

        //let the edge of next card peek in from the right
        View inner = pagerTips.getChildAt(0);
        if(inner instanceof RecyclerView){
            RecyclerView recycler = (RecyclerView) inner;
            recycler.setPadding(0, 0, dp(40), 0);
            recycler.setClipToPadding(false);
            recycler.setOverScrollMode(View.OVER_SCROLL_NEVER);
        }

        pagerTips.setOffscreenPageLimit(1);
        pagerTips.setPageTransformer(new MarginPageTransformer(dp(12)));

        //dots: create them, then update when the user swipes
        createDots(tips.size());
        updateDots(0);
        pagerTips.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position){
                updateDots(position);
            }
        });
    }

    //adds one small dot per slide
    private void createDots(int count){
        layoutDots.removeAllViews();
        for(int i = 0; i < count; i++){
            View dot = new View(requireContext());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(6), dp(6));
            if(i > 0) params.setMarginStart(dp(5));
            dot.setLayoutParams(params);
            layoutDots.addView(dot);
        }
    }

    //current slide's dot > short green bar, others > small grey dots
    private void updateDots(int selected){
        int activeColor = MaterialColors.getColor(layoutDots, com.google.android.material.R.attr.colorPrimary);
        int inactiveColor = MaterialColors.getColor(layoutDots, com.google.android.material.R.attr.colorOutlineVariant);

        for(int i = 0; i < layoutDots.getChildCount(); i++){
            View dot = layoutDots.getChildAt(i);
            boolean active = (i == selected);

            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(dp(3));
            shape.setColor(active ? activeColor : inactiveColor);
            dot.setBackground(shape);

            ViewGroup.LayoutParams params = dot.getLayoutParams();
            params.width = active ? dp(14) : dp(6);
            dot.setLayoutParams(params);
        }
    }

    //converts dp to pixels for this phone's screen
    private int dp(int value){
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}