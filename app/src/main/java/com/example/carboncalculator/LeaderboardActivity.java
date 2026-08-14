package com.example.carboncalculator;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.annotation.NonNull;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ValueEventListener;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class LeaderboardActivity extends BaseActivity {

    private Spinner     spinnerAreaFilter;
    private ListView    listLeaderboard;
    private TextView    tvEmpty, tvAreaTitle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_leaderboard);

        spinnerAreaFilter   = findViewById(R.id.spinnerAreaFilter);
        listLeaderboard     = findViewById(R.id.listLeaderboard);
        tvEmpty             = findViewById(R.id.tvEmpty);
        tvAreaTitle         = findViewById(R.id.tvAreaTitle);

        SharedPreferences prefs   = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        String userArea           = prefs.getString("userArea", "Mumbai");
        String[] areas            = getResources().getStringArray(R.array.area_list);
        int selectedIndex = 0;
        for (int i = 0; i < areas.length; i++) {
            if (areas[i].equals(userArea)) { selectedIndex = i; break; }
        }

        spinnerAreaFilter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                loadLeaderboard(p.getItemAtPosition(pos).toString());
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
        spinnerAreaFilter.setSelection(selectedIndex);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
    }

    private void loadLeaderboard(String area) {
        tvAreaTitle.setText("🗺 " + area + " Territory — Tree Leaderboard");
        listLeaderboard.setVisibility(View.GONE);
        tvEmpty.setText("Loading...");
        tvEmpty.setVisibility(View.VISIBLE);

        String currentUid = FirebaseManager.uid();

        // Read ALL users and filter client-side — avoids needing .indexOn rule for "area"
        FirebaseManager.db().child("users")
            .addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snap) {

                    List<String[]> entries = new ArrayList<>();
                    for (DataSnapshot userSnap : snap.getChildren()) {
                        // Client-side filter by area
                        String userArea = userSnap.child("area").getValue(String.class);
                        if (!area.equals(userArea)) continue;

                        String uid    = userSnap.getKey();
                        String name   = userSnap.child("name").getValue(String.class);
                        Integer trees = userSnap.child("trees").getValue(Integer.class);
                        if (name  == null) name  = uid;
                        if (trees == null) trees = 0;
                        entries.add(new String[]{uid, name, String.valueOf(trees)});
                    }

                    if (entries.isEmpty()) {
                        listLeaderboard.setVisibility(View.GONE);
                        tvEmpty.setText("No users found in " + area + " yet.");
                        tvEmpty.setVisibility(View.VISIBLE);
                        return;
                    }

                    Collections.sort(entries,
                        (a, b) -> Integer.parseInt(b[2]) - Integer.parseInt(a[2]));

                    String[] medals = {"🥇", "🥈", "🥉"};
                    List<String> rows = new ArrayList<>();
                    for (int i = 0; i < entries.size(); i++) {
                        String medal = i < medals.length ? medals[i] : (i + 1) + ".";
                        int    tc    = Integer.parseInt(entries.get(i)[2]);
                        String badge = getBadge(tc);
                        String you   = entries.get(i)[0].equals(currentUid) ? "  ← You" : "";
                        rows.add(medal + "  " + entries.get(i)[1]
                            + "  " + badge + "  🌳 " + tc + " trees" + you);
                    }

                    listLeaderboard.setVisibility(View.VISIBLE);
                    tvEmpty.setVisibility(View.GONE);
                    listLeaderboard.setAdapter(new ArrayAdapter<>(
                        LeaderboardActivity.this,
                        android.R.layout.simple_list_item_1, rows));
                }

                @Override
                public void onCancelled(@NonNull DatabaseError e) {
                    tvEmpty.setText("Could not load leaderboard. Check connection.");
                    tvEmpty.setVisibility(View.VISIBLE);
                }
            });
    }

    private String getBadge(int trees) {
        if (trees >= 20) return "🌳";
        if (trees >= 10) return "🌿";
        if (trees >= 5)  return "🌱";
        if (trees >= 1)  return "🪴";
        return "";
    }
}
