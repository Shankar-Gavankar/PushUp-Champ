package com.pushupchamp.app.vision

import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2

/**
 * Direct port of the original Python logic:
 *
 *   radians = np.arctan2(c[1]-b[1], c[0]-b[0]) - np.arctan2(a[1]-b[1], a[0]-b[0])
 *   angle = np.abs(radians * 180.0 / np.pi)
 *   if angle > 180.0:
 *       angle = 360 - angle
 *
 * `b` is the joint vertex (elbow), `a` and `c` are the two adjacent
 * joints (shoulder and wrist).
 */
fun jointAngleDegrees(a: NormalizedLandmark, b: NormalizedLandmark, c: NormalizedLandmark): Double {
    val radians = atan2((c.y() - b.y()).toDouble(), (c.x() - b.x()).toDouble()) -
        atan2((a.y() - b.y()).toDouble(), (a.x() - b.x()).toDouble())
    var angle = abs(radians * 180.0 / PI)
    if (angle > 180.0) angle = 360.0 - angle
    return angle
}

/** Lowest visibility score among the three tracked joints — used for the "Step Back" warning. */
fun minVisibility(a: NormalizedLandmark, b: NormalizedLandmark, c: NormalizedLandmark): Float {
    val av = if (a.visibility().isPresent) a.visibility().get() else 0f
    val bv = if (b.visibility().isPresent) b.visibility().get() else 0f
    val cv = if (c.visibility().isPresent) c.visibility().get() else 0f
    return minOf(av, bv, cv)
}
