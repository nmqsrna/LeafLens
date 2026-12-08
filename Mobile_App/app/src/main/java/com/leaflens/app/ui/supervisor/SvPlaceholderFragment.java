//date: 09_12_2026
//simple page for supervisor tabs not built yet (shows tab title + coming soon)

package com.leaflens.app.ui.supervisor;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;

import com.leaflens.app.R;

public class SvPlaceholderFragment extends Fragment {

    //key for the title passed into this page
    private static final String ARG_TITLE = "arg_title";

    public SvPlaceholderFragment(){
        super(R.layout.fragment_sv_placeholder);
    }

    //create a page with a title (e.g. R.string.sv_tab_alerts)
    public static SvPlaceholderFragment newInstance(@StringRes int titleRes){
        SvPlaceholderFragment fragment = new SvPlaceholderFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_TITLE, titleRes);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState){
        super.onViewCreated(view, savedInstanceState);

        //show the tab title
        int titleRes = requireArguments().getInt(ARG_TITLE, R.string.sv_tab_home);
        TextView tvTitle = view.findViewById(R.id.tvSvPageTitle);
        tvTitle.setText(titleRes);
    }
}