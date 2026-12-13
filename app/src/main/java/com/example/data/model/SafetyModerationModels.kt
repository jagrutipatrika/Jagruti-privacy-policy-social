package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest

enum class ReportReason(val label: String) {
    HARASSMENT("Harassment or bullying"),
    HATE_SPEECH("Hate speech or discriminatory content"),
    THREATS_ABUSE("Threats or abusive behaviour"),
    PLAGIARISM_COPYRIGHT("Plagiarism or copyright infringement"),
    IMPERSONATION("Impersonation or fake account"),
    SPAM("Spam or unwanted promotion"),
    EXPLICIT_CONTENT("Explicit or inappropriate content"),
    FRAUDULENT("Fraudulent or misleading content"),
    OTHER("Other");

    companion object {
        val allLabels: List<String> = entries.map { it.label }

        fun fromLabel(value: String): ReportReason =
            entries.firstOrNull { it.label.equals(value.trim(), ignoreCase = true) } ?: OTHER
    }
}

enum class ReportContentType(val code: String, val displayLabel: String) {
    USER_PROFILE("USER_PROFILE", "User Profile"),
    USERNAME_PROFILE("USERNAME_PROFILE", "Username & Profile Info"),
    POETRY("POETRY", "Poem"),
    STORY("STORY", "Story"),
    ARTICLE("ARTICLE", "Literary Article"),
    TEXT("TEXT", "Literary Post"),
    PHOTO("PHOTO", "Photo Essay"),
    COMMENT("COMMENT", "Comment / Reply"),
    DIRECT_MESSAGE("DIRECT_MESSAGE", "Private Message");

    companion object {
        fun fromCode(code: String): ReportContentType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: TEXT

        fun fromPost(post: LiteraryPost): ReportContentType =
            when (post.postType.uppercase()) {
                "POETRY" -> POETRY
                "STORY" -> STORY
                "ARTICLE" -> ARTICLE
                "PHOTO" -> PHOTO
                else -> TEXT
            }
    }
}

enum class ReportStatus(val code: String, val displayLabel: String) {
    PENDING("pending", "Pending"),
    UNDER_REVIEW("under_review", "Under Review"),
    RESOLVED("resolved", "Resolved"),
    REJECTED("rejected", "Rejected");

    companion object {
        fun fromCode(code: String): ReportStatus =
            when (code.lowercase()) {
                "under_review" -> UNDER_REVIEW
                "resolved", "reviewed" -> RESOLVED
                "rejected", "dismissed" -> REJECTED
                else -> PENDING
            }
    }
}

enum class ReportPriority(val code: String, val displayLabel: String) {
    NORMAL("normal", "Normal"),
    HIGH("high", "High Priority"),
    URGENT("urgent", "Urgent");

    companion object {
        fun fromCode(code: String): ReportPriority =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: NORMAL
    }
}

enum class ContentModerationStatus(val code: String, val displayLabel: String) {
    PUBLISHED("published", "Published"),
    UNDER_REVIEW("under_review", "Under Review"),
    REMOVED("removed", "Removed"),
    REJECTED("rejected", "Rejected");

    companion object {
        fun fromCode(code: String): ContentModerationStatus =
            when (code.lowercase()) {
                "under_review", "flagged" -> UNDER_REVIEW
                "removed" -> REMOVED
                "rejected" -> REJECTED
                else -> PUBLISHED
            }

        fun isRestricted(status: String): Boolean =
            status.lowercase() in setOf("under_review", "removed", "rejected", "flagged")
    }
}

enum class AccountModerationActionType(val code: String, val displayLabel: String) {
    WARNING("warning", "Formal Warning"),
    PUBLISHING_RESTRICTION("publishing_restriction", "Temporary Publishing Restriction"),
    MESSAGING_RESTRICTION("messaging_restriction", "Temporary Messaging Restriction"),
    TEMPORARY_SUSPENSION("temporary_suspension", "Temporary Account Suspension"),
    PERMANENT_TERMINATION("permanent_termination", "Permanent Account Termination"),
    CONTENT_REMOVED("content_removed", "Content Removed by Moderation"),
    CONTENT_UNDER_REVIEW("content_under_review", "Content Placed Under Review");

