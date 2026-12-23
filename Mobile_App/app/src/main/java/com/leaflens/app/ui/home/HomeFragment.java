//date: 07_12_2026
//updated 09_12_2026: recent scans shows newest 3 saved results (tap > view, see all > history)
//updated 11_12_2026: alerts from supervisor open in a notifications pop-up from the avatar (FR-021)

package com.leaflens.app.ui.home;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.MarginPageTransformer;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.WriteBatch;
import com.leaflens.app.MainActivity;
import com.leaflens.app.R;
import com.leaflens.app.ui.detect.DetectActivity;
import com.leaflens.app.ui.detect.GalleryFlow;
import com.leaflens.app.ui.detect.ScanResultActivity;
import com.leaflens.app.ui.history.HistoryAdapter;
import com.leaflens.app.ui.history.HistoryItem;
import com.leaflens.app.utils.IntroDialogs;
import com.leaflens.app.utils.SessionManager;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class HomeFragment extends Fragment {

    //how many results to show on home
    private static final int RECENT_LIMIT = 3;

    //how many alerts to show in the pop-up
    private static final int NOTIF_LIMIT = 20;

    //pop-up opens by itself once per app launch (per user), only if there are unread alerts
    private static String autoOpenedFor = null;

    //photo picker (android's own picker: no storage permission needed)
    private final ActivityResultLauncher<PickVisualMediaRequest> pickPhoto =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if(uri != null) GalleryFlow.check(requireContext(), uri, this::launchPicker);
            });

    private TextView tvGreeting, tvUserName, tvAvatarInitial;

    private ViewPager2 pagerTips;
    private LinearLayout layoutDots;

    //tips move to the next card by themselves
    private static final long TIP_DELAY_MS = 5000;   //5 seconds
    private final Runnable autoSlide = () -> {
        int next = (pagerTips.getCurrentItem() + 1) % layoutDots.getChildCount();   //after the last > first
        pagerTips.setCurrentItem(next, true);
    };
    //recent scans
    private RecyclerView recyclerRecent;
    private View cardEmptyRecent, btnSeeAll;
    private HistoryAdapter recentAdapter;
    private ListenerRegistration recentListener;

    //notifications: alerts from supervisor (FR-021)
    private View viewAvatarBadge;
    private ListenerRegistration alertListener;
    private final List<DocumentSnapshot> alerts = new ArrayList<>();
    private AlertDialog notifDialog;
    private LinearLayout notifList;
    private View notifEmpty;
    private Button btnMarkAll;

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

        //scan card buttons: scan now > camera, upload > gallery
        view.findViewById(R.id.btnScanNow).setOnClickListener(v ->
                IntroDialogs.showCameraIntro(requireContext(), this::openCamera));
        view.findViewById(R.id.btnUpload).setOnClickListener(v ->
                IntroDialogs.showGalleryIntro(requireContext(), this::launchPicker));

        setupTips(view);
        setupRecentScans(view);
        setupNotifications(view);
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
        if(notifDialog != null){
            notifDialog.dismiss();
            notifDialog = null;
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

    //open the photo picker (images only)
    private void launchPicker(){
        pickPhoto.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build());
    }

    private void openCamera(){
        startActivity(new Intent(requireContext(), DetectActivity.class));
    }

    //--------Notifications: alerts from supervisor (FR-021)--------

    private void setupNotifications(View view){
        viewAvatarBadge = view.findViewById(R.id.viewAvatarBadge);
        view.findViewById(R.id.cardAvatar).setOnClickListener(v -> showNotifications());

        String uid = new SessionManager(requireContext()).getUid();
        if(uid == null) return;

        //all my alerts, live (rules: staff can only read alerts sent to them)
        alertListener = FirebaseFirestore.getInstance()
                .collection("alerts")
                .whereEqualTo("growerId", uid)
                .addSnapshotListener((snapshot, error) -> {
                    if(!isAdded() || error != null || snapshot == null) return;

                    alerts.clear();
                    alerts.addAll(snapshot.getDocuments());
                    Collections.sort(alerts, (a, b) -> Long.compare(timeOf(b), timeOf(a)));   //newest first

                    //red dot on the avatar while something is unread
                    int unread = unreadCount();
                    viewAvatarBadge.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);

                    if(notifDialog != null && notifDialog.isShowing()){
                        fillNotifications();   //pop-up is open: update it live
                    }else if(unread > 0 && !uid.equals(autoOpenedFor)){
                        autoOpenedFor = uid;   //open by itself only once per app launch
                        showNotifications();
                    }
                });
    }

    //small pop-up near the top (under the avatar), not a full screen
    private void showNotifications(){
        if(!isAdded()) return;
        if(notifDialog != null && notifDialog.isShowing()) return;

        View content = LayoutInflater.from(requireContext()).inflate(R.layout.popup_notifications, null);
        notifList = content.findViewById(R.id.layoutNotifList);
        notifEmpty = content.findViewById(R.id.tvNotifEmpty);
        btnMarkAll = content.findViewById(R.id.btnNotifMarkAll);
        btnMarkAll.setOnClickListener(v -> markAllRead());

        notifDialog = new MaterialAlertDialogBuilder(requireContext())
                .setView(content)
                .create();

        Window window = notifDialog.getWindow();
        if(window != null){
            window.setGravity(Gravity.TOP);
            WindowManager.LayoutParams params = window.getAttributes();
            params.y = dp(56);   //just below the header
            window.setAttributes(params);
        }

        fillNotifications();
        notifDialog.show();
    }

    //one row per alert: red dot if unread, message, time
    private void fillNotifications(){
        if(notifList == null) return;
        notifList.removeAllViews();
        notifEmpty.setVisibility(alerts.isEmpty() ? View.VISIBLE : View.GONE);
        btnMarkAll.setEnabled(unreadCount() > 0);

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        int shown = Math.min(alerts.size(), NOTIF_LIMIT);
        for(int i = 0; i < shown; i++){
            DocumentSnapshot doc = alerts.get(i);
            boolean read = isRead(doc);

            View row = inflater.inflate(R.layout.item_notification, notifList, false);
            String message = doc.getString("message");
            TextView tvMessage = row.findViewById(R.id.tvNotifMessage);
            tvMessage.setText(message != null ? message : "");
            tvMessage.setAlpha(read ? 0.6f : 1f);
            ((TextView) row.findViewById(R.id.tvNotifTime)).setText(formatTime(timeOf(doc)));
            row.findViewById(R.id.viewNotifDot).setVisibility(read ? View.INVISIBLE : View.VISIBLE);

            //tap an unread alert > mark as read (supervisor sees "read")
            if(!read) row.setOnClickListener(v -> markRead(doc.getId()));

            notifList.addView(row);
        }
    }

    private void markRead(String alertId){
        //rules: staff can only change "read" to true on their own alerts
        FirebaseFirestore.getInstance().collection("alerts")
                .document(alertId).update("isRead", true);
        //the live listener refreshes the pop-up and the red dot
    }

    private void markAllRead(){
        WriteBatch batch = FirebaseFirestore.getInstance().batch();
        int count = 0;
        for(DocumentSnapshot doc : alerts){
            if(!isRead(doc)){
                batch.update(doc.getReference(), "isRead", true);
                count++;
            }
        }
        if(count > 0) batch.commit();
    }

    private int unreadCount(){
        int count = 0;
        for(DocumentSnapshot doc : alerts){
            if(!isRead(doc)) count++;
        }
        return count;
    }

    private boolean isRead(DocumentSnapshot doc){
        Boolean read = doc.getBoolean("isRead");
        return read != null && read;
    }

    private long timeOf(DocumentSnapshot doc){
        Timestamp ts = doc.getTimestamp("dateTime", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
        return ts != null ? ts.toDate().getTime() : 0;
    }

    private String formatTime(long millis){
        if(millis == 0) return "";
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
                .format(new Date(millis));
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
                .collection("detectionRecords")
                .whereEqualTo("growerId", uid)
                .addSnapshotListener(MetadataChanges.INCLUDE, (snapshot, error) -> {
                    if(!isAdded() || error != null || snapshot == null) return;

                    List<HistoryItem> items = new ArrayList<>();
                    for(DocumentSnapshot doc : snapshot.getDocuments()){
                        items.add(HistoryItem.fromDoc(doc));
                    }

                    //newest first (no date goes to the bottom), keep only the top 3
                    Collections.sort(items, (a, b) -> {
                        if(a.createdAt == null && b.createdAt == null) return 0;
                        if(a.createdAt == null) return 1;
                        if(b.createdAt == null) return -1;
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
                //save with farm row > soft neutral
                new Tip(R.drawable.ic_nav_history,
                        R.string.tip_row_title, R.string.tip_row_body,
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

            @Override
            public void onPageScrollStateChanged(int state){
                if(state == ViewPager2.SCROLL_STATE_DRAGGING){
                    stopAutoSlide();    //user is swiping > wait
                }else if(state == ViewPager2.SCROLL_STATE_IDLE && isResumed()){
                    startAutoSlide();   //card stopped > count 5 seconds again
                }
            }
        });
    }

    private void startAutoSlide(){
        stopAutoSlide();   //never two timers at once
        pagerTips.postDelayed(autoSlide, TIP_DELAY_MS);
    }

    private void stopAutoSlide(){
        pagerTips.removeCallbacks(autoSlide);
    }

    //home is showing > start, user leaves home > stop
    @Override
    public void onResume(){
        super.onResume();
        startAutoSlide();
    }

    @Override
    public void onPause(){
        super.onPause();
        stopAutoSlide();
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