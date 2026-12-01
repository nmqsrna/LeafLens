package com.leaflens.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.leaflens.app.R;
import com.leaflens.app.data.AppDatabase;
import com.leaflens.app.data.User;
import com.leaflens.app.data.UserDao;
import com.leaflens.app.utils.PasswordUtils;

import java.util.Arrays;
import java.util.Locale;

public class ForgotPasswordActivity extends AppCompatActivity {

    // Same key as RegisterActivity, so LoginActivity can read the result the same way
    public static final String EXTRA_EMAIL = RegisterActivity.EXTRA_EMAIL;

    // Same lockout rules as the Login screen
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCK_DURATION_MS = 15 * 60 * 1000L; // 15 minutes

    // Views
    private MaterialToolbar toolbar;
    private TextView tvSubtitle, tvQuestion;
    private TextInputLayout tilEmail, tilAnswer, tilNewPassword, tilConfirmNewPassword;
    private TextInputEditText etEmail, etAnswer, etNewPassword, etConfirmNewPassword;
    private Button btnContinue, btnResetPassword;
    private LinearLayout groupReset;
    private ProgressBar progressForgot;

    // The email confirmed in stage 1
    private String confirmedEmail;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_forgot_password);
        applyWindowInsets();

        bindViews();
        setupListeners();

        // If the user already typed an email on the Login screen, fill it in
        String prefill = getIntent().getStringExtra(EXTRA_EMAIL);
        if (prefill != null) {
            etEmail.setText(prefill);
        }
    }

    // ---------------------------------------------------------------
    // Setup
    // ---------------------------------------------------------------

    private void applyWindowInsets() {
        View root = findViewById(R.id.main);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    private void bindViews() {
        toolbar = findViewById(R.id.toolbar);
        tvSubtitle = findViewById(R.id.tvSubtitle);
        tvQuestion = findViewById(R.id.tvQuestion);
        tilEmail = findViewById(R.id.tilEmail);
        tilAnswer = findViewById(R.id.tilAnswer);
        tilNewPassword = findViewById(R.id.tilNewPassword);
        tilConfirmNewPassword = findViewById(R.id.tilConfirmNewPassword);
        etEmail = findViewById(R.id.etEmail);
        etAnswer = findViewById(R.id.etAnswer);
        etNewPassword = findViewById(R.id.etNewPassword);
        etConfirmNewPassword = findViewById(R.id.etConfirmNewPassword);
        btnContinue = findViewById(R.id.btnContinue);
        btnResetPassword = findViewById(R.id.btnResetPassword);
        groupReset = findViewById(R.id.groupReset);
        progressForgot = findViewById(R.id.progressForgot);
    }

    private void setupListeners() {
        toolbar.setNavigationOnClickListener(v -> finish());

        // Stage 1: Continue button, or "Done" on the email keyboard
        btnContinue.setOnClickListener(v -> attemptFindAccount());
        etEmail.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptFindAccount();
                return true;
            }
            return false;
        });

        // Stage 2: Reset button, or "Done" on the confirm-password keyboard
        btnResetPassword.setOnClickListener(v -> attemptReset());
        etConfirmNewPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptReset();
                return true;
            }
            return false;
        });
    }

    // ---------------------------------------------------------------
    // STAGE 1: find the account
    // ---------------------------------------------------------------

    private void attemptFindAccount() {
        tilEmail.setError(null);
        String email = textOf(etEmail).trim().toLowerCase(Locale.ROOT);

        if (email.isEmpty()) {
            tilEmail.setError(getString(R.string.error_email_required));
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError(getString(R.string.error_email_invalid));
            return;
        }

        setLoading(true);
        AppDatabase.databaseExecutor.execute(() -> {
            try {
                User user = AppDatabase.getInstance(this).userDao().findByEmail(email);
                long now = System.currentTimeMillis();

                if (user == null) {
                    showError(tilEmail, getString(R.string.error_account_not_found));
                } else if (User.PROVIDER_GOOGLE.equals(user.getAuthProvider())) {
                    showError(tilEmail, getString(R.string.error_use_google));
                } else if (user.getLockUntil() > now) {
                    showError(tilEmail, lockedMessage(user.getLockUntil() - now));
                } else {
                    String questionKey = user.getSecurityQuestion();
                    runOnUiThread(() -> showResetStage(email, questionKey));
                }
            } catch (Exception e) {
                showGenericError();
            }
        });
    }

    /** Switches the screen from stage 1 to stage 2. */
    private void showResetStage(String email, String questionKey) {
        if (isFinishing() || isDestroyed()) return;
        setLoading(false);

        confirmedEmail = email;

        // Lock the email so it can't be changed halfway
        etEmail.setEnabled(false);
        btnContinue.setVisibility(View.GONE);

        tvSubtitle.setText(R.string.forgot_subtitle_answer);
        tvQuestion.setText(questionTextFor(questionKey));
        groupReset.setVisibility(View.VISIBLE);
        etAnswer.requestFocus();
    }

    /** Turns a saved key (e.g. "favourite_plant") into the question in the current language. */
    private String questionTextFor(String key) {
        String[] keys = getResources().getStringArray(R.array.security_question_keys);
        String[] questions = getResources().getStringArray(R.array.security_questions);
        int index = Arrays.asList(keys).indexOf(key);
        return (index >= 0) ? questions[index] : "";
    }

    // ---------------------------------------------------------------
    // STAGE 2: verify the answer and save the new password
    // ---------------------------------------------------------------

    private void attemptReset() {
        tilAnswer.setError(null);
        tilNewPassword.setError(null);
        tilConfirmNewPassword.setError(null);

        String answer = PasswordUtils.normalizeAnswer(textOf(etAnswer));
        String newPassword = textOf(etNewPassword);
        String confirmPassword = textOf(etConfirmNewPassword);

        boolean valid = true;

        if (answer.isEmpty()) {
            tilAnswer.setError(getString(R.string.error_answer_required));
            valid = false;
        }
        if (!PasswordUtils.isStrongPassword(newPassword)) {
            tilNewPassword.setError(getString(R.string.error_password_weak));
            valid = false;
        }
        if (confirmPassword.isEmpty() || !confirmPassword.equals(newPassword)) {
            tilConfirmNewPassword.setError(getString(R.string.error_password_mismatch));
            valid = false;
        }

        if (valid) {
            performReset(answer, newPassword);
        }
    }

    private void performReset(String answer, String newPassword) {
        setLoading(true);

        AppDatabase.databaseExecutor.execute(() -> {
            try {
                UserDao userDao = AppDatabase.getInstance(this).userDao();
                User user = userDao.findByEmail(confirmedEmail);
                long now = System.currentTimeMillis();

                if (user == null) {
                    showGenericError();
                    return;
                }

                // a) Locked (too many wrong answers or passwords)
                if (user.getLockUntil() > now) {
                    showError(tilAnswer, lockedMessage(user.getLockUntil() - now));
                    return;
                }

                // b) Check the security answer against its stored hash
                boolean correct = PasswordUtils.verify(
                        answer, user.getSecurityAnswerSalt(), user.getSecurityAnswerHash());

                if (!correct) {
                    int attempts = user.getFailedAttempts() + 1;
                    if (attempts >= MAX_FAILED_ATTEMPTS) {
                        user.setFailedAttempts(0);
                        user.setLockUntil(now + LOCK_DURATION_MS);
                        userDao.update(user);
                        showError(tilAnswer, lockedMessage(LOCK_DURATION_MS));
                    } else {
                        user.setFailedAttempts(attempts);
                        userDao.update(user);
                        showError(tilAnswer, getString(R.string.error_answer_wrong));
                    }
                    return;
                }

                // c) Correct: save the new password with a NEW salt, and reset the counters
                String newSalt = PasswordUtils.generateSalt();
                user.setPasswordSalt(newSalt);
                user.setPasswordHash(PasswordUtils.hash(newPassword, newSalt));
                user.setFailedAttempts(0);
                user.setLockUntil(0);
                userDao.update(user);

                runOnUiThread(this::onResetSuccess);

            } catch (Exception e) {
                showGenericError();
            }
        });
    }

    /** Returns to Login with the email filled in. */
    private void onResetSuccess() {
        if (isFinishing() || isDestroyed()) return;

        Toast.makeText(this, R.string.msg_reset_success, Toast.LENGTH_LONG).show();

        Intent result = new Intent();
        result.putExtra(EXTRA_EMAIL, confirmedEmail);
        setResult(RESULT_OK, result);
        finish();
    }

    // ---------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------

    /** "Too many failed attempts. Try again in X minute(s)." (rounded up) */
    private String lockedMessage(long remainingMs) {
        long minutes = (remainingMs + 59_999) / 60_000;
        return getString(R.string.error_account_locked, (int) minutes);
    }

    /** Shows a specific message under one field (e.g. "No account found"). */
    private void showError(TextInputLayout field, String message) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            setLoading(false);
            field.setError(message);
        });
    }

    /** Shows "Something went wrong" only for unexpected errors. */
    private void showGenericError() {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            setLoading(false);
            Toast.makeText(this, R.string.error_generic, Toast.LENGTH_LONG).show();
        });
    }

    private void setLoading(boolean loading) {
        progressForgot.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnContinue.setEnabled(!loading);
        btnResetPassword.setEnabled(!loading);
    }

    private String textOf(TextInputEditText field) {
        return field.getText() == null ? "" : field.getText().toString();
    }
}