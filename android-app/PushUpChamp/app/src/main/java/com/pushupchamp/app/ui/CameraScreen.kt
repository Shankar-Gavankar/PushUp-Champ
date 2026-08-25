package com.pushupchamp.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pushupchamp.app.PushUpViewModel
import com.pushupchamp.app.RoundState

private val BgDark = Color(0xFF0E0B1A)
private val Surface = Color(0xFF1A1530)
private val Primary = Color(0xFF7C4DFF)
private val Accent = Color(0xFFFFC845)
private val Danger = Color(0xFFFF5252)
private val Success = Color(0xFF4CD964)

@Composable
fun CameraScreen(viewModel: PushUpViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
    ) {
        // Camera feed + skeleton overlay
        Box(modifier = Modifier.fillMaxSize()) {
            CameraPreview(
                onPoseResult = { result, ts -> viewModel.processPoseResult(result, ts) },
                onError = { errorMsg = it },
                modifier = Modifier.fillMaxSize()
            )
            PoseOverlay(landmarks = state.landmarksForOverlay, modifier = Modifier.fillMaxSize())

            // Subtle gradient so the HUD text stays legible over any background
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xAA0E0B1A), Color.Transparent, Color(0xAA0E0B1A))
                        )
                    )
            )
        }

        // Top HUD: level/XP bar + timer
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                LevelBadge(level = state.level)
                Spacer(modifier = Modifier.width(10.dp))
                XpBar(xp = state.xp, modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(10.dp))
            TimerPill(secondsLeft = state.secondsLeft, roundState = state.roundState)
        }

        // Center rep counter
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "${state.count}",
                color = Color.White,
                fontSize = 96.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "REPS",
                color = Accent,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp
            )
        }

        // Step-back warning banner
        AnimatedVisibility(
            visible = state.stepBackWarning,
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 180.dp)
                    .background(Danger, RoundedCornerShape(12.dp))
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text("⚠ STEP BACK — FULL BODY NOT VISIBLE", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        // Bot opponent progress (bottom)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            BotProgressRow(playerCount = state.count, botCount = state.botCount)
            Spacer(modifier = Modifier.height(14.dp))
            ControlButtons(state = state, onStart = viewModel::startRound, onReset = viewModel::resetRound)
        }

        errorMsg?.let {
            Text(
                text = it,
                color = Danger,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(8.dp)
            )
        }
    }
}

@Composable
private fun LevelBadge(level: Int) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Primary, Color(0xFF4A2FB8)))),
        contentAlignment = Alignment.Center
    ) {
        Text("Lv$level", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun XpBar(xp: Int, modifier: Modifier = Modifier) {
    val progress = (xp % 100) / 100f
    val animated by animateFloatAsState(targetValue = progress, animationSpec = tween(300), label = "xp")
    Column(modifier = modifier) {
        Text("XP $xp", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Surface)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated)
                    .fillMaxHeight()
                    .background(Accent)
            )
        }
    }
}

@Composable
private fun TimerPill(secondsLeft: Int, roundState: RoundState) {
    val color = when {
        roundState == RoundState.RUNNING && secondsLeft <= 5 -> Danger
        else -> Surface
    }
    Row(
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(color)
                .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
            Text(
                text = String.format("%02d:%02d", secondsLeft / 60, secondsLeft % 60),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }
    }
}

@Composable
private fun BotProgressRow(playerCount: Int, botCount: Int) {
    val total = (maxOf(playerCount, botCount, 1)).toFloat()
    Column {
        Text("🤖 Bot Opponent: $botCount reps", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Surface)
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(playerCount / total)
                        .fillMaxHeight()
                        .background(Success)
                )
            }
        }
    }
}

@Composable
private fun ControlButtons(
    state: com.pushupchamp.app.PushUpUiState,
    onStart: () -> Unit,
    onReset: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Button(
            onClick = onStart,
            enabled = state.roundState != RoundState.RUNNING,
            colors = ButtonDefaults.buttonColors(containerColor = Primary),
            modifier = Modifier.weight(1f)
        ) {
            Text(if (state.roundState == RoundState.FINISHED) "Run It Back" else "Start 30s Battle")
        }
        OutlinedButton(
            onClick = onReset,
            modifier = Modifier.weight(1f)
        ) {
            Text("Reset", color = Color.White)
        }
    }
}
