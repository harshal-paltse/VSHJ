<div align="center">

<img src="app/src/main/res/drawable/ic_app_logo.xml" alt="App Logo" width="80" />

# 🌿 CO₂ Carbon Platform

### An AI-powered Android app for environmental monitoring, carbon tracking, and community-driven pollution reporting

[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Platform-Android-green.svg)](https://android.com)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-brightgreen.svg)](https://developer.android.com)
[![Target SDK](https://img.shields.io/badge/Target%20SDK-34%20(Android%2014)-brightgreen.svg)](https://developer.android.com)
[![Firebase](https://img.shields.io/badge/Backend-Firebase-orange.svg)](https://firebase.google.com)
[![Java](https://img.shields.io/badge/Language-Java%208-red.svg)](https://www.java.com)
[![Gradle](https://img.shields.io/badge/Build-Gradle%208.2.2-darkgreen.svg)](https://gradle.org)

*Built for SNJB — Environmental Monitoring & Carbon Tracking Initiative, Nashik, Maharashtra*

</div>

---

## 📖 Table of Contents

- [About the Project](#-about-the-project)
- [Key Features](#-key-features)
- [Screenshots](#-screenshots)
- [Tech Stack](#-tech-stack)
- [Architecture](#-architecture)
- [Firebase Database Structure](#-firebase-database-structure)
- [Screens Overview](#-screens-overview)
- [Emission Factors](#-emission-factors-used)
- [Badge & Points System](#-badge--points-system)
- [Permissions](#-permissions)
- [Getting Started](#-getting-started)
- [Project Structure](#-project-structure)
- [Contributing](#-contributing)
- [License](#-license)

---

## 🌍 About the Project

The **CO₂ Carbon Platform** is a full-featured Android application that empowers citizens — primarily in Nashik, Maharashtra — to actively participate in environmental protection. The app combines:

- **Personal carbon footprint tracking** with India-specific emission factors (IPCC AR6 / CEA 2022)
- **Live river pollution reporting** with GPS, photo evidence, and automatic SMS alerts to authorities (NMC) and local NGOs
- **Real-time Air Quality Index (AQI) mapping** using the Open-Meteo API
- **Tree planting logs** with PDF certificates and NGO notifications
- **AI-powered chatbot (EcoBot)** using Google Gemini 1.5 Flash
- **Community leaderboard** to rank users by environmental contributions
- **Multi-language support** — English, Hindi, and Marathi

---

## ✨ Key Features

### 🏠 Dashboard
- Personalized greeting (Morning / Afternoon / Evening)
- Live eco-score ring, streak counter, tree count, and points
- Weekly CO₂ summary chart with daily breakdown
- Rotating daily environmental tips
- Tree planting goal progress bar

### 📊 Carbon Footprint Tracker
- 7 interactive sliders for emission categories:

| Category | Range | Emission Factor |
|---|---|---|
| 🚗 Travel (car) | 0–200 km | 0.192 kg CO₂/km |
| ⚡ Electricity | 0–100 kWh | 0.716 kg CO₂/kWh |
| 🥩 Meat consumption | 0–10 servings | 3.3 kg CO₂/serving |
| 💧 Water usage | 0–500 L | 0.000298 kg CO₂/L |
| 🗑️ Waste (landfill) | 0–20 kg | 0.5 kg CO₂/kg |
| 🛍️ Shopping | 0–10 items | 6.0 kg CO₂/item |
| 📱 Digital usage | 0–24 hours | 0.036 kg CO₂/hr |

- India-specific factors sourced from **IPCC AR6** and **CEA 2022**
- Real-time recalculation as sliders are moved
- Saves to Firebase, updates streak, emails daily report to user

### 🌳 Tree Log
- Camera photo capture required to log a tree
- GPS location recorded automatically
- Increments trees (+1) and eco points (+50)
- Auto-sends SMS to Vasundhara NGO and Green Nashik NGO
- Generates **PDF tree-planting certificate** with QR code and sends via email

### 🌊 River Monitor
- Report pollution with photo + GPS + description
- Reports pushed to Firebase `/incidents`
- Map shows colour-coded pins:
  - 🟡 **Yellow** — Active, < 24 hours old
  - 🔴 **Red** — Active, overdue (≥ 24 hours)
  - ✅ **Green** — Resolved
- Live elapsed timer with urgency colour-coding (green → orange → red)
- Auto-SMS to **NMC Nashik**, **Vasundhara NGO**, **Green Nashik NGO**
- "Mark as Resolved" updates Firebase and local cache instantly

### 🗺️ Territory — AQI Map
- OSMDroid-powered interactive map
- Tap any location → reverse geocode → fetch live AQI from **Open-Meteo API**
- Draws colour-coded circles by AQI level (Good → Hazardous)
- City search + GPS centre button + satellite / street tile toggle
- 7 Indian city hotspots pre-loaded on startup (Nashik, Pune, Mumbai, etc.)

### 📷 Waste Scanner
- Camera or gallery photo intake
- Simulates waste-type detection (plastic, organic, e-waste, metal, cardboard)
- Day-by-day countdown showing escalating pollution consequences
- SMS alert to NGOs triggered automatically

### 🤖 EcoBot Chatbot
- **Mode 1:** Google Gemini 1.5 Flash (when API key configured)
- **Mode 2:** Offline keyword-based engine (always available)
- Context-aware: uses user's name, area, trees, CO₂, and points
- Quick-tap chips: Reduce CO₂, River Cleaning, My Stats, Plant Trees, and more

### 🏆 Leaderboard
- Ranks all users in a selected area by trees planted
- 🥇🥈🥉 medals for top 3, numbered positions after
- Highlights the current user's row

### 👥 NGOs Directory
- 3 tabs: Local NGOs · Eco Leagues · Support
- Tap **Message** to open pre-filled SMS, **Call** to open dialer

### 👤 Profile
- Full river report history with live timers
- **Remind** button resends SMS alert to authorities
- Language switcher (EN → MR → HI) — applies globally without restart
- Logout with confirmation dialog

---

## 📸 Screenshots

> _Add screenshots to the `/screenshots` folder and update the paths below_

| Dashboard | CO₂ Tracker | River Monitor |
|:---:|:---:|:---:|
| ![Dashboard](screenshots/dashboard.png) | ![Tracker](screenshots/tracker.png) | ![River](screenshots/river.png) |

| AQI Map | Tree Log | Leaderboard |
|:---:|:---:|:---:|
| ![Map](screenshots/map.png) | ![Trees](screenshots/trees.png) | ![Leaderboard](screenshots/leaderboard.png) |

---

## 🛠️ Tech Stack

| Category | Library / Tool | Version |
|---|---|---|
| Language | Java | 8 |
| Build | Android Gradle Plugin | 8.2.2 |
| UI | Material Design | 1.9.0 |
| UI | AndroidX AppCompat | 1.6.1 |
| UI | AndroidX CardView | 1.0.0 |
| Maps | OSMDroid (OpenStreetMap) | 6.1.18 |
| QR Codes | ZXing Core | 3.5.3 |
| Email | JavaMail (android-mail) | 1.6.7 |
| Auth | Firebase Authentication | BoM 34.0.0 |
| Database | Firebase Realtime Database | BoM 34.0.0 |
| Analytics | Firebase Analytics | BoM 34.0.0 |
| Air Quality | Open-Meteo Air Quality API | Free, no key |
| Geocoding | Nominatim / OpenStreetMap | Free, no key |
| AI Chatbot | Google Gemini 1.5 Flash | Requires API key |
| Storage | SharedPreferences | Built-in |
| SMS | Android SmsManager | Built-in |
| PDF | Android PdfDocument | Built-in |
| Localisation | LocaleHelper (custom) | — |

---

## 🏗️ Architecture

```
┌──────────────────────────────────────────────────────────┐
│                    CO₂ Carbon Platform                    │
├──────────────────────┬───────────────────────────────────┤
│    Presentation      │           Data Layer               │
│    (Activities)      │                                   │
│                      │  ┌─────────────────────────────┐  │
│  BaseActivity ◄──────┼──┤    FirebaseManager          │  │
│  └─ All Screens      │  │    (Auth + Realtime DB)      │  │
│                      │  └─────────────────────────────┘  │
│  Custom Views:       │                                   │
│  • EcoScoreView      │  ┌─────────────────────────────┐  │
│  • WeeklyChartView   │  │    SharedPreferences        │  │
│  • ViewfinderView    │  │    (Local cache)             │  │
│                      │  └─────────────────────────────┘  │
├──────────────────────┼───────────────────────────────────┤
│    Helpers           │         External APIs              │
│                      │                                   │
│  • LocaleHelper      │  • Open-Meteo Air Quality API     │
│  • PollutionAlert    │  • Nominatim Geocoding             │
│    Helper            │  • Google Gemini 1.5 Flash         │
│                      │  • Gmail SMTP (JavaMail)           │
└──────────────────────┴───────────────────────────────────┘
```

All activities extend `BaseActivity`, which applies the user's saved locale before layout inflation — ensuring the language switch works seamlessly across every screen.

---

## 🔥 Firebase Database Structure

```
root/
├── users/
│   └── <uid>/
│       ├── name            (String)
│       ├── username        (String)
│       ├── email           (String)
│       ├── area            (String)   — city/region
│       ├── accountType     (String)   — "individual"
│       ├── annualEmissions (Double)   — cumulative CO₂ in tons
│       ├── trees           (Integer)
│       ├── points          (Integer)
│       ├── streak          (Integer)  — consecutive days tracked
│       └── treeLocations/
│           └── <index>/
│               ├── lat, lon  (Double)
│               └── timestamp (Long)
│
├── co2_logs/
│   └── <uid>/
│       └── <pushId>/
│           ├── date          (String)  — "yyyy-MM-dd"
│           ├── emissionsTons (Double)
│           ├── travelKg, electricityKg, meatKg,
│           │   waterKg, wasteKg, shoppingKg, digitalKg
│           └── timestamp
│
└── incidents/
    └── <pushId>/
        ├── description   (String)
        ├── latitude      (Double)
        ├── longitude     (Double)
        ├── photoFileName (String)
        ├── reporter      (String)
        ├── reporterUid   (String)
        ├── status        (String)  — "active" | "resolved"
        ├── reportedAt    (Long)
        └── displayTime   (String)
```

---

## 📱 Screens Overview

| Screen | File | Description |
|---|---|---|
| Login | `LoginActivity.java` | Email + password login via Firebase Auth |
| Register | `RegisterActivity.java` | Create account with area selection |
| Dashboard | `MainActivity.java` | Home screen — eco score, stats, tips, nav hub |
| CO₂ Tracker | `TrackActivity.java` | 7-category daily footprint calculator |
| Waste Scanner | `ScanActivity.java` | Simulated waste detection + NGO alert |
| Tree Log | `TreeLogActivity.java` | Log trees with GPS + certificate via email |
| AQI Map | `TerritoryActivity.java` | Live air quality map with tap-to-query |
| River Monitor | `RiverMonitorActivity.java` | Report & track river pollution |
| NGOs | `NGOsActivity.java` | Directory of local environmental NGOs |
| Leaderboard | `LeaderboardActivity.java` | Area-based rankings by trees planted |
| Profile | `ProfileActivity.java` | User stats + report history + language |
| EcoBot | `ChatBotActivity.java` | AI chatbot for environmental guidance |

---

## 📐 Emission Factors Used

All factors are India-specific, sourced from IPCC AR6 and Central Electricity Authority (CEA) 2022 data.

| Activity | Factor | Source |
|---|---|---|
| Car travel | 0.192 kg CO₂/km | IPCC AR6 |
| Electricity | 0.716 kg CO₂/kWh | CEA India 2022 |
| Meat (avg serving) | 3.3 kg CO₂e/serving | IPCC AR6 |
| Water consumption | 0.000298 kg CO₂/litre | IPCC |
| Waste (landfill) | 0.5 kg CO₂/kg | IPCC |
| Shopping (new goods) | 6.0 kg CO₂/item | Lifecycle avg |
| Digital device use | 0.036 kg CO₂/hour | IEA |
| Tree CO₂ absorption | 21.0 kg CO₂/tree/year | IPCC standard |

---

## 🏅 Badge & Points System

### Badges (earned by trees planted)

| Trees | Badge | Emoji |
|---|---|---|
| 0 | Eco Starter | 🌍 |
| 1–4 | Tree Planter | 🪴 |
| 5–9 | Eco Warrior | 🌱 |
| 10–19 | Green Champion | 🌿 |
| 20+ | Forest Guardian | 🌳 |

### Points

| Action | Points Earned |
|---|---|
| Plant a tree | +50 points |

**Eco Score** = `min(trees × 10, 100)` — displayed as a circular ring gauge on the dashboard.

---

## 🔒 Permissions

| Permission | Purpose |
|---|---|
| `ACCESS_FINE_LOCATION` | GPS for river reports and AQI map |
| `CAMERA` | Capture river pollution / tree log photos |
| `SEND_SMS` | Send pollution alerts to NMC & NGOs |
| `READ_EXTERNAL_STORAGE` | Gallery photo upload |
| `INTERNET` | Maps, APIs, Firebase, email |
| `ACCESS_NETWORK_STATE` | Check connectivity before API calls |

---

## 🚀 Getting Started

### Prerequisites

- **Android Studio** (Hedgehog or newer recommended)
- **JDK 8+**
- A Firebase project with Authentication and Realtime Database enabled
- *(Optional)* A Google Gemini API key for the AI chatbot

### Setup

1. **Clone the repository**
   ```bash
   git clone https://github.com/harshal-paltse/VSHJ.git
   cd VSHJ
   ```

2. **Open in Android Studio**
   - File → Open → select the cloned folder
   - Let Gradle sync all dependencies automatically

3. **Configure Firebase**
   - Go to [Firebase Console](https://console.firebase.google.com)
   - Create a project and add an Android app with package `com.example.carboncalculator`
   - Download `google-services.json` and place it at `app/google-services.json`
   - Enable **Email/Password Authentication** and **Realtime Database**

4. ***(Optional)* Configure Gemini AI**
   - Obtain a Gemini API key from [Google AI Studio](https://aistudio.google.com)
   - Add it to `ChatBotActivity.java` where the constant `GEMINI_API_KEY` is defined

5. **Run the app**
   - Connect a physical device or start an emulator (API 24+)
   - Click **Run ▶** in Android Studio
   - Grant location, camera, and SMS permissions on the device for full functionality

### Build from command line

```bash
# Debug APK
./gradlew assembleDebug

# Release APK
./gradlew assembleRelease
```

---

## 📁 Project Structure

```
Co2 Platform/
├── app/
│   ├── build.gradle                  ← App-level dependencies
│   ├── google-services.json          ← Firebase config (add your own)
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/carboncalculator/
│       │   ├── App.java                    ← Application class
│       │   ├── BaseActivity.java           ← Shared base (locale, nav)
│       │   ├── MainActivity.java           ← Dashboard
│       │   ├── LoginActivity.java          ← Auth
│       │   ├── RegisterActivity.java       ← Auth
│       │   ├── TrackActivity.java          ← CO₂ calculator
│       │   ├── ScanActivity.java           ← Waste scanner
│       │   ├── TreeLogActivity.java        ← Tree planting log
│       │   ├── TerritoryActivity.java      ← AQI map
│       │   ├── RiverMonitorActivity.java   ← Pollution reporting
│       │   ├── NGOsActivity.java           ← NGO directory
│       │   ├── LeaderboardActivity.java    ← Rankings
│       │   ├── ProfileActivity.java        ← User profile
│       │   ├── ChatBotActivity.java        ← EcoBot AI chatbot
│       │   ├── FirebaseManager.java        ← Firebase singleton helper
│       │   ├── PollutionAlertHelper.java   ← SMS + email + PDF alerts
│       │   ├── LocaleHelper.java           ← Multi-language support
│       │   ├── EcoScoreView.java           ← Custom circular score gauge
│       │   ├── WeeklyChartView.java        ← Custom weekly bar chart
│       │   └── ViewfinderView.java         ← Camera viewfinder overlay
│       └── res/
│           ├── layout/                     ← XML layouts for all screens
│           ├── drawable/                   ← Shape drawables, icons
│           ├── values/                     ← Colors, strings (English), themes
│           ├── values-hi/                  ← Hindi translations
│           ├── values-mr/                  ← Marathi translations
│           └── xml/                        ← file_paths.xml (FileProvider)
├── build.gradle                      ← Root Gradle config
├── settings.gradle                   ← Project name (SNJB), module include
├── gradle.properties
├── LICENSE                           ← Apache 2.0
└── README.md
```

---

## 🤝 Contributing

Contributions are welcome. To contribute:

1. Fork the repository
2. Create a feature branch
   ```bash
   git checkout -b feature/your-feature-name
   ```
3. Commit your changes
   ```bash
   git commit -m "feat: add your feature description"
   ```
4. Push to your fork
   ```bash
   git push origin feature/your-feature-name
   ```
5. Open a Pull Request against `main`

Please follow standard Android coding conventions and ensure Gradle builds successfully before submitting.

---

## 📄 License

```
Copyright 2026 Harshal Paltse

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or
implied. See the License for the specific language governing
permissions and limitations under the License.
```

---

## 👤 Author

**Harshal Paltse**  
SNJB — Environmental Monitoring & Carbon Tracking Initiative  
📍 Nashik, Maharashtra, India  
🔗 [GitHub Profile](https://github.com/harshal-paltse)

---

<div align="center">

*Made with 🌱 for a greener India*

</div>
