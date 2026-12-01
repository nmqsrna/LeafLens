package com.leaflens.app.ui.auth;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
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
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.leaflens.app.MainActivity;
import com.leaflens.app.R;
import com.leaflens.app.data.AppDatabase;
import com.leaflens.app.data.User;
import com.leaflens.app.data.UserDao;
import com.leaflens.app.utils.PasswordUtils;
import com.leaflens.app.utils.SessionManager;

import java.util.Locale;

public class LoginActivity extends AppCompatActivity {

    //security settings
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCK_DURATIONS_MS = 15 * 60 * 1000L; // 15mins

    //lang codes
    private static final String LANG_ENGLISH = "en";
    private static final String LANG_MALAY = "ms";

    //views
    private MaterialButtonToggleGroup toggleLanguage;
    private TextInputLayout tilEmail, tilPassword;
    private TextInputEditText etEmail, etPassword;
    private Button btnLogin, btnGoogle, btnForgotPassword, btnCreateAccount;
    private ProgressBar progressLogin;

    private SessionManager session;

    // Opens Create Account and receives the new email when it finishes
    private final ActivityResultLauncher<Intent> registerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String newEmail = result.getData().getStringExtra(RegisterActivity.EXTRA_EMAIL);
                    if (newEmail != null) {
                        etEmail.setText(newEmail);
                        etPassword.setText("");
                        etPassword.requestFocus();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);

        //1. already log in? skip the login screen
        session = new SessionManager(this);
        if(session.isLoggedIn()){
            goToHome();
            return;
        }

