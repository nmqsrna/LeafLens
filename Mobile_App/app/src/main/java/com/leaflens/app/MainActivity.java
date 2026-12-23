//date: 23_12_2026
//staff main screen: pages (home, history, schedule, settings) + light bottom bar
//detect button opens the camera (action, not a page)

package com.leaflens.app;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.color.MaterialColors;
import com.leaflens.app.ui.auth.LoginActivity;
import com.leaflens.app.ui.detect.DetectActivity;
import com.leaflens.app.ui.history.HistoryFragment;
import com.leaflens.app.ui.home.HomeFragment;
import com.leaflens.app.ui.manager.ManagerHomeActivity;
import com.leaflens.app.ui.schedule.ScheduleFragment;
import com.leaflens.app.ui.settings.SettingsFragment;
import com.leaflens.app.utils.IntroDialogs;
import com.leaflens.app.utils.SessionManager;

public class MainActivity extends AppCompatActivity {

    //remember the selected tab after rotation or language change
    private static final String KEY_TAB = "selected_tab";

    //tabs that open a page (detect is an action, not a page)
    //the 3 lists below must stay in the same order
    private static final int[] PAGE_TABS = {
            R.id.nav_home, R.id.nav_history, R.id.nav_schedule, R.id.nav_settings};
    private static final int[] PAGE_ICONS = {
            R.id.icNavHome, R.id.icNavHistory, R.id.icNavSchedule, R.id.icNavSettings};
    private static final int[] PAGE_NAMES = {
            R.id.tvNavHome, R.id.tvNavHistory, R.id.tvNavSchedule, R.id.tvNavSettings};

    private int selectedTab = R.id.nav_home;

    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);

        //security: no valid session > back to login
        SessionManager session = new SessionManager(this);
        if(!session.isLoggedIn()){
            goToLogin();
            return;
        }

        //farm manager does not use staff screens > manager home
        if(session.isManager()){
            Intent intent = new Intent(this, ManagerHomeActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        applyWindowInsets();

        //page tabs: tap > show page
        for(int tabId : PAGE_TABS){
            findViewById(tabId).setOnClickListener(v -> selectTab(tabId));
        }

        //detect: the green button and its name both open the camera
        findViewById(R.id.btnNavDetect).setOnClickListener(v -> openCamera());
        findViewById(R.id.nav_detect).setOnClickListener(v -> openCamera());

        //back: any tab > home, on home > exit
        setupBackButton();

        if(savedInstanceState == null){
            showPage(R.id.nav_home, false);   //first launch > home
        }else{
            selectedTab = savedInstanceState.getInt(KEY_TAB, R.id.nav_home);   //page restored by android
        }

        updateTabs();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState){
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_TAB, selectedTab);
    }

    //--------tabs--------

    private void selectTab(int tabId){
        if(tabId == selectedTab) return;   //same tab again > no reload
        selectedTab = tabId;
        showPage(tabId, true);
        updateTabs();
    }

    //put the right page into the page area (fade when switching)
    private void showPage(int tabId, boolean fade){
        Fragment page;
        if(tabId == R.id.nav_history){
            page = new HistoryFragment();
        }else if(tabId == R.id.nav_schedule){
            page = new ScheduleFragment();
        }else if(tabId == R.id.nav_settings){
            page = new SettingsFragment();
        }else{
            page = new HomeFragment();
        }

        FragmentTransaction tx = getSupportFragmentManager()
                .beginTransaction()
                .setReorderingAllowed(true);
        if(fade){
            tx.setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out);
        }
        tx.replace(R.id.fragmentContainer, page).commit();
    }

    //selected tab > green icon and name, others > grey
    private void updateTabs(){
        View root = findViewById(R.id.main);
        int green = MaterialColors.getColor(root, android.R.attr.colorPrimary);
        int grey = MaterialColors.getColor(root,
                com.google.android.material.R.attr.colorOnSurfaceVariant);

        for(int i = 0; i < PAGE_TABS.length; i++){
            boolean selected = (PAGE_TABS[i] == selectedTab);

            ImageView icon = findViewById(PAGE_ICONS[i]);
            TextView name = findViewById(PAGE_NAMES[i]);

            ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(selected ? green : grey));
            name.setTextColor(selected ? green : grey);
            name.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    //switch tab from inside a page (e.g. home "see all" > history)
    public void openTab(int tabId){
        selectTab(tabId);
    }

    //camera (intro dialog first time)
    private void openCamera(){
        IntroDialogs.showCameraIntro(this, () ->
                startActivity(new Intent(this, DetectActivity.class)));
    }

    //--------layout helpers--------

    //page below the status bar, tabs above the phone's navigation buttons
    private void applyWindowInsets(){
        View container = findViewById(R.id.fragmentContainer);
        View navRow = findViewById(R.id.layoutNavRow);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            container.setPadding(bars.left, bars.top, bars.right, 0);
            navRow.setPadding(bars.left, 0, bars.right, bars.bottom);   //white continues behind the phone's buttons
            return insets;
        });
    }

    //from any tab, back returns to home, on home back exits the app
    private void setupBackButton(){
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed(){
                if(selectedTab != R.id.nav_home){
                    selectTab(R.id.nav_home);
                }else{
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    private void goToLogin(){
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}