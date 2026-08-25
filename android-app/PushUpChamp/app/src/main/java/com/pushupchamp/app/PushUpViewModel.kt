package com.pushupchamp.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import com.pushupchamp.app.data.BotOpponent
import com.pushupchamp.app.vision.RepCounterEngine
import com.pushupchamp.app.vision.TtsAnnouncer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

enum class RoundState { IDLE, RUNNING, FINISHED }

data class PushUpUiState(
    val count: Int = 0,
    val angle: Double? = null,
    val stepBackWarning: Boolean = false,
    val roundState: RoundState = RoundState.IDLE,
    val secondsLeft: Int = ROUND_DURATION_SECONDS,
    val botCount: Int = 0,
    val xp: Int = 0,
    val level: Int = 1,
    val landmarksForOverlay: List<NormalizedLandmark>? = null
) {
    companion object {
        const val ROUND_DURATION_SECONDS = 30
    }
}

class PushUpViewModel(application: Application) : AndroidViewModel(application) {

    private val repEngine = RepCounterEngine()
    private val bot = BotOpponent(BotOpponent.Difficulty.NORMAL)
    private val tts = TtsAnnouncer(application)

    private val _uiState = MutableStateFlow(PushUpUiState())
    val uiState: StateFlow<PushUpUiState> = _uiState.asStateFlow()

    private var roundStartMs: Long = 0L
    private var timerJob: kotlinx.coroutines.Job? = null

    /**
     * Called from the PoseLandmarker result callback (background thread —
     * this method only touches the thread-confined StateFlow value, which
     * is safe to update from any thread).
     *
     * Counting only advances while a round is RUNNING; outside a round we
     * still surface the skeleton overlay and the "step back" warning so
     * the user can frame themselves correctly before hitting Start.
     */
    fun processPoseResult(result: PoseLandmarkerResult, nowMs: Long) {
        val state = _uiState.value
        if (state.roundState != RoundState.RUNNING) {
            val landmarks = result.landmarks().firstOrNull()
            _uiState.value = state.copy(landmarksForOverlay = landmarks)
            return
        }

        val frame = repEngine.processResult(result, nowMs)

        if (frame.repJustCompleted) {
            val newCount = frame.count
            val (newXp, newLevel) = computeXpLevel(newCount)
            _uiState.value = state.copy(
                count = newCount,
                angle = frame.angle,
                stepBackWarning = false,
                xp = newXp,
                level = newLevel,
                landmarksForOverlay = frame.landmarksForOverlay
            )
            tts.announceCount(newCount)
        } else {
            _uiState.value = state.copy(
                count = frame.count,
                angle = frame.angle,
                stepBackWarning = frame.stepBackWarning,
                landmarksForOverlay = frame.landmarksForOverlay
            )
        }
    }

    fun startRound() {
        repEngine.reset()
        bot.reset()
        roundStartMs = System.currentTimeMillis()
        _uiState.value = PushUpUiState(roundState = RoundState.RUNNING)
        tts.announce("Go")

        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                val elapsedMs = System.currentTimeMillis() - roundStartMs
                val elapsedSec = elapsedMs / 1000.0
                val remaining = (PushUpUiState.ROUND_DURATION_SECONDS - elapsedSec).toInt().coerceAtLeast(0)
                val botCount = bot.update(elapsedSec)

                _uiState.value = _uiState.value.copy(secondsLeft = remaining, botCount = botCount)

                if (remaining <= 0) {
                    finishRound()
                    break
                }
                delay(100)
            }
        }
    }

    private fun finishRound() {
        _uiState.value = _uiState.value.copy(roundState = RoundState.FINISHED, secondsLeft = 0)
        val finalCount = _uiState.value.count
        val botCount = _uiState.value.botCount
        tts.announce(
            if (finalCount > botCount) "Time! You win with $finalCount reps"
            else "Time! $finalCount reps. Try again"
        )
    }

    fun resetRound() {
        timerJob?.cancel()
        repEngine.reset()
        bot.reset()
        _uiState.value = PushUpUiState()
    }

    /** Simple RPG-style leveling: 10 XP per rep, level up every 100 XP. */
    private fun computeXpLevel(count: Int): Pair<Int, Int> {
        val xp = count * 10
        val level = 1 + xp / 100
        return xp to level
    }

    fun repEngineInstance() = repEngine

    override fun onCleared() {
        super.onCleared()
        tts.shutdown()
        timerJob?.cancel()
    }
}
