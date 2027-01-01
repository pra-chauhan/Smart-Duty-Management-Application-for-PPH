package com.example.data.cloud

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "DutyAuthRepo"

sealed interface SignInResult {
    data class Success(val user: FirebaseUser) : SignInResult
    data object Cancelled : SignInResult
    data class NoCredential(val message: String) : SignInResult
    data class Error(val message: String) : SignInResult
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class AuthRepository(
    private val auth: FirebaseAuth = Firebase.auth,
) {
    val currentUser: FirebaseUser?
        get() = auth.currentUser

    fun observeAuthState(): Flow<FirebaseUser?> = auth.authStateFlow()

    suspend fun attemptSilentSignIn(context: Context): SignInResult {
        val activity = context.findActivity() ?: return SignInResult.NoCredential("No activity context")
        if (auth.currentUser != null) return SignInResult.Success(auth.currentUser!!)

        val webClientId = context.getString(R.string.default_web_client_id)
        if (webClientId.isBlank()) return SignInResult.NoCredential("Web client ID missing")

        return try {
            val credentialManager = CredentialManager.create(activity)
            val option = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val response = credentialManager.getCredential(activity, request)
            handleCredentialResponse(response.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            SignInResult.NoCredential("No previously authorized Google account found")
        } catch (_: GetCredentialCancellationException) {
            SignInResult.Cancelled
        } catch (e: GetCredentialException) {
            Log.w(AUTH_TAG, "Silent sign-in unavailable: ${e.message}")
            SignInResult.NoCredential("Tap Sign in with Google to continue")
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Silent sign-in error", e)
            SignInResult.NoCredential("Tap Sign in with Google to continue")
        }
    }

    suspend fun signInWithGoogleButton(context: Context): SignInResult {
        val activity = context.findActivity()
            ?: return SignInResult.Error("Unable to open Google Sign-In screen from this context.")

        val webClientId = context.getString(R.string.default_web_client_id)
        if (webClientId.isBlank()) {
            return SignInResult.Error("Google Sign-In is not configured yet (missing default_web_client_id).")
        }

        return try {
            val credentialManager = CredentialManager.create(activity)
            val option = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val response = credentialManager.getCredential(activity, request)
            handleCredentialResponse(response.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            SignInResult.Cancelled
        } catch (_: NoCredentialException) {
            SignInResult.NoCredential("No Google account found on this device. Please add one in device settings.")
        } catch (e: GetCredentialException) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            SignInResult.Error(e.localizedMessage ?: "Google Sign-In failed. Please try again.")
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Unexpected sign-in error", e)
            SignInResult.Error(e.localizedMessage ?: "Unexpected sign-in error.")
        }
    }

    private suspend fun handleCredentialResponse(credential: androidx.credentials.Credential): SignInResult {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return try {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCredential).await()
                val user = authResult.user
                    ?: return SignInResult.Error("Firebase sign-in returned no user.")
                SignInResult.Success(user)
            } catch (e: CancellationException) {
                throw e
            } catch (e: GoogleIdTokenParsingException) {
                Log.e(AUTH_TAG, "Invalid Google ID token", e)
                SignInResult.Error("Invalid Google sign-in token. Please try again.")
            } catch (e: Exception) {
                Log.e(AUTH_TAG, "Firebase auth failed", e)
                SignInResult.Error(e.localizedMessage ?: "Firebase authentication failed.")
            }
        }
        return SignInResult.Error("Unsupported credential type returned.")
    }

    suspend fun signOut(context: Context, onBeforeSignOut: suspend () -> Unit = {}) {
        withContext(NonCancellable) {
            try {
                onBeforeSignOut()
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Cleanup before sign-out warning", e)
            }
            try {
                val credentialManager = CredentialManager.create(context.applicationContext)
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "ClearCredentialState warning", e)
            }
            auth.signOut()
        }
    }
}
