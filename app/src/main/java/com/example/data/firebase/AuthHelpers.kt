package com.example.data.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.MutableContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.security.MessageDigest

private const val SILENT_SIGN_IN_TIMEOUT_MS = 3_500L

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Suppress("DEPRECATION")
fun getAppSigningSha1(context: Context): String? {
    return try {
        val pm = context.packageManager
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNING_CERTIFICATES
            )
            val signingInfo = info.signingInfo ?: return null
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
        }
        val certBytes = signatures?.firstOrNull()?.toByteArray() ?: return null
        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        digest.joinToString(":") { byte -> "%02X".format(byte) }
    } catch (_: Exception) {
        null
    }
}

fun buildCancellationMessage(detail: String?, appSha1: String?): String {
    val cleaned = detail?.trim().orEmpty()
    val lower = cleaned.lowercase()
    val shaNote = if (!appSha1.isNullOrBlank()) {
        " If you built this APK yourself outside AI Studio, verify this app SHA-1 is registered in Firebase Console: $appSha1"
    } else {
        ""
    }
    return when {
        "blocked" in lower || "cooldown" in lower ->
            "Google Play Services temporarily paused sign-in prompts after repeated cancellations. Wait a bit or clear Google Play Services storage and try again."
        "reauth" in lower || "developer" in lower || "10" in lower || "16" in lower ->
            "Google Sign-In could not authorize this app ($cleaned).$shaNote"
        else ->
            "Google Sign-In closed before completing. Ensure you have a Google account signed in on this device with working internet and updated Google Play Services, then tap Sign in with Google again.$shaNote"
    }
}

fun buildSignInErrorMessage(error: Throwable, appSha1: String?): String {
    val msg = error.localizedMessage?.trim().orEmpty()
    val lower = msg.lowercase()
    val shaNote = if (!appSha1.isNullOrBlank()) {
        " (APK SHA-1: $appSha1)"
    } else {
        ""
    }
    return when (error) {
        is NoCredentialException ->
            "No eligible Google account was returned by this device. Open device Settings → Google, verify your Gmail account is signed in and internet is connected, then try again.$shaNote"
        is GetCredentialUnsupportedException ->
            "Google Credential Manager is unavailable on this device. Please update Google Play Services and try again."
        is GetCredentialProviderConfigurationException ->
            "Google Sign-In provider is not configured on this device. Please update Google Play Services or install Play Store services.$shaNote"
        is FirebaseAuthException ->
            "Firebase authentication failed (${error.errorCode}): ${msg.ifEmpty { "Please try again." }}$shaNote"
        else -> {
            if ("10" in lower || "developer" in lower || "sha" in lower || "reauth" in lower || "16" in lower) {
                "Google Sign-In configuration mismatch: ${msg.ifEmpty { "Check SHA-1 registration" }}$shaNote"
            } else {
                msg.ifEmpty { "Sign-in failed. Please check your internet connection and try again." }
            }
        }
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val response = withTimeoutOrNull(SILENT_SIGN_IN_TIMEOUT_MS) {
                credentialManager.getCredential(MutableContextWrapper(activity), request)
            }
            val cred = response?.credential
            if (cred != null && signInFirebaseWithGoogleCredential(cred)) {
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String) -> Unit = {},
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Sign-in configuration missing: default_web_client_id not found.")
        return
    }
    val appSha1 = getAppSigningSha1(context)

    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(
            GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        )
        .build()

    scope.launch {
        try {
            val credential = try {
                credentialManager.getCredential(
                    MutableContextWrapper(activity),
                    primaryRequest,
                ).credential
            } catch (primaryError: GetCredentialException) {
                if (primaryError is GetCredentialCancellationException) {
                    throw primaryError
                }
                if (primaryError is NoCredentialException ||
                    primaryError is GetCredentialUnsupportedException ||
                    primaryError is GetCredentialProviderConfigurationException ||
                    primaryError is GetCredentialUnknownException
                ) {
                    Log.w(
                        "Auth",
                        "Primary Sign-In With Google failed (${primaryError::class.java.simpleName}: ${primaryError.message}); trying GetGoogleIdOption fallback",
                    )
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(
                            GetGoogleIdOption.Builder()
                                .setFilterByAuthorizedAccounts(false)
                                .setServerClientId(clientId)
                                .setAutoSelectEnabled(false)
                                .build()
                        )
                        .build()
                    credentialManager.getCredential(
                        MutableContextWrapper(activity),
                        fallbackRequest,
                    ).credential
                } else {
                    throw primaryError
                }
            }

            if (signInFirebaseWithGoogleCredential(credential)) {
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned by Google Sign-In.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled(buildCancellationMessage(e.message, appSha1))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(buildSignInErrorMessage(e, appSha1))
        }
    }
}

private suspend fun signInFirebaseWithGoogleCredential(cred: Credential): Boolean {
    if (cred !is CustomCredential || cred.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        return false
    }
    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
    return withContext(NonCancellable) {
        val result = Firebase.auth.signInWithCredential(
            GoogleAuthProvider.getCredential(token, null)
        ).await()
        result.user != null || Firebase.auth.currentUser != null
    }
}

fun signOutAgent(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
