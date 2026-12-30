//date: 11_12_2026
//staff settings tab: account card (name, phone, role), language EN/BM, about, log out
//account details are read only (the farm supervisor manages accounts, UC-05)

package com.leaflens.app.ui.settings;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.tabs.TabLayout;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.FirebaseFirestore;
import com.leaflens.app.R;
import com.leaflens.app.ui.auth.LoginActivity;
import com.leaflens.app.utils.NameUtils;
import com.leaflens.app.utils.SessionManager;

import java.util.Locale;

public class SettingsFragment extends Fragment {

    private static final String LANG_ENGLISH = "en";
    private static final String LANG_MALAY = "ms";

    public SettingsFragment(){
        super(R.layout.fragment_settings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState){
        super.onViewCreated(view, savedInstanceState);

        SessionManager session = new SessionManager(requireContext());

        //1. name + initials (saved at login)
        String name = session.getName();
        ((TextView) view.findViewById(R.id.tvSettingsName)).setText(name);
        ((TextView) view.findViewById(R.id.tvSettingsInitials)).setText(NameUtils.initials(name));

        //2. phone (from my profile in firestore, also works offline from cache)
        loadPhone(view.findViewById(R.id.tvSettingsPhone), session.getUid());

        //3. language toggle (same as supervisor profile and login screen)
        setupLanguageToggle(view.findViewById(R.id.toggleSettingsLanguage));

        //4. app version
        ((TextView) view.findViewById(R.id.tvSettingsVersion))
                .setText(getString(R.string.settings_version, appVersion()));

        //5. log out (asks "log out?" first)
        view.findViewById(R.id.btnLogout).setOnClickListener(v -> confirmLogout());
    }

    //--------account--------

    //rules: staff can read their own profile only
    private void loadPhone(TextView tvPhone, @Nullable String uid){
        if(uid == null) return;
        FirebaseFirestore.getInstance().collection("users").document(uid).get()
                .addOnSuccessListener(doc -> {
                    if(!isAdded()) return;
                    String phone = doc.getString("phoneNumber");
                    if(phone != null && !phone.isEmpty()){
                        tvPhone.setText(phone);
                        tvPhone.setVisibility(View.VISIBLE);
                    }
                });
    }

    //--------language--------

    private void setupLanguageToggle(TabLayout toggle){
        //0 = EN, 1 = BM: show the language in use now
        int current = LANG_MALAY.equals(currentLanguage()) ? 1 : 0;
        toggle.selectTab(toggle.getTabAt(current));

        toggle.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab){
                String chosen = (tab.getPosition() == 1) ? LANG_MALAY : LANG_ENGLISH;
                if(!chosen.equals(currentLanguage())){
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(chosen));
                }
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab){ }

            @Override
            public void onTabReselected(TabLayout.Tab tab){ }
        });
    }

    //"en" or "ms"
    private String currentLanguage(){
        LocaleListCompat appLocales = AppCompatDelegate.getApplicationLocales();
        Locale locale = appLocales.isEmpty() ? Locale.getDefault() : appLocales.get(0);
        return (locale != null) ? locale.getLanguage() : LANG_ENGLISH;
    }

    //--------about--------

    //version name from the app itself (e.g. "1.0")
    private String appVersion(){
        try{
            return requireContext().getPackageManager()
                    .getPackageInfo(requireContext().getPackageName(), 0).versionName;
        }catch(Exception e){
            return "1.0";
        }
    }

    //--------log out--------

    private void confirmLogout(){
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_logout_title)
                .setMessage(R.string.dialog_logout_message)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_logout, (dialog, which) -> logout())
                .show();
    }

    //clears the session and returns to the login screen
    private void logout(){
        new SessionManager(requireContext()).logout();

        Intent intent = new Intent(requireContext(), LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        requireActivity().finish();
    }
}