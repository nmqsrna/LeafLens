package com.leaflens.app.ui.auth;

import android.content.Intent;
import android.database.sqlite.SQLiteConstraintException;
import androidx.core.graphics.Insets;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import com.leaflens.app.R;
import com.leaflens.app.data.AppDatabase;
import com.leaflens.app.data.User;
import com.leaflens.app.data.UserDao;
import com.leaflens.app.utils.PasswordUtils;

import java.util.Locale;
import java.lang.reflect.Array;
import java.util.Arrays;

public class RegisterActivity extends AppCompatActivity {

    //key use to send new email back to login screen
    public static final String EXTRA_EMAIL = "extra_email";

    //view
    private MaterialToolbar toolbar;
    private TextInputLayout tilName, tilEmail, tilPassword, tilConfirmPassword, tilQuestion, tilAnswer;
    private TextInputEditText etName, etEmail, etPassword, etConfirmPassword, etAnswer;
    private MaterialAutoCompleteTextView dropdownQuestion;
    private Button btnRegister, btnGoToLogin;
    private ProgressBar progressRegister;

    //security questions
    private String[] questions;
    private String[] questionKeys;

    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_register);
        applyWindowInsets();

        bindViews();
        setupQuestionDropdown();
        setupListeners();

    }

    //--------setup--------

    //keep content away from system board AND keyboard
    private void applyWindowInsets(){
        View root = findViewById(R.id.main);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    private void bindViews(){
        toolbar = findViewById(R.id.toolbar);
        tilName = findViewById(R.id.tilName);
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        tilConfirmPassword = findViewById(R.id.tilConfirmPassword);
        tilQuestion = findViewById(R.id.tilQuestion);
        tilAnswer = findViewById(R.id.tilAnswer);
        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        etAnswer = findViewById(R.id.etAnswer);
        dropdownQuestion = findViewById(R.id.dropdownQuestion);
        btnRegister = findViewById(R.id.btnRegister);
        btnGoToLogin = findViewById(R.id.btnGoToLogin);
        progressRegister = findViewById(R.id.progressRegister);
    }

    //fill dropdown with security questions (in current language)
    private void setupQuestionDropdown(){
        questions = getResources().getStringArray(R.array.security_questions);
        questionKeys = getResources().getStringArray(R.array.security_question_keys);

        dropdownQuestion.setSimpleItems(questions);
        dropdownQuestion.setOnItemClickListener((parent, view, position, id) ->
                tilQuestion.setError(null));
    }

    private void setupListeners(){

        //back arrow & login link both return to login screen
        toolbar.setNavigationOnClickListener(v -> finish());
        btnGoToLogin.setOnClickListener(v -> finish());

        btnRegister.setOnClickListener(v -> attemptRegister());

        //press done on answer field also submit
        etAnswer.setOnEditorActionListener((v, actionId, event) -> {
            if(actionId == EditorInfo.IME_ACTION_DONE){
                attemptRegister();
                return true;
            }
            return false;
        });
    }

    //--------register--------

    //step1: validate every field on screen
    private void attemptRegister(){
        clearErrors();

        String name = textOf(etName).trim().replaceAll("\\s+", " ");
        String email = textOf(etEmail).trim().toLowerCase(Locale.ROOT);
        String password = textOf(etPassword);
        String confirmPassword = textOf(etConfirmPassword);
        int questionIndex = Arrays.asList(questions).indexOf(dropdownQuestion.getText().toString());
        String answer = PasswordUtils.normalizeAnswer(textOf(etAnswer));

        boolean valid = true;

        //name
        if(name.isEmpty()){
            tilName.setError(getString(R.string.error_name_required));
            valid = false;
        }

        //email
        if(email.isEmpty()){
            tilEmail.setError(getString(R.string.error_email_required));
            valid = false;
        }else if(!Patterns.EMAIL_ADDRESS.matcher(email).matches()){
            tilEmail.setError(getString(R.string.error_email_invalid));
            valid = false;
        }

        //password
        if (!PasswordUtils.isStrongPassword(password)) {
            tilPassword.setError(getString(R.string.error_password_weak));
            valid = false;
        }

        if (confirmPassword.isEmpty() || !confirmPassword.equals(password)){
            tilConfirmPassword.setError(getString(R.string.error_password_mismatch));
            valid = false;
        }

        //questions
        if (questionIndex < 0){
            tilQuestion.setError(getString(R.string.error_question_required));
            valid = false;
        }

        if(answer.isEmpty()){
            tilAnswer.setError(getString(R.string.error_answer_required));
            valid = false;
        }

        if(valid){
            performRegister(name, email, password, questionKeys[questionIndex], answer);
        }
    }


    //step 2: hash the secret and save new user (bg thread)
    private void performRegister(String name, String email, String password, String questionKey, String answer){
        setLoading(true);

        AppDatabase.databaseExecutor.execute(() -> {
            try{
                UserDao userDao = AppDatabase.getInstance(this).userDao();

                //a. email already used?
                if (userDao.findByEmail(email) != null){
                    showEmailTaken();
                    return;
                }

                //b. hash pass and security answer, each w one salt
                String passwordSalt = PasswordUtils.generateSalt();
                String answerSalt = PasswordUtils.generateSalt();

                User user = new User();
                user.setFullName(name);
                user.setEmail(email);
                user.setPasswordSalt(passwordSalt);
                user.setPasswordHash(PasswordUtils.hash(password, passwordSalt));
                user.setSecurityQuestion(questionKey);
                user.setSecurityAnswerSalt(answerSalt);
                user.setSecurityAnswerHash(PasswordUtils.hash(answer, answerSalt));
                user.setAuthProvider(User.PROVIDER_LOCAL);

                //c. save to db
                userDao.insert(user);

                runOnUiThread(() -> onRegisterSuccess(email));

            }catch(SQLiteConstraintException e){
                //unique email index blocked duplicate
                showEmailTaken();
            }catch (Exception e){
                showGenericError();
            }
        });
    }

    //step 3: go back to login and pass new email so its pre filled
    private void onRegisterSuccess(String email){
        if (isFinishing() || isDestroyed()) return;

        Toast.makeText(this, R.string.msg_register_success,
                Toast.LENGTH_LONG).show();

        Intent result = new Intent();
        result.putExtra(EXTRA_EMAIL, email);
        setResult(RESULT_OK, result);
        finish();
    }

    //--------helpers--------
    private void showEmailTaken(){
        runOnUiThread(() -> {
            if(isFinishing() || isDestroyed()) return;
            setLoading(false);
            tilEmail.setError(getString(R.string.error_email_taken));
        });
    }

    private void showGenericError(){
        runOnUiThread(() -> {
            if(isFinishing() || isDestroyed()) return;
            setLoading(false);
            Toast.makeText(this, R.string.error_generic, Toast.LENGTH_LONG).show();
        });
    }

    private void clearErrors(){
        tilName.setError(null);
        tilEmail.setError(null);
        tilPassword.setError(null);
        tilConfirmPassword.setError(null);
        tilQuestion.setError(null);
        tilAnswer.setError(null);
    }

    private void setLoading(boolean loading) {
        progressRegister.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnRegister.setEnabled(!loading);
        btnGoToLogin.setEnabled(!loading);
    }

    private String textOf(TextInputEditText field){
        return field.getText() == null ? "" : field.getText().toString();
    }

}
