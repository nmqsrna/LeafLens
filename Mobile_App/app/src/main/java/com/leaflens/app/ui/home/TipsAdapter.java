package com.leaflens.app.ui.home;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.leaflens.app.R;

import org.w3c.dom.Text;

import java.util.List;

public class TipsAdapter extends RecyclerView.Adapter<TipsAdapter.TipViewHolder> {

    private final List<Tip> tips;

    public TipsAdapter(List<Tip> tips){
        this.tips = tips;
    }

    //create one empty card from item_tip.xml
    @NonNull
    @Override
    public TipViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_tip, parent, false);
        return new TipViewHolder(view);
    }

    //fill card at this position w tips
    @Override
    public void onBindViewHolder(@NonNull TipViewHolder holder, int position){
        holder.bind(tips.get(position));
    }

    //how many slides there are
    @Override
    public int getItemCount(){
        return tips.size();
    }

    //hold view one card so they found only once
    static class TipViewHolder extends RecyclerView.ViewHolder{

        private final MaterialCardView card;
        private final ImageView icon;
        private final TextView title;
        private final TextView body;

        TipViewHolder(@NonNull View itemView){
            super(itemView);
            card = itemView.findViewById(R.id.cardTip);
            icon = itemView.findViewById(R.id.imgTipIcon);
            title = itemView.findViewById(R.id.tvTipTitle);
            body = itemView.findViewById(R.id.tvTipBody);
        }

        void bind(Tip tip){

            //read real color from current theme > light / dark
            int background = MaterialColors.getColor(itemView, tip.backgroundAttr);
            int content = MaterialColors.getColor(itemView, tip.contentAttr);

            card.setCardBackgroundColor(background);

            icon.setImageResource(tip.iconRes);
            ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(content));

            title.setText(tip.titleRes);
            title.setTextColor(content);

            body.setText(tip.bodyRes);
            body.setTextColor(content);

        }
    }
}