    companion object {
        fun fromCode(code: String): AccountModerationActionType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: WARNING
    }
}

enum class AppealStatus(val code: String, val displayLabel: String) {
    NONE("none", "Not Appealed"),
    PENDING("pending", "Appeal Pending"),
    UNDER_REVIEW("under_review", "Appeal Under Review"),
    APPROVED("approved", "Appeal Approved"),
    REJECTED("rejected", "Appeal Rejected");

    companion object {
        fun fromCode(code: String): AppealStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: NONE
    }
}

enum class AppealType(val code: String, val displayLabel: String) {
    ACCOUNT_ACTION("account_action", "Account Warning / Restriction Appeal"),
    CONTENT_MODERATION("content_moderation", "Content Moderation Appeal"),
    COPYRIGHT_COUNTER_NOTICE("copyright_counter_notice", "Copyright Counter-Notice");

    companion object {
        fun fromCode(code: String): AppealType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ACCOUNT_ACTION
    }
}

fun buildSafetyReportDedupeKey(
    reporterId: String,
    contentType: String,
    contentId: String
): String {
    val raw = "${reporterId.trim()}|${contentType.trim().uppercase()}|${contentId.trim()}"
    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    val hex = digest.joinToString("") { "%02x".format(it) }.take(32)
    return "rep_$hex"
}

@IgnoreExtraProperties
data class SafetyReport(
    @DocumentId val id: String = "",
    val reportId: String = "",
    val reporterId: String = "",
    val reportedUserId: String = "",
    val reportedUserName: String = "",
    val reportedUserHandle: String = "",
    val contentId: String = "",
    val contentType: String = ReportContentType.TEXT.code,
    val postId: String = "",
    val conversationId: String = "",
    val contentPreview: String = "",
    val reason: String = ReportReason.OTHER.label,
    val description: String = "",
    val priority: String = ReportPriority.NORMAL.code,
    val status: String = ReportStatus.PENDING.code,
    val resolutionReason: String = "",
    val moderatedBy: String? = null,
    val moderatedAt: Timestamp? = null,
    val dedupeKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveId: String get() = reportId.ifBlank { id }
    val statusEnum: ReportStatus get() = ReportStatus.fromCode(status)
    val priorityEnum: ReportPriority get() = ReportPriority.fromCode(priority)
    val contentTypeEnum: ReportContentType get() = ReportContentType.fromCode(contentType)
}

@IgnoreExtraProperties
data class CopyrightComplaint(
    @DocumentId val id: String = "",
    val complaintId: String = "",
    val reporterId: String = "",
    val reportedUserId: String = "",
    val reportedAuthorName: String = "",
    val complainantName: String = "",
    val contactEmail: String = "",
    val originalWorkDescription: String = "",
    val infringingTargetId: String = "",
    val infringingTargetUrlOrTitle: String = "",
    val infringementExplanation: String = "",
    val evidenceReference: String = "",
    val goodFaithDeclared: Boolean = false,
    val status: String = "pending",
    val adminNotes: String = "",
    val reviewedBy: String? = null,
    val reviewedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveId: String get() = complaintId.ifBlank { id }
}

