package com.example.carboncalculator;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class TrackActivity extends BaseActivity {

    // India-specific emission factors (IPCC / CEA 2022)
    private static final double KG_PER_KM_CAR      = 0.192;
    private static final double KG_PER_KWH         = 0.716;
    private static final double KG_PER_SERVING     = 3.3;
    private static final double KG_PER_LITER       = 0.000298;
    private static final double KG_PER_KG_WASTE    = 0.5;
    private static final double KG_PER_ITEM        = 6.0;
    private static final double KG_PER_HOUR_DIGITAL = 0.036;

    private TextView tvFootprintValue, tvImpactLabel;
    private TextView tvTravelKm, tvTravelKg, tvElecKwh, tvElecKg;
    private TextView tvMeatServings, tvMeatKg, tvWaterL, tvWaterKg;
    private TextView tvWasteKgLabel, tvWasteKg, tvShoppingItems, tvShoppingKg;
    private TextView tvDigitalHours, tvDigitalKg, tvWeekAvg;
    private SeekBar seekTravel, seekElectricity, seekMeat, seekWater;
    private SeekBar seekWaste, seekShopping, seekDigital;
    private WeeklyChartView weeklyChart;
    private Button btnCalculate;

    private String uid;
    private String todayKey; // "co2_<uid>_yyyy-MM-dd"

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_track);

        uid      = FirebaseManager.uid();
        todayKey = "co2_" + uid + "_" + todayDate();

        bindViews();
        setupSliders();
        loadWeeklyChart();
        setupNav();
    }

    private void bindViews() {
        tvFootprintValue = findViewById(R.id.tvFootprintValue);
        tvImpactLabel    = findViewById(R.id.tvImpactLabel);
        tvTravelKm       = findViewById(R.id.tvTravelKm);
        tvTravelKg       = findViewById(R.id.tvTravelKg);
        tvElecKwh        = findViewById(R.id.tvElecKwh);
        tvElecKg         = findViewById(R.id.tvElecKg);
        tvMeatServings   = findViewById(R.id.tvMeatServings);
        tvMeatKg         = findViewById(R.id.tvMeatKg);
        tvWaterL         = findViewById(R.id.tvWaterL);
        tvWaterKg        = findViewById(R.id.tvWaterKg);
        tvWasteKgLabel   = findViewById(R.id.tvWasteKgLabel);
        tvWasteKg        = findViewById(R.id.tvWasteKg);
        tvShoppingItems  = findViewById(R.id.tvShoppingItems);
        tvShoppingKg     = findViewById(R.id.tvShoppingKg);
        tvDigitalHours   = findViewById(R.id.tvDigitalHours);
        tvDigitalKg      = findViewById(R.id.tvDigitalKg);
        seekTravel       = findViewById(R.id.seekTravel);
        seekElectricity  = findViewById(R.id.seekElectricity);
        seekMeat         = findViewById(R.id.seekMeat);
        seekWater        = findViewById(R.id.seekWater);
        seekWaste        = findViewById(R.id.seekWaste);
        seekShopping     = findViewById(R.id.seekShopping);
        seekDigital      = findViewById(R.id.seekDigital);
        weeklyChart      = findViewById(R.id.weeklyChart);
        tvWeekAvg        = findViewById(R.id.tvWeekAvg);
        btnCalculate     = findViewById(R.id.btnCalculate);
    }

    private void setupSliders() {
        SeekBar.OnSeekBarChangeListener l = new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) { recalculate(); }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        };
        seekTravel.setOnSeekBarChangeListener(l);
        seekElectricity.setOnSeekBarChangeListener(l);
        seekMeat.setOnSeekBarChangeListener(l);
        seekWater.setOnSeekBarChangeListener(l);
        seekWaste.setOnSeekBarChangeListener(l);
        seekShopping.setOnSeekBarChangeListener(l);
        seekDigital.setOnSeekBarChangeListener(l);

        btnCalculate.setOnClickListener(v -> {
            recalculate();
            showResultDialog();
            saveToFirebase();
            btnCalculate.setEnabled(false);
            btnCalculate.setAlpha(0.5f);
            sendCarbonReportToUser();
            btnCalculate.postDelayed(() -> {
                btnCalculate.setEnabled(true);
                btnCalculate.setAlpha(1f);
            }, 5000);
        });
    }

    private double[] calculateEmissions() {
        int km       = seekTravel.getProgress();
        int kwh      = seekElectricity.getProgress();
        int servings = seekMeat.getProgress();
        int liters   = seekWater.getProgress();
        int wasteKg  = seekWaste.getProgress();
        int items    = seekShopping.getProgress();
        int hours    = seekDigital.getProgress();

        double travelKg    = km       * KG_PER_KM_CAR;
        double elecKg      = kwh      * KG_PER_KWH;
        double meatKg      = servings * KG_PER_SERVING;
        double waterKg     = liters   * KG_PER_LITER;
        double wasteEmit   = wasteKg  * KG_PER_KG_WASTE;
        double shopEmit    = items    * KG_PER_ITEM;
        double digitalEmit = hours    * KG_PER_HOUR_DIGITAL;
        double total = travelKg + elecKg + meatKg + waterKg + wasteEmit + shopEmit + digitalEmit;
        return new double[]{total, travelKg, elecKg, meatKg, waterKg, wasteEmit, shopEmit, digitalEmit};
    }

    private void recalculate() {
        double[] e = calculateEmissions();
        double total = e[0];

        int km       = seekTravel.getProgress();
        int kwh      = seekElectricity.getProgress();
        int servings = seekMeat.getProgress();
        int liters   = seekWater.getProgress();
        int wasteKg  = seekWaste.getProgress();
        int items    = seekShopping.getProgress();
        int hours    = seekDigital.getProgress();

        tvTravelKm.setText(km + " km");
        tvTravelKg.setText(String.format(Locale.getDefault(), "%.1f kg", e[1]));
        tvElecKwh.setText(kwh + " kWh");
        tvElecKg.setText(String.format(Locale.getDefault(), "%.1f kg", e[2]));
        tvMeatServings.setText(servings + " servings");
        tvMeatKg.setText(String.format(Locale.getDefault(), "%.1f kg", e[3]));
        tvWaterL.setText(liters + " L");
        tvWaterKg.setText(String.format(Locale.getDefault(), "%.1f kg", e[4]));
        tvWasteKgLabel.setText(wasteKg + " kg");
        tvWasteKg.setText(String.format(Locale.getDefault(), "%.1f kg", e[5]));
        tvShoppingItems.setText(items + " items");
        tvShoppingKg.setText(String.format(Locale.getDefault(), "%.1f kg", e[6]));
        tvDigitalHours.setText(hours + " hours");
        tvDigitalKg.setText(String.format(Locale.getDefault(), "%.1f kg", e[7]));
        tvFootprintValue.setText(String.format(Locale.getDefault(), "%.1f", total));
        tvImpactLabel.setText(total < 5  ? "🌿 Low Impact — Great job!"
                            : total < 15 ? "⚠️ Moderate Impact — Keep going!"
                            : "🔴 High Impact — Try to reduce!");

        // Save today's total locally for instant access in Main/Chat
        getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE)
            .edit().putFloat(todayKey, (float) total).apply();

        updateStreak();
        loadWeeklyChart();
    }

    // ── Save CO2 log to Firebase /co2_logs/<uid>/<newId> ─────────────────────
    private void saveToFirebase() {
        if (uid == null) return;
        double[] e = calculateEmissions();
        if (e[0] <= 0) return;

        // Determine dominant transport type from highest slider
        String transportType = "Car";
        int km = seekTravel.getProgress(), kwh = seekElectricity.getProgress();
        if (kwh > km) transportType = "electricity";

        Map<String, Object> log = new HashMap<>();
        log.put("transportType",  transportType);
        log.put("distanceKm",     (double) seekTravel.getProgress());
        log.put("emissionsTons",  e[0] / 1000.0); // convert kg → tons for DB rule
        log.put("timestamp",      ServerValue.TIMESTAMP);
        log.put("travelKg",       e[1]);
        log.put("electricityKg",  e[2]);
        log.put("meatKg",         e[3]);
        log.put("waterKg",        e[4]);
        log.put("wasteKg",        e[5]);
        log.put("shoppingKg",     e[6]);
        log.put("digitalKg",      e[7]);
        log.put("date",           todayDate());

        // push() generates a unique key under /co2_logs/<uid>/
        FirebaseManager.co2LogsRef(uid).push().setValue(log);

        // Also update annualEmissions on user profile
        FirebaseManager.userRef(uid).child("annualEmissions")
            .addListenerForSingleValueEvent(new ValueEventListener() {
                @Override public void onDataChange(@NonNull DataSnapshot snap) {
                    double current = snap.getValue(Double.class) != null
                        ? snap.getValue(Double.class) : 0.0;
                    FirebaseManager.userRef(uid)
                        .child("annualEmissions").setValue(current + e[0] / 1000.0);
                }
                @Override public void onCancelled(@NonNull DatabaseError e2) {}
            });
    }

    private void loadWeeklyChart() {
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        float[] values = new float[7];
        String[] labels = new String[7];
        long now = System.currentTimeMillis(), DAY = 86400000L;
        SimpleDateFormat dateFmt  = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        SimpleDateFormat labelFmt = new SimpleDateFormat("EEE", Locale.ENGLISH);
        float sum = 0;
        for (int i = 0; i < 7; i++) {
            long ts = now - (6 - i) * DAY;
            String key = "co2_" + uid + "_" + dateFmt.format(new Date(ts));
            values[i] = prefs.getFloat(key, 0f);
            labels[i] = labelFmt.format(new Date(ts));
            sum += values[i];
        }
        weeklyChart.setData(values, labels);
        tvWeekAvg.setText(String.format(Locale.getDefault(), "Avg: %.1f kg/day", sum / 7f));
    }

    private void updateStreak() {
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        String lastTracked = prefs.getString("lastTracked_" + uid, "");
        String today = todayDate();
        if (today.equals(lastTracked)) return;

        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.add(java.util.Calendar.DAY_OF_YEAR, -1);
        String yesterday = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            .format(cal.getTime());

        int streak = prefs.getInt("streak_" + uid, 0);
        streak = yesterday.equals(lastTracked) ? streak + 1 : 1;

        prefs.edit()
            .putInt   ("streak_" + uid,      streak)
            .putString("lastTracked_" + uid, today)
            .apply();

        // Sync streak to Firebase
        if (uid != null) {
            FirebaseManager.userRef(uid).child("streak").setValue(streak);
        }
    }

    private String todayDate() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
    }

    private void showResultDialog() {
        double[] e = calculateEmissions();
        double total = e[0];
        String level = total < 5 ? "🌿 Low Impact — Great job!"
                     : total < 15 ? "⚠️ Moderate Impact — Keep going!"
                     : "🔴 High Impact — Try to reduce!";
        String msg =
            "Total CO₂: " + String.format(Locale.getDefault(), "%.2f", total) + " kg\n\n"
            + level + "\n\n"
            + "Breakdown:\n"
            + "  🚗 Travel:      " + fmt(e[1]) + " kg\n"
            + "  ⚡ Electricity: " + fmt(e[2]) + " kg\n"
            + "  🍽 Meat:        " + fmt(e[3]) + " kg\n"
            + "  💧 Water:       " + fmt(e[4]) + " kg\n"
            + "  🗑 Waste:       " + fmt(e[5]) + " kg\n"
            + "  🛒 Shopping:    " + fmt(e[6]) + " kg\n"
            + "  💻 Digital:     " + fmt(e[7]) + " kg\n\n"
            + "🌳 Plant " + String.format(Locale.getDefault(), "%.1f", total / 21.0)
            + " tree(s) to offset today.\n📧 Report sent to your email!";
        new AlertDialog.Builder(this).setTitle("Your CO₂ Report")
            .setMessage(msg).setPositiveButton("OK", null).show();
    }

    private String fmt(double v) {
        return String.format(Locale.getDefault(), "%.2f", v);
    }

    private void sendCarbonReportToUser() {
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        String email    = prefs.getString("userEmail", "");
        String userName = prefs.getString("username", "User");
        if (email.isEmpty()) return;
        double[] e = calculateEmissions();
        if (e[0] <= 0) return;
        PollutionAlertHelper.sendCarbonReportEmail(this, email, userName,
            e[0], e[1], e[2], e[3], e[4], e[5], e[6], e[7]);
    }

    private void setupNav() {
        findViewById(R.id.navHome).setOnClickListener(v -> {
            startActivity(new Intent(this, MainActivity.class)); finish();
        });
        findViewById(R.id.navScan).setOnClickListener(v ->
            startActivity(new Intent(this, ScanActivity.class)));
        findViewById(R.id.navTrees).setOnClickListener(v ->
            startActivity(new Intent(this, TreeLogActivity.class)));
        findViewById(R.id.navTerritory).setOnClickListener(v ->
            startActivity(new Intent(this, TerritoryActivity.class)));
        findViewById(R.id.navNGOs).setOnClickListener(v ->
            startActivity(new Intent(this, NGOsActivity.class)));
        findViewById(R.id.navProfile).setOnClickListener(v ->
            startActivity(new Intent(this, ProfileActivity.class)));
    }
}
