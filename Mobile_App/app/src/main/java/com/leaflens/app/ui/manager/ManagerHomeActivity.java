//date: 09_12_2026
//updated: page no longer slides; only the nav highlight slides (page fades in)

package com.leaflens.app.ui.manager;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.leaflens.app.R;
import com.leaflens.app.ui.auth.LoginActivity;
import com.leaflens.app.utils.SessionManager;

public class ManagerHomeActivity extends AppCompatActivity {

    //animation speed (ms)
    private static final long INDICATOR_MS = 280;
    private static final long PAGE_FADE_MS = 180;

    //views
    private ViewPager2 pagerSv;
    private MaterialCardView cardSvNav, viewNavIndicator;
    private FrameLayout layoutSvNav;
    private ImageView[] navIcons;

    private SessionManager session;

    //icon colours
    private int colorSelected, colorUnselected;

    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);

        //1. only a logged in supervisor can open this screen
        session = new SessionManager(this);
        if(!session.isLoggedIn() || !session.isSupervisor()){
            goToLogin();
            return;
        }

        //2. show the screen
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_supervisor_home);

        //3. connect views and set up tabs
        bindViews();
        applyWindowInsets();
        setupPager();
        setupNavClicks();
    }

    //--------setup--------

    private void bindViews(){
        pagerSv = findViewById(R.id.pagerSv);
        cardSvNav = findViewById(R.id.cardSvNav);
        layoutSvNav = findViewById(R.id.layoutSvNav);
        viewNavIndicator = findViewById(R.id.viewNavIndicator);

        //same order as SvPagerAdapter tab positions
        navIcons = new ImageView[]{
                findViewById(R.id.navSvHome),
                findViewById(R.id.navSvStaff),
                findViewById(R.id.navSvAlerts),
                findViewById(R.id.navSvResults),
                findViewById(R.id.navSvProfile)
        };

        colorSelected = ContextCompat.getColor(this, R.color.sv_dark);
        colorUnselected = ContextCompat.getColor(this, R.color.sv_nav_icon);
    }

    //pages start below status bar, nav floats above the system nav bar
    private void applyWindowInsets(){
        View root = findViewById(R.id.main);
        ViewGroup.MarginLayoutParams navParams =
                (ViewGroup.MarginLayoutParams) cardSvNav.getLayoutParams();
        int baseBottomMargin = navParams.bottomMargin;   //6dp from layout (same as staff bar)

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());

            pagerSv.setPadding(bars.left, bars.top, bars.right, 0);

            navParams.bottomMargin = baseBottomMargin + bars.bottom;
            cardSvNav.setLayoutParams(navParams);
            return insets;
        });
    }

    private void setupPager(){
        pagerSv.setAdapter(new ManagerPagerAdapter(this));
        pagerSv.setOffscreenPageLimit(1);
        pagerSv.setUserInputEnabled(false);   //no swipe: pages change by tapping icons only

        //first draw: wait until nav has its width, then place highlight (no animation)
        layoutSvNav.post(() -> {
            int current = pagerSv.getCurrentItem();
            viewNavIndicator.setTranslationX(indicatorX(current));
            updateIconColors(current);
        });
    }

    //tap an icon > switch page
    private void setupNavClicks(){
        for(int i = 0; i < navIcons.length; i++){
            final int tab = i;
            navIcons[i].setOnClickListener(v -> selectTab(tab));
        }
    }

    //--------switch tab--------

    //page switches in place (soft fade), only the white square slides
    private void selectTab(int tab){
        if(tab == pagerSv.getCurrentItem()) return;   //already on this tab

        //a. page: jump without sliding, then fade in
        pagerSv.setCurrentItem(tab, false);
        pagerSv.setAlpha(0f);
        pagerSv.animate().alpha(1f).setDuration(PAGE_FADE_MS).start();

        //b. icon colours change right away
        updateIconColors(tab);

        //c. white square slides to the new icon
        viewNavIndicator.animate()
                .translationX(indicatorX(tab))
                .setDuration(INDICATOR_MS)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    //x position of the white square for a tab (centred in its slot)
    private float indicatorX(int tab){
        int usableWidth = layoutSvNav.getWidth()
                - layoutSvNav.getPaddingStart() - layoutSvNav.getPaddingEnd();
        float slotWidth = usableWidth / (float) ManagerPagerAdapter.TAB_COUNT;
        float centerGap = (slotWidth - viewNavIndicator.getWidth()) / 2f;
        return tab * slotWidth + centerGap;
    }

    //selected icon dark (on white square), others light grey
    private void updateIconColors(int selected){
        for(int i = 0; i < navIcons.length; i++){
            int color = (i == selected) ? colorSelected : colorUnselected;
            ImageViewCompat.setImageTintList(navIcons[i], ColorStateList.valueOf(color));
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

    //ask "log out?" before logging out (profile tab will call this)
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