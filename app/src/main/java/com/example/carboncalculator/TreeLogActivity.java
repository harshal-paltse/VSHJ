package com.example.carboncalculator;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class TreeLogActivity extends BaseActivity {

    private TextView    tvTotalTrees, tvCO2Reduced, tvTreeBadge, tvLocation;
    private ProgressBar pbTrees;
    private ImageView   ivTreePhoto;
    private Button      btnCapture, btnLogTrees;

    private static final double TREE_OFFSET = 21.0;
    private static final int    TREE_GOAL   = 10;
    private static final int    PERM_REQ    = 200;

    private Uri    photoUri;
    private double currentLat = 19.9975, currentLon = 73.7898;
    private String uid;

    private final ActivityResultLauncher<Uri> cameraLauncher =
        registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
            if (success && photoUri != null) {
                ivTreePhoto.setImageURI(photoUri);
                ivTreePhoto.setVisibility(View.VISIBLE);
                Toast.makeText(this, "Photo captured!", Toast.LENGTH_SHORT).show();
            }
        });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tree_log);

        uid          = FirebaseManager.uid();
        tvTotalTrees = findViewById(R.id.tvTotalTrees);
        tvCO2Reduced = findViewById(R.id.tvCO2Reduced);
        tvTreeBadge  = findViewById(R.id.tvTreeBadge);
        pbTrees      = findViewById(R.id.pbTrees);
        ivTreePhoto  = findViewById(R.id.ivTreePhoto);
        tvLocation   = findViewById(R.id.tvLocation);
        btnCapture   = findViewById(R.id.btnCapture);
        btnLogTrees  = findViewById(R.id.btnLogTrees);

        btnCapture.setOnClickListener(v -> checkCameraAndCapture());
        btnLogTrees.setOnClickListener(v -> logTree());
        findViewById(R.id.btnBackTree).setOnClickListener(v -> finish());

        requestPermissionsAndLocation();
        refreshStats();
        setupNav();
    }

    private void requestPermissionsAndLocation() {
        String[] needed = {
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.CAMERA,
            Manifest.permission.SEND_SMS,
        };
        boolean allGranted = true;
        for (String p : needed)
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) {
                allGranted = false; break;
            }
        if (allGranted) fetchLocation();
        else ActivityCompat.requestPermissions(this, needed, PERM_REQ);
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        super.onRequestPermissionsResult(req, perms, results);
        if (req == PERM_REQ) fetchLocation();
    }

    private void fetchLocation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            tvLocation.setText("📍 Location permission denied");
            tvLocation.setVisibility(View.VISIBLE);
            return;
        }
        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        Location loc = null;
        if (lm != null && lm.isProviderEnabled(LocationManager.GPS_PROVIDER))
            loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
        if (loc == null && lm != null && lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
            loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
        if (loc != null) {
            currentLat = loc.getLatitude();
            currentLon = loc.getLongitude();
            tvLocation.setText(String.format(Locale.getDefault(), "📍 %.5f, %.5f", currentLat, currentLon));
        } else {
            tvLocation.setText("📍 Using default location (enable GPS)");
        }
        tvLocation.setVisibility(View.VISIBLE);
    }

    private void checkCameraAndCapture() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.CAMERA}, PERM_REQ);
            return;
        }
        try {
            String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
                .format(new Date());
            File dir  = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
            File file = File.createTempFile("TREE_" + stamp, ".jpg", dir);
            photoUri  = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            cameraLauncher.launch(photoUri);
        } catch (IOException e) {
            Toast.makeText(this, "Cannot open camera", Toast.LENGTH_SHORT).show();
        }
    }

    private void logTree() {
        if (photoUri == null) {
            Toast.makeText(this, "Please capture a photo first", Toast.LENGTH_SHORT).show();
            return;
        }
        if (uid == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        btnLogTrees.setEnabled(false);

        // Read current trees count from Firebase, then increment
        FirebaseManager.userRef(uid).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snap) {
                Integer existingTrees = snap.child("trees").getValue(Integer.class);
                Integer existingPts   = snap.child("points").getValue(Integer.class);
                int newTrees  = (existingTrees != null ? existingTrees : 0) + 1;
                int newPoints = (existingPts   != null ? existingPts   : 0) + 50;

                // Update user profile on Firebase
                Map<String, Object> updates = new HashMap<>();
                updates.put("trees",  newTrees);
                updates.put("points", newPoints);
                FirebaseManager.userRef(uid).updateChildren(updates);

                // Also log the tree location as an incident (using incidents node)
                String reporter = snap.child("name").getValue(String.class);
                if (reporter == null) reporter = "Anonymous";

                // Save tree location under user profile
                Map<String, Object> treeLoc = new HashMap<>();
                treeLoc.put("lat",       currentLat);
                treeLoc.put("lon",       currentLon);
                treeLoc.put("timestamp", ServerValue.TIMESTAMP);
                treeLoc.put("treeIndex", newTrees - 1);
                FirebaseManager.userRef(uid)
                    .child("treeLocations").child(String.valueOf(newTrees - 1))
                    .setValue(treeLoc);

                // Update local SharedPreferences cache
                SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
                String area = prefs.getString("userArea", "Mumbai");
                prefs.edit()
                    .putInt("trees_"  + uid, newTrees)
                    .putInt("points_" + uid, newPoints)
                    // leaderboard
                    .putInt("score_" + area + "_" + uid, newTrees)
                    .apply();

                // Add to leaderboard names list if not already there
                String namesRaw = prefs.getString("names_" + area, "");
                if (!namesRaw.contains(uid)) {
                    namesRaw = namesRaw.isEmpty() ? uid : namesRaw + "," + uid;
                    prefs.edit().putString("names_" + area, namesRaw).apply();
                }

                photoUri = null;
                ivTreePhoto.setVisibility(View.GONE);
                btnLogTrees.setEnabled(true);
                Toast.makeText(TreeLogActivity.this, "🌳 Tree logged! +50 pts", Toast.LENGTH_SHORT).show();

                // SMS to NGOs
                final String finalReporter = reporter;
                if (ContextCompat.checkSelfPermission(TreeLogActivity.this,
                        Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED) {
                    PollutionAlertHelper.sendTreePlantedSmsToNgos(
                        TreeLogActivity.this, currentLat, currentLon, finalReporter, newTrees);
                }

                // Appreciation email
                String userEmail = prefs.getString("userEmail", "");
                if (!userEmail.isEmpty()) {
                    PollutionAlertHelper.sendAppreciationEmail(
                        TreeLogActivity.this, userEmail, finalReporter, newTrees);
                }

                refreshStats();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                btnLogTrees.setEnabled(true);
                Toast.makeText(TreeLogActivity.this,
                    "Error logging tree: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void refreshStats() {
        if (uid == null) return;
        FirebaseManager.userRef(uid).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snap) {
                Integer trees = snap.child("trees").getValue(Integer.class);
                int total = trees != null ? trees : 0;
                double co2   = total * TREE_OFFSET;
                int progress = Math.min((total * 100) / TREE_GOAL, 100);

                tvTotalTrees.setText(String.format(Locale.getDefault(),
                    "Total trees planted: %d", total));
                tvCO2Reduced.setText(String.format(Locale.getDefault(),
                    "You reduced %.1f kg CO₂ so far!", co2));
                pbTrees.setProgress(progress);

                String badge = total >= 20 ? "🌳 Forest Guardian"
                             : total >= 10 ? "🌿 Green Champion"
                             : total >= 5  ? "🌱 Eco Warrior"
                             : total >= 1  ? "🪴 Tree Planter" : "";
                if (!badge.isEmpty()) {
                    tvTreeBadge.setVisibility(View.VISIBLE);
                    tvTreeBadge.setText(badge);
                } else {
                    tvTreeBadge.setVisibility(View.GONE);
                }
            }
            @Override
            public void onCancelled(@NonNull DatabaseError e) {}
        });
    }

    private void setupNav() {
        findViewById(R.id.navHome).setOnClickListener(v -> {
            startActivity(new Intent(this, MainActivity.class)); finish();
        });
        findViewById(R.id.navScan).setOnClickListener(v ->
            startActivity(new Intent(this, ScanActivity.class)));
        findViewById(R.id.navTrack).setOnClickListener(v ->
            startActivity(new Intent(this, TrackActivity.class)));
        findViewById(R.id.navTerritory).setOnClickListener(v ->
            startActivity(new Intent(this, TerritoryActivity.class)));
        findViewById(R.id.navNGOs).setOnClickListener(v ->
            startActivity(new Intent(this, NGOsActivity.class)));
        findViewById(R.id.navProfile).setOnClickListener(v ->
            startActivity(new Intent(this, ProfileActivity.class)));
    }
}
