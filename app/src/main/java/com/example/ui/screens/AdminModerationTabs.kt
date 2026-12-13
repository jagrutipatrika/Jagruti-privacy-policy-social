package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountModerationActionType
import com.example.data.model.AppealStatus
import com.example.data.model.AuthorProfile
import com.example.data.model.ContentModerationStatus
import com.example.data.model.CopyrightComplaint
import com.example.data.model.LiteraryPost
import com.example.data.model.ModerationAppeal
import com.example.data.model.ModerationAuditLog
import com.example.data.model.ReportContentType
import com.example.data.model.ReportPriority
import com.example.data.model.ReportReason
import com.example.data.model.ReportStatus
import com.example.data.model.SafetyReport
import com.example.ui.components.EmptyLiteraryState
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

data class AdminSafetyFilters(
    val status: String = "all",
    val priority: String = "all",
    val contentType: String = "all",
    val reason: String = "all",
    val timeframe: String = "all",
    val searchQuery: String = ""
)

sealed interface AdminModerationConfirmRequest {
    data class UpdateReport(
        val report: SafetyReport,
        val newStatus: ReportStatus,
        val newPriority: ReportPriority
    ) : AdminModerationConfirmRequest

    data class ModeratePost(
        val postId: String,
        val postTitle: String,
        val authorId: String,
        val previousStatus: String,
        val newStatus: ContentModerationStatus,
        val relatedReportId: String = ""
    ) : AdminModerationConfirmRequest

    data class DeleteComment(
        val postId: String,
        val commentId: String,
        val commentAuthorId: String,
        val relatedReportId: String = ""
    ) : AdminModerationConfirmRequest

    data class AccountAction(
        val targetUserId: String,
        val targetUserName: String,
        val actionType: AccountModerationActionType,
        val relatedReportId: String = "",
        val relatedPostId: String = "",
        val relatedComplaintId: String = ""
    ) : AdminModerationConfirmRequest

    data class RestoreAccount(
        val targetUserId: String,
        val targetUserName: String
    ) : AdminModerationConfirmRequest

    data class ReviewCopyright(
        val complaint: CopyrightComplaint,
        val newStatus: String
    ) : AdminModerationConfirmRequest

