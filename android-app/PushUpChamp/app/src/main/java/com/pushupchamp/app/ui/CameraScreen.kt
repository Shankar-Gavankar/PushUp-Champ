package com.pushupchamp.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pushupchamp.app.PushUpUiState
import com.pushupchamp.app.PushUpViewModel
import com.pushupchamp.app.RoundState
import com.pushupchamp.app.leaderboard.LeaderboardActivity
import kotlinx.coroutines.launch
import kotlin.math.min

/*
 * ── Design direction: "boss-battle HUD" ──────────────────────────────
 * The app is fundamentally you vs. a bot in a 30-second fight, so the
 * palette and layout lean into that rather than a generic dark/purple
 * fitness-app look:
 *   - Ember (warm, energetic) is YOUR color — reps, buttons, effort.
 *   - Cyan is reserved for your progress bar specifically.
 *   - Crimson is the bot's color — an opponent, not a friendly mascot.
 *   - Gold appears ONLY on XP/level, so it stays meaningful instead of
 *     being sprinkled everywhere as generic "accent."
 * Signature element: a shockwave ring that punches outward from the rep
 * counter on every completed rep, plus a fighting-game-style combo
 * counter that lights up on fast consecutive reps.
 */
private val Void = Color(0xFF120F0D)
private val Charcoal = Color(0xFF1E1A17)
private val CharcoalLight = Color(0xFF2A2521)
private val Ember = Color(0xFFFF6B35)
private val EmberDim = Color(0xFFB74A22)
private val PlayerCyan = Color(0xFF00D9C0)
private val BotCrimson = Color(0xFFE63950)
private val GoldXP = Color(0xFFFFD23F)
private val TextDim = Color(0xB3FFFFFF)

@Composable
fun CameraScreen(viewModel: PushUpViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Void)
    ) {
        // Camera feed + skeleton overlay
        Box(modifier = Modifier.fillMaxSize()) {
            CameraPreview(
                onPoseResult = { result, ts -> viewModel.processPoseResult(result, ts) },
                onError = { errorMsg = it },
                modifier = Modifier.fillMaxSize()
            )
            PoseOverlay(landmarks = state.landmarksForOverlay, modifier = Modifier.fillMaxSize())

            // Vignette so HUD text stays legible over any background
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xCC120F0D), Color.Transparent, Color(0xCC120F0D))
                        )
                    )
            )
        }

        // ── Top HUD: YOU bar (left) · timer ring (center) · BOT bar (right) ──
        // Wrapped in one statusBarsPadding()'d Column so nothing sits under
        // the status bar / notch on edge-to-edge devices, and so the level
        // pill + leaderboard button are positioned relative to the bars
        // above them instead of a brittle hardcoded offset.
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                FighterBar(
                    label = "YOU",
                    value = state.count,
                    fraction = ((state.xp % 100) / 100f),
                    color = PlayerCyan,
                    alignEnd = false,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(10.dp))
                TimerRing(secondsLeft = state.secondsLeft, roundState = state.roundState)
                Spacer(modifier = Modifier.width(10.dp))

                FighterBar(
                    label = "BOT",
                    value = state.botCount,
                    fraction = fatigueFraction(state.botCount, state.count),
                    color = BotCrimson,
                    alignEnd = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                LevelPill(level = state.level)
                Spacer(modifier = Modifier.width(8.dp))
                LeaderboardButton(onClick = {
                    context.startActivity(android.content.Intent(context, LeaderboardActivity::class.java))
                })
            }
        }

        // ── Center: "GET READY" prep countdown, or rep counter + shockwave ring ──
        Box(modifier = Modifier.align(Alignment.Center), contentAlignment = Alignment.Center) {
            if (state.roundState == RoundState.COUNTDOWN) {
                PrepCountdown(secondsLeft = state.countdownSecondsLeft)
            } else {
                ShockwaveRing(repEventId = state.repEventId, milestone = state.count > 0 && state.count % 10 == 0)

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${state.count}",
                        color = Color.White,
                        fontSize = 108.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-2).sp
                    )
                    Text(
                        text = "REPS",
                        color = Ember,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 6.sp
                    )
                }
            }
        }

        ComboCallout(
            comboCount = state.comboCount,
            repEventId = state.repEventId,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 150.dp)
        )

        // Step-back warning — top alert, doesn't collide with the ring/counter
        AnimatedVisibility(
            visible = state.stepBackWarning,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 150.dp),
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .background(BotCrimson, RoundedCornerShape(10.dp))
                    .padding(horizontal = 18.dp, vertical = 9.dp)
            ) {
                Text("⚠ STEP BACK — FULL BODY NOT VISIBLE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        // ── Bottom: controls ──
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            ControlButtons(state = state, onStart = viewModel::startRound, onReset = viewModel::resetRound)
        }

        errorMsg?.let {
            Text(
                text = it,
                color = BotCrimson,
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 74.dp)
            )
        }
    }
}

/** Big "GET READY" countdown shown for PREP_SECONDS before the round actually starts. */
@Composable
private fun PrepCountdown(secondsLeft: Int) {
    val scale = remember { Animatable(1.6f) }
    LaunchedEffect(secondsLeft) {
        scale.snapTo(1.6f)
        scale.animateTo(1f, animationSpec = tween(280))
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "GET READY",
            color = Ember,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 4.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "$secondsLeft",
            color = Color.White,
            fontSize = 130.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.graphicsLayer(scaleX = scale.value, scaleY = scale.value)
        )
    }
}

