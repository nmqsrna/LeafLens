//date: 09_12_2026
//staff details: live info + edit, reset password, delete
//(UC-05 1a, 1b / FR-STF-04, FR-STF-05)

package com.leaflens.app.ui.manager;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.leaflens.app.R;
import com.leaflens.app.utils.NameUtils;
import com.leaflens.app.utils.PasswordGenerator;
import com.leaflens.app.utils.PhoneUtils;
import com.leaflens.app.utils.SessionManager;

import org.json.JSONObject;

public class ManagerStaffDetailActivity extends AppCompatActivity {

    //which staff to show (sent from staff list)
    public static final String EXTRA_UID = "extra_uid";

    //views
    private TextView tvInitials, tvName, tvStatus, tvPhone, tvError;
    private View rowEdit, rowReset, rowDelete;
    private View cardActions;   //edit, reset, delete (hidden for inactive staff)
    private ProgressBar progress;

    private final StaffApiClient api = new StaffApiClient();

    private String uid;
    private StaffMember staff;   //latest data from firestore

    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);

        //1. only a logged in supervisor, and a staff uid is needed
        SessionManager session = new SessionManager(this);
        uid = getIntent().getStringExtra(EXTRA_UID);
        if(!session.isLoggedIn() || !session.isManager() || uid == null){
            finish();
            return;
        }

        //2. show the screen
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_sv_staff_detail);
        applyWindowInsets();
        bindViews();
        setupListeners();

        //3. live data: screen updates by itself after edit / reset
        listenForStaff();
    }

    //--------setup--------

    private void applyWindowInsets(){
        View root = findViewById(R.id.main);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    private void bindViews(){
        tvInitials = findViewById(R.id.tvSvDetailInitials);
        tvName = findViewById(R.id.tvSvDetailName);
        tvStatus = findViewById(R.id.tvSvDetailStatus);
        tvPhone = findViewById(R.id.tvSvDetailPhone);
        tvError = findViewById(R.id.tvSvDetailError);
        rowEdit = findViewById(R.id.rowSvEdit);
        rowReset = findViewById(R.id.rowSvReset);
        rowDelete = findViewById(R.id.rowSvDelete);
        cardActions = findViewById(R.id.cardMgrDetailActions);
        progress = findViewById(R.id.progressSvDetail);
    }

    private void setupListeners(){
        findViewById(R.id.btnSvDetailBack).setOnClickListener(v -> finish());
        rowEdit.setOnClickListener(v -> showEditDialog());
        rowReset.setOnClickListener(v -> confirmReset());
        rowDelete.setOnClickListener(v -> confirmDelete());
    }

    //--------load (live)--------

    //listener stops by itself when this screen closes (activity-scoped)
    private void listenForStaff(){
        FirebaseFirestore.getInstance().collection("users").document(uid)
                .addSnapshotListener(this, (doc, error) -> {
                    if(error != null || doc == null) return;
                    if(!doc.exists()){
                        finish();   //profile removed completely > back to list
                        return;
                    }
                    showStaff(doc);   //inactive (deleted) staff stay open, view only
                });
    }

    private void showStaff(DocumentSnapshot doc){
        staff = StaffMember.fromDoc(doc);

        tvInitials.setText(NameUtils.initials(staff.name));
        tvName.setText(staff.name);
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

        //view only for inactive staff: no edit, reset or delete
        cardActions.setVisibility(staff.active ? View.VISIBLE : View.GONE);
    }

    private void setStatus(int textRes, int textColorRes, int bgColorRes){
        tvStatus.setText(textRes);
        tvStatus.setTextColor(ContextCompat.getColor(this, textColorRes));
        ViewCompat.setBackgroundTintList(tvStatus,
                ColorStateList.valueOf(ContextCompat.getColor(this, bgColorRes)));
    }

    //--------edit (FR-STF-04)--------

    private void showEditDialog(){
        if(staff == null) return;

        View form = getLayoutInflater().inflate(R.layout.dialog_sv_edit_staff, null);
        TextInputLayout tilName = form.findViewById(R.id.tilSvEditName);
        TextInputLayout tilPhone = form.findViewById(R.id.tilSvEditPhone);
        TextInputEditText etName = form.findViewById(R.id.etSvEditName);
        TextInputEditText etPhone = form.findViewById(R.id.etSvEditPhone);
        etName.setText(staff.name);
        etPhone.setText(staff.phone);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.sv_dialog_edit_title)
                .setView(form)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.sv_btn_save, null)   //set below so it can stay open on error
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            tilName.setError(null);
            tilPhone.setError(null);

            String name = textOf(etName).trim();
            String rawPhone = textOf(etPhone).trim();
            String phone = PhoneUtils.normalize(rawPhone);

            //check on the phone first
            boolean valid = true;
            if(name.isEmpty()){
                tilName.setError(getString(R.string.sv_err_name_required));
                valid = false;
            }
            if(rawPhone.isEmpty()){
                tilPhone.setError(getString(R.string.error_phone_required));
                valid = false;
            }else if(phone == null){
                tilPhone.setError(getString(R.string.error_phone_invalid));
                valid = false;
            }
            if(!valid) return;

            //then the server
            v.setEnabled(false);
            api.updateStaff(uid, name, phone, new StaffApiClient.Callback() {
                @Override
                public void onSuccess(JSONObject body){
                    if(isFinishing()) return;
                    dialog.dismiss();
                    Toast.makeText(ManagerStaffDetailActivity.this, R.string.sv_msg_saved, Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onError(String code){
                    if(isFinishing()) return;
                    v.setEnabled(true);
                    if("phone_taken".equals(code)){
                        tilPhone.setError(getString(R.string.sv_err_phone_taken));
                    }else if("invalid_phone".equals(code)){
                        tilPhone.setError(getString(R.string.error_phone_invalid));
                    }else if("invalid_name".equals(code)){
                        tilName.setError(getString(R.string.sv_err_name_required));
                    }else{
                        tilPhone.setError(getString(errorMessage(code)));
                    }
                }
            });
        }));

        dialog.show();
    }

    //--------reset password (FR-STF-04)--------

    private void confirmReset(){
        if(staff == null) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.sv_dialog_reset_title, staff.name))
                .setMessage(getString(R.string.sv_dialog_reset_message, staff.name))
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.sv_btn_reset, (d, w) -> doReset())
                .show();
    }

    private void doReset(){
        String newPassword = PasswordGenerator.generate();
        setLoading(true);

        api.resetPassword(uid, newPassword, new StaffApiClient.Callback() {
            @Override
            public void onSuccess(JSONObject body){
                if(isFinishing()) return;
                setLoading(false);
                showResetDone(newPassword);
            }

            @Override
            public void onError(String code){
                if(isFinishing()) return;
                setLoading(false);
                showBanner(errorMessage(code));
            }
        });
    }

    //new temp password + share / copy
    private void showResetDone(String newPassword){
        String message = resetMessage(newPassword);

        View view = getLayoutInflater().inflate(R.layout.dialog_sv_reset_done, null);
        ((TextView) view.findViewById(R.id.tvSvResetPassword)).setText(newPassword);
        ((TextView) view.findViewById(R.id.tvSvResetMessage)).setText(message);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.sv_reset_done_title)
                .setView(view)
                .setCancelable(false)   //make sure the password is shared or copied first
                .setPositiveButton(R.string.sv_btn_share_whatsapp, (d, w) -> shareOnWhatsapp(message))
                .setNeutralButton(R.string.sv_btn_copy, (d, w) -> copyToClipboard(message))
                .setNegativeButton(R.string.sv_btn_done, null)
                .show();
    }

    private String resetMessage(String newPassword){
        String formatted = PhoneUtils.format(staff.phone);
        return getString(R.string.sv_reset_share_message,
                staff.name, formatted != null ? formatted : staff.phone, newPassword);
    }

    //--------delete (FR-STF-05)--------

    //must confirm first (UC-05 1b)
    private void confirmDelete(){
        if(staff == null) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.sv_dialog_delete_title, staff.name))
                .setMessage(getString(R.string.sv_dialog_delete_message, staff.name))
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.sv_btn_delete, (d, w) -> doDelete())
                .show();
    }

    private void doDelete(){
        setLoading(true);
        api.deleteStaff(uid, new StaffApiClient.Callback() {
            @Override
            public void onSuccess(JSONObject body){
                if(isFinishing()) return;
                Toast.makeText(ManagerStaffDetailActivity.this, R.string.sv_msg_deleted, Toast.LENGTH_SHORT).show();
                finish();   //back to staff list (list updates by itself)
            }

            @Override
            public void onError(String code){
                if(isFinishing()) return;
                setLoading(false);
                showBanner(errorMessage(code));
            }
        });
    }

    //--------helpers--------

    //server error code > message
    private int errorMessage(String code){
        switch(code){
            case StaffApiClient.ERR_NO_CONNECTION: return R.string.sv_err_no_connection;
            case "not_found": return R.string.sv_err_not_found;
            case StaffApiClient.ERR_NO_TOKEN:
            case "invalid_token":
            case "not_manager": return R.string.error_session_expired;
            default: return R.string.error_generic;
        }
    }

    private void shareOnWhatsapp(String message){
        String international = "60" + staff.phone.substring(1);   //0123456789 > 60123456789
        Uri link = Uri.parse("https://wa.me/" + international + "?text=" + Uri.encode(message));

        if(openWith(link, "com.whatsapp") || openWith(link, "com.whatsapp.w4b")) return;

        copyToClipboard(message);
        Toast.makeText(this, R.string.sv_err_whatsapp_missing, Toast.LENGTH_LONG).show();
    }

    private boolean openWith(Uri link, String packageName){
        try{
            Intent intent = new Intent(Intent.ACTION_VIEW, link);
            intent.setPackage(packageName);
            startActivity(intent);
            return true;
        }catch(ActivityNotFoundException e){
            return false;
        }
    }

    private void copyToClipboard(String text){
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if(clipboard == null) return;
        clipboard.setPrimaryClip(ClipData.newPlainText("LeafLens", text));
        Toast.makeText(this, R.string.sv_msg_copied, Toast.LENGTH_SHORT).show();
    }

    private void showBanner(int messageRes){
        tvError.setText(messageRes);
        tvError.setVisibility(View.VISIBLE);
    }

    private void setLoading(boolean loading){
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        if(loading) tvError.setVisibility(View.GONE);
        rowEdit.setEnabled(!loading);
        rowReset.setEnabled(!loading);
        rowDelete.setEnabled(!loading);
    }

    private String textOf(TextInputEditText field){
        return field.getText() == null ? "" : field.getText().toString();
    }
}