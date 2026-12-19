//date: 07_12_2026
//updated: room login -> firebase login (phone number + password + role check)

package com.leaflens.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.leaflens.app.MainActivity;
import com.leaflens.app.R;
import com.leaflens.app.ui.manager.ManagerHomeActivity;
import com.leaflens.app.utils.PhoneUtils;
import com.leaflens.app.utils.SessionManager;

import java.util.Locale;

public class LoginActivity extends AppCompatActivity {

    //lang codes
    private static final String LANG_ENGLISH = "en";
    private static final String LANG_MALAY = "ms";

    //views
    private MaterialButtonToggleGroup toggleLanguage, toggleRole;
    private TextInputLayout tilPhone, tilPassword;
    private TextInputEditText etPhone, etPassword;
    private Button btnLogin, btnForgotPassword;
    private ProgressBar progressLogin;

    private SessionManager session;
    private FirebaseAuth auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);

        //1. already logged in? skip login and open the right home
        session = new SessionManager(this);
        if(session.isLoggedIn()){
            goToHome(session.getRole());
            return;
        }

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        //2. show the screen
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);
        applyWindowInsets();

        //3. connect code to layout and set up actions
        bindViews();
        setupLanguageToggle();
        setupListeners();
    }

    //--------setup--------

    //keep content away from status bar & nav bar
    private void applyWindowInsets(){
        android.view.View root = findViewById(R.id.main);
        int padLeft = root.getPaddingLeft();
        int padTop = root.getPaddingTop();
        int padRight = root.getPaddingRight();
        int padBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(padLeft + bars.left, padTop + bars.top,
                    padRight + bars.right, padBottom + bars.bottom);
            return insets;
        });
    }

    //find each view from activity_login.xml by its id
    private void bindViews(){
        toggleLanguage = findViewById(R.id.toggleLanguage);
        toggleRole = findViewById(R.id.toggleRole);
        tilPhone = findViewById(R.id.tilPhone);
        tilPassword = findViewById(R.id.tilPassword);
        etPhone = findViewById(R.id.etPhone);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnForgotPassword = findViewById(R.id.btnForgotPassword);
        progressLogin = findViewById(R.id.progressLogin);
    }

    //en or bm switch (choice is remembered after app closes)
    private void setupLanguageToggle(){
        if(LANG_MALAY.equals(getCurrentLanguage())){
            toggleLanguage.check(R.id.btnLangBm);
        }else{
            toggleLanguage.check(R.id.btnLangEn);
        }

        toggleLanguage.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if(!isChecked) return;

            String chosen = (checkedId == R.id.btnLangBm) ? LANG_MALAY : LANG_ENGLISH;
            if(!chosen.equals(getCurrentLanguage())){
                //clear old messages so they don't stay in previous language
                tilPhone.setError(null);
                tilPassword.setError(null);

                //change app lang and reload the screen
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(chosen));
            }
        });
    }

    //return "en" or "ms"
    private String getCurrentLanguage(){
        LocaleListCompat appLocales = AppCompatDelegate.getApplicationLocales();
        Locale locale = appLocales.isEmpty() ? Locale.getDefault() : appLocales.get(0);
        return (locale != null) ? locale.getLanguage() : LANG_ENGLISH;
    }

    //what happens when each button is tapped
    private void setupListeners(){
        btnLogin.setOnClickListener(v -> attemptLogin());

        //press done on keyboard also logs in
        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if(actionId == EditorInfo.IME_ACTION_DONE){
                attemptLogin();
                return true;
            }
            return false;
        });

        //forgot password > tell user to contact their farm manager
        btnForgotPassword.setOnClickListener(v ->
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.dialog_forgot_title)
                        .setMessage(R.string.dialog_forgot_message)
                        .setPositiveButton(android.R.string.ok, null)
                        .show());
    }

    //--------login--------

    //step 1: check input on screen before contacting firebase
    private void attemptLogin(){
        tilPhone.setError(null);
        tilPassword.setError(null);

        String rawPhone = textOf(etPhone).trim();
        String password = textOf(etPassword);   //not trimmed: spaces may be part of a password
        String phone = PhoneUtils.normalize(rawPhone);

        boolean valid = true;

        if(rawPhone.isEmpty()){
            tilPhone.setError(getString(R.string.error_phone_required));
            valid = false;
        }else if(phone == null){
            tilPhone.setError(getString(R.string.error_phone_invalid));
            valid = false;
        }

        if(password.isEmpty()){
            tilPassword.setError(getString(R.string.error_password_required));
            valid = false;
        }

        if(valid){
            performLogin(phone, password, selectedRole());
        }
    }

    //which role the user chose in the toggle: "grower" or "manager"
    private String selectedRole(){
        return (toggleRole.getCheckedButtonId() == R.id.btnRoleSupervisor)
                ? SessionManager.ROLE_MANAGER
                : SessionManager.ROLE_GROWER;
    }

    //step 2: sign in with firebase (phone > hidden email)
    private void performLogin(String phone, String password, String chosenRole){
        setLoading(true);

        String email = PhoneUtils.toLoginEmail(phone);   //0123456789 > 60123456789@leaflens.app

        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    String uid = result.getUser().getUid();
                    checkRole(uid, chosenRole);
                })
                .addOnFailureListener(this::showSignInError);
    }

    //step 3: read users/{uid} from firestore and check role + isActive
    private void checkRole(String uid, String chosenRole){
        db.collection("users").document(uid).get()
                .addOnSuccessListener(doc -> handleUserDoc(uid, doc, chosenRole))
                .addOnFailureListener(e -> {
                    auth.signOut();
                    showError(e instanceof FirebaseNetworkException
                            ? R.string.error_network : R.string.error_generic);
                });
    }

    private void handleUserDoc(String uid, DocumentSnapshot doc, String chosenRole){
        if(isFinishing() || isDestroyed()) return;

        //a. no user record in firestore
        if(!doc.exists()){
            auth.signOut();
            showError(R.string.error_generic);
            return;
        }

        String role = doc.getString("role");
        String name = doc.getString("name");

        //b. toggle choice does not match the real role in firestore
        if(!chosenRole.equals(role)){
            auth.signOut();
            showError(SessionManager.ROLE_MANAGER.equals(chosenRole)
                    ? R.string.error_not_supervisor
                    : R.string.error_not_staff);
            return;
        }

        //c. grower account deleted by the farm manager (isActive = false)
        //(isActive only exists in grower documents, see SDD data dictionary)
        if(SessionManager.ROLE_GROWER.equals(role)
                && !Boolean.TRUE.equals(doc.getBoolean("isActive"))){
            auth.signOut();
            showError(R.string.error_account_inactive);
            return;
        }

        //d. grower still using temp password > must set new password first
        //(session not saved yet, so closing the app cannot skip this)
        Boolean mustChange = doc.getBoolean("mustChangePassword");
        if(SessionManager.ROLE_GROWER.equals(role) && Boolean.TRUE.equals(mustChange)){
            Intent intent = new Intent(this, SetPasswordActivity.class);
            intent.putExtra(SetPasswordActivity.EXTRA_NAME, name != null ? name : "");
            startActivity(intent);
            finish();
            return;
        }

        //e. success: save session and open the right home
        session.createSession(uid, role, name != null ? name : "");
        Toast.makeText(this, R.string.msg_login_success, Toast.LENGTH_SHORT).show();
        goToHome(role);
    }

    //turn firebase errors into friendly messages
    private void showSignInError(Exception e){
        if(e instanceof FirebaseAuthInvalidUserException
                && "ERROR_USER_DISABLED".equals(((FirebaseAuthInvalidUserException) e).getErrorCode())){
            showError(R.string.error_account_inactive);
        }else if(e instanceof FirebaseAuthInvalidCredentialsException
                || e instanceof FirebaseAuthInvalidUserException){
            showError(R.string.error_login_failed_phone);   //generic: don't reveal which part is wrong
        }else if(e instanceof FirebaseTooManyRequestsException){
            showError(R.string.error_too_many_attempts);
        }else if(e instanceof FirebaseNetworkException){
            showError(R.string.error_network);
        }else{
            showError(R.string.error_generic);
        }
    }

    //--------helpers--------

    //show error under password field and stop the spinner
    private void showError(int messageRes){
        if(isFinishing() || isDestroyed()) return;
        setLoading(false);
        tilPassword.setError(getString(messageRes));
    }

    //show or hide spinner & block input while logging in
    private void setLoading(boolean loading){
        progressLogin.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!loading);
        etPhone.setEnabled(!loading);
        etPassword.setEnabled(!loading);
        toggleRole.setEnabled(!loading);
    }

    //manager > manager home, grower > normal home (bottom bar)
    private void goToHome(String role){
        Class<?> target = SessionManager.ROLE_MANAGER.equals(role)
                ? ManagerHomeActivity.class
                : MainActivity.class;

        Intent intent = new Intent(this, target);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    //safely read text from input field
    private String textOf(TextInputEditText field){
        return field.getText() == null ? "" : field.getText().toString();
    }
}