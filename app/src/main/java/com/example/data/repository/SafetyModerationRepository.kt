package com.example.data.repository

import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.firestore.unwrapFirestoreException
import com.example.data.model.AccountModerationAction
import com.example.data.model.AccountModerationActionType
import com.example.data.model.AppealStatus
import com.example.data.model.AppealType
import com.example.data.model.ContentModerationStatus
import com.example.data.model.CopyrightComplaint
import com.example.data.model.ModerationAppeal
import com.example.data.model.ModerationAuditLog
import com.example.data.model.ReportDialogRequest
import com.example.data.model.ReportPriority
import com.example.data.model.ReportReason
import com.example.data.model.ReportStatus
import com.example.data.model.SafetyNotification
import com.example.data.model.SafetyReport
import com.example.data.model.UserSafetyState
import com.example.data.model.buildSafetyReportDedupeKey
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

class DuplicateSafetyReportException(message: String) : IllegalStateException(message)

class SafetyModerationRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing moderation features.")

    private fun serverEstimatedSnapshot(snap: DocumentSnapshot): DocumentSnapshot.ServerTimestampBehavior =
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    // --- Real-Time Streams ---

    fun observeMySafetyState(uid: String): Flow<UserSafetyState?> =
        db.collection("users").document(uid).collection("safetyState").document("current")
            .snapshots()
            .map { snap ->
                if (!snap.exists()) {
                    null
                } else {
                    val data = snap.getData(serverEstimatedSnapshot(snap)) ?: return@map null
                    UserSafetyState(
                        id = snap.id,
                        userId = data["userId"] as? String ?: uid,
                        accountStatus = data["accountStatus"] as? String ?: "active",
                        publishingRestrictedUntil = data["publishingRestrictedUntil"] as? Timestamp,
                        messagingRestrictedUntil = data["messagingRestrictedUntil"] as? Timestamp,
                        suspendedUntil = data["suspendedUntil"] as? Timestamp,
                        isTerminated = data["isTerminated"] as? Boolean ?: false,
                        warningCount = (data["warningCount"] as? Number)?.toLong() ?: 0L,
                        activeReason = data["activeReason"] as? String ?: "",
                        lastActionId = data["lastActionId"] as? String ?: "",
                        updatedBy = data["updatedBy"] as? String ?: "",
                        updatedAt = data["updatedAt"] as? Timestamp
                    )
                }
            }
            .catch { error ->
                val fsErr = unwrapFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                handleFirestoreError(error, OperationType.GET, "users/$uid/safetyState/current", auth)
                emit(null)
            }

    fun observeMyModerationActions(uid: String): Flow<List<AccountModerationAction>> =
        db.collection("moderationActions")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(AccountModerationAction::class.java)?.copy(id = doc.id)
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = unwrapFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "moderationActions", auth)
                emit(emptyList())
            }

    fun observeMyAppeals(uid: String): Flow<List<ModerationAppeal>> =
        db.collection("moderationAppeals")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(ModerationAppeal::class.java)?.copy(id = doc.id)
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = unwrapFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "moderationAppeals", auth)
                emit(emptyList())
            }

    fun observeMySafetyNotifications(uid: String): Flow<List<SafetyNotification>> =
        db.collection("users").document(uid).collection("safetyNotifications")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    val obj = doc.toObject(SafetyNotification::class.java)?.copy(id = doc.id)
                    val est = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    obj?.copy(createdAt = obj.createdAt ?: est)
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = unwrapFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "users/$uid/safetyNotifications", auth)
                emit(emptyList())
            }

    fun observeMySafetyReports(uid: String): Flow<List<SafetyReport>> =
        db.collection("safetyReports")
            .whereEqualTo("reporterId", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(SafetyReport::class.java)?.copy(id = doc.id)
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = unwrapFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "safetyReports", auth)
                emit(emptyList())
            }

    fun observeMyCopyrightComplaints(uid: String): Flow<List<CopyrightComplaint>> =
        db.collection("copyrightComplaints")
            .whereEqualTo("reporterId", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(CopyrightComplaint::class.java)?.copy(id = doc.id)
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val fsErr = unwrapFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "copyrightComplaints", auth)
                emit(emptyList())
            }

    // --- Admin Streams ---

    fun observeAllSafetyReportsForAdmin(): Flow<List<SafetyReport>> =
        db.collection("safetyReports")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(SafetyReport::class.java)?.copy(id = doc.id)
                }
            }
            .catch { error ->
                val fsErr = unwrapFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "safetyReports(admin)", auth)
                emit(emptyList())
            }

    fun observeAllCopyrightComplaintsForAdmin(): Flow<List<CopyrightComplaint>> =
        db.collection("copyrightComplaints")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(CopyrightComplaint::class.java)?.copy(id = doc.id)
                }
            }
            .catch { error ->
                val fsErr = unwrapFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "copyrightComplaints(admin)", auth)
                emit(emptyList())
            }

    fun observeAllModerationActionsForAdmin(): Flow<List<AccountModerationAction>> =
        db.collection("moderationActions")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(AccountModerationAction::class.java)?.copy(id = doc.id)
                }
            }
            .catch { error ->
                val fsErr = unwrapFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "moderationActions(admin)", auth)
                emit(emptyList())
            }

    fun observeAllAppealsForAdmin(): Flow<List<ModerationAppeal>> =
        db.collection("moderationAppeals")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(ModerationAppeal::class.java)?.copy(id = doc.id)
                }
            }
            .catch { error ->
                val fsErr = unwrapFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "moderationAppeals(admin)", auth)
                emit(emptyList())
            }

    fun observeAuditLogsForAdmin(): Flow<List<ModerationAuditLog>> =
        db.collection("moderationAuditLogs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(200)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(ModerationAuditLog::class.java)?.copy(id = doc.id)
                }
            }
            .catch { error ->
                val fsErr = unwrapFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "moderationAuditLogs", auth)
                emit(emptyList())
            }

    // --- PART A: User Safety Reporting ---

    suspend fun submitSafetyReport(
        request: ReportDialogRequest,
        reason: ReportReason,
        description: String
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val reportedUid = request.reportedUserId.trim()
        val contentId = request.contentId.trim()
        if (reportedUid.isBlank() || contentId.isBlank()) {
            return Result.failure(IllegalArgumentException("Missing content or account identifier for report."))
        }
        if (reportedUid == uid) {
            return Result.failure(IllegalArgumentException("You cannot submit a report against your own account or content."))
        }
        val dedupeKey = buildSafetyReportDedupeKey(uid, request.contentType.code, contentId)
        val dedupeRef = db.collection("safetyReportDedupe").document(dedupeKey)
        val reportRef = db.collection("safetyReports").document()
        val reportId = reportRef.id

        return try {
            val existingDedupe = dedupeRef.get().await()
            if (existingDedupe.exists()) {
                return Result.failure(
                    DuplicateSafetyReportException(
                        "You have already reported this item. Our moderation team will review your existing report."
                    )
                )
            }

            val payload = hashMapOf<String, Any>(
                "reportId" to reportId,
                "reporterId" to uid,
                "reportedUserId" to reportedUid,
                "reportedUserName" to request.reportedUserName.trim().ifBlank { "Author" }.take(60),
                "reportedUserHandle" to request.reportedUserHandle.trim().take(40),
                "contentId" to contentId.take(128),
                "contentType" to request.contentType.code,
                "postId" to request.postId.trim().take(128),
                "conversationId" to request.conversationId.trim().take(128),
                "contentPreview" to request.contentPreview.trim().take(300),
                "reason" to reason.label,
                "description" to description.trim().take(1000),
                "priority" to ReportPriority.NORMAL.code,
                "status" to ReportStatus.PENDING.code,
                "dedupeKey" to dedupeKey,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val dedupePayload = hashMapOf<String, Any>(
                "dedupeKey" to dedupeKey,
                "reportId" to reportId,
                "reporterId" to uid,
                "contentType" to request.contentType.code,
                "contentId" to contentId.take(128),
                "createdAt" to FieldValue.serverTimestamp()
            )

            // Atomic batch: never creates any notification to reportedUserId
            val batch = db.batch()
            batch.set(dedupeRef, dedupePayload)
            batch.set(reportRef, payload)
            batch.commit().await()
            Result.success(reportId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, reportRef.path, auth)
            Result.failure(e)
        }
    }

    // --- PART E: Copyright & Plagiarism Complaints ---

    suspend fun submitCopyrightComplaint(
        complainantName: String,
        contactEmail: String,
        originalWorkDescription: String,
        infringingTargetId: String,
        infringingTargetUrlOrTitle: String,
        infringementExplanation: String,
        evidenceReference: String,
        reportedUserId: String,
        reportedAuthorName: String,
        goodFaithDeclared: Boolean
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanName = complainantName.trim()
        val cleanEmail = contactEmail.trim()
        val cleanOrig = originalWorkDescription.trim()
        val cleanTarget = infringingTargetUrlOrTitle.trim()
        val cleanExplanation = infringementExplanation.trim()

        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Please enter the complainant's full name."))
        }
        if (cleanEmail.length < 5 || !cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Please provide a valid contact email address."))
        }
        if (cleanOrig.length < 10) {
            return Result.failure(IllegalArgumentException("Please describe your original work in at least 10 characters."))
        }
        if (cleanTarget.length < 2) {
            return Result.failure(IllegalArgumentException("Please identify the reported work title, ID, or reference."))
        }
        if (cleanExplanation.length < 10) {
            return Result.failure(IllegalArgumentException("Please explain the alleged infringement in at least 10 characters."))
        }
        if (!goodFaithDeclared) {
            return Result.failure(IllegalArgumentException("You must confirm the good-faith declaration before submitting."))
        }

        val complaintRef = db.collection("copyrightComplaints").document()
        val complaintId = complaintRef.id
        return try {
            val payload = hashMapOf<String, Any>(
                "complaintId" to complaintId,
                "reporterId" to uid,
                "reportedUserId" to reportedUserId.trim().take(128),
                "reportedAuthorName" to reportedAuthorName.trim().take(60),
                "complainantName" to cleanName.take(100),
                "contactEmail" to cleanEmail.take(160),
                "originalWorkDescription" to cleanOrig.take(2000),
                "infringingTargetId" to infringingTargetId.trim().take(128),
                "infringingTargetUrlOrTitle" to cleanTarget.take(300),
                "infringementExplanation" to cleanExplanation.take(2000),
                "evidenceReference" to evidenceReference.trim().take(500),
                "goodFaithDeclared" to true,
                "status" to "pending",
                "adminNotes" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            complaintRef.set(payload).await()
            Result.success(complaintId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, complaintRef.path, auth)
            Result.failure(e)
        }
    }

    // --- PART B: Admin Report Moderation & Audit ---

    suspend fun updateSafetyReport(
        report: SafetyReport,
        newStatus: ReportStatus,
        newPriority: ReportPriority = report.priorityEnum,
        resolutionReason: String = ""
    ): Result<Unit> {
        val adminUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val reportId = report.effectiveId
        if (reportId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid report ID."))
        }
        val reportRef = db.collection("safetyReports").document(reportId)
        val auditRef = db.collection("moderationAuditLogs").document()

        return try {
            val cleanReason = resolutionReason.trim().take(600)
            val updates = hashMapOf<String, Any>(
                "status" to newStatus.code,
                "priority" to newPriority.code,
                "resolutionReason" to cleanReason,
                "moderatedBy" to adminUid,
                "moderatedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val auditPayload = hashMapOf<String, Any>(
                "logId" to auditRef.id,
                "adminUid" to adminUid,
                "actionType" to "report_${newStatus.code}",
                "targetType" to "safetyReport",
                "targetId" to reportId,
                "affectedUserId" to report.reportedUserId.take(128),
                "reason" to cleanReason.ifBlank { "Updated report status to ${newStatus.displayLabel} (${newPriority.displayLabel})" }.take(600),
                "previousValue" to "${report.status}/${report.priority}",
                "newValue" to "${newStatus.code}/${newPriority.code}",
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.update(reportRef, updates)
            batch.set(auditRef, auditPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, reportRef.path, auth)
            Result.failure(e)
        }
    }

    // --- PART D & H: Admin Content Moderation Status System ---

    suspend fun moderatePostWithReason(
        postId: String,
        postTitle: String,
        authorId: String,
        previousStatus: String,
        newStatus: ContentModerationStatus,
        reason: String,
        relatedReportId: String = ""
    ): Result<Unit> {
        val adminUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanPostId = postId.trim()
        if (cleanPostId.isBlank()) return Result.failure(IllegalArgumentException("Missing post ID."))
        val cleanReason = reason.trim().ifBlank {
            when (newStatus) {
                ContentModerationStatus.UNDER_REVIEW -> "Placed under editorial safety review."
                ContentModerationStatus.REMOVED -> "Removed for violating Jagruti Patrika community guidelines."
                ContentModerationStatus.REJECTED -> "Submission rejected during editorial moderation."
                ContentModerationStatus.PUBLISHED -> "Approved and restored by editorial moderation."
            }
        }.take(600)

        val postRef = db.collection("posts").document(cleanPostId)
        val auditRef = db.collection("moderationAuditLogs").document()

        return try {
            val batch = db.batch()
            batch.update(
                postRef,
                mapOf(
                    "status" to newStatus.code,
                    "moderatedAt" to FieldValue.serverTimestamp(),
                    "moderatedBy" to adminUid,
                    "moderationReason" to cleanReason,
                    "lastReportId" to relatedReportId.trim().take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val label = postTitle.trim().ifBlank { "Literary submission" }.take(80)
            if (authorId.isNotBlank() && authorId != adminUid &&
                (newStatus == ContentModerationStatus.REMOVED ||
                    newStatus == ContentModerationStatus.UNDER_REVIEW ||
                    newStatus == ContentModerationStatus.REJECTED ||
                    (newStatus == ContentModerationStatus.PUBLISHED && previousStatus != "published"))
            ) {
                val notifRef = db.collection("users").document(authorId)
                    .collection("safetyNotifications").document()

                val actionId = if (newStatus == ContentModerationStatus.REMOVED || newStatus == ContentModerationStatus.UNDER_REVIEW) {
                    val actionRef = db.collection("moderationActions").document()
                    val actionType = if (newStatus == ContentModerationStatus.REMOVED) {
                        AccountModerationActionType.CONTENT_REMOVED.code
                    } else {
                        AccountModerationActionType.CONTENT_UNDER_REVIEW.code
                    }
                    batch.set(
                        actionRef,
                        hashMapOf(
                            "actionId" to actionRef.id,
                            "userId" to authorId,
                            "actionType" to actionType,
                            "reason" to cleanReason,
                            "relatedReportId" to relatedReportId.trim().take(128),
                            "relatedPostId" to cleanPostId,
                            "relatedComplaintId" to "",
                            "adminUid" to adminUid,
                            "startedAt" to FieldValue.serverTimestamp(),
                            "appealStatus" to AppealStatus.NONE.code,
                            "isActive" to true,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    actionRef.id
                } else {
                    ""
                }

                val (title, body) = when (newStatus) {
                    ContentModerationStatus.REMOVED ->
                        "Work Removed by Moderation" to "Your work \"$label\" was removed. Reason: $cleanReason. You may submit an appeal in Account Safety."
                    ContentModerationStatus.UNDER_REVIEW ->
                        "Work Placed Under Review" to "Your work \"$label\" is temporarily hidden during moderation review. Reason: $cleanReason."
                    ContentModerationStatus.REJECTED ->
                        "Work Rejected by Editorial Review" to "Your work \"$label\" was rejected. Reason: $cleanReason."
                    ContentModerationStatus.PUBLISHED ->
                        "Work Restored" to "Your work \"$label\" has been restored to Jagruti Patrika."
                }
                batch.set(
                    notifRef,
                    hashMapOf(
                        "notificationId" to notifRef.id,
                        "userId" to authorId,
                        "category" to "moderation",
                        "title" to title.take(140),
                        "message" to body.take(800),
                        "actionId" to actionId,
                        "relatedPostId" to cleanPostId,
                        "relatedAppealId" to "",
                        "isRead" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.set(
                auditRef,
                hashMapOf(
                    "logId" to auditRef.id,
                    "adminUid" to adminUid,
                    "actionType" to "post_${newStatus.code}",
                    "targetType" to "post",
                    "targetId" to cleanPostId,
                    "affectedUserId" to authorId.take(128),
                    "reason" to cleanReason,
                    "previousValue" to previousStatus.take(200),
                    "newValue" to newStatus.code,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, postRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun deleteReportedCommentWithAudit(
        postId: String,
        commentId: String,
        commentAuthorId: String,
        reason: String,
        relatedReportId: String = ""
    ): Result<Unit> {
        val adminUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanPostId = postId.trim()
        val cleanCommentId = commentId.trim()
        if (cleanPostId.isBlank() || cleanCommentId.isBlank()) {
            return Result.failure(IllegalArgumentException("Missing post or comment ID."))
        }
        val cleanReason = reason.trim().ifBlank { "Comment removed by editorial moderation." }.take(600)

        val postRef = db.collection("posts").document(cleanPostId)
        val commentRef = postRef.collection("comments").document(cleanCommentId)
        val auditRef = db.collection("moderationAuditLogs").document()

        return try {
            val postSnap = postRef.get().await()
            val commentSnap = commentRef.get().await()
            val batch = db.batch()
            if (commentSnap.exists()) {
                batch.delete(commentRef)
                val currentCount = postSnap.getLong("commentCount") ?: 0L
                if (postSnap.exists() && currentCount > 0L) {
                    batch.update(postRef, "commentCount", currentCount - 1L)
                }
            }
            if (commentAuthorId.isNotBlank() && commentAuthorId != adminUid) {
                val notifRef = db.collection("users").document(commentAuthorId)
                    .collection("safetyNotifications").document()
                batch.set(
                    notifRef,
                    hashMapOf(
                        "notificationId" to notifRef.id,
                        "userId" to commentAuthorId,
                        "category" to "moderation",
                        "title" to "Comment Removed by Moderation",
                        "message" to "A comment you posted was removed by moderation. Reason: $cleanReason",
                        "actionId" to "",
                        "relatedPostId" to cleanPostId,
                        "relatedAppealId" to "",
                        "isRead" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (relatedReportId.isNotBlank()) {
                val reportRef = db.collection("safetyReports").document(relatedReportId.trim())
                batch.update(
                    reportRef,
                    mapOf(
                        "status" to ReportStatus.RESOLVED.code,
                        "priority" to ReportPriority.NORMAL.code,
                        "resolutionReason" to cleanReason,
                        "moderatedBy" to adminUid,
                        "moderatedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                auditRef,
                hashMapOf(
                    "logId" to auditRef.id,
                    "adminUid" to adminUid,
                    "actionType" to "comment_removed",
                    "targetType" to "comment",
                    "targetId" to "${cleanPostId}_$cleanCommentId".take(128),
                    "affectedUserId" to commentAuthorId.take(128),
                    "reason" to cleanReason,
                    "previousValue" to "visible",
                    "newValue" to "deleted",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, commentRef.path, auth)
            Result.failure(e)
        }
    }

    // --- PART F: Warnings, Restrictions, Suspensions & Terminations ---

    suspend fun applyAccountModerationAction(
        targetUserId: String,
        actionType: AccountModerationActionType,
        reason: String,
        durationDays: Int = 7,
        relatedReportId: String = "",
        relatedPostId: String = "",
        relatedComplaintId: String = ""
    ): Result<String> {
        val adminUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val uid = targetUserId.trim()
        if (uid.isBlank()) return Result.failure(IllegalArgumentException("Missing user ID."))
        if (uid == adminUid) {
            return Result.failure(IllegalArgumentException("Admins cannot apply disciplinary restrictions to their own account."))
        }
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) {
            return Result.failure(IllegalArgumentException("Please specify a clear moderation reason (at least 3 characters)."))
        }

        val stateRef = db.collection("users").document(uid).collection("safetyState").document("current")
        val authorRef = db.collection("authors").document(uid)
        val actionRef = db.collection("moderationActions").document()
        val notifRef = db.collection("users").document(uid).collection("safetyNotifications").document()
        val auditRef = db.collection("moderationAuditLogs").document()

        return try {
            val prevSnap = stateRef.get().await()
            val prevStatus = prevSnap.getString("accountStatus") ?: "active"
            val prevWarnings = prevSnap.getLong("warningCount") ?: 0L
            val prevPubUntil = prevSnap.getTimestamp("publishingRestrictedUntil")
            val prevMsgUntil = prevSnap.getTimestamp("messagingRestrictedUntil")
            val prevSuspUntil = prevSnap.getTimestamp("suspendedUntil")
            val prevTerminated = prevSnap.getBoolean("isTerminated") ?: false

            val safeDays = durationDays.coerceIn(1, 365)
            val expiresAtTs = when (actionType) {
                AccountModerationActionType.PUBLISHING_RESTRICTION,
                AccountModerationActionType.MESSAGING_RESTRICTION,
                AccountModerationActionType.TEMPORARY_SUSPENSION -> {
                    Timestamp(Date(System.currentTimeMillis() + safeDays * 86_400_000L))
                }
                else -> null
            }

            val newWarnings = if (actionType == AccountModerationActionType.WARNING) prevWarnings + 1L else prevWarnings
            val newTerminated = prevTerminated || actionType == AccountModerationActionType.PERMANENT_TERMINATION
            val newPubUntil = if (actionType == AccountModerationActionType.PUBLISHING_RESTRICTION) expiresAtTs else prevPubUntil
            val newMsgUntil = if (actionType == AccountModerationActionType.MESSAGING_RESTRICTION) expiresAtTs else prevMsgUntil
            val newSuspUntil = if (actionType == AccountModerationActionType.TEMPORARY_SUSPENSION) expiresAtTs else prevSuspUntil

            val nowMs = System.currentTimeMillis()
            val newAccountStatus = when {
                newTerminated -> "terminated"
                newSuspUntil != null && newSuspUntil.toDate().time > nowMs -> "suspended"
                (newPubUntil != null && newPubUntil.toDate().time > nowMs) ||
                    (newMsgUntil != null && newMsgUntil.toDate().time > nowMs) -> "restricted"
                else -> "active"
            }

            val statePayload = hashMapOf<String, Any?>(
                "userId" to uid,
                "accountStatus" to newAccountStatus,
                "publishingRestrictedUntil" to newPubUntil,
                "messagingRestrictedUntil" to newMsgUntil,
                "suspendedUntil" to newSuspUntil,
                "isTerminated" to newTerminated,
                "warningCount" to newWarnings,
                "activeReason" to cleanReason.take(600),
                "lastActionId" to actionRef.id,
                "updatedBy" to adminUid,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val actionPayload = hashMapOf<String, Any?>(
                "actionId" to actionRef.id,
                "userId" to uid,
                "actionType" to actionType.code,
                "reason" to cleanReason.take(600),
                "relatedReportId" to relatedReportId.trim().take(128),
                "relatedPostId" to relatedPostId.trim().take(128),
                "relatedComplaintId" to relatedComplaintId.trim().take(128),
                "adminUid" to adminUid,
                "startedAt" to FieldValue.serverTimestamp(),
                "expiresAt" to expiresAtTs,
                "appealStatus" to AppealStatus.NONE.code,
                "isActive" to true,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val (notifCategory, notifTitle, notifBody) = when (actionType) {
                AccountModerationActionType.WARNING -> Triple(
                    "warning",
                    "Account Safety Warning",
                    "You received a formal warning from Jagruti Patrika Moderation: ${cleanReason.take(600)}"
                )
                AccountModerationActionType.PUBLISHING_RESTRICTION -> Triple(
                    "restriction",
                    "Publishing Temporarily Restricted ($safeDays days)",
                    "Your ability to publish new literary works or comments is restricted for $safeDays days. Reason: ${cleanReason.take(600)}. You can appeal in Account Safety."
                )
                AccountModerationActionType.MESSAGING_RESTRICTION -> Triple(
                    "restriction",
                    "Messaging Temporarily Restricted ($safeDays days)",
                    "Your direct messaging privileges are restricted for $safeDays days. Reason: ${cleanReason.take(600)}. You can appeal in Account Safety."
                )
                AccountModerationActionType.TEMPORARY_SUSPENSION -> Triple(
                    "suspension",
                    "Account Temporarily Suspended ($safeDays days)",
                    "Your account is suspended from posting and messaging for $safeDays days. Reason: ${cleanReason.take(600)}. You may review this action and submit an appeal."
                )
                AccountModerationActionType.PERMANENT_TERMINATION -> Triple(
                    "suspension",
                    "Account Permanently Terminated",
                    "Your account has been permanently terminated for severe or repeated policy violations. Reason: ${cleanReason.take(600)}. You may submit a formal appeal."
                )
                else -> Triple(
                    "moderation",
                    "Moderation Notice",
                    "Moderation action recorded: ${cleanReason.take(600)}"
                )
            }

            val batch = db.batch()
            batch.set(stateRef, statePayload)
            val authorSnap = authorRef.get().await()
            if (authorSnap.exists()) {
                val authorUpdates = hashMapOf<String, Any?>(
                    "accountStatus" to newAccountStatus,
                    "publishingRestrictedUntil" to newPubUntil,
                    "messagingRestrictedUntil" to newMsgUntil,
                    "suspendedUntil" to newSuspUntil,
                    "moderationNote" to cleanReason.take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.update(authorRef, authorUpdates)
            }
            batch.set(actionRef, actionPayload)
            batch.set(
                notifRef,
                hashMapOf(
                    "notificationId" to notifRef.id,
                    "userId" to uid,
                    "category" to notifCategory,
                    "title" to notifTitle.take(140),
                    "message" to notifBody.take(800),
                    "actionId" to actionRef.id,
                    "relatedPostId" to relatedPostId.trim().take(128),
                    "relatedAppealId" to "",
                    "isRead" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                auditRef,
                hashMapOf(
                    "logId" to auditRef.id,
                    "adminUid" to adminUid,
                    "actionType" to "account_${actionType.code}",
                    "targetType" to "author",
                    "targetId" to uid,
                    "affectedUserId" to uid,
                    "reason" to cleanReason.take(600),
                    "previousValue" to prevStatus,
                    "newValue" to newAccountStatus,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(actionRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, stateRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun restoreAccountStanding(
        targetUserId: String,
        reason: String
    ): Result<Unit> {
        val adminUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val uid = targetUserId.trim()
        if (uid.isBlank()) return Result.failure(IllegalArgumentException("Missing user ID."))
        val cleanReason = reason.trim().ifBlank { "Account standing restored by editorial admin." }.take(600)

        val stateRef = db.collection("users").document(uid).collection("safetyState").document("current")
        val authorRef = db.collection("authors").document(uid)
        val notifRef = db.collection("users").document(uid).collection("safetyNotifications").document()
        val auditRef = db.collection("moderationAuditLogs").document()

        return try {
            val prevSnap = stateRef.get().await()
            val prevStatus = prevSnap.getString("accountStatus") ?: "active"
            val prevWarnings = prevSnap.getLong("warningCount") ?: 0L

            val batch = db.batch()
            batch.set(
                stateRef,
                hashMapOf(
                    "userId" to uid,
                    "accountStatus" to "active",
                    "isTerminated" to false,
                    "warningCount" to prevWarnings,
                    "activeReason" to "",
                    "lastActionId" to "",
                    "updatedBy" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val authorSnap = authorRef.get().await()
            if (authorSnap.exists()) {
                batch.update(
                    authorRef,
                    hashMapOf<String, Any?>(
                        "accountStatus" to "active",
                        "publishingRestrictedUntil" to null,
                        "messagingRestrictedUntil" to null,
                        "suspendedUntil" to null,
                        "moderationNote" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val activeActions = db.collection("moderationActions")
                .whereEqualTo("userId", uid)
                .get()
                .await()
            activeActions.documents.forEach { doc ->
                if (doc.getBoolean("isActive") == true) {
                    batch.update(doc.reference, mapOf("isActive" to false))
                }
            }
            batch.set(
                notifRef,
                hashMapOf(
                    "notificationId" to notifRef.id,
                    "userId" to uid,
                    "category" to "appeal_decision",
                    "title" to "Account Restrictions Cleared",
                    "message" to "Your Jagruti Patrika account standing has been restored to active. Note: $cleanReason",
                    "actionId" to "",
                    "relatedPostId" to "",
                    "relatedAppealId" to "",
                    "isRead" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                auditRef,
                hashMapOf(
                    "logId" to auditRef.id,
                    "adminUid" to adminUid,
                    "actionType" to "account_restored",
                    "targetType" to "author",
                    "targetId" to uid,
                    "affectedUserId" to uid,
                    "reason" to cleanReason,
                    "previousValue" to prevStatus,
                    "newValue" to "active",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, stateRef.path, auth)
            Result.failure(e)
        }
    }

    // --- PART E: Admin Copyright Review ---

    suspend fun reviewCopyrightComplaint(
        complaint: CopyrightComplaint,
        newStatus: String,
        adminNotes: String
    ): Result<Unit> {
        val adminUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cid = complaint.effectiveId
        if (cid.isBlank()) return Result.failure(IllegalArgumentException("Invalid complaint ID."))
        val allowedStatuses = setOf("pending", "under_review", "upheld_removed", "rejected", "counter_notice_submitted", "resolved")
        if (newStatus !in allowedStatuses) {
            return Result.failure(IllegalArgumentException("Unsupported complaint status."))
        }
        val cleanNotes = adminNotes.trim().take(1000)
        val complaintRef = db.collection("copyrightComplaints").document(cid)
        val auditRef = db.collection("moderationAuditLogs").document()

        return try {
            val batch = db.batch()
            batch.update(
                complaintRef,
                mapOf(
                    "status" to newStatus,
                    "adminNotes" to cleanNotes,
                    "reviewedBy" to adminUid,
                    "reviewedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            var notifiedPostId = ""
            if (newStatus == "upheld_removed" && complaint.infringingTargetId.isNotBlank()) {
                val postRef = db.collection("posts").document(complaint.infringingTargetId.trim())
                val postSnap = postRef.get().await()
                if (postSnap.exists()) {
                    notifiedPostId = postSnap.id
                    batch.update(
                        postRef,
                        mapOf(
                            "status" to ContentModerationStatus.REMOVED.code,
                            "moderatedAt" to FieldValue.serverTimestamp(),
                            "moderatedBy" to adminUid,
                            "moderationReason" to "Removed due to copyright/plagiarism review ($cid).".take(600),
                            "lastReportId" to cid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            // Notify reported author confidentially (NEVER exposing complainant PII/email)
            if ((newStatus == "upheld_removed" || newStatus == "under_review") &&
                complaint.reportedUserId.isNotBlank() &&
                complaint.reportedUserId != adminUid
            ) {
                val notifRef = db.collection("users").document(complaint.reportedUserId)
                    .collection("safetyNotifications").document()
                val (nTitle, nMsg) = if (newStatus == "upheld_removed") {
                    "Copyright Takedown Notice" to "Your work \"${complaint.infringingTargetUrlOrTitle.take(60)}\" was removed following a copyright/plagiarism review (Ref: $cid). Complainant details remain confidential. You may submit a Counter-Notice / Appeal if you hold original rights."
                } else {
                    "Copyright Claim Under Review" to "A copyright/plagiarism inquiry (Ref: $cid) regarding \"${complaint.infringingTargetUrlOrTitle.take(60)}\" is under review. Complainant details remain confidential."
                }
                batch.set(
                    notifRef,
                    hashMapOf(
                        "notificationId" to notifRef.id,
                        "userId" to complaint.reportedUserId,
                        "category" to "copyright_takedown",
                        "title" to nTitle.take(140),
                        "message" to nMsg.take(800),
                        "actionId" to "",
                        "relatedPostId" to notifiedPostId,
                        "relatedAppealId" to "",
                        "isRead" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.set(
                auditRef,
                hashMapOf(
                    "logId" to auditRef.id,
                    "adminUid" to adminUid,
                    "actionType" to "copyright_$newStatus",
                    "targetType" to "copyrightComplaint",
                    "targetId" to cid,
                    "affectedUserId" to complaint.reportedUserId.take(128),
                    "reason" to cleanNotes.ifBlank { "Copyright complaint status updated to $newStatus" }.take(600),
                    "previousValue" to complaint.status.take(200),
                    "newValue" to newStatus.take(200),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, complaintRef.path, auth)
            Result.failure(e)
        }
    }

    // --- PART E & F: Moderation Appeals & Copyright Counter-Notices ---

    suspend fun submitModerationAppeal(
        appealType: AppealType,
        explanation: String,
        appellantName: String,
        actionId: String = "",
        postId: String = "",
        complaintId: String = "",
        evidenceReference: String = "",
        goodFaithStatement: Boolean = false
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanExplanation = explanation.trim()
        if (cleanExplanation.length < 10) {
            return Result.failure(IllegalArgumentException("Please write an explanation of at least 10 characters for your appeal."))
        }
        if (appealType == AppealType.COPYRIGHT_COUNTER_NOTICE && !goodFaithStatement) {
            return Result.failure(IllegalArgumentException("Please confirm the good-faith counter-notice declaration."))
        }

        val appealRef = db.collection("moderationAppeals").document()
        val appealId = appealRef.id
        return try {
            val batch = db.batch()
            val payload = hashMapOf<String, Any>(
                "appealId" to appealId,
                "userId" to uid,
                "appellantName" to appellantName.trim().ifBlank { "Author" }.take(60),
                "appealType" to appealType.code,
                "actionId" to actionId.trim().take(128),
                "postId" to postId.trim().take(128),
                "complaintId" to complaintId.trim().take(128),
                "explanation" to cleanExplanation.take(2000),
                "goodFaithStatement" to goodFaithStatement,
                "evidenceReference" to evidenceReference.trim().take(500),
                "status" to AppealStatus.PENDING.code,
                "decisionReason" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(appealRef, payload)

            if (actionId.isNotBlank()) {
                val actionRef = db.collection("moderationActions").document(actionId.trim())
                val actionSnap = actionRef.get().await()
                if (actionSnap.exists() &&
                    actionSnap.getString("userId") == uid &&
                    actionSnap.getString("appealStatus") == AppealStatus.NONE.code
                ) {
                    batch.update(actionRef, "appealStatus", AppealStatus.PENDING.code)
                }
            }

            batch.commit().await()
            Result.success(appealId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, appealRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun decideModerationAppeal(
        appeal: ModerationAppeal,
        decision: AppealStatus,
        decisionReason: String
    ): Result<Unit> {
        val adminUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (decision != AppealStatus.APPROVED && decision != AppealStatus.REJECTED && decision != AppealStatus.UNDER_REVIEW) {
            return Result.failure(IllegalArgumentException("Invalid appeal decision."))
        }
        val cleanReason = decisionReason.trim().ifBlank {
            when (decision) {
                AppealStatus.APPROVED -> "Appeal approved by Jagruti Patrika editorial moderation."
                AppealStatus.REJECTED -> "Appeal reviewed and denied per community guidelines."
                else -> "Appeal moved under editorial review."
            }
        }.take(600)

        val appealId = appeal.effectiveId
        if (appealId.isBlank()) return Result.failure(IllegalArgumentException("Invalid appeal ID."))

        val appealRef = db.collection("moderationAppeals").document(appealId)
        val auditRef = db.collection("moderationAuditLogs").document()

        return try {
            val batch = db.batch()
            batch.update(
                appealRef,
                mapOf(
                    "status" to decision.code,
                    "decisionReason" to cleanReason,
                    "decidedBy" to adminUid,
                    "decidedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (appeal.actionId.isNotBlank()) {
                val actionRef = db.collection("moderationActions").document(appeal.actionId.trim())
                val actionSnap = actionRef.get().await()
                if (actionSnap.exists()) {
                    val activeNow = actionSnap.getBoolean("isActive") ?: true
                    batch.update(
                        actionRef,
                        mapOf(
                            "appealStatus" to decision.code,
                            "isActive" to if (decision == AppealStatus.APPROVED) false else activeNow
                        )
                    )
                }
            }

            if (decision == AppealStatus.APPROVED && appeal.postId.isNotBlank()) {
                val postRef = db.collection("posts").document(appeal.postId.trim())
                val postSnap = postRef.get().await()
                if (postSnap.exists()) {
                    batch.update(
                        postRef,
                        mapOf(
                            "status" to ContentModerationStatus.PUBLISHED.code,
                            "moderatedAt" to FieldValue.serverTimestamp(),
                            "moderatedBy" to adminUid,
                            "moderationReason" to "Restored after appeal approval: $cleanReason".take(600),
                            "lastReportId" to appealId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            if (decision == AppealStatus.APPROVED && appeal.typeEnum == AppealType.ACCOUNT_ACTION) {
                val stateRef = db.collection("users").document(appeal.userId).collection("safetyState").document("current")
                val stateSnap = stateRef.get().await()
                val prevWarnings = stateSnap.getLong("warningCount") ?: 0L
                batch.set(
                    stateRef,
                    hashMapOf(
                        "userId" to appeal.userId,
                        "accountStatus" to "active",
                        "isTerminated" to false,
                        "warningCount" to prevWarnings,
                        "activeReason" to "",
                        "lastActionId" to "",
                        "updatedBy" to adminUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val authorRef = db.collection("authors").document(appeal.userId)
                if (authorRef.get().await().exists()) {
                    batch.update(
                        authorRef,
                        hashMapOf<String, Any?>(
                            "accountStatus" to "active",
                            "publishingRestrictedUntil" to null,
                            "messagingRestrictedUntil" to null,
                            "suspendedUntil" to null,
                            "moderationNote" to "",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            if (appeal.userId.isNotBlank() && appeal.userId != adminUid) {
                val notifRef = db.collection("users").document(appeal.userId)
                    .collection("safetyNotifications").document()
                val title = when (decision) {
                    AppealStatus.APPROVED -> "Appeal Approved"
                    AppealStatus.REJECTED -> "Appeal Decision: Upheld"
                    else -> "Appeal Under Review"
                }
                batch.set(
                    notifRef,
                    hashMapOf(
                        "notificationId" to notifRef.id,
                        "userId" to appeal.userId,
                        "category" to "appeal_decision",
                        "title" to title,
                        "message" to "Decision on your appeal: $cleanReason".take(800),
                        "actionId" to appeal.actionId.take(128),
                        "relatedPostId" to appeal.postId.take(128),
                        "relatedAppealId" to appealId,
                        "isRead" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.set(
                auditRef,
                hashMapOf(
                    "logId" to auditRef.id,
                    "adminUid" to adminUid,
                    "actionType" to "appeal_${decision.code}",
                    "targetType" to "moderationAppeal",
                    "targetId" to appealId,
                    "affectedUserId" to appeal.userId.take(128),
                    "reason" to cleanReason,
                    "previousValue" to appeal.status.take(200),
                    "newValue" to decision.code,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, appealRef.path, auth)
            Result.failure(e)
        }
    }

    suspend fun markSafetyNotificationRead(notificationId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanId = notificationId.trim()
        if (cleanId.isBlank()) return Result.success(Unit)
        val notifRef = db.collection("users").document(uid).collection("safetyNotifications").document(cleanId)
        return try {
            notifRef.update(
                mapOf(
                    "isRead" to true,
                    "readAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, notifRef.path, auth)
            Result.failure(e)
        }
    }
}
