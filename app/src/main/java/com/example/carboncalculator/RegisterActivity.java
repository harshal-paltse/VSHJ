package com.example.carboncalculator;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.Toast;
import com.google.firebase.auth.FirebaseUser;
import java.util.HashMap;
import java.util.Map;

public class RegisterActivity extends BaseActivity {

    private EditText    etName, etUsername, etEmail, etPassword, etConfirm;
    private Spinner     spinnerArea;
    private ProgressBar progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        etName      = findViewById(R.id.etRegName);
        etUsername  = findViewById(R.id.etRegUsername);
        etEmail     = findViewById(R.id.etRegEmail);
        etPassword  = findViewById(R.id.etRegPassword);
        etConfirm   = findViewById(R.id.etRegConfirm);
        spinnerArea = findViewById(R.id.spinnerRegArea);
        progressBar = findViewById(R.id.progressRegister);

        if (progressBar != null) progressBar.setVisibility(View.GONE);

        findViewById(R.id.btnRegister).setOnClickListener(v -> register());
        findViewById(R.id.tvGoLogin).setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
    }

    private void register() {
        String name     = etName.getText().toString().trim();
        String username = etUsername.getText().toString().trim();
        String email    = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();
        String confirm  = etConfirm.getText().toString();
        String area     = spinnerArea.getSelectedItem().toString();

        // Validation
        if (name.isEmpty() || username.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
            return;
        }
        if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, "Please enter a valid email address", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!password.equals(confirm)) {
            Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show();
            return;
        }
        if (password.length() < 6) {
            Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
            return;
        }

        setLoading(true);

        // Create Firebase Auth user
        FirebaseManager.auth()
            .createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener(task -> {
                if (!task.isSuccessful()) {
                    setLoading(false);
                    String err = task.getException() != null
                        ? task.getException().getMessage() : "Registration failed";
                    Toast.makeText(this, err, Toast.LENGTH_LONG).show();
                    return;
                }

                FirebaseUser firebaseUser = FirebaseManager.currentUser();
                if (firebaseUser == null) { setLoading(false); return; }

                String uid = firebaseUser.getUid();

                // Write user profile to /users/<uid> (matches DB rules)
                Map<String, Object> profile = new HashMap<>();
                profile.put("name",            name);
                profile.put("username",        username);
                profile.put("email",           email);
                profile.put("area",            area);
                profile.put("accountType",     "individual");
                profile.put("annualEmissions", 0);
                profile.put("trees",           0);
                profile.put("points",          0);
                profile.put("streak",          0);

                FirebaseManager.userRef(uid)
                    .setValue(profile)
                    .addOnCompleteListener(dbTask -> {
                        setLoading(false);
                        if (!dbTask.isSuccessful()) {
                            Toast.makeText(this, "Profile save failed, please try again",
                                Toast.LENGTH_LONG).show();
                            return;
                        }

                        // Cache in SharedPreferences for fast local reads
                        SharedPreferences prefs = getSharedPreferences(
                            MainActivity.PREFS, MODE_PRIVATE);
                        prefs.edit()
                            .putString("loggedInUser",  uid)
                            .putString("username",      name)
                            .putString("userEmail",     email)
                            .putString("userArea",      area)
                            .putInt   ("trees_"  + uid, 0)
                            .putInt   ("points_" + uid, 0)
                            .apply();

                        Toast.makeText(this, "Account created! Welcome " + name,
                            Toast.LENGTH_SHORT).show();
                        startActivity(new Intent(this, MainActivity.class));
                        finish();
                    });
            });
    }

    private void setLoading(boolean on) {
        if (progressBar != null)
            progressBar.setVisibility(on ? View.VISIBLE : View.GONE);
        View btn = findViewById(R.id.btnRegister);
        if (btn != null) btn.setEnabled(!on);
    }
}
