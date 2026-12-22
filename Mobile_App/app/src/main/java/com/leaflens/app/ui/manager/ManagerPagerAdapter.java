//date: 09_12_2026
//gives viewpager2 the page for each farm manager tab (swipe order = nav icon order)
//updated 22_12_2026: home tab shows ManagerDashboardFragment instead of the placeholder

package com.leaflens.app.ui.manager;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

public class ManagerPagerAdapter extends FragmentStateAdapter {

    //tab positions (same order as the 5 nav icons)
    public static final int TAB_HOME = 0;
    public static final int TAB_STAFF = 1;
    public static final int TAB_ALERTS = 2;
    public static final int TAB_RESULTS = 3;
    public static final int TAB_PROFILE = 4;
    public static final int TAB_COUNT = 5;

    public ManagerPagerAdapter(@NonNull FragmentActivity activity){
        super(activity);
    }

    //which page to show at each position
    @NonNull
    @Override
    public Fragment createFragment(int position){
        switch(position){
            case TAB_STAFF:
                return new ManagerStaffFragment();
            case TAB_ALERTS:
                return new ManagerAlertsFragment();
            case TAB_RESULTS:
                return new ManagerResultsFragment();
            case TAB_PROFILE:
                return new ManagerProfileFragment();
            case TAB_HOME:
            default:
                return new ManagerDashboardFragment();
        }
    }

    //number of tabs
    @Override
    public int getItemCount(){
        return TAB_COUNT;
    }
}