//date: 23_12_2026
//farm manager main screen: pages + light bottom bar (home, staff, alerts, results, profile)
//same style as the grower bar in MainActivity

package com.leaflens.app.ui.manager;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.leaflens.app.R;
import com.leaflens.app.ui.auth.LoginActivity;
import com.leaflens.app.utils.SessionManager;

public class ManagerHomeActivity extends AppCompatActivity {

    //page fade speed (ms)
    private static final long PAGE_FADE_MS = 180;

    //same order as ManagerPagerAdapter tab positions
    private static final int[] TABS = {
            R.id.navMgrHome, R.id.navMgrStaff, R.id.navMgrAlerts,
            R.id.navMgrResults, R.id.navMgrProfile};
    private static final int[] TAB_ICONS = {
            R.id.icMgrHome, R.id.icMgrStaff, R.id.icMgrAlerts,
            R.id.icMgrResults, R.id.icMgrProfile};
    private static final int[] TAB_NAMES = {
            R.id.tvMgrHome, R.id.tvMgrStaff, R.id.tvMgrAlerts,
            R.id.tvMgrResults, R.id.tvMgrProfile};

    private ViewPager2 pagerMgr;
    private SessionManager session;

    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);

        //1. only a logged in farm manager can open this screen
        session = new SessionManager(this);
        if(!session.isLoggedIn() || !session.isManager()){
            goToLogin();
            return;
        }

        //2. show the screen
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_manager_home);

        //3. set up pages and tabs
        pagerMgr = findViewById(R.id.pagerMgr);
        applyWindowInsets();
        setupPager();
        setupTabClicks();
    }

    //--------setup--------

    //pages start below the status bar, tabs sit above the phone's navigation buttons
    private void applyWindowInsets(){
        View navRow = findViewById(R.id.layoutMgrNavRow);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            pagerMgr.setPadding(bars.left, bars.top, bars.right, 0);
            navRow.setPadding(bars.left, 0, bars.right, bars.bottom);   //white continues behind the phone's buttons
            return insets;
        });
    }

    private void setupPager(){
        pagerMgr.setAdapter(new ManagerPagerAdapter(this));
        pagerMgr.setOffscreenPageLimit(1);
        pagerMgr.setUserInputEnabled(false);   //no swipe: pages change by tapping tabs only

        //wait until android restores the last page (e.g. after a language change)
        pagerMgr.post(() -> updateTabs(pagerMgr.getCurrentItem()));
    }

    //tap a tab > switch page
    private void setupTabClicks(){
        for(int i = 0; i < TABS.length; i++){
            final int tab = i;
            findViewById(TABS[i]).setOnClickListener(v -> selectTab(tab));
        }
    }

    //--------switch tab--------

    private void selectTab(int tab){
        if(tab == pagerMgr.getCurrentItem()) return;   //already on this tab

        //a. page: jump without sliding, then fade in
        pagerMgr.setCurrentItem(tab, false);
        pagerMgr.setAlpha(0f);
        pagerMgr.animate().alpha(1f).setDuration(PAGE_FADE_MS).start();

        //b. tab colours change right away
        updateTabs(tab);
    }

    //selected tab > green icon and name, others > grey
    private void updateTabs(int selectedTab){
        View root = findViewById(R.id.main);
        int green = MaterialColors.getColor(root, android.R.attr.colorPrimary);
        int grey = MaterialColors.getColor(root,
                com.google.android.material.R.attr.colorOnSurfaceVariant);

        for(int i = 0; i < TABS.length; i++){
            boolean selected = (i == selectedTab);

            ImageView icon = findViewById(TAB_ICONS[i]);
            TextView name = findViewById(TAB_NAMES[i]);

            ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(selected ? green : grey));
            name.setTextColor(selected ? green : grey);
            name.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    //--------public helpers (used by tabs)--------

    //jump to a tab from inside a page (e.g. home > "view results")
    public void openTab(int tab){
        selectTab(tab);
    }

    //staff to preselect in alerts tab (from results "send alert")
    private String pendingAlertUid;

    public void openAlertsFor(String staffUid){
        pendingAlertUid = staffUid;
        selectTab(ManagerPagerAdapter.TAB_ALERTS);
    }

    //alerts tab takes it once
    public String consumePendingAlertUid(){
        String uid = pendingAlertUid;
        pendingAlertUid = null;
        return uid;
    }

    //ask "log out?" before logging out (called by the profile tab)
    public void confirmLogout(){
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_logout_title)
                .setMessage(R.string.dialog_logout_message)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_logout, (dialog, which) -> {
                    session.logout();
                    goToLogin();
                })
                .show();
    }

    //open login and clear this screen from back stack
    private void goToLogin(){
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}