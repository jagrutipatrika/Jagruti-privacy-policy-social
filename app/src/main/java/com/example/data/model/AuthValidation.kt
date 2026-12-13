package com.example.data.model

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import java.util.Locale

sealed interface UsernameValidationResult {
    data class Valid(
        val username: String,
        val usernameLowercase: String
    ) : UsernameValidationResult

    data class Invalid(val reason: String) : UsernameValidationResult
}

object UsernameValidator {
    const val MIN_LENGTH = 3
    const val MAX_LENGTH = 30

    private val ALLOWED_PATTERN = Regex("^[a-zA-Z0-9_]{$MIN_LENGTH,$MAX_LENGTH}$")

    val RESERVED_USERNAMES: Set<String> = setOf(
        "admin",
        "administrator",
        "root",
        "system",
        "support",
        "null",
        "undefined",
        "anonymous"
    )

    fun normalize(raw: String): String = raw.trim().removePrefix("@")

    fun validate(raw: String): UsernameValidationResult {
        val clean = normalize(raw)
        if (clean.length < MIN_LENGTH) {
            return UsernameValidationResult.Invalid("Username must be at least $MIN_LENGTH characters.")
        }
        if (clean.length > MAX_LENGTH) {
            return UsernameValidationResult.Invalid("Username must be at most $MAX_LENGTH characters.")
        }
        if (clean.any { it.isWhitespace() }) {
            return UsernameValidationResult.Invalid("Username cannot contain spaces.")
        }
        if (!ALLOWED_PATTERN.matches(clean)) {
            return UsernameValidationResult.Invalid(
                "Use only English letters, numbers, and underscores (_)."
            )
        }
        val lower = clean.lowercase(Locale.ROOT)
        if (lower in RESERVED_USERNAMES) {
            return UsernameValidationResult.Invalid("Username '@$clean' is reserved. Choose another.")
        }
        return UsernameValidationResult.Valid(username = clean, usernameLowercase = lower)
    }

    fun fallbackHandleBase(displayName: String): String {
        val cleaned = displayName.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9_]"), "")
            .take(16)
        return if (cleaned.length >= 3 && cleaned !in RESERVED_USERNAMES) cleaned else "writer"
    }
}

object AuthFormValidator {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun validateFullName(raw: String): String? {
        val clean = raw.trim()
        return when {
            clean.length < 2 -> "Full name must be at least 2 characters."
            clean.length > 60 -> "Full name must be 60 characters or fewer."
            else -> null
        }
    }

    fun validateEmail(raw: String): String? {
        val clean = raw.trim()
        return when {
            clean.isBlank() -> "Email address is required."
            clean.length > 160 || !EMAIL_REGEX.matches(clean) -> "Enter a valid email address."
            else -> null
        }
    }

    fun validatePassword(raw: String): String? {
        return when {
            raw.length < 8 -> "Password must be at least 8 characters."
            raw.length > 128 -> "Password must be 128 characters or fewer."
            !raw.any { it.isLetter() } || !raw.any { it.isDigit() } ->
                "Password must include at least one letter and one number."
            else -> null
        }
    }

    fun validateConfirmPassword(password: String, confirmPassword: String): String? {
        return when {
            confirmPassword.isBlank() -> "Please confirm your password."
            password != confirmPassword -> "Passwords do not match."
            else -> null
        }
    }

    fun mapFirebaseAuthError(error: Throwable, isLinking: Boolean = false): String {
        return when (error) {
            is FirebaseAuthWeakPasswordException ->
                error.reason?.takeIf { it.isNotBlank() }
                    ?: "Choose a stronger password (minimum 8 characters with letters and numbers)."
            is FirebaseAuthUserCollisionException -> {
                if (isLinking) {
                    "This sign-in credential is already linked to another Jagruti Patrika account. Separate accounts are never merged automatically."
                } else {
                    "An account already exists for this email (for example via Google Sign-In). Sign in with Google or your existing password first, then link providers in Profile → Account Security."
                }
            }
            is FirebaseAuthInvalidUserException ->
                "No matching account was found or the account has been disabled."
            is FirebaseAuthInvalidCredentialsException -> {
                when (error.errorCode) {
                    "ERROR_INVALID_EMAIL" -> "Please enter a valid email address."
                    "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" ->
                        "Invalid email or password. If you originally registered with Google, sign in with Google and link a password in Profile → Account Security."
                    else -> "Invalid sign-in credentials. Please verify and try again."
                }
            }
            is FirebaseAuthRecentLoginRequiredException ->
                "For your security, please sign in again before linking or updating credentials."
            is FirebaseTooManyRequestsException ->
                "Too many attempts. Please wait a moment and try again."
            is FirebaseNetworkException ->
                "Network connection unavailable. Check your internet and try again."
            is FirebaseAuthException -> {
                when (error.errorCode) {
                    "ERROR_OPERATION_NOT_ALLOWED" ->
                        "Email/Password sign-in is not yet enabled in Firebase Console Authentication settings."
                    "ERROR_PROVIDER_ALREADY_LINKED" ->
                        "This sign-in method is already linked to your account."
                    "ERROR_CREDENTIAL_ALREADY_IN_USE" ->
                        "This credential is already linked to a different account."
                    else -> error.localizedMessage ?: "Authentication failed. Please try again."
                }
            }
            else -> error.localizedMessage ?: "Unable to complete authentication."
        }
    }
}
