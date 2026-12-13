package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.model.AuthFormValidator
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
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

private const val AUTH_TAG = "Auth"

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun FirebaseUser.linkedProviderIds(): List<String> =
    providerData.map { it.providerId }
        .filter { it.isNotBlank() && it != "firebase" }
        .distinct()

private suspend fun syncGoogleCredentialPhotoIfNeeded(
    user: FirebaseUser?,
    credential: GoogleIdTokenCredential
) {
    val credPhoto = credential.profilePictureUri ?: return
    if (user != null && user.photoUrl == null) {
        runCatching {
            user.updateProfile(
                UserProfileChangeRequest.Builder()
                    .setPhotoUri(credPhoto)
                    .build()
            ).await()
        }
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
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
            val result = credentialManager.getCredential(context, request)
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val authCredential = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val authResult = Firebase.auth.signInWithCredential(authCredential).await()
                syncGoogleCredentialPhotoIfNeeded(authResult.user, googleCred)
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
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
    onAuthResult: ((isNewUser: Boolean) -> Unit)? = null
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }

    val activityContext = context as? Activity
    if (activityContext == null) {
        onAuthError("Unable to launch Google Sign-In from current context")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val result = credentialManager.getCredential(activityContext, request)
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val authCredential = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val authResult = Firebase.auth.signInWithCredential(authCredential).await()
                syncGoogleCredentialPhotoIfNeeded(authResult.user, googleCred)
                val isNew = authResult.additionalUserInfo?.isNewUser == true
                onAuthResult?.invoke(isNew) ?: onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type received")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: FirebaseAuthUserCollisionException) {
            Log.w(AUTH_TAG, "Google Sign-In account collision", e)
            onAuthError(AuthFormValidator.mapFirebaseAuthError(e))
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            onAuthError(AuthFormValidator.mapFirebaseAuthError(e))
        }
    }
}

suspend fun signInWithEmail(
    email: String,
    password: String,
    auth: FirebaseAuth = Firebase.auth
): Result<FirebaseUser> {
    val cleanEmail = email.trim()
    val emailErr = AuthFormValidator.validateEmail(cleanEmail)
    if (emailErr != null) return Result.failure(IllegalArgumentException(emailErr))
    if (password.isBlank()) return Result.failure(IllegalArgumentException("Password is required."))

    return try {
        val result = auth.signInWithEmailAndPassword(cleanEmail, password).await()
        val user = result.user ?: return Result.failure(IllegalStateException("Sign-in succeeded without user session."))
        Result.success(user)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(AuthFormValidator.mapFirebaseAuthError(e), e))
    }
}

suspend fun registerWithEmail(
    email: String,
    password: String,
    fullName: String,
    auth: FirebaseAuth = Firebase.auth
): Result<FirebaseUser> {
    val cleanEmail = email.trim()
    val cleanName = fullName.trim()
    AuthFormValidator.validateFullName(cleanName)?.let {
        return Result.failure(IllegalArgumentException(it))
    }
    AuthFormValidator.validateEmail(cleanEmail)?.let {
        return Result.failure(IllegalArgumentException(it))
    }
    AuthFormValidator.validatePassword(password)?.let {
        return Result.failure(IllegalArgumentException(it))
    }

    return try {
        val result = auth.createUserWithEmailAndPassword(cleanEmail, password).await()
        val user = result.user ?: return Result.failure(IllegalStateException("Account creation failed."))
        runCatching {
            user.updateProfile(
                UserProfileChangeRequest.Builder()
                    .setDisplayName(cleanName)
                    .build()
            ).await()
        }
        runCatching { user.sendEmailVerification().await() }
        Result.success(user)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(AuthFormValidator.mapFirebaseAuthError(e), e))
    }
}

suspend fun sendPasswordReset(
    email: String,
    auth: FirebaseAuth = Firebase.auth
): Result<Unit> {
    val cleanEmail = email.trim()
    AuthFormValidator.validateEmail(cleanEmail)?.let {
        return Result.failure(IllegalArgumentException(it))
    }
    return try {
        auth.sendPasswordResetEmail(cleanEmail).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(AuthFormValidator.mapFirebaseAuthError(e), e))
    }
}

suspend fun sendCurrentUserEmailVerification(
    auth: FirebaseAuth = Firebase.auth
): Result<Unit> {
    val user = auth.currentUser
        ?: return Result.failure(IllegalStateException("You must be signed in."))
    return try {
        user.sendEmailVerification().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(AuthFormValidator.mapFirebaseAuthError(e), e))
    }
}

suspend fun linkEmailPasswordToCurrentUser(
    password: String,
    confirmPassword: String,
    auth: FirebaseAuth = Firebase.auth
): Result<FirebaseUser> {
    val user = auth.currentUser
        ?: return Result.failure(IllegalStateException("You must be signed in first."))
    val email = user.email?.trim().orEmpty()
    if (email.isBlank()) {
        return Result.failure(IllegalStateException("Current account does not have an email address."))
    }
    AuthFormValidator.validatePassword(password)?.let {
        return Result.failure(IllegalArgumentException(it))
    }
    AuthFormValidator.validateConfirmPassword(password, confirmPassword)?.let {
        return Result.failure(IllegalArgumentException(it))
    }

    return try {
        val credential = EmailAuthProvider.getCredential(email, password)
        val result = user.linkWithCredential(credential).await()
        val linkedUser = result.user ?: user
        runCatching { linkedUser.reload().await() }
        Result.success(linkedUser)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(AuthFormValidator.mapFirebaseAuthError(e, isLinking = true), e))
    }
}

fun linkGoogleToCurrentUser(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    auth: FirebaseAuth = Firebase.auth,
    onLinked: (FirebaseUser) -> Unit,
    onError: (String) -> Unit,
    onCancelled: () -> Unit = {}
) {
    val currentUser = auth.currentUser
    if (currentUser == null) {
        onError("You must be signed in before linking Google.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val activityContext = context as? Activity
    if (activityContext == null) {
        onError("Unable to launch Google account picker from current context")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val result = credentialManager.getCredential(activityContext, request)
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val selectedEmail = googleCred.id.trim()
                val currentEmail = currentUser.email?.trim().orEmpty()
                if (currentEmail.isNotBlank() && selectedEmail.isNotBlank() &&
                    !currentEmail.equals(selectedEmail, ignoreCase = true)
                ) {
                    onError(
                        "Please select the Google account matching $currentEmail so your identity stays verified."
                    )
                    return@launch
                }
                val authCredential = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val linkResult = currentUser.linkWithCredential(authCredential).await()
                val linkedUser = linkResult.user ?: currentUser
                syncGoogleCredentialPhotoIfNeeded(linkedUser, googleCred)
                runCatching { linkedUser.reload().await() }
                onLinked(linkedUser)
            } else {
                onError("Unexpected credential type received")
            }
        } catch (e: GetCredentialCancellationException) {
            onCancelled()
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Link Google failed", e)
            onError(AuthFormValidator.mapFirebaseAuthError(e, isLinking = true))
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
