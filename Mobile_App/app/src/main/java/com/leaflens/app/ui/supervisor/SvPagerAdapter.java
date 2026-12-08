//date: 09_12_2026
//gives viewpager2 the page for each supervisor tab (swipe order = nav icon order)

package com.leaflens.app.ui.supervisor;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import com.leaflens.app.R;

public class SvPagerAdapter extends FragmentStateAdapter {

    //tab positions (same order as the 5 nav icons)
    public static final int TAB_HOME = 0;
    public static final int TAB_STAFF = 1;
    public static final int TAB_ALERTS = 2;
    public static final int TAB_RESULTS = 3;
    public static final int TAB_PROFILE = 4;
    public static final int TAB_COUNT = 5;

    public SvPagerAdapter(@NonNull FragmentActivity activity){
        super(activity);
    }

    //which page to show at each position
    //(placeholders for now, real pages replace them step by step)
    @NonNull
    @Override
    public Fragment createFragment(int position){
        switch(position){
            case TAB_STAFF:
                return SvPlaceholderFragment.newInstance(R.string.sv_tab_staff);
            case TAB_ALERTS:
                return SvPlaceholderFragment.newInstance(R.string.sv_tab_alerts);
            case TAB_RESULTS:
                return SvPlaceholderFragment.newInstance(R.string.sv_tab_results);
            case TAB_PROFILE:
                return SvPlaceholderFragment.newInstance(R.string.sv_tab_profile);
            default:
                return SvPlaceholderFragment.newInstance(R.string.sv_tab_home);
        }
    }

    //number of tabs
    @Override
    public int getItemCount(){
        return TAB_COUNT;
    }
}