    data class DecideAppeal(
        val appeal: ModerationAppeal,
        val decision: AppealStatus
    ) : AdminModerationConfirmRequest
}

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.adminSafetyReportsItems(
    reports: List<SafetyReport>,
    filters: AdminSafetyFilters,
    onFiltersChange: (AdminSafetyFilters) -> Unit,
    postsById: Map<String, LiteraryPost>,
    authorsById: Map<String, AuthorProfile>,
    onOpenReader: (String) -> Unit,
    onOpenAuthor: (String) -> Unit,
    onRequestAction: (AdminModerationConfirmRequest) -> Unit
) {
    val totalCount = reports.size
    val pendingCount = reports.count { it.statusEnum == ReportStatus.PENDING }
    val underReviewCount = reports.count { it.statusEnum == ReportStatus.UNDER_REVIEW }
    val resolvedCount = reports.count { it.statusEnum == ReportStatus.RESOLVED }
    val rejectedCount = reports.count { it.statusEnum == ReportStatus.REJECTED }
    val highPriorityCount = reports.count {
        it.priorityEnum == ReportPriority.HIGH || it.priorityEnum == ReportPriority.URGENT
    }

    val nowMs = System.currentTimeMillis()
    val filtered = reports.filter { rep ->
        val matchesStatus = filters.status == "all" || rep.statusEnum.code == filters.status
        val matchesPriority = filters.priority == "all" || rep.priorityEnum.code == filters.priority
        val matchesType = filters.contentType == "all" || rep.contentType.equals(filters.contentType, ignoreCase = true)
        val matchesReason = filters.reason == "all" || rep.reason.equals(filters.reason, ignoreCase = true)
        val matchesTime = when (filters.timeframe) {
            "24h" -> (rep.createdAt?.toDate()?.time ?: nowMs) >= nowMs - 86_400_000L
            "7d" -> (rep.createdAt?.toDate()?.time ?: nowMs) >= nowMs - 7L * 86_400_000L
            "30d" -> (rep.createdAt?.toDate()?.time ?: nowMs) >= nowMs - 30L * 86_400_000L
            else -> true
        }
        val q = filters.searchQuery.trim().lowercase()
        val matchesSearch = q.isBlank() ||
            rep.effectiveId.lowercase().contains(q) ||
            rep.reportedUserName.lowercase().contains(q) ||
            rep.reportedUserHandle.lowercase().contains(q) ||
            rep.contentPreview.lowercase().contains(q) ||
            rep.reason.lowercase().contains(q) ||
            rep.description.lowercase().contains(q)
        matchesStatus && matchesPriority && matchesType && matchesReason && matchesTime && matchesSearch
    }

    item(key = "safety_metrics_card") {
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_safety_metrics_card")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Text(
                    text = "Safety & Moderation Dashboard Metrics",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AdminSafetyStatChip("Total", "$totalCount")
                    AdminSafetyStatChip("Pending", "$pendingCount")
                    AdminSafetyStatChip("Under Review", "$underReviewCount")
                    AdminSafetyStatChip("Resolved", "$resolvedCount")
                    AdminSafetyStatChip("Rejected", "$rejectedCount")
                    AdminSafetyStatChip("High Priority", "$highPriorityCount")
                }
            }
        }
    }

    item(key = "safety_filters_card") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = filters.searchQuery,
                onValueChange = { onFiltersChange(filters.copy(searchQuery = it)) },
                placeholder = { Text("Search report ID, reported author, content preview...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (filters.searchQuery.isNotBlank()) {
                        IconButton(onClick = { onFiltersChange(filters.copy(searchQuery = "")) }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_safety_search_input")
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val statusOptions = listOf(
                    "all" to "All ($totalCount)",
                    ReportStatus.PENDING.code to "Pending ($pendingCount)",
                    ReportStatus.UNDER_REVIEW.code to "Under Review ($underReviewCount)",
                    ReportStatus.RESOLVED.code to "Resolved ($resolvedCount)",
                    ReportStatus.REJECTED.code to "Rejected ($rejectedCount)"
                )
                items(statusOptions, key = { "st_${it.first}" }) { (code, label) ->
                    FilterChip(
                        selected = filters.status == code,
                        onClick = { onFiltersChange(filters.copy(status = code)) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("admin_safety_status_filter_$code")
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val priorityOptions = listOf(
                    "all" to "Priority: All",
                    ReportPriority.URGENT.code to "Urgent",
                    ReportPriority.HIGH.code to "High Priority",
                    ReportPriority.NORMAL.code to "Normal"
                )
                items(priorityOptions, key = { "pr_${it.first}" }) { (code, label) ->
                    FilterChip(
                        selected = filters.priority == code,
                        onClick = { onFiltersChange(filters.copy(priority = code)) },
                        label = { Text(label) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val typeOptions = listOf("all" to "All Types") +
                    ReportContentType.entries.map { it.code to it.displayLabel }
                items(typeOptions, key = { "ct_${it.first}" }) { (code, label) ->
                    FilterChip(
                        selected = filters.contentType == code,
                        onClick = { onFiltersChange(filters.copy(contentType = code)) },
                        label = { Text(label) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val reasonOptions = listOf("all" to "All Reasons") +
                    ReportReason.entries.map { it.label to it.label }
                items(reasonOptions, key = { "rs_${it.first}" }) { (code, label) ->
                    FilterChip(
                        selected = filters.reason == code,
                        onClick = { onFiltersChange(filters.copy(reason = code)) },
                        label = { Text(label, maxLines = 1) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val timeOptions = listOf(
                    "all" to "Any Time",
                    "24h" to "Last 24h",
                    "7d" to "Last 7d",
                    "30d" to "Last 30d"
                )
                items(timeOptions, key = { "tm_${it.first}" }) { (code, label) ->
                    FilterChip(
                        selected = filters.timeframe == code,
                        onClick = { onFiltersChange(filters.copy(timeframe = code)) },
                        label = { Text(label) }
                    )
                }
            }
        }
    }

    if (filtered.isEmpty()) {
        item(key = "safety_reports_empty") {
            EmptyLiteraryState(
                title = "No matching safety reports",
                subtitle = "Adjust filters above or check back later."
            )
        }
    } else {
        items(filtered, key = { "srep_${it.effectiveId}" }) { rep ->
            val linkedPostId = rep.postId.ifBlank {
                if (rep.contentTypeEnum in setOf(
                        ReportContentType.POETRY,
                        ReportContentType.STORY,
                        ReportContentType.ARTICLE,
                        ReportContentType.TEXT,
                        ReportContentType.PHOTO
                    )
                ) rep.contentId else ""
            }
            val linkedPost = linkedPostId.takeIf { it.isNotBlank() }?.let { postsById[it] }
            val reportedAuthor = authorsById[rep.reportedUserId]

            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(
                    1.dp,
                    if (rep.priorityEnum == ReportPriority.URGENT || rep.priorityEnum == ReportPriority.HIGH) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_safety_report_card_${rep.effectiveId}")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${rep.contentTypeEnum.displayLabel} • ${rep.reportedUserName.ifBlank { "Author" }}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "ID: ${rep.effectiveId.take(10)} • ${formatAdminSafetyTimestamp(rep.createdAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (rep.priorityEnum != ReportPriority.NORMAL) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = rep.priorityEnum.displayLabel.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Surface(
                                color = when (rep.statusEnum) {
                                    ReportStatus.PENDING -> MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                                    ReportStatus.UNDER_REVIEW -> MaterialTheme.colorScheme.tertiaryContainer
                                    ReportStatus.RESOLVED -> MaterialTheme.colorScheme.primaryContainer
                                    ReportStatus.REJECTED -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = rep.statusEnum.displayLabel.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = "Reason: ${rep.reason}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "Reporter UID (Admin-Only): ${rep.reporterId.take(12)} • Reported UID: ${rep.reportedUserId.take(12)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (rep.contentPreview.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Content Preview: ${rep.contentPreview}",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    if (rep.description.isNotBlank()) {
                        Text(
                            text = "Reporter Details: ${rep.description}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (rep.resolutionReason.isNotBlank()) {
                        Text(
                            text = "Resolution Note: ${rep.resolutionReason}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (linkedPostId.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onOpenReader(linkedPostId) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Inspect Work")
                            }
                        }
                        if (rep.reportedUserId.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onOpenAuthor(rep.reportedUserId) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Inspect Author")
                            }
                        }

                        // Report status transitions
                        OutlinedButton(
                            onClick = {
                                onRequestAction(
                                    AdminModerationConfirmRequest.UpdateReport(
                                        report = rep,
                                        newStatus = ReportStatus.UNDER_REVIEW,
                                        newPriority = if (rep.priorityEnum == ReportPriority.NORMAL) ReportPriority.HIGH else rep.priorityEnum
                                    )
                                )
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.PriorityHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Under Review")
                        }
                        Button(
                            onClick = {
                                onRequestAction(
                                    AdminModerationConfirmRequest.UpdateReport(
                                        report = rep,
                                        newStatus = ReportStatus.RESOLVED,
                                        newPriority = rep.priorityEnum
                                    )
                                )
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Resolve")
                        }
                        OutlinedButton(
                            onClick = {
                                onRequestAction(
                                    AdminModerationConfirmRequest.UpdateReport(
                                        report = rep,
                                        newStatus = ReportStatus.REJECTED,
                                        newPriority = rep.priorityEnum
                                    )
                                )
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Reject")
                        }

                        // Content moderation shortcuts
                        if (linkedPost != null) {
                            if (linkedPost.status == "published") {
                                OutlinedButton(
                                    onClick = {
                                        onRequestAction(
                                            AdminModerationConfirmRequest.ModeratePost(
                                                postId = linkedPost.id,
                                                postTitle = linkedPost.title.ifBlank { linkedPost.body.take(32) },
                                                authorId = linkedPost.authorId,
                                                previousStatus = linkedPost.status,
                                                newStatus = ContentModerationStatus.UNDER_REVIEW,
                                                relatedReportId = rep.effectiveId
                                            )
                                        )
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Put Work Under Review")
                                }
                                Button(
                                    onClick = {
                                        onRequestAction(
                                            AdminModerationConfirmRequest.ModeratePost(
                                                postId = linkedPost.id,
                                                postTitle = linkedPost.title.ifBlank { linkedPost.body.take(32) },
                                                authorId = linkedPost.authorId,
                                                previousStatus = linkedPost.status,
                                                newStatus = ContentModerationStatus.REMOVED,
                                                relatedReportId = rep.effectiveId
                                            )
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remove Work")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        onRequestAction(
                                            AdminModerationConfirmRequest.ModeratePost(
                                                postId = linkedPost.id,
                                                postTitle = linkedPost.title.ifBlank { linkedPost.body.take(32) },
                                                authorId = linkedPost.authorId,
                                                previousStatus = linkedPost.status,
                                                newStatus = ContentModerationStatus.PUBLISHED,
                                                relatedReportId = rep.effectiveId
                                            )
                                        )
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Restore Published")
                                }
                            }
                        }

                        if (rep.contentTypeEnum == ReportContentType.COMMENT && rep.postId.isNotBlank() && rep.contentId.isNotBlank()) {
                            Button(
                                onClick = {
                                    onRequestAction(
                                        AdminModerationConfirmRequest.DeleteComment(
                                            postId = rep.postId,
                                            commentId = rep.contentId,
                                            commentAuthorId = rep.reportedUserId,
                                            relatedReportId = rep.effectiveId
                                        )
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Delete Comment")
                            }
                        }

                        // Author disciplinary shortcuts
                        if (rep.reportedUserId.isNotBlank()) {
                            val targetName = reportedAuthor?.displayName?.ifBlank { rep.reportedUserName }
                                ?: rep.reportedUserName.ifBlank { "Author" }

                            OutlinedButton(
                                onClick = {
                                    onRequestAction(
                                        AdminModerationConfirmRequest.AccountAction(
                                            targetUserId = rep.reportedUserId,
                                            targetUserName = targetName,
                                            actionType = AccountModerationActionType.WARNING,
                                            relatedReportId = rep.effectiveId,
                                            relatedPostId = linkedPostId
                                        )
                                    )
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Warn Author")
                            }
                            OutlinedButton(
                                onClick = {
                                    onRequestAction(
                                        AdminModerationConfirmRequest.AccountAction(
                                            targetUserId = rep.reportedUserId,
                                            targetUserName = targetName,
                                            actionType = AccountModerationActionType.PUBLISHING_RESTRICTION,
                                            relatedReportId = rep.effectiveId
                                        )
                                    )
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Restrict Publishing")
                            }
                            OutlinedButton(
                                onClick = {
                                    onRequestAction(
                                        AdminModerationConfirmRequest.AccountAction(
                                            targetUserId = rep.reportedUserId,
                                            targetUserName = targetName,
                                            actionType = AccountModerationActionType.MESSAGING_RESTRICTION,
                                            relatedReportId = rep.effectiveId
                                        )
                                    )
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Restrict Messaging")
                            }
                            OutlinedButton(
                                onClick = {
                                    onRequestAction(
                                        AdminModerationConfirmRequest.AccountAction(
                                            targetUserId = rep.reportedUserId,
                                            targetUserName = targetName,
                                            actionType = AccountModerationActionType.TEMPORARY_SUSPENSION,
                                            relatedReportId = rep.effectiveId
                                        )
                                    )
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Temp Suspend")
                            }
                            Button(
                                onClick = {
                                    onRequestAction(
                                        AdminModerationConfirmRequest.AccountAction(
                                            targetUserId = rep.reportedUserId,
                                            targetUserName = targetName,
                                            actionType = AccountModerationActionType.PERMANENT_TERMINATION,
                                            relatedReportId = rep.effectiveId
                                        )
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Terminate Account")
                            }
                            if (reportedAuthor?.accountStatus in setOf("suspended", "terminated", "restricted")) {
                                OutlinedButton(
                                    onClick = {
                                        onRequestAction(
                                            AdminModerationConfirmRequest.RestoreAccount(
                                                targetUserId = rep.reportedUserId,
                                                targetUserName = targetName
                                            )
                                        )
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Restore Active")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.adminCopyrightComplaintsItems(
    complaints: List<CopyrightComplaint>,
    onOpenReader: (String) -> Unit,
    onRequestAction: (AdminModerationConfirmRequest) -> Unit
) {
    if (complaints.isEmpty()) {
        item(key = "copy_empty") {
            EmptyLiteraryState(
                title = "No copyright or plagiarism claims",
                subtitle = "Formal copyright complaints submitted by authors will appear here."
            )
        }
        return
    }

    items(complaints, key = { "cc_${it.effectiveId}" }) { claim ->
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_copyright_card_${claim.effectiveId}")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = claim.infringingTargetUrlOrTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = claim.status.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = "Complainant (Admin-Only Confidential): ${claim.complainantName} (${claim.contactEmail})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Original Work: ${claim.originalWorkDescription}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "Infringement Claim: ${claim.infringementExplanation}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (claim.evidenceReference.isNotBlank()) {
                    Text(
                        text = "Evidence Ref: ${claim.evidenceReference}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (claim.goodFaithDeclared) "Good-Faith Declaration Signed • ${formatAdminSafetyTimestamp(claim.createdAt)}" else "Declaration Missing",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (claim.infringingTargetId.isNotBlank()) {
                        OutlinedButton(
                            onClick = { onOpenReader(claim.infringingTargetId) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Inspect Work")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onRequestAction(AdminModerationConfirmRequest.ReviewCopyright(claim, "under_review"))
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Under Review")
                    }
                    Button(
                        onClick = {
                            onRequestAction(AdminModerationConfirmRequest.ReviewCopyright(claim, "upheld_removed"))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Uphold & Remove")
                    }
                    OutlinedButton(
                        onClick = {
                            onRequestAction(AdminModerationConfirmRequest.ReviewCopyright(claim, "rejected"))
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Reject Claim")
                    }
                    OutlinedButton(
                        onClick = {
                            onRequestAction(AdminModerationConfirmRequest.ReviewCopyright(claim, "resolved"))
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Mark Resolved")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.adminAppealsItems(
    appeals: List<ModerationAppeal>,
    onOpenReader: (String) -> Unit,
    onOpenAuthor: (String) -> Unit,
    onRequestAction: (AdminModerationConfirmRequest) -> Unit
) {
    if (appeals.isEmpty()) {
        item(key = "appeals_empty") {
            EmptyLiteraryState(
                title = "No moderation appeals",
                subtitle = "Appeals and copyright counter-notices from authors will appear here."
            )
        }
        return
    }

    items(appeals, key = { "adm_app_${it.effectiveId}" }) { appeal ->
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_appeal_card_${appeal.effectiveId}")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${appeal.typeEnum.displayLabel} • ${appeal.appellantName}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Ref: ${appeal.effectiveId.take(10)} • ${formatAdminSafetyTimestamp(appeal.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = appeal.statusEnum.displayLabel.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = appeal.explanation,
                    style = MaterialTheme.typography.bodySmall
                )
                if (appeal.evidenceReference.isNotBlank()) {
                    Text(
                        text = "Evidence: ${appeal.evidenceReference}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (appeal.goodFaithStatement) {
                    Text(
                        text = "Signed Copyright Counter-Notice Good-Faith Declaration",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (appeal.decisionReason.isNotBlank()) {
                    Text(
                        text = "Decision Reason: ${appeal.decisionReason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (appeal.userId.isNotBlank()) {
                        OutlinedButton(
                            onClick = { onOpenAuthor(appeal.userId) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("View Author")
                        }
                    }
                    if (appeal.postId.isNotBlank()) {
                        OutlinedButton(
                            onClick = { onOpenReader(appeal.postId) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Inspect Work")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onRequestAction(AdminModerationConfirmRequest.DecideAppeal(appeal, AppealStatus.UNDER_REVIEW))
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Under Review")
                    }
                    Button(
                        onClick = {
                            onRequestAction(AdminModerationConfirmRequest.DecideAppeal(appeal, AppealStatus.APPROVED))
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Approve & Restore")
                    }
                    OutlinedButton(
                        onClick = {
                            onRequestAction(AdminModerationConfirmRequest.DecideAppeal(appeal, AppealStatus.REJECTED))
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Reject Appeal")
                    }
                }
            }
        }
    }
}

fun LazyListScope.adminAuditLogsItems(
    auditLogs: List<ModerationAuditLog>
) {
    if (auditLogs.isEmpty()) {
        item(key = "audit_empty") {
            EmptyLiteraryState(
                title = "No moderation audit events yet",
                subtitle = "Every moderation decision creates an immutable audit log entry."
            )
        }
        return
    }

    items(auditLogs, key = { "aud_${it.logId.ifBlank { it.id }}" }) { entry ->
        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${entry.actionType.uppercase()} • ${entry.targetType}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatAdminSafetyTimestamp(entry.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (entry.previousValue.isNotBlank() || entry.newValue.isNotBlank()) {
                    Text(
                        text = "Change: ${entry.previousValue.ifBlank { "—" }} → ${entry.newValue.ifBlank { "—" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (entry.reason.isNotBlank()) {
                    Text(
                        text = "Reason: ${entry.reason}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(
                    text = "Admin UID: ${entry.adminUid.take(12)} • Target: ${entry.targetId.take(12)} • User: ${entry.affectedUserId.take(12)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AdminModerationConfirmationDialog(
    request: AdminModerationConfirmRequest,
    onDismiss: () -> Unit,
    onConfirm: (reason: String, durationDays: Int) -> Unit
) {
    var reason by remember(request) { mutableStateOf("") }
    var durationDays by remember(request) { mutableIntStateOf(7) }

    val showDurationSelector = request is AdminModerationConfirmRequest.AccountAction &&
        request.actionType in setOf(
            AccountModerationActionType.PUBLISHING_RESTRICTION,
            AccountModerationActionType.MESSAGING_RESTRICTION,
            AccountModerationActionType.TEMPORARY_SUSPENSION
        )

    val title = when (request) {
        is AdminModerationConfirmRequest.UpdateReport ->
            "Mark Report ${request.newStatus.displayLabel}?"
        is AdminModerationConfirmRequest.ModeratePost ->
            "${request.newStatus.displayLabel}: ${request.postTitle}"
        is AdminModerationConfirmRequest.DeleteComment ->
            "Delete Reported Comment?"
        is AdminModerationConfirmRequest.AccountAction ->
            "${request.actionType.displayLabel}: ${request.targetUserName}"
        is AdminModerationConfirmRequest.RestoreAccount ->
            "Restore Active Standing: ${request.targetUserName}"
        is AdminModerationConfirmRequest.ReviewCopyright ->
            "Update Copyright Claim (${request.newStatus})"
        is AdminModerationConfirmRequest.DecideAppeal ->
            "Decide Appeal (${request.decision.displayLabel})"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "This action is recorded in the immutable Moderation Audit Log and sends a confidential moderation notice when appropriate (without exposing reporter identity).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (showDurationSelector) {
                    Text(
                        text = "Restriction Duration (Days):",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3, 7, 14, 30).forEach { days ->
                            FilterChip(
                                selected = durationDays == days,
                                onClick = { durationDays = days },
                                label = { Text("${days}d") }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(500) },
                    label = { Text("Moderation Reason / Editorial Notes *") },
                    placeholder = { Text("Document clear guideline or policy basis...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_moderation_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason.trim().ifBlank { "Editorial policy enforcement" }, durationDays) },
                enabled = reason.trim().length >= 3,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("confirm_admin_moderation_action_button")
            ) {
                Text("Confirm Action")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun AdminSafetyStatChip(label: String, value: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatAdminSafetyTimestamp(ts: Timestamp?): String {
    if (ts == null) return "Recently"
    return SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(ts.toDate())
}
