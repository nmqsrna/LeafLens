package com.leaflens.app.ui.common;

import android.media.Image;
import android.os.Bundle;
import android.view.TextureView;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;

import com.leaflens.app.R;

public class PlaceholderFragment extends Fragment {

    private static final String ARG_TITLE = "arg_title";
    private static final String ARG_ICON = "arg_icon";

    public PlaceholderFragment(){
        super(R.layout.fragment_placeholder);
    }

    //create placeholder page w given title and icon
    public static PlaceholderFragment newInstance(@StringRes int titleRes, @DrawableRes int iconRes){
        PlaceholderFragment fragment = new PlaceholderFragment();
        Bundle args = new Bundle();

        args.putInt(ARG_TITLE, titleRes);
        args.putInt(ARG_ICON, iconRes);

        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState){
        super.onViewCreated(view, savedInstanceState);

        Bundle args = requireArguments();
        TextView tvTitle = view.findViewById(R.id.tvTitle);
        ImageView imgIcon = view.findViewById(R.id.imgIcon);

        tvTitle.setText(args.getInt(ARG_TITLE));
        imgIcon.setImageResource(args.getInt(ARG_ICON));
    }
}
