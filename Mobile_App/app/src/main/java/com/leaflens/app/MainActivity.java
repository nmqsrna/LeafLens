package com.leaflens.app;
import com.leaflens.app.ui.detect.DetectActivity;
import com.leaflens.app.ui.home.HomeFragment;
import com.leaflens.app.ui.history.HistoryFragment;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;


import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.leaflens.app.ui.auth.LoginActivity;
import com.leaflens.app.ui.common.PlaceholderFragment;
import com.leaflens.app.ui.settings.SettingsFragment;
import com.leaflens.app.utils.IntroDialogs;
import com.leaflens.app.utils.SessionManager;

public class MainActivity extends AppCompatActivity {

    private BottomNavigationView bottomNav;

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
            Intent intent = new Intent(this, com.leaflens.app.ui.supervisor.SupervisorHomeActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        applyWindowInsets();

        bottomNav = findViewById(R.id.bottomNav);


        // The bar already leaves room for the phone's navigation buttons,
        // so stop the tabs inside it from adding the same space again
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav, (v, insets) -> insets);

        FloatingActionButton btnDetect = findViewById(R.id.btnDetect);

        //tab tapped > show page
        bottomNav.setOnItemSelectedListener(item -> {
            showTab(item.getItemId());
            return true;
        });

        //same tab tapped again > do nothing = no reload
        bottomNav.setOnItemReselectedListener(item -> { });

        //detect button > camera screen comes in a later step
        btnDetect.setOnClickListener(v ->
                IntroDialogs.showCameraIntro(this, () ->
                        startActivity(new Intent(this, DetectActivity.class))));

        //back button  got to home first then exit
        setupBackButton();

        //finish launch > open home
        //after rotation or lang change > android store the last tab by itself
        if (savedInstanceState == null) {
            showTab(R.id.nav_home);
        }
    }

    //put right page into page area
    private  void showTab(int itemId){
        Fragment page;

        if(itemId == R.id.nav_history){
            page = new HistoryFragment();
        }else if(itemId == R.id.nav_premium){
            page = PlaceholderFragment.newInstance(R.string.nav_premium, R.drawable.ic_nav_premium);
        }else if(itemId == R.id.nav_settings){
            page = new SettingsFragment();
        } else {
            page = new HomeFragment();
        }

        getSupportFragmentManager()
                .beginTransaction()
                .setReorderingAllowed(true)
                .replace(R.id.fragmentContainer, page)
                .commit();
    }

    //switch tab from inside a page (e.g. home "see all" > history)
    public void openTab(int itemId){
        bottomNav.setSelectedItemId(itemId);
    }

    //keep page content below status bar (clock, batt)
    private void applyWindowInsets(){
        View container = findViewById(R.id.fragmentContainer);
        ViewCompat.setOnApplyWindowInsetsListener(container, (v,insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, 0);
            return insets;
        });
    }

    //from any tab, back return to home, on home back exits the app
    private void setupBackButton(){
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if(bottomNav.getSelectedItemId() != R.id.nav_home){
                    bottomNav.setSelectedItemId(R.id.nav_home);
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