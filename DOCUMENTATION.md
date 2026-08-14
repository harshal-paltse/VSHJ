# Carbon Calculator App — Complete Technical Documentation

---

## Table of Contents

1. [App Overview](#1-app-overview)
2. [Architecture & Tech Stack](#2-architecture--tech-stack)
3. [Firebase Database Structure](#3-firebase-database-structure)
4. [Authentication Flow](#4-authentication-flow)
5. [Screen-by-Screen Reference](#5-screen-by-screen-reference)
   - 5.1 [Login](#51-login)
   - 5.2 [Register](#52-register)
   - 5.3 [Main Dashboard](#53-main-dashboard)
   - 5.4 [Track CO₂](#54-track-co₂)
   - 5.5 [Scan Waste](#55-scan-waste)
   - 5.6 [Tree Log](#56-tree-log)
   - 5.7 [Territory (Air Quality Map)](#57-territory-air-quality-map)
   - 5.8 [River Monitor](#58-river-monitor)
   - 5.9 [NGOs](#59-ngos)
   - 5.10 [Leaderboard](#510-leaderboard)
   - 5.11 [Profile](#511-profile)
   - 5.12 [EcoBot ChatBot](#512-ecobot-chatbot)
6. [Notifications & Alerts](#6-notifications--alerts)
7. [Localisation (Multi-language)](#7-localisation-multi-language)
8. [Emission Factors Used](#8-emission-factors-used)
9. [Badge & Points System](#9-badge--points-system)
10. [Map Pin Colour Reference](#10-map-pin-colour-reference)
11. [Key Data Flows (Sequence Summary)](#11-key-data-flows-sequence-summary)

---

## 1. App Overview

**Carbon Calculator** is an Android application that helps citizens of India (primarily Nashik / Maharashtra) track their personal carbon footprint, report environmental issues, plant trees, and connect with local NGOs.

**Core goals:**
- Measure and reduce daily CO₂ emissions
- Report river/waste pollution with GPS and photos
- Track tree planting and earn eco badges
- View live Air Quality Index (AQI) on an interactive map
- Connect with and alert local NGOs automatically

---

## 2. Architecture & Tech Stack

| Layer | Technology |
|---|---|
| Language | Java (Android SDK) |
| Min SDK | Android 7.0 (API 24) |
| Authentication | Firebase Authentication (email + password) |
| Database | Firebase Realtime Database |
| Maps | OSMDroid (OpenStreetMap) |
| Map tiles | CartoDB Positron (street) · Esri World Imagery (satellite) |
| Air Quality API | Open-Meteo Air Quality API (free, no key) |
| Geocoding | Nominatim / OpenStreetMap (free, no key) |
| Chatbot AI | Google Gemini 1.5 Flash API (requires API key) |
| Email | JavaMail via Gmail SMTP (TLS, port 587) |
| PDF generation | Android PdfDocument (built-in) |
| QR codes | ZXing library |
| SMS | Android SmsManager |
| Storage | SharedPreferences (local cache) |

**BaseActivity** — All screens extend `BaseActivity`, which applies the saved locale (language) before the layout inflates so the language switch works globally.

---

## 3. Firebase Database Structure

```
root/
├── users/
│   └── <uid>/
│       ├── name            (String)
│       ├── username        (String)
│       ├── email           (String)
│       ├── area            (String)   — city/region selected at registration
│       ├── accountType     (String)   — "individual"
│       ├── annualEmissions (Double)   — cumulative CO₂ in tons
│       ├── trees           (Integer)  — total trees logged
│       ├── points          (Integer)  — total eco points
│       ├── streak          (Integer)  — consecutive days tracked
│       └── treeLocations/
│           └── <index>/
│               ├── lat       (Double)
│               ├── lon       (Double)
│               ├── timestamp (ServerValue.TIMESTAMP)
│               └── treeIndex (Integer)
│
├── co2_logs/
│   └── <uid>/
│       └── <pushId>/
│           ├── transportType   (String)
│           ├── distanceKm      (Double)
│           ├── emissionsTons   (Double)  — total in tons
│           ├── timestamp       (ServerValue.TIMESTAMP)
│           ├── travelKg        (Double)
│           ├── electricityKg   (Double)
│           ├── meatKg          (Double)
│           ├── waterKg         (Double)
│           ├── wasteKg         (Double)
│           ├── shoppingKg      (Double)
│           ├── digitalKg       (Double)
│           └── date            (String)  — "yyyy-MM-dd"
│
└── incidents/
    └── <pushId>/
        ├── description   (String)
        ├── latitude      (Double)
        ├── longitude     (Double)
        ├── photoFileName (String)
        ├── reportedAt    (ServerValue.TIMESTAMP)
        ├── reporter      (String)  — display name
        ├── reporterUid   (String)  — Firebase UID
        ├── status        (String)  — "active" | "resolved"
        └── displayTime   (String)  — "dd MMM yyyy, HH:mm"
```

---

## 4. Authentication Flow

```
App Launch
    │
    ├── FirebaseManager.isLoggedIn() == true
    │       └── → MainActivity (skip login)
    │
    └── FirebaseManager.isLoggedIn() == false
            └── → LoginActivity
                    ├── User enters email + password
                    │       └── signInWithEmailAndPassword()
                    │               ├── Success → load profile from /users/<uid>
                    │               │           → save to SharedPreferences
                    │               │           → MainActivity
                    │               └── Failure → show error Toast
                    │
                    └── "Register" link → RegisterActivity
                            ├── Validate: name, username, email, password match, length ≥ 6
                            ├── createUserWithEmailAndPassword()
                            ├── On success → write profile to /users/<uid>
                            │             → save to SharedPreferences
                            │             → MainActivity
                            └── On failure → show error Toast
```

**SharedPreferences keys (PREFS = "CarbonPrefs"):**

| Key | Type | Description |
|---|---|---|
| `loggedInUser` | String | Firebase UID of current user |
| `username` | String | Display name |
| `userEmail` | String | Email address |
| `userArea` | String | Area/city |
| `trees_<uid>` | Int | Local tree count cache |
| `points_<uid>` | Int | Local points cache |
| `streak_<uid>` | Int | Consecutive tracking days |
| `lastTracked_<uid>` | String | Last date user tracked CO₂ |
| `co2_<uid>_yyyy-MM-dd` | Float | Daily CO₂ in kg |
| `river_report_<key>` | String | Pipe-delimited local incident cache |

---

## 5. Screen-by-Screen Reference

---

### 5.1 Login

**File:** `LoginActivity.java` · **Layout:** `activity_login.xml`

- Checks Firebase session on startup — if already logged in, skips straight to Main.
- Input: email + password.
- On success: loads user profile from Firebase into SharedPreferences, then goes to `MainActivity`.
- Shows a `ProgressBar` while the async login is in progress.

---

### 5.2 Register

**File:** `RegisterActivity.java` · **Layout:** `activity_register.xml`

**Fields:** Full name · Username · Email · Password · Confirm password · Area (Spinner)

**Validation rules:**
- All fields must be filled
- Email must pass `Patterns.EMAIL_ADDRESS`
- Passwords must match and be ≥ 6 characters

**On success:**
1. Creates Firebase Auth user
2. Writes profile to `/users/<uid>` with `trees=0`, `points=0`, `streak=0`
3. Caches values in SharedPreferences
4. Navigates to `MainActivity`

---

### 5.3 Main Dashboard

**File:** `MainActivity.java` · **Layout:** `activity_main.xml`

The home screen. Displayed after login. Requires Firebase Auth session — redirects to `LoginActivity` if not logged in.

**Data shown:**

| Widget | Source | Description |
|---|---|---|
| Greeting | Local time (Calendar) | Morning / Afternoon / Evening |
| Username | SharedPreferences / Firebase | Logged-in user's name |
| Date label | `SimpleDateFormat` | Current date |
| Total CO₂ saved | `trees × 21.0 kg` | Lifetime offset from trees |
| Today's CO₂ | SharedPreferences `co2_<uid>_<date>` | Today's footprint from Track screen |
| Tree count | Firebase `/users/<uid>/trees` | Number of trees logged |
| Points | Firebase `/users/<uid>/points` | Total eco points |
| Streak | Firebase `/users/<uid>/streak` | Consecutive tracking days |
| Badge | Tree count threshold | See §9 |
| Eco Score ring | `min(trees × 10, 100)` | Rendered by `EcoScoreView` |
| Tree goal progress | `trees / 10 × 100%` | ProgressBar, goal = 10 trees |
| Daily Tip | `DAY_OF_YEAR % 8` | Rotates through 8 fixed tips |
| Weekly CO₂ | SharedPreferences (7 days) | Sum of last 7 days |
| Weekly avg | Weekly total / tracked days | Average daily footprint |
| Days tracked | Count of days with entries | Out of 7 |

**Navigation:** Scan · Track · Trees · Territory · NGOs · Profile · River Monitor card · FAB → ChatBot

---

### 5.4 Track CO₂

**File:** `TrackActivity.java` · **Layout:** `activity_track.xml`

Calculates the user's daily carbon footprint across 7 categories using India-specific emission factors.

**Emission factors (IPCC / CEA 2022):**

| Category | Slider range | Factor | Unit |
|---|---|---|---|
| Travel (car) | 0–200 km | 0.192 kg/km | kg CO₂ |
| Electricity | 0–100 kWh | 0.716 kg/kWh | kg CO₂ |
| Meat | 0–10 servings | 3.3 kg/serving | kg CO₂ |
| Water | 0–500 L | 0.000298 kg/L | kg CO₂ |
| Waste | 0–20 kg | 0.5 kg/kg | kg CO₂ |
| Shopping | 0–10 items | 6.0 kg/item | kg CO₂ |
| Digital use | 0–24 hours | 0.036 kg/hour | kg CO₂ |

**Real-time recalculation:** Every slider movement recalculates all values instantly.

**Impact label thresholds:**
- < 5 kg → 🌿 Low Impact
- 5–15 kg → ⚠️ Moderate Impact
- > 15 kg → 🔴 High Impact

**"Calculate" button actions:**
1. Shows breakdown dialog
2. Saves to Firebase `/co2_logs/<uid>/`
3. Saves today's total to SharedPreferences (for dashboard, chatbot)
4. Updates `annualEmissions` on user profile
5. Updates streak (consecutive days)
6. Sends carbon report email to user

**Streak logic:**
- If today ≠ last tracked date: increment streak (if yesterday was last tracked) or reset to 1
- Synced to Firebase `/users/<uid>/streak`

**Weekly chart:** Custom `WeeklyChartView` reads 7 days from SharedPreferences. Average shown below.

---

### 5.5 Scan Waste

**File:** `ScanActivity.java` · **Layout:** `activity_scan.xml`

Simulates a waste scanner (camera or gallery) and demonstrates pollution impact over time.

**Waste types detected (simulated random):**
- ♻️ Plastic Bottle (94%) · 🗑️ Organic Waste (88%) · 📦 Cardboard (91%)
- 🔋 E-Waste (85%) · 🥫 Metal Can (96%)

**On scan:**
1. Shows detected waste type + confidence + disposal tip
2. Starts a cleanup countdown timer (simulated: 1 real second = 1 "day")
3. Sends SMS alert to local NGOs via `PollutionAlertHelper.sendNgoSmsAlert()`

**Cleanup timer — Day-by-day pollution consequences:**

| Day | Effect | Severity |
|---|---|---|
| 1 | Pest Attraction (dengue/malaria risk) | Low (yellow) |
| 2 | Water Contamination (groundwater) | Low |
| 3 | Air Pollution (methane) | Medium (orange) |
| 4 | Rodent Infestation | Medium |
| 5 | Drain Blockage (flooding) | Medium |
| 6 | Toxic Soil (heavy metals) | High (red) |
| 7 | Public Health Crisis | High |
| 8+ | Carbon Emission Spike | High |

Each day's card appears dynamically as the timer counts.

**"Mark Cleaned"** — stops timer, hides cleanup panel.

**Emergency contacts** (direct call buttons):
- NMC Nashik: 0253-2575631
- Vasundhara NGO
- Green Nashik NGO

---

### 5.6 Tree Log

**File:** `TreeLogActivity.java` · **Layout:** `activity_tree_log.xml`

Lets users log tree planting with a photo and GPS coordinates.

**Flow:**
1. App requests location + camera + SMS permissions
2. User takes a photo with the camera (required)
3. Tap "Log Tree" →
   - Reads current tree count from Firebase
   - Increments trees (+1) and points (+50)
   - Saves tree location under `/users/<uid>/treeLocations/<index>`
   - Updates local SharedPreferences cache and leaderboard data
   - Sends SMS to local NGOs (Vasundhara + Green Nashik)
   - Sends appreciation email with PDF certificate to user's email

**Stats displayed:**
- Total trees planted
- CO₂ reduced: `trees × 21.0 kg`
- Progress bar toward goal of 10 trees
- Badge earned (see §9)

**Certificate (PDF):**
Generated with `Android PdfDocument` — A4 landscape design includes:
- Header with organization name
- Recipient name in navy blue
- Tree count in large green text
- CO₂ offset line
- Badge pill
- Certificate number + date
- Three signature blocks (Vasundhara NGO, Green Nashik NGO)
- QR code (ZXing) encoding certificate details for verification
- Footer motto

---

### 5.7 Territory (Air Quality Map)

**File:** `TerritoryActivity.java` · **Layout:** `activity_territory.xml`

An interactive map showing live Air Quality Index (AQI) data for any location.

**Map controls:**
- 🔍 City search (Nominatim geocode → AQI fetch)
- ⊕ Centre on my GPS location
- 🛰/🗺 Toggle satellite / street tiles

**On map tap:**
1. Reverse geocode the tapped coordinates via Nominatim to get a place name
2. Fetch AQI from Open-Meteo Air Quality API (PM2.5, PM10, CO, NO₂, SO₂, O₃)
3. Draw a colour-coded circle on the map
4. Show popup dialog with full pollutant breakdown + health advice

**AQI calculation** (from PM2.5 using US EPA breakpoints):

| AQI Range | Level | Colour |
|---|---|---|
| 0–50 | Good | 🟢 Green |
| 51–100 | Moderate | 🟡 Yellow |
| 101–150 | Unhealthy for Sensitive | 🟠 Orange |
| 151–200 | Unhealthy | 🔴 Red |
| 201–300 | Very Unhealthy | 🟣 Purple |
| 301–500 | Hazardous | ⚫ Dark Red |

**Preset hotspot cities loaded on startup:**
Nashik · Pune · Mumbai · Nagpur · Delhi · Bangalore · Hyderabad

**NGO eco markers** permanently placed at 4 Nashik/Maharashtra locations.

---

### 5.8 River Monitor

**File:** `RiverMonitorActivity.java` · **Layout:** `activity_river_monitor.xml`

Lets users report river pollution (Godavari River, Nashik area) with photo + GPS, and see all reports on a live map.

**Screen layout (top to bottom):**
1. Header bar
2. OSMDroid map (280 dp) showing report pins
3. Scrollable form: photo · location · description · submit button · timer · report history

**Reporting flow:**
1. App requests location + camera + SMS permissions
2. User captures photo OR picks from gallery (required)
3. Optionally types a description
4. Tap "Report Pollution to NGO and NMC":
   - Pushes incident to Firebase `/incidents/<pushId>`
   - Immediately drops a **yellow pin** on the map at the user's GPS location
   - Caches report in SharedPreferences
   - Sends SMS to NMC Nashik + Vasundhara NGO + Green Nashik NGO
   - Shows elapsed timer card
   - Clears form

**Map pin colour rules:**

| Colour | Meaning | Condition |
|---|---|---|
| 🟡 Yellow | Fresh report | Active AND submitted < 24 hours ago |
| 🔴 Red | Overdue | Active AND submitted ≥ 24 hours ago |
| ✅ Green | Resolved | Marked as resolved |

The yellow temp pin is replaced automatically when Firebase's real-time listener fires with the confirmed data.

**Timer colours:**
- < 30 min → green ("Report sent — awaiting response")
- 30 min – 2 h → orange ("No response yet — escalating...")
- > 2 h → red ("URGENT — No action taken!")

**"Mark as Resolved":**
- Stops timer, hides timer card
- Updates all of the current user's active incidents to `status = "resolved"` in Firebase
- Updates local SharedPreferences cache

**Past reports** loaded from Firebase on open, filtered client-side by `reporterUid`.

**System hotspot markers** (fixed, always shown):
- 🗑 Ramkund Ghat
- 🗑 Panchavati Ghat
- 🏭 Industrial discharge point
- 🗑 Ramkund Steps

---

### 5.9 NGOs

**File:** `NGOsActivity.java` · **Layout:** `activity_ngos.xml` · Item: `item_ngo.xml`

Directory of NGOs in three tabs:

| Tab | NGOs |
|---|---|
| Local NGOs | Green Foundation (Nashik) · Earth Protectors (Pune) · Clean Rivers India (Mumbai) · Eco Warriors (Nagpur) |
| Eco Leagues | Green Champions League · Carbon Zero Alliance |
| Support | Climate Help Desk · Eco Counselors |

Each card shows: name · city · projects count · volunteers count · rating

**Action buttons:**
- **Message** — opens SMS app pre-filled with a collaboration message
- **Call** — opens the phone dialer with the NGO's number

---

### 5.10 Leaderboard

**File:** `LeaderboardActivity.java` · **Layout:** `activity_leaderboard.xml`

Ranks all users in a selected area by trees planted.

**How it works:**
1. Reads all `/users` from Firebase
2. Filters client-side by the selected area (Spinner)
3. Sorts by tree count descending
4. Shows medals: 🥇 🥈 🥉 for top 3, numbered positions after
5. Marks the current user's row with "← You"
6. Shows badge emoji next to each name

The current user's area is pre-selected from SharedPreferences when the screen opens.

---

### 5.11 Profile

**File:** `ProfileActivity.java` · **Layout:** `activity_profile.xml`

Shows the user's profile and their complete river pollution report history.

**Profile data** (from Firebase `/users/<uid>`):
- Name · Email (username derived from email prefix) · Area · Trees · Points · Badge

**River reports section:**
- Reads all `/incidents`, filters by `reporterUid` client-side
- Each card shows: status (Active 🔴 / Resolved ✅) · timestamp · description · GPS coordinates
- Active reports have a **live countdown timer** (updates every second)
- Active reports have two action buttons:
  - **🔔 Remind** — sends another SMS to NGOs with a reminder message
  - **✅ Done** — marks the report resolved in Firebase, updates the card instantly

**Other buttons:**
- **Language** — cycles English → Marathi → Hindi → English (see §7)
- **View Leaderboard** — opens `LeaderboardActivity`
- **Log Out** — shows confirmation dialog, signs out from Firebase, clears `loggedInUser` from SharedPreferences, goes to `LoginActivity`

---

### 5.12 EcoBot ChatBot

**File:** `ChatBotActivity.java` · **Layout:** `activity_chatbot.xml`

An AI-powered chatbot that gives personalised environmental advice.

**Mode 1 — Gemini AI (when API key is set):**
- Calls Google Gemini 1.5 Flash via HTTPS POST
- Sends a system context with the user's real data (name, area, trees, points, today's CO₂)
- Max 400 output tokens, temperature 0.7
- Responses are concise, emoji-rich, India-specific

**Mode 2 — Offline fallback (no API key):**
Keyword-based engine covers: stats · river cleaning · CO₂ reduction · trees · electricity · transport · general

**Quick chips (tap to send):**
Reduce CO₂ · River Cleaning · My Stats · Plant Trees · Save Electricity · Eco Transport · Waste Tips · Water Usage

**User data injected into context:**
- Name and area (from SharedPreferences / Firebase)
- Trees planted + eco points
- Today's CO₂ footprint (from SharedPreferences)

**UI:** User messages appear right-aligned (green pill). Bot replies appear left-aligned (cream pill). Typing indicator shown while waiting.

---

## 6. Notifications & Alerts

All alerts are sent automatically — no user interaction required beyond the triggering action.

### SMS Alerts

Sent via `SmsManager` (auto) or SMS app (fallback if permission denied).

| Trigger | Recipients | Content |
|---|---|---|
| Waste scan | Vasundhara NGO · Green Nashik NGO | Waste type, GPS coords, map link |
| River report submitted | NMC Nashik (0253-2575631) · Vasundhara NGO · Green Nashik NGO | Reporter name, description, GPS, map link |
| River report reminder | Same as above | Same + "This issue has NOT been resolved" |
| Tree planted | Vasundhara NGO · Green Nashik NGO | Planter name, total trees, GPS, map link |

### Emails

Sent via Gmail SMTP (TLS, port 587) on background thread — fully silent.

| Trigger | Recipient | Content |
|---|---|---|
| Tree logged | User's registered email | Appreciation email + PDF certificate attachment |
| CO₂ calculated | User's registered email | Daily CO₂ breakdown report with tips |

### PDF Certificate

Generated on-device using `Android PdfDocument` when a tree is logged:
- A4 landscape layout
- Contains: certificate number, date, recipient name, tree count, CO₂ offset, badge, three signature lines, QR code (ZXing)
- Attached to the appreciation email and then deleted from cache

---

## 7. Localisation (Multi-language)

**File:** `LocaleHelper.java`  
**Supported languages:** English (en) · Marathi (mr) · Hindi (hi)

**String resource folders:**
- `values/strings.xml` — English (default)
- `values-mr/strings.xml` — Marathi
- `values-hi/strings.xml` — Hindi

**Toggle cycle:** English → Marathi → Hindi → English

When language is switched from Profile:
1. `LocaleHelper.setLocale()` saves the locale code to SharedPreferences and updates the configuration
2. The app restarts `MainActivity` with `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK`
3. `BaseActivity.attachBaseContext()` applies the saved locale on every screen load

---

## 8. Emission Factors Used

All factors are India-specific, based on IPCC guidelines and Central Electricity Authority (CEA) 2022 data.

| Activity | Factor | Source |
|---|---|---|
| Car travel | 0.192 kg CO₂ per km | IPCC |
| Electricity | 0.716 kg CO₂ per kWh | CEA 2022 (India grid) |
| Meat (beef/mutton) | 3.3 kg CO₂ per serving | IPCC |
| Water consumption | 0.000298 kg CO₂ per litre | IPCC |
| Waste (landfill) | 0.5 kg CO₂ per kg | IPCC |
| Shopping (new goods) | 6.0 kg CO₂ per item | lifecycle avg |
| Digital device use | 0.036 kg CO₂ per hour | IEA |
| Tree CO₂ absorption | 21.0 kg CO₂ per tree per year | IPCC standard |

---

## 9. Badge & Points System

### Badges (based on trees planted)

| Trees | Badge | Emoji |
|---|---|---|
| 0 | Eco Starter | 🌍 |
| 1–4 | Tree Planter | 🪴 |
| 5–9 | Eco Warrior | 🌱 |
| 10–19 | Green Champion | 🌿 |
| 20+ | Forest Guardian | 🌳 |

### Points

| Action | Points earned |
|---|---|
| Plant a tree | +50 points |

Points are stored in Firebase `/users/<uid>/points` and shown on Dashboard, Profile, and Leaderboard.

### Eco Score (Dashboard ring)

`min(trees × 10, 100)` — maxes out at 100 when 10+ trees are planted.

---

## 10. Map Pin Colour Reference

### River Monitor Map

| Pin | Colour | Meaning |
|---|---|---|
| 🟡 Yellow | `#F9C231` | Report is active and < 24 hours old |
| 🔴 Red | `#E05D44` | Report is active and ≥ 24 hours old (overdue) |
| ✅ Green | `#3DAB57` | Report marked as resolved |
| 🗑 Default | Default OSMDroid | System hotspot markers (waste/discharge points) |

### Territory (AQI) Map

| Circle colour | AQI range | Level |
|---|---|---|
| 🟢 Green | 0–50 | Good |
| 🟡 Yellow | 51–100 | Moderate |
| 🟠 Orange | 101–150 | Unhealthy for Sensitive |
| 🔴 Red | 151–200 | Unhealthy |
| 🟣 Purple | 201–300 | Very Unhealthy |
| ⚫ Dark Red | 301–500 | Hazardous |

---

## 11. Key Data Flows (Sequence Summary)

### User submits a river pollution report

```
User taps "Report Pollution"
    → Validate: photo required
    → Build incident Map (description, lat, lon, reportedAt, reporter, status="active")
    → FirebaseManager.incidentsRef().push().setValue(incident)
        ├── OnSuccess:
        │   ├── Cache in SharedPreferences ("river_report_<key>")
        │   ├── Send SMS to NMC + 2 NGOs (background thread)
        │   ├── Show elapsed timer card, start timer
        │   ├── Add row to "My Reports" list
        │   ├── Drop immediate YELLOW pin on map (tempYellowPin)
        │   └── Clear form (reset photo, description)
        │
        └── Firebase real-time listener (loadReportMarkersFromFirebase) fires:
                ├── Removes tempYellowPin
                ├── Removes all previous report markers
                └── Re-draws all markers coloured by age/status
```

### User logs a tree

```
User takes photo → taps "Log Tree"
    → Read /users/<uid>/trees from Firebase
    → Increment trees (+1), points (+50)
    → Update /users/<uid> (trees, points)
    → Write /users/<uid>/treeLocations/<index> (lat, lon, timestamp)
    → Update SharedPreferences (trees, points, leaderboard data)
    → Send SMS to Vasundhara NGO + Green Nashik NGO
    → Send appreciation email + PDF certificate to user's email
    → refreshStats() (re-reads Firebase to update UI)
```

### User opens Territory map

```
TerritoryActivity.onCreate()
    → setupMap(): load CartoDB tiles, add NGO markers, set up tap listener
    → fetchAllHotspots(): 7 cities in parallel (ExecutorService)
        → For each city:
            fetchAndShowAqi(lat, lon, name, showDialog=false)
                → Open-Meteo API call (background thread)
                → Parse PM2.5, PM10, NO2, O3, CO, SO2
                → calcAqi(pm25) → AQI score
                → drawHotspotCircle() with colour-coded fill
                → Update map subtitle

User taps anywhere on map:
    → reverseGeocode(lat, lon) via Nominatim → place name
    → fetchAndShowAqi(lat, lon, placeName, showDialog=true)
        → Draw circle, update marker title
        → Show AQI popup dialog with full breakdown
```

---

*Documentation generated: August 2026*  
*App package: com.example.carboncalculator*  
*Developed for SNJB — Environmental Monitoring & Carbon Tracking Initiative*
