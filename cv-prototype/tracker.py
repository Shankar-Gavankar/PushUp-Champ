import cv2
import mediapipe as mp
import numpy as np
import time
import threading
import queue
from bot import PushupBot

# --- AUDIO WORKER SETUP ---
audio_queue = queue.Queue()

def audio_worker():
    import pythoncom
    import win32com.client
    pythoncom.CoInitialize()
    speaker = win32com.client.Dispatch("SAPI.SpVoice")
    
    while True:
        text = audio_queue.get()
        if text is None: break
        try:
            speaker.Speak(text)
        except: pass

threading.Thread(target=audio_worker, daemon=True).start()

# --- HELPER FUNCTION ---
def calculate_angle(a, b, c):
    a, b, c = np.array(a), np.array(b), np.array(c)
    radians = np.arctan2(c[1]-b[1], c[0]-b[0]) - np.arctan2(a[1]-b[1], a[0]-b[0])
    angle = np.abs(radians*180.0/np.pi)
    if angle > 180.0: angle = 360 - angle
    return angle

# --- MAIN GAME ENGINE ---
def start_game(mode="solo"):
    """
    mode options: "solo", "bot"
    """
    mp_pose = mp.solutions.pose
    pose = mp_pose.Pose(min_detection_confidence=0.5, min_tracking_confidence=0.5)
    mp_drawing = mp.solutions.drawing_utils
    
    landmark_style = mp_drawing.DrawingSpec(color=(0, 0, 255), thickness=4, circle_radius=6)
    connection_style = mp_drawing.DrawingSpec(color=(0, 255, 0), thickness=3, circle_radius=2)

    cap = cv2.VideoCapture(1)
    
    # Game State
    counter = 0 
    stage = None 
    round_duration = 30 
    start_time = time.time()
    game_over = False
    
    last_warning_time = 0
    warning_cooldown = 4.0
    
    # Mode-specific setup
    opponent = PushupBot() if mode == "bot" else None

    audio_queue.put(f"{mode} mode started.")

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
            landmarks = results.pose_landmarks.landmark
            nose_vis = landmarks[mp_pose.PoseLandmark.NOSE.value].visibility
            shoulder_vis = landmarks[mp_pose.PoseLandmark.LEFT_SHOULDER.value].visibility
            elbow_vis = landmarks[mp_pose.PoseLandmark.LEFT_ELBOW.value].visibility

            if nose_vis < 0.7 or shoulder_vis < 0.7 or elbow_vis < 0.7:
                out_of_frame = True
                
            mp_drawing.draw_landmarks(frame, results.pose_landmarks, mp_pose.POSE_CONNECTIONS, landmark_style, connection_style)

            # Player Logic
            if not game_over and not out_of_frame:
                shoulder = [landmarks[mp_pose.PoseLandmark.LEFT_SHOULDER.value].x, landmarks[mp_pose.PoseLandmark.LEFT_SHOULDER.value].y]
                elbow = [landmarks[mp_pose.PoseLandmark.LEFT_ELBOW.value].x, landmarks[mp_pose.PoseLandmark.LEFT_ELBOW.value].y]
                wrist = [landmarks[mp_pose.PoseLandmark.LEFT_WRIST.value].x, landmarks[mp_pose.PoseLandmark.LEFT_WRIST.value].y]
                
                angle = calculate_angle(shoulder, elbow, wrist)

                # --- UI IMPROVEMENT: DEPTH TRACKER BAR ---
                # 1. Map the angle (90 down to 160 up) to a percentage (100% to 0%)
                per = np.interp(angle, (90, 160), (100, 0))
                
                # 2. Define the bar's position on the right side of the screen
                bar_x = frame.shape[1] - 70
                bar_y = int(frame.shape[0] * 0.2) # Starts 20% down the screen
                bar_h = int(frame.shape[0] * 0.6) # Takes up 60% of screen height
                bar_w = 25
                
                # 3. Interpolate the Y-coordinate for the filled portion
                # When angle is 90 (deep), fill_y is at the top (bar_y). 
                # When angle is 160 (straight), fill_y is at the bottom (bar_y + bar_h).
                fill_y = int(np.interp(angle, (90, 160), (bar_y, bar_y + bar_h)))
                
                # 4. Draw the background outline (White)
                cv2.rectangle(frame, (bar_x, bar_y), (bar_x + bar_w, bar_y + bar_h), (255, 255, 255), 3)
                
                # 5. Draw the filled progress (Purple/Pinkish color to match your reference)
                cv2.rectangle(frame, (bar_x, fill_y), (bar_x + bar_w, bar_y + bar_h), (255, 100, 150), -1)
                
                # 6. Show the percentage text above the bar
                cv2.putText(frame, f'{int(per)}%', (bar_x - 15, bar_y - 15), cv2.FONT_HERSHEY_SIMPLEX, 0.6, (255, 255, 255), 2)
                # -----------------------------------------
                
                if angle > 160: stage = "up"
                if angle < 90 and stage == 'up':
                    stage = "down"
                    counter += 1
                    audio_queue.put(str(counter))
        
        # Bot Logic
        if mode == "bot" and not game_over:
            opponent.update(time.time())

        # UI: Distance Warning
        if out_of_frame and not game_over:
            cv2.putText(frame, "PLEASE STEP BACK", (150, 240), cv2.FONT_HERSHEY_SIMPLEX, 1.2, (0, 0, 255), 3, cv2.LINE_AA)
            if time.time() - last_warning_time > warning_cooldown:
                audio_queue.put("Please step back.")
                last_warning_time = time.time()

        # UI: Scores & Timer
        if mode == "bot":
            # 1. Draw Scores (Player on Left, Bot on Right to match the bar)
            cv2.putText(frame, f'YOU: {counter}', (50, 60), cv2.FONT_HERSHEY_SIMPLEX, 1.2, (255, 150, 50), 3, cv2.LINE_AA) 
            cv2.putText(frame, f'BOT: {opponent.counter}', (frame.shape[1] - 200, 60), cv2.FONT_HERSHEY_SIMPLEX, 1.2, (100, 50, 255), 3, cv2.LINE_AA)
            
            # 2. Setup Tug-of-War Progress Bar dimensions
            bar_width = int(frame.shape[1] * 0.5) # Bar takes up 50% of screen width
            bar_height = 20
            start_x = int((frame.shape[1] - bar_width) / 2)
            start_y = 80
            
            # 3. Calculate Ratio (Adding 1 to both sides keeps it 50/50 when the score is 0-0)
            ratio = (counter + 1) / (counter + opponent.counter + 2)
            player_bar_width = int(bar_width * ratio)
            
            # 4. Draw Player Side (Blue-ish BGR)
            cv2.rectangle(frame, (start_x, start_y), (start_x + player_bar_width, start_y + bar_height), (255, 150, 50), -1)
            
            # 5. Draw Bot Side (Red/Pink-ish BGR)
            cv2.rectangle(frame, (start_x + player_bar_width, start_y), (start_x + bar_width, start_y + bar_height), (100, 50, 255), -1)
            
            # 6. Draw Separator Line and Outline
            cv2.line(frame, (start_x + player_bar_width, start_y), (start_x + player_bar_width, start_y + bar_height), (255, 255, 255), 3)
            cv2.rectangle(frame, (start_x, start_y), (start_x + bar_width, start_y + bar_height), (255, 255, 255), 2)
        else:
            cv2.putText(frame, f'PUSHUPS: {counter}', (10, 50), cv2.FONT_HERSHEY_SIMPLEX, 1.2, (0, 255, 0), 3, cv2.LINE_AA)
            
        timer_color = (0, 0, 255) if time_left <= 10 else (255, 255, 255)
        cv2.putText(frame, f'TIME: {time_left}s', (450, 50), cv2.FONT_HERSHEY_SIMPLEX, 1, timer_color, 2, cv2.LINE_AA)
        
        # UI: Game Over
        if game_over:
            cv2.putText(frame, 'ROUND OVER!', (150, 200), cv2.FONT_HERSHEY_SIMPLEX, 1.5, (0, 0, 255), 4, cv2.LINE_AA)
            if mode == "bot":
                if counter > opponent.counter:
                    cv2.putText(frame, f'YOU WIN! {counter}-{opponent.counter}', (100, 270), cv2.FONT_HERSHEY_SIMPLEX, 1.2, (0, 255, 0), 3)
                elif opponent.counter > counter:
                    cv2.putText(frame, f'BOT WINS! {opponent.counter}-{counter}', (100, 270), cv2.FONT_HERSHEY_SIMPLEX, 1.2, (0, 0, 255), 3)
                else:
                    cv2.putText(frame, f'DRAW! {counter}-{opponent.counter}', (100, 270), cv2.FONT_HERSHEY_SIMPLEX, 1.2, (0, 255, 255), 3)
            else:
                cv2.putText(frame, f'FINAL SCORE: {counter}', (150, 270), cv2.FONT_HERSHEY_SIMPLEX, 1.2, (0, 255, 0), 3, cv2.LINE_AA)
        
        cv2.imshow('Pushup Champ', frame)
        if cv2.waitKey(10) & 0xFF == ord('q'): break

    cap.release()
    cv2.destroyAllWindows()

# --- ENTRY POINT ---
if __name__ == "__main__":
    # Change "bot" to "solo" to test the normal mode!
    start_game(mode="bot")