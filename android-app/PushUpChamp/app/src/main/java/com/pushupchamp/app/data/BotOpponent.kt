package com.pushupchamp.app.data

import kotlin.math.min
import kotlin.random.Random

/**
 * Simulates an offline AI opponent for the 30-second time trial, matching
 * the "Offline Bot Mode" item in the original project's roadmap: the bot
 * reps at a base pace that slows down (fatigue) the longer the round runs.
 */
class BotOpponent(
    private val difficulty: Difficulty = Difficulty.NORMAL,
    seed: Long = System.currentTimeMillis()
) {
    enum class Difficulty(val baseRepsPerSecond: Double, val fatigueRate: Double) {
        EASY(0.55, 0.015),
        NORMAL(0.75, 0.02),
        HARD(1.0, 0.01)
    }

    private val random = Random(seed)
    private var accumulatedReps: Double = 0.0
    private var lastElapsedSeconds: Double = 0.0

    /** Call once per tick with total elapsed seconds since the round started. */
    fun update(elapsedSeconds: Double): Int {
        val dt = (elapsedSeconds - lastElapsedSeconds).coerceAtLeast(0.0)
        lastElapsedSeconds = elapsedSeconds

        // Fatigue: pace decays exponentially with elapsed time, with a floor
        // so the bot never fully stops — mirrors "dynamic fatigue scaling".
        val fatigueFactor = kotlin.math.exp(-difficulty.fatigueRate * elapsedSeconds).coerceAtLeast(0.35)
        val instantaneousPace = difficulty.baseRepsPerSecond * fatigueFactor

        // Small jitter so the bot doesn't feel like a metronome.
        val jitter = 1.0 + (random.nextDouble() - 0.5) * 0.2
        accumulatedReps += instantaneousPace * jitter * dt

        return accumulatedReps.toInt()
    }

    fun reset() {
        accumulatedReps = 0.0
        lastElapsedSeconds = 0.0
    }
}
