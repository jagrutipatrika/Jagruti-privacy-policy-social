package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Drafts
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountModerationActionType
import com.example.data.model.AdminMember
import com.example.data.model.AdminNotification
import com.example.data.model.AnnouncementCategory
import com.example.data.model.AppealStatus
import com.example.data.model.AuthorProfile
import com.example.data.model.ContentModerationStatus
import com.example.data.model.CopyrightComplaint
import com.example.data.model.LegalDocType
import com.example.data.model.LegalDocument
import com.example.data.model.LegalDocumentRevision
import com.example.data.model.LegalDocumentsCatalog
import com.example.data.model.LiteraryLanguage
import com.example.data.model.LiteraryPost
import com.example.data.model.ModerationAppeal
import com.example.data.model.ModerationAuditLog
import com.example.data.model.ModerationReport
import com.example.data.model.ReportPriority
import com.example.data.model.ReportStatus
import com.example.data.model.ResolvedLegalDocuments
import com.example.data.model.SafetyReport
import com.example.data.model.UserReport
import com.example.ui.components.AuthorAvatar
import com.example.ui.components.AuthorNameWithBadge
import com.example.ui.components.EmptyLiteraryState
import com.example.ui.components.NotificationBellButton
import com.example.ui.components.PostTypeBadge
import com.example.ui.components.VerifiedBadgeBlue
import com.example.ui.theme.OdiaDisplayFontFamily
import com.example.ui.theme.OdiaFontFamily
import com.example.ui.viewmodel.UiState
import androidx.compose.runtime.LaunchedEffect
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPanelScreen(
    isPrimaryAdmin: Boolean,
    adminEmail: String?,
    postsState: UiState<List<LiteraryPost>>,
    reports: List<ModerationReport>,
    userReports: List<UserReport>,
    authorsState: UiState<List<AuthorProfile>>,
    adminMembers: List<AdminMember>,
    adminDraftAnnouncements: List<LiteraryPost> = emptyList(),
    adminSentNotifications: List<AdminNotification> = emptyList(),
    unreadNotificationsCount: Int = 0,
    isBusy: Boolean = false,
    currentUserId: String,
    onOpenReader: (String) -> Unit,
    onOpenAuthor: (String) -> Unit,
    onOpenNotifications: () -> Unit = {},
    onModerateReport: (ModerationReport, Boolean) -> Unit,
    onModerateUserReport: (UserReport, Boolean) -> Unit,
    onSetPostStatus: (String, String) -> Unit,
    onDeletePostAsAdmin: (String) -> Unit,
    onGrantAdmin: (AuthorProfile) -> Unit,
    onRevokeAdmin: (String, String) -> Unit,
    onSetAuthorVerification: (AuthorProfile, Boolean) -> Unit,
    onPublishAnnouncement: (
        announcementType: String,
        language: String,
        title: String,
        body: String,
        tagsRaw: String,
        saveAsDraft: Boolean,
        notifyAllAuthors: Boolean,
        existingDraft: LiteraryPost?,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    legalDocuments: ResolvedLegalDocuments = LegalDocumentsCatalog.defaultBundle(),
    termsRevisions: List<LegalDocumentRevision> = emptyList(),
    privacyRevisions: List<LegalDocumentRevision> = emptyList(),
    guidelinesRevisions: List<LegalDocumentRevision> = emptyList(),
    onPublishLegalDocument: (
        docType: LegalDocType,
        title: String,
        version: String,
        effectiveDate: String,
        content: String,
        summaryOfChanges: String,
        requiresReacceptance: Boolean,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    modifier: Modifier = Modifier,
    onVerifiedBadgeClick: () -> Unit = {},
    safetyReports: List<SafetyReport> = emptyList(),
    copyrightComplaints: List<CopyrightComplaint> = emptyList(),
    moderationAppeals: List<ModerationAppeal> = emptyList(),
    auditLogs: List<ModerationAuditLog> = emptyList(),
    onUpdateSafetyReport: (SafetyReport, ReportStatus, ReportPriority, String) -> Unit = { _, _, _, _ -> },
    onModeratePostWithReason: (
        postId: String,
        postTitle: String,
        authorId: String,
        previousStatus: String,
        newStatus: ContentModerationStatus,
        reason: String,
        relatedReportId: String
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteReportedCommentWithAudit: (
        postId: String,
        commentId: String,
        commentAuthorId: String,
        reason: String,
        relatedReportId: String
    ) -> Unit = { _, _, _, _, _ -> },
    onApplyAccountModerationAction: (
        targetUserId: String,
        actionType: AccountModerationActionType,
        reason: String,
        durationDays: Int,
        relatedReportId: String,
        relatedPostId: String,
        relatedComplaintId: String
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onRestoreAccountStanding: (targetUserId: String, reason: String) -> Unit = { _, _ -> },
    onReviewCopyrightComplaint: (CopyrightComplaint, String, String) -> Unit = { _, _, _ -> },
    onDecideModerationAppeal: (ModerationAppeal, AppealStatus, String) -> Unit = { _, _, _ -> }
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var reportFilter by rememberSaveable { mutableStateOf("pending") }
    var safetyFilters by remember { mutableStateOf(AdminSafetyFilters()) }
    var postStatusFilter by rememberSaveable { mutableStateOf("all") }
    var verifySearchQuery by rememberSaveable { mutableStateOf("") }
    var verifyStatusFilter by rememberSaveable { mutableStateOf("all") }
    var postPendingDeletion by remember { mutableStateOf<LiteraryPost?>(null) }
    var pendingVerificationAction by remember { mutableStateOf<Pair<AuthorProfile, Boolean>?>(null) }
    var pendingAdminModAction by remember { mutableStateOf<AdminModerationConfirmRequest?>(null) }

    // Announcement composer state
    var selectedAnnouncementCategory by rememberSaveable { mutableStateOf(AnnouncementCategory.ANNOUNCEMENT) }
    var selectedAnnouncementLanguage by rememberSaveable { mutableStateOf(LiteraryLanguage.ODIA) }
    var announcementTitle by rememberSaveable { mutableStateOf("") }
    var announcementBody by rememberSaveable { mutableStateOf("") }
    var announcementTags by rememberSaveable { mutableStateOf("announcement, notice") }
    var notifyAllAuthorsSwitch by rememberSaveable { mutableStateOf(true) }
    var editingDraft by remember { mutableStateOf<LiteraryPost?>(null) }
    var showConfirmBroadcastDialog by remember { mutableStateOf(false) }
    var pendingQuickDraftPublish by remember { mutableStateOf<LiteraryPost?>(null) }

    // Legal document management state
    var selectedLegalDocType by rememberSaveable { mutableStateOf(LegalDocType.TERMS) }
    val activeLegalDoc = legalDocuments.byType(selectedLegalDocType)
    var legalTitle by rememberSaveable { mutableStateOf(activeLegalDoc.title) }
    var legalVersion by rememberSaveable { mutableStateOf(activeLegalDoc.version) }
    var legalEffectiveDate by rememberSaveable { mutableStateOf(activeLegalDoc.effectiveDate) }
    var legalContent by rememberSaveable { mutableStateOf(activeLegalDoc.content) }
    var legalSummary by rememberSaveable { mutableStateOf("") }
    var legalRequiresReacceptance by rememberSaveable { mutableStateOf(true) }
    var legalFormError by remember { mutableStateOf<String?>(null) }
    var showLegalPreviewDialog by remember { mutableStateOf(false) }
    var showConfirmPublishLegalDialog by remember { mutableStateOf(false) }

    LaunchedEffect(selectedLegalDocType, activeLegalDoc.version, activeLegalDoc.latestRevisionId) {
        legalTitle = activeLegalDoc.title.ifBlank { selectedLegalDocType.title }
        legalVersion = activeLegalDoc.version
        legalEffectiveDate = activeLegalDoc.effectiveDate
        legalContent = activeLegalDoc.content
        legalSummary = ""
        legalRequiresReacceptance = activeLegalDoc.requiresReacceptance
        legalFormError = null
    }

    val allPosts = (postsState as? UiState.Success)?.data ?: emptyList()
    val publishedCount = allPosts.count { it.status == "published" }
    val flaggedCount = allPosts.count { ContentModerationStatus.isRestricted(it.status) }
    val pendingSafetyReportsCount = safetyReports.count {
        it.statusEnum == ReportStatus.PENDING || it.statusEnum == ReportStatus.UNDER_REVIEW
    }
    val pendingLegacyReportsCount = reports.count { it.status == "pending" } +
        userReports.count { it.status == "pending" }
    val pendingReportsCount = pendingSafetyReportsCount + pendingLegacyReportsCount
    val pendingCopyrightCount = copyrightComplaints.count { it.status == "pending" || it.status == "under_review" }
    val pendingAppealsCount = moderationAppeals.count {
        it.statusEnum == AppealStatus.PENDING || it.statusEnum == AppealStatus.UNDER_REVIEW
    }
    val allAuthors = (authorsState as? UiState.Success)?.data ?: emptyList()
    val postsById = remember(allPosts) { allPosts.associateBy { it.id } }
    val authorsByIdMap = remember(allAuthors) { allAuthors.associateBy { it.authorId.ifBlank { it.id } } }
    val writersCount = allAuthors.size
    val verifiedAuthorsCount = allAuthors.count { it.isVerified }
    val adminIds = remember(adminMembers) { adminMembers.map { it.adminId }.toSet() }

    val cleanVerifyQuery = verifySearchQuery.trim().lowercase()
    val filteredVerifyAuthors = remember(allAuthors, cleanVerifyQuery, verifyStatusFilter) {
        allAuthors
            .filter { author ->
                val matchesStatus = when (verifyStatusFilter) {
                    "verified" -> author.isVerified
                    "unverified" -> !author.isVerified
                    else -> true
                }
                val matchesQuery = cleanVerifyQuery.isBlank() ||
                    author.displayName.lowercase().contains(cleanVerifyQuery) ||
                    author.odiaName.lowercase().contains(cleanVerifyQuery) ||
                    author.handle.lowercase().contains(cleanVerifyQuery)
                matchesStatus && matchesQuery
            }
            .sortedWith(compareByDescending<AuthorProfile> { it.isVerified }.thenBy { it.displayName.lowercase() })
    }

    val visibleUserReports = remember(userReports, reportFilter) {
        if (reportFilter == "pending") userReports.filter { it.status == "pending" }
        else userReports
    }

    val visibleReports = remember(reports, reportFilter) {
        if (reportFilter == "pending") reports.filter { it.status == "pending" }
        else reports
    }

    val visiblePosts = remember(allPosts, postStatusFilter) {
        if (postStatusFilter == "all") allPosts
        else allPosts.filter { it.status == postStatusFilter }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("admin_panel_list")
        ) {
            // Admin Masthead
            item(key = "admin_masthead") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "ସମ୍ପାଦକୀୟ ପ୍ରଶାସନ • Admin Panel",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = OdiaDisplayFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = if (isPrimaryAdmin) {
                                            "Primary Editorial Admin • ${adminEmail ?: ""}"
                                        } else {
                                            "Authorized Editorial Moderator"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                NotificationBellButton(
                                    unreadCount = unreadNotificationsCount,
                                    onClick = onOpenNotifications,
                                    testTag = "admin_notification_bell_button"
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "LIVE RBAC",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Dashboard Metrics Row
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AdminMetricChip("Published", "$publishedCount", Modifier.weight(1f))
                            AdminMetricChip("Flagged", "$flaggedCount", Modifier.weight(1f))
                            AdminMetricChip("Pending", "$pendingReportsCount", Modifier.weight(1f))
                            AdminMetricChip("Writers", "$writersCount", Modifier.weight(1f))
                        }
                    }
                }
            }

            // Admin Sub-Tabs
            item(key = "admin_tabs") {
                ScrollableTabRow(
                    selectedTabIndex = selectedTab.coerceIn(0, 8),
                    edgePadding = 8.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Reports ($pendingReportsCount)", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_reports")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Posts (${allPosts.size})", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_posts")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Announcements (${adminSentNotifications.size})", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_announcements")
                    )
                    Tab(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        text = { Text("Verify Author ($verifiedAuthorsCount)", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_verify_author")
                    )
                    Tab(
                        selected = selectedTab == 4,
                        onClick = { selectedTab = 4 },
                        text = { Text("Admins", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_admins")
                    )
                    Tab(
                        selected = selectedTab == 5,
                        onClick = { selectedTab = 5 },
                        text = { Text("Legal", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_legal")
                    )
                    Tab(
                        selected = selectedTab == 6,
                        onClick = { selectedTab = 6 },
                        text = { Text("Copyright ($pendingCopyrightCount)", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_copyright")
                    )
                    Tab(
                        selected = selectedTab == 7,
                        onClick = { selectedTab = 7 },
                        text = { Text("Appeals ($pendingAppealsCount)", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_appeals")
                    )
                    Tab(
                        selected = selectedTab == 8,
                        onClick = { selectedTab = 8 },
                        text = { Text("Audit Log (${auditLogs.size})", maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_audit_logs")
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    adminSafetyReportsItems(
                        reports = safetyReports,
                        filters = safetyFilters,
                        onFiltersChange = { safetyFilters = it },
                        postsById = postsById,
                        authorsById = authorsByIdMap,
                        onOpenReader = onOpenReader,
                        onOpenAuthor = onOpenAuthor,
                        onRequestAction = { pendingAdminModAction = it }
                    )

                    if (reports.isNotEmpty() || userReports.isNotEmpty()) {
                        item(key = "legacy_reports_divider") {
                            Text(
                                text = "Legacy Publication & Author Reports (${visibleReports.size + visibleUserReports.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        item(key = "report_filters") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = reportFilter == "pending",
                                    onClick = { reportFilter = "pending" },
                                    label = { Text("Pending ($pendingLegacyReportsCount)") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                                FilterChip(
                                    selected = reportFilter == "all",
                                    onClick = { reportFilter = "all" },
                                    label = { Text("All Legacy (${reports.size + userReports.size})") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }

                    if (visibleUserReports.isNotEmpty()) {
                        item(key = "user_reports_header") {
                            Text(
                                text = "Legacy Author / Messaging Reports (${visibleUserReports.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(visibleUserReports, key = { "adm_urep_${it.id}" }) { uReport ->
                            Card(
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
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
                                            text = "Reported Author: ${uReport.reportedUserName}",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = OdiaFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            color = if (uReport.status == "pending") {
                                                MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                                            } else {
                                                MaterialTheme.colorScheme.primaryContainer
                                            },
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = uReport.status.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (uReport.status == "pending") {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Reason: ${uReport.reason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (uReport.details.isNotBlank()) {
                                        Text(
                                            text = uReport.details,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onOpenAuthor(uReport.reportedUserId) },
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text("View Author")
                                        }
                                        if (uReport.status == "pending") {
                                            Button(
                                                onClick = { onModerateUserReport(uReport, true) },
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text("Mark Reviewed")
                                            }
                                            OutlinedButton(
                                                onClick = { onModerateUserReport(uReport, false) },
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text("Dismiss")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (visibleReports.isNotEmpty()) {
                        item(key = "post_reports_header") {
                            Text(
                                text = "Legacy Publication Reports (${visibleReports.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        items(visibleReports, key = { "adm_rep_${it.id}" }) { report ->
                            Card(
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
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
                                            text = report.postTitle.ifBlank { "Reported Publication" },
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = OdiaFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            color = if (report.status == "pending") {
                                                MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                                            } else {
                                                MaterialTheme.colorScheme.primaryContainer
                                            },
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = report.status.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (report.status == "pending") {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Reason: ${report.reason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (report.details.isNotBlank()) {
                                        Text(
                                            text = report.details,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        OutlinedButton(
                                            onClick = { onOpenReader(report.postId) },
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Inspect")
                                        }
                                        if (report.status == "pending") {
                                            Button(
                                                onClick = { onModerateReport(report, true) },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Flag Post")
                                            }
                                            OutlinedButton(
                                                onClick = { onModerateReport(report, false) },
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text("Dismiss")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item(key = "post_status_filters") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "all" to "All (${allPosts.size})",
                                "published" to "Published ($publishedCount)",
                                "under_review" to "Under Review (${allPosts.count { it.status == "under_review" }})",
                                "removed" to "Removed (${allPosts.count { it.status == "removed" }})",
                                "rejected" to "Rejected (${allPosts.count { it.status == "rejected" }})",
                                "flagged" to "Flagged (${allPosts.count { it.status == "flagged" }})",
                                "archived" to "Archived"
                            ).forEach { (code, label) ->
                                item(key = code) {
                                    FilterChip(
                                        selected = postStatusFilter == code,
                                        onClick = { postStatusFilter = code },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                }
                            }
                        }
                    }

                    when (postsState) {
                        is UiState.Loading -> {
                            item(key = "adm_posts_loading") {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                        is UiState.Error -> {
                            item(key = "adm_posts_error") {
                                Text(postsState.message, color = MaterialTheme.colorScheme.error)
                            }
                        }
                        is UiState.Success -> {
                            if (visiblePosts.isEmpty()) {
                                item(key = "adm_posts_empty") {
                                    EmptyLiteraryState(
                                        title = "No posts in this view",
                                        subtitle = "Try switching status filters above."
                                    )
                                }
                            } else {
                                items(visiblePosts, key = { "adm_post_${it.id}" }) { post ->
                                    Card(
                                        shape = MaterialTheme.shapes.large,
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                        ),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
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
                                                PostTypeBadge(postType = post.typeEnum)
                                                Surface(
                                                    color = when (post.status) {
                                                        "flagged" -> MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                                                        "archived" -> MaterialTheme.colorScheme.surfaceVariant
                                                        else -> MaterialTheme.colorScheme.primaryContainer
                                                    },
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = post.status.uppercase(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = when (post.status) {
                                                            "flagged" -> MaterialTheme.colorScheme.error
                                                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                                                        },
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = post.title.ifBlank { post.body.take(60) },
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontFamily = OdiaFontFamily,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "By ${post.authorName} (@${post.authorHandle}) • ${post.language}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )

                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                OutlinedButton(
                                                    onClick = { onOpenReader(post.id) },
                                                    shape = RoundedCornerShape(10.dp)
                                                ) {
                                                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Read")
                                                }
                                                if (post.status == "published") {
                                                    OutlinedButton(
                                                        onClick = {
                                                            pendingAdminModAction = AdminModerationConfirmRequest.ModeratePost(
                                                                postId = post.id,
                                                                postTitle = post.title.ifBlank { post.body.take(40) },
                                                                authorId = post.authorId,
                                                                previousStatus = post.status,
                                                                newStatus = ContentModerationStatus.UNDER_REVIEW
                                                            )
                                                        },
                                                        shape = RoundedCornerShape(10.dp)
                                                    ) {
                                                        Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Review")
                                                    }
                                                    OutlinedButton(
                                                        onClick = {
                                                            pendingAdminModAction = AdminModerationConfirmRequest.ModeratePost(
                                                                postId = post.id,
                                                                postTitle = post.title.ifBlank { post.body.take(40) },
                                                                authorId = post.authorId,
                                                                previousStatus = post.status,
                                                                newStatus = ContentModerationStatus.REMOVED
                                                            )
                                                        },
                                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                                        shape = RoundedCornerShape(10.dp)
                                                    ) {
                                                        Text("Remove")
                                                    }
                                                } else {
                                                    Button(
                                                        onClick = {
                                                            pendingAdminModAction = AdminModerationConfirmRequest.ModeratePost(
                                                                postId = post.id,
                                                                postTitle = post.title.ifBlank { post.body.take(40) },
                                                                authorId = post.authorId,
                                                                previousStatus = post.status,
                                                                newStatus = ContentModerationStatus.PUBLISHED
                                                            )
                                                        },
                                                        shape = RoundedCornerShape(10.dp)
                                                    ) {
                                                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Restore")
                                                    }
                                                }
                                                OutlinedButton(
                                                    onClick = { postPendingDeletion = post },
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                                    shape = RoundedCornerShape(10.dp)
                                                ) {
                                                    Icon(Icons.Default.DeleteForever, contentDescription = "Delete post", modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item(key = "announcements_composer") {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Campaign,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Column {
                                            Text(
                                                text = if (editingDraft != null) "Edit Draft Announcement" else "New Admin Announcement",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "Broadcast notices, events, Open Mics, or new magazine releases to registered authors.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (editingDraft != null) {
                                        TextButton(
                                            onClick = {
                                                editingDraft = null
                                                announcementTitle = ""
                                                announcementBody = ""
                                            }
                                        ) {
                                            Text("Clear Draft")
                                        }
                                    }
                                }

                                Text(
                                    text = "Announcement Category",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AnnouncementCategory.entries.forEach { cat ->
                                        val selected = cat == selectedAnnouncementCategory
                                        FilterChip(
                                            selected = selected,
                                            onClick = { selectedAnnouncementCategory = cat },
                                            label = {
                                                Text(
                                                    text = "${cat.labelOr} • ${cat.code}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = OdiaFontFamily)
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier.testTag("ann_cat_${cat.name.lowercase()}")
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    LiteraryLanguage.entries.forEach { lang ->
                                        FilterChip(
                                            selected = selectedAnnouncementLanguage == lang,
                                            onClick = { selectedAnnouncementLanguage = lang },
                                            label = { Text(lang.label, style = MaterialTheme.typography.labelSmall.copy(fontFamily = OdiaFontFamily)) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = announcementTitle,
                                    onValueChange = { announcementTitle = it.take(160) },
                                    label = { Text("Announcement Title *") },
                                    placeholder = { Text("e.g., Sharadotsav Poetry Open Mic & Magazine Release") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_announcement_title_input")
                                )

                                OutlinedTextField(
                                    value = announcementBody,
                                    onValueChange = { announcementBody = it.take(20000) },
                                    label = { Text("Announcement Details / Description *") },
                                    placeholder = { Text("Share schedule, submission guidelines, or editorial message...") },
                                    minLines = 4,
                                    maxLines = 10,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_announcement_body_input")
                                )

                                OutlinedTextField(
                                    value = announcementTags,
                                    onValueChange = { announcementTags = it.take(120) },
                                    label = { Text("Tags (comma-separated)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.NotificationsActive,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Column {
                                                Text(
                                                    text = "Notify all registered authors",
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                                Text(
                                                    text = "Sends in-app + FCM push notification when published (drafts never notify)",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Switch(
                                            checked = notifyAllAuthorsSwitch,
                                            onCheckedChange = { notifyAllAuthorsSwitch = it },
                                            modifier = Modifier.testTag("admin_notify_all_switch")
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            onPublishAnnouncement(
                                                selectedAnnouncementCategory.code,
                                                selectedAnnouncementLanguage.code,
                                                announcementTitle,
                                                announcementBody,
                                                announcementTags,
                                                true,
                                                false,
                                                editingDraft
                                            ) {
                                                editingDraft = null
                                                announcementTitle = ""
                                                announcementBody = ""
                                            }
                                        },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("admin_save_draft_button")
                                    ) {
                                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Save Draft", maxLines = 1)
                                    }

                                    Button(
                                        onClick = {
                                            if (notifyAllAuthorsSwitch) {
                                                showConfirmBroadcastDialog = true
                                            } else {
                                                onPublishAnnouncement(
                                                    selectedAnnouncementCategory.code,
                                                    selectedAnnouncementLanguage.code,
                                                    announcementTitle,
                                                    announcementBody,
                                                    announcementTags,
                                                    false,
                                                    false,
                                                    editingDraft
                                                ) {
                                                    editingDraft = null
                                                    announcementTitle = ""
                                                    announcementBody = ""
                                                }
                                            }
                                        },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .height(48.dp)
                                            .testTag("admin_publish_announcement_button")
                                    ) {
                                        Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (notifyAllAuthorsSwitch) "Publish & Notify" else "Publish Only",
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (adminDraftAnnouncements.isNotEmpty()) {
                        item(key = "draft_announcements_header") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Drafts, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Saved Draft Announcements (${adminDraftAnnouncements.size})",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                        items(adminDraftAnnouncements, key = { "adm_draft_${it.id}" }) { draft ->
                            Card(
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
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
                                            text = draft.title.ifBlank { "Untitled Draft" },
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = OdiaFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "DRAFT",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = draft.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                editingDraft = draft
                                                announcementTitle = draft.title
                                                announcementBody = draft.body
                                                announcementTags = draft.tags.joinToString(", ")
                                                selectedAnnouncementCategory = AnnouncementCategory.fromCode(draft.announcementType)
                                                selectedAnnouncementLanguage = LiteraryLanguage.fromCode(draft.language)
                                            },
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Edit")
                                        }
                                        Button(
                                            onClick = { pendingQuickDraftPublish = draft },
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text("Publish & Notify")
                                        }
                                        OutlinedButton(
                                            onClick = { onDeletePostAsAdmin(draft.id) },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Default.DeleteForever, contentDescription = "Delete draft", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "sent_announcements_header") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Sent Announcement Notifications (${adminSentNotifications.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }

                    if (adminSentNotifications.isEmpty()) {
                        item(key = "sent_announcements_empty") {
                            EmptyLiteraryState(
                                title = "No announcement broadcasts yet",
                                subtitle = "Published announcements with author notifications enabled will display here with delivery status."
                            )
                        }
                    } else {
                        items(adminSentNotifications, key = { "adm_notif_${it.postId.ifBlank { it.id }}" }) { notif ->
                            val dateLabel = remember(notif.publishedAt) {
                                notif.publishedAt?.let {
                                    runCatching {
                                        SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault()).format(it.toDate())
                                    }.getOrDefault("")
                                } ?: ""
                            }
                            Card(
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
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
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = notif.announcementType,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Surface(
                                            color = when (notif.deliveryStatus) {
                                                "sent" -> MaterialTheme.colorScheme.primaryContainer
                                                "failed" -> MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                                                else -> MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = notif.deliveryStatus.uppercase(),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = when (notif.deliveryStatus) {
                                                    "failed" -> MaterialTheme.colorScheme.error
                                                    "sent" -> MaterialTheme.colorScheme.onPrimaryContainer
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = notif.postTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = OdiaFontFamily,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        text = notif.previewText,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        val statsText = buildString {
                                            if (dateLabel.isNotBlank()) append(dateLabel)
                                            if (notif.targetedAuthorsCount > 0 || notif.deliveredCount > 0) {
                                                if (isNotEmpty()) append(" • ")
                                                append("${notif.targetedAuthorsCount} authors • ${notif.deliveredCount}/${notif.targetedTokensCount} push")
                                            }
                                        }
                                        Text(
                                            text = statsText.ifBlank { "In-app notification delivered live" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = { onOpenReader(notif.postId.ifBlank { notif.id }) }) {
                                            Text("Open Post")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item(key = "verify_header_card") {
                        Surface(
                            color = VerifiedBadgeBlue.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, VerifiedBadgeBlue.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = null,
                                    tint = VerifiedBadgeBlue,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column {
                                    Text(
                                        text = "Verify Author • Blue Tick Management",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Only Admin-approved authors receive the Blue Tick badge across profiles, directory, chats, and publications.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    item(key = "verify_search_and_filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = verifySearchQuery,
                                onValueChange = { verifySearchQuery = it },
                                placeholder = { Text("Search authors by name or @username...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search authors") },
                                trailingIcon = {
                                    if (verifySearchQuery.isNotBlank()) {
                                        IconButton(onClick = { verifySearchQuery = "" }) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_verify_search_input")
                            )

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item(key = "vf_all") {
                                    FilterChip(
                                        selected = verifyStatusFilter == "all",
                                        onClick = { verifyStatusFilter = "all" },
                                        label = { Text("All (${allAuthors.size})") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                }
                                item(key = "vf_verified") {
                                    FilterChip(
                                        selected = verifyStatusFilter == "verified",
                                        onClick = { verifyStatusFilter = "verified" },
                                        label = { Text("Verified ($verifiedAuthorsCount)") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = VerifiedBadgeBlue,
                                            selectedLabelColor = androidx.compose.ui.graphics.Color.White
                                        )
                                    )
                                }
                                item(key = "vf_unverified") {
                                    FilterChip(
                                        selected = verifyStatusFilter == "unverified",
                                        onClick = { verifyStatusFilter = "unverified" },
                                        label = { Text("Unverified (${allAuthors.size - verifiedAuthorsCount})") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                }
                            }
                        }
                    }

                    when (authorsState) {
                        is UiState.Loading -> {
                            item(key = "verify_authors_loading") {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                        is UiState.Error -> {
                            item(key = "verify_authors_error") {
                                Text(authorsState.message, color = MaterialTheme.colorScheme.error)
                            }
                        }
                        is UiState.Success -> {
                            if (filteredVerifyAuthors.isEmpty()) {
                                item(key = "verify_authors_empty") {
                                    EmptyLiteraryState(
                                        title = "No matching registered authors",
                                        subtitle = "Try another author name, username, or verification filter."
                                    )
                                }
                            } else {
                                items(filteredVerifyAuthors, key = { "verify_auth_${it.id}" }) { author ->
                                    val authorId = author.authorId.ifBlank { author.id }
                                    Card(
                                        onClick = { onOpenAuthor(authorId) },
                                        shape = MaterialTheme.shapes.large,
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                        ),
                                        border = BorderStroke(
                                            1.dp,
                                            if (author.isVerified) VerifiedBadgeBlue.copy(alpha = 0.45f)
                                            else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("verify_author_row_$authorId")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(14.dp)
                                        ) {
                                            AuthorAvatar(
                                                name = author.displayName,
                                                photoUrl = author.photoUrl,
                                                profilePictureUrl = author.profilePictureUrl,
                                                googlePhotoUrl = author.googlePhotoUrl,
                                                defaultAvatarType = author.defaultAvatarType,
                                                size = 46.dp
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                AuthorNameWithBadge(
                                                    name = author.displayName,
                                                    isVerified = author.isVerified,
                                                    onBadgeClick = onVerifiedBadgeClick,
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontFamily = OdiaFontFamily,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    badgeSize = 15.dp
                                                )
                                                Text(
                                                    text = "@${author.handle} • ${author.role}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Surface(
                                                    color = if (author.isVerified) {
                                                        VerifiedBadgeBlue.copy(alpha = 0.14f)
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                    },
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = if (author.isVerified) "Verified Author" else "Unverified",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = FontWeight.SemiBold
                                                        ),
                                                        color = if (author.isVerified) {
                                                            VerifiedBadgeBlue
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            if (author.isVerified) {
                                                OutlinedButton(
                                                    onClick = { pendingVerificationAction = author to false },
                                                    colors = ButtonDefaults.outlinedButtonColors(
                                                        contentColor = MaterialTheme.colorScheme.error
                                                    ),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.testTag("remove_verification_button_$authorId")
                                                ) {
                                                    Text(
                                                        text = "Remove Verification",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1
                                                    )
                                                }
                                            } else {
                                                Button(
                                                    onClick = { pendingVerificationAction = author to true },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = VerifiedBadgeBlue,
                                                        contentColor = androidx.compose.ui.graphics.Color.White
                                                    ),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.testTag("verify_author_button_$authorId")
                                                ) {
                                                    Text(
                                                        text = "Verify Author",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                4 -> {
                    if (isPrimaryAdmin) {
                        item(key = "admins_section_header") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Delegated Editorial Admins (${adminMembers.size})",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }

                    when (authorsState) {
                        is UiState.Loading -> {
                            item(key = "adm_authors_loading") {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                        is UiState.Error -> {
                            item(key = "adm_authors_error") {
                                Text(authorsState.message, color = MaterialTheme.colorScheme.error)
                            }
                        }
                        is UiState.Success -> {
                            items(authorsState.data, key = { "adm_auth_${it.id}" }) { author ->
                                val authorId = author.authorId.ifBlank { author.id }
                                val isDelegatedAdmin = authorId in adminIds
                                Card(
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        AuthorAvatar(
                                            name = author.displayName,
                                            photoUrl = author.photoUrl,
                                            profilePictureUrl = author.profilePictureUrl,
                                            googlePhotoUrl = author.googlePhotoUrl,
                                            defaultAvatarType = author.defaultAvatarType,
                                            size = 44.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            AuthorNameWithBadge(
                                                name = author.displayName,
                                                isVerified = author.isVerified,
                                                onBadgeClick = onVerifiedBadgeClick,
                                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = OdiaFontFamily),
                                                badgeSize = 15.dp
                                            )
                                            val liveWorksCount = allPosts.count { it.authorId == authorId && it.status == "published" }
                                            Text(
                                                text = "@${author.handle} • ${author.role} • $liveWorksCount works",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isPrimaryAdmin && authorId != currentUserId) {
                                            if (isDelegatedAdmin) {
                                                OutlinedButton(
                                                    onClick = { onRevokeAdmin(authorId, author.displayName) },
                                                    shape = RoundedCornerShape(10.dp)
                                                ) {
                                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Revoke Admin")
                                                }
                                            } else {
                                                Button(
                                                    onClick = { onGrantAdmin(author) },
                                                    shape = RoundedCornerShape(10.dp)
                                                ) {
                                                    Text("Make Admin")
                                                }
                                            }
                                        } else {
                                            TextButton(onClick = { onOpenAuthor(authorId) }) {
                                                Text("View")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                5 -> {
                    val activeRevisions = when (selectedLegalDocType) {
                        LegalDocType.TERMS -> termsRevisions
                        LegalDocType.PRIVACY -> privacyRevisions
                        LegalDocType.GUIDELINES -> guidelinesRevisions
                    }
                    item(key = "legal_doc_selector") {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Text(
                                    text = "Legal Documents & Consent Management",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Edit and publish Terms & Conditions, Privacy Policy, or Community Guidelines. Enable 'Require Re-acceptance' for material updates so authors review & re-consent on next launch.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    LegalDocType.entries.forEach { docType ->
                                        FilterChip(
                                            selected = selectedLegalDocType == docType,
                                            onClick = { selectedLegalDocType = docType },
                                            label = { Text(docType.title) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier.testTag("admin_legal_select_${docType.code}")
                                        )
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Live: v${activeLegalDoc.version} • Effective ${activeLegalDoc.effectiveDate} • Re-consent on update: ${if (activeLegalDoc.requiresReacceptance) "Required" else "Optional"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }

                    item(key = "legal_doc_editor") {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                OutlinedTextField(
                                    value = legalTitle,
                                    onValueChange = { legalTitle = it },
                                    label = { Text("Document Title") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_legal_title_input")
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = legalVersion,
                                        onValueChange = {
                                            legalVersion = it
                                            legalFormError = null
                                        },
                                        label = { Text("Version (e.g. 1.1.0)") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("admin_legal_version_input")
                                    )
                                    OutlinedTextField(
                                        value = legalEffectiveDate,
                                        onValueChange = {
                                            legalEffectiveDate = it
                                            legalFormError = null
                                        },
                                        label = { Text("Effective (YYYY-MM-DD)") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("admin_legal_date_input")
                                    )
                                }
                                OutlinedTextField(
                                    value = legalSummary,
                                    onValueChange = {
                                        legalSummary = it
                                        legalFormError = null
                                    },
                                    label = { Text("Summary of Changes (shown to members)") },
                                    minLines = 2,
                                    maxLines = 4,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_legal_summary_input")
                                )
                                OutlinedTextField(
                                    value = legalContent,
                                    onValueChange = {
                                        legalContent = it
                                        legalFormError = null
                                    },
                                    label = { Text("Full Legal Document Content") },
                                    minLines = 8,
                                    maxLines = 16,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_legal_content_input")
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Require Existing Users to Re-accept",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = if (legalRequiresReacceptance) {
                                                "Material update: existing users must accept v${legalVersion.trim().ifBlank { activeLegalDoc.version }}."
                                            } else {
                                                "Minor typo/clarification: existing users keep access without re-prompting."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Switch(
                                        checked = legalRequiresReacceptance,
                                        onCheckedChange = { legalRequiresReacceptance = it },
                                        modifier = Modifier.testTag("admin_legal_reaccept_switch")
                                    )
                                }

                                if (!legalFormError.isNullOrBlank()) {
                                    Text(
                                        text = legalFormError!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = { showLegalPreviewDialog = true },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("admin_legal_preview_button")
                                    ) {
                                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Preview")
                                    }
                                    Button(
                                        onClick = {
                                            when {
                                                !LegalDocumentsCatalog.isValidVersionFormat(legalVersion) ->
                                                    legalFormError = "Use semantic version format such as 1.0.0 or 1.1.0."
                                                !LegalDocumentsCatalog.isValidDateFormat(legalEffectiveDate) ->
                                                    legalFormError = "Use YYYY-MM-DD effective date format (e.g. 2026-12-01)."
                                                legalSummary.trim().isBlank() ->
                                                    legalFormError = "Please enter a brief summary of changes for audit history."
                                                legalContent.trim().length < 50 ->
                                                    legalFormError = "Document content must be at least 50 characters."
                                                else -> {
                                                    legalFormError = null
                                                    showConfirmPublishLegalDialog = true
                                                }
                                            }
                                        },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .height(48.dp)
                                            .testTag("admin_legal_publish_button")
                                    ) {
                                        Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Publish Revision")
                                    }
                                }
                            }
                        }
                    }

                    item(key = "legal_revisions_header") {
                        Text(
                            text = "Immutable Revision Archive (${activeRevisions.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    if (activeRevisions.isEmpty()) {
                        item(key = "legal_revisions_empty") {
                            EmptyLiteraryState(
                                title = "No custom revisions published yet",
                                subtitle = "Default v1.0.0 is currently active. Publishing a revision creates a permanent archived snapshot."
                            )
                        }
                    } else {
                        items(activeRevisions, key = { "rev_${it.id}_${it.revisionId}" }) { rev ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "v${rev.version} • Effective ${rev.effectiveDate}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = if (rev.requiresReacceptance) "Re-consent Required" else "Informational",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = rev.summaryOfChanges,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    TextButton(
                                        onClick = {
                                            legalTitle = rev.title
                                            legalVersion = rev.version
                                            legalEffectiveDate = rev.effectiveDate
                                            legalContent = rev.content
                                            legalSummary = rev.summaryOfChanges
                                            legalRequiresReacceptance = rev.requiresReacceptance
                                        }
                                    ) {
                                        Text("Load Revision into Editor")
                                    }
                                }
                            }
                        }
                    }
                }
                6 -> {
                    adminCopyrightComplaintsItems(
                        complaints = copyrightComplaints,
                        onOpenReader = onOpenReader,
                        onRequestAction = { pendingAdminModAction = it }
                    )
                }
                7 -> {
                    adminAppealsItems(
                        appeals = moderationAppeals,
                        onOpenReader = onOpenReader,
                        onOpenAuthor = onOpenAuthor,
                        onRequestAction = { pendingAdminModAction = it }
                    )
                }
                8 -> {
                    adminAuditLogsItems(auditLogs = auditLogs)
                }
            }
        }
    }

    if (postPendingDeletion != null) {
        val target = postPendingDeletion!!
        AlertDialog(
            onDismissRequest = { postPendingDeletion = null },
            title = { Text("Delete Publication Permanently?") },
            text = {
                Text("Remove \"${target.title.ifBlank { target.body.take(40) }}\" by ${target.authorName}?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePostAsAdmin(target.id)
                        postPendingDeletion = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { postPendingDeletion = null }) { Text("Cancel") }
            }
        )
    }

    if (pendingVerificationAction != null) {
        val (targetAuthor, shouldVerify) = pendingVerificationAction!!
        AlertDialog(
            onDismissRequest = { pendingVerificationAction = null },
            title = {
                Text(if (shouldVerify) "Verify Author?" else "Remove Verification?")
            },
            text = {
                Text(
                    if (shouldVerify) {
                        "Grant the Verified Author Blue Tick to ${targetAuthor.displayName} (@${targetAuthor.handle})? This badge will appear across Jagruti Patrika."
                    } else {
                        "Remove the Verified Author Blue Tick from ${targetAuthor.displayName} (@${targetAuthor.handle})?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetAuthorVerification(targetAuthor, shouldVerify)
                        pendingVerificationAction = null
                    },
                    colors = if (shouldVerify) {
                        ButtonDefaults.buttonColors(
                            containerColor = VerifiedBadgeBlue,
                            contentColor = androidx.compose.ui.graphics.Color.White
                        )
                    } else {
                        ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    },
                    modifier = Modifier.testTag("confirm_verification_action_button")
                ) {
                    Text(if (shouldVerify) "Verify Author" else "Remove Verification")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingVerificationAction = null }) { Text("Cancel") }
            }
        )
    }

    if (showConfirmBroadcastDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmBroadcastDialog = false },
            title = { Text("Notify All Registered Authors?") },
            text = {
                Text(
                    "Publish \"${announcementTitle.trim().ifBlank { "Announcement" }}\" and send a real-time Notification Centre + Push Notification to all registered Jagruti Patrika authors?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmBroadcastDialog = false
                        onPublishAnnouncement(
                            selectedAnnouncementCategory.code,
                            selectedAnnouncementLanguage.code,
                            announcementTitle,
                            announcementBody,
                            announcementTags,
                            false,
                            true,
                            editingDraft
                        ) {
                            editingDraft = null
                            announcementTitle = ""
                            announcementBody = ""
                        }
                    },
                    modifier = Modifier.testTag("confirm_broadcast_announcement_button")
                ) {
                    Text("Publish & Notify")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmBroadcastDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (pendingQuickDraftPublish != null) {
        val targetDraft = pendingQuickDraftPublish!!
        AlertDialog(
            onDismissRequest = { pendingQuickDraftPublish = null },
            title = { Text("Publish Draft & Notify Authors?") },
            text = {
                Text("Publish \"${targetDraft.title.ifBlank { "Draft Announcement" }}\" and send notifications to all registered authors?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingQuickDraftPublish = null
                        onPublishAnnouncement(
                            targetDraft.announcementType.ifBlank { AnnouncementCategory.ANNOUNCEMENT.code },
                            targetDraft.language,
                            targetDraft.title,
                            targetDraft.body,
                            targetDraft.tags.joinToString(", "),
                            false,
                            true,
                            targetDraft
                        ) {}
                    }
                ) {
                    Text("Publish & Notify")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingQuickDraftPublish = null }) { Text("Cancel") }
            }
        )
    }

    if (showLegalPreviewDialog) {
        LegalDocumentViewerDialog(
            document = LegalDocument(
                id = selectedLegalDocType.code,
                docType = selectedLegalDocType.code,
                title = legalTitle.trim().ifBlank { selectedLegalDocType.title },
                version = legalVersion.trim().ifBlank { activeLegalDoc.version },
                effectiveDate = legalEffectiveDate.trim().ifBlank { activeLegalDoc.effectiveDate },
                lastUpdatedDate = legalEffectiveDate.trim().ifBlank { activeLegalDoc.lastUpdatedDate },
                content = legalContent,
                summaryOfChanges = legalSummary.trim(),
                requiresReacceptance = legalRequiresReacceptance
            ),
            docType = selectedLegalDocType,
            acceptedVersion = null,
            acceptedAtSeconds = null,
            onDismiss = { showLegalPreviewDialog = false }
        )
    }

    if (showConfirmPublishLegalDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmPublishLegalDialog = false },
            title = { Text("Publish ${selectedLegalDocType.title} v${legalVersion.trim()}?") },
            text = {
                Text(
                    if (legalRequiresReacceptance) {
                        "This revision will become live immediately and require users who have not accepted v${legalVersion.trim()} to review and consent before continuing to use community features."
                    } else {
                        "This revision will update the displayed document to v${legalVersion.trim()} without forcing existing users to re-accept."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmPublishLegalDialog = false
                        onPublishLegalDocument(
                            selectedLegalDocType,
                            legalTitle,
                            legalVersion,
                            legalEffectiveDate,
                            legalContent,
                            legalSummary,
                            legalRequiresReacceptance
                        ) {
                            legalSummary = ""
                        }
                    },
                    modifier = Modifier.testTag("confirm_publish_legal_button")
                ) {
                    Text("Publish")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmPublishLegalDialog = false }) { Text("Cancel") }
            }
        )
    }

    val activeAdminConfirm = pendingAdminModAction
    if (activeAdminConfirm != null) {
        AdminModerationConfirmationDialog(
            request = activeAdminConfirm,
            onDismiss = { pendingAdminModAction = null },
            onConfirm = { reason, durationDays ->
                pendingAdminModAction = null
                when (activeAdminConfirm) {
                    is AdminModerationConfirmRequest.UpdateReport -> {
                        onUpdateSafetyReport(
                            activeAdminConfirm.report,
                            activeAdminConfirm.newStatus,
                            activeAdminConfirm.newPriority,
                            reason
                        )
                    }
                    is AdminModerationConfirmRequest.ModeratePost -> {
                        onModeratePostWithReason(
                            activeAdminConfirm.postId,
                            activeAdminConfirm.postTitle,
                            activeAdminConfirm.authorId,
                            activeAdminConfirm.previousStatus,
                            activeAdminConfirm.newStatus,
                            reason,
                            activeAdminConfirm.relatedReportId
                        )
                    }
                    is AdminModerationConfirmRequest.DeleteComment -> {
                        onDeleteReportedCommentWithAudit(
                            activeAdminConfirm.postId,
                            activeAdminConfirm.commentId,
                            activeAdminConfirm.commentAuthorId,
                            reason,
                            activeAdminConfirm.relatedReportId
                        )
                    }
                    is AdminModerationConfirmRequest.AccountAction -> {
                        onApplyAccountModerationAction(
                            activeAdminConfirm.targetUserId,
                            activeAdminConfirm.actionType,
                            reason,
                            durationDays,
                            activeAdminConfirm.relatedReportId,
                            activeAdminConfirm.relatedPostId,
                            activeAdminConfirm.relatedComplaintId
                        )
                    }
                    is AdminModerationConfirmRequest.RestoreAccount -> {
                        onRestoreAccountStanding(activeAdminConfirm.targetUserId, reason)
                    }
                    is AdminModerationConfirmRequest.ReviewCopyright -> {
                        onReviewCopyrightComplaint(activeAdminConfirm.complaint, activeAdminConfirm.newStatus, reason)
                    }
                    is AdminModerationConfirmRequest.DecideAppeal -> {
                        onDecideModerationAppeal(activeAdminConfirm.appeal, activeAdminConfirm.decision, reason)
                    }
                }
            }
        )
    }
}

@Composable
private fun AdminMetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
