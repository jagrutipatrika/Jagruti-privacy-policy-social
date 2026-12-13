package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Copyright
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountModerationAction
import com.example.data.model.AppealStatus
import com.example.data.model.AppealType
import com.example.data.model.BlockedUser
import com.example.data.model.ContentModerationStatus
import com.example.data.model.CopyrightComplaint
import com.example.data.model.LiteraryPost
import com.example.data.model.ModerationAppeal
import com.example.data.model.SafetyNotification
import com.example.data.model.SafetyReport
import com.example.data.model.UserSafetyState
import com.example.ui.components.EmptyLiteraryState
import com.example.ui.theme.OdiaDisplayFontFamily
import com.example.ui.theme.OdiaFontFamily
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AccountModerationBanner(
    safetyState: UserSafetyState?,
    unreadSafetyCount: Int,
    moderatedWorksCount: Int,
    onOpenSafetyCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasRestriction = safetyState?.hasAnyRestrictionOrWarning() == true
    if (!hasRestriction && unreadSafetyCount <= 0 && moderatedWorksCount <= 0) return

    val isSevere = safetyState?.isCurrentlyTerminated() == true ||
        safetyState?.isCurrentlySuspended() == true ||
        safetyState?.isPublishingBlocked() == true ||
        safetyState?.isMessagingBlocked() == true

    val title = when {
        safetyState?.isCurrentlyTerminated() == true -> "Account Permanently Terminated"
        safetyState?.isCurrentlySuspended() == true -> "Account Temporarily Suspended"
        safetyState?.isPublishingBlocked() == true -> "Publishing Temporarily Restricted"
        safetyState?.isMessagingBlocked() == true -> "Direct Messaging Temporarily Restricted"
        (safetyState?.warningCount ?: 0L) > 0L -> "Formal Account Warning Active (${safetyState?.warningCount})"
        moderatedWorksCount > 0 -> "$moderatedWorksCount Work(s) Under Moderation"
        else -> "$unreadSafetyCount Unread Safety Notice(s)"
    }

    val subtitleParts = buildList {
        val reason = safetyState?.activeReason?.trim().orEmpty()
        if (reason.isNotBlank()) add(reason)
        if (safetyState?.isCurrentlySuspended() == true && !safetyState.isCurrentlyTerminated()) {
            safetyState.suspendedUntil?.let { add("Until ${formatSafetyTimestamp(it)}") }
        } else {
            if (safetyState?.isPublishingBlocked() == true) {
                safetyState.publishingRestrictedUntil?.let { add("Publishing until ${formatSafetyTimestamp(it)}") }
            }
            if (safetyState?.isMessagingBlocked() == true) {
                safetyState.messagingRestrictedUntil?.let { add("Messaging until ${formatSafetyTimestamp(it)}") }
            }
        }
        if (unreadSafetyCount > 0) add("$unreadSafetyCount unread notice(s)")
        if (moderatedWorksCount > 0) add("$moderatedWorksCount work(s) restricted")
    }

    val containerColor = if (isSevere) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val contentColor = if (isSevere) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (isSevere) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("account_moderation_banner")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (isSevere) MaterialTheme.colorScheme.error else contentColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = contentColor,
                    modifier = Modifier.weight(1f)
                )
            }
            if (subtitleParts.isNotEmpty()) {
                Text(
                    text = subtitleParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.92f)
                )
            }
            OutlinedButton(
                onClick = onOpenSafetyCenter,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, contentColor.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("open_safety_center_button")
            ) {
                Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Review Standing & Submit Appeal")
            }
        }
    }
}

