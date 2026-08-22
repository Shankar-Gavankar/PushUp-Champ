import cv2

print("Trying to open camera 0...")
cap = cv2.VideoCapture(0)

if not cap.isOpened():
    print("FAILED: OpenCV cannot access camera 0.")
    print("Try changing cv2.VideoCapture(0) to cv2.VideoCapture(1)")
else:
    ret, frame = cap.read()
    if ret:
        print("SUCCESS: Camera is working and reading frames!")
        cv2.imshow("Test", frame)
        cv2.waitKey(3000) # Shows for 3 seconds then closes
    else:
        print("FAILED: Camera opened, but frame is empty.")

cap.release()
cv2.destroyAllWindows()