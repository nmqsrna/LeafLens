//date: 09_12_2026
//puts each staff member into an item_sv_staff card (staff tab list)

package com.leaflens.app.ui.manager;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.leaflens.app.R;
import com.leaflens.app.utils.NameUtils;
import com.leaflens.app.utils.PhoneUtils;

import java.util.ArrayList;
import java.util.List;

public class StaffAdapter extends RecyclerView.Adapter<StaffAdapter.StaffViewHolder> {

    //what happens when a card is tapped (staff tab decides)
    public interface OnStaffClickListener {
        void onStaffClick(StaffMember staff);
    }

    private final List<StaffMember> items = new ArrayList<>();
    private final OnStaffClickListener listener;

    public StaffAdapter(OnStaffClickListener listener){
        this.listener = listener;
    }

    //replace the list (after loading or searching)
    public void submit(List<StaffMember> newItems){
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public StaffViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType){
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_sv_staff, parent, false);
        return new StaffViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull StaffViewHolder holder, int position){
        holder.bind(items.get(position), listener);
    }

    @Override
    public int getItemCount(){
        return items.size();
    }

    //--------one card--------

    static class StaffViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvInitials, tvName, tvStatus, tvPhone;

        StaffViewHolder(@NonNull View itemView){
            super(itemView);
            tvInitials = itemView.findViewById(R.id.tvStaffInitials);
            tvName = itemView.findViewById(R.id.tvStaffName);
            tvStatus = itemView.findViewById(R.id.tvStaffStatus);
            tvPhone = itemView.findViewById(R.id.tvStaffPhone);
        }

        void bind(StaffMember staff, OnStaffClickListener listener){
            tvInitials.setText(NameUtils.initials(staff.name));
            tvName.setText(staff.name);

            //show phone as 012-345 6789 (fallback: as saved)
            String formatted = PhoneUtils.format(staff.phone);
            tvPhone.setText(formatted != null ? formatted : staff.phone);

            //status chip: grey if deleted, amber if still on temp password, else green active
            if(!staff.active){
                setStatus(R.string.sv_staff_status_inactive, R.color.sv_text_muted, R.color.sv_bg);
            }else if(staff.mustChangePassword){
                setStatus(R.string.sv_staff_status_new_password, R.color.sv_amber, R.color.sv_amber_soft);
            }else{
                setStatus(R.string.sv_staff_status_active, R.color.sv_green, R.color.sv_green_soft);
            }

            //inactive staff look faded, so active staff stand out (1f = normal)
            itemView.setAlpha(staff.active ? 1f : 0.6f);

            itemView.setOnClickListener(v -> {
                if(listener != null) listener.onStaffClick(staff);
            });
        }

        private void setStatus(int textRes, int textColorRes, int bgColorRes){
            tvStatus.setText(textRes);
            tvStatus.setTextColor(ContextCompat.getColor(itemView.getContext(), textColorRes));
            ViewCompat.setBackgroundTintList(tvStatus,
                    ColorStateList.valueOf(ContextCompat.getColor(itemView.getContext(), bgColorRes)));
        }
    }
}