package com.pushupchamp.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pushupchamp.app.R
import com.pushupchamp.app.auth.AuthManager
import com.pushupchamp.app.auth.AuthResult
import com.pushupchamp.app.data.UserStatsRepository
import kotlinx.coroutines.launch

private val BgDark = Color(0xFF0E0B1A)
private val Primary = Color(0xFF7C4DFF)

/**
 * Fronts the whole app: the user must sign in with Google (via Firebase
 * Auth) before we show the camera, since every workout gets attributed
 * to their UID for the cloud-synced totals/streaks/leaderboard.
 */
@Composable
fun SignInScreen(onSignedIn: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authManager = remember { AuthManager(context) }
    val repository = remember { UserStatsRepository() }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("💪", fontSize = 64.sp)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            "PushUp Champ",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            "Sign in to save your streak and climb the leaderboard",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 32.dp)
        )

        Button(
            onClick = {
                errorMessage = null
                isLoading = true
                scope.launch {
                    // NOTE: default_web_client_id is auto-generated into
                    // res/values/strings.xml by the google-services Gradle
                    // plugin from your app's google-services.json — see README.
                    val webClientId = context.getString(R.string.default_web_client_id)
                    when (val result = authManager.signInWithGoogle(webClientId)) {
                        is AuthResult.Success -> {
                            repository.ensureUserDocument(
                                uid = result.user.uid,
                                displayName = result.user.displayName,
                                photoUrl = result.user.photoUrl?.toString()
                            )
                            isLoading = false
                            onSignedIn()
                        }
                        is AuthResult.Error -> {
                            isLoading = false
                            errorMessage = result.message
                        }
                        AuthResult.Cancelled -> {
                            isLoading = false
                        }
                    }
                }
            },
            enabled = !isLoading,
            colors = ButtonDefaults.buttonColors(containerColor = Primary),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text("Sign in with Google", fontWeight = FontWeight.Bold)
            }
        }

        errorMessage?.let {
            Text(
                it,
                color = Color(0xFFFF5252),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}
