package com.example.carboncalculator;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.preference.PreferenceManager;
import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.util.MapTileIndex;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polygon;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TerritoryActivity extends BaseActivity {

    private static final int LOCATION_PERMISSION_REQUEST = 1001;

    private MapView              mapView;
    private MyLocationNewOverlay locationOverlay;
    private TextView             tvMapSubtitle, tvSearchResult, tvMapModeLabel;
    private EditText             etCitySearch;
    private Handler              mainHandler;
    private ExecutorService      executor;
    private Marker               tapMarker;

    // Map mode toggle
    private boolean isSatelliteMode = false;

    // ── Esri World Imagery satellite tile source (free, no key) ──────────────
    private static final OnlineTileSourceBase ESRI_SATELLITE =
        new OnlineTileSourceBase("EsriWorldImagery", 0, 19, 256, "",
            new String[]{
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/"
            }) {
            @Override
            public String getTileURLString(long pMapTileIndex) {
                return getBaseUrl()
                    + MapTileIndex.getZoom(pMapTileIndex) + "/"
                    + MapTileIndex.getY(pMapTileIndex)    + "/"
                    + MapTileIndex.getX(pMapTileIndex);
            }
        };

    // ── CartoDB Positron street tiles (free, no key, no blocking) ────────────
    private static final OnlineTileSourceBase OSM_STREET =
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

    // Preset hotspot cities
    private static final double[][] HOTSPOT_LOCATIONS = {
        {19.9975, 73.7898}, // Nashik
        {18.5204, 73.8567}, // Pune
        {19.0760, 72.8777}, // Mumbai
        {21.1458, 79.0882}, // Nagpur
        {28.6139, 77.2090}, // Delhi
        {12.9716, 77.5946}, // Bangalore
        {17.3850, 78.4867}, // Hyderabad
    };
    private static final String[] HOTSPOT_NAMES = {
        "Nashik", "Pune", "Mumbai", "Nagpur", "Delhi", "Bangalore", "Hyderabad"
    };

    private static final String[] MARKER_TITLES = {
        "Green Foundation — Nashik",
        "Earth Protectors — Pune",
        "Clean Rivers India — Mumbai",
        "Eco Warriors — Nagpur",
    };

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            Configuration.getInstance().load(this,
                PreferenceManager.getDefaultSharedPreferences(this));
            Configuration.getInstance().setUserAgentValue(
                getPackageName() + "/1.0 (Android EcoTracker)");
            // Clear cached blocked OSM tiles from previous runs
            org.osmdroid.tileprovider.modules.SqlTileWriter tileWriter =
                new org.osmdroid.tileprovider.modules.SqlTileWriter();
            tileWriter.purgeCache("OSMStreet");
        } catch (Exception ignored) {}

        setContentView(R.layout.activity_territory);

        mainHandler    = new Handler(Looper.getMainLooper());
        executor       = Executors.newFixedThreadPool(4);
        tvMapSubtitle  = findViewById(R.id.tvMapSubtitle);
        tvSearchResult = findViewById(R.id.tvSearchResult);
        tvMapModeLabel = findViewById(R.id.tvMapModeLabel);
        etCitySearch   = findViewById(R.id.etCitySearch);

        setupMap();

        // Search
        findViewById(R.id.btnSearch).setOnClickListener(v -> performSearch());
        etCitySearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                performSearch();
                return true;
            }
            return false;
        });

        // My location
        findViewById(R.id.btnMyLocation).setOnClickListener(v -> centerOnMyLocation());

        // Satellite / Street toggle
        findViewById(R.id.btnMapMode).setOnClickListener(v -> toggleMapMode());

        tvMapSubtitle.setText("Tap anywhere for live AQI · Loading zones...");
        fetchAllHotspots();
        setupNav();
    }

    // ── Toggle satellite ↔ street mode ───────────────────────────────────────

    private void toggleMapMode() {
        if (mapView == null) return;
        isSatelliteMode = !isSatelliteMode;

        if (isSatelliteMode) {
            mapView.setTileSource(ESRI_SATELLITE);
            tvMapModeLabel.setText("🗺 Street");
        } else {
            mapView.setTileSource(OSM_STREET);
            tvMapModeLabel.setText("🛰 Satellite");
        }

        // Clear tile cache so new tiles load immediately without ghosting
        mapView.getTileProvider().clearTileCache();
        mapView.invalidate();

        Toast.makeText(this,
            isSatelliteMode ? "🛰 Satellite mode" : "🗺 Street mode",
            Toast.LENGTH_SHORT).show();
    }

    // ── Map setup + tap listener ──────────────────────────────────────────────

    private void setupMap() {
        try {
            // Set User-Agent — required by OSM tile usage policy
            Configuration.getInstance().setUserAgentValue(
                getPackageName() + "/1.0 (Android EcoTracker)");

            mapView = findViewById(R.id.mapView);
            mapView.setTileSource(OSM_STREET);   // default: street mode
            mapView.setMultiTouchControls(true);
            mapView.setUseDataConnection(true);
            mapView.getController().setZoom(5.0);
            mapView.getController().setCenter(new GeoPoint(20.5937, 78.9629));

            addEcoMarkers();
            setupLocationOverlay();

            // ── Tap-anywhere: fetch AQI for tapped coordinates ────────────────
            MapEventsOverlay tapOverlay = new MapEventsOverlay(new MapEventsReceiver() {
                @Override
                public boolean singleTapConfirmedHelper(GeoPoint p) {
                    handleMapTap(p.getLatitude(), p.getLongitude());
                    return true;
                }
                @Override
                public boolean longPressHelper(GeoPoint p) {
                    return false;
                }
            });
            // Add tap overlay FIRST so it's below markers
            mapView.getOverlays().add(0, tapOverlay);

        } catch (Exception e) {
            android.util.Log.e("Territory", "Map setup failed: " + e.getMessage());
        }
    }

    // ── Handle tap: reverse-geocode + fetch AQI ───────────────────────────────

    private void handleMapTap(double lat, double lon) {
        // Update/move tap marker
        if (tapMarker == null) {
            tapMarker = new Marker(mapView);
            tapMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            mapView.getOverlays().add(tapMarker);
        }
        tapMarker.setPosition(new GeoPoint(lat, lon));
        tapMarker.setTitle("Fetching AQI...");
        mapView.invalidate();

        tvMapSubtitle.setText("Fetching AQI for tapped location...");
        tvSearchResult.setVisibility(View.GONE);

        executor.execute(() -> {
            // 1. Reverse geocode to get place name
            String placeName = reverseGeocode(lat, lon);
            // 2. Fetch AQI
            fetchAndShowAqi(lat, lon, placeName, true);
        });
    }

    // ── Reverse geocode via Nominatim ─────────────────────────────────────────

    private String reverseGeocode(double lat, double lon) {
        try {
            String urlStr = String.format(Locale.US,
                "https://nominatim.openstreetmap.org/reverse?lat=%.5f&lon=%.5f&format=json",
                lat, lon);
            URL url = new URL(urlStr);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", getPackageName());
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);

            if (conn.getResponseCode() != 200) return coordLabel(lat, lon);

            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();

            JSONObject json = new JSONObject(sb.toString());
            JSONObject addr = json.optJSONObject("address");
            if (addr != null) {
                // Pick the most useful label: city > town > village > county > country
                for (String key : new String[]{"city","town","village","county","state","country"}) {
                    String val = addr.optString(key, "");
                    if (!val.isEmpty()) return val;
                }
            }
            String display = json.optString("display_name", "");
            if (!display.isEmpty() && display.contains(","))
                return display.substring(0, display.indexOf(",")).trim();
            return coordLabel(lat, lon);

        } catch (Exception e) {
            return coordLabel(lat, lon);
        }
    }

    private String coordLabel(double lat, double lon) {
        return String.format(Locale.US, "%.3f, %.3f", lat, lon);
    }

    // ── Core AQI fetch (Open-Meteo current endpoint) ─────────────────────────

    private void fetchAndShowAqi(double lat, double lon, String placeName, boolean showDialog) {
        try {
            // Use `current` params for real-time data — no hourly array needed
            String urlStr = String.format(Locale.US,
                "https://air-quality-api.open-meteo.com/v1/air-quality" +
                "?latitude=%.4f&longitude=%.4f" +
                "&current=pm2_5,pm10,carbon_monoxide,nitrogen_dioxide,sulphur_dioxide,ozone" +
                "&timezone=auto",
                lat, lon);

            URL url = new URL(urlStr);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);

            if (conn.getResponseCode() != 200) {
                mainHandler.post(() -> tvMapSubtitle.setText("AQI data unavailable"));
                return;
            }

            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();

            JSONObject json    = new JSONObject(sb.toString());
            JSONObject current = json.optJSONObject("current");

            double pm25, pm10, co, no2, so2, o3;
            if (current != null) {
                pm25 = current.optDouble("pm2_5",          0);
                pm10 = current.optDouble("pm10",           0);
                co   = current.optDouble("carbon_monoxide",0);
                no2  = current.optDouble("nitrogen_dioxide",0);
                so2  = current.optDouble("sulphur_dioxide",0);
                o3   = current.optDouble("ozone",          0);
            } else {
                // Fallback: hourly array (old API response format)
                JSONObject hourly = json.optJSONObject("hourly");
                if (hourly == null) { mainHandler.post(() ->
                    tvMapSubtitle.setText("AQI data unavailable")); return; }
                pm25 = getFirstValid(hourly.optJSONArray("pm2_5"));
                pm10 = getFirstValid(hourly.optJSONArray("pm10"));
                co   = getFirstValid(hourly.optJSONArray("carbon_monoxide"));
                no2  = getFirstValid(hourly.optJSONArray("nitrogen_dioxide"));
                so2  = 0;
                o3   = getFirstValid(hourly.optJSONArray("ozone"));
            }

            double aqi = calcAqi(pm25);
            String level = aqiLevel(aqi);
            int    color = aqiColor(aqi);

            final double fPm25 = pm25, fPm10 = pm10, fCo = co,
                         fNo2  = no2,  fSo2  = so2,  fO3 = o3;
            final double fAqi  = aqi;
            final String fLevel = level, fPlace = placeName;
            final int fColor = color;

            mainHandler.post(() -> {
                if (mapView == null) return;

                // Draw AQI circle on map
                drawHotspotCircle(lat, lon, 18000, Color.argb(70,
                    Color.red(fColor), Color.green(fColor), Color.blue(fColor)));

                // Update tap marker
                if (tapMarker != null) {
                    tapMarker.setTitle(fPlace + " — " + fLevel);
                    tapMarker.setSnippet(buildSnippet(fAqi, fPm25, fPm10, fNo2, fO3));
                    mapView.invalidate();
                }

                // Update status bar
                tvMapSubtitle.setText("📍 " + fPlace + " — AQI: " + Math.round(fAqi)
                    + " (" + fLevel + ")");

                // Show AQI popup dialog
                if (showDialog) {
                    showAqiDialog(fPlace, fAqi, fLevel, fColor,
                        fPm25, fPm10, fCo, fNo2, fSo2, fO3);
                }

                // Also show in result bar
                tvSearchResult.setText(buildResultText(fPlace, fAqi, fLevel,
                    fPm25, fPm10, fNo2, fO3));
                tvSearchResult.setVisibility(View.VISIBLE);
            });

        } catch (Exception e) {
            android.util.Log.e("Territory", "AQI fetch failed: " + e.getMessage());
            mainHandler.post(() -> tvMapSubtitle.setText("Could not load AQI data"));
        }
    }

    // ── AQI popup dialog ──────────────────────────────────────────────────────

    private void showAqiDialog(String place, double aqi, String level, int color,
                                double pm25, double pm10, double co,
                                double no2, double so2, double o3) {
        String emoji = aqiEmoji(aqi);
        String advice = aqiAdvice(aqi);

        String msg =
            "PM2.5  :  " + fmt1(pm25)  + " µg/m³\n" +
            "PM10   :  " + fmt1(pm10)  + " µg/m³\n" +
            "NO₂    :  " + fmt1(no2)   + " µg/m³\n" +
            "O₃     :  " + fmt1(o3)    + " µg/m³\n" +
            "CO     :  " + fmt1(co)    + " µg/m³\n" +
            "SO₂    :  " + fmt1(so2)   + " µg/m³\n\n" +
            "💡 " + advice;

        new AlertDialog.Builder(this)
            .setTitle(emoji + "  " + place + "\nAQI: " + Math.round(aqi) + "  —  " + level)
            .setMessage(msg)
            .setPositiveButton("Close", null)
            .setNeutralButton("📍 Centre Map", (d, w) -> {
                mapView.getController().animateTo(
                    tapMarker != null ? tapMarker.getPosition()
                                      : mapView.getMapCenter());
                mapView.getController().setZoom(10.0);
            })
            .show();
    }

    // ── City search (Nominatim geocode → AQI) ────────────────────────────────

    private void performSearch() {
        String query = etCitySearch.getText().toString().trim();
        if (query.isEmpty()) {
            Toast.makeText(this, "Enter a city or location name", Toast.LENGTH_SHORT).show();
            return;
        }
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(etCitySearch.getWindowToken(), 0);

        tvMapSubtitle.setText("Searching " + query + "...");
        tvSearchResult.setVisibility(View.GONE);

        executor.execute(() -> geocodeAndFetch(query));
    }

    private void geocodeAndFetch(String cityName) {
        try {
            String encoded = java.net.URLEncoder.encode(cityName, "UTF-8");
            String urlStr  = "https://nominatim.openstreetmap.org/search?q=" + encoded
                + "&format=json&limit=1";

            URL url = new URL(urlStr);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", getPackageName());
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);

            if (conn.getResponseCode() != 200) {
                mainHandler.post(() -> Toast.makeText(this,
                    "Could not find: " + cityName, Toast.LENGTH_SHORT).show());
                return;
            }

            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();

            JSONArray results = new JSONArray(sb.toString());
            if (results.length() == 0) {
                mainHandler.post(() -> Toast.makeText(this,
                    "No results for: " + cityName, Toast.LENGTH_SHORT).show());
                return;
            }

            JSONObject place = results.getJSONObject(0);
            double lat = place.getDouble("lat");
            double lon = place.getDouble("lon");
            String displayName = place.optString("display_name", cityName);
            String shortName   = displayName.contains(",")
                ? displayName.substring(0, displayName.indexOf(",")).trim()
                : cityName;

            mainHandler.post(() -> {
                if (mapView != null) {
                    mapView.getController().animateTo(new GeoPoint(lat, lon));
                    mapView.getController().setZoom(10.0);
                }
                // Move tap marker to searched city
                if (tapMarker == null) {
                    tapMarker = new Marker(mapView);
                    tapMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                    mapView.getOverlays().add(tapMarker);
                }
                tapMarker.setPosition(new GeoPoint(lat, lon));
                tapMarker.setTitle("Loading AQI for " + shortName + "...");
                mapView.invalidate();
                tvMapSubtitle.setText("Fetching AQI for " + shortName + "...");
            });

            fetchAndShowAqi(lat, lon, shortName, true);

        } catch (Exception e) {
            mainHandler.post(() -> Toast.makeText(this,
                "Search error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        }
    }

    // ── Fetch preset hotspots on launch ───────────────────────────────────────

    private void fetchAllHotspots() {
        for (int i = 0; i < HOTSPOT_LOCATIONS.length; i++) {
            final double lat  = HOTSPOT_LOCATIONS[i][0];
            final double lon  = HOTSPOT_LOCATIONS[i][1];
            final String name = HOTSPOT_NAMES[i];
            executor.execute(() -> fetchAndShowAqi(lat, lon, name, false));
        }
    }

    // ── Draw AQI circle polygon ───────────────────────────────────────────────

    private void drawHotspotCircle(double lat, double lon, double radiusMeters, int fillColor) {
        List<GeoPoint> points = new ArrayList<>();
        double earthRadius = 6371000.0;
        int steps = 36;
        for (int i = 0; i <= steps; i++) {
            double angle = Math.toRadians((double) i * 360 / steps);
            double dLat  = (radiusMeters / earthRadius) * Math.cos(angle);
            double dLon  = (radiusMeters / earthRadius) * Math.sin(angle)
                           / Math.cos(Math.toRadians(lat));
            points.add(new GeoPoint(lat + Math.toDegrees(dLat),
                                    lon + Math.toDegrees(dLon)));
        }
        Polygon circle = new Polygon(mapView);
        circle.setPoints(points);
        circle.getFillPaint().setColor(fillColor);
        circle.getOutlinePaint().setColor(fillColor);
        circle.getOutlinePaint().setStrokeWidth(1.5f);
        circle.getOutlinePaint().setStyle(Paint.Style.STROKE);
        mapView.getOverlays().add(0, circle);
        mapView.invalidate();
    }

    // ── NGO eco markers ───────────────────────────────────────────────────────

    private void addEcoMarkers() {
        double[][] coords = {
            {19.9975, 73.7898}, {18.5204, 73.8567},
            {19.0760, 72.8777}, {21.1458, 79.0882},
        };
        for (int i = 0; i < MARKER_TITLES.length; i++) {
            Marker m = new Marker(mapView);
            m.setPosition(new GeoPoint(coords[i][0], coords[i][1]));
            m.setTitle(MARKER_TITLES[i]);
            m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            mapView.getOverlays().add(m);
        }
    }

    // ── Location overlay ──────────────────────────────────────────────────────

    private void setupLocationOverlay() {
        locationOverlay = new MyLocationNewOverlay(
            new GpsMyLocationProvider(this), mapView);
        locationOverlay.enableMyLocation();
        mapView.getOverlays().add(locationOverlay);

        if (ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                             Manifest.permission.ACCESS_COARSE_LOCATION},
                LOCATION_PERMISSION_REQUEST);
        }
    }

    private void centerOnMyLocation() {
        if (locationOverlay == null || mapView == null) return;
        if (locationOverlay.getMyLocation() != null) {
            mapView.getController().animateTo(locationOverlay.getMyLocation());
            mapView.getController().setZoom(12.0);
        } else {
            Toast.makeText(this, "Waiting for GPS...", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        super.onRequestPermissionsResult(req, perms, results);
        if (req == LOCATION_PERMISSION_REQUEST && results.length > 0
                && results[0] == PackageManager.PERMISSION_GRANTED) {
            locationOverlay.enableMyLocation();
        }
    }

    // ── AQI helpers ───────────────────────────────────────────────────────────

    private double calcAqi(double pm25) {
        double[][] bp = {
            {0.0,   12.0,  0,   50},
            {12.1,  35.4,  51,  100},
            {35.5,  55.4,  101, 150},
            {55.5,  150.4, 151, 200},
            {150.5, 250.4, 201, 300},
            {250.5, 350.4, 301, 400},
            {350.5, 500.4, 401, 500},
        };
        for (double[] b : bp)
            if (pm25 >= b[0] && pm25 <= b[1])
                return ((b[3] - b[2]) / (b[1] - b[0])) * (pm25 - b[0]) + b[2];
        return pm25 > 500 ? 500 : 0;
    }

    private String aqiLevel(double aqi) {
        if (aqi <= 50)  return "Good";
        if (aqi <= 100) return "Moderate";
        if (aqi <= 150) return "Unhealthy for Sensitive";
        if (aqi <= 200) return "Unhealthy";
        if (aqi <= 300) return "Very Unhealthy";
        return "Hazardous";
    }

    private int aqiColor(double aqi) {
        if (aqi <= 50)  return Color.rgb(29,  185, 84);   // green
        if (aqi <= 100) return Color.rgb(255, 213, 79);   // yellow
        if (aqi <= 150) return Color.rgb(255, 167, 38);   // orange
        if (aqi <= 200) return Color.rgb(239, 83,  80);   // red
        if (aqi <= 300) return Color.rgb(156, 39,  176);  // purple
        return Color.rgb(198, 40, 40);                    // dark red
    }

    private String aqiEmoji(double aqi) {
        if (aqi <= 50)  return "🟢";
        if (aqi <= 100) return "🟡";
        if (aqi <= 150) return "🟠";
        if (aqi <= 200) return "🔴";
        if (aqi <= 300) return "🟣";
        return "⚫";
    }

    private String aqiAdvice(double aqi) {
        if (aqi <= 50)  return "Air quality is satisfactory. Enjoy outdoor activities!";
        if (aqi <= 100) return "Acceptable quality. Unusually sensitive people should limit prolonged outdoor exertion.";
        if (aqi <= 150) return "Sensitive groups should reduce outdoor activity.";
        if (aqi <= 200) return "Everyone should reduce prolonged outdoor exertion.";
        if (aqi <= 300) return "Health alert! Everyone should avoid outdoor activity.";
        return "Emergency conditions! Stay indoors, keep windows shut.";
    }

    private String buildSnippet(double aqi, double pm25, double pm10,
                                 double no2, double o3) {
        return String.format(Locale.getDefault(),
            "AQI: %.0f | PM2.5: %.1f | PM10: %.1f\nNO₂: %.1f | O₃: %.1f",
            aqi, pm25, pm10, no2, o3);
    }

    private String buildResultText(String place, double aqi, String level,
                                    double pm25, double pm10, double no2, double o3) {
        return String.format(Locale.getDefault(),
            "📍 %s — AQI: %.0f (%s)  PM2.5: %.1f  PM10: %.1f  NO₂: %.1f  O₃: %.1f",
            place, aqi, level, pm25, pm10, no2, o3);
    }

    private double getFirstValid(JSONArray arr) {
        if (arr == null) return 0;
        try {
            for (int i = 0; i < Math.min(arr.length(), 6); i++)
                if (!arr.isNull(i)) return arr.getDouble(i);
        } catch (Exception ignored) {}
        return 0;
    }

    private String fmt1(double v) {
        return String.format(Locale.getDefault(), "%.1f", v);
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override protected void onResume()  { super.onResume();  if (mapView != null) mapView.onResume(); }
    @Override protected void onPause()   { super.onPause();   if (mapView != null) mapView.onPause(); }
    @Override protected void onDestroy() { super.onDestroy(); if (executor != null) executor.shutdown(); }

    // ── Bottom nav ────────────────────────────────────────────────────────────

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
        findViewById(R.id.navNGOs).setOnClickListener(v ->
            startActivity(new Intent(this, NGOsActivity.class)));
        findViewById(R.id.navProfile).setOnClickListener(v ->
            startActivity(new Intent(this, ProfileActivity.class)));
    }
}
