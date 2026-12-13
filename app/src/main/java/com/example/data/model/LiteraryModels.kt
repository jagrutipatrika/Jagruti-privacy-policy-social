package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

enum class PostType(
    val code: String,
    val labelEn: String,
    val labelOr: String
) {
    POETRY("POETRY", "Poetry", "କବିତା"),
    STORY("STORY", "Story", "ଗଳ୍ପ"),
    ARTICLE("ARTICLE", "Article", "ପ୍ରବନ୍ଧ"),
    TEXT("TEXT", "Text Post", "ମୁକ୍ତ ଲେଖା"),
    PHOTO("PHOTO", "Photo Essay", "ଫଟୋ ଓ ଲେଖା");

    companion object {
        val creatableTypes: List<PostType> = listOf(POETRY, STORY, ARTICLE, TEXT)
        val creatableCodes: Set<String> = creatableTypes.map { it.code }.toSet()
        val titleRequiredCodes: Set<String> = setOf(POETRY.code, STORY.code, ARTICLE.code)

        fun fromCode(code: String): PostType =
            entries.firstOrNull { it.code == code } ?: TEXT
    }
}

enum class LiteraryLanguage(
    val code: String,
    val label: String
) {
    ODIA("Odia", "ଓଡ଼ିଆ"),
    BILINGUAL("Bilingual", "ଓଡ଼ିଆ + English"),
    ENGLISH("English", "English");

    companion object {
        fun fromCode(code: String): LiteraryLanguage =
            entries.firstOrNull { it.code == code } ?: ODIA
    }
}

object LiteraryTaxonomy {
    val roles: List<Pair<String, String>> = listOf(
        "Poet" to "କବି",
        "Story Writer" to "ଗାଳ୍ପିକ",
        "Article Writer" to "ପ୍ରାବନ୍ଧିକ",
        "Reader" to "ପାଠକ",
        "Teacher" to "ଶିକ୍ଷକ",
        "Student" to "ଛାତ୍ରଛାତ୍ରୀ",
        "Emerging Author" to "ନବୀନ ଲେଖକ",
        "Established Author" to "ପ୍ରତିଷ୍ଠିତ ଲେଖକ",
        "Literary Organization" to "ସାହିତ୍ୟ ଅନୁଷ୍ଠାନ"
    )

    val categories: List<Pair<String, String>> = listOf(
        "Poetry" to "କବିତା",
        "Short Story" to "କ୍ଷୁଦ୍ର ଗଳ୍ପ",
        "Essay & Thought" to "ପ୍ରବନ୍ଧ ଓ ଚିନ୍ତନ",
        "Culture & Heritage" to "ସଂସ୍କୃତି ଓ ଐତିହ୍ୟ",
        "Travelogue" to "ଭ୍ରମଣ କାହାଣୀ",
        "Literary Review" to "ସାହିତ୍ୟ ସମୀକ୍ଷା",
        "Photo Essay" to "ଚିତ୍ର-ରଚନା"
    )

    val creatableCategories: List<Pair<String, String>> =
        categories.filterNot { it.first == "Photo Essay" }

    val reportReasons: List<String> = listOf(
        "Plagiarism / Copyright Violation",
        "Spam or Promotional Content",
        "Harassment or Hate Speech",
        "Prohibited Video / Misleading Media",
        "Other Community Guideline Issue"
    )
}

enum class DefaultAvatarType(
    val code: String,
    val label: String,
    val description: String
) {
    NONE("", "Literary Monogram", "Clean editorial initials fallback"),
    MALE("male", "Male Avatar", "Built-in male Odia writer portrait"),
    FEMALE("female", "Female Avatar", "Built-in female Odia writer portrait");

    companion object {
        fun fromCode(raw: String?): DefaultAvatarType = when (raw?.trim()?.lowercase()) {
            "male" -> MALE
            "female" -> FEMALE
            else -> NONE
        }
    }
}

enum class ProfilePictureSource(val label: String) {
    CUSTOM_UPLOAD("Custom Uploaded Photo"),
    GOOGLE_ACCOUNT("Google Account Photo"),
    DEFAULT_MALE("Built-in Male Avatar"),
    DEFAULT_FEMALE("Built-in Female Avatar"),
    FALLBACK_MONOGRAM("Application Fallback Avatar")
}

