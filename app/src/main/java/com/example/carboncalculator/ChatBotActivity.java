package com.example.carboncalculator;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ChatBotActivity extends BaseActivity {

    // ── Replace with your Gemini API key from https://aistudio.google.com/app/apikey ──
    private static final String GEMINI_API_KEY = "YOUR_GEMINI_API_KEY_HERE";
    private static final String GEMINI_URL =
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=";

    private LinearLayout chatMessages, chipContainer;
    private ScrollView chatScroll;
    private EditText etInput;
    private Handler mainHandler;
    private ExecutorService executor;
    private View btnSend;

    private int userTrees, userPoints;
    private float userCO2Today;
    private String userName, userArea;

    private static final String[] CHIPS = {
        "Reduce CO₂", "River Cleaning", "My Stats", "Plant Trees",
        "Save Electricity", "Eco Transport", "Waste Tips", "Water Usage"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chatbot);

        mainHandler   = new Handler(Looper.getMainLooper());
        executor      = Executors.newSingleThreadExecutor();
        chatMessages  = findViewById(R.id.chatMessages);
        chatScroll    = findViewById(R.id.chatScroll);
        chipContainer = findViewById(R.id.chipContainer);
        etInput       = findViewById(R.id.etChatInput);
        btnSend       = findViewById(R.id.btnSend);

        loadUserData();
        buildChips();

        btnSend.setOnClickListener(v -> sendMessage());
        findViewById(R.id.btnChatClose).setOnClickListener(v -> finish());

        etInput.setOnEditorActionListener((v, actionId, event) -> {
            if (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER) {
                sendMessage(); return true;
            }
            return false;
        });

        addBotMessage("👋 Hi " + userName + "! I'm EcoBot — powered by Gemini AI.\n\n"
            + "Ask me anything about:\n"
            + "• Reducing your carbon footprint\n"
            + "• River & water body cleaning\n"
            + "• Your personal eco stats\n\n"
            + "I give real, personalised answers! 🌿");
    }

    // ── Load user data ────────────────────────────────────────────────────────

    private void loadUserData() {
        // Load from local cache first for instant display
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        String uid = FirebaseManager.uid();
        userName     = prefs.getString("username", "Friend");
        userArea     = prefs.getString("userArea",  "India");
        userTrees    = uid != null ? prefs.getInt("trees_"  + uid, 0) : 0;
        userPoints   = uid != null ? prefs.getInt("points_" + uid, 0) : 0;
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        String today = sdf.format(new java.util.Date());
        userCO2Today = uid != null ? prefs.getFloat("co2_" + uid + "_" + today, 0f) : 0f;

        // Then refresh from Firebase in background
        if (uid != null) {
            FirebaseManager.userRef(uid).addListenerForSingleValueEvent(
                new com.google.firebase.database.ValueEventListener() {
                    @Override
                    public void onDataChange(com.google.firebase.database.DataSnapshot snap) {
                        String fbName   = snap.child("name").getValue(String.class);
                        String fbArea   = snap.child("area").getValue(String.class);
                        Integer fbTrees = snap.child("trees").getValue(Integer.class);
                        Integer fbPts   = snap.child("points").getValue(Integer.class);
                        if (fbName  != null) userName   = fbName;
                        if (fbArea  != null) userArea   = fbArea;
                        if (fbTrees != null) userTrees  = fbTrees;
                        if (fbPts   != null) userPoints = fbPts;
                    }
                    @Override
                    public void onCancelled(com.google.firebase.database.DatabaseError e) {}
                });
        }
    }

    // ── Quick chips ───────────────────────────────────────────────────────────

    private void buildChips() {
        for (String chip : CHIPS) {
            TextView tv = new TextView(this);
            tv.setText(chip);
            tv.setTextColor(Color.parseColor("#3DAB57"));
            tv.setTextSize(12);
            tv.setBackground(ContextCompat.getDrawable(this, R.drawable.bg_badge_green));
            int h = dpToPx(8), v2 = dpToPx(5);
            tv.setPadding(h * 2, v2, h * 2, v2);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dpToPx(8));
            tv.setLayoutParams(lp);
            tv.setOnClickListener(view -> handleInput(chip));
            chipContainer.addView(tv);
        }
    }

    // ── Send message ──────────────────────────────────────────────────────────

    private void sendMessage() {
        String text = etInput.getText().toString().trim();
        if (text.isEmpty()) return;
        etInput.setText("");
        handleInput(text);
    }

    private void handleInput(String input) {
        addUserMessage(input);
        showTypingIndicator();
        setBtnEnabled(false);

        // Build personalised context for Gemini
        String context = buildUserContext();

        if (GEMINI_API_KEY.equals("YOUR_GEMINI_API_KEY_HERE")) {
            // No API key — use offline rule-based engine
            mainHandler.postDelayed(() -> {
                removeTypingIndicator();
                setBtnEnabled(true);
                addBotMessage(offlineReply(input.toLowerCase()));
            }, 700);
        } else {
            // Live Gemini AI call
            executor.execute(() -> {
                String reply = callGemini(context, input);
                mainHandler.post(() -> {
                    removeTypingIndicator();
                    setBtnEnabled(true);
                    addBotMessage(reply);
                });
            });
        }
    }

    // ── Gemini API call ───────────────────────────────────────────────────────

    private String callGemini(String systemContext, String userMessage) {
        try {
            URL url = new URL(GEMINI_URL + GEMINI_API_KEY);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);

            // Build request JSON
            JSONObject systemInstruction = new JSONObject();
            JSONObject sysContent = new JSONObject();
            JSONArray sysParts = new JSONArray();
            JSONObject sysPart = new JSONObject();
            sysPart.put("text", systemContext);
            sysParts.put(sysPart);
            sysContent.put("parts", sysParts);
            systemInstruction.put("parts", sysParts);

            JSONObject userContent = new JSONObject();
            JSONArray userParts = new JSONArray();
            JSONObject userPart = new JSONObject();
            userPart.put("text", userMessage);
            userParts.put(userPart);
            userContent.put("role", "user");
            userContent.put("parts", userParts);

            JSONArray contents = new JSONArray();
            contents.put(userContent);

            JSONObject body = new JSONObject();
            body.put("system_instruction", systemInstruction);
            body.put("contents", contents);

            // Generation config — keep responses concise
            JSONObject genConfig = new JSONObject();
            genConfig.put("maxOutputTokens", 400);
            genConfig.put("temperature", 0.7);
            body.put("generationConfig", genConfig);

            OutputStream os = conn.getOutputStream();
            os.write(body.toString().getBytes("UTF-8"));
            os.close();

            int code = conn.getResponseCode();
            BufferedReader br;
            if (code == 200) {
                br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            } else {
                br = new BufferedReader(new InputStreamReader(conn.getErrorStream()));
                StringBuilder err = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) err.append(line);
                return "⚠️ API error " + code + ". Using offline mode:\n\n" + offlineReply(userMessage.toLowerCase());
            }

            StringBuilder response = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) response.append(line);
            br.close();

            // Parse response
            JSONObject json = new JSONObject(response.toString());
            return json.getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text");

        } catch (Exception e) {
            return "📡 No internet connection. Here's an offline answer:\n\n"
                + offlineReply(userMessage.toLowerCase());
        }
    }

    // ── System context — tells Gemini who the user is ─────────────────────────

    private String buildUserContext() {
        return "You are EcoBot, an expert eco-assistant embedded in a Carbon Calculator Android app. "
            + "You specialise in:\n"
            + "1. Personalised carbon footprint reduction advice\n"
            + "2. River and water body cleaning solutions\n"
            + "3. Tree planting guidance\n"
            + "4. Eco-friendly lifestyle tips for India\n\n"
            + "Current user profile:\n"
            + "- Name: " + userName + "\n"
            + "- Area: " + userArea + "\n"
            + "- Trees planted: " + userTrees + "\n"
            + "- Eco points: " + userPoints + "\n"
            + "- Today's CO₂ footprint: " + String.format("%.1f", userCO2Today) + " kg\n\n"
            + "Rules:\n"
            + "- Always personalise answers using the user's data above\n"
            + "- Keep responses concise (max 200 words), use bullet points\n"
            + "- Use relevant emojis to make it engaging\n"
            + "- For river cleaning, give practical step-by-step solutions\n"
            + "- Reference India-specific context (Maharashtra, Nashik, Godavari river)\n"
            + "- If asked about stats, use the numbers provided above\n"
            + "- Always end with one actionable tip the user can do TODAY";
    }

    // ── Offline fallback engine ───────────────────────────────────────────────

    private String offlineReply(String q) {
        if (q.contains("stat") || q.contains("my data") || q.contains("progress"))
            return "📊 Your stats:\n🌳 Trees: " + userTrees + "\n⭐ Points: " + userPoints
                + "\n💨 Today's CO₂: " + String.format("%.1f", userCO2Today) + " kg\n📍 Area: " + userArea;
        if (q.contains("river") || q.contains("water") || q.contains("clean"))
            return "🌊 River Cleaning:\n1. Report dumping to NMC: 0253-2575631\n2. Join weekend clean drives\n3. Plant trees along riverbanks\n4. Use eco-friendly detergents\n5. Never dump chemicals in drains";
        if (q.contains("carbon") || q.contains("co2") || q.contains("emission") || q.contains("reduce"))
            return "💡 Reduce CO₂:\n• Use public transport\n• Switch to LED bulbs\n• Plant trees (you have " + userTrees + ")\n• Reduce meat meals\n• Unplug standby devices";
        if (q.contains("tree") || q.contains("plant"))
            return "🌳 Plant trees! You have " + userTrees + ". Need " + Math.max(0, 10 - userTrees) + " more for Green Champion badge.\nBest trees: Neem, Peepal, Mango, Bamboo";
        if (q.contains("electric") || q.contains("power"))
            return "⚡ Save electricity:\n• LED bulbs save 75%\n• AC at 24°C saves 6% per degree\n• Unplug chargers when idle\n• Solar panels pay back in 4-5 years";
        if (q.contains("transport") || q.contains("car") || q.contains("travel"))
            return "🚗 Eco transport:\n• Bus: 0.089 kg CO₂/km\n• Car: 0.192 kg CO₂/km\n• Cycle: 0 kg CO₂/km ✅\n• Carpool to halve your footprint";
        return "🤖 I'm EcoBot! Ask me about:\n• Carbon reduction\n• River cleaning\n• Tree planting\n• Electricity saving\n• Eco transport\n• Your eco stats";
    }

    // ── Typing indicator ──────────────────────────────────────────────────────

    private TextView typingView;

    private void showTypingIndicator() {
        typingView = new TextView(this);
        typingView.setText("🤖 EcoBot is thinking...");
        typingView.setTextColor(Color.parseColor("#7C6652"));
        typingView.setTextSize(12);
        typingView.setTag("typing");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dpToPx(4), 0, dpToPx(4));
        typingView.setLayoutParams(lp);
        chatMessages.addView(typingView);
        scrollToBottom();
    }

    private void removeTypingIndicator() {
        if (typingView != null) {
            chatMessages.removeView(typingView);
            typingView = null;
        }
    }

    // ── UI helpers ────────────────────────────────────────────────────────────

    private void addUserMessage(String text) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.setMargins(dpToPx(48), dpToPx(6), 0, dpToPx(6));
        row.setLayoutParams(rowLp);

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#FFFFFF"));
        tv.setTextSize(14);
        tv.setBackground(ContextCompat.getDrawable(this, R.drawable.bg_nav_active_pill));
        tv.setPadding(dpToPx(14), dpToPx(10), dpToPx(14), dpToPx(10));
        row.addView(tv);
        chatMessages.addView(row);
        scrollToBottom();
    }

    private void addBotMessage(String text) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.START);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.setMargins(0, dpToPx(6), dpToPx(48), dpToPx(6));
        row.setLayoutParams(rowLp);

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#2D2010"));
        tv.setTextSize(13);
        tv.setBackground(ContextCompat.getDrawable(this, R.drawable.bg_rank_pill));
        tv.setPadding(dpToPx(14), dpToPx(10), dpToPx(14), dpToPx(10));
        row.addView(tv);
        chatMessages.addView(row);
        scrollToBottom();
    }

    private void setBtnEnabled(boolean enabled) {
        btnSend.setEnabled(enabled);
        btnSend.setAlpha(enabled ? 1f : 0.5f);
    }

    private void scrollToBottom() {
        chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
    }

    private int dpToPx(int dp) {
        return (int)(dp * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) executor.shutdown();
    }
}
