package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.firestore.unwrapFirestoreException
import com.example.data.model.AdminMember
import com.example.data.model.AdminNotification
import com.example.data.model.AuthFormValidator
import com.example.data.model.AuthorProfile
import com.example.data.model.BlockedUser
import com.example.data.model.BookmarkItem
import com.example.data.model.ConsentRecord
import com.example.data.model.ConsentStatus
import com.example.data.model.Conversation
import com.example.data.model.DefaultAvatarType
import com.example.data.model.DirectMessage
import com.example.data.model.FollowRelation
import com.example.data.model.FollowerRelation
import com.example.data.model.LegalDocType
import com.example.data.model.LegalDocument
import com.example.data.model.LegalDocumentRevision
import com.example.data.model.LegalDocumentsCatalog
import com.example.data.model.LiteraryComment
import com.example.data.model.LiteraryPost
import com.example.data.model.ModerationReport
import com.example.data.model.NotificationPreferences
import com.example.data.model.PostType
import com.example.data.model.ProfilePictureResolver
import com.example.data.model.ResolvedLegalDocuments
import com.example.data.model.UserDeviceToken
import com.example.data.model.UserNotificationState
import com.example.data.model.UserReport
import com.example.data.model.UserSafetyState
import com.example.data.model.UsernameValidationResult
import com.example.data.model.UsernameValidator
import com.example.data.model.buildNotificationPreviewText
import com.example.data.model.canonicalConversationId
import com.example.data.model.evaluateConsentRequirement
import com.example.util.ImageCodec
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.storage
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class UsernameAlreadyTakenException(message: String) : IllegalStateException(message)
class ConsentRequiredException(message: String) : IllegalStateException(message)

class LiteraryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val storage: FirebaseStorage? = null
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        Firebase.auth,
        Firebase.storage
    )

    internal val firestoreDb: FirebaseFirestore get() = db
    internal val firebaseAuth: FirebaseAuth get() = auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

    private suspend fun isBlockedPair(uidA: String, uidB: String): Boolean {
        if (uidA.isBlank() || uidB.isBlank() || uidA == uidB) return false
        return runCatching {
            val aBlockedB = db.collection("users").document(uidA).collection("blocked").document(uidB).get().await().exists()
            if (aBlockedB) return@runCatching true
            db.collection("users").document(uidB).collection("blocked").document(uidA).get().await().exists()
        }.getOrDefault(false)
    }

    private suspend fun fetchSafetyState(uid: String): UserSafetyState? =
        runCatching {
            val snap = db.collection("users").document(uid).collection("safetyState").document("current").get().await()
            if (!snap.exists()) null
            else UserSafetyState(
                id = snap.id,
                userId = snap.getString("userId") ?: uid,
                accountStatus = snap.getString("accountStatus") ?: "active",
                publishingRestrictedUntil = snap.getTimestamp("publishingRestrictedUntil"),
                messagingRestrictedUntil = snap.getTimestamp("messagingRestrictedUntil"),
                suspendedUntil = snap.getTimestamp("suspendedUntil"),
                isTerminated = snap.getBoolean("isTerminated") ?: false,
                warningCount = snap.getLong("warningCount") ?: 0L,
                activeReason = snap.getString("activeReason") ?: "",
                lastActionId = snap.getString("lastActionId") ?: "",
                updatedBy = snap.getString("updatedBy") ?: ""
            )
        }.getOrNull()

    private suspend fun checkPublishingSafetyOrFailure(uid: String): IllegalStateException? {
        val state = fetchSafetyState(uid) ?: return null
        return when {
            state.isCurrentlyTerminated() ->
                IllegalStateException("Your account has been permanently terminated and cannot publish or comment.")
            state.isCurrentlySuspended() ->
                IllegalStateException("Your account is currently suspended and cannot publish or comment. View Account Safety to appeal.")
            state.isPublishingBlocked() ->
                IllegalStateException("Your publishing and commenting privileges are temporarily restricted. View Account Safety for details.")
            else -> null
        }
    }

    private suspend fun checkMessagingSafetyOrFailure(uid: String): IllegalStateException? {
        val state = fetchSafetyState(uid) ?: return null
        return when {
            state.isCurrentlyTerminated() ->
                IllegalStateException("Your account has been permanently terminated and cannot send messages.")
            state.isCurrentlySuspended() ->
                IllegalStateException("Your account is currently suspended from messaging. View Account Safety to appeal.")
            state.isMessagingBlocked() ->
                IllegalStateException("Your messaging privileges are temporarily restricted. View Account Safety for details.")
            else -> null
        }
    }

    private fun sanitizeHttpPhotoUrl(rawUrl: String?): String {
        val trimmed = rawUrl?.trim().orEmpty()
        return if ((trimmed.startsWith("https://") || trimmed.startsWith("http://")) && trimmed.length <= 2048) {
            trimmed
        } else {
            ""
        }
    }

    private fun normalizeProviders(providers: List<String>): List<String> =
        providers.map { it.trim() }
            .filter { it.isNotBlank() && it != "firebase" }
            .distinct()
            .take(5)

    suspend fun checkUsernameAvailability(
        rawUsername: String,
        currentUid: String? = auth.currentUser?.uid
    ): Result<Boolean> {
        val validation = UsernameValidator.validate(rawUsername)
        if (validation is UsernameValidationResult.Invalid) {
            return Result.failure(IllegalArgumentException(validation.reason))
        }
        val valid = validation as UsernameValidationResult.Valid
        val unameRef = db.collection("usernames").document(valid.usernameLowercase)
        return try {
            val snap = unameRef.get().await()
            val available = !snap.exists() || (currentUid != null && snap.getString("uid") == currentUid)
            Result.success(available)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, unameRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun registerAuthorProfileWithUsername(
        fullName: String,
        rawUsername: String,
        email: String,
        authProviders: List<String> = listOf("password"),
        emailVerified: Boolean = auth.currentUser?.isEmailVerified == true,
        defaultAvatarType: DefaultAvatarType = DefaultAvatarType.NONE,
        optionalPhotoBytes: ByteArray? = null
    ): Result<AuthorProfile> {
        val uid = requireUserId()
        val nameErr = AuthFormValidator.validateFullName(fullName)
        if (nameErr != null) {
            return Result.failure(IllegalArgumentException(nameErr))
        }
        val validation = UsernameValidator.validate(rawUsername)
        if (validation is UsernameValidationResult.Invalid) {
            return Result.failure(IllegalArgumentException(validation.reason))
        }
        val validUsername = validation as UsernameValidationResult.Valid
        val cleanName = fullName.trim().take(60)
        val safeEmail = email.trim().take(160)
        val cleanProviders = normalizeProviders(authProviders).ifEmpty { listOf("password") }

        val authorRef = db.collection("authors").document(uid)
        val unameRef = db.collection("usernames").document(validUsername.usernameLowercase)
        val privateRef = db.collection("users").document(uid).collection("private").document("info")

        return try {
            db.runTransaction { tx ->
                val unameSnap = tx.get(unameRef)
                val authorSnap = tx.get(authorRef)
                val privateSnap = tx.get(privateRef)

                if (unameSnap.exists() && unameSnap.getString("uid") != uid) {
                    throw UsernameAlreadyTakenException(
                        "Username '@${validUsername.username}' is already taken. Please choose another."
                    )
                }

                if (!unameSnap.exists()) {
                    tx.set(
                        unameRef,
                        mapOf(
                            "uid" to uid,
                            "username" to validUsername.username,
                            "usernameLowercase" to validUsername.usernameLowercase,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                // Preserve existing author document if already present (never overwrite existing stats/works/verification)
                if (!authorSnap.exists()) {
                    tx.set(
                        authorRef,
                        mapOf(
                            "uid" to uid,
                            "authorId" to uid,
                            "displayName" to cleanName,
                            "odiaName" to "",
                            "handle" to validUsername.username,
                            "usernameLowercase" to validUsername.usernameLowercase,
                            "accountStatus" to "active",
                            "usernameConfirmed" to true,
                            "authProviders" to cleanProviders,
                            "role" to "Poet",
                            "bio" to "Sharing literature, poetry, and stories on Jagruti Patrika.",
                            "location" to "Odisha",
                            "photoUrl" to "",
                            "profilePictureUrl" to "",
                            "profilePictureStoragePath" to "",
                            "googlePhotoUrl" to "",
                            "defaultAvatarType" to defaultAvatarType.code,
                            "followerCount" to 0L,
                            "followingCount" to 0L,
                            "postsCount" to 0L,
                            "isPublic" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (!privateSnap.exists()) {
                    tx.set(
                        privateRef,
                        mapOf(
                            "userId" to uid,
                            "email" to safeEmail,
                            "emailVerified" to emailVerified,
                            "authProviders" to cleanProviders,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.update(
                        privateRef,
                        mapOf(
                            "email" to safeEmail,
                            "emailVerified" to emailVerified,
                            "authProviders" to cleanProviders,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            if (optionalPhotoBytes != null && optionalPhotoBytes.isNotEmpty()) {
                // Best-effort upload after user & username transaction succeeds
                uploadAndSetProfilePhoto(optionalPhotoBytes)
            }

            val created = authorRef.get().await().toObject(
                AuthorProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: AuthorProfile(
                id = uid,
                uid = uid,
                authorId = uid,
                displayName = cleanName,
                handle = validUsername.username,
                usernameLowercase = validUsername.usernameLowercase,
                accountStatus = "active",
                usernameConfirmed = true,
                authProviders = cleanProviders,
                role = "Poet",
                bio = "Sharing literature, poetry, and stories on Jagruti Patrika.",
                location = "Odisha",
                defaultAvatarType = defaultAvatarType.code
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, authorRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun ensureAuthorProfileAndPrivateInfo(
        displayName: String?,
        email: String?,
        authPhotoUrl: String? = null,
        autoSyncEmailPhoto: Boolean = true,
        authProviders: List<String> = auth.currentUser?.providerData?.map { it.providerId }.orEmpty(),
        emailVerified: Boolean = auth.currentUser?.isEmailVerified == true,
        requireUsernameConfirmationIfNew: Boolean = false
    ): Result<AuthorProfile> {
        val uid = requireUserId()
        val authorRef = db.collection("authors").document(uid)
        val privateRef = db.collection("users").document(uid).collection("private").document("info")
        val cleanProviders = normalizeProviders(authProviders)
        val googleProviderPhoto = auth.currentUser?.providerData
            ?.firstOrNull { it.providerId == "google.com" }
            ?.photoUrl?.toString()
        val resolvedGooglePhotoUrl = sanitizeHttpPhotoUrl(
            authPhotoUrl
                ?: googleProviderPhoto
                ?: if ("google.com" in cleanProviders) auth.currentUser?.photoUrl?.toString() else null
        )
        return try {
            val existingAuthor = authorRef.get().await()
            val profile = if (existingAuthor.exists()) {
                var loaded = existingAuthor.toObject(
                    AuthorProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: AuthorProfile(id = uid, uid = uid, authorId = uid)

                val updates = mutableMapOf<String, Any>()
                if (loaded.uid.isBlank()) {
                    updates["uid"] = uid
                    loaded = loaded.copy(uid = uid)
                }

                // Preserve existing custom uploaded photo on legacy docs before setting Google photo
                if (loaded.profilePictureUrl.isBlank() &&
                    loaded.photoUrl.contains("firebasestorage.googleapis.com", ignoreCase = true)
                ) {
                    updates["profilePictureUrl"] = loaded.photoUrl
                    loaded = loaded.copy(profilePictureUrl = loaded.photoUrl)
                }

                val hasCustomPhoto = loaded.profilePictureUrl.isNotBlank() ||
                    loaded.profilePictureStoragePath.isNotBlank() ||
                    (loaded.photoUrl.isNotBlank() &&
                        loaded.photoUrl != loaded.googlePhotoUrl &&
                        !loaded.photoUrl.contains("googleusercontent.com", ignoreCase = true))

                if (autoSyncEmailPhoto && resolvedGooglePhotoUrl.isNotBlank()) {
                    if (loaded.googlePhotoUrl != resolvedGooglePhotoUrl) {
                        updates["googlePhotoUrl"] = resolvedGooglePhotoUrl
                        loaded = loaded.copy(googlePhotoUrl = resolvedGooglePhotoUrl)
                    }
                    if (!hasCustomPhoto && loaded.photoUrl.isBlank()) {
                        updates["photoUrl"] = resolvedGooglePhotoUrl
                        loaded = loaded.copy(photoUrl = resolvedGooglePhotoUrl)
                    }
                }

                // Backfill username reservation silently for legacy accounts if valid and unclaimed
                val existingValidation = UsernameValidator.validate(loaded.handle)
                if (existingValidation is UsernameValidationResult.Valid) {
                    val lower = existingValidation.usernameLowercase
                    val unameRef = db.collection("usernames").document(lower)
                    val claimedForMe = runCatching {
                        db.runTransaction { tx ->
                            val snap = tx.get(unameRef)
                            if (!snap.exists()) {
                                tx.set(
                                    unameRef,
                                    mapOf(
                                        "uid" to uid,
                                        "username" to existingValidation.username,
                                        "usernameLowercase" to lower,
                                        "createdAt" to FieldValue.serverTimestamp(),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                                true
                            } else {
                                snap.getString("uid") == uid
                            }
                        }.await()
                    }.getOrDefault(false)
                    if (claimedForMe && loaded.usernameLowercase != lower) {
                        updates["usernameLowercase"] = lower
                        loaded = loaded.copy(usernameLowercase = lower)
                    }
                }

                if (cleanProviders.isNotEmpty() && loaded.authProviders != cleanProviders) {
                    updates["authProviders"] = cleanProviders
                    loaded = loaded.copy(authProviders = cleanProviders)
                }
                if (loaded.accountStatus.isBlank()) {
                    updates["accountStatus"] = "active"
                    loaded = loaded.copy(accountStatus = "active")
                }

                if (updates.isNotEmpty()) {
                    updates["updatedAt"] = FieldValue.serverTimestamp()
                    authorRef.update(updates).await()
                }
                loaded
            } else {
                val safeName = displayName?.trim()?.takeIf { it.length >= 2 } ?: "Odia Writer"
                val baseHandle = UsernameValidator.fallbackHandleBase(safeName)
                val uidSuffix = uid.replace(Regex("[^a-zA-Z0-9_]"), "").lowercase(Locale.ROOT)
                val candidates = listOf(
                    "${baseHandle}_${uidSuffix.take(4).ifBlank { "1" }}",
                    "${baseHandle}_${uidSuffix.take(8).ifBlank { "12" }}",
                    "writer_${uidSuffix.take(10).ifBlank { System.currentTimeMillis().toString().takeLast(6) }}"
                ).map { it.take(UsernameValidator.MAX_LENGTH) }

                val initialGooglePhoto = if (autoSyncEmailPhoto) resolvedGooglePhotoUrl else ""
                var chosenHandle = candidates.first()
                for (candidate in candidates) {
                    val lower = candidate.lowercase(Locale.ROOT)
                    val unameRef = db.collection("usernames").document(lower)
                    val success = runCatching {
                        db.runTransaction { tx ->
                            val unameSnap = tx.get(unameRef)
                            if (unameSnap.exists() && unameSnap.getString("uid") != uid) {
                                throw UsernameAlreadyTakenException("Candidate @$candidate taken")
                            }
                            if (!unameSnap.exists()) {
                                tx.set(
                                    unameRef,
                                    mapOf(
                                        "uid" to uid,
                                        "username" to candidate,
                                        "usernameLowercase" to lower,
                                        "createdAt" to FieldValue.serverTimestamp(),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                            val payload = buildMap<String, Any> {
                                put("uid", uid)
                                put("authorId", uid)
                                put("displayName", safeName.take(60))
                                put("odiaName", "")
                                put("handle", candidate)
                                put("usernameLowercase", lower)
                                put("accountStatus", "active")
                                put("usernameConfirmed", !requireUsernameConfirmationIfNew)
                                if (cleanProviders.isNotEmpty()) {
                                    put("authProviders", cleanProviders)
                                }
                                put("role", "Poet")
                                put("bio", "Sharing literature, poetry, and stories on Jagruti Patrika.")
                                put("location", "Odisha")
                                put("photoUrl", initialGooglePhoto)
                                put("profilePictureUrl", "")
                                put("profilePictureStoragePath", "")
                                put("googlePhotoUrl", initialGooglePhoto)
                                put("defaultAvatarType", DefaultAvatarType.NONE.code)
                                put("followerCount", 0L)
                                put("followingCount", 0L)
                                put("postsCount", 0L)
                                put("isPublic", true)
                                put("createdAt", FieldValue.serverTimestamp())
                                put("updatedAt", FieldValue.serverTimestamp())
                            }
                            tx.set(authorRef, payload)
                        }.await()
                        true
                    }.getOrElse { err ->
                        if (err is UsernameAlreadyTakenException) false else throw err
                    }
                    if (success) {
                        chosenHandle = candidate
                        break
                    }
                }

                authorRef.get().await().toObject(
                    AuthorProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: AuthorProfile(
                    id = uid,
                    uid = uid,
                    authorId = uid,
                    displayName = safeName,
                    handle = chosenHandle,
                    usernameLowercase = chosenHandle.lowercase(Locale.ROOT),
                    accountStatus = "active",
                    usernameConfirmed = !requireUsernameConfirmationIfNew,
                    authProviders = cleanProviders,
                    role = "Poet",
                    bio = "Sharing literature, poetry, and stories on Jagruti Patrika.",
                    location = "Odisha",
                    photoUrl = initialGooglePhoto,
                    googlePhotoUrl = initialGooglePhoto,
                    defaultAvatarType = DefaultAvatarType.NONE.code
                )
            }

            val privateSnap = privateRef.get().await()
            val safeEmail = (email ?: "").trim().take(160)
            if (!privateSnap.exists()) {
                val privatePayload = buildMap<String, Any> {
                    put("userId", uid)
                    put("email", safeEmail)
                    put("emailVerified", emailVerified)
                    if (cleanProviders.isNotEmpty()) {
                        put("authProviders", cleanProviders)
                    }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                privateRef.set(privatePayload).await()
            } else {
                val privateUpdates = mutableMapOf<String, Any>()
                if (safeEmail.isNotBlank() && privateSnap.getString("email") != safeEmail) {
                    privateUpdates["email"] = safeEmail
                }
                if (privateSnap.getBoolean("emailVerified") != emailVerified) {
                    privateUpdates["emailVerified"] = emailVerified
                }
                if (cleanProviders.isNotEmpty() && privateSnap.get("authProviders") != cleanProviders) {
                    privateUpdates["authProviders"] = cleanProviders
                }
                if (privateUpdates.isNotEmpty()) {
                    privateUpdates["updatedAt"] = FieldValue.serverTimestamp()
                    privateRef.update(privateUpdates).await()
                }
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, authorRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun syncLinkedProvidersToProfile(
        authProviders: List<String>,
        email: String?,
        emailVerified: Boolean,
        googlePhotoUrl: String? = null
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanProviders = normalizeProviders(authProviders)
        val authorRef = db.collection("authors").document(uid)
        val privateRef = db.collection("users").document(uid).collection("private").document("info")
        val safeEmail = (email ?: "").trim().take(160)
        val cleanGooglePhoto = sanitizeHttpPhotoUrl(googlePhotoUrl)
        return try {
            val authorSnap = authorRef.get().await()
            if (authorSnap.exists()) {
                val updates = mutableMapOf<String, Any>()
                if (cleanProviders.isNotEmpty()) {
                    updates["authProviders"] = cleanProviders
                }
                if (cleanGooglePhoto.isNotBlank()) {
                    val currentCustom = sanitizeHttpPhotoUrl(authorSnap.getString("profilePictureUrl"))
                    val currentGoogle = sanitizeHttpPhotoUrl(authorSnap.getString("googlePhotoUrl"))
                    if (currentGoogle != cleanGooglePhoto) {
                        updates["googlePhotoUrl"] = cleanGooglePhoto
                    }
                    if (currentCustom.isBlank() && sanitizeHttpPhotoUrl(authorSnap.getString("photoUrl")).isBlank()) {
                        updates["photoUrl"] = cleanGooglePhoto
                    }
                }
                if (updates.isNotEmpty()) {
                    updates["updatedAt"] = FieldValue.serverTimestamp()
                    authorRef.update(updates).await()
                }
            }
            val privateSnap = privateRef.get().await()
            if (privateSnap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "emailVerified" to emailVerified,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeEmail.isNotBlank()) updates["email"] = safeEmail
                if (cleanProviders.isNotEmpty()) updates["authProviders"] = cleanProviders
                privateRef.update(updates).await()
            } else {
                privateRef.set(
                    buildMap<String, Any> {
                        put("userId", uid)
                        put("email", safeEmail)
                        put("emailVerified", emailVerified)
                        if (cleanProviders.isNotEmpty()) put("authProviders", cleanProviders)
                        put("createdAt", FieldValue.serverTimestamp())
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, authorRef.path, auth)
            Result.failure(e)
        }
    }

    fun observeAuthorProfile(authorId: String): Flow<AuthorProfile?> = flow {
        requireUserId()
        val docRef = db.collection("authors").document(authorId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            AuthorProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, docRef.path)
                    throw error
                }
        )
    }

    fun observeAuthorsDirectory(): Flow<List<AuthorProfile>> = flow {
        requireUserId()
        val path = "authors"
        emitAll(
            db.collection(path)
                .whereEqualTo("isPublic", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AuthorProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.followerCount }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun updateAuthorProfile(
        displayName: String,
        odiaName: String,
        handle: String,
        role: String,
        bio: String,
        location: String,
        confirmUsername: Boolean = true
    ): Result<Unit> {
        val uid = requireUserId()
        val nameErr = AuthFormValidator.validateFullName(displayName)
        if (nameErr != null) {
            return Result.failure(IllegalArgumentException(nameErr))
        }
        val validation = UsernameValidator.validate(handle)
        if (validation is UsernameValidationResult.Invalid) {
            return Result.failure(IllegalArgumentException(validation.reason))
        }
        val validUsername = validation as UsernameValidationResult.Valid

        val docRef = db.collection("authors").document(uid)
        val newUnameRef = db.collection("usernames").document(validUsername.usernameLowercase)
        val cleanName = displayName.trim().take(60)
        return try {
            db.runTransaction { tx ->
                // All reads MUST come before any writes
                val authorSnap = tx.get(docRef)
                val existingLower = authorSnap.getString("usernameLowercase")
                    ?.takeIf { it.isNotBlank() }
                    ?: authorSnap.getString("handle")?.trim()?.removePrefix("@")?.lowercase(Locale.ROOT)
                        ?.takeIf { UsernameValidator.validate(it) is UsernameValidationResult.Valid }

                val newUnameSnap = tx.get(newUnameRef)
                val oldUnameRef = if (existingLower != null && existingLower != validUsername.usernameLowercase) {
                    db.collection("usernames").document(existingLower)
                } else {
                    null
                }
                val oldUnameSnap = oldUnameRef?.let { tx.get(it) }

                if (newUnameSnap.exists() && newUnameSnap.getString("uid") != uid) {
                    throw UsernameAlreadyTakenException(
                        "Username '@${validUsername.username}' is already taken. Please choose another."
                    )
                }

                // Release old username reservation if changing handle
                if (oldUnameRef != null && oldUnameSnap != null && oldUnameSnap.exists() && oldUnameSnap.getString("uid") == uid) {
                    tx.delete(oldUnameRef)
                }

                if (!newUnameSnap.exists()) {
                    tx.set(
                        newUnameRef,
                        mapOf(
                            "uid" to uid,
                            "username" to validUsername.username,
                            "usernameLowercase" to validUsername.usernameLowercase,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else if (newUnameSnap.getString("username") != validUsername.username) {
                    tx.update(
                        newUnameRef,
                        mapOf(
                            "username" to validUsername.username,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val authorUpdates = buildMap<String, Any> {
                    put("displayName", cleanName)
                    put("odiaName", odiaName.trim().take(60))
                    put("handle", validUsername.username)
                    put("usernameLowercase", validUsername.usernameLowercase)
                    if (confirmUsername) {
                        put("usernameConfirmed", true)
                    }
                    put("role", role)
                    put("bio", bio.trim().take(300))
                    put("location", location.trim().take(80))
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                tx.update(docRef, authorUpdates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun uploadAndSetProfilePhoto(
        jpegBytes: ByteArray,
        onStageChange: (String) -> Unit = {}
    ): Result<String> {
        val uid = requireUserId()
        ImageCodec.validateProfileImageFormatAndSize(jpegBytes, "image/jpeg")?.let { validationErr ->
            return Result.failure(IllegalArgumentException(validationErr))
        }
        val firebaseStorage = storage
            ?: return Result.failure(IllegalStateException("Firebase Storage is not configured."))
        val userFolderRef = firebaseStorage.reference.child("profile_pictures/$uid")
        val fileName = "avatar_${System.currentTimeMillis()}.jpg"
        val storagePath = "profile_pictures/$uid/$fileName"
        val avatarRef = userFolderRef.child(fileName)
        val docRef = db.collection("authors").document(uid)

        return try {
            // Ensure existing /authors/{uid} document exists before updating (never overwriting existing data)
            var authorSnap = docRef.get().await()
            if (!authorSnap.exists()) {
                ensureAuthorProfileAndPrivateInfo(
                    displayName = auth.currentUser?.displayName,
                    email = auth.currentUser?.email
                ).getOrThrow()
                authorSnap = docRef.get().await()
            }
            val oldStoragePath = authorSnap.getString("profilePictureStoragePath").orEmpty().trim()

            onStageChange("Uploading photo to Firebase Storage...")
            val metadata = storageMetadata {
                contentType = "image/jpeg"
                cacheControl = "public, max-age=86400"
            }
            avatarRef.putBytes(jpegBytes, metadata).await()

            onStageChange("Retrieving image URL...")
            val downloadUrl = avatarRef.downloadUrl.await().toString().trim()
            if (downloadUrl.isBlank() ||
                !(downloadUrl.startsWith("https://") || downloadUrl.startsWith("http://")) ||
                downloadUrl.length > 2048
            ) {
                runCatching { avatarRef.delete().await() }
                return Result.failure(
                    IllegalStateException("Firebase Storage did not return a valid public image URL.")
                )
            }

            onStageChange("Saving photo URL to your profile...")
            try {
                docRef.update(
                    mapOf(
                        "uid" to uid,
                        "profilePictureUrl" to downloadUrl,
                        "profilePictureStoragePath" to storagePath,
                        "photoUrl" to downloadUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (firestoreErr: Exception) {
                // Roll back newly uploaded orphan file so Storage & Firestore never diverge silently
                if (firestoreErr !is CancellationException) {
                    runCatching { avatarRef.delete().await() }
                }
                throw firestoreErr
            }

            // Clean up replaced image(s) only AFTER the new URL is saved in Firestore
            if (oldStoragePath.isNotBlank() && oldStoragePath != storagePath) {
                runCatching { firebaseStorage.reference.child(oldStoragePath).delete().await() }
            }
            runCatching {
                val listResult = userFolderRef.listAll().await()
                listResult.items.filter { it.name != fileName }.forEach { oldRef ->
                    runCatching { oldRef.delete().await() }
                }
            }

            Result.success(downloadUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: StorageException) {
            val message = when {
                e.errorCode == StorageException.ERROR_NOT_AUTHORIZED || e.httpResultCode == 403 ->
                    "Storage permission denied (403). Please publish storage.rules for /profile_pictures/{userId}/ in Firebase Console."
                e.errorCode == StorageException.ERROR_BUCKET_NOT_FOUND ||
                    e.errorCode == StorageException.ERROR_PROJECT_NOT_FOUND ||
                    e.httpResultCode == 404 ->
                    "Firebase Storage is not initialized for this project (404). Enable Storage in Firebase Console and publish storage.rules."
                e.errorCode == StorageException.ERROR_RETRY_LIMIT_EXCEEDED ->
                    "Network timeout uploading profile photo. Please check your connection and try again."
                else -> e.localizedMessage ?: "Failed to upload profile picture to Firebase Storage."
            }
            Result.failure(IllegalStateException(message, e))
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun selectDefaultAvatar(avatarType: DefaultAvatarType): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("authors").document(uid)
        return try {
            val authorSnap = docRef.get().await()
            if (!authorSnap.exists()) {
                ensureAuthorProfileAndPrivateInfo(
                    displayName = auth.currentUser?.displayName,
                    email = auth.currentUser?.email
                ).getOrThrow()
            }
            docRef.update(
                mapOf(
                    "uid" to uid,
                    "defaultAvatarType" to avatarType.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun updateAuthorPhotoUrl(photoUrl: String): Result<Unit> {
        val uid = requireUserId()
        val trimmed = photoUrl.trim()
        if (trimmed.isNotEmpty() &&
            (!(trimmed.startsWith("https://") || trimmed.startsWith("http://")) || trimmed.length > 2048)
        ) {
            return Result.failure(IllegalArgumentException("Profile photo URL must be a valid HTTPS Storage URL."))
        }
        val docRef = db.collection("authors").document(uid)
        return try {
            var authorSnap = docRef.get().await()
            if (!authorSnap.exists()) {
                ensureAuthorProfileAndPrivateInfo(
                    displayName = auth.currentUser?.displayName,
                    email = auth.currentUser?.email
                ).getOrThrow()
                authorSnap = docRef.get().await()
            }
            val existingGoogle = sanitizeHttpPhotoUrl(authorSnap.getString("googlePhotoUrl"))
            val updates = mutableMapOf<String, Any>(
                "uid" to uid,
                "photoUrl" to trimmed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (trimmed.isEmpty()) {
                updates["profilePictureUrl"] = ""
                updates["profilePictureStoragePath"] = ""
            } else if (trimmed == existingGoogle || trimmed.contains("googleusercontent.com", ignoreCase = true)) {
                updates["googlePhotoUrl"] = trimmed
                updates["profilePictureUrl"] = ""
                updates["profilePictureStoragePath"] = ""
            } else {
                updates["profilePictureUrl"] = trimmed
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun removeProfilePhoto(onStageChange: (String) -> Unit = {}): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("authors").document(uid)
        return try {
            val authorSnap = docRef.get().await()
            val storedPath = if (authorSnap.exists()) {
                authorSnap.getString("profilePictureStoragePath").orEmpty().trim()
            } else ""
            val existingGooglePhoto = if (authorSnap.exists()) {
                sanitizeHttpPhotoUrl(authorSnap.getString("googlePhotoUrl"))
            } else ""
            val hadCustomPhoto = if (authorSnap.exists()) {
                sanitizeHttpPhotoUrl(authorSnap.getString("profilePictureUrl")).isNotBlank() ||
                    storedPath.isNotBlank() ||
                    (sanitizeHttpPhotoUrl(authorSnap.getString("photoUrl")).let { legacy ->
                        legacy.isNotBlank() && legacy != existingGooglePhoto
                    })
            } else false

            if (storage != null) {
                onStageChange("Removing custom photo from storage...")
                if (storedPath.isNotBlank()) {
                    try {
                        storage.reference.child(storedPath).delete().await()
                    } catch (se: StorageException) {
                        if (se.errorCode != StorageException.ERROR_OBJECT_NOT_FOUND &&
                            se.errorCode != StorageException.ERROR_BUCKET_NOT_FOUND &&
                            se.httpResultCode != 404
                        ) {
                            throw se
                        }
                    }
                }
                val userFolderRef = storage.reference.child("profile_pictures/$uid")
                val listAttempt = runCatching { userFolderRef.listAll().await() }
                if (listAttempt.isSuccess) {
                    listAttempt.getOrThrow().items.forEach { itemRef ->
                        try {
                            itemRef.delete().await()
                        } catch (se: StorageException) {
                            if (se.errorCode != StorageException.ERROR_OBJECT_NOT_FOUND &&
                                se.errorCode != StorageException.ERROR_BUCKET_NOT_FOUND &&
                                se.httpResultCode != 404
                            ) {
                                throw se
                            }
                        }
                    }
                } else if (storedPath.isBlank()) {
                    try {
                        userFolderRef.child("avatar.jpg").delete().await()
                    } catch (se: StorageException) {
                        if (se.errorCode != StorageException.ERROR_OBJECT_NOT_FOUND &&
                            se.errorCode != StorageException.ERROR_BUCKET_NOT_FOUND &&
                            se.httpResultCode != 404
                        ) {
                            throw se
                        }
                    }
                }
            }
            onStageChange("Updating profile...")
            if (authorSnap.exists()) {
                // Removing a custom picture restores Google photo if present; if none existed, clears photoUrl cleanly
                val restoredPhotoUrl = if (hadCustomPhoto) existingGooglePhoto else ""
                docRef.update(
                    mapOf(
                        "uid" to uid,
                        "profilePictureUrl" to "",
                        "profilePictureStoragePath" to "",
                        "photoUrl" to restoredPhotoUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: StorageException) {
            val message = when {
                e.errorCode == StorageException.ERROR_NOT_AUTHORIZED || e.httpResultCode == 403 ->
                    "Storage permission denied while removing profile picture."
                else -> e.localizedMessage ?: "Failed to remove profile picture from storage."
            }
            Result.failure(IllegalStateException(message, e))
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
            Result.failure(e)
        }
    }

    fun observePublishedPosts(): Flow<List<LiteraryPost>> = flow {
        requireUserId()
        val path = "posts"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", "published")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LiteraryPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAuthorPosts(authorId: String): Flow<List<LiteraryPost>> = flow {
        requireUserId()
        val path = "posts"
        val query = db.collection(path)
            .whereEqualTo("authorId", authorId)
            .whereEqualTo("status", "published")
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LiteraryPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .filter { it.id.isNotBlank() && it.authorId == authorId && it.status == "published" }
                        .distinctBy { it.id }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observePost(postId: String): Flow<LiteraryPost?> = flow {
        requireUserId()
        val docRef = db.collection("posts").document(postId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            LiteraryPost::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, docRef.path)
                    throw error
                }
        )
    }

    suspend fun publishPost(
        author: AuthorProfile,
        postType: String,
        category: String,
        language: String,
        title: String,
        body: String,
        tags: List<String>,
        imageBase64: String? = null,
        status: String = "published",
        announcementType: String = "",
        isAdminAnnouncement: Boolean = false,
        notifyAllAuthors: Boolean = false
    ): Result<String> {
        val uid = requireUserId()
        val consentCheck = checkConsentOrFailure()
        if (consentCheck != null) return Result.failure(consentCheck)
        val safetyCheck = checkPublishingSafetyOrFailure(uid)
        if (safetyCheck != null) return Result.failure(safetyCheck)
        if (!imageBase64.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Image attachments are not permitted in literary posts."))
        }
        if (postType !in PostType.creatableCodes) {
            return Result.failure(IllegalArgumentException("Only text-based literary formats (Poetry, Story, Article, Text) are permitted."))
        }
        val cleanTitle = title.trim().take(160)
        val cleanBody = body.trim().take(20000)
        if (cleanBody.isEmpty()) {
            return Result.failure(IllegalArgumentException("Literary text body is required."))
        }
        if (postType in PostType.titleRequiredCodes && cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("A title is required for poetry, stories, and articles."))
        }
        val docRef = db.collection("posts").document()
        val wordCount = cleanBody.split(Regex("\\s+")).filter { it.isNotBlank() }.size
        val readingMinutes = maxOf(1L, ((wordCount + 149) / 150).toLong()).coerceAtMost(180L)
        val cleanTags = tags.map { it.trim().take(32) }.filter { it.isNotBlank() }.take(5)
        val cleanAnnouncementType = announcementType.trim().take(60)
        val shouldTriggerBroadcast = status == "published" && notifyAllAuthors

        val payload = buildMap<String, Any> {
            put("authorId", uid)
            put("authorName", author.displayName.ifBlank { "Odia Writer" }.take(60))
            put("authorHandle", author.handle.ifBlank { "writer" }.take(40))
            put("authorRole", author.role.ifBlank { "Poet" }.take(40))
            put("postType", postType)
            put("category", category.take(60))
            put("language", language)
            put("title", cleanTitle)
            put("body", body.trimEnd().take(20000))
            put("tags", cleanTags)
            put("readingMinutes", readingMinutes)
            put("appreciationCount", 0L)
            put("commentCount", 0L)
            put("status", status)
            if (cleanAnnouncementType.isNotEmpty()) {
                put("announcementType", cleanAnnouncementType)
            }
            if (isAdminAnnouncement) {
                put("isAdminAnnouncement", true)
            }
            if (shouldTriggerBroadcast) {
                put("notifyAllAuthors", true)
                put("notificationTriggered", true)
            }
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }

        return try {
            val authorRef = db.collection("authors").document(uid)
            val authorSnap = authorRef.get().await()
            val batch = db.batch()
            batch.set(docRef, payload)
            if (status == "published" && authorSnap.exists()) {
                val currentPostsCount = authorSnap.getLong("postsCount") ?: 0L
                batch.update(
                    authorRef,
                    mapOf(
                        "postsCount" to currentPostsCount + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (shouldTriggerBroadcast) {
                val notifRef = db.collection("adminNotifications").document(docRef.id)
                batch.set(
                    notifRef,
                    buildAdminNotificationPayload(
                        postId = docRef.id,
                        authorId = uid,
                        authorName = author.displayName.ifBlank { "Jagruti Patrika Admin" },
                        announcementType = cleanAnnouncementType.ifBlank { category.ifBlank { "Announcement" } },
                        postType = postType,
                        postTitle = cleanTitle.ifBlank { cleanBody.take(60) },
                        previewText = buildNotificationPreviewText(cleanTitle, cleanBody)
                    )
                )
            }
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
            Result.failure(e)
        }
    }

    private fun buildAdminNotificationPayload(
        postId: String,
        authorId: String,
        authorName: String,
        announcementType: String,
        postType: String,
        postTitle: String,
        previewText: String
    ): Map<String, Any> = mapOf(
        "postId" to postId,
        "authorId" to authorId,
        "authorName" to authorName.trim().ifBlank { "Jagruti Patrika Admin" }.take(60),
        "announcementType" to announcementType.trim().ifBlank { "Announcement" }.take(60),
        "postType" to postType,
        "headerTitle" to "ଜାଗୃତି ପତ୍ରିକା – ନୂତନ ସୂଚନା",
        "postTitle" to postTitle.trim().ifBlank { "Official Jagruti Patrika Update" }.take(160),
        "previewText" to previewText.trim().ifBlank {
            "A new announcement has been published by Jagruti Patrika Admin. Tap to read more."
        }.take(260),
        "deliveryStatus" to "pending",
        "targetedAuthorsCount" to 0L,
        "targetedTokensCount" to 0L,
        "deliveredCount" to 0L,
        "failedCount" to 0L,
        "publishedAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    suspend fun updatePost(
        postId: String,
        title: String,
        body: String,
        category: String,
        language: String,
        tags: List<String>,
        status: String
    ): Result<Unit> {
        val uid = requireUserId()
        val consentCheck = checkConsentOrFailure()
        if (consentCheck != null) return Result.failure(consentCheck)
        val safetyCheck = checkPublishingSafetyOrFailure(uid)
        if (safetyCheck != null) return Result.failure(safetyCheck)
        val cleanBody = body.trim().take(20000)
        if (cleanBody.isEmpty()) {
            return Result.failure(IllegalArgumentException("Literary text body is required."))
        }
        val docRef = db.collection("posts").document(postId)
        val wordCount = cleanBody.split(Regex("\\s+")).filter { it.isNotBlank() }.size
        val readingMinutes = maxOf(1L, ((wordCount + 149) / 150).toLong()).coerceAtMost(180L)
        val cleanTags = tags.map { it.trim().take(32) }.filter { it.isNotBlank() }.take(5)

        return try {
            docRef.update(
                mapOf(
                    "title" to title.trim().take(160),
                    "body" to body.trimEnd().take(20000),
                    "category" to category.take(60),
                    "language" to language,
                    "tags" to cleanTags,
                    "readingMinutes" to readingMinutes,
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("posts").document(postId)
        return try {
            val authorRef = db.collection("authors").document(uid)
            val authorSnap = authorRef.get().await()
            val batch = db.batch()
            batch.delete(docRef)
            if (authorSnap.exists()) {
                val currentCount = authorSnap.getLong("postsCount") ?: 0L
                if (currentCount > 0L) {
                    batch.update(
                        authorRef,
                        mapOf(
                            "postsCount" to currentCount - 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path, auth)
            Result.failure(e)
        }
    }

    fun observeIsAppreciated(postId: String, uid: String): Flow<Boolean> = flow {
        requireUserId()
        val docRef = db.collection("posts").document(postId)
            .collection("appreciations").document(uid)
        emitAll(
            docRef.snapshots()
                .map { it.exists() }
                .catch { error ->
                    logStreamError(error, OperationType.GET, docRef.path)
                    throw error
                }
        )
    }

    suspend fun toggleAppreciation(postId: String): Result<Boolean> {
        val uid = requireUserId()
        val consentCheck = checkConsentOrFailure()
        if (consentCheck != null) return Result.failure(consentCheck)
        val postRef = db.collection("posts").document(postId)
        val appreciationRef = postRef.collection("appreciations").document(uid)
        return try {
            val added = db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                val appSnap = tx.get(appreciationRef)
                val currentCount = postSnap.getLong("appreciationCount") ?: 0L
                if (appSnap.exists()) {
                    tx.delete(appreciationRef)
                    tx.update(postRef, "appreciationCount", maxOf(0L, currentCount - 1L))
                    false
                } else {
                    tx.set(
                        appreciationRef,
                        mapOf(
                            "userId" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(postRef, "appreciationCount", currentCount + 1L)
                    true
                }
            }.await()
            Result.success(added)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, appreciationRef.path, auth)
            Result.failure(e)
        }
    }

    fun observeComments(postId: String): Flow<List<LiteraryComment>> = flow {
        requireUserId()
        val path = "posts/$postId/comments"
        emitAll(
            db.collection("posts").document(postId).collection("comments")
                .whereEqualTo("postId", postId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LiteraryComment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun addComment(
        postId: String,
        authorName: String,
        authorRole: String,
        body: String
    ): Result<String> {
        val uid = requireUserId()
        val consentCheck = checkConsentOrFailure()
        if (consentCheck != null) return Result.failure(consentCheck)
        val safetyCheck = checkPublishingSafetyOrFailure(uid)
        if (safetyCheck != null) return Result.failure(safetyCheck)
        val postRef = db.collection("posts").document(postId)
        val commentRef = postRef.collection("comments").document()
        return try {
            val postAuthorSnap = postRef.get().await()
            val postAuthorId = postAuthorSnap.getString("authorId").orEmpty()
            if (isBlockedPair(uid, postAuthorId)) {
                return Result.failure(IllegalStateException("Commenting is unavailable for this post."))
            }
            db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                val currentComments = postSnap.getLong("commentCount") ?: 0L
                tx.set(
                    commentRef,
                    mapOf(
                        "postId" to postId,
                        "authorId" to uid,
                        "authorName" to authorName.trim().ifBlank { "Reader" }.take(60),
                        "authorRole" to authorRole.trim().ifBlank { "Reader" }.take(40),
                        "body" to body.trim().take(1000),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(postRef, "commentCount", currentComments + 1L)
            }.await()
            Result.success(commentRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, commentRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(postId: String, commentId: String): Result<Unit> {
        requireUserId()
        val postRef = db.collection("posts").document(postId)
        val commentRef = postRef.collection("comments").document(commentId)
        return try {
            db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                val currentComments = postSnap.getLong("commentCount") ?: 0L
                tx.delete(commentRef)
                if (currentComments > 0L) {
                    tx.update(postRef, "commentCount", currentComments - 1L)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, commentRef.path, auth)
            Result.failure(e)
        }
    }

    fun observeFollowingList(uid: String): Flow<List<FollowRelation>> = flow {
        requireUserId()
        val path = "users/$uid/following"
        emitAll(
            db.collection("users").document(uid).collection("following")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FollowRelation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .map { rel ->
                            if (rel.targetAuthorId.isBlank()) rel.copy(targetAuthorId = rel.id) else rel
                        }
                        .filter { it.targetAuthorId.isNotBlank() && it.targetAuthorId != uid }
                        .distinctBy { it.targetAuthorId }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAuthorFollowers(authorId: String): Flow<List<FollowerRelation>> = flow {
        requireUserId()
        val path = "authors/$authorId/followers"
        emitAll(
            db.collection("authors").document(authorId).collection("followers")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FollowerRelation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .map { rel ->
                            if (rel.followerId.isBlank()) rel.copy(followerId = rel.id) else rel
                        }
                        .filter { it.followerId.isNotBlank() && it.followerId != authorId }
                        .distinctBy { it.followerId }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAuthorFollowing(authorId: String): Flow<List<FollowRelation>> = flow {
        requireUserId()
        val path = "authors/$authorId/following"
        emitAll(
            db.collection("authors").document(authorId).collection("following")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FollowRelation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .map { rel ->
                            if (rel.targetAuthorId.isBlank()) rel.copy(targetAuthorId = rel.id) else rel
                        }
                        .filter { it.targetAuthorId.isNotBlank() && it.targetAuthorId != authorId }
                        .distinctBy { it.targetAuthorId }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun syncLegacyFollowEdges(myProfile: AuthorProfile) {
        val uid = auth.currentUser?.uid ?: return
        runCatching {
            if (checkConsentOrFailure() != null) return@runCatching
            val myFollowDocs = db.collection("users").document(uid).collection("following")
                .get()
                .await()
                .documents
            val myName = myProfile.displayName.trim().ifBlank { "Odia Writer" }.take(60)
            val myRole = myProfile.role.trim().ifBlank { "Writer" }.take(40)

            for (doc in myFollowDocs) {
                val targetId = doc.getString("targetAuthorId")?.takeIf { it.isNotBlank() } ?: doc.id
                if (targetId.isBlank() || targetId == uid) continue
                val targetExists = runCatching {
                    db.collection("authors").document(targetId).get().await().exists()
                }.getOrDefault(false)
                if (!targetExists) continue

                val targetName = doc.getString("targetName")?.takeIf { it.isNotBlank() } ?: "Author"
                val targetRole = doc.getString("targetRole")?.takeIf { it.isNotBlank() } ?: "Writer"
                val authorFollowingRef = db.collection("authors").document(uid).collection("following").document(targetId)
                val targetFollowerRef = db.collection("authors").document(targetId).collection("followers").document(uid)

                runCatching {
                    if (!authorFollowingRef.get().await().exists()) {
                        authorFollowingRef.set(
                            mapOf(
                                "targetAuthorId" to targetId,
                                "targetName" to targetName.take(60),
                                "targetRole" to targetRole.take(40),
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                runCatching {
                    if (!targetFollowerRef.get().await().exists()) {
                        targetFollowerRef.set(
                            mapOf(
                                "followerId" to uid,
                                "followerName" to myName,
                                "followerRole" to myRole,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
        }
    }

    suspend fun toggleFollow(targetAuthor: AuthorProfile): Result<Boolean> {
        val uid = requireUserId()
        val consentCheck = checkConsentOrFailure()
        if (consentCheck != null) return Result.failure(consentCheck)
        val targetId = targetAuthor.authorId.ifBlank { targetAuthor.id }
        require(targetId.isNotBlank() && targetId != uid) { "Cannot follow self or blank author" }

        val followRef = db.collection("users").document(uid).collection("following").document(targetId)
        val authorFollowingRef = db.collection("authors").document(uid).collection("following").document(targetId)
        val targetFollowerRef = db.collection("authors").document(targetId).collection("followers").document(uid)
        val targetAuthorRef = db.collection("authors").document(targetId)
        val myAuthorRef = db.collection("authors").document(uid)
        val fallbackMyName = auth.currentUser?.displayName?.trim()?.takeIf { it.isNotBlank() } ?: "Odia Writer"

        return try {
            val blockedBetween = isBlockedPair(uid, targetId)
            val followed = db.runTransaction { tx ->
                val followSnap = tx.get(followRef)
                val authorFollowingSnap = tx.get(authorFollowingRef)
                val targetFollowerSnap = tx.get(targetFollowerRef)
                val targetSnap = tx.get(targetAuthorRef)
                val mySnap = tx.get(myAuthorRef)
                val targetFollowers = targetSnap.getLong("followerCount") ?: 0L
                val myFollowing = if (mySnap.exists()) mySnap.getLong("followingCount") ?: 0L else 0L
                val myName = mySnap.getString("displayName")?.trim()?.takeIf { it.isNotBlank() } ?: fallbackMyName
                val myRole = mySnap.getString("role")?.trim()?.takeIf { it.isNotBlank() } ?: "Writer"

                if (followSnap.exists() || authorFollowingSnap.exists() || targetFollowerSnap.exists()) {
                    tx.delete(followRef)
                    tx.delete(authorFollowingRef)
                    tx.delete(targetFollowerRef)
                    if (targetSnap.exists() && targetFollowers > 0L) {
                        tx.update(targetAuthorRef, "followerCount", targetFollowers - 1L)
                    }
                    if (mySnap.exists() && myFollowing > 0L) {
                        tx.update(
                            myAuthorRef,
                            mapOf(
                                "followingCount" to myFollowing - 1L,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    false
                } else {
                    if (blockedBetween) {
                        throw IllegalStateException("Following is unavailable for this account.")
                    }
                    if (!targetSnap.exists()) {
                        throw IllegalStateException("This author profile is no longer available.")
                    }
                    val followingPayload = mapOf(
                        "targetAuthorId" to targetId,
                        "targetName" to targetAuthor.displayName.ifBlank { "Author" }.take(60),
                        "targetRole" to targetAuthor.role.ifBlank { "Writer" }.take(40),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    tx.set(followRef, followingPayload)
                    tx.set(authorFollowingRef, followingPayload)
                    tx.set(
                        targetFollowerRef,
                        mapOf(
                            "followerId" to uid,
                            "followerName" to myName.take(60),
                            "followerRole" to myRole.take(40),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(targetAuthorRef, "followerCount", targetFollowers + 1L)
                    if (mySnap.exists()) {
                        tx.update(
                            myAuthorRef,
                            mapOf(
                                "followingCount" to myFollowing + 1L,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    true
                }
            }.await()
            Result.success(followed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, followRef.path, auth)
            Result.failure(e)
        }
    }

    fun observeBookmarks(uid: String): Flow<List<BookmarkItem>> = flow {
        requireUserId()
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BookmarkItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun toggleBookmark(post: LiteraryPost, currentlyBookmarked: Boolean): Result<Boolean> {
        val uid = requireUserId()
        val consentCheck = checkConsentOrFailure()
        if (consentCheck != null) return Result.failure(consentCheck)
        val bookmarkRef = db.collection("users").document(uid).collection("bookmarks").document(post.id)
        return try {
            if (currentlyBookmarked) {
                bookmarkRef.delete().await()
                Result.success(false)
            } else {
                bookmarkRef.set(
                    mapOf(
                        "postId" to post.id,
                        "title" to post.title.take(160),
                        "authorName" to post.authorName.ifBlank { "Author" }.take(60),
                        "postType" to post.postType,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, bookmarkRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        postId: String,
        postTitle: String,
        reason: String,
        details: String
    ): Result<String> {
        val uid = requireUserId()
        val consentCheck = checkConsentOrFailure()
        if (consentCheck != null) return Result.failure(consentCheck)
        val docRef = db.collection("reports").document()
        return try {
            docRef.set(
                mapOf(
                    "reporterId" to uid,
                    "postId" to postId,
                    "postTitle" to postTitle.take(160),
                    "reason" to reason.take(80),
                    "details" to details.trim().take(600),
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
            Result.failure(e)
        }
    }

    fun observeMyReports(uid: String): Flow<List<ModerationReport>> = flow {
        requireUserId()
        val path = "reports"
        emitAll(
            db.collection(path)
                .whereEqualTo("reporterId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ModerationReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeAllReportsForAdmin(): Flow<List<ModerationReport>> = flow {
        requireUserId()
        val path = "reports"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ModerationReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeIsAdminDoc(uid: String): Flow<Boolean> = flow {
        requireUserId()
        val docRef = db.collection("admins").document(uid)
        emitAll(
            docRef.snapshots()
                .map { it.exists() }
                .catch { error ->
                    logStreamError(error, OperationType.GET, docRef.path)
                    emit(false)
                }
        )
    }

    fun observeAllPostsForAdmin(): Flow<List<LiteraryPost>> = flow {
        requireUserId()
        val path = "posts"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LiteraryPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun updatePostStatusAsAdmin(postId: String, newStatus: String): Result<Unit> {
        requireUserId()
        val postRef = db.collection("posts").document(postId)
        return try {
            postRef.update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, postRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun deletePostAsAdmin(postId: String): Result<Unit> {
        requireUserId()
        val postRef = db.collection("posts").document(postId)
        return try {
            postRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, postRef.path, auth)
            Result.failure(e)
        }
    }

    fun observeAdminMembers(): Flow<List<AdminMember>> = flow {
        requireUserId()
        val path = "admins"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AdminMember::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun grantAdmin(author: AuthorProfile): Result<Unit> {
        val uid = requireUserId()
        val targetId = author.authorId.ifBlank { author.id }
        val docRef = db.collection("admins").document(targetId)
        return try {
            docRef.set(
                mapOf(
                    "adminId" to targetId,
                    "displayName" to author.displayName.ifBlank { "Moderator" }.take(60),
                    "grantedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun revokeAdmin(adminId: String): Result<Unit> {
        requireUserId()
        val docRef = db.collection("admins").document(adminId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun setAuthorVerification(authorId: String, verify: Boolean): Result<Unit> {
        val adminUid = requireUserId()
        val cleanAuthorId = authorId.trim()
        if (cleanAuthorId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid author ID."))
        }
        val docRef = db.collection("authors").document(cleanAuthorId)
        val updates: Map<String, Any?> = if (verify) {
            mapOf(
                "isVerified" to true,
                "verifiedAt" to FieldValue.serverTimestamp(),
                "verifiedBy" to adminUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        } else {
            mapOf(
                "isVerified" to false,
                "verifiedAt" to null,
                "verifiedBy" to null,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
        return try {
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun moderateReportAndPost(
        reportId: String,
        postId: String,
        reportStatus: String,
        postStatus: String?
    ): Result<Unit> {
        requireUserId()
        val reportRef = db.collection("reports").document(reportId)
        val postRef = db.collection("posts").document(postId)
        return try {
            val batch = db.batch()
            batch.update(
                reportRef,
                mapOf(
                    "status" to reportStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (postStatus != null) {
                batch.update(
                    postRef,
                    mapOf(
                        "status" to postStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reportRef.path, auth)
            Result.failure(e)
        }
    }

    // --- PRIVATE AUTHOR-TO-AUTHOR TEXT MESSAGING & SAFETY ---

    fun observeConversations(uid: String): Flow<List<Conversation>> = flow {
        requireUserId()
        val path = "conversations"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeConversation(conversationId: String): Flow<Conversation?> = flow {
        requireUserId()
        val docRef = db.collection("conversations").document(conversationId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            Conversation::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, docRef.path)
                    throw error
                }
        )
    }

    fun observeMessages(conversationId: String, uid: String): Flow<List<DirectMessage>> = flow {
        requireUserId()
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DirectMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun ensureConversation(me: AuthorProfile, other: AuthorProfile): Result<String> {
        val uid = requireUserId()
        val consentCheck = checkConsentOrFailure()
        if (consentCheck != null) return Result.failure(consentCheck)
        val msgSafetyCheck = checkMessagingSafetyOrFailure(uid)
        if (msgSafetyCheck != null) return Result.failure(msgSafetyCheck)
        val otherUid = other.authorId.ifBlank { other.id }
        if (otherUid.isBlank() || otherUid == uid) {
            return Result.failure(IllegalArgumentException("Cannot start a conversation with yourself."))
        }
        if (isBlockedPair(uid, otherUid)) {
            return Result.failure(IllegalStateException("Direct messaging is unavailable with this author."))
        }
        val convId = canonicalConversationId(uid, otherUid)
        val convRef = db.collection("conversations").document(convId)
        return try {
            // List query honors `allow list: request.auth.uid in resource.data.participantIds`
            // without triggering a null-resource `get` evaluation before creation.
            val existing = db.collection("conversations")
                .whereArrayContains("participantIds", uid)
                .get()
                .await()
                .documents
                .any { it.id == convId }

            if (!existing) {
                val sortedIds = if (uid < otherUid) listOf(uid, otherUid) else listOf(otherUid, uid)
                val meName = me.displayName.trim().ifBlank { "Odia Writer" }.take(60)
                val otherName = other.displayName.trim().ifBlank { "Odia Writer" }.take(60)
                val meHandle = me.handle.trim().ifBlank { "writer" }.take(40)
                val otherHandle = other.handle.trim().ifBlank { "writer" }.take(40)
                val mePhoto = ProfilePictureResolver.resolveEffectivePhotoUrl(
                    me.profilePictureUrl, me.googlePhotoUrl, me.photoUrl
                ).take(2048)
                val otherPhoto = ProfilePictureResolver.resolveEffectivePhotoUrl(
                    other.profilePictureUrl, other.googlePhotoUrl, other.photoUrl
                ).take(2048)

                val payload = mapOf(
                    "participantIds" to sortedIds,
                    "participantNames" to mapOf(uid to meName, otherUid to otherName),
                    "participantHandles" to mapOf(uid to meHandle, otherUid to otherHandle),
                    "participantPhotos" to mapOf(uid to mePhoto, otherUid to otherPhoto),
                    "unreadCounts" to mapOf(uid to 0L, otherUid to 0L),
                    "lastReadAt" to mapOf(
                        uid to FieldValue.serverTimestamp(),
                        otherUid to FieldValue.serverTimestamp()
                    ),
                    "lastMessageText" to "",
                    "lastMessageSenderId" to "",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                convRef.set(payload).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, convRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun sendDirectMessage(
        conversationId: String,
        me: AuthorProfile,
        other: AuthorProfile,
        rawText: String
    ): Result<String> {
        val uid = requireUserId()
        val consentCheck = checkConsentOrFailure()
        if (consentCheck != null) return Result.failure(consentCheck)
        val msgSafetyCheck = checkMessagingSafetyOrFailure(uid)
        if (msgSafetyCheck != null) return Result.failure(msgSafetyCheck)
        val otherUid = other.authorId.ifBlank { other.id }
        val cleanText = rawText.trim().take(2000)
        if (cleanText.isBlank()) {
            return Result.failure(IllegalArgumentException("Message text cannot be empty."))
        }
        if (otherUid.isBlank() || otherUid == uid) {
            return Result.failure(IllegalArgumentException("Invalid recipient author."))
        }
        if (isBlockedPair(uid, otherUid)) {
            return Result.failure(IllegalStateException("Messaging is unavailable for this conversation."))
        }

        val convRef = db.collection("conversations").document(conversationId)
        val msgRef = convRef.collection("messages").document()
        val sortedIds = if (uid < otherUid) listOf(uid, otherUid) else listOf(otherUid, uid)
        val meName = me.displayName.trim().ifBlank { "Odia Writer" }.take(60)
        val otherName = other.displayName.trim().ifBlank { "Odia Writer" }.take(60)
        val meHandle = me.handle.trim().ifBlank { "writer" }.take(40)
        val otherHandle = other.handle.trim().ifBlank { "writer" }.take(40)
        val mePhoto = ProfilePictureResolver.resolveEffectivePhotoUrl(
            me.profilePictureUrl, me.googlePhotoUrl, me.photoUrl
        ).take(2048)
        val otherPhoto = ProfilePictureResolver.resolveEffectivePhotoUrl(
            other.profilePictureUrl, other.googlePhotoUrl, other.photoUrl
        ).take(2048)

        return try {
            db.runTransaction { tx ->
                val convSnap = tx.get(convRef)
                val existingOtherUnread = (convSnap.get("unreadCounts.$otherUid") as? Long) ?: 0L
                tx.update(
                    convRef,
                    mapOf(
                        "lastMessageText" to cleanText.take(200),
                        "lastMessageSenderId" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "unreadCounts.$uid" to 0L,
                        "unreadCounts.$otherUid" to (existingOtherUnread + 1L),
                        "lastReadAt.$uid" to FieldValue.serverTimestamp(),
                        "participantNames.$uid" to meName,
                        "participantNames.$otherUid" to otherName,
                        "participantHandles.$uid" to meHandle,
                        "participantHandles.$otherUid" to otherHandle,
                        "participantPhotos.$uid" to mePhoto,
                        "participantPhotos.$otherUid" to otherPhoto,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    msgRef,
                    mapOf(
                        "conversationId" to conversationId,
                        "memberUids" to sortedIds,
                        "senderId" to uid,
                        "senderName" to meName,
                        "senderPhotoUrl" to mePhoto,
                        "recipientId" to otherUid,
                        "text" to cleanText,
                        "isRead" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(
        conversationId: String,
        unreadIncomingMessages: List<DirectMessage>
    ): Result<Unit> {
        val uid = requireUserId()
        val convRef = db.collection("conversations").document(conversationId)
        val toMark = unreadIncomingMessages.filter {
            !it.isRead && it.recipientId == uid && it.id.isNotBlank()
        }
        return try {
            val batch = db.batch()
            batch.update(
                convRef,
                mapOf(
                    "unreadCounts.$uid" to 0L,
                    "lastReadAt.$uid" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            toMark.take(400).forEach { msg ->
                val msgRef = convRef.collection("messages").document(msg.id)
                batch.update(
                    msgRef,
                    mapOf(
                        "isRead" to true,
                        "readAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path, auth)
            Result.failure(e)
        }
    }

    fun observeBlockedUsers(uid: String): Flow<List<BlockedUser>> = flow {
        requireUserId()
        val path = "users/$uid/blocked"
        emitAll(
            db.collection("users").document(uid).collection("blocked")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BlockedUser::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeIsBlockedBy(otherUid: String, myUid: String): Flow<Boolean> = flow {
        requireUserId()
        if (otherUid.isBlank() || otherUid == myUid) {
            emit(false)
            return@flow
        }
        val docRef = db.collection("users").document(otherUid).collection("blocked").document(myUid)
        emitAll(
            docRef.snapshots()
                .map { it.exists() }
                .catch { error ->
                    logStreamError(error, OperationType.GET, docRef.path)
                    emit(false)
                }
        )
    }

    suspend fun blockAuthor(targetAuthorId: String, targetName: String): Result<Unit> {
        val uid = requireUserId()
        val consentCheck = checkConsentOrFailure()
        if (consentCheck != null) return Result.failure(consentCheck)
        if (targetAuthorId.isBlank() || targetAuthorId == uid) {
            return Result.failure(IllegalArgumentException("Invalid author to block."))
        }
        val docRef = db.collection("users").document(uid).collection("blocked").document(targetAuthorId)
        return try {
            docRef.set(
                mapOf(
                    "blockedAuthorId" to targetAuthorId,
                    "blockedName" to targetName.trim().ifBlank { "Author" }.take(60),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun unblockAuthor(targetAuthorId: String): Result<Unit> {
        val uid = requireUserId()
        val consentCheck = checkConsentOrFailure()
        if (consentCheck != null) return Result.failure(consentCheck)
        val docRef = db.collection("users").document(uid).collection("blocked").document(targetAuthorId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun submitUserReport(
        reportedUserId: String,
        reportedUserName: String,
        conversationId: String,
        reason: String,
        details: String
    ): Result<String> {
        val uid = requireUserId()
        val consentCheck = checkConsentOrFailure()
        if (consentCheck != null) return Result.failure(consentCheck)
        val docRef = db.collection("userReports").document()
        return try {
            docRef.set(
                mapOf(
                    "reporterId" to uid,
                    "reportedUserId" to reportedUserId,
                    "reportedUserName" to reportedUserName.trim().ifBlank { "Author" }.take(60),
                    "conversationId" to conversationId.take(128),
                    "reason" to reason.trim().ifBlank { "Harassment or Abuse" }.take(80),
                    "details" to details.trim().take(600),
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path, auth)
            Result.failure(e)
        }
    }

    fun observeAllUserReportsForAdmin(): Flow<List<UserReport>> = flow {
        requireUserId()
        val path = "userReports"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun moderateUserReport(reportId: String, status: String): Result<Unit> {
        requireUserId()
        val docRef = db.collection("userReports").document(reportId)
        return try {
            docRef.update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path, auth)
            Result.failure(e)
        }
    }

    // --- ADMIN ANNOUNCEMENTS & REAL-TIME AUTHOR NOTIFICATIONS ---

    suspend fun publishDraftPostAndNotify(
        post: LiteraryPost,
        title: String,
        body: String,
        category: String,
        language: String,
        tags: List<String>,
        announcementType: String,
        notifyAllAuthors: Boolean,
        authorName: String
    ): Result<Unit> {
        val uid = requireUserId()
        if (post.id.isBlank()) {
            return Result.failure(IllegalArgumentException("Draft post ID is missing."))
        }
        val postRef = db.collection("posts").document(post.id)
        val cleanTitle = title.trim().take(160)
        val cleanBody = body.trimEnd().take(20000)
        val cleanTags = tags.map { it.trim().take(32) }.filter { it.isNotBlank() }.take(5)
        val wordCount = cleanBody.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.size
        val readingMinutes = maxOf(1L, ((wordCount + 149) / 150).toLong()).coerceAtMost(180L)
        val cleanAnnouncementType = announcementType.trim().ifBlank { "Announcement" }.take(60)
        val shouldNotify = notifyAllAuthors && !post.notificationTriggered

        return try {
            val authorRef = db.collection("authors").document(uid)
            val authorSnap = if (post.status == "draft" && post.authorId == uid) authorRef.get().await() else null
            val batch = db.batch()
            val postUpdates = buildMap<String, Any> {
                put("title", cleanTitle)
                put("body", cleanBody)
                put("category", category.take(60))
                put("language", language)
                put("tags", cleanTags)
                put("readingMinutes", readingMinutes)
                put("status", "published")
                put("announcementType", cleanAnnouncementType)
                if (shouldNotify) {
                    put("isAdminAnnouncement", true)
                    put("notifyAllAuthors", true)
                    put("notificationTriggered", true)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            batch.update(postRef, postUpdates)

            if (authorSnap != null && authorSnap.exists()) {
                val currentPostsCount = authorSnap.getLong("postsCount") ?: 0L
                batch.update(
                    authorRef,
                    mapOf(
                        "postsCount" to currentPostsCount + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (shouldNotify) {
                val notifRef = db.collection("adminNotifications").document(post.id)
                batch.set(
                    notifRef,
                    buildAdminNotificationPayload(
                        postId = post.id,
                        authorId = uid,
                        authorName = authorName,
                        announcementType = cleanAnnouncementType,
                        postType = post.postType,
                        postTitle = cleanTitle.ifBlank { cleanBody.take(60) },
                        previewText = buildNotificationPreviewText(cleanTitle, cleanBody)
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, postRef.path, auth)
            Result.failure(e)
        }
    }

    fun observeAdminNotifications(): Flow<List<AdminNotification>> = flow {
        requireUserId()
        val path = "adminNotifications"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AdminNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.publishedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeUserNotificationStates(uid: String): Flow<Map<String, UserNotificationState>> = flow {
        requireUserId()
        val path = "users/$uid/notificationStates"
        emitAll(
            db.collection("users").document(uid).collection("notificationStates")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserNotificationState::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).associateBy { it.notificationId.ifBlank { it.id } }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeNotificationPreferences(uid: String): Flow<NotificationPreferences> = flow {
        requireUserId()
        val docRef = db.collection("users").document(uid)
            .collection("preferences").document("notifications")
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            NotificationPreferences::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: NotificationPreferences(userId = uid)
                    } else {
                        NotificationPreferences(userId = uid)
                    }
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, docRef.path)
                    emit(NotificationPreferences(userId = uid))
                }
        )
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = requireUserId()
        val cleanId = notificationId.trim()
        if (cleanId.isBlank()) return Result.success(Unit)
        val stateRef = db.collection("users").document(uid)
            .collection("notificationStates").document(cleanId)
        return try {
            stateRef.set(
                mapOf(
                    "notificationId" to cleanId,
                    "userId" to uid,
                    "isRead" to true,
                    "readAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, stateRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(unreadNotificationIds: List<String>): Result<Unit> {
        val uid = requireUserId()
        val prefRef = db.collection("users").document(uid)
            .collection("preferences").document("notifications")
        return try {
            val prefSnap = prefRef.get().await()
            val batch = db.batch()
            if (prefSnap.exists()) {
                batch.update(
                    prefRef,
                    mapOf(
                        "allReadBeforeAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    prefRef,
                    mapOf(
                        "userId" to uid,
                        "pushEnabled" to true,
                        "announcementsEnabled" to true,
                        "allReadBeforeAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            unreadNotificationIds.distinct().take(400).forEach { notifId ->
                if (notifId.isNotBlank()) {
                    val stateRef = db.collection("users").document(uid)
                        .collection("notificationStates").document(notifId)
                    batch.set(
                        stateRef,
                        mapOf(
                            "notificationId" to notifId,
                            "userId" to uid,
                            "isRead" to true,
                            "readAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, prefRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun updatePushNotificationsEnabled(
        enabled: Boolean,
        deviceId: String? = null
    ): Result<Unit> {
        val uid = requireUserId()
        val prefRef = db.collection("users").document(uid)
            .collection("preferences").document("notifications")
        return try {
            val prefSnap = prefRef.get().await()
            val deviceRef = deviceId?.takeIf { it.isNotBlank() }?.let {
                db.collection("users").document(uid).collection("devices").document(it)
            }
            val deviceSnap = deviceRef?.get()?.await()

            val batch = db.batch()
            if (prefSnap.exists()) {
                batch.update(
                    prefRef,
                    mapOf(
                        "pushEnabled" to enabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    prefRef,
                    mapOf(
                        "userId" to uid,
                        "pushEnabled" to enabled,
                        "announcementsEnabled" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (deviceRef != null && deviceSnap != null && deviceSnap.exists()) {
                batch.update(
                    deviceRef,
                    mapOf(
                        "pushEnabled" to enabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, prefRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun upsertDeviceToken(
        deviceId: String,
        fcmToken: String,
        deviceLabel: String,
        pushEnabled: Boolean
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanDeviceId = deviceId.trim()
        val cleanToken = fcmToken.trim()
        if (cleanDeviceId.isBlank() || cleanToken.length < 10) {
            return Result.failure(IllegalArgumentException("Invalid device ID or FCM token."))
        }
        val deviceRef = db.collection("users").document(uid)
            .collection("devices").document(cleanDeviceId)
        val cleanLabel = deviceLabel.trim().ifBlank { "Android Device" }.take(80)
        return try {
            val existing = deviceRef.get().await()
            if (existing.exists()) {
                deviceRef.update(
                    mapOf(
                        "fcmToken" to cleanToken.take(512),
                        "pushEnabled" to pushEnabled,
                        "deviceLabel" to cleanLabel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                deviceRef.set(
                    mapOf(
                        "deviceId" to cleanDeviceId,
                        "userId" to uid,
                        "fcmToken" to cleanToken.take(512),
                        "pushEnabled" to pushEnabled,
                        "platform" to "android",
                        "deviceLabel" to cleanLabel,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, deviceRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun removeDeviceToken(deviceId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val cleanDeviceId = deviceId.trim()
        if (cleanDeviceId.isBlank()) return Result.success(Unit)
        val deviceRef = db.collection("users").document(uid)
            .collection("devices").document(cleanDeviceId)
        return try {
            deviceRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, deviceRef.path, auth)
            Result.failure(e)
        }
    }

    fun observeUserDevices(uid: String): Flow<List<UserDeviceToken>> = flow {
        requireUserId()
        val path = "users/$uid/devices"
        emitAll(
            db.collection("users").document(uid).collection("devices")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserDeviceToken::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    // --- LEGAL DOCUMENTS & MANDATORY USER CONSENT ---

    private suspend fun fetchActiveLegalDocuments(): ResolvedLegalDocuments {
        val defaults = LegalDocumentsCatalog.defaultBundle()
        val snapshot = db.collection("legalDocuments").get().await()
        val docsByType = snapshot.documents.mapNotNull { doc ->
            doc.toObject(LegalDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.let { parsed ->
                    val code = parsed.docType.ifBlank { doc.id }
                    code to parsed.copy(id = doc.id, docType = code)
                }
        }.toMap()
        return ResolvedLegalDocuments(
            terms = docsByType[LegalDocType.TERMS.code] ?: defaults.terms,
            privacy = docsByType[LegalDocType.PRIVACY.code] ?: defaults.privacy,
            guidelines = docsByType[LegalDocType.GUIDELINES.code] ?: defaults.guidelines
        )
    }

    private suspend fun checkConsentOrFailure(): ConsentRequiredException? {
        val uid = auth.currentUser?.uid
            ?: return ConsentRequiredException("Please sign in to continue.")
        return try {
            val statusSnap = db.collection("users").document(uid)
                .collection("consentStatus").document("current")
                .get()
                .await()
            val status = if (statusSnap.exists()) {
                statusSnap.toObject(ConsentStatus::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            val activeDocs = fetchActiveLegalDocuments()
            val req = evaluateConsentRequirement(status, activeDocs)
            if (req.requiresConsentScreen) {
                ConsentRequiredException(
                    "Please review and accept Jagruti Patrika's Terms & Conditions, Community Guidelines, and Privacy Policy before using community features."
                )
            } else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Defer to Firestore security rules if offline / transient read failure occurs
            null
        }
    }

    fun observeLegalDocuments(): Flow<ResolvedLegalDocuments> = flow {
        requireUserId()
        val defaults = LegalDocumentsCatalog.defaultBundle()
        val path = "legalDocuments"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    val byType = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            LegalDocument::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.let { parsed ->
                            val code = parsed.docType.ifBlank { doc.id }
                            code to parsed.copy(id = doc.id, docType = code)
                        }
                    }.toMap()
                    ResolvedLegalDocuments(
                        terms = byType[LegalDocType.TERMS.code] ?: defaults.terms,
                        privacy = byType[LegalDocType.PRIVACY.code] ?: defaults.privacy,
                        guidelines = byType[LegalDocType.GUIDELINES.code] ?: defaults.guidelines
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeLegalDocumentRevisions(docType: LegalDocType): Flow<List<LegalDocumentRevision>> = flow {
        requireUserId()
        val path = "legalDocuments/${docType.code}/revisions"
        emitAll(
            db.collection("legalDocuments").document(docType.code)
                .collection("revisions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LegalDocumentRevision::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.publishedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeConsentStatus(uid: String): Flow<ConsentStatus?> = flow {
        requireUserId()
        val docRef = db.collection("users").document(uid)
            .collection("consentStatus").document("current")
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            ConsentStatus::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, docRef.path)
                    throw error
                }
        )
    }

    fun observeConsentRecords(uid: String): Flow<List<ConsentRecord>> = flow {
        requireUserId()
        val path = "users/$uid/consentRecords"
        emitAll(
            db.collection("users").document(uid).collection("consentRecords")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ConsentRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.recordedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun recordUserConsent(
        termsAccepted: Boolean,
        guidelinesAccepted: Boolean,
        privacyAcknowledged: Boolean,
        activeDocs: ResolvedLegalDocuments,
        existingStatus: ConsentStatus?,
        context: String = "initial_consent"
    ): Result<ConsentRecord> {
        val uid = requireUserId()
        if (!termsAccepted || !guidelinesAccepted || !privacyAcknowledged) {
            return Result.failure(
                IllegalArgumentException(
                    "Please check all required agreements (Terms & Conditions, Community Guidelines, and Privacy Policy) before continuing."
                )
            )
        }
        val cleanContext = context.takeIf {
            it in setOf("initial_consent", "signup_consent", "reconsent_update", "existing_user_consent")
        } ?: "initial_consent"

        val requirement = evaluateConsentRequirement(existingStatus, activeDocs)

        val termsVersion = if (requirement.needsTerms || existingStatus == null || existingStatus.termsVersion.isBlank()) {
            activeDocs.terms.version
        } else {
            existingStatus.termsVersion
        }
        val termsTs: Any = if (requirement.needsTerms || existingStatus?.termsAcceptedAt == null) {
            FieldValue.serverTimestamp()
        } else {
            existingStatus.termsAcceptedAt
        }

        val guidelinesVersion = if (requirement.needsGuidelines || existingStatus == null || existingStatus.guidelinesVersion.isBlank()) {
            activeDocs.guidelines.version
        } else {
            existingStatus.guidelinesVersion
        }
        val guidelinesTs: Any = if (requirement.needsGuidelines || existingStatus?.guidelinesAcceptedAt == null) {
            FieldValue.serverTimestamp()
        } else {
            existingStatus.guidelinesAcceptedAt
        }

        val privacyVersion = if (requirement.needsPrivacy || existingStatus == null || existingStatus.privacyVersion.isBlank()) {
            activeDocs.privacy.version
        } else {
            existingStatus.privacyVersion
        }
        val privacyTs: Any = if (requirement.needsPrivacy || existingStatus?.privacyAcknowledgedAt == null) {
            FieldValue.serverTimestamp()
        } else {
            existingStatus.privacyAcknowledgedAt
        }

        val recordRef = db.collection("users").document(uid).collection("consentRecords").document()
        val statusRef = db.collection("users").document(uid).collection("consentStatus").document("current")

        val recordPayload = mapOf(
            "recordId" to recordRef.id,
            "userId" to uid,
            "consentScreenVersion" to LegalDocumentsCatalog.CONSENT_SCREEN_VERSION,
            "termsVersion" to termsVersion,
            "termsAccepted" to true,
            "termsAcceptedAt" to termsTs,
            "guidelinesVersion" to guidelinesVersion,
            "guidelinesAccepted" to true,
            "guidelinesAcceptedAt" to guidelinesTs,
            "privacyVersion" to privacyVersion,
            "privacyAcknowledged" to true,
            "privacyAcknowledgedAt" to privacyTs,
            "context" to cleanContext,
            "recordedAt" to FieldValue.serverTimestamp()
        )
        val statusPayload = mapOf(
            "userId" to uid,
            "latestRecordId" to recordRef.id,
            "consentScreenVersion" to LegalDocumentsCatalog.CONSENT_SCREEN_VERSION,
            "termsVersion" to termsVersion,
            "termsAccepted" to true,
            "termsAcceptedAt" to termsTs,
            "guidelinesVersion" to guidelinesVersion,
            "guidelinesAccepted" to true,
            "guidelinesAcceptedAt" to guidelinesTs,
            "privacyVersion" to privacyVersion,
            "privacyAcknowledged" to true,
            "privacyAcknowledgedAt" to privacyTs,
            "context" to cleanContext,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        return try {
            val batch = db.batch()
            batch.set(recordRef, recordPayload)
            batch.set(statusRef, statusPayload)
            batch.commit().await()

            val savedRecord = recordRef.get().await().toObject(
                ConsentRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: ConsentRecord(
                id = recordRef.id,
                recordId = recordRef.id,
                userId = uid,
                termsVersion = termsVersion,
                termsAccepted = true,
                guidelinesVersion = guidelinesVersion,
                guidelinesAccepted = true,
                privacyVersion = privacyVersion,
                privacyAcknowledged = true,
                context = cleanContext
            )
            Result.success(savedRecord)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, recordRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun publishLegalDocument(
        docType: LegalDocType,
        title: String,
        version: String,
        effectiveDate: String,
        content: String,
        summaryOfChanges: String,
        requiresReacceptance: Boolean
    ): Result<String> {
        val uid = requireUserId()
        val cleanTitle = title.trim().ifBlank { docType.title }.take(120)
        val cleanVersion = version.trim()
        val cleanDate = effectiveDate.trim()
        val cleanContent = content.trim()
        val cleanSummary = summaryOfChanges.trim().take(600)

        if (!LegalDocumentsCatalog.isValidVersionFormat(cleanVersion)) {
            return Result.failure(
                IllegalArgumentException("Version must follow semantic format such as 1.0.0 or 1.1.0.")
            )
        }
        if (!LegalDocumentsCatalog.isValidDateFormat(cleanDate)) {
            return Result.failure(
                IllegalArgumentException("Effective date must use YYYY-MM-DD format (e.g. 2026-11-19).")
            )
        }
        if (cleanContent.length < 50) {
            return Result.failure(
                IllegalArgumentException("Legal document body must contain at least 50 characters.")
            )
        }
        if (cleanSummary.isBlank()) {
            return Result.failure(
                IllegalArgumentException("Please enter a concise summary of changes for this revision.")
            )
        }

        val docRef = db.collection("legalDocuments").document(docType.code)
        val revRef = docRef.collection("revisions").document()
        val revisionPayload = mapOf(
            "revisionId" to revRef.id,
            "docType" to docType.code,
            "title" to cleanTitle,
            "version" to cleanVersion,
            "effectiveDate" to cleanDate,
            "lastUpdatedDate" to cleanDate,
            "content" to cleanContent.take(60000),
            "summaryOfChanges" to cleanSummary,
            "requiresReacceptance" to requiresReacceptance,
            "publishedBy" to uid,
            "publishedAt" to FieldValue.serverTimestamp()
        )
        val activePayload = mapOf(
            "docType" to docType.code,
            "title" to cleanTitle,
            "version" to cleanVersion,
            "effectiveDate" to cleanDate,
            "lastUpdatedDate" to cleanDate,
            "content" to cleanContent.take(60000),
            "summaryOfChanges" to cleanSummary,
            "requiresReacceptance" to requiresReacceptance,
            "latestRevisionId" to revRef.id,
            "publishedBy" to uid,
            "publishedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        return try {
            val batch = db.batch()
            batch.set(revRef, revisionPayload)
            batch.set(docRef, activePayload)
            batch.commit().await()
            Result.success(revRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path, auth)
            Result.failure(e)
        }
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String) {
        val firestoreError = unwrapFirestoreException(error)
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception) ?: return
        if (auth.currentUser != null) {
            handleFirestoreError(exceptionToLog, op, path, auth)
        }
    }
}
