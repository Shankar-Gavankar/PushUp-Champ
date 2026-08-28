# 🏋️ PushUp Champ — Real-Time AI Workout & Battle Platform

![Android](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge\&logo=android\&logoColor=white)
![Python](https://img.shields.io/badge/Prototype-Python_3.10+-3776AB?style=for-the-badge\&logo=python\&logoColor=white)
![Kotlin](https://img.shields.io/badge/Language-Kotlin-7F52FF?style=for-the-badge\&logo=kotlin\&logoColor=white)
![Firebase](https://img.shields.io/badge/Backend-Firebase-FFCA28?style=for-the-badge\&logo=firebase\&logoColor=black)
![MediaPipe](https://img.shields.io/badge/ML-MediaPipe_Tasks-0097A7?style=for-the-badge\&logo=google\&logoColor=white)

**PushUp Champ** is an AI-powered fitness tracking application that transforms physical pushups into an interactive, gamified competition.

Originally architected as a mathematical computer vision prototype in Python, the project has evolved into a production-ready, full-stack native Android application featuring on-device pose estimation, a boss-battle-style combat HUD, Firebase authentication, cloud-synced workout statistics, and a daily global leaderboard.

---

## 📂 Repository Architecture

This project is organized as a monorepo containing both the desktop mathematical prototype and the production Android codebase:

```text
PushUp-Champ/
├── python-prototype/          # Desktop OpenCV + MediaPipe math & logic prototype
│   ├── tracker.py             # Angle calculation and state-machine logic
│   ├── bot.py                 # Offline AI bot opponent with fatigue simulation
│   └── requirements.txt       # Python dependencies
├── android-app/               # Native Android application (Kotlin + Jetpack Compose)
│   ├── app/
│   │   ├── src/main/java/com/pushupchamp/app/
│   │   │   ├── auth/          # Firebase Auth & Google Sign-In integration
│   │   │   ├── data/          # Firestore repositories & Bot state machine
│   │   │   ├── leaderboard/   # RecyclerView & Firestore collection-group queries
│   │   │   ├── ui/            # Jetpack Compose boss-battle HUD & CameraX preview canvas
│   │   │   └── vision/        # MediaPipe Tasks PoseLandmarker & Angle Math
│   │   └── src/main/assets/   # Pose Landmarker .task model storage
│   └── build.gradle.kts       # App-level dependencies & build rules
└── README.md
```

## ⚡ Technical Evolution: Python vs. Android Port

| **Feature**       | **Python Prototype (`python-prototype/`)** | **Android Native (`android-app/`)**                           |
| ----------------- | ------------------------------------------ | ------------------------------------------------------------- |
| **Camera Feed**   | `cv2.VideoCapture(0)` loop                 | Android **CameraX** `ImageAnalysis` (Front Camera)            |
| **ML Engine**     | Legacy `mediapipe.solutions.pose`          | **MediaPipe Tasks Vision** (`PoseLandmarker` Live Stream)     |
| **Angle Math**    | NumPy `arctan2` 2D vector math             | Native Kotlin vector calculations in `AngleMath.kt`           |
| **HUD / Visuals** | Desktop `cv2.putText` canvas               | Hardware-accelerated **Jetpack Compose** boss-battle HUD      |
| **TTS Audio**     | Windows SAPI5 COM / Thread Queue           | Native Android `TextToSpeech` engine                          |
| **Cloud & Auth**  | Local console output only                  | **Firebase Auth** (Google Sign-In) + **Cloud Firestore**      |
| **Rankings**      | Session-only score                         | Real-time global daily leaderboard (Collection Group queries) |

## 🚀 Key Features

* **On-Device Computer Vision:** Real-time joint detection using Google's MediaPipe Pose Landmarker without sending video data off-device.
* **Biomechanical Rep Validation:** Strict elbow flexion tracking — approximately `160°` top lockout to `≤90°` bottom depth — to enforce proper pushup form.
* **Dynamic Distance Guard:** Automated landmark visibility checks trigger real-time audio and visual warnings such as *"Please step back"* when the user is out of frame.
* **5-Second Ready-Up Countdown:** A "GET READY" countdown gives the user time to get into position before each 30-second round starts — reps can't be counted until it hits zero.
* **Boss-Battle HUD:** A versus-screen-style interface — YOU vs. BOT health bars face off across a circular round timer, an expanding shockwave ring punches out of the rep counter on every completed rep (with a bigger gold flash every 10th rep), and a fighting-game-style combo counter lights up on fast consecutive reps.
* **Offline AI Bot Duel:** Battle against an AI opponent featuring dynamic fatigue-curve scaling and natural reaction jitter.
* **Seamless Authentication:** Single-tap Google Sign-In using Android Credential Manager and Firebase Authentication.
* **Global Daily Leaderboard:** Cloud-synced daily workout statistics powered by Firestore collection-group queries.

## 🛠️ Android Setup & Installation

### 1. Prerequisites

* **Android Studio** Ladybug or newer
* **JDK 17** set as the project's Gradle JDK (Settings → Build, Execution, Deployment → Build Tools → Gradle). Newer bundled runtimes (JDK 21/25) can cause obscure `lintVitalAnalyzeRelease` failures with this project's Android Gradle Plugin version — stick to 17.
* Physical Android device running **Android 7.0 (API 24)** or higher
* A physical device is recommended because emulators may not reliably support real-time pose tracking.

### 2. Pose Landmarker Model

MediaPipe Tasks requires a pre-trained `.task` model bundle.

1. Download `pose_landmarker_full.task` or `pose_landmarker_lite.task` from the [Google AI Edge Model Hub](https://ai.google.dev/edge/mediapipe/solutions/vision/pose_landmarker#models).
2. Place the model in:

```text
android-app/app/src/main/assets/pose_landmarker_full.task
```

### 3. Firebase Configuration

1. Create a project in the [Firebase Console](https://console.firebase.google.com/).
2. Add an Android application with the package name:

```text
com.pushupchamp.app
```

3. Generate your local **debug** SHA-1 fingerprint:

```bash
./gradlew signingReport
```

(If `gradlew` can't find Java, run it via Android Studio's Gradle panel — `app → Tasks → android → signingReport` — instead, or use `keytool -list -v -keystore %USERPROFILE%\.android\debug.keystore -alias androiddebugkey -storepass android -keypass android` directly.)

4. Add the SHA-1 fingerprint to your Firebase project settings.
5. Enable **Authentication → Sign-in method → Google**.
6. Enable **Cloud Firestore**.
7. Configure Firestore security rules:

```javascript
rules_version = '2';

service cloud.firestore {
  match /databases/{database}/documents {

    match /users/{uid} {
      allow read: if true;
      allow write: if request.auth != null
                    && request.auth.uid == uid;

      match /dailyStats/{date} {
        allow read: if true;
        allow write: if request.auth != null
                      && request.auth.uid == uid;
      }
    }
  }
}
```

8. Download the generated `google-services.json` file and place it at:

```text
android-app/app/google-services.json
```

### 4. Release Signing (required for distributed builds)

Google Sign-In is validated per signing certificate — a **debug build and a release build have different SHA-1 fingerprints**, even from the same source code. Skipping this step is the #1 cause of "sign-in does nothing" on a release APK that worked fine in debug.

1. In Android Studio: **Build → Generate Signed Bundle / APK → APK**, then **Create new...** to generate a release keystore (`.jks`). Store it **outside the repo** and back it up somewhere durable — losing it means you can never update the app under the same identity again.
2. Get the release variant's SHA-1: `./gradlew signingReport` → look for the `Variant: release` block, **or** run `keytool -list -v -keystore path\to\your-release.jks -alias your_alias`.
3. Add that SHA-1 as an **additional** fingerprint in Firebase (don't remove the debug one — both should be registered).
4. Re-download `google-services.json` (it now covers both fingerprints) and replace the copy in `android-app/app/`.
5. Rebuild the signed APK.

> **Distributing the APK:** always share the signed **release** APK, not a debug build — debug builds are signed with an untrusted auto-generated key and are far more likely to be flagged by Google Play Protect on install.

## 🐍 Running the Python Prototype

To test the standalone desktop computer-vision and mathematical engine:

```bash
cd python-prototype
pip install -r requirements.txt
python tracker.py
```

## 📦 Releases

Compiled, signed APK binaries for physical testing are available under the [**Releases**](https://github.com/Shankar-Gavankar/PushUp-Champ/releases) tab.

**Current Stable Version:** `v1.2.0`
Boss-Battle HUD Redesign, Ready-Up Countdown & Signed Release Build

## 🗺️ Roadmap

* [x] Python CV Mathematical Prototype
* [x] Native Android Port with CameraX & MediaPipe Tasks
* [x] Google Sign-In & Firestore User Document Persistence
* [x] Global Daily Leaderboard Subcollection Queries
* [x] Boss-Battle HUD Redesign (versus bars, shockwave rep effect, combo counter)
* [x] 5-Second Ready-Up Countdown
* [x] Signed Release Build Pipeline
* [ ] Real-time 1v1 Matchmaking & WebSocket Live Duels
* [ ] Sound FX and Customizable Avatar Profiles