@IgnoreExtraProperties
data class UserSafetyState(
    @DocumentId val id: String = "",
    val userId: String = "",
    val accountStatus: String = "active",
    val publishingRestrictedUntil: Timestamp? = null,
    val messagingRestrictedUntil: Timestamp? = null,
    val suspendedUntil: Timestamp? = null,
    @field:PropertyName("isTerminated")
    @get:PropertyName("isTerminated")
    val isTerminated: Boolean = false,
    val warningCount: Long = 0L,
    val activeReason: String = "",
    val lastActionId: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isCurrentlyTerminated(): Boolean =
        isTerminated || accountStatus.equals("terminated", ignoreCase = true)

    fun isCurrentlySuspended(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (isCurrentlyTerminated()) return true
        if (accountStatus.equals("suspended", ignoreCase = true)) {
            val until = suspendedUntil?.toDate()?.time
            return until == null || until > nowMillis
        }
        val until = suspendedUntil?.toDate()?.time
        return until != null && until > nowMillis
    }

    fun isPublishingBlocked(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (isCurrentlySuspended(nowMillis)) return true
        val until = publishingRestrictedUntil?.toDate()?.time
        return until != null && until > nowMillis
    }

    fun isMessagingBlocked(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (isCurrentlySuspended(nowMillis)) return true
        val until = messagingRestrictedUntil?.toDate()?.time
        return until != null && until > nowMillis
    }

    fun hasAnyRestrictionOrWarning(nowMillis: Long = System.currentTimeMillis()): Boolean =
        warningCount > 0 || isPublishingBlocked(nowMillis) || isMessagingBlocked(nowMillis)
}

@IgnoreExtraProperties
data class AccountModerationAction(
    @DocumentId val id: String = "",
    val actionId: String = "",
    val userId: String = "",
    val actionType: String = AccountModerationActionType.WARNING.code,
    val reason: String = "",
    val relatedReportId: String = "",
    val relatedPostId: String = "",
    val relatedComplaintId: String = "",
    val adminUid: String = "",
    @ServerTimestamp val startedAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
    val appealStatus: String = AppealStatus.NONE.code,
    @field:PropertyName("isActive")
    @get:PropertyName("isActive")
    val isActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val effectiveId: String get() = actionId.ifBlank { id }
    val actionTypeEnum: AccountModerationActionType get() = AccountModerationActionType.fromCode(actionType)
    val appealStatusEnum: AppealStatus get() = AppealStatus.fromCode(appealStatus)
}

@IgnoreExtraProperties
data class ModerationAppeal(
    @DocumentId val id: String = "",
    val appealId: String = "",
    val userId: String = "",
    val appellantName: String = "",
    val appealType: String = AppealType.ACCOUNT_ACTION.code,
    val actionId: String = "",
    val postId: String = "",
    val complaintId: String = "",
    val explanation: String = "",
    val goodFaithStatement: Boolean = false,
    val evidenceReference: String = "",
    val status: String = AppealStatus.PENDING.code,
    val decisionReason: String = "",
    val decidedBy: String? = null,
    val decidedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveId: String get() = appealId.ifBlank { id }
    val statusEnum: AppealStatus get() = AppealStatus.fromCode(status)
    val typeEnum: AppealType get() = AppealType.fromCode(appealType)
}

@IgnoreExtraProperties
data class ModerationAuditLog(
    @DocumentId val id: String = "",
    val logId: String = "",
    val adminUid: String = "",
    val actionType: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val affectedUserId: String = "",
    val reason: String = "",
    val previousValue: String = "",
    val newValue: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class SafetyNotification(
    @DocumentId val id: String = "",
    val notificationId: String = "",
    val userId: String = "",
    val category: String = "moderation",
    val title: String = "",
    val message: String = "",
    val actionId: String = "",
    val relatedPostId: String = "",
    val relatedAppealId: String = "",
    @field:PropertyName("isRead")
    @get:PropertyName("isRead")
    val isRead: Boolean = false,
    val readAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val effectiveId: String get() = notificationId.ifBlank { id }
}

data class ReportDialogRequest(
    val contentType: ReportContentType,
    val contentId: String,
    val reportedUserId: String,
    val reportedUserName: String,
    val reportedUserHandle: String = "",
    val contentPreview: String = "",
    val postId: String = "",
    val conversationId: String = ""
)
