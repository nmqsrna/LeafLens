//date: 07_12_2026
//set new password screen (staff first login with temp password)

package com.leaflens.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.leaflens.app.MainActivity;
import com.leaflens.app.R;
import com.leaflens.app.utils.SessionManager;

import java.util.regex.Pattern;

public class SetPasswordActivity extends AppCompatActivity {

    //extra key: name passed from login screen
    public static final String EXTRA_NAME = "extra_name";

    //password rule: min 8 chars, upper, lower, digit, symbol
    private static final Pattern STRONG_PASSWORD =
            Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$");

    //views
    private TextInputLayout tilNewPassword, tilConfirmPassword;
    private TextInputEditText etNewPassword, etConfirmPassword;
    private Button btnSavePassword, btnLogout;
    private ProgressBar progressSave;

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private FirebaseUser user;
    private String name;

    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        user = auth.getCurrentUser();

        //1. not signed in? back to login
        if(user == null){
            goToLogin();
            return;
        }

        name = getIntent().getStringExtra(EXTRA_NAME);
        if(name == null) name = "";

        //2. show the screen
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_set_password);
        applyWindowInsets();

        //3. connect views and actions
        bindViews();
        setupListeners();
        setupBackButton();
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
        tilNewPassword = findViewById(R.id.tilNewPassword);
        tilConfirmPassword = findViewById(R.id.tilConfirmPassword);
        etNewPassword = findViewById(R.id.etNewPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        btnSavePassword = findViewById(R.id.btnSavePassword);
        btnLogout = findViewById(R.id.btnSetPasswordLogout);
        progressSave = findViewById(R.id.progressSavePassword);
    }

    private void setupListeners(){
        btnSavePassword.setOnClickListener(v -> attemptSave());

        //press done on keyboard also saves
        etConfirmPassword.setOnEditorActionListener((v, actionId, event) -> {
            if(actionId == EditorInfo.IME_ACTION_DONE){
                attemptSave();
                return true;
            }
            return false;
        });

        //not you? log out
        btnLogout.setOnClickListener(v -> logoutToLogin());
    }

    //back button = log out (cannot skip changing password)
    private void setupBackButton(){
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed(){
                logoutToLogin();
            }
        });
    }

    //--------save new password--------

    //step 1: check input on screen
    private void attemptSave(){
        tilNewPassword.setError(null);
        tilConfirmPassword.setError(null);

        String newPassword = textOf(etNewPassword);
        String confirm = textOf(etConfirmPassword);

        boolean valid = true;

        if(newPassword.isEmpty()){
            tilNewPassword.setError(getString(R.string.error_new_password_required));
            valid = false;
        }else if(!STRONG_PASSWORD.matcher(newPassword).matches()){
            tilNewPassword.setError(getString(R.string.error_new_password_weak));
            valid = false;
        }

        if(confirm.isEmpty()){
            tilConfirmPassword.setError(getString(R.string.error_confirm_new_password_required));
            valid = false;
        }else if(valid && !confirm.equals(newPassword)){
            tilConfirmPassword.setError(getString(R.string.error_new_password_mismatch));
            valid = false;
        }

        if(valid){
            savePassword(newPassword);
        }
    }

    //step 2: change password in firebase auth
    private void savePassword(String newPassword){
        setLoading(true);

        user.updatePassword(newPassword)
                .addOnSuccessListener(unused -> clearMustChangeFlag())
                .addOnFailureListener(this::showSaveError);
    }

    //step 3: set mustChangePassword = false in firestore
    private void clearMustChangeFlag(){
        db.collection("users").document(user.getUid())
                .update("mustChangePassword", false)
                .addOnSuccessListener(unused -> finishSetup())
                .addOnFailureListener(this::showSaveError);
    }

    //step 4: save session and open staff home
    private void finishSetup(){
        if(isFinishing() || isDestroyed()) return;

        new SessionManager(this).createSession(user.getUid(), SessionManager.ROLE_MANAGER, name);
        Toast.makeText(this, R.string.msg_password_updated, Toast.LENGTH_SHORT).show();

        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    //turn firebase errors into friendly messages
    private void showSaveError(Exception e){
        if(isFinishing() || isDestroyed()) return;
        setLoading(false);

        if(e instanceof FirebaseAuthRecentLoginRequiredException){
            //login too old > must log in again
            Toast.makeText(this, R.string.error_session_expired, Toast.LENGTH_LONG).show();
            logoutToLogin();
        }else if(e instanceof FirebaseAuthWeakPasswordException){
            tilNewPassword.setError(getString(R.string.error_new_password_weak));
        }else if(e instanceof FirebaseNetworkException){
            tilConfirmPassword.setError(getString(R.string.error_network));
        }else{
            tilConfirmPassword.setError(getString(R.string.error_generic));
        }
    }

    //--------helpers--------

    private void setLoading(boolean loading){
        progressSave.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnSavePassword.setEnabled(!loading);
        btnLogout.setEnabled(!loading);
        etNewPassword.setEnabled(!loading);
        etConfirmPassword.setEnabled(!loading);
    }

    private void logoutToLogin(){
        auth.signOut();
        goToLogin();
    }

    private void goToLogin(){
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    //safely read text from input field
    private String textOf(TextInputEditText field){
        return field.getText() == null ? "" : field.getText().toString();
    }
}