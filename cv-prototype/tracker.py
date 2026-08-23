import cv2
import mediapipe as mp
import numpy as np
import time
import pyttsx3
import threading
import queue

# --- AUDIO WORKER SETUP (Background Thread) ---
audio_queue = queue.Queue()

def audio_worker():
    import pythoncom
    import win32com.client
    
    # Initialize Windows COM for this specific thread
    pythoncom.CoInitialize()
    
    # Connect directly to the Windows Native TTS Engine
    speaker = win32com.client.Dispatch("SAPI.SpVoice")
    print("[SYSTEM] Native Windows Audio worker ready...")
    
    while True:
        text = audio_queue.get()
        if text is None: 
            break
        
        try:
            # Native speak command
            speaker.Speak(text)
        except Exception as e:
            print(f"[ERROR] Audio crashed: {e}")

# Start the audio background thread
threading.Thread(target=audio_worker, daemon=True).start()
# Play a startup sound
audio_queue.put("Tracker initialized. Ready.")

# --- HELPER FUNCTIONS ---
def calculate_angle(a, b, c):
    a = np.array(a)
    b = np.array(b)
    c = np.array(c)
    
    radians = np.arctan2(c[1]-b[1], c[0]-b[0]) - np.arctan2(a[1]-b[1], a[0]-b[0])
    angle = np.abs(radians*180.0/np.pi)
    
    if angle > 180.0:
        angle = 360 - angle
        
    return angle

# --- AI SETUP ---
mp_pose = mp.solutions.pose
pose = mp_pose.Pose(min_detection_confidence=0.5, min_tracking_confidence=0.5)
mp_drawing = mp.solutions.drawing_utils

landmark_style = mp_drawing.DrawingSpec(color=(0, 0, 255), thickness=4, circle_radius=6)
connection_style = mp_drawing.DrawingSpec(color=(0, 255, 0), thickness=3, circle_radius=2)

cap = cv2.VideoCapture(1) #Change to 0 if using built-in webcam, 1 for external webcam

# --- GAME VARIABLES ---
counter = 0 
stage = None 
round_duration = 30 
start_time = time.time()
game_over = False

# Cooldown timer to prevent audio spam
last_warning_time = 0  
warning_cooldown = 4.0  # Wait 4 seconds before saying "Step back" again

while cap.isOpened():
    ret, frame = cap.read()
    if not ret: break
    
    elapsed_time = time.time() - start_time
    time_left = max(0, int(round_duration - elapsed_time))
    
    if time_left == 0 and not game_over:
        game_over = True
        audio_queue.put(f"Time is up! You did {counter} pushups.")
    
    image_rgb = cv2.cvtColor(frame, cv2.COLOR_BGR2RGB)
    results = pose.process(image_rgb)
    out_of_frame = False
    
    if results.pose_landmarks:
        try:
            landmarks = results.pose_landmarks.landmark
            nose_vis = landmarks[mp_pose.PoseLandmark.NOSE.value].visibility
            shoulder_vis = landmarks[mp_pose.PoseLandmark.LEFT_SHOULDER.value].visibility
            elbow_vis = landmarks[mp_pose.PoseLandmark.LEFT_ELBOW.value].visibility

            # Check if user is out of frame
            if nose_vis < 0.7 or shoulder_vis < 0.7 or elbow_vis < 0.7:
                out_of_frame = True
            
            mp_drawing.draw_landmarks(frame, results.pose_landmarks, mp_pose.POSE_CONNECTIONS, landmark_style, connection_style)

            # Counting logic
            if not game_over and not out_of_frame:
                shoulder = [landmarks[mp_pose.PoseLandmark.LEFT_SHOULDER.value].x, landmarks[mp_pose.PoseLandmark.LEFT_SHOULDER.value].y]
                elbow = [landmarks[mp_pose.PoseLandmark.LEFT_ELBOW.value].x, landmarks[mp_pose.PoseLandmark.LEFT_ELBOW.value].y]
                wrist = [landmarks[mp_pose.PoseLandmark.LEFT_WRIST.value].x, landmarks[mp_pose.PoseLandmark.LEFT_WRIST.value].y]
                
                angle = calculate_angle(shoulder, elbow, wrist)
                
                if angle > 160: stage = "up"
                if angle < 90 and stage == 'up':
                    stage = "down"
                    counter += 1
                    # Say the number out loud!
                    audio_queue.put(str(counter))
                
        except: pass
        
    # --- RENDER WARNING AND TRIGGER AUDIO WARNING ---
    if out_of_frame and not game_over:
        text = "PLEASE STEP BACK"
        font = cv2.FONT_HERSHEY_SIMPLEX
        font_scale = 1.2
        text_size = cv2.getTextSize(text, font, font_scale, 3)[0]
        text_x = int((frame.shape[1] - text_size[0]) / 2)
        text_y = int((frame.shape[0] + text_size[1]) / 2)

        overlay = frame.copy()
        cv2.rectangle(overlay, (text_x - 10, text_y - text_size[1] - 10), (text_x + text_size[0] + 10, text_y + 10), (0, 0, 150), -1)
        cv2.addWeighted(overlay, 0.6, frame, 0.4, 0, frame)
        cv2.putText(frame, text, (text_x, text_y), font, font_scale, (255, 255, 255), 3, cv2.LINE_AA)
        
        # Audio spam prevention
        current_time = time.time()
        if current_time - last_warning_time > warning_cooldown:
            audio_queue.put("Please step back.")
            last_warning_time = current_time

    # UI Rendering
    cv2.putText(frame, f'PUSHUPS: {counter}', (10, 50), cv2.FONT_HERSHEY_SIMPLEX, 1, (0, 255, 0), 2, cv2.LINE_AA)
    timer_color = (0, 0, 255) if time_left <= 10 else (255, 255, 255)
    cv2.putText(frame, f'TIME: {time_left}s', (450, 50), cv2.FONT_HERSHEY_SIMPLEX, 1, timer_color, 2, cv2.LINE_AA)
    
    if game_over:
        cv2.putText(frame, 'ROUND OVER!', (150, 200), cv2.FONT_HERSHEY_SIMPLEX, 1.5, (0, 0, 255), 4, cv2.LINE_AA)
        cv2.putText(frame, f'FINAL SCORE: {counter}', (150, 270), cv2.FONT_HERSHEY_SIMPLEX, 1.2, (0, 255, 0), 3, cv2.LINE_AA)
    
    cv2.imshow('Pushup Champ - Audio Update', frame)
    if cv2.waitKey(10) & 0xFF == ord('q'): break

# Clean up
audio_queue.put(None) # Tell thread to stop
cap.release()
cv2.destroyAllWindows()