//date: 11_12_2026
//staff main screen: pages (home, history, settings) + floating pill bar
//detect tab opens the camera (action, not a page)

package com.leaflens.app;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;

import com.leaflens.app.ui.auth.LoginActivity;
import com.leaflens.app.ui.detect.DetectActivity;
import com.leaflens.app.ui.history.HistoryFragment;
import com.leaflens.app.ui.home.HomeFragment;
import com.leaflens.app.ui.manager.ManagerHomeActivity;
import com.leaflens.app.ui.settings.SettingsFragment;
import com.leaflens.app.utils.IntroDialogs;
import com.leaflens.app.utils.SessionManager;

public class MainActivity extends AppCompatActivity {

    //remember the selected tab after rotation or language change
    private static final String KEY_TAB = "selected_tab";

    //tabs that open a page (detect is an action, not a page)
    private static final int[] PAGE_TABS = {R.id.nav_home, R.id.nav_history, R.id.nav_settings};
    private static final int[] PAGE_ICONS = {R.id.icNavHome, R.id.icNavHistory, R.id.icNavSettings};

    private View navIndicator;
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

        //supervisor does not use staff screens > supervisor home
        if(session.isSupervisor()){
            Intent intent = new Intent(this, ManagerHomeActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        applyWindowInsets();

        navIndicator = findViewById(R.id.navIndicator);

        //page tabs: tap > show page
        for(int tabId : PAGE_TABS){
            findViewById(tabId).setOnClickListener(v -> selectTab(tabId));
        }

        //detect tab > camera (intro dialog first time)
        findViewById(R.id.nav_detect).setOnClickListener(v ->
                IntroDialogs.showCameraIntro(this, () ->
                        startActivity(new Intent(this, DetectActivity.class))));

        //back: any tab > home, on home > exit
        setupBackButton();

        if(savedInstanceState == null){
            showPage(R.id.nav_home, false);   //first launch > home
        }else{
            selectedTab = savedInstanceState.getInt(KEY_TAB, R.id.nav_home);   //page restored by android
        }

        updateIcons();
        //place the highlight once the bar has its size
        navIndicator.post(() -> moveIndicator(false));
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
        moveIndicator(true);
        updateIcons();
    }

    //put the right page into the page area (fade when switching)
    private void showPage(int tabId, boolean fade){
        Fragment page;
        if(tabId == R.id.nav_history){
            page = new HistoryFragment();
        }else if(tabId == R.id.nav_settings){
            page = new SettingsFragment();
        }else{
            page = new HomeFragment();
        }

        androidx.fragment.app.FragmentTransaction tx = getSupportFragmentManager()
                .beginTransaction()
                .setReorderingAllowed(true);
        if(fade){
            tx.setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out);
        }
        tx.replace(R.id.fragmentContainer, page).commit();
    }

    //only the white square slides (centred on the selected icon), the page itself fades
    private void moveIndicator(boolean animate){
        View tab = findViewById(selectedTab);
        if(tab == null || tab.getWidth() == 0) return;

        float x = tab.getLeft() + (tab.getWidth() - navIndicator.getWidth()) / 2f;

        if(animate){
            navIndicator.animate()
                    .translationX(x)
                    .setDuration(280)   //same speed as the supervisor bar
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }else{
            navIndicator.setTranslationX(x);
        }
    }

    //selected icon > dark (on white square), others > soft grey (same as supervisor bar)
    private void updateIcons(){
        int dark = ContextCompat.getColor(this, R.color.sv_dark);
        int grey = ContextCompat.getColor(this, R.color.sv_nav_icon);
        for(int i = 0; i < PAGE_TABS.length; i++){
            ImageView icon = findViewById(PAGE_ICONS[i]);
            boolean selected = (PAGE_TABS[i] == selectedTab);
            ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(selected ? dark : grey));
        }
    }

    //switch tab from inside a page (e.g. home "see all" > history)
    public void openTab(int tabId){
        selectTab(tabId);
    }

    //--------layout helpers--------

    //page below the status bar, pill above the phone's navigation buttons
    private void applyWindowInsets(){
        View container = findViewById(R.id.fragmentContainer);
        View pill = findViewById(R.id.cardNavPill);
        int baseMargin = Math.round(6 * getResources().getDisplayMetrics().density);   //small gap above the phone's buttons

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            container.setPadding(bars.left, bars.top, bars.right, 0);

            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) pill.getLayoutParams();
            params.bottomMargin = baseMargin + bars.bottom;
            pill.setLayoutParams(params);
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