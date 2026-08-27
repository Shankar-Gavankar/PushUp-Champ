package com.pushupchamp.app.auth

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

/**
 * Wraps Firebase Authentication + the modern Credential Manager
 * "Sign in with Google" flow (the current recommended replacement for the
 * deprecated GoogleSignInClient). Firebase gives every signed-in user a
 * stable, unique UID we use as the Firestore document ID for their stats.
 */
sealed class AuthResult {
    data class Success(val user: FirebaseUser) : AuthResult()
    data class Error(val message: String) : AuthResult()
    object Cancelled : AuthResult()
}

class AuthManager(private val context: Context) {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val credentialManager = CredentialManager.create(context)

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    fun isSignedIn(): Boolean = auth.currentUser != null

    /**
     * Launches the system "Sign in with Google" bottom sheet, exchanges the
     * returned Google ID token for a Firebase credential, and signs the
     * user into Firebase Auth.
     *
     * Requires `default_web_client_id` (auto-generated into
     * `res/values/strings.xml` by the google-services Gradle plugin from
     * your project's `google-services.json` — see README).
     */
    suspend fun signInWithGoogle(webClientId: String): AuthResult {
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val response = credentialManager.getCredential(context, request)
            val credential = response.credential

            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCredential).await()
                val user = authResult.user
                if (user != null) AuthResult.Success(user)
                else AuthResult.Error("Sign-in succeeded but no user was returned")
            } else {
                AuthResult.Error("Unexpected credential type")
            }
        } catch (e: GetCredentialCancellationException) {
            // The user actually dismissed the picker themselves — this is
            // the only case that should be silent.
            AuthResult.Cancelled
        } catch (e: NoCredentialException) {
            // No Google account is eligible/available on this device, or
            // there's a config mismatch (wrong SHA-1, wrong web client ID,
            // Play Services out of date). This was previously being
            // swallowed as "Cancelled" — that's why the button looked like
            // it did nothing.
            Log.e(TAG, "No credential available for Google sign-in", e)
            AuthResult.Error(
                "No Google account available to sign in with. Check that a Google " +
                    "account is added on this device, Google Play Services is up to " +
                    "date, and your Firebase SHA-1 fingerprint matches this build."
            )
        } catch (e: GetCredentialException) {
            Log.e(TAG, "GetCredentialException during Google sign-in: ${e.type}", e)
            AuthResult.Error("Sign-in failed: ${e.type} — ${e.message}")
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "Failed to parse Google ID token", e)
            AuthResult.Error("Failed to parse Google ID token: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error during Google sign-in", e)
            AuthResult.Error(e.message ?: "Unknown sign-in error")
        }
    }

    fun signOut() {
        auth.signOut()
    }

    companion object {
        private const val TAG = "AuthManager"
    }
}
