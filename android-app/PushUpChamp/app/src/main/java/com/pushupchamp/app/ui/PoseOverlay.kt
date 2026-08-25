package com.pushupchamp.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark

/**
 * Draws the shoulder–elbow–wrist chain (and the rest of the body faintly)
 * over the camera preview — the mobile equivalent of the green skeleton
 * `mp_drawing.draw_landmarks(...)` overlay in the Python prototype.
 */
@Composable
fun PoseOverlay(
    landmarks: List<NormalizedLandmark>?,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        if (landmarks == null) return@Canvas

        fun point(idx: Int): Offset = Offset(
            landmarks[idx].x() * size.width,
            landmarks[idx].y() * size.height
        )

        // Faint full-body connections for context.
        val bodyConnections = listOf(
            11 to 12, 11 to 23, 12 to 24, 23 to 24, // torso
            23 to 25, 25 to 27, // left leg
            24 to 26, 26 to 28  // right leg
        )
        bodyConnections.forEach { (a, b) ->
            if (a < landmarks.size && b < landmarks.size) {
                drawLine(
                    color = Color(0x552196F3),
                    start = point(a),
                    end = point(b),
                    strokeWidth = 4f
                )
            }
        }

        // Highlighted tracked arm (shoulder -> elbow -> wrist), left side.
        val trackedChain = listOf(11, 13, 15)
        for (i in 0 until trackedChain.size - 1) {
            val a = trackedChain[i]
            val b = trackedChain[i + 1]
            if (a < landmarks.size && b < landmarks.size) {
                drawLine(
                    color = Color(0xFFFFC845),
                    start = point(a),
                    end = point(b),
                    strokeWidth = 10f
                )
            }
        }
        trackedChain.forEach { idx ->
            if (idx < landmarks.size) {
                drawCircle(color = Color(0xFF7C4DFF), radius = 14f, center = point(idx))
            }
        }
    }
}
