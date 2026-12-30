//date: 09_12_2026
//supervisor profile tab: shows name, switch language EN/BM, log out

package com.leaflens.app.ui.manager;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.tabs.TabLayout;
import com.leaflens.app.R;
import com.leaflens.app.utils.NameUtils;
import com.leaflens.app.utils.SessionManager;

import java.util.Locale;

public class ManagerProfileFragment extends Fragment {

    private static final String LANG_ENGLISH = "en";
    private static final String LANG_MALAY = "ms";

    public ManagerProfileFragment(){
        super(R.layout.fragment_sv_profile);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState){
        super.onViewCreated(view, savedInstanceState);

        //1. name + initials (saved at login)
        String name = new SessionManager(requireContext()).getName();
        ((TextView) view.findViewById(R.id.tvSvProfileName)).setText(name);
        ((TextView) view.findViewById(R.id.tvSvProfileInitials)).setText(NameUtils.initials(name));

        //2. language toggle
        setupLanguageToggle(view.findViewById(R.id.toggleSvLanguage));

        //3. log out (asks "log out?" first)
        view.findViewById(R.id.btnSvLogout).setOnClickListener(v -> {
            if(getActivity() instanceof ManagerHomeActivity){
                ((ManagerHomeActivity) getActivity()).confirmLogout();
            }
        });
    }

    private void setupLanguageToggle(TabLayout toggle){
        //0 = EN, 1 = BM: show the language in use now
        int current = LANG_MALAY.equals(currentLanguage()) ? 1 : 0;
        toggle.selectTab(toggle.getTabAt(current));

        toggle.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab){
                String chosen = (tab.getPosition() == 1) ? LANG_MALAY : LANG_ENGLISH;
                if(!chosen.equals(currentLanguage())){
                    //app reloads in the new language (stays on this tab)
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
}