private data class AppealDialogTarget(
    val appealType: AppealType,
    val title: String,
    val subtitle: String,
    val actionId: String = "",
    val postId: String = "",
    val complaintId: String = ""
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountSafetyStatusScreen(
    safetyState: UserSafetyState?,
    moderationActions: List<AccountModerationAction>,
    moderatedPosts: List<LiteraryPost>,
    appeals: List<ModerationAppeal>,
    safetyNotifications: List<SafetyNotification>,
    myReports: List<SafetyReport>,
    myCopyrightComplaints: List<CopyrightComplaint>,
    blockedUsers: List<BlockedUser>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onMarkSafetyNotificationRead: (String) -> Unit,
    onOpenReader: (String) -> Unit,
    onUnblockAuthor: (String, String) -> Unit,
    onOpenCopyrightForm: () -> Unit,
    onSubmitAppeal: (
        appealType: AppealType,
        explanation: String,
        actionId: String,
        postId: String,
        complaintId: String,
        evidenceReference: String,
        goodFaithStatement: Boolean,
        onDone: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var appealTarget by remember { mutableStateOf<AppealDialogTarget?>(null) }

    val standingLabel = when {
        safetyState?.isCurrentlyTerminated() == true -> "Permanently Terminated"
        safetyState?.isCurrentlySuspended() == true -> "Temporarily Suspended"
        safetyState?.isPublishingBlocked() == true && safetyState.isMessagingBlocked() ->
            "Publishing & Messaging Restricted"
        safetyState?.isPublishingBlocked() == true -> "Publishing Temporarily Restricted"
        safetyState?.isMessagingBlocked() == true -> "Messaging Temporarily Restricted"
        (safetyState?.warningCount ?: 0L) > 0L -> "Active (With Warning)"
        else -> "Active • Good Standing"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "ସୁରକ୍ଷା ଏବଂ ଆବେଦନ • Account Safety",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = OdiaDisplayFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Standing, Confidential Notices, Appeals & Blocked Authors",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("safety_center_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .testTag("safety_center_list")
            ) {
                // Account Standing Summary Card
                item(key = "standing_summary") {
                    val restricted = safetyState?.hasAnyRestrictionOrWarning() == true
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = if (restricted) {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f)
                            }
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (restricted) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (restricted) Icons.Default.Warning else Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = if (restricted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Account Standing: $standingLabel",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (!safetyState?.activeReason.isNullOrBlank()) {
                                Text(
                                    text = "Latest Moderation Note: ${safetyState?.activeReason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SafetyMetricPill("Warnings", "${safetyState?.warningCount ?: 0}")
                                SafetyMetricPill("Actions", "${moderationActions.size}")
                                SafetyMetricPill("Appeals", "${appeals.size}")
                                SafetyMetricPill("Blocked", "${blockedUsers.size}")
                            }
                            if (safetyState?.isCurrentlySuspended() == true) {
                                val exp = safetyState.suspendedUntil?.let { "until ${formatSafetyTimestamp(it)}" } ?: ""
                                Text(
                                    text = "Note: Even while an account is suspended or terminated $exp, you may review moderation notices and submit an Appeal or Copyright Counter-Notice below.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Quick Copyright Filing Card
                item(key = "copyright_action_card") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Copyright,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Copyright & Plagiarism Protection",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "File a formal original-work complaint with good-faith declaration.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenCopyrightForm,
                                enabled = !isBusy,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("safety_center_file_copyright_button")
                            ) {
                                Text("File Claim")
                            }
                        }
                    }
                }

                // Confidential Moderation Notices
                item(key = "section_safety_notifications") {
                    SectionHeading(
                        icon = Icons.Default.Notifications,
                        title = "Moderation Notices (${safetyNotifications.size})"
                    )
                }
                if (safetyNotifications.isEmpty()) {
                    item(key = "empty_safety_notifs") {
                        MutedInfoCard("No moderation or appeal notices on your account.")
                    }
                } else {
                    items(safetyNotifications, key = { "sn_${it.effectiveId}" }) { notif ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(
                                containerColor = if (!notif.isRead) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                }
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = notif.title.ifBlank { "Moderation Notice" },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (notif.isRead) "Read" else "Unread",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (notif.isRead) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = notif.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = formatSafetyTimestamp(notif.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!notif.isRead) {
                                        TextButton(
                                            onClick = { onMarkSafetyNotificationRead(notif.effectiveId) },
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("mark_safety_notif_read_${notif.effectiveId}")
                                        ) {
                                            Text("Mark Read")
                                        }
                                    }
                                    if (notif.relatedPostId.isNotBlank()) {
                                        TextButton(
                                            onClick = { onOpenReader(notif.relatedPostId) },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Text("Inspect Work")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Account Moderation Actions & Appeal Buttons
                item(key = "section_actions") {
                    SectionHeading(
                        icon = Icons.Default.Gavel,
                        title = "Account Actions & Restrictions (${moderationActions.size})"
                    )
                }
                if (moderationActions.isEmpty()) {
                    item(key = "empty_actions") {
                        MutedInfoCard("No formal warnings or account restrictions recorded.")
                    }
                } else {
                    items(moderationActions, key = { "act_${it.effectiveId}" }) { action ->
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
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = action.actionTypeEnum.displayLabel,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = action.appealStatusEnum.displayLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Reason: ${action.reason}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                val timeline = buildList {
                                    action.createdAt?.let { add("Issued: ${formatSafetyTimestamp(it)}") }
                                    action.expiresAt?.let { add("Expires: ${formatSafetyTimestamp(it)}") }
                                }.joinToString(" • ")
                                if (timeline.isNotBlank()) {
                                    Text(
                                        text = timeline,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (action.appealStatusEnum == AppealStatus.NONE) {
                                    OutlinedButton(
                                        onClick = {
                                            appealTarget = AppealDialogTarget(
                                                appealType = AppealType.ACCOUNT_ACTION,
                                                title = "Appeal: ${action.actionTypeEnum.displayLabel}",
                                                subtitle = action.reason,
                                                actionId = action.effectiveId,
                                                postId = action.relatedPostId,
                                                complaintId = action.relatedComplaintId
                                            )
                                        },
                                        enabled = !isBusy,
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("appeal_action_button_${action.effectiveId}")
                                    ) {
                                        Text("Submit Appeal")
                                    }
                                }
                            }
                        }
                    }
                }

                // Moderated Works
                if (moderatedPosts.isNotEmpty()) {
                    item(key = "section_moderated_posts") {
                        SectionHeading(
                            icon = Icons.Default.Flag,
                            title = "Works Requiring Review (${moderatedPosts.size})"
                        )
                    }
                    items(moderatedPosts, key = { "mp_${it.id}" }) { post ->
                        val modStatus = ContentModerationStatus.fromCode(post.status)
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
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = post.title.ifBlank { post.body.take(40) },
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = OdiaFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = modStatus.displayLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                if (post.moderationReason.isNotBlank()) {
                                    Text(
                                        text = "Moderation Note: ${post.moderationReason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { onOpenReader(post.id) },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text("Open Work")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            appealTarget = AppealDialogTarget(
                                                appealType = AppealType.CONTENT_MODERATION,
                                                title = "Appeal Content Moderation",
                                                subtitle = post.title.ifBlank { "Literary Work" },
                                                postId = post.id
                                            )
                                        },
                                        enabled = !isBusy,
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text("Appeal")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            appealTarget = AppealDialogTarget(
                                                appealType = AppealType.COPYRIGHT_COUNTER_NOTICE,
                                                title = "Copyright Counter-Notice",
                                                subtitle = post.title.ifBlank { "Literary Work" },
                                                postId = post.id
                                            )
                                        },
                                        enabled = !isBusy,
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text("Counter-Notice")
                                    }
                                }
                            }
                        }
                    }
                }

                // Submitted Appeals
                item(key = "section_appeals") {
                    SectionHeading(
                        icon = Icons.Default.CheckCircle,
                        title = "My Appeals & Counter-Notices (${appeals.size})"
                    )
                }
                if (appeals.isEmpty()) {
                    item(key = "empty_appeals") {
                        MutedInfoCard("You have not submitted any appeals or copyright counter-notices.")
                    }
                } else {
                    items(appeals, key = { "app_${it.effectiveId}" }) { appeal ->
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
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = appeal.typeEnum.displayLabel,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = appeal.statusEnum.displayLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = appeal.explanation,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (appeal.decisionReason.isNotBlank()) {
                                    Text(
                                        text = "Editorial Decision: ${appeal.decisionReason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                // My Submitted Safety Reports & Copyright Complaints
                item(key = "section_my_reports") {
                    SectionHeading(
                        icon = Icons.Default.Flag,
                        title = "My Safety Reports (${myReports.size}) & Copyright Claims (${myCopyrightComplaints.size})"
                    )
                }
                item(key = "reports_immutable_note") {
                    Text(
                        text = "Submitted reports are immutable audit records reviewed confidentially by Editorial Admins and are never shown to reported users.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (myReports.isEmpty() && myCopyrightComplaints.isEmpty()) {
                    item(key = "empty_my_reports") {
                        MutedInfoCard("You have not submitted any safety reports or copyright complaints.")
                    }
                } else {
                    items(myReports, key = { "myrep_${it.effectiveId}" }) { rep ->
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
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${rep.contentTypeEnum.displayLabel} • ${rep.reportedUserName}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = rep.statusEnum.displayLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = "Reason: ${rep.reason} • Ref: ${rep.effectiveId.take(8)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    items(myCopyrightComplaints, key = { "mycopy_${it.effectiveId}" }) { claim ->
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
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Copyright Claim: ${claim.infringingTargetUrlOrTitle}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = claim.status.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = "Ref: ${claim.effectiveId.take(8)} • ${claim.originalWorkDescription.take(80)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Blocked Authors Management
                item(key = "section_blocked_authors") {
                    SectionHeading(
                        icon = Icons.Default.Block,
                        title = "Blocked Authors (${blockedUsers.size})"
                    )
                }
                if (blockedUsers.isEmpty()) {
                    item(key = "empty_blocked") {
                        MutedInfoCard("You have not blocked any authors. Blocking hides their posts, comments, and prevents messages or follows without notifying them.")
                    }
                } else {
                    items(blockedUsers, key = { "blk_${it.blockedAuthorId.ifBlank { it.id }}" }) { blk ->
                        val targetId = blk.blockedAuthorId.ifBlank { blk.id }
                        val targetName = blk.blockedName.ifBlank { "Author" }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = targetName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "Cannot send DMs, follow, or comment on your posts",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onUnblockAuthor(targetId, targetName) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Unblock")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val activeAppealTarget = appealTarget
    if (activeAppealTarget != null) {
        ModerationAppealDialog(
            target = activeAppealTarget,
            isBusy = isBusy,
            onDismiss = { appealTarget = null },
            onSubmit = { explanation, evidenceRef, goodFaith, onErr ->
                onSubmitAppeal(
                    activeAppealTarget.appealType,
                    explanation,
                    activeAppealTarget.actionId,
                    activeAppealTarget.postId,
                    activeAppealTarget.complaintId,
                    evidenceRef,
                    goodFaith,
                    { appealTarget = null },
                    onErr
                )
            }
        )
    }
}

@Composable
private fun ModerationAppealDialog(
    target: AppealDialogTarget,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        explanation: String,
        evidenceReference: String,
        goodFaithStatement: Boolean,
        onError: (String) -> Unit
    ) -> Unit
) {
    var explanation by remember { mutableStateOf("") }
    var evidenceRef by remember { mutableStateOf("") }
    var goodFaith by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val isCounterNotice = target.appealType == AppealType.COPYRIGHT_COUNTER_NOTICE
    val canSubmit = !isBusy && explanation.trim().length >= 10 && (!isCounterNotice || goodFaith)

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text(target.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (target.subtitle.isNotBlank()) {
                    Text(
                        text = target.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = explanation,
                    onValueChange = {
                        explanation = it.take(1500)
                        errorMsg = null
                    },
                    enabled = !isBusy,
                    label = { Text("Explanation / Statement (min 10 chars) *") },
                    placeholder = {
                        Text(
                            if (isCounterNotice) {
                                "Explain why you hold original copyright or authorization to publish this work..."
                            } else {
                                "Explain context or steps taken to comply with Community Guidelines..."
                            }
                        )
                    },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("appeal_explanation_input")
                )
                OutlinedTextField(
                    value = evidenceRef,
                    onValueChange = { evidenceRef = it.take(500) },
                    enabled = !isBusy,
                    label = { Text("Evidence Link or Reference (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isCounterNotice) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(enabled = !isBusy) { goodFaith = !goodFaith }
                    ) {
                        Checkbox(
                            checked = goodFaith,
                            onCheckedChange = { goodFaith = it },
                            enabled = !isBusy
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "I state in good faith that the material was removed due to mistake or misidentification and I am the original author or authorized rightsholder.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(explanation, evidenceRef, goodFaith) { err -> errorMsg = err }
                },
                enabled = canSubmit,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("submit_appeal_dialog_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text("Submit")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SectionHeading(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SafetyMetricPill(label: String, value: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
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

@Composable
private fun MutedInfoCard(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp)
        )
    }
}

private fun formatSafetyTimestamp(ts: Timestamp?): String {
    if (ts == null) return "Recently"
    return SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(ts.toDate())
}
