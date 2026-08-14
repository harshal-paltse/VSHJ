package com.example.carboncalculator;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ValueEventListener;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ProfileActivity extends BaseActivity {

    private LinearLayout riverReportsContainer;
    private TextView     tvNoRiverReports;
    private final Handler      timerHandler   = new Handler(Looper.getMainLooper());
    private final List<Runnable> timerRunnables = new ArrayList<>();

    private String uid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        uid                   = FirebaseManager.uid();
        riverReportsContainer = findViewById(R.id.riverReportsContainer);
        tvNoRiverReports      = findViewById(R.id.tvNoRiverReports);

        loadProfile();
        loadRiverReports();
        setupButtons();
        setupNav();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        for (Runnable r : timerRunnables) timerHandler.removeCallbacks(r);
    }

    // ── Load profile from Firebase ────────────────────────────────────────────
    private void loadProfile() {
        if (uid == null) return;

        FirebaseManager.userRef(uid).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snap) {
                String name   = snap.child("name").getValue(String.class);
                String email  = snap.child("email").getValue(String.class);
                String area   = snap.child("area").getValue(String.class);
                Integer trees = snap.child("trees").getValue(Integer.class);
                Integer pts   = snap.child("points").getValue(Integer.class);

                int treeCount = trees != null ? trees : 0;
                int points    = pts   != null ? pts   : 0;

                ((TextView) findViewById(R.id.tvProfileName)).setText(
                    name != null ? name : "User");
                ((TextView) findViewById(R.id.tvProfileUsername)).setText(
                    "@" + (email != null ? email.split("@")[0] : uid));
                ((TextView) findViewById(R.id.tvProfileArea)).setText(
                    "📍 " + (area != null ? area : "India"));
                ((TextView) findViewById(R.id.tvProfileTrees)).setText(
                    String.valueOf(treeCount));
                ((TextView) findViewById(R.id.tvProfilePoints)).setText(
                    String.valueOf(points));

                String emoji, label;
                if      (treeCount >= 20) { emoji = "🌳"; label = "Forest Guardian"; }
                else if (treeCount >= 10) { emoji = "🌿"; label = "Green Champion"; }
                else if (treeCount >= 5)  { emoji = "🌱"; label = "Eco Warrior"; }
                else if (treeCount >= 1)  { emoji = "🪴"; label = "Tree Planter"; }
                else                      { emoji = "🌍"; label = "Eco Starter"; }

                ((TextView) findViewById(R.id.tvProfileBadge)).setText(emoji);
                ((TextView) findViewById(R.id.tvProfileBadgeLabel)).setText(label);
            }
            @Override public void onCancelled(@NonNull DatabaseError e) {}
        });
    }

    // ── Load river reports from Firebase /incidents (filtered by uid) ────────
    private void loadRiverReports() {
        if (uid == null) {
            tvNoRiverReports.setText("Not logged in.");
            return;
        }

        tvNoRiverReports.setText("Loading reports...");
        tvNoRiverReports.setVisibility(View.VISIBLE);

        // Read ALL incidents then filter client-side — avoids needing .indexOn rule
        FirebaseManager.incidentsRef()
            .addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snap) {
                    int count = 0;
                    for (DataSnapshot child : snap.getChildren()) {
                        String reporterUid = child.child("reporterUid").getValue(String.class);
                        if (!uid.equals(reporterUid)) continue; // skip other users

                        String time   = child.child("displayTime").getValue(String.class);
                        String desc   = child.child("description").getValue(String.class);
                        Double lat    = child.child("latitude").getValue(Double.class);
                        Double lon    = child.child("longitude").getValue(Double.class);
                        Long   sentAt = child.child("reportedAt").getValue(Long.class);
                        String status = child.child("status").getValue(String.class);
                        String key    = child.getKey();

                        String location = (lat != null && lon != null)
                            ? String.format(Locale.getDefault(), "%.5f, %.5f", lat, lon)
                            : "Unknown location";
                        if (time   == null) time   = "Unknown time";
                        if (desc   == null) desc   = "No description";
                        if (status == null) status = "active";

                        addReportCard(time, desc, location,
                            sentAt != null ? sentAt : 0L, status, key);
                        count++;
                    }

                    if (count > 0) {
                        tvNoRiverReports.setVisibility(View.GONE);
                    } else {
                        tvNoRiverReports.setText("No river reports submitted yet.");
                        tvNoRiverReports.setVisibility(View.VISIBLE);
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError e) {
                    tvNoRiverReports.setText("Failed to load reports. Check connection.");
                    tvNoRiverReports.setVisibility(View.VISIBLE);
                }
            });
    }

    private void addReportCard(String time, String desc, String location,
                                long sentAt, String status, String reportKey) {
        boolean active = "active".equals(status);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(Color.parseColor("#FFFFFF"));
        int p = dp(12);
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(10));
        card.setLayoutParams(lp);

        TextView tvStatus = new TextView(this);
        tvStatus.setText((active ? "🔴 Active" : "✅ Resolved") + "  •  " + time);
        tvStatus.setTextColor(active
            ? Color.parseColor("#F97316") : Color.parseColor("#3DAB57"));
        tvStatus.setTextSize(11f);
        card.addView(tvStatus);

        TextView tvDesc = new TextView(this);
        tvDesc.setText("🌊 " + desc);
        tvDesc.setTextColor(Color.parseColor("#2D2010"));
        tvDesc.setTextSize(13f);
        tvDesc.setPadding(0, dp(4), 0, 0);
        card.addView(tvDesc);

        TextView tvLoc = new TextView(this);
        tvLoc.setText("📍 " + location);
        tvLoc.setTextColor(Color.parseColor("#7C6652"));
        tvLoc.setTextSize(11f);
        tvLoc.setPadding(0, dp(2), 0, 0);
        card.addView(tvLoc);

        // Live countdown timer for active reports
        Runnable[] cardTimerRef = {null};
        if (active && sentAt > 0) {
            TextView tvTimer = new TextView(this);
            tvTimer.setTextSize(13f);
            tvTimer.setTypeface(android.graphics.Typeface.MONOSPACE);
            tvTimer.setPadding(0, dp(6), 0, 0);
            card.addView(tvTimer);

            cardTimerRef[0] = new Runnable() {
                @Override public void run() {
                    long elapsed = (System.currentTimeMillis() - sentAt) / 1000;
                    long h = elapsed / 3600, m = (elapsed % 3600) / 60, s = elapsed % 60;
                    tvTimer.setText(String.format(Locale.getDefault(),
                        "⏱ %02d:%02d:%02d since report", h, m, s));
                    tvTimer.setTextColor(elapsed < 1800
                        ? Color.parseColor("#3DAB57")
                        : elapsed < 7200
                            ? Color.parseColor("#F97316")
                            : Color.parseColor("#E05D44"));
                    timerHandler.postDelayed(this, 1000);
                }
            };
            timerRunnables.add(cardTimerRef[0]);
            timerHandler.post(cardTimerRef[0]);
        }

        // Action buttons for active reports
        if (active) {
            LinearLayout btnRow = new LinearLayout(this);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rowLp.setMargins(0, dp(8), 0, 0);
            btnRow.setLayoutParams(rowLp);

            // Remind button
            com.google.android.material.button.MaterialButton btnRemind =
                new com.google.android.material.button.MaterialButton(this);
            btnRemind.setText("🔔 Remind");
            btnRemind.setTextSize(12f);
            btnRemind.setTextColor(Color.WHITE);
            btnRemind.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(Color.parseColor("#3B82F6")));
            LinearLayout.LayoutParams remindLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(38));
            remindLp.setMargins(0, 0, dp(8), 0);
            btnRemind.setLayoutParams(remindLp);
            btnRemind.setCornerRadius(dp(19));
            btnRemind.setOnClickListener(v -> {
                SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
                String username = prefs.getString("username", "Anonymous");
                String mapsLink = String.format(Locale.US,
                    "https://maps.google.com/?q=%s", location.replace(", ", ","));
                String smsMsg = "REMINDER: RIVER POLLUTION ALERT\n"
                    + "Reporter: " + username + "\n"
                    + "Location: " + location + "\n"
                    + "Details: " + desc + "\n"
                    + "Map: " + mapsLink + "\n"
                    + "This issue has NOT been resolved. Please act. - Carbon Calculator App";
                RiverMonitorActivity.sendSmsToNumbers(this, smsMsg);
                Toast.makeText(this, "Reminder sent!", Toast.LENGTH_SHORT).show();
            });

            // Done button — marks resolved in Firebase
            com.google.android.material.button.MaterialButton btnDone =
                new com.google.android.material.button.MaterialButton(this);
            btnDone.setText("✅ Done");
            btnDone.setTextSize(12f);
            btnDone.setTextColor(Color.WHITE);
            btnDone.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(Color.parseColor("#3DAB57")));
            LinearLayout.LayoutParams doneLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(38));
            btnDone.setLayoutParams(doneLp);
            btnDone.setCornerRadius(dp(19));
            btnDone.setOnClickListener(v -> {
                if (cardTimerRef[0] != null) {
                    timerHandler.removeCallbacks(cardTimerRef[0]);
                    timerRunnables.remove(cardTimerRef[0]);
                    cardTimerRef[0] = null;
                }
                // Update Firebase
                FirebaseManager.incidentsRef()
                    .child(reportKey).child("status").setValue("resolved");

                tvStatus.setText("✅ Resolved  •  " + time);
                tvStatus.setTextColor(Color.parseColor("#3DAB57"));
                btnRow.setVisibility(View.GONE);
                Toast.makeText(this, "Report marked as resolved!", Toast.LENGTH_SHORT).show();
            });

            btnRow.addView(btnRemind);
            btnRow.addView(btnDone);
            card.addView(btnRow);
        }

        riverReportsContainer.addView(card, 0);
    }

    private void setupButtons() {
        updateLanguageButtonLabel();
        findViewById(R.id.btnLanguage).setOnClickListener(v -> toggleLanguage());
        findViewById(R.id.btnViewLeaderboard).setOnClickListener(v ->
            startActivity(new Intent(this, LeaderboardActivity.class)));
        findViewById(R.id.btnLogout).setOnClickListener(v ->
            new AlertDialog.Builder(this)
                .setTitle("Log Out")
                .setMessage("Are you sure you want to log out?")
                .setPositiveButton("Log Out", (d, w) -> logout())
                .setNegativeButton("Cancel", null)
                .show());
    }

    private void updateLanguageButtonLabel() {
        String current = LocaleHelper.getPersistedLocale(this);
        String label;
        switch (current) {
            case "mr": label = "🌐  Switch to Hindi / हिंदी"; break;
            case "hi": label = "🌐  Switch to English"; break;
            default:   label = "🌐  Switch to Marathi / मराठी"; break;
        }
        ((com.google.android.material.button.MaterialButton)
            findViewById(R.id.btnLanguage)).setText(label);
    }

    private void toggleLanguage() {
        String current = LocaleHelper.getPersistedLocale(this);
        String next;
        switch (current) {
            case "en": next = "mr"; break;
            case "mr": next = "hi"; break;
            default:   next = "en"; break;
        }
        LocaleHelper.setLocale(this, next);
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    private void logout() {
        // Sign out from Firebase
        FirebaseManager.auth().signOut();
        // Clear local session
        getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
            .edit().remove("loggedInUser").apply();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    private void setupNav() {
        findViewById(R.id.navHome).setOnClickListener(v -> {
            startActivity(new Intent(this, MainActivity.class)); finish();
        });
        findViewById(R.id.navScan).setOnClickListener(v ->
            startActivity(new Intent(this, ScanActivity.class)));
        findViewById(R.id.navTrack).setOnClickListener(v ->
            startActivity(new Intent(this, TrackActivity.class)));
        findViewById(R.id.navTrees).setOnClickListener(v ->
            startActivity(new Intent(this, TreeLogActivity.class)));
        findViewById(R.id.navTerritory).setOnClickListener(v ->
            startActivity(new Intent(this, TerritoryActivity.class)));
        findViewById(R.id.navNGOs).setOnClickListener(v ->
            startActivity(new Intent(this, NGOsActivity.class)));
        findViewById(R.id.navProfile).setOnClickListener(v -> { /* already here */ });
    }

    private int dp(int val) {
        return (int)(val * getResources().getDisplayMetrics().density);
    }
}
