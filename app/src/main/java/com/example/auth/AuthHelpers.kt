package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.SavedAccount
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class AuthErrorUi(
    val title: String,
    val message: String,
    val identifierError: String? = null,
    val passwordError: String? = null,
    val suggestGoogle: Boolean = false
)

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
    targetAuth: FirebaseAuth = Firebase.auth
) {
    if (targetAuth.currentUser != null) {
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
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                targetAuth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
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
    onAuthCancelled: () -> Unit = {},
    targetAuth: FirebaseAuth = Firebase.auth
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                targetAuth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed. Please try again.")
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    targetAuth: FirebaseAuth = Firebase.auth,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                targetAuth.signOut()
                onSignOutComplete()
            }
        }
    }
}

/**
 * Clears cached Credential Manager state so Android's Google Account Picker shows all
 * available accounts on the device, letting the user add or switch to another account.
 */
fun switchOrAddGoogleAccount(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSwitched: () -> Unit = {},
    onError: (String) -> Unit = {},
    onCancelled: () -> Unit = {},
    targetAuth: FirebaseAuth = Firebase.auth
) {
    val activity = context.findActivity() ?: run {
        onError("Unable to open account picker without an Activity context")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    scope.launch {
        try {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (_: Exception) {
            }
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                targetAuth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onSwitched()
            } else {
                onError("Unexpected credential type returned.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Account switch cancelled: ${e.message}")
            onCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Account switch failed", e)
            onError(e.localizedMessage ?: "Could not switch account. Please try again.")
        }
    }
}

/**
 * Signs in with username (resolved from local saved accounts or Firestore /usernames/{handle})
 * or email + password. Returns Instagram-style AuthErrorUi messages on invalid credentials,
 * missing user, or network errors.
 */
fun signInWithIdentifierAndPassword(
    context: Context,
    identifierRaw: String,
    password: String,
    savedAccounts: List<SavedAccount>,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (AuthErrorUi) -> Unit,
    targetAuth: FirebaseAuth = Firebase.auth
) {
    val trimmed = identifierRaw.trim()
    val looksLikeEmail = android.util.Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()

    if (trimmed.isEmpty()) {
        onError(
            AuthErrorUi(
                title = "Enter username or email",
                message = "Please enter your username or email address to log in.",
                identifierError = "Enter your username or email"
            )
        )
        return
    }
    if (password.isBlank()) {
        onError(
            AuthErrorUi(
                title = "Password required",
                message = "Please enter your password to log in.",
                passwordError = "Password is required"
            )
        )
        return
    }

    scope.launch {
        val resolvedEmail: String? = if (looksLikeEmail) {
            trimmed
        } else {
            val handle = trimmed.removePrefix("@").lowercase()
            val normalizedHandle = handle.replace(Regex("[^a-z0-9._]"), "")
            val localMatch = savedAccounts.firstOrNull { acc ->
                val accHandle = acc.username.trim().removePrefix("@").lowercase()
                val accNormalized = accHandle.replace(Regex("[^a-z0-9._]"), "")
                accHandle == handle ||
                    accNormalized == normalizedHandle ||
                    acc.displayName.trim().equals(trimmed, ignoreCase = true) ||
                    acc.email.substringBefore("@").equals(handle, ignoreCase = true)
            }?.email?.takeIf { it.isNotBlank() }

            if (localMatch != null) {
                localMatch
            } else if (normalizedHandle.length in 2..30) {
                try {
                    val dbId = context.getString(R.string.firestore_database_id)
                    val docRef = FirebaseFirestore.getInstance(dbId)
                        .collection("usernames")
                        .document(normalizedHandle)
                    val snap = try {
                        docRef.get(com.google.firebase.firestore.Source.SERVER).await()
                    } catch (serverErr: FirebaseFirestoreException) {
                        if (serverErr.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                            serverErr.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
                        ) {
                            docRef.get(com.google.firebase.firestore.Source.DEFAULT).await()
                        } else {
                            throw serverErr
                        }
                    }
                    if (!snap.exists()) {
                        Log.w("Auth", "Username doc does not exist for '$normalizedHandle'")
                    }
                    snap.getString("email")?.trim()?.takeIf { it.isNotBlank() }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: FirebaseFirestoreException) {
                    Log.e("Auth", "Username lookup failed for '$normalizedHandle' code=${e.code}", e)
                    val uiErr = when (e.code) {
                        FirebaseFirestoreException.Code.UNAVAILABLE,
                        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> AuthErrorUi(
                            title = "Connection error",
                            message = "Couldn't reach Turaburane. Check your internet connection and try again."
                        )
                        FirebaseFirestoreException.Code.PERMISSION_DENIED,
                        FirebaseFirestoreException.Code.UNAUTHENTICATED -> AuthErrorUi(
                            title = "Username sign-in unavailable",
                            message = "Couldn't verify username right now. Please sign in with your email address or continue with Google.",
                            suggestGoogle = true
                        )
                        else -> AuthErrorUi(
                            title = "Couldn't look up username",
                            message = "Something went wrong while checking \"$trimmed\". Please try your email address or continue with Google.",
                            suggestGoogle = true
                        )
                    }
                    onError(uiErr)
                    return@launch
                } catch (e: Exception) {
                    Log.e("Auth", "Unexpected username lookup error for '$normalizedHandle'", e)
                    onError(
                        AuthErrorUi(
                            title = "Couldn't look up username",
                            message = "Please try your email address or continue with Google.",
                            suggestGoogle = true
                        )
                    )
                    return@launch
                }
            } else {
                null
            }
        }

        if (resolvedEmail == null) {
            onError(
                AuthErrorUi(
                    title = "Can't find account",
                    message = "We couldn't find an account for \"$trimmed\". If you haven't signed in with your email since the latest update, log in once with your email or Google to link your username.",
                    identifierError = "Username not found",
                    suggestGoogle = true
                )
            )
            return@launch
        }

        try {
            targetAuth.signInWithEmailAndPassword(resolvedEmail, password).await()
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthInvalidUserException) {
            onError(
                AuthErrorUi(
                    title = "Can't find account",
                    message = "We couldn't find an account matching \"$trimmed\". New accounts can be created with Google.",
                    identifierError = "Account not found",
                    suggestGoogle = true
                )
            )
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            val code = e.errorCode
            if (code == "ERROR_INVALID_EMAIL") {
                onError(
                    AuthErrorUi(
                        title = "Invalid email",
                        message = "Please check the email address you entered and try again.",
                        identifierError = "Enter a valid email address"
                    )
                )
            } else {
                onError(
                    AuthErrorUi(
                        title = "Incorrect password",
                        message = "The password you entered is incorrect. Please try again or continue with Google.",
                        passwordError = "Incorrect password",
                        suggestGoogle = true
                    )
                )
            }
        } catch (e: FirebaseTooManyRequestsException) {
            onError(
                AuthErrorUi(
                    title = "Too many attempts",
                    message = "Too many unsuccessful login attempts. Please wait a moment before trying again or continue with Google.",
                    suggestGoogle = true
                )
            )
        } catch (e: FirebaseNetworkException) {
            onError(
                AuthErrorUi(
                    title = "Connection error",
                    message = "Couldn't reach Turaburane. Check your internet connection and try again."
                )
            )
        } catch (e: Exception) {
            Log.e("Auth", "Email/username sign-in failed", e)
            val msg = e.localizedMessage.orEmpty()
            val isGoogleOnlyHint = msg.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) ||
                msg.contains("credential", ignoreCase = true) ||
                msg.contains("password", ignoreCase = true)
            onError(
                AuthErrorUi(
                    title = if (isGoogleOnlyHint) "Incorrect password" else "Couldn't log in",
                    message = if (isGoogleOnlyHint) {
                        "The password is incorrect, or this account uses Google Sign-In. Please try again or continue with Google."
                    } else {
                        msg.ifBlank { "Something went wrong. Please try again." }
                    },
                    passwordError = if (isGoogleOnlyHint) "Incorrect password" else null,
                    suggestGoogle = true
                )
            )
        }
    }
}

