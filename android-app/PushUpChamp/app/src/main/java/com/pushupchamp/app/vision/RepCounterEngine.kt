package com.pushupchamp.app.vision

import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult

/** Snapshot handed to the UI/ViewModel every time a frame is processed. */
data class RepFrameResult(
    val angle: Double?,
    val count: Int,
    val repJustCompleted: Boolean,
    val stepBackWarning: Boolean,
    val landmarksForOverlay: List<NormalizedLandmark>?
)

/**
 * Port of the original Python state machine:
 *
 *   if angle > 160:
 *       stage = "up"
 *   if angle < 90 and stage == "up":
 *       stage = "down"
 *       counter += 1
 *
 * plus the "visibility confidence" dynamic UX warning: if the tracked
 * joints drop below a visibility threshold, counting pauses and a
 * "Step Back" warning is raised (with a cooldown so it doesn't spam).
 */
class RepCounterEngine(
    private val upAngleThreshold: Double = 160.0,
    private val downAngleThreshold: Double = 90.0,
    private val visibilityThreshold: Float = 0.6f,
    private val warningCooldownMs: Long = 2500L
) {
    var count: Int = 0
        private set

    private var stage: String = "up" // "up" | "down"
    private var lastWarningAtMs: Long = 0L
    private var useLeftArm = true

    fun reset() {
        count = 0
        stage = "up"
        lastWarningAtMs = 0L
    }

    fun processResult(result: PoseLandmarkerResult, nowMs: Long): RepFrameResult {
        val landmarksList = result.landmarks()
        if (landmarksList.isEmpty()) {
            return RepFrameResult(null, count, repJustCompleted = false, stepBackWarning = false, landmarksForOverlay = null)
        }
        val lm = landmarksList[0] // single-person tracking, same as the original single-webcam prototype

        val shoulderIdx = if (useLeftArm) PoseLandmarkerHelper.LEFT_SHOULDER else PoseLandmarkerHelper.RIGHT_SHOULDER
        val elbowIdx = if (useLeftArm) PoseLandmarkerHelper.LEFT_ELBOW else PoseLandmarkerHelper.RIGHT_ELBOW
        val wristIdx = if (useLeftArm) PoseLandmarkerHelper.LEFT_WRIST else PoseLandmarkerHelper.RIGHT_WRIST

        val shoulder = lm[shoulderIdx]
        val elbow = lm[elbowIdx]
        val wrist = lm[wristIdx]

        val visibility = minVisibility(shoulder, elbow, wrist)

        if (visibility < visibilityThreshold) {
            val showWarning = nowMs - lastWarningAtMs > warningCooldownMs
            if (showWarning) lastWarningAtMs = nowMs
            return RepFrameResult(
                angle = null,
                count = count,
                repJustCompleted = false,
                stepBackWarning = showWarning,
                landmarksForOverlay = lm
            )
        }

        val angle = jointAngleDegrees(shoulder, elbow, wrist)

        var repCompleted = false
        if (angle > upAngleThreshold) {
            stage = "up"
        }
        if (angle < downAngleThreshold && stage == "up") {
            stage = "down"
            count += 1
            repCompleted = true
        }

        return RepFrameResult(
            angle = angle,
            count = count,
            repJustCompleted = repCompleted,
            stepBackWarning = false,
            landmarksForOverlay = lm
        )
    }
}
