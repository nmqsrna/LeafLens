//date: 09_12_2026
//sent alerts list: to whom, when, message, read / not read

package com.leaflens.app.ui.supervisor;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.leaflens.app.R;
import com.leaflens.app.utils.NameUtils;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SvAlertAdapter extends RecyclerView.Adapter<SvAlertAdapter.AlertViewHolder> {

    //one alert from firestore alerts/{id}
    public static class SvAlert {
        public final String id, toUid, message;
        public final boolean read;
        @Nullable public final Date createdAt;

        SvAlert(String id, String toUid, String message, boolean read, @Nullable Date createdAt){
            this.id = id; this.toUid = toUid; this.message = message; this.read = read; this.createdAt = createdAt;
        }

        public static SvAlert fromDoc(DocumentSnapshot doc){
            Timestamp ts = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
            String to = doc.getString("toUserId");
            String msg = doc.getString("message");
            return new SvAlert(doc.getId(), to != null ? to : "", msg != null ? msg : "",
                    Boolean.TRUE.equals(doc.getBoolean("read")), ts != null ? ts.toDate() : null);
        }
    }

    private final List<SvAlert> items = new ArrayList<>();
    private final Map<String, String> names = new HashMap<>();   //uid > staff name

    public void submit(List<SvAlert> newItems, Map<String, String> staffNames){
        items.clear();
        items.addAll(newItems);
        names.clear();
        names.putAll(staffNames);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public AlertViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType){
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_sv_alert, parent, false);
        return new AlertViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AlertViewHolder holder, int position){
        SvAlert a = items.get(position);
        String name = names.containsKey(a.toUid) ? names.get(a.toUid) : "?";
        holder.bind(a, name);
    }

    @Override
    public int getItemCount(){
        return items.size();
    }

    static class AlertViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvInitials, tvTo, tvTime, tvMessage, tvStatus;

        AlertViewHolder(@NonNull View itemView){
            super(itemView);
            tvInitials = itemView.findViewById(R.id.tvAlertInitials);
            tvTo = itemView.findViewById(R.id.tvAlertTo);
            tvTime = itemView.findViewById(R.id.tvAlertTime);
            tvMessage = itemView.findViewById(R.id.tvAlertMessage);
            tvStatus = itemView.findViewById(R.id.tvAlertStatus);
        }

        void bind(SvAlert a, String name){
            Context c = itemView.getContext();
            tvInitials.setText(NameUtils.initials(name));
            tvTo.setText(c.getString(R.string.sv_alerts_to, name));
            tvMessage.setText(a.message);

            Locale locale = c.getResources().getConfiguration().getLocales().get(0);
            tvTime.setText(a.createdAt == null ? "-"
                    : DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(a.createdAt));

            //read = green, not read = amber
            tvStatus.setText(a.read ? R.string.sv_alerts_read : R.string.sv_alerts_not_read);
            tvStatus.setTextColor(ContextCompat.getColor(c, a.read ? R.color.sv_green : R.color.sv_amber));
            ViewCompat.setBackgroundTintList(tvStatus, ColorStateList.valueOf(
                    ContextCompat.getColor(c, a.read ? R.color.sv_green_soft : R.color.sv_amber_soft)));
        }
    }
}