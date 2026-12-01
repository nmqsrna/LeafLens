package com.leaflens.app.ui.home;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.MarginPageTransformer;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.color.MaterialColors;

import java.util.Arrays;
import java.util.List;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.CalendarView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.leaflens.app.R;
import com.leaflens.app.data.AppDatabase;
import com.leaflens.app.data.User;
import com.leaflens.app.ui.detect.DetectActivity;
import com.leaflens.app.utils.IntroDialogs;
import com.leaflens.app.utils.SessionManager;
import com.leaflens.app.ui.auth.LoginActivity;
import com.leaflens.app.ui.common.PlaceholderFragment;
import com.leaflens.app.ui.home.HomeFragment;
import com.leaflens.app.ui.settings.SettingsFragment;
import com.leaflens.app.utils.SessionManager;
import org.w3c.dom.Text;

import java.util.Calendar;
import java.util.Locale;

public class HomeFragment extends Fragment {

    private TextView tvGreeting, tvUserName, tvAvatarInitial;

    private ViewPager2 pagerTips;
    private LinearLayout layoutDots;

    public HomeFragment(){
        super(R.layout.fragment_home);
    }

    @Override
    public void onViewCreated (@NonNull View view, @Nullable Bundle savedInstanceState){
        super.onViewCreated(view, savedInstanceState);

        tvGreeting = view.findViewById(R.id.tvGreeting);
        tvUserName = view.findViewById(R.id.tvUserName);
        tvAvatarInitial = view.findViewById(R.id.tvAvatarInitial);

        tvGreeting.setText(greetingForNow());
        loadUserName();

        // Scan card buttons (camera and gallery screens come in later steps)
        view.findViewById(R.id.btnScanNow).setOnClickListener(v ->
                IntroDialogs.showCameraIntro(requireContext(), this::openCamera));
        view.findViewById(R.id.btnUpload).setOnClickListener(v ->
                IntroDialogs.showGalleryIntro(requireContext(), this::showComingSoon));


        setupTips(view);
    }

    //picks good morning, afternoon, evening > from the phone clock
    private int greetingForNow(){
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if(hour < 12) return R.string.greeting_morning;
        if(hour < 19) return R.string.greeting_afternoon;
        return R.string.greeting_evening;
    }

    //read the logged in user name from db ( bg thread)
    private void loadUserName(){
        int userId = new SessionManager(requireContext()).getUserId();

        AppDatabase.databaseExecutor.execute(() -> {
            User user = AppDatabase.getInstance(requireContext()).userDao().findById(userId);
            if (user == null) return;

            String firstName = firstNameOf(user.getFullName());

            Activity activity = getActivity();
            if(activity == null) return;
            activity.runOnUiThread(() -> {
                if(!isAdded()) return;
                tvUserName.setText(firstName);
                tvAvatarInitial.setText(firstName.substring(0,1).toUpperCase(Locale.ROOT));
            });
        });
    }

    // Nur Aliah binti Ahmad > Nur
    private String firstNameOf(String fullName){
        String trimmed = fullName.trim();
        if(trimmed.isEmpty()) return "?";
        return trimmed.split("\\s+")[0];
    }

    private void showComingSoon() {
        Toast.makeText(requireContext(), R.string.placeholder_coming_soon, Toast.LENGTH_SHORT).show();
    }

    private void openCamera() {
        startActivity(new Intent(requireContext(), DetectActivity.class));
    }

    //--------Tips Slides--------

    private void setupTips(View view){
        pagerTips = view.findViewById(R.id.pagerTips);
        layoutDots = view.findViewById(R.id.layoutDots);

        List<Tip> tips = Arrays.asList(
                new Tip(R.drawable.ic_nav_detect,
                        R.string.tip_scan_title, R.string.tip_scan_body,
                        com.google.android.material.R.attr.colorSecondaryContainer,
                        com.google.android.material.R.attr.colorOnSecondaryContainer),
                new Tip(R.drawable.ic_chilli,
                        R.string.tip_chilli_title, R.string.tip_chilli_body,
                        com.google.android.material.R.attr.colorSecondaryContainer,
                        com.google.android.material.R.attr.colorOnTertiaryContainer),
                new Tip(R.drawable.ic_nav_premium,
                        R.string.tip_premium_title, R.string.tip_premium_body,
                        com.google.android.material.R.attr.colorSurfaceVariant,
                        com.google.android.material.R.attr.colorOnSurfaceVariant)
        );

        pagerTips.setAdapter(new TipsAdapter(tips));

        //let the edge of next card peel in from the right
        View inner = pagerTips.getChildAt(0);
        if(inner instanceof RecyclerView){
            RecyclerView recycler = (RecyclerView) inner;
            recycler.setPadding(0, 0, dp(40), 0);
            recycler.setClipToPadding(false);
            recycler.setOverScrollMode(View.OVER_SCROLL_NEVER);
        }

        pagerTips.setOffscreenPageLimit(1);
        pagerTips.setPageTransformer(new MarginPageTransformer(dp(12)));

        //dots: create them, then update when user the user swipes,
        createDots(tips.size());
        updateDots(0);
        pagerTips.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                updateDots(position);
            }
        });
    }

    /** Adds one small dot per slide. */
    private void createDots(int count) {
        layoutDots.removeAllViews();
        for (int i = 0; i < count; i++) {
            View dot = new View(requireContext());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(6), dp(6));
            if (i > 0) params.setMarginStart(dp(5));
            dot.setLayoutParams(params);
            layoutDots.addView(dot);
        }
    }

    /** The current slide's dot becomes a short green bar; the others are small grey dots. */
    private void updateDots(int selected) {
        int activeColor = MaterialColors.getColor(layoutDots, com.google.android.material.R.attr.colorPrimary);
        int inactiveColor = MaterialColors.getColor(layoutDots, com.google.android.material.R.attr.colorOutlineVariant);

        for (int i = 0; i < layoutDots.getChildCount(); i++) {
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

    /** Converts dp to pixels for this phone's screen. */
    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
