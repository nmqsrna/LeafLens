//date: 07_12_2026
//supervisor home (placeholder): greeting, name, log out
//real version (detection results + staff accounts) comes later

package com.leaflens.app.ui.supervisor;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.leaflens.app.R;
import com.leaflens.app.ui.auth.LoginActivity;
import com.leaflens.app.utils.SessionManager;

public class SupervisorHomeActivity extends AppCompatActivity {

    private SessionManager session;

    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);

        //security: only a logged in supervisor can stay here
        session = new SessionManager(this);
        if(!session.isLoggedIn() || !session.isSupervisor()){
            goToLogin();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_supervisor_home);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        //show supervisor's name (saved at login)
        TextView tvName = findViewById(R.id.tvSupervisorName);
        tvName.setText(session.getName());

        findViewById(R.id.btnLogout).setOnClickListener(v -> confirmLogout());
    }

    //ask "log out?" before logging out
    private void confirmLogout(){
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dialog_logout_title)
                .setMessage(R.string.dialog_logout_message)
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_logout, (dialog, which) -> {
                    session.logout();
                    goToLogin();
                })
                .show();
    }

    //open login and clear this screen from back stack
    private void goToLogin(){
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}