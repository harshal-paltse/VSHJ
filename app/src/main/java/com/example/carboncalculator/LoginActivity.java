package com.example.carboncalculator;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Toast;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ValueEventListener;

public class LoginActivity extends BaseActivity {

    private EditText    etUsername, etPassword;
    private ProgressBar progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Auto-login if Firebase session still alive
        if (FirebaseManager.isLoggedIn()) {
            goMain();
            return;
        }

        setContentView(R.layout.activity_login);

        etUsername  = findViewById(R.id.etLoginUsername);
        etPassword  = findViewById(R.id.etLoginPassword);
        progressBar = findViewById(R.id.progressLogin);

        if (progressBar != null) progressBar.setVisibility(View.GONE);

        findViewById(R.id.btnLogin).setOnClickListener(v -> login());
        findViewById(R.id.tvGoRegister).setOnClickListener(v -> {
            startActivity(new Intent(this, RegisterActivity.class));
            finish();
        });
    }

    private void login() {
        String email    = etUsername.getText().toString().trim();
        String password = etPassword.getText().toString();

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Enter email and password", Toast.LENGTH_SHORT).show();
            return;
        }

        setLoading(true);

        FirebaseManager.auth()
            .signInWithEmailAndPassword(email, password)
            .addOnCompleteListener(task -> {
                if (!task.isSuccessful()) {
                    setLoading(false);
                    String err = task.getException() != null
                        ? task.getException().getMessage() : "Login failed";
                    Toast.makeText(this, err, Toast.LENGTH_LONG).show();
                    return;
                }

                FirebaseUser user = FirebaseManager.currentUser();
                if (user == null) { setLoading(false); return; }

                // Load user profile into SharedPreferences for local fast access
                FirebaseManager.userRef(user.getUid())
                    .addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(DataSnapshot snap) {
                            SharedPreferences prefs = getSharedPreferences(
                                MainActivity.PREFS, MODE_PRIVATE);
                            prefs.edit()
                                .putString("loggedInUser", user.getUid())
                                .putString("username", snap.child("name").getValue(String.class) != null
                                    ? snap.child("name").getValue(String.class) : email)
                                .putString("userEmail",  email)
                                .putString("userArea",   snap.child("area").getValue(String.class) != null
                                    ? snap.child("area").getValue(String.class) : "Mumbai")
                                .apply();
                            setLoading(false);
                            goMain();
                        }
                        @Override
                        public void onCancelled(DatabaseError e) {
                            setLoading(false);
                            goMain(); // proceed even if profile read fails
                        }
                    });
            });
    }

    private void setLoading(boolean on) {
        if (progressBar != null)
            progressBar.setVisibility(on ? View.VISIBLE : View.GONE);
        View btn = findViewById(R.id.btnLogin);
        if (btn != null) btn.setEnabled(!on);
    }

    private void goMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