data class ResolvedProfilePicture(
    val imageUrl: String?,
    val defaultAvatar: DefaultAvatarType,
    val source: ProfilePictureSource
)

object ProfilePictureResolver {
    fun sanitizeHttpUrl(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank() || trimmed.length > 2048) return ""
        return if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            trimmed
        } else {
            ""
        }
    }

    /**
     * Resolves display avatar strictly using the priority order:
     * 1. User-uploaded custom profile picture (profilePictureUrl)
     * 2. Google account profile picture (googlePhotoUrl)
     * 3. Legacy photoUrl (for pre-migration documents without split fields)
     * 4. User-selected built-in default avatar (male / female)
     * 5. Application fallback literary monogram avatar
     */
    fun resolve(
        profilePictureUrl: String? = null,
        googlePhotoUrl: String? = null,
        legacyPhotoUrl: String? = null,
        defaultAvatarType: String? = null
    ): ResolvedProfilePicture {
        val chosenDefault = DefaultAvatarType.fromCode(defaultAvatarType)
        val custom = sanitizeHttpUrl(profilePictureUrl)
        if (custom.isNotBlank()) {
            return ResolvedProfilePicture(
                imageUrl = custom,
                defaultAvatar = chosenDefault,
                source = ProfilePictureSource.CUSTOM_UPLOAD
            )
        }
        val google = sanitizeHttpUrl(googlePhotoUrl)
        if (google.isNotBlank()) {
            return ResolvedProfilePicture(
                imageUrl = google,
                defaultAvatar = chosenDefault,
                source = ProfilePictureSource.GOOGLE_ACCOUNT
            )
        }
        val legacy = sanitizeHttpUrl(legacyPhotoUrl)
        if (legacy.isNotBlank()) {
            val source = if (legacy.contains("googleusercontent.com", ignoreCase = true)) {
                ProfilePictureSource.GOOGLE_ACCOUNT
            } else {
                ProfilePictureSource.CUSTOM_UPLOAD
            }
            return ResolvedProfilePicture(
                imageUrl = legacy,
                defaultAvatar = chosenDefault,
                source = source
            )
        }
        return when (chosenDefault) {
            DefaultAvatarType.MALE -> ResolvedProfilePicture(
                imageUrl = null,
                defaultAvatar = DefaultAvatarType.MALE,
                source = ProfilePictureSource.DEFAULT_MALE
            )
            DefaultAvatarType.FEMALE -> ResolvedProfilePicture(
                imageUrl = null,
                defaultAvatar = DefaultAvatarType.FEMALE,
                source = ProfilePictureSource.DEFAULT_FEMALE
            )
            DefaultAvatarType.NONE -> ResolvedProfilePicture(
                imageUrl = null,
                defaultAvatar = DefaultAvatarType.NONE,
                source = ProfilePictureSource.FALLBACK_MONOGRAM
            )
        }
    }

    fun resolve(author: AuthorProfile?): ResolvedProfilePicture =
        if (author == null) {
            resolve()
        } else {
            resolve(
                profilePictureUrl = author.profilePictureUrl,
                googlePhotoUrl = author.googlePhotoUrl,
                legacyPhotoUrl = author.photoUrl,
                defaultAvatarType = author.defaultAvatarType
            )
        }

    fun resolveEffectivePhotoUrl(
        profilePictureUrl: String?,
        googlePhotoUrl: String?,
        legacyPhotoUrl: String? = null
    ): String =
        sanitizeHttpUrl(profilePictureUrl).ifBlank {
            sanitizeHttpUrl(googlePhotoUrl).ifBlank {
                sanitizeHttpUrl(legacyPhotoUrl)
            }
        }
}

