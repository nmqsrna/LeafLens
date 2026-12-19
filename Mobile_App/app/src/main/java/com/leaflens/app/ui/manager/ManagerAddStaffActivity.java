//date: 09_12_2026
//add staff screen: suggest temp password, create account on server, share on whatsapp
//(UC-05 steps 2, 2a, 3 / FR-STF-01)

package com.leaflens.app.ui.manager;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.leaflens.app.R;
import com.leaflens.app.utils.PasswordGenerator;
import com.leaflens.app.utils.PhoneUtils;
import com.leaflens.app.utils.SessionManager;

import org.json.JSONObject;

public class ManagerAddStaffActivity extends AppCompatActivity {

    //keys to keep state when screen is rebuilt (rotate / language change)
    private static final String STATE_PASSWORD = "state_password";
    private static final String STATE_CREATED = "state_created";

    //views
    private TextInputLayout tilName, tilPhone;
    private TextInputEditText etName, etPhone;
    private TextView tvPassword, tvError, tvShareMessage;
    private ImageButton btnGenerate, btnCopyPassword;
    private Button btnCreate;
    private ProgressBar progress;
    private MaterialCardView cardCreated;

    private final StaffApiClient api = new StaffApiClient();

    private String tempPassword;
    private boolean created = false;

    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);

        //1. only a logged in supervisor can add staff
        SessionManager session = new SessionManager(this);
        if(!session.isLoggedIn() || !session.isSupervisor()){
            finish();
            return;
        }

        //2. show the screen
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_sv_add_staff);
        applyWindowInsets();
        bindViews();
        setupListeners();

        //3. new password, or keep the old one after rotate
        if(savedInstanceState != null){
            tempPassword = savedInstanceState.getString(STATE_PASSWORD);
            created = savedInstanceState.getBoolean(STATE_CREATED, false);
        }
        if(tempPassword == null) tempPassword = PasswordGenerator.generate();
        tvPassword.setText(tempPassword);

        if(created) showCreated();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState){
        super.onSaveInstanceState(outState);
        outState.putString(STATE_PASSWORD, tempPassword);
        outState.putBoolean(STATE_CREATED, created);
    }

    //--------setup--------

    //keep content away from status bar, nav bar and keyboard
    private void applyWindowInsets(){
        View root = findViewById(R.id.main);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    private void bindViews(){
        tilName = findViewById(R.id.tilSvName);
        tilPhone = findViewById(R.id.tilSvPhone);
        etName = findViewById(R.id.etSvName);
        etPhone = findViewById(R.id.etSvPhone);
        tvPassword = findViewById(R.id.tvSvTempPassword);
        tvError = findViewById(R.id.tvSvAddError);
        tvShareMessage = findViewById(R.id.tvSvShareMessage);
        btnGenerate = findViewById(R.id.btnSvGeneratePassword);
        btnCopyPassword = findViewById(R.id.btnSvCopyPassword);
        btnCreate = findViewById(R.id.btnSvCreateAccount);
        progress = findViewById(R.id.progressSvAdd);
        cardCreated = findViewById(R.id.cardSvCreated);
    }

    private void setupListeners(){
        findViewById(R.id.btnSvBack).setOnClickListener(v -> finish());

        //new suggested password
        btnGenerate.setOnClickListener(v -> {
            tempPassword = PasswordGenerator.generate();
            tvPassword.setText(tempPassword);
        });

        btnCopyPassword.setOnClickListener(v -> copyToClipboard(tempPassword));
        btnCreate.setOnClickListener(v -> attemptCreate());

        //after creating
        findViewById(R.id.btnSvShareWhatsapp).setOnClickListener(v -> shareOnWhatsapp());
        findViewById(R.id.btnSvCopyDetails).setOnClickListener(v -> copyToClipboard(shareMessage()));
        findViewById(R.id.btnSvDone).setOnClickListener(v -> finish());
    }

    //--------create account--------

    //step 1: check fields on the phone first (2a)
    private void attemptCreate(){
        tilName.setError(null);
        tilPhone.setError(null);
        tvError.setVisibility(View.GONE);

        String name = textOf(etName).trim();
        String rawPhone = textOf(etPhone).trim();
        String phone = PhoneUtils.normalize(rawPhone);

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
        if(!PasswordGenerator.isStrong(tempPassword)){
            tempPassword = PasswordGenerator.generate();
            tvPassword.setText(tempPassword);
        }
        if(!valid) return;

        //step 2: ask the server to create login + profile
        setLoading(true);
        api.createStaff(name, phone, tempPassword, new StaffApiClient.Callback() {
            @Override
            public void onSuccess(JSONObject body){
                if(isFinishing() || isDestroyed()) return;
                setLoading(false);
                created = true;
                showCreated();
            }

            @Override
            public void onError(String code){
                if(isFinishing() || isDestroyed()) return;
                setLoading(false);
                showServerError(code);
            }
        });
    }

    //server error code > message in the right place
    private void showServerError(String code){
        switch(code){
            case "invalid_name":
                tilName.setError(getString(R.string.sv_err_name_required));
                break;
            case "invalid_phone":
                tilPhone.setError(getString(R.string.error_phone_invalid));
                break;
            case "phone_taken":
                tilPhone.setError(getString(R.string.sv_err_phone_taken));
                break;
            case StaffApiClient.ERR_NO_CONNECTION:
                showBanner(R.string.sv_err_no_connection);
                break;
            case StaffApiClient.ERR_NO_TOKEN:
            case "invalid_token":
            case "not_supervisor":
                showBanner(R.string.error_session_expired);
                break;
            default:
                showBanner(R.string.error_generic);
        }
    }

    //step 3: lock the form and show the share card
    private void showCreated(){
        etName.setEnabled(false);
        etPhone.setEnabled(false);
        btnGenerate.setEnabled(false);
        btnCreate.setVisibility(View.GONE);
        tvError.setVisibility(View.GONE);

        tvShareMessage.setText(shareMessage());
        cardCreated.setVisibility(View.VISIBLE);
    }

    //--------share (UC-05 step 3)--------

    private String shareMessage(){
        String name = textOf(etName).trim();
        String phone = PhoneUtils.normalize(textOf(etPhone).trim());
        String shownPhone = (phone != null) ? PhoneUtils.format(phone) : textOf(etPhone);
        return getString(R.string.sv_share_message, name, shownPhone, tempPassword);
    }

    //open the staff member's own whatsapp chat with the message filled in
    private void shareOnWhatsapp(){
        String phone = PhoneUtils.normalize(textOf(etPhone).trim());
        if(phone == null) return;

        String international = "60" + phone.substring(1);   //0123456789 > 60123456789
        Uri link = Uri.parse("https://wa.me/" + international
                + "?text=" + Uri.encode(shareMessage()));

        //try whatsapp, then whatsapp business, else copy instead
        if(openWith(link, "com.whatsapp") || openWith(link, "com.whatsapp.w4b")) return;

        copyToClipboard(shareMessage());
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

    //--------helpers--------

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
        btnCreate.setEnabled(!loading);
        btnGenerate.setEnabled(!loading);
        etName.setEnabled(!loading);
        etPhone.setEnabled(!loading);
    }

    private String textOf(TextInputEditText field){
        return field.getText() == null ? "" : field.getText().toString();
    }
}