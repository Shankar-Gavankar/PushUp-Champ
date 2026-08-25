# PushUp Champ - AI Computer Vision Tracker 🏋️‍♂️🤖

An AI-powered fitness application that uses real-time computer vision and pose estimation to track, count, and validate pushup form. Built with a focus on low-latency processing and interactive UX, this project serves as the prototype for a real-time 1v1 multiplayer fitness app.

## 🎥 Form Tutorial & Demo
*For the AI to accurately track joint angles, please position your camera like below tutorial.*

![Pushup Form Tutorial](tutorial.gif) 

## ✨ Features
*   **Real-Time Pose Estimation:** Utilizes Google's MediaPipe to map 33 3D body landmarks at 30+ FPS.
*   **Algorithmic Form Validation:** Uses trigonometric angle calculations (`arctan2`) between the shoulder, elbow, and wrist to validate complete repetitions (Arms straight > 160°, depth < 90°).
*   **Multithreaded Native TTS Announcer:** Integrates Windows Native Audio (SAPI5 COM object) via a background thread and queue system to announce counts out loud without blocking the main camera thread.
*   **Gamified Time Trials:** Features a built-in 30-second countdown timer for rapid-fire rounds.
*   **Dynamic UX Warnings:** Constantly monitors landmark visibility confidence. If the user dips out of frame, the app pauses counting and renders a visual and audible "Step Back" warning with a built-in cooldown to prevent spam.

## 🛠️ Tech Stack
*   **Language:** Python 3.11
*   **Computer Vision:** OpenCV (`cv2`)
*   **Machine Learning:** MediaPipe Pose 
*   **Mathematics:** NumPy
*   **Audio / Concurrency:** `win32com.client` (SAPI5), `threading`, `queue`

## 🚀 How to Run Locally

### Prerequisites
*   Python 3.11 installed (Highly recommended for MediaPipe compatibility).
*   A working webcam.
*   Windows OS (for the native audio announcer).

### Installation
1. Clone the repository:
   ```bash
   git clone [https://github.com/shankargavankar/PushUp-Champ-AI.git](https://github.com/shankargavankar/PushUp-Champ-AI.git)
   cd PushUp-Champ-AI
   ```

2. Create and activate a virtual environment:
    ```bash
    python -m venv venv
    # Windows Activation:
    venv\Scripts\activate
    ```

3. Install dependencies:
    ```bash
    pip install mediapipe opencv-python numpy pywin32
    ```

4. Run the tracker:
    ```bash
    python tracker.py
    ```

### 🧠 Under the Hood (The Math)

The core logic relies on converting the normalized `(x, y)` coordinates provided by MediaPipe into a measurable angle.

*   **Coordinate Extraction:** The system extracts the spatial coordinates of the `LEFT_SHOULDER`, `LEFT_ELBOW`, and `LEFT_WRIST`.
*   **Angle Calculation:** It utilizes NumPy's `arctan2` function to calculate the precise angle of the elbow joint in 2D space.
*   **State Machine:** A state-machine tracks the user's movement:
    *   Enters the **"up"** stage when the angle reaches **160°**.
    *   Transitions to the **"down"** stage and triggers a **count +1** when the angle breaks **90°**.

---

### 🗺️ Roadmap (Future Scope)

- [x] **Offline Bot Mode:** Simulate an AI opponent on the screen with dynamic fatigue scaling.
- [ ] **1v1 Multiplayer:** Implement WebSockets for real-time matchmaking and competitive 30-second battles.
- [x] **Mobile Integration:** Port the computer vision logic into a cross-platform (Flutter/React Native) or native Android environment.