@IgnoreExtraProperties
data class AuthorProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val authorId: String = "",
    val displayName: String = "",
    val odiaName: String = "",
    val handle: String = "",
    val usernameLowercase: String = "",
    val accountStatus: String = "active",
    val usernameConfirmed: Boolean = true,
    val authProviders: List<String> = emptyList(),
    val role: String = "Reader",
    val bio: String = "",
    val location: String = "Odisha",
    val photoUrl: String = "",
    val profilePictureUrl: String = "",
    val profilePictureStoragePath: String = "",
    val googlePhotoUrl: String = "",
    val defaultAvatarType: String = DefaultAvatarType.NONE.code,
    val followerCount: Long = 0L,
    val followingCount: Long = 0L,
    val postsCount: Long = 0L,
    @field:PropertyName("isPublic")
    @get:PropertyName("isPublic")
    val isPublic: Boolean = true,
    @field:PropertyName("isVerified")
    @get:PropertyName("isVerified")
    val isVerified: Boolean = false,
    val verifiedAt: Timestamp? = null,
    val verifiedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedAvatar(): ResolvedProfilePicture = ProfilePictureResolver.resolve(this)

    fun hasCustomProfilePicture(): Boolean =
        resolvedAvatar().source == ProfilePictureSource.CUSTOM_UPLOAD
}

@IgnoreExtraProperties
data class LiteraryPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorRole: String = "",
    val postType: String = PostType.TEXT.code,
    val category: String = "Poetry",
    val language: String = LiteraryLanguage.ODIA.code,
    val title: String = "",
    val body: String = "",
    val tags: List<String> = emptyList(),
    val imageBase64: String? = null,
    val readingMinutes: Long = 1L,
    val appreciationCount: Long = 0L,
    val commentCount: Long = 0L,
    val status: String = "published",
    val announcementType: String = "",
    @field:PropertyName("isAdminAnnouncement")
    @get:PropertyName("isAdminAnnouncement")
    val isAdminAnnouncement: Boolean = false,
    val notifyAllAuthors: Boolean = false,
    val notificationTriggered: Boolean = false,
    val moderationReason: String = "",
    val moderatedBy: String = "",
    val moderatedAt: Timestamp? = null,
    val lastReportId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: PostType get() = PostType.fromCode(postType)
}

