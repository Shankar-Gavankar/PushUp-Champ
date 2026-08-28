package com.pushupchamp.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import com.google.firebase.auth.FirebaseAuth
import com.pushupchamp.app.data.BotOpponent
import com.pushupchamp.app.data.UserStatsRepository
import com.pushupchamp.app.vision.RepCounterEngine
import com.pushupchamp.app.vision.TtsAnnouncer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

enum class RoundState { IDLE, COUNTDOWN, RUNNING, FINISHED }

data class PushUpUiState(
    val count: Int = 0,
    val angle: Double? = null,
    val stepBackWarning: Boolean = false,
    val roundState: RoundState = RoundState.IDLE,
    val secondsLeft: Int = ROUND_DURATION_SECONDS,
    val countdownSecondsLeft: Int = 0,
    val botCount: Int = 0,
    val xp: Int = 0,
    val level: Int = 1,
    val landmarksForOverlay: List<NormalizedLandmark>? = null,
    val syncError: String? = null,
    /** Consecutive reps completed within COMBO_WINDOW_MS of each other. */
    val comboCount: Int = 0,
    /** Bumped every time a rep lands, purely so the UI can key a one-shot animation off it. */
    val repEventId: Int = 0
) {
    companion object {
        const val ROUND_DURATION_SECONDS = 30
        /** "Get in position" countdown shown before the round actually starts. */
        const val PREP_SECONDS = 5
    }
}

class PushUpViewModel(application: Application) : AndroidViewModel(application) {

    private val repEngine = RepCounterEngine()
    private val bot = BotOpponent(BotOpponent.Difficulty.NORMAL)
    private val tts = TtsAnnouncer(application)
    private val statsRepository = UserStatsRepository()

    private val _uiState = MutableStateFlow(PushUpUiState())
    val uiState: StateFlow<PushUpUiState> = _uiState.asStateFlow()

    private var roundStartMs: Long = 0L
    private var timerJob: kotlinx.coroutines.Job? = null
    private var lastRepAtMs: Long = 0L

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

            val gap = nowMs - lastRepAtMs
            val newCombo = if (gap in 1 until COMBO_WINDOW_MS) state.comboCount + 1 else 1
            lastRepAtMs = nowMs

            _uiState.value = state.copy(
                count = newCount,
                angle = frame.angle,
                stepBackWarning = false,
                xp = newXp,
                level = newLevel,
                landmarksForOverlay = frame.landmarksForOverlay,
                comboCount = newCombo,
                repEventId = state.repEventId + 1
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

    /**
     * Starts a 5-second "get in position" countdown, then automatically
     * begins the 30-second round. Reps aren't counted during the
     * countdown (processPoseResult only advances the counter while
     * roundState == RUNNING), so there's no risk of a rep sneaking in
     * before "Go".
     */
    fun startRound() {
        repEngine.reset()
        bot.reset()
        lastRepAtMs = 0L
        _uiState.value = PushUpUiState(
            roundState = RoundState.COUNTDOWN,
            countdownSecondsLeft = PushUpUiState.PREP_SECONDS
        )

        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            for (secondsLeft in PushUpUiState.PREP_SECONDS downTo 1) {
                _uiState.value = _uiState.value.copy(countdownSecondsLeft = secondsLeft)
                tts.announce(secondsLeft.toString())
                delay(1000)
            }
            beginRound()
        }
    }

    private fun beginRound() {
        roundStartMs = System.currentTimeMillis()
        _uiState.value = _uiState.value.copy(
            roundState = RoundState.RUNNING,
            secondsLeft = PushUpUiState.ROUND_DURATION_SECONDS,
            countdownSecondsLeft = 0
        )
        tts.announce("Go")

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
        syncWorkoutToCloud(finalCount)
    }

    /**
     * Pushes this round's reps to Firestore (all-time total, today's
     * leaderboard entry, and streak) so the Leaderboard screen and the
     * user's profile stay up to date. Fire-and-forget from the UI's
     * perspective — a failure here (e.g. offline) doesn't block the local
     * result screen, it just won't show up on the cloud leaderboard yet.
     */
    private fun syncWorkoutToCloud(reps: Int) {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        if (reps <= 0) return
        viewModelScope.launch {
            try {
                statsRepository.recordWorkout(
                    uid = user.uid,
                    displayName = user.displayName,
                    photoUrl = user.photoUrl?.toString(),
                    repsThisSession = reps
                )
            } catch (e: Exception) {
                // Non-fatal: local session result is already shown to the user.
                _uiState.value = _uiState.value.copy(syncError = e.message)
            }
        }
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

    companion object {
        /** Reps landing within this window of each other extend the combo streak. */
        private const val COMBO_WINDOW_MS = 2500L
    }

    override fun onCleared() {
        super.onCleared()
        tts.shutdown()
        timerJob?.cancel()
    }
}
