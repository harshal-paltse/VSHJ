package com.example.carboncalculator;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ValueEventListener;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends BaseActivity {

    static final String PREFS = "CarbonPrefs";

    private EcoScoreView ecoScoreView;
    private TextView tvGreeting, tvUsername, tvDateLabel;
    private TextView tvCO2Value, tvCO2Trees, tvTodayCO2;
    private TextView tvTreeCount, tvPointsValue, tvStreakValue, tvBadge;
    private TextView tvTreeGoalPct, tvTreeGoalSub, tvDailyTip;
    private TextView tvWeekCO2, tvWeekAvgHome, tvWeekDaysTracked;
    private ProgressBar pbTreeGoal;

    private static final String[] TIPS = {
        "💡 Switch off lights when leaving a room — saves up to 10% electricity.",
        "🚶 Walk or cycle for trips under 2 km — zero CO₂, great for health!",
        "🌿 Plant a tree today — each tree absorbs ~21 kg CO₂ per year.",
        "♻️ Segregate your waste — wet, dry, and e-waste separately.",
        "🚿 Reduce shower time by 2 min — saves 10 litres of water.",
        "🥗 Skip meat one day a week — saves ~3.3 kg CO₂ per meal.",
        "🔌 Unplug chargers when not in use — standby power adds up.",
        "🌊 Never dump waste near rivers — protect your local water bodies.",
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Guard: require Firebase Auth login
        if (!FirebaseManager.isLoggedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_main);
        bindViews();
        loadDataFromFirebase();
        setupNav();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Refresh local CO2/streak data from SharedPreferences on resume
        // (TrackActivity writes locally for immediate feedback)
        loadLocalStats();
    }

    private void bindViews() {
        tvGreeting        = findViewById(R.id.tvGreeting);
        tvUsername        = findViewById(R.id.tvUsername);
        tvDateLabel       = findViewById(R.id.tvDateLabel);
        tvCO2Value        = findViewById(R.id.tvCO2Value);
        tvCO2Trees        = findViewById(R.id.tvCO2Trees);
        tvTodayCO2        = findViewById(R.id.tvTodayCO2);
        tvTreeCount       = findViewById(R.id.tvTreeCount);
        tvPointsValue     = findViewById(R.id.tvPointsValue);
        tvStreakValue     = findViewById(R.id.tvStreakValue);
        tvBadge           = findViewById(R.id.tvBadge);
        tvTreeGoalPct     = findViewById(R.id.tvTreeGoalPct);
        tvTreeGoalSub     = findViewById(R.id.tvTreeGoalSub);
        pbTreeGoal        = findViewById(R.id.pbTreeGoal);
        tvDailyTip        = findViewById(R.id.tvDailyTip);
        tvWeekCO2         = findViewById(R.id.tvWeekCO2);
        tvWeekAvgHome     = findViewById(R.id.tvWeekAvgHome);
        tvWeekDaysTracked = findViewById(R.id.tvWeekDaysTracked);
        ecoScoreView      = findViewById(R.id.ecoScoreView);
    }

    // ── Load profile + trees/points from Firebase ─────────────────────────────
    private void loadDataFromFirebase() {
        String uid = FirebaseManager.uid();
        if (uid == null) return;

        FirebaseManager.userRef(uid)
            .addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snap) {
                    String name   = snap.child("name").getValue(String.class);
                    String area   = snap.child("area").getValue(String.class);
                    Integer trees = snap.child("trees").getValue(Integer.class);
                    Integer pts   = snap.child("points").getValue(Integer.class);
                    Integer stk   = snap.child("streak").getValue(Integer.class);

                    int treeCount = trees  != null ? trees  : 0;
                    int points    = pts    != null ? pts    : 0;
                    int streak    = stk    != null ? stk    : 0;

                    // Update local cache
                    SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
                    prefs.edit()
                        .putString("username",      name != null ? name : "User")
                        .putString("userArea",      area != null ? area : "Mumbai")
                        .putInt   ("trees_"  + uid, treeCount)
                        .putInt   ("points_" + uid, points)
                        .putInt   ("streak_" + uid, streak)
                        .apply();

                    renderProfile(name != null ? name : "User", treeCount, points, streak);
                }

                @Override
                public void onCancelled(@NonNull DatabaseError e) {
                    // Fall back to cached data
                    loadLocalStats();
                }
            });

        loadLocalStats();
    }

    // ── Render from local SharedPreferences (fast, used on resume) ────────────
    private void loadLocalStats() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String uid    = FirebaseManager.uid();
        String name   = prefs.getString("username",   "User");
        int streak    = uid != null ? prefs.getInt("streak_"  + uid, 0) : 0;
        int points    = uid != null ? prefs.getInt("points_"  + uid, 0) : 0;
        int trees     = uid != null ? prefs.getInt("trees_"   + uid, 0) : 0;
        renderProfile(name, trees, points, streak);
    }

    private void renderProfile(String name, int trees, int points, int streak) {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String uid = FirebaseManager.uid();

        // Greeting
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String greeting = hour < 12 ? getString(R.string.greeting_morning)
                        : hour < 17 ? getString(R.string.greeting_afternoon)
                        : getString(R.string.greeting_evening);
        tvGreeting.setText(greeting);
        tvUsername.setText(name);

        // Date
        tvDateLabel.setText(
            new SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(new Date()));

        // CO2 saved total (from trees)
        double co2Saved = trees * 21.0;
        tvCO2Value.setText(String.format(Locale.getDefault(), "%.1f", co2Saved));
        tvCO2Trees.setText("🌳 " + trees + " " + getString(R.string.label_trees_planted));

        // Today's CO2 footprint (local log)
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
        float todayCO2 = uid != null
            ? prefs.getFloat("co2_" + uid + "_" + today, 0f) : 0f;
        tvTodayCO2.setText(String.format(Locale.getDefault(), "%.1f kg", todayCO2));

        tvTreeCount.setText(String.valueOf(trees));
        tvPointsValue.setText(String.valueOf(points));
        tvStreakValue.setText(String.valueOf(streak));

        // Eco score
        ecoScoreView.setScore(Math.min(trees * 10, 100));

        // Badge
        String badge;
        if      (trees >= 20) badge = "🌳 " + getString(R.string.badge_forest_guardian);
        else if (trees >= 10) badge = "🌿 " + getString(R.string.badge_green_champion);
        else if (trees >= 5)  badge = "🌱 " + getString(R.string.badge_eco_warrior);
        else if (trees >= 1)  badge = "🪴 " + getString(R.string.badge_tree_planter);
        else                  badge = "🌍 " + getString(R.string.badge_eco_starter);
        tvBadge.setText(badge);

        // Tree goal progress (goal = 10)
        int goal = 10, pct = Math.min((trees * 100) / goal, 100);
        pbTreeGoal.setProgress(pct);
        tvTreeGoalPct.setText(pct + "%");
        int remaining = Math.max(0, goal - trees);
        tvTreeGoalSub.setText(remaining > 0
            ? remaining + " " + getString(R.string.label_trees_to_goal)
            : getString(R.string.label_goal_reached));

        // Daily tip
        tvDailyTip.setText(TIPS[Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % TIPS.length]);

        // Weekly summary (local logs)
        long now = System.currentTimeMillis(), DAY = 86400000L;
        SimpleDateFormat dateFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        float weekTotal = 0f; int daysTracked = 0;
        for (int i = 0; i < 7; i++) {
            String key = uid != null
                ? "co2_" + uid + "_" + dateFmt.format(new Date(now - i * DAY)) : "";
            float val = prefs.getFloat(key, -1f);
            if (val >= 0) { weekTotal += val; daysTracked++; }
        }
        float weekAvg = daysTracked > 0 ? weekTotal / daysTracked : 0f;
        tvWeekCO2.setText(String.format(Locale.getDefault(), "%.1f", weekTotal));
        tvWeekAvgHome.setText(String.format(Locale.getDefault(), "%.1f", weekAvg));
        tvWeekDaysTracked.setText(daysTracked + "/7");
    }

    private void setupNav() {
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
        findViewById(R.id.fabChat).setOnClickListener(v ->
            startActivity(new Intent(this, ChatBotActivity.class)));
        findViewById(R.id.navProfile).setOnClickListener(v ->
            startActivity(new Intent(this, ProfileActivity.class)));
        View riverCard = findViewById(R.id.cardRiverMonitor);
        if (riverCard != null)
            riverCard.setOnClickListener(v ->
                startActivity(new Intent(this, RiverMonitorActivity.class)));
    }
}
