package com.example.carboncalculator;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

/**
 * Central access point for Firebase Auth and Realtime Database references.
 *
 * Database structure (matches security rules):
 *   users/<uid>/          — profile: name, email, area, accountType, annualEmissions
 *   co2_logs/<uid>/<id>/  — daily CO2 entries: transportType, distanceKm, emissionsTons, timestamp
 *   incidents/<id>/       — river pollution reports
 */
public class FirebaseManager {

    private static FirebaseAuth    auth;
    private static DatabaseReference db;

    public static FirebaseAuth auth() {
        if (auth == null) auth = FirebaseAuth.getInstance();
        return auth;
    }

    public static DatabaseReference db() {
        if (db == null)
            db = FirebaseDatabase.getInstance().getReference();
        return db;
    }

    // ── Convenience path helpers ──────────────────────────────────────────────

    /** /users/<uid> */
    public static DatabaseReference userRef(String uid) {
        return db().child("users").child(uid);
    }

    /** /co2_logs/<uid> */
    public static DatabaseReference co2LogsRef(String uid) {
        return db().child("co2_logs").child(uid);
    }

    /** /incidents */
    public static DatabaseReference incidentsRef() {
        return db().child("incidents");
    }

    // ── Current user shortcuts ────────────────────────────────────────────────

    public static FirebaseUser currentUser() {
        return auth().getCurrentUser();
    }

    public static String uid() {
        FirebaseUser u = currentUser();
        return u != null ? u.getUid() : null;
    }

    public static boolean isLoggedIn() {
        return currentUser() != null;
    }
}