fun sendPasswordReset(
    emailRaw: String,
    scope: CoroutineScope,
    onSent: (String) -> Unit,
    onError: (String) -> Unit,
    targetAuth: FirebaseAuth = Firebase.auth
) {
    val email = emailRaw.trim()
    if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
        onError("Enter a valid email address.")
        return
    }
    scope.launch {
        try {
            targetAuth.sendPasswordResetEmail(email).await()
            onSent("Password reset link sent to $email")
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthInvalidUserException) {
            onError("No password account found for $email. Try signing in with Google.")
        } catch (e: FirebaseNetworkException) {
            onError("Network error. Check your internet connection and try again.")
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Could not send reset email.")
        }
    }
}

/**
 * Returns true when the currently authenticated Firebase user already has an email/password
 * credential linked (as opposed to Google-only sign-in).
 */
fun currentUserHasPassword(): Boolean {
    val user = Firebase.auth.currentUser ?: return false
    return user.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID }
}

/**
 * Links a new email/password credential (for Google-only accounts) or updates the existing
 * password after re-authenticating with the current password. Never persists plaintext passwords.
 */
fun setOrUpdateAccountPassword(
    currentPassword: String,
    newPassword: String,
    confirmPassword: String,
    scope: CoroutineScope,
    onSuccess: (wasLinked: Boolean) -> Unit,
    onError: (String) -> Unit
) {
    val user = Firebase.auth.currentUser
    if (user == null) {
        onError("Please sign in again to manage your password.")
        return
    }
    val email = user.email.orEmpty().trim()
    if (email.isBlank()) {
        onError("No email address is attached to this account.")
        return
    }
    val hasPassword = currentUserHasPassword()
    if (hasPassword && currentPassword.isBlank()) {
        onError("Current password is required.")
        return
    }
    if (newPassword.length < 6) {
        onError("Password must be at least 6 characters.")
        return
    }
    if (newPassword != confirmPassword) {
        onError("Passwords do not match.")
        return
    }

    scope.launch {
        try {
            if (hasPassword) {
                val credential = EmailAuthProvider.getCredential(email, currentPassword)
                user.reauthenticate(credential).await()
                user.updatePassword(newPassword).await()
                onSuccess(false)
            } else {
                val credential = EmailAuthProvider.getCredential(email, newPassword)
                user.linkWithCredential(credential).await()
                onSuccess(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            onError("For security, please sign out and sign in again with Google before setting a password.")
        } catch (e: FirebaseAuthWeakPasswordException) {
            onError("Please choose a stronger password (at least 6 characters).")
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            onError(if (hasPassword) "Current password is incorrect." else "Invalid password format.")
        } catch (e: FirebaseAuthUserCollisionException) {
            onError("A password credential is already linked to this email.")
        } catch (e: FirebaseNetworkException) {
            onError("Network error. Check your internet connection and try again.")
        } catch (e: Exception) {
            Log.e("Auth", "Failed to set/update password", e)
            onError(e.localizedMessage ?: "Could not update password. Please try again.")
        }
    }
}