        //2. show the the screen
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);
        applyWindowInsets();

        //3. connect code to layout and set up actions
        bindViews();
        setupLanguageToggle();
        setupListeners();
    }

    //------setup--------

    //keep content away from status bar & nav bar
    private void applyWindowInsets(){
        View root = findViewById(R.id.main);
        int padLeft = root.getPaddingLeft();
        int padTop = root.getPaddingTop();
        int padRight = root.getPaddingRight();
        int padBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(padLeft +bars.left, padTop + bars.top,
                    padRight + bars.right, padBottom +bars.bottom);
            return insets;
        });
    }

    //find each view from act_login.xml bt its id
    private void bindViews(){
        toggleLanguage = findViewById(R.id.toggleLanguage);
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnGoogle = findViewById(R.id.btnGoogle);
        btnForgotPassword = findViewById(R.id.btnForgotPassword);
        btnCreateAccount = findViewById(R.id.btnCreateAccount);
        progressLogin = findViewById(R.id.progressLogin);
    }

    // en or bm switch
    private void setupLanguageToggle(){
        //select button that match current lang
        if (LANG_MALAY.equals(getCurrentLanguage())) {
            toggleLanguage.check(R.id.btnLangBm);
        }else{
            toggleLanguage.check(R.id.btnLangEn);
        }

        toggleLanguage.addOnButtonCheckedListener((group, checkedId, isChecked) ->{
            if(!isChecked) return;

            String chosen = (checkedId == R.id.btnLangBm) ? LANG_MALAY : LANG_ENGLISH;
            if(!chosen.equals(getCurrentLanguage())){
                // Clear old messages so they don't stay in the previous language
                tilEmail.setError(null);
                tilPassword.setError(null);

                //change app lang and reloads screen
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(chosen));
            }
        });
    }

    //return en or ms
    private String getCurrentLanguage(){
        LocaleListCompat appLocales = AppCompatDelegate.getApplicationLocales();
        Locale locale = appLocales.isEmpty() ? Locale.getDefault() : appLocales.get(0);
        return (locale != null) ? locale.getLanguage() : LANG_ENGLISH;
    }

    //what happen when each button is tap
    private void setupListeners(){
        btnLogin.setOnClickListener(v -> attemptLogin());

        //press done on keyboard also log in
        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE){
                attemptLogin();
                return true;
            }
            return false;
        });

        btnCreateAccount.setOnClickListener(v ->
                registerLauncher.launch(new Intent(this, RegisterActivity.class)));

        btnForgotPassword.setOnClickListener(v -> {
            Intent intent = new Intent(this, ForgotPasswordActivity.class);
            // Pass along any email the user already typed
            intent.putExtra(ForgotPasswordActivity.EXTRA_EMAIL, textOf(etEmail).trim());
            registerLauncher.launch(intent);
        });

        btnGoogle.setOnClickListener(v -> {
            //sign in w google
        });
    }

    //--------login--------

    //step 1 : check input on screen before touch db
    private void attemptLogin(){
        tilEmail.setError(null);
        tilPassword.setError(null);

        String email = textOf(etEmail).trim().toLowerCase(Locale.ROOT);
        String password = textOf(etPassword);

        boolean valid = true;

        if(email.isEmpty()){
            tilEmail.setError(getString(R.string.error_email_required));
            valid = false;
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError(getString(R.string.error_email_invalid));
            valid = false;
        }

        if(password.isEmpty()){
            tilPassword.setError(getString(R.string.error_password_required));
            valid = false;
        }

        if(valid){
            performLogin(email, password);
        }
    }

    //step 2: check acc in db
    private void performLogin(String email, String password){
        setLoading(true);

        AppDatabase.databaseExecutor.execute(() -> {
            try{
                UserDao userDao = AppDatabase.getInstance(this).userDao();
                User user = userDao.findByEmail(email);
                long now = System.currentTimeMillis();

                // a. no acc w this email
                if(user == null){
                    showLoginError(getString(R.string.error_login_failed));
                    return;
                }

                // b. acc was created w Google (has no pass)
                if (User.PROVIDER_GOOGLE.equals(user.getAuthProvider())){
                    showLoginError(getString(R.string.error_use_google));
                    return;
                }

                // c. acc is temporary lock
                if(user.getLockUntil() > now) {
                    long minutesLeft = (user.getLockUntil() - now + 59_999) / 60_000; //round up
                    showLoginError(getString(R.string.error_account_locked, (int) minutesLeft));
                    return;
                }

                // d.check the pass
                boolean correct = PasswordUtils.verify(
                        password, user.getPasswordSalt(), user.getPasswordHash());

                if (!correct) {
                    int attempts = user.getFailedAttempts() + 1;

                    if (attempts >= MAX_FAILED_ATTEMPTS){
                        user.setFailedAttempts(0);
                        user.setLockUntil(now + LOCK_DURATIONS_MS);
                        userDao.update(user);
                        showLoginError(getString(R.string.error_account_locked,
                                (int) (LOCK_DURATIONS_MS/60_000)));
                    }else{
                        user.setFailedAttempts(attempts);
                        userDao.update(user);
                        showLoginError(getString(R.string.error_login_failed));
                    }
                    return;
                }

                // e.success : reset the counters and login
                user.setFailedAttempts(0);
                user.setLockUntil(0);
                userDao.update(user);

                int userId = user.getId();
                runOnUiThread(() -> onLoginSuccess(userId));
            }catch(Exception e){
                showLoginError(getString(R.string.error_generic));
            }
        });
    }

    //step 3: save the session and open home screen
    private void onLoginSuccess(int userId){
        if (isFinishing() || isDestroyed()) return;

        session.createSession(userId);
        Toast.makeText(this, R.string.msg_login_success, Toast.LENGTH_SHORT).show();
        goToHome();
    }

    //--------helpers--------

    //show error under pass field
    private void showLoginError(String message){
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            setLoading(false);
            tilPassword.setError(message);
        });
    }

    //show or hides the spinner & block input while login
    private void setLoading(boolean loading){
        progressLogin.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!loading);
        btnGoogle.setEnabled(!loading);
        etEmail.setEnabled(!loading);
        etPassword.setEnabled(!loading);
    }

    //open home and remove login from back stack
    private void goToHome(){
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    //safely read text from input field
    private String textOf(TextInputEditText field){
        return field.getText() == null ? "" : field.getText().toString();
    }

}