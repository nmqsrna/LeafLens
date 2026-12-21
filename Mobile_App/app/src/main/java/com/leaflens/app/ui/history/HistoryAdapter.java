//date: 09_12_2026
//puts each saved result into an item_history card (photo from this phone)
//updated 21_12_2026: history tab groups cards by day under a grey date bar (item_history_date),
//cards then show only row + time; home recent scans stays a plain list with date + time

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
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HistoryAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    //what the history tab does on tap / delete
    public interface Listener {
        void onOpen(HistoryItem item);
        void onDelete(HistoryItem item);
    }

    //two kinds of rows in the list
    private static final int TYPE_DATE = 0;   //grey date bar
    private static final int TYPE_CARD = 1;   //one saved result

    //each row is either a String (date bar text) or a HistoryItem (card)
    private final List<Object> rows = new ArrayList<>();
    private final Listener listener;
    private final boolean showDelete;    //false on home (recent scans), true in history
    private final boolean groupByDate;   //true in history: date bars + time only on cards

    //history tab: delete button + date bars
    public HistoryAdapter(Listener listener){
        this(listener, true, true);
    }

    //home recent scans: no delete, no date bars
    public HistoryAdapter(Listener listener, boolean showDelete){
        this(listener, showDelete, false);
    }

    public HistoryAdapter(Listener listener, boolean showDelete, boolean groupByDate){
        this.listener = listener;
        this.showDelete = showDelete;
        this.groupByDate = groupByDate;
    }

    //items must already be newest first
    public void submit(List<HistoryItem> items){
        rows.clear();
        String lastDay = null;
        for(HistoryItem item : items){
            if(groupByDate && item.createdAt != null){
                String day = dayKey(item.createdAt);
                if(!day.equals(lastDay)){
                    rows.add(item.createdAt);   //new day > date bar first
                    lastDay = day;
                }
            }
            rows.add(item);
        }
        notifyDataSetChanged();
    }

    //"Monday, 21 December 2026" / "Isnin, 21 Disember 2026" (app language)
    //also used by HistoryFragment so search matches the same text the user sees
    public static String dateText(Context context, Date date){
        return new SimpleDateFormat("EEEE, d MMMM yyyy", appLocale(context)).format(date);
    }

    private static Locale appLocale(Context context){
        return context.getResources().getConfiguration().getLocales().get(0);
    }

    //same day = same key, e.g. "20261221"
    private static String dayKey(Date date){
        return new SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(date);
    }

    @Override
    public int getItemViewType(int position){
        return (rows.get(position) instanceof Date) ? TYPE_DATE : TYPE_CARD;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType){
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());

        if(viewType == TYPE_DATE){
            return new DateViewHolder(inflater.inflate(R.layout.item_history_date, parent, false));
        }

        View card = inflater.inflate(R.layout.item_history, parent, false);
        if(groupByDate){
            //history list has no side padding (so date bars reach the edges): give cards their 16dp here
            int side = Math.round(16 * parent.getResources().getDisplayMetrics().density);
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) card.getLayoutParams();
            params.setMarginStart(side);
            params.setMarginEnd(side);
            card.setLayoutParams(params);
        }
        return new HistoryViewHolder(card);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position){
        Object row = rows.get(position);
        if(holder instanceof DateViewHolder){
            ((DateViewHolder) holder).bind((Date) row);
        }else{
            HistoryViewHolder card = (HistoryViewHolder) holder;
            card.bind((HistoryItem) row, listener, groupByDate);
            card.btnDelete.setVisibility(showDelete ? View.VISIBLE : View.GONE);
        }
    }

    @Override
    public int getItemCount(){
        return rows.size();
    }

    //--------grey date bar--------

    static class DateViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvDate;

        DateViewHolder(@NonNull View itemView){
            super(itemView);
            tvDate = itemView.findViewById(R.id.tvHistoryDate);
        }

        void bind(Date date){
            tvDate.setText(dateText(itemView.getContext(), date));
        }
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

        void bind(HistoryItem item, Listener listener, boolean timeOnly){
            Context context = itemView.getContext();
            ConditionInformation info = ConditionInformation.fromKey(item.diseaseKey);

            //name (EN/BM)
            tvName.setText(info != null ? context.getString(info.nameRes) : item.diseaseKey);

            //history: "Row B3 · 10:45 pm" (date is in the bar above)
            //home:    "Row B3 · 21 Dec 2026, 10:45 pm"
            Locale locale = appLocale(context);
            String time;
            if(item.createdAt == null){
                time = "-";
            }else if(timeOnly){
                time = DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(item.createdAt);
            }else{
                time = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
                        .format(item.createdAt);
            }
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