/** Player XP progress vs. bot's pace relative to the player, both expressed 0f..1f. */
private fun fatigueFraction(botCount: Int, playerCount: Int): Float {
    val total = maxOf(botCount, playerCount, 1)
    return (botCount / total.toFloat()).coerceIn(0f, 1f)
}

/**
 * A fighter's status bar, styled like a versus-screen health bar: a label,
 * the live number, and a segmented fill. `alignEnd` mirrors the bar so the
 * two fighters visually face each other across the timer.
 */
@Composable
private fun FighterBar(
    label: String,
    value: Int,
    fraction: Float,
    color: Color,
    alignEnd: Boolean,
    modifier: Modifier = Modifier
) {
    val animated by animateFloatAsState(targetValue = fraction.coerceIn(0f, 1f), animationSpec = tween(300), label = "fighterBar")
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    ) {
        Row(
            horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (!alignEnd) {
                Text(label, color = color, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Text("$value", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            } else {
                Text("$value", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(6.dp))
                Text(label, color = color, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(CharcoalLight)
        ) {
            Box(
                modifier = (if (alignEnd) Modifier.align(Alignment.CenterEnd) else Modifier.align(Alignment.CenterStart))
                    .fillMaxWidth(animated)
                    .fillMaxHeight()
                    .background(color)
            )
        }
    }
}

@Composable
private fun LevelPill(level: Int) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Charcoal)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text("LV.$level", color = GoldXP, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
    }
}

@Composable
private fun LeaderboardButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Charcoal)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text("🏆", fontSize = 15.sp)
    }
}

/** Circular countdown ring — depletes clockwise, flashes crimson in the final 5 seconds. */
@Composable
private fun TimerRing(secondsLeft: Int, roundState: RoundState) {
    val fraction = (secondsLeft / PushUpUiState.ROUND_DURATION_SECONDS.toFloat()).coerceIn(0f, 1f)
    val animated by animateFloatAsState(targetValue = fraction, animationSpec = tween(300), label = "timerRing")
    val ringColor = if (roundState == RoundState.RUNNING && secondsLeft <= 5) BotCrimson else Ember

    Box(modifier = Modifier.size(56.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 5.dp.toPx()
            drawArc(
                color = CharcoalLight,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                style = Stroke(width = stroke)
            )
        }
        Text(
            text = "${secondsLeft}",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

/**
 * Signature effect: an expanding, fading ring "punches" outward from the
 * rep counter every time a rep lands — every 10th rep gets a bigger,
 * gold double-ring flash instead. Purely decorative Canvas work, driven
 * by [repEventId] so it re-fires even if the count value itself repeats
 * across a reset.
 */
@Composable
private fun ShockwaveRing(repEventId: Int, milestone: Boolean) {
    val radius = remember { Animatable(0f) }
    val alpha = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(repEventId) {
        if (repEventId == 0) return@LaunchedEffect
        scope.launch {
            radius.snapTo(0f)
            alpha.snapTo(1f)
            radius.animateTo(1f, animationSpec = tween(durationMillis = 480, easing = LinearEasing))
        }
        scope.launch {
            alpha.animateTo(0f, animationSpec = tween(durationMillis = 480, easing = LinearEasing))
        }
    }

    Canvas(modifier = Modifier.size(260.dp)) {
        if (alpha.value <= 0f) return@Canvas
        val maxRadius = min(size.width, size.height) / 2f
        val r = maxRadius * radius.value
        val color = if (milestone) GoldXP else Ember
        drawCircle(
            color = color.copy(alpha = alpha.value * 0.9f),
            radius = r,
            center = Offset(size.width / 2f, size.height / 2f),
            style = Stroke(width = if (milestone) 6.dp.toPx() else 4.dp.toPx())
        )
        if (milestone) {
            drawCircle(
                color = color.copy(alpha = alpha.value * 0.5f),
                radius = r * 0.7f,
                center = Offset(size.width / 2f, size.height / 2f),
                style = Stroke(width = 3.dp.toPx())
            )
        }
    }
}

/** Fighting-game-style combo callout, shown briefly after fast consecutive reps. */
@Composable
private fun ComboCallout(comboCount: Int, repEventId: Int, modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(repEventId) {
        if (repEventId > 0 && comboCount >= 2) {
            visible = true
            kotlinx.coroutines.delay(1400)
            visible = false
        }
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn() + scaleIn(initialScale = 0.7f),
        exit = fadeOut() + scaleOut(targetScale = 0.85f)
    ) {
        Text(
            text = "${comboCount}× COMBO!",
            color = GoldXP,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp
        )
    }
}

@Composable
private fun ControlButtons(
    state: PushUpUiState,
    onStart: () -> Unit,
    onReset: () -> Unit
) {
    val canStart = state.roundState == RoundState.IDLE || state.roundState == RoundState.FINISHED
    val startLabel = when (state.roundState) {
        RoundState.COUNTDOWN -> "GET READY..."
        RoundState.RUNNING -> "BATTLE IN PROGRESS"
        RoundState.FINISHED -> "RUN IT BACK"
        RoundState.IDLE -> "START 30s BATTLE"
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Button(
            onClick = onStart,
            enabled = canStart,
            colors = ButtonDefaults.buttonColors(containerColor = Ember, disabledContainerColor = EmberDim),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).height(50.dp)
        ) {
            Text(startLabel, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp)
        }
        OutlinedButton(
            onClick = onReset,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            modifier = Modifier.height(50.dp)
        ) {
            Text("RESET", fontWeight = FontWeight.Bold)
        }
    }
}
