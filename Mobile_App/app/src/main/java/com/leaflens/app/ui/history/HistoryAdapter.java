//date: 09_12_2026
//puts each saved result into an item_history card (photo from this phone)

package com.leaflens.app.ui.history;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.leaflens.app.R;
import com.leaflens.app.detection.ConditionInformation;
import com.leaflens.app.utils.ScanStorage;

import java.io.File;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.HistoryViewHolder> {

    //what the history tab does on tap / delete
    public interface Listener {
        void onOpen(HistoryItem item);
        void onDelete(HistoryItem item);
    }

    private final List<HistoryItem> items = new ArrayList<>();
    private final Listener listener;
    private final boolean showDelete;   //false on home (recent scans), true in history

    public HistoryAdapter(Listener listener){
        this(listener, true);
    }

    public HistoryAdapter(Listener listener, boolean showDelete){
        this.listener = listener;
        this.showDelete = showDelete;
    }

    public void submit(List<HistoryItem> newItems){
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public HistoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType){
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_history, parent, false);
        return new HistoryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull HistoryViewHolder holder, int position){
        holder.bind(items.get(position), listener);
        holder.btnDelete.setVisibility(showDelete ? View.VISIBLE : View.GONE);    }

    @Override
    public int getItemCount(){
        return items.size();
    }

    //--------one card--------

    static class HistoryViewHolder extends RecyclerView.ViewHolder {
        private final ImageView ivPhoto;
        private final TextView tvName, tvRowTime, tvTag, tvConfidence;
        final View btnDelete;   //adapter hides it on home

        HistoryViewHolder(@NonNull View itemView){
            super(itemView);
            ivPhoto = itemView.findViewById(R.id.ivHistoryPhoto);
            tvName = itemView.findViewById(R.id.tvHistoryName);
            tvRowTime = itemView.findViewById(R.id.tvHistoryRowTime);
            tvTag = itemView.findViewById(R.id.tvHistoryTag);
            tvConfidence = itemView.findViewById(R.id.tvHistoryConfidence);
            btnDelete = itemView.findViewById(R.id.btnHistoryDelete);
        }

        void bind(HistoryItem item, Listener listener){
            Context context = itemView.getContext();
            ConditionInformation info = ConditionInformation.fromKey(item.diseaseKey);

            //name (EN/BM)
            tvName.setText(info != null ? context.getString(info.nameRes) : item.diseaseKey);

            //"Row B3 · 9 Dec 2026, 5:12 pm"
            Locale locale = context.getResources().getConfiguration().getLocales().get(0);
            String time = item.createdAt == null ? "-"
                    : DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
                    .format(item.createdAt);
            tvRowTime.setText(context.getString(R.string.history_row_time, item.row, time));

            //disease (red) / healthy (green) tag
            boolean healthy = info != null && info.healthy;
            tvTag.setText(healthy ? R.string.tag_healthy : R.string.tag_disease);
            tvTag.setTextColor(ContextCompat.getColor(context, healthy ? R.color.sv_green : R.color.sv_red));
            ViewCompat.setBackgroundTintList(tvTag, ColorStateList.valueOf(
                    ContextCompat.getColor(context, healthy ? R.color.sv_green_soft : R.color.sv_red_soft)));

            //"94%" or "waiting to upload"
            tvConfidence.setText(item.pending
                    ? context.getString(R.string.history_pending)
                    : Math.round(item.confidence * 100) + "%");

            showPhoto(context, item.id);

            itemView.setOnClickListener(v -> listener.onOpen(item));
            btnDelete.setOnClickListener(v -> listener.onDelete(item));
        }

        //small version of the photo saved on this phone (chilli icon if not on this phone)
        private void showPhoto(Context context, String id){
            File file = ScanStorage.photoFile(context, id);
            Bitmap bitmap = null;
            if(file.exists()){
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = 4;   //720px > 180px: enough for a 64dp thumbnail
                bitmap = BitmapFactory.decodeFile(file.getAbsolutePath(), options);
            }

            if(bitmap != null){
                ivPhoto.setScaleType(ImageView.ScaleType.CENTER_CROP);
                ivPhoto.setImageBitmap(bitmap);
            }else{
                ivPhoto.setScaleType(ImageView.ScaleType.CENTER);
                ivPhoto.setImageResource(R.drawable.ic_chilli);
            }
        }
    }
}