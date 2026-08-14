package com.example.carboncalculator;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.util.MapTileIndex;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Overlay;
import org.osmdroid.views.overlay.Marker;
import androidx.preference.PreferenceManager;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class RiverMonitorActivity extends BaseActivity {

    private static final int PERM_REQ = 500;

    // ── Same tile sources as TerritoryActivity ────────────────────────────────
    private static final OnlineTileSourceBase ESRI_SATELLITE =
        new OnlineTileSourceBase("EsriWorldImagery", 0, 19, 256, "",
            new String[]{"https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/"}) {
            @Override
            public String getTileURLString(long pMapTileIndex) {
                return getBaseUrl()
                    + MapTileIndex.getZoom(pMapTileIndex) + "/"
                    + MapTileIndex.getY(pMapTileIndex)    + "/"
                    + MapTileIndex.getX(pMapTileIndex);
            }
        };

    private static final OnlineTileSourceBase CARTO_STREET =
        new OnlineTileSourceBase("CartoDBPositron", 0, 19, 256, ".png",
            new String[]{
                "https://a.basemaps.cartocdn.com/rastertiles/voyager/",
                "https://b.basemaps.cartocdn.com/rastertiles/voyager/",
                "https://c.basemaps.cartocdn.com/rastertiles/voyager/",
                "https://d.basemaps.cartocdn.com/rastertiles/voyager/",
            }) {
            @Override
            public String getTileURLString(long pMapTileIndex) {
                return getBaseUrl()
                    + MapTileIndex.getZoom(pMapTileIndex) + "/"
                    + MapTileIndex.getX(pMapTileIndex)    + "/"
                    + MapTileIndex.getY(pMapTileIndex)    + ".png";
            }
        };

    // Map
    private MapView riverMapView;

    // Temp pin reference — removed once Firebase listener confirms the write
    private Marker tempYellowPin = null;

    private ImageView   ivRiverPhoto;
    private LinearLayout riverPhotoPlaceholder;
    private TextView    tvRiverLocation, tvTimer, tvTimerStatus, tvNoReports;
    private EditText    etRiverDescription;
    private CardView    timerCard;
    private LinearLayout reportsContainer;

    private Uri    photoUri;
    private double currentLat = 19.9975, currentLon = 73.7898;
    private String currentAddress = "Nashik, Maharashtra";
    private String uid;

    private Handler  timerHandler;
    private Runnable timerRunnable;
    private long     elapsedSeconds = 0;
    private boolean  timerRunning   = false;

    private final ActivityResultLauncher<Uri> cameraLauncher =
        registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
            if (success && photoUri != null) {
                ivRiverPhoto.setImageURI(photoUri);
                ivRiverPhoto.setVisibility(View.VISIBLE);
                riverPhotoPlaceholder.setVisibility(View.GONE);
                Toast.makeText(this, "Photo captured!", Toast.LENGTH_SHORT).show();
            }
        });

    private final ActivityResultLauncher<String> galleryLauncher =
        registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri != null) {
                photoUri = uri;
                ivRiverPhoto.setImageURI(uri);
                ivRiverPhoto.setVisibility(View.VISIBLE);
                riverPhotoPlaceholder.setVisibility(View.GONE);
                Toast.makeText(this, "Photo selected!", Toast.LENGTH_SHORT).show();
            }
        });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Exact same OSMDroid init as TerritoryActivity — loads prefs + sets User-Agent
        try {
            Configuration.getInstance().load(this,
                PreferenceManager.getDefaultSharedPreferences(this));
            Configuration.getInstance().setUserAgentValue(
                getPackageName() + "/1.0 (Android EcoTracker)");
            // Clear any previously cached blocked tiles
            org.osmdroid.tileprovider.modules.SqlTileWriter tileWriter =
                new org.osmdroid.tileprovider.modules.SqlTileWriter();
            tileWriter.purgeCache("OSMStreet");
        } catch (Exception ignored) {}
        setContentView(R.layout.activity_river_monitor);

        uid                   = FirebaseManager.uid();
        ivRiverPhoto          = findViewById(R.id.ivRiverPhoto);
        riverPhotoPlaceholder = findViewById(R.id.riverPhotoPlaceholder);
        tvRiverLocation       = findViewById(R.id.tvRiverLocation);
        tvTimer               = findViewById(R.id.tvTimer);
        tvTimerStatus         = findViewById(R.id.tvTimerStatus);
        tvNoReports           = findViewById(R.id.tvNoReports);
        etRiverDescription    = findViewById(R.id.etRiverDescription);
        timerCard             = findViewById(R.id.timerCard);
        reportsContainer      = findViewById(R.id.reportsContainer);
        timerHandler          = new Handler(Looper.getMainLooper());

        // Map views
        riverMapView    = findViewById(R.id.riverMapView);

        setupRiverMap();

        findViewById(R.id.btnRiverClose).setOnClickListener(v -> finish());
        findViewById(R.id.btnCaptureRiver).setOnClickListener(v -> capturePhoto());
        findViewById(R.id.btnGalleryRiver).setOnClickListener(v -> galleryLauncher.launch("image/*"));
        findViewById(R.id.btnReportRiver).setOnClickListener(v -> submitReport());
        findViewById(R.id.btnMarkResolved).setOnClickListener(v -> markAllResolved());
        // Map control buttons
        findViewById(R.id.btnMapMyLocation).setOnClickListener(v -> centerMapOnUserLocation());
        findViewById(R.id.btnMapLayers).setOnClickListener(v -> toggleMapLayer());

        requestPermissionsAndLocation();
        loadPastReports();
        resumeActiveTimer();
    }

    // ── Map Setup ─────────────────────────────────────────────────────────────

    private boolean isSatelliteLayer = false;

    private void setupRiverMap() {
        riverMapView.setTileSource(CARTO_STREET);
        riverMapView.setMultiTouchControls(true);
        riverMapView.setBuiltInZoomControls(false);
        riverMapView.setUseDataConnection(true);
        riverMapView.setTilesScaledToDpi(true);

        // Center on Godavari River, Nashik — Ramkund area
        GeoPoint ramkund = new GeoPoint(20.0052, 73.7898);
        riverMapView.getController().setZoom(15.5);
        riverMapView.getController().setCenter(ramkund);

        addWasteHotspotMarkers();
        loadReportMarkersFromFirebase();   // show past user reports as pins
    }

    /** Fixed known garbage hotspot markers (system-defined) */
    private void addWasteHotspotMarkers() {
        String[][] hotspots = {
            {"20.0055", "73.7865", "🗑 Waste Hotspot — Ramkund Ghat"},
            {"20.0030", "73.7960", "🗑 Waste Hotspot — Panchavati Ghat"},
            {"19.9970", "73.8020", "🏭 Radcot Bai Pollution Discharge"},
            {"20.0080", "73.7778", "🗑 Ramkund Steps — High Garbage"},
        };
        for (String[] hs : hotspots) {
            Marker m = new Marker(riverMapView);
            m.setPosition(new GeoPoint(
                Double.parseDouble(hs[0]),
                Double.parseDouble(hs[1])));
            m.setTitle(hs[2]);
            m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            riverMapView.getOverlays().add(m);
        }
    }

    /**
     * Loads ALL user-submitted reports from Firebase and pins them on the map.
     * Listens for real-time updates — new reports appear immediately.
     *
     * Pin colour rules:
     *  • Yellow  — report submitted less than 24 hours ago (fresh / pending)
     *  • Red     — report is older than 24 hours and still active (overdue)
     *  • Green   — report has been marked resolved
     */
    private void loadReportMarkersFromFirebase() {
        FirebaseManager.incidentsRef()
            .addValueEventListener(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snap) {
                    // Remove previous user-report markers (keep pollution overlay + hotspot pins)
                    List<org.osmdroid.views.overlay.Overlay> toRemove = new ArrayList<>();
                    for (org.osmdroid.views.overlay.Overlay o : riverMapView.getOverlays()) {
                        if (o instanceof Marker) {
                            String t = ((Marker) o).getTitle();
                            if (t != null && (t.startsWith("📍") || t.startsWith("✅") || t.startsWith("🟡") || t.startsWith("🔴")))
                                toRemove.add(o);
                        }
                    }
                    // Also remove the immediate temp yellow pin if it's still there
                    if (tempYellowPin != null) {
                        toRemove.add(tempYellowPin);
                        tempYellowPin = null;
                    }
                    riverMapView.getOverlays().removeAll(toRemove);

                    long nowMs = System.currentTimeMillis();
                    long twentyFourHoursMs = 24L * 60 * 60 * 1000;

                    for (DataSnapshot child : snap.getChildren()) {
                        Double latObj = child.child("latitude").getValue(Double.class);
                        Double lonObj = child.child("longitude").getValue(Double.class);
                        if (latObj == null || lonObj == null) continue;

                        String reporter  = child.child("reporter").getValue(String.class);
                        String desc      = child.child("description").getValue(String.class);
                        String time      = child.child("displayTime").getValue(String.class);
                        String status    = child.child("status").getValue(String.class);
                        Long   reportedAt = child.child("reportedAt").getValue(Long.class);

                        if (reporter  == null) reporter  = "Anonymous";
                        if (desc      == null) desc      = "Pollution reported";
                        if (time      == null) time      = "";
                        if (status    == null) status    = "active";
                        if (reportedAt == null) reportedAt = nowMs;

                        boolean resolved    = "resolved".equals(status);
                        boolean olderThan24h = (nowMs - reportedAt) >= twentyFourHoursMs;

                        // Determine pin colour based on age and status
                        int pinColor;
                        String emoji;
                        if (resolved) {
                            pinColor = Color.parseColor("#3DAB57"); // green
                            emoji    = "✅";
                        } else if (olderThan24h) {
                            pinColor = Color.parseColor("#E05D44"); // red — overdue
                            emoji    = "🔴";
                        } else {
                            pinColor = Color.parseColor("#F9C231"); // yellow — fresh
                            emoji    = "🟡";
                        }

                        Marker m = new Marker(riverMapView);
                        m.setPosition(new GeoPoint(latObj, lonObj));
                        m.setTitle(emoji + " " + reporter);
                        m.setSnippet(desc + (time.isEmpty() ? "" : "\n🕐 " + time)
                            + (olderThan24h && !resolved ? "\n⚠ Unresolved for 24+ hrs" : ""));
                        m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);

                        // Apply tinted icon to visually reflect the pin colour
                        android.graphics.drawable.Drawable icon =
                            ContextCompat.getDrawable(RiverMonitorActivity.this,
                                org.osmdroid.library.R.drawable.marker_default);
                        if (icon != null) {
                            icon = icon.mutate();
                            icon.setColorFilter(pinColor,
                                android.graphics.PorterDuff.Mode.SRC_IN);
                            m.setIcon(icon);
                        }

                        riverMapView.getOverlays().add(m);
                    }
                    riverMapView.invalidate();
                }
                @Override public void onCancelled(@NonNull DatabaseError e) {}
            });
    }

    private void centerMapOnUserLocation() {
        riverMapView.getController().animateTo(new GeoPoint(currentLat, currentLon));
        riverMapView.getController().setZoom(16.0);
    }

    private void toggleMapLayer() {
        isSatelliteLayer = !isSatelliteLayer;
        if (isSatelliteLayer) {
            riverMapView.setTileSource(ESRI_SATELLITE);
        } else {
            riverMapView.setTileSource(CARTO_STREET);
        }
        riverMapView.getTileProvider().clearTileCache();
        riverMapView.invalidate();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (riverMapView != null) riverMapView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (riverMapView != null) riverMapView.onPause();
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
            tvRiverLocation.setText("📍 Location permission denied");
            return;
        }
        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        Location loc = null;
        if (lm != null && lm.isProviderEnabled(LocationManager.GPS_PROVIDER))
            loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
        if (loc == null && lm != null && lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
            loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
        if (loc != null) {
            currentLat     = loc.getLatitude();
            currentLon     = loc.getLongitude();
            currentAddress = String.format(Locale.getDefault(), "%.5f, %.5f", currentLat, currentLon);
        }
        tvRiverLocation.setText("📍 " + currentAddress
            + "\n🗺 maps.google.com/?q="
            + String.format(Locale.US, "%.5f,%.5f", currentLat, currentLon));
    }

    private void capturePhoto() {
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
            File file = File.createTempFile("RIVER_" + stamp, ".jpg", dir);
            photoUri  = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            cameraLauncher.launch(photoUri);
        } catch (IOException e) {
            Toast.makeText(this, "Cannot open camera", Toast.LENGTH_SHORT).show();
        }
    }

    // ── Submit report to Firebase /incidents ─────────────────────────────────
    private void submitReport() {
        if (photoUri == null) {
            Toast.makeText(this, "Please capture or upload a photo first", Toast.LENGTH_SHORT).show();
            return;
        }
        String desc = etRiverDescription.getText().toString().trim();
        if (desc.isEmpty()) desc = "River pollution reported";
        final String finalDesc = desc;

        SharedPreferences prefs  = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        String reporter          = prefs.getString("username", "Anonymous");
        final String finalReporter = reporter;
        final String timestamp   = new SimpleDateFormat("dd MMM yyyy, HH:mm",
            Locale.getDefault()).format(new Date());
        final long sentAt        = System.currentTimeMillis();
        final String photoFileName = photoUri.getLastPathSegment() != null
            ? photoUri.getLastPathSegment() : "photo_" + sentAt;

        // Build incident per Firebase rules schema
        Map<String, Object> incident = new HashMap<>();
        incident.put("description",   finalDesc);
        incident.put("latitude",      currentLat);
        incident.put("longitude",     currentLon);
        incident.put("photoFileName", photoFileName);
        incident.put("reportedAt",    ServerValue.TIMESTAMP);
        incident.put("reporter",      finalReporter);
        incident.put("reporterUid",   uid != null ? uid : "anonymous");
        incident.put("status",        "active");
        incident.put("displayTime",   timestamp);

        // Push to /incidents (any authenticated user can write — matches rules)
        final String incidentKey = FirebaseManager.incidentsRef().push().getKey();
        if (incidentKey == null) {
            Toast.makeText(this, "Failed to generate report ID", Toast.LENGTH_SHORT).show();
            return;
        }
        FirebaseManager.incidentsRef().child(incidentKey).setValue(incident)
            .addOnCompleteListener(task -> {
                if (!task.isSuccessful()) {
                    Toast.makeText(this,
                        "Report failed: " + (task.getException() != null
                            ? task.getException().getMessage() : "unknown"),
                        Toast.LENGTH_LONG).show();
                    return;
                }

                // Also cache locally for offline/fast access
                prefs.edit()
                    .putString("river_report_" + incidentKey,
                        timestamp + "|" + finalDesc + "|" + currentAddress
                        + "|" + sentAt + "|active|" + incidentKey)
                    .apply();

                sendSmsToAll(buildSmsMessage(finalReporter, finalDesc, sentAt));

                timerCard.setVisibility(View.VISIBLE);
                startTimer(sentAt);
                addReportToList(timestamp, finalDesc, currentAddress, sentAt, "active", incidentKey);
                tvNoReports.setVisibility(View.GONE);
                // Drop a live marker on the map at the reported location
                addUserReportMarker(currentLat, currentLon, finalDesc);
                Toast.makeText(this, "Report sent to NGO & NMC!", Toast.LENGTH_LONG).show();

                etRiverDescription.setText("");
                photoUri = null;
                ivRiverPhoto.setVisibility(View.GONE);
                riverPhotoPlaceholder.setVisibility(View.VISIBLE);
            });
    }

    private void addUserReportMarker(double lat, double lon, String desc) {
        if (riverMapView == null) return;

        // Animate to the new report location
        riverMapView.getController().animateTo(new GeoPoint(lat, lon));
        riverMapView.getController().setZoom(16.0);

        // Remove any stale temp pin first
        if (tempYellowPin != null) {
            riverMapView.getOverlays().remove(tempYellowPin);
            tempYellowPin = null;
        }

        // Drop an immediate YELLOW pin (fresh report < 24 h).
        // Saved in tempYellowPin so loadReportMarkersFromFirebase() can clean it
        // up as soon as the Firebase write propagates back to the listener.
        Marker m = new Marker(riverMapView);
        m.setPosition(new GeoPoint(lat, lon));
        m.setTitle("🟡 You (just now)");
        m.setSnippet(desc + "\n🕐 Just reported — awaiting response");
        m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);

        android.graphics.drawable.Drawable icon =
            ContextCompat.getDrawable(this, org.osmdroid.library.R.drawable.marker_default);
        if (icon != null) {
            icon = icon.mutate();
            icon.setColorFilter(Color.parseColor("#F9C231"),
                android.graphics.PorterDuff.Mode.SRC_IN);
            m.setIcon(icon);
        }

        tempYellowPin = m;
        riverMapView.getOverlays().add(m);
        riverMapView.invalidate();
    }

    private String buildSmsMessage(String reporter, String desc, long sentAt) {
        String mapsLink = String.format(Locale.US,
            "https://maps.google.com/?q=%.5f,%.5f", currentLat, currentLon);
        return "RIVER POLLUTION ALERT\n"
            + "Reporter: " + reporter + "\n"
            + "Location: " + currentAddress + "\n"
            + "Details: " + desc + "\n"
            + "Map: " + mapsLink + "\n"
            + "Please take immediate action. - Carbon Calculator App";
    }

    // ── Mark all active reports resolved in Firebase ──────────────────────────
    private void markAllResolved() {
        stopTimer();
        timerCard.setVisibility(View.GONE);

        // Read all incidents and filter client-side — avoids needing .indexOn rule
        FirebaseManager.incidentsRef()
            .addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snap) {
                    for (DataSnapshot child : snap.getChildren()) {
                        String rUid   = child.child("reporterUid").getValue(String.class);
                        String status = child.child("status").getValue(String.class);
                        if (uid.equals(rUid) && "active".equals(status)) {
                            child.getRef().child("status").setValue("resolved");
                        }
                    }
                }
                @Override public void onCancelled(@NonNull DatabaseError e) {}
            });

        // Also update local cache
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        SharedPreferences.Editor ed = prefs.edit();
        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            if (entry.getKey().startsWith("river_report_")) {
                String val = (String) entry.getValue();
                if (val != null && val.contains("|active")) {
                    ed.putString(entry.getKey(), val.replace("|active", "|resolved"));
                }
            }
        }
        ed.apply();
        Toast.makeText(this, "Issue marked as resolved. Thank you!", Toast.LENGTH_LONG).show();
    }

    // ── SMS (unchanged) ───────────────────────────────────────────────────────
    public static void sendSmsToNumbers(Context context, String msg) {
        String[] numbers = {
            "02532575631",
            PollutionAlertHelper.VASUNDHARA_NGO_PHONE,
            PollutionAlertHelper.GREEN_NASHIK_PHONE,
        };
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS)
                == PackageManager.PERMISSION_GRANTED) {
            try {
                android.telephony.SmsManager sms =
                    android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
                        ? context.getSystemService(android.telephony.SmsManager.class)
                        : android.telephony.SmsManager.getDefault();
                if (sms != null) {
                    java.util.ArrayList<String> parts = sms.divideMessage(msg);
                    for (String number : numbers)
                        sms.sendMultipartTextMessage(number, null, parts, null, null);
                }
            } catch (Exception e) {
                android.util.Log.e("RiverMonitor", "SMS failed: " + e.getMessage());
            }
        } else {
            Intent intent = new Intent(Intent.ACTION_SENDTO);
            intent.setData(Uri.parse("smsto:" + PollutionAlertHelper.VASUNDHARA_NGO_PHONE));
            intent.putExtra("sms_body", msg);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        }
    }

    private void sendSmsToAll(String msg) { sendSmsToNumbers(this, msg); }

    // ── Timer ─────────────────────────────────────────────────────────────────
    private void startTimer(long sentAtMillis) {
        stopTimer();
        timerRunning = true;
        timerRunnable = new Runnable() {
            @Override public void run() {
                if (!timerRunning) return;
                elapsedSeconds = (System.currentTimeMillis() - sentAtMillis) / 1000;
                updateTimerDisplay();
                timerHandler.postDelayed(this, 1000);
            }
        };
        timerHandler.post(timerRunnable);
    }

    private void updateTimerDisplay() {
        long h = elapsedSeconds / 3600, m = (elapsedSeconds % 3600) / 60, s = elapsedSeconds % 60;
        tvTimer.setText(String.format(Locale.getDefault(), "%02d:%02d:%02d", h, m, s));
        if (elapsedSeconds < 1800) {
            tvTimer.setTextColor(Color.parseColor("#3DAB57"));
            tvTimerStatus.setText("Report sent — awaiting response");
        } else if (elapsedSeconds < 7200) {
            tvTimer.setTextColor(Color.parseColor("#F97316"));
            tvTimerStatus.setText("No response yet — escalating...");
        } else {
            tvTimer.setTextColor(Color.parseColor("#E05D44"));
            tvTimerStatus.setText("URGENT — No action taken!");
        }
    }

    private void stopTimer() {
        timerRunning = false;
        if (timerHandler != null && timerRunnable != null)
            timerHandler.removeCallbacks(timerRunnable);
    }

    // Resume timer from Firebase if there's an active report
    private void resumeActiveTimer() {
        if (uid == null) return;
        FirebaseManager.incidentsRef()
            .addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snap) {
                    for (DataSnapshot child : snap.getChildren()) {
                        String rUid   = child.child("reporterUid").getValue(String.class);
                        String status = child.child("status").getValue(String.class);
                        if (uid.equals(rUid) && "active".equals(status)) {
                            Long ts = child.child("reportedAt").getValue(Long.class);
                            if (ts != null) {
                                timerCard.setVisibility(View.VISIBLE);
                                startTimer(ts);
                                return;
                            }
                        }
                    }
                }
                @Override public void onCancelled(@NonNull DatabaseError e) {}
            });
    }

    // ── Load past reports from Firebase ──────────────────────────────────────
    private void loadPastReports() {
        if (uid == null) return;
        FirebaseManager.incidentsRef()
            .addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snap) {
                    int count = 0;
                    for (DataSnapshot child : snap.getChildren()) {
                        // Client-side filter — no .indexOn needed
                        String rUid = child.child("reporterUid").getValue(String.class);
                        if (!uid.equals(rUid)) continue;

                        String time   = child.child("displayTime").getValue(String.class);
                        String desc   = child.child("description").getValue(String.class);
                        Double latObj = child.child("latitude").getValue(Double.class);
                        Double lonObj = child.child("longitude").getValue(Double.class);
                        double lat    = latObj != null ? latObj : 0.0;
                        double lon    = lonObj != null ? lonObj : 0.0;
                        Long   sentAt = child.child("reportedAt").getValue(Long.class);
                        String status = child.child("status").getValue(String.class);
                        String key    = child.getKey();

                        String location = String.format(Locale.getDefault(),
                            "%.5f, %.5f", lat, lon);
                        if (time   == null) time   = "Unknown time";
                        if (desc   == null) desc   = "No description";
                        if (status == null) status = "active";

                        addReportToList(time, desc, location,
                            sentAt != null ? sentAt : 0L, status, key);
                        count++;
                    }
                    if (count > 0) tvNoReports.setVisibility(View.GONE);
                }
                @Override public void onCancelled(@NonNull DatabaseError e) {}
            });
    }

    private void addReportToList(String time, String desc, String location,
                                  long sentAt, String status, String reportKey) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setBackgroundColor(Color.parseColor("#FFFFFF"));
        int p = dpToPx(12);
        row.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dpToPx(8));
        row.setLayoutParams(lp);

        TextView tvTime = new TextView(this);
        tvTime.setText("🕐 " + time + (status.equals("resolved") ? "  ✅ Resolved" : "  🔴 Active"));
        tvTime.setTextColor(status.equals("resolved")
            ? Color.parseColor("#3DAB57") : Color.parseColor("#F97316"));
        tvTime.setTextSize(10f);

        TextView tvDesc = new TextView(this);
        tvDesc.setText("🌊 " + desc);
        tvDesc.setTextColor(Color.parseColor("#2D2010"));
        tvDesc.setTextSize(13f);

        TextView tvLoc = new TextView(this);
        tvLoc.setText("📍 " + location);
        tvLoc.setTextColor(Color.parseColor("#7C6652"));
        tvLoc.setTextSize(11f);

        row.addView(tvTime);
        row.addView(tvDesc);
        row.addView(tvLoc);
        reportsContainer.addView(row, 0);
    }

    private int dpToPx(int dp) {
        return (int)(dp * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopTimer();
        if (riverMapView != null) riverMapView.onDetach();
    }
}
