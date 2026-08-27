# 🏋️ PushUp Champ — Real-Time AI Workout & Battle Platform

![Android](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge\&logo=android\&logoColor=white)
![Python](https://img.shields.io/badge/Prototype-Python_3.10+-3776AB?style=for-the-badge\&logo=python\&logoColor=white)
![Kotlin](https://img.shields.io/badge/Language-Kotlin-7F52FF?style=for-the-badge\&logo=kotlin\&logoColor=white)
![Firebase](https://img.shields.io/badge/Backend-Firebase-FFCA28?style=for-the-badge\&logo=firebase\&logoColor=black)
![MediaPipe](https://img.shields.io/badge/ML-MediaPipe_Tasks-0097A7?style=for-the-badge\&logo=google\&logoColor=white)

**PushUp Champ** is an AI-powered fitness tracking application that transforms physical pushups into an interactive, gamified competition.

Originally architected as a mathematical computer vision prototype in Python, the project has evolved into a production-ready, full-stack native Android application featuring on-device pose estimation, Firebase authentication, cloud-synced workout statistics, and a daily global leaderboard.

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
│   │   │   ├── ui/            # Jetpack Compose HUD & CameraX preview canvas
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
| **HUD / Visuals** | Desktop `cv2.putText` canvas               | Hardware-accelerated **Jetpack Compose** overlays             |
| **TTS Audio**     | Windows SAPI5 COM / Thread Queue           | Native Android `TextToSpeech` engine                          |
| **Cloud & Auth**  | Local console output only                  | **Firebase Auth** (Google Sign-In) + **Cloud Firestore**      |
| **Rankings**      | Session-only score                         | Real-time global daily leaderboard (Collection Group queries) |

## 🚀 Key Features

* **On-Device Computer Vision:** Real-time joint detection using Google's MediaPipe Pose Landmarker without sending video data off-device.
* **Biomechanical Rep Validation:** Strict elbow flexion tracking — approximately `160°` top lockout to `≤90°` bottom depth — to enforce proper pushup form.
* **Dynamic Distance Guard:** Automated landmark visibility checks trigger real-time audio and visual warnings such as *"Please step back"* when the user is out of frame.
* **Offline AI Bot Duel:** Battle against an AI opponent featuring dynamic fatigue-curve scaling and natural reaction jitter.
* **Seamless Authentication:** Single-tap Google Sign-In using Android Credential Manager and Firebase Authentication.
* **Global Daily Leaderboard:** Cloud-synced daily workout statistics powered by Firestore collection-group queries.

## 🛠️ Android Setup & Installation

### 1. Prerequisites

* **Android Studio** Ladybug or newer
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

3. Generate your local debug **SHA-1 fingerprint**:

```bash
./gradlew signingReport
```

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

## 🐍 Running the Python Prototype

To test the standalone desktop computer-vision and mathematical engine:

```bash
cd python-prototype
pip install -r requirements.txt
python tracker.py
```

## 📦 Releases

Compiled universal APK binaries for physical testing are available under the [**Releases**](https://github.com/Shankar-Gavankar/PushUp-Champ/releases) tab.

**Current Stable Version:** `v1.1.0`
Firebase Authentication + Cloud Firestore Leaderboard Integration

## 🗺️ Roadmap

* [x] Python CV Mathematical Prototype
* [x] Native Android Port with CameraX & MediaPipe Tasks
* [x] Google Sign-In & Firestore User Document Persistence
* [x] Global Daily Leaderboard Subcollection Queries
* [ ] Real-time 1v1 Matchmaking & WebSocket Live Duels
* [ ] Sound FX and Customizable Avatar Profiles
