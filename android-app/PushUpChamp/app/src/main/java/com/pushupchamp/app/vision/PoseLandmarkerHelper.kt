package com.pushupchamp.app.vision

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult

/**
 * Android/Kotlin equivalent of the original project's Python pose pipeline:
 *
 *      mp_pose = mp.solutions.pose
 *      pose = mp_pose.Pose(...)
 *      results = pose.process(frame)
 *
 * MediaPipe Tasks Vision's PoseLandmarker is the maintained, on-device
 * successor to `mediapipe.solutions.pose` and gives us the same 33 3D
 * body landmarks at real-time FPS, running entirely on-device (no data
 * leaves the phone).
 *
 * Model file required: download `pose_landmarker_full.task` (or `_lite`
 * for older/low-end devices) from Google and place it at
 * app/src/main/assets/pose_landmarker_full.task
 * https://ai.google.dev/edge/mediapipe/solutions/vision/pose_landmarker#models
 */
class PoseLandmarkerHelper(
    private val context: Context,
    private val listener: LandmarkerListener,
    private val modelAssetPath: String = "pose_landmarker_full.task",
    private val minPoseDetectionConfidence: Float = 0.5f,
    private val minPosePresenceConfidence: Float = 0.5f,
    private val minTrackingConfidence: Float = 0.5f
) {
    interface LandmarkerListener {
        fun onResults(result: PoseLandmarkerResult, inputWidth: Int, inputHeight: Int)
        fun onError(error: String)
    }

    private var poseLandmarker: PoseLandmarker? = null

    init {
        setupPoseLandmarker()
    }

    private fun setupPoseLandmarker() {
        try {
            val baseOptionsBuilder = BaseOptions.builder()
                .setModelAssetPath(modelAssetPath)
                .setDelegate(Delegate.GPU) // falls back gracefully on unsupported devices

            val options = PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(baseOptionsBuilder.build())
                .setMinPoseDetectionConfidence(minPoseDetectionConfidence)
                .setMinPosePresenceConfidence(minPosePresenceConfidence)
                .setMinTrackingConfidence(minTrackingConfidence)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setResultListener(::onResult)
                .setErrorListener { e -> listener.onError(e.message ?: "Unknown PoseLandmarker error") }
                .build()

            poseLandmarker = PoseLandmarker.createFromOptions(context, options)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize PoseLandmarker", e)
            listener.onError("PoseLandmarker init failed: ${e.message}")
        }
    }

    /** Feed a CameraX frame (already converted to an upright Bitmap) into the live-stream detector. */
    fun detectLiveStream(bitmap: Bitmap, timestampMs: Long) {
        val mpImage = BitmapImageBuilder(bitmap).build()
        poseLandmarker?.detectAsync(mpImage, timestampMs)
    }

    private var lastWidth = 0
    private var lastHeight = 0

    fun setFrameSize(width: Int, height: Int) {
        lastWidth = width
        lastHeight = height
    }

    private fun onResult(result: PoseLandmarkerResult, input: com.google.mediapipe.framework.image.MPImage) {
        listener.onResults(result, input.width, input.height)
    }

    fun close() {
        poseLandmarker?.close()
        poseLandmarker = null
    }

    companion object {
        private const val TAG = "PoseLandmarkerHelper"

        // Landmark indices — identical layout to mp.solutions.pose.PoseLandmark
        const val LEFT_SHOULDER = 11
        const val RIGHT_SHOULDER = 12
        const val LEFT_ELBOW = 13
        const val RIGHT_ELBOW = 14
        const val LEFT_WRIST = 15
        const val RIGHT_WRIST = 16
        const val LEFT_HIP = 23
        const val RIGHT_HIP = 24
    }
}

/** Utility to turn a CameraX [ImageProxy] (YUV_420_888) into an upright [Bitmap]. */
fun ImageProxy.toBitmap(rotationDegrees: Int): Bitmap {
    val bitmap = com.pushupchamp.app.vision.ImageUtils.yuv420ToBitmap(this)
    return com.pushupchamp.app.vision.ImageUtils.rotateBitmap(bitmap, rotationDegrees)
}