@IgnoreExtraProperties
data class LiteraryComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorRole: String = "",
    val body: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class FollowRelation(
    @DocumentId val id: String = "",
    val targetAuthorId: String = "",
    val targetName: String = "",
    val targetRole: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class FollowerRelation(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val followerName: String = "",
    val followerRole: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class FollowConnectionItem(
    val authorId: String,
    val displayName: String,
    val odiaName: String = "",
    val handle: String = "",
    val role: String = "Writer",
    val photoUrl: String = "",
    val profilePictureUrl: String = "",
    val googlePhotoUrl: String = "",
    val defaultAvatarType: String = "",
    val isVerified: Boolean = false,
    val profile: AuthorProfile? = null
)

@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val blockedAuthorId: String = "",
    val blockedName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class BookmarkItem(
    @DocumentId val id: String = "",
    val postId: String = "",
    val title: String = "",
    val authorName: String = "",
    val postType: String = PostType.TEXT.code,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ModerationReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val postId: String = "",
    val postTitle: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class UserReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reportedUserId: String = "",
    val reportedUserName: String = "",
    val conversationId: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantHandles: Map<String, String> = emptyMap(),
    val participantPhotos: Map<String, String> = emptyMap(),
    val unreadCounts: Map<String, Long> = emptyMap(),
    val lastReadAt: Map<String, Timestamp> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun otherParticipantId(currentUserId: String): String =
        participantIds.firstOrNull { it != currentUserId } ?: ""

    fun unreadCountFor(userId: String): Int =
        (unreadCounts[userId] ?: 0L).toInt().coerceAtLeast(0)
}

@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val memberUids: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val senderPhotoUrl: String = "",
    val recipientId: String = "",
    val text: String = "",
    @field:PropertyName("isRead")
    @get:PropertyName("isRead")
    val isRead: Boolean = false,
    val readAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class AdminMember(
    @DocumentId val id: String = "",
    val adminId: String = "",
    val displayName: String = "",
    val grantedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

fun canonicalConversationId(uidA: String, uidB: String): String =
    if (uidA < uidB) "${uidA}_${uidB}" else "${uidB}_${uidA}"

enum class AnnouncementCategory(
    val code: String,
    val labelOr: String,
    val description: String
) {
    ANNOUNCEMENT("Announcement", "ଘୋଷଣା", "Official Jagruti Patrika announcement"),
    GENERAL_NOTICE("General Notice", "ସାଧାରଣ ସୂଚନା", "General information or community notice"),
    IMPORTANT_UPDATE("Important Update", "ଗୁରୁତ୍ୱପୂର୍ଣ୍ଣ ସୂଚନା", "Important platform or editorial update"),
    LITERARY_EVENT("Literary Event", "ସାହିତ୍ୟ ଉତ୍ସବ", "Literary gathering, seminar, or festival"),
    COMPETITION("Competition", "ପ୍ରତିଯୋଗିତା", "Writing competition or award submission"),
    OPEN_MIC("Open Mic", "ମୁକ୍ତ ମଞ୍ଚ", "Poetry & storytelling Open Mic session"),
    MAGAZINE_PUBLICATION("Magazine Publication", "ପତ୍ରିକା ପ୍ରକାଶନ", "New Jagruti Patrika magazine issue"),
    ADMIN_MESSAGE("Admin Message", "ପ୍ରଶାସନିକ ବାର୍ତ୍ତା", "Important message from Editorial Desk");

    companion object {
        fun fromCode(code: String): AnnouncementCategory =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ANNOUNCEMENT
    }
}

@IgnoreExtraProperties
data class AdminNotification(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val announcementType: String = AnnouncementCategory.ANNOUNCEMENT.code,
    val postType: String = PostType.TEXT.code,
    val headerTitle: String = "ଜାଗୃତି ପତ୍ରିକା – ନୂତନ ସୂଚନା",
    val postTitle: String = "",
    val previewText: String = "",
    val deliveryStatus: String = "pending",
    val targetedAuthorsCount: Long = 0L,
    val targetedTokensCount: Long = 0L,
    val deliveredCount: Long = 0L,
    val failedCount: Long = 0L,
    val lastError: String? = null,
    @ServerTimestamp val publishedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class UserNotificationState(
    @DocumentId val id: String = "",
    val notificationId: String = "",
    val userId: String = "",
    @field:PropertyName("isRead")
    @get:PropertyName("isRead")
    val isRead: Boolean = false,
    val readAt: Timestamp? = null
)

@IgnoreExtraProperties
data class NotificationPreferences(
    val userId: String = "",
    val pushEnabled: Boolean = true,
    val announcementsEnabled: Boolean = true,
    val allReadBeforeAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class UserDeviceToken(
    @DocumentId val id: String = "",
    val deviceId: String = "",
    val userId: String = "",
    val fcmToken: String = "",
    val pushEnabled: Boolean = true,
    val platform: String = "android",
    val deviceLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class NotificationFeedItem(
    val notification: AdminNotification,
    val isRead: Boolean
) {
    val id: String get() = notification.postId.ifBlank { notification.id }
    val postId: String get() = notification.postId.ifBlank { notification.id }
}

fun buildNotificationPreviewText(title: String, body: String, maxLen: Int = 220): String {
    val cleanBody = body.replace(Regex("\\s+"), " ").trim()
    val fallback = if (cleanBody.isNotBlank()) cleanBody else title.trim()
    val base = fallback.ifBlank { "A new announcement has been published by Jagruti Patrika Admin. Tap to read more." }
    return if (base.length <= maxLen) base else base.take(maxLen - 1).trimEnd() + "…"
}

fun resolveNotificationFeedItems(
    notifications: List<AdminNotification>,
    statesById: Map<String, UserNotificationState>,
    allReadBeforeAt: Timestamp?
): List<NotificationFeedItem> =
    notifications
        .filter { it.postId.isNotBlank() || it.id.isNotBlank() }
        .distinctBy { it.postId.ifBlank { it.id } }
        .sortedByDescending { it.publishedAt ?: Timestamp(0, 0) }
        .map { notif ->
            val key = notif.postId.ifBlank { notif.id }
            val state = statesById[key]
            val coveredByWatermark = allReadBeforeAt != null &&
                notif.publishedAt != null &&
                !notif.publishedAt.toDate().after(allReadBeforeAt.toDate())
            NotificationFeedItem(
                notification = notif,
                isRead = state?.isRead == true || coveredByWatermark
            )
        }
