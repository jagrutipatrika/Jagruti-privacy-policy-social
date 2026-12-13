package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.sp
import com.example.data.model.AuthorProfile
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.ReportContentType
import com.example.data.model.ReportDialogRequest
import com.example.data.model.UserSafetyState
import com.example.ui.components.AuthorAvatar
import com.example.ui.components.AuthorNameWithBadge
import com.example.ui.components.EmptyLiteraryState
import com.example.ui.components.NotificationBellButton
import com.example.ui.theme.OdiaDisplayFontFamily
import com.example.ui.theme.OdiaFontFamily
import com.example.ui.theme.selectLiteraryFontFamily
import com.example.ui.viewmodel.UiState
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val userReportReasons = listOf(
    "Harassment or Abusive Language",
    "Spam or Unwanted Solicitation",
    "Author Impersonation",
    "Copyright Misconduct or Plagiarism",
    "Other Community Safety Issue"
)

@Composable
fun MessagesScreen(
    conversationsState: UiState<List<Conversation>>,
    authorsState: UiState<List<AuthorProfile>>,
    authorsById: Map<String, AuthorProfile>,
    blockedAuthorIds: Set<String>,
    currentUserId: String,
    isBusy: Boolean,
    onOpenConversation: (String) -> Unit,
    onStartConversationWithAuthor: (AuthorProfile) -> Unit,
    modifier: Modifier = Modifier,
    unreadNotificationsCount: Int = 0,
    onOpenNotifications: () -> Unit = {},
    onVerifiedBadgeClick: () -> Unit = {},
    safetyState: UserSafetyState? = null,
    unreadSafetyCount: Int = 0,
    onOpenSafetyCenter: () -> Unit = {}
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showNewChatPicker by remember { mutableStateOf(false) }

    val cleanQuery = searchQuery.trim().lowercase()

    val matchingAuthors = remember(authorsState, cleanQuery, currentUserId) {
        when (authorsState) {
            is UiState.Success -> authorsState.data.filter { author ->
                val aid = author.authorId.ifBlank { author.id }
                aid != currentUserId && (
                    cleanQuery.isBlank() ||
                        author.displayName.lowercase().contains(cleanQuery) ||
                        author.odiaName.lowercase().contains(cleanQuery) ||
                        author.handle.lowercase().contains(cleanQuery) ||
                        author.role.lowercase().contains(cleanQuery)
                    )
            }
            else -> emptyList()
        }
    }

    val filteredConversations = remember(conversationsState, authorsById, cleanQuery, currentUserId) {
        when (conversationsState) {
            is UiState.Success -> conversationsState.data.filter { conv ->
                if (cleanQuery.isBlank()) return@filter true
                val otherId = conv.otherParticipantId(currentUserId)
                val peer = authorsById[otherId]
                val name = (peer?.displayName ?: conv.participantNames[otherId] ?: "").lowercase()
                val handle = (peer?.handle ?: conv.participantHandles[otherId] ?: "").lowercase()
                val preview = conv.lastMessageText.lowercase()
                name.contains(cleanQuery) || handle.contains(cleanQuery) || preview.contains(cleanQuery)
            }
            else -> emptyList()
        }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("messages_screen_list")
        ) {
            if (safetyState?.hasAnyRestrictionOrWarning() == true || unreadSafetyCount > 0) {
                item(key = "messages_safety_banner") {
                    AccountModerationBanner(
                        safetyState = safetyState,
                        unreadSafetyCount = unreadSafetyCount,
                        moderatedWorksCount = 0,
                        onOpenSafetyCenter = onOpenSafetyCenter
                    )
                }
            }

            // Editorial Messages Masthead
            item(key = "messages_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ସନ୍ଦେଶ • Messages",
                                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = OdiaDisplayFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Private text-only correspondence between registered authors.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            NotificationBellButton(
                                unreadCount = unreadNotificationsCount,
                                onClick = onOpenNotifications,
                                testTag = "messages_notification_bell_button"
                            )
                            Button(
                                onClick = { showNewChatPicker = true },
                                enabled = !isBusy && safetyState?.isMessagingBlocked() != true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("new_message_button")
                            ) {
                                Icon(Icons.Default.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search conversations or find an author...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("messages_search_input")
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "End-to-end private 1-to-1 text chat • Media & file attachments disabled",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            // Quick Registered Authors Matches while typing a search query
            if (cleanQuery.isNotBlank() && matchingAuthors.isNotEmpty()) {
                item(key = "author_search_results_title") {
                    Text(
                        text = "Registered Authors (${matchingAuthors.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(matchingAuthors.take(5), key = { "msg_author_${it.id}" }) { author ->
                    val authorId = author.authorId.ifBlank { author.id }
                    val isBlocked = authorId in blockedAuthorIds
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isBusy) { onStartConversationWithAuthor(author) }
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
                                    badgeSize = 14.dp
                                )
                                Text(
                                    text = "@${author.handle} • ${author.role}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = if (isBlocked) "Blocked" else "Message →",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item(key = "conversations_section_title") {
                Text(
                    text = "ଆଳାପ • Conversations",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = OdiaFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            when (conversationsState) {
                is UiState.Loading -> {
                    item(key = "conv_loading") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp)
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "conv_error") {
                        EmptyLiteraryState(
                            title = "Unable to load messages",
                            subtitle = conversationsState.message
                        )
                    }
                }
                is UiState.Success -> {
                    if (filteredConversations.isEmpty()) {
                        item(key = "conv_empty") {
                            EmptyLiteraryState(
                                title = if (cleanQuery.isBlank()) "No conversations yet" else "No matching chats",
                                subtitle = if (cleanQuery.isBlank()) {
                                    "Connect directly with Odia poets, storytellers, and scholars through private text correspondence."
                                } else {
                                    "Tap an author above or start a new conversation."
                                },
                                actionLabel = if (cleanQuery.isBlank()) "Find an Author" else null,
                                onAction = if (cleanQuery.isBlank()) ({ showNewChatPicker = true }) else null
                            )
                        }
                    } else {
                        items(filteredConversations, key = { it.id }) { conv ->
                            val otherId = conv.otherParticipantId(currentUserId)
                            val peer = authorsById[otherId]
                            val peerName = peer?.displayName?.ifBlank { null }
                                ?: conv.participantNames[otherId]?.ifBlank { null }
                                ?: "Author"
                            val peerHandle = peer?.handle?.ifBlank { null }
                                ?: conv.participantHandles[otherId]?.ifBlank { null }
                                ?: "writer"
                            val peerPhoto = if (peer != null) {
                                peer.photoUrl
                            } else {
                                conv.participantPhotos[otherId] ?: ""
                            }
                            val unread = conv.unreadCountFor(currentUserId)
                            val isBlocked = otherId in blockedAuthorIds
                            val previewText = when {
                                conv.lastMessageText.isBlank() -> "No messages yet — say Namaskar"
                                conv.lastMessageSenderId == currentUserId -> "You: ${conv.lastMessageText}"
                                else -> conv.lastMessageText
                            }

                            Card(
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = if (unread > 0) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLowest
                                    }
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (unread > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenConversation(conv.id) }
                                    .testTag("conversation_card_${conv.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    AuthorAvatar(
                                        name = peerName,
                                        photoUrl = peerPhoto,
                                        profilePictureUrl = peer?.profilePictureUrl,
                                        googlePhotoUrl = peer?.googlePhotoUrl,
                                        defaultAvatarType = peer?.defaultAvatarType,
                                        size = 50.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            AuthorNameWithBadge(
                                                name = peerName,
                                                isVerified = peer?.isVerified == true,
                                                onBadgeClick = onVerifiedBadgeClick,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontFamily = selectLiteraryFontFamily(peerName, isProse = false),
                                                    fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.SemiBold
                                                ),
                                                badgeSize = 15.dp,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = formatConversationTimestamp(conv.lastMessageAt ?: conv.updatedAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (unread > 0) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 3.dp)
                                        ) {
                                            Text(
                                                text = if (isBlocked) "Blocked • @$peerHandle" else previewText,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontFamily = selectLiteraryFontFamily(previewText, "Odia"),
                                                    fontWeight = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                color = if (isBlocked) {
                                                    MaterialTheme.colorScheme.error
                                                } else if (unread > 0) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (unread > 0) {
                                                Spacer(Modifier.width(8.dp))
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primary,
                                                    shape = CircleShape
                                                ) {
                                                    Text(
                                                        text = if (unread > 99) "99+" else "$unread",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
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
            }
        }
    }

    if (showNewChatPicker) {
        AuthorPickerDialog(
            authorsState = authorsState,
            blockedAuthorIds = blockedAuthorIds,
            currentUserId = currentUserId,
            onDismiss = { showNewChatPicker = false },
            onSelectAuthor = { author ->
                showNewChatPicker = false
                onStartConversationWithAuthor(author)
            },
            onVerifiedBadgeClick = onVerifiedBadgeClick
        )
    }
}

@Composable
private fun AuthorPickerDialog(
    authorsState: UiState<List<AuthorProfile>>,
    blockedAuthorIds: Set<String>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onSelectAuthor: (AuthorProfile) -> Unit,
    onVerifiedBadgeClick: () -> Unit
) {
    var filter by remember { mutableStateOf("") }
    var showVerifiedNotice by remember { mutableStateOf(false) }
    val cleanFilter = filter.trim().lowercase()
    val candidates = remember(authorsState, cleanFilter, currentUserId) {
        when (authorsState) {
            is UiState.Success -> authorsState.data.filter { author ->
                val aid = author.authorId.ifBlank { author.id }
                aid != currentUserId && (
                    cleanFilter.isBlank() ||
                        author.displayName.lowercase().contains(cleanFilter) ||
                        author.odiaName.lowercase().contains(cleanFilter) ||
                        author.handle.lowercase().contains(cleanFilter) ||
                        author.role.lowercase().contains(cleanFilter)
                    )
            }
            else -> emptyList()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Start Private Conversation") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholder = { Text("Search registered authors...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (showVerifiedNotice) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Verified Author – Jagruti Patrika",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                when (authorsState) {
                    is UiState.Loading -> {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> {
                        Text(authorsState.message, color = MaterialTheme.colorScheme.error)
                    }
                    is UiState.Success -> {
                        if (candidates.isEmpty()) {
                            Text(
                                text = "No registered authors found.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.height(280.dp)
                            ) {
                                items(candidates, key = { "pick_${it.id}" }) { author ->
                                    val aid = author.authorId.ifBlank { author.id }
                                    val isBlocked = aid in blockedAuthorIds
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelectAuthor(author) }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(10.dp)
                                        ) {
                                            AuthorAvatar(
                                                name = author.displayName,
                                                photoUrl = author.photoUrl,
                                                profilePictureUrl = author.profilePictureUrl,
                                                googlePhotoUrl = author.googlePhotoUrl,
                                                defaultAvatarType = author.defaultAvatarType,
                                                size = 40.dp
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                AuthorNameWithBadge(
                                                    name = author.displayName,
                                                    isVerified = author.isVerified,
                                                    onBadgeClick = {
                                                        showVerifiedNotice = true
                                                        onVerifiedBadgeClick()
                                                    },
                                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = OdiaFontFamily),
                                                    badgeSize = 14.dp
                                                )
                                                Text(
                                                    text = "@${author.handle} • ${author.role}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (isBlocked) {
                                                Text(
                                                    text = "Blocked",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.error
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    conversationId: String,
    conversation: Conversation?,
    messagesState: UiState<List<DirectMessage>>,
    authorsById: Map<String, AuthorProfile>,
    blockedAuthorIds: Set<String>,
    isBlockedByPeer: Boolean,
    currentUserId: String,
    onBack: () -> Unit,
    onOpenAuthor: (String) -> Unit,
    onMarkRead: (List<DirectMessage>) -> Unit,
    onSendMessage: (String, () -> Unit) -> Unit,
    onBlockAuthor: (String, String) -> Unit,
    onUnblockAuthor: (String, String) -> Unit,
    onReportAuthor: (String, String, String, String) -> Unit,
    onVerifiedBadgeClick: () -> Unit = {},
    safetyState: UserSafetyState? = null,
    onOpenSafetyCenter: () -> Unit = {},
    onRequestSafetyReport: ((ReportDialogRequest) -> Unit)? = null
) {
    var draftText by rememberSaveable(conversationId) { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var showBlockConfirm by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }

    val otherId = conversation?.otherParticipantId(currentUserId) ?: ""
    val peerProfile = authorsById[otherId]
    val peerName = peerProfile?.displayName?.ifBlank { null }
        ?: conversation?.participantNames?.get(otherId)?.ifBlank { null }
        ?: "Author"
    val peerHandle = peerProfile?.handle?.ifBlank { null }
        ?: conversation?.participantHandles?.get(otherId)?.ifBlank { null }
        ?: ""
    val peerPhoto = if (peerProfile != null) {
        peerProfile.photoUrl
    } else {
        conversation?.participantPhotos?.get(otherId) ?: ""
    }

    val isPeerBlockedByMe = otherId.isNotBlank() && otherId in blockedAuthorIds
    val listState = rememberLazyListState()

    val loadedMessages = (messagesState as? UiState.Success)?.data ?: emptyList()

    LaunchedEffect(conversationId, loadedMessages, conversation?.unreadCounts) {
        if (conversation != null) {
            onMarkRead(loadedMessages)
        }
    }

    LaunchedEffect(loadedMessages.size) {
        if (loadedMessages.isNotEmpty()) {
            listState.animateScrollToItem(loadedMessages.lastIndex)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = otherId.isNotBlank()) { onOpenAuthor(otherId) }
                    ) {
                        AuthorAvatar(
                            name = peerName,
                            photoUrl = peerPhoto,
                            profilePictureUrl = peerProfile?.profilePictureUrl,
                            googlePhotoUrl = peerProfile?.googlePhotoUrl,
                            defaultAvatarType = peerProfile?.defaultAvatarType,
                            size = 38.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            AuthorNameWithBadge(
                                name = peerName,
                                isVerified = peerProfile?.isVerified == true,
                                onBadgeClick = onVerifiedBadgeClick,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = selectLiteraryFontFamily(peerName, isProse = false),
                                    fontWeight = FontWeight.SemiBold
                                ),
                                badgeSize = 15.dp,
                                badgeTestTag = "chat_peer_verified_badge"
                            )
                            if (peerHandle.isNotBlank()) {
                                Text(
                                    text = "@$peerHandle • Text Only",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (otherId.isNotBlank()) {
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.testTag("chat_safety_menu_button")
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Conversation options")
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("View Author Profile") },
                                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenAuthor(otherId)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isPeerBlockedByMe) "Unblock Author" else "Block Author") },
                                    leadingIcon = { Icon(Icons.Default.Block, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        if (isPeerBlockedByMe) {
                                            onUnblockAuthor(otherId, peerName)
                                        } else {
                                            showBlockConfirm = true
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Report Author") },
                                    leadingIcon = { Icon(Icons.Default.Flag, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        if (onRequestSafetyReport != null) {
                                            onRequestSafetyReport(
                                                ReportDialogRequest(
                                                    contentType = ReportContentType.USER_PROFILE,
                                                    contentId = otherId,
                                                    reportedUserId = otherId,
                                                    reportedUserName = peerName,
                                                    reportedUserHandle = peerHandle,
                                                    contentPreview = "Private correspondence with $peerName",
                                                    conversationId = conversationId
                                                )
                                            )
                                        } else {
                                            showReportDialog = true
                                        }
                                    }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                )
            )
        }
    ) { innerPadding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
            ) {
                // Messages Thread
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (messagesState) {
                        is UiState.Loading -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        is UiState.Error -> {
                            EmptyLiteraryState(
                                title = "Unable to open conversation",
                                subtitle = messagesState.message
                            )
                        }
                        is UiState.Success -> {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("chat_messages_list")
                            ) {
                                item(key = "text_only_notice") {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Private literary correspondence with $peerName • Strictly text-only (no images, audio, video, or file attachments).",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }

                                if (messagesState.data.isEmpty()) {
                                    item(key = "chat_empty") {
                                        Text(
                                            text = "No messages yet. Send a friendly Namaskar to begin your literary discussion.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp)
                                        )
                                    }
                                } else {
                                    items(messagesState.data, key = { it.id.ifBlank { "${it.senderId}_${it.text.hashCode()}" } }) { msg ->
                                        val isMine = msg.senderId == currentUserId
                                        val senderAuthor = if (isMine) null else (authorsById[msg.senderId] ?: peerProfile)
                                        val avatarPhoto = if (isMine) {
                                            ""
                                        } else if (senderAuthor != null) {
                                            senderAuthor.photoUrl
                                        } else {
                                            peerPhoto.ifBlank { msg.senderPhotoUrl }
                                        }
                                        MessageBubbleRow(
                                            message = msg,
                                            isMine = isMine,
                                            peerPhotoUrl = avatarPhoto,
                                            peerProfilePictureUrl = senderAuthor?.profilePictureUrl,
                                            peerGooglePhotoUrl = senderAuthor?.googlePhotoUrl,
                                            peerDefaultAvatarType = senderAuthor?.defaultAvatarType,
                                            isSenderVerified = authorsById[msg.senderId]?.isVerified == true,
                                            onVerifiedBadgeClick = onVerifiedBadgeClick,
                                            onReportMessage = if (!isMine && onRequestSafetyReport != null) {
                                                {
                                                    onRequestSafetyReport(
                                                        ReportDialogRequest(
                                                            contentType = ReportContentType.DIRECT_MESSAGE,
                                                            contentId = msg.id.ifBlank { "${conversationId}_${msg.senderId}" },
                                                            reportedUserId = msg.senderId.ifBlank { otherId },
                                                            reportedUserName = msg.senderName.ifBlank { peerName },
                                                            reportedUserHandle = peerHandle,
                                                            contentPreview = msg.text.take(120),
                                                            conversationId = conversationId
                                                        )
                                                    )
                                                }
                                            } else null
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Text-Only Composer (or Blocked / Restriction Notice)
                val messagingRestricted = safetyState?.isMessagingBlocked() == true
                when {
                    messagingRestricted -> {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = "Direct messaging is restricted on your account.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(onClick = onOpenSafetyCenter) {
                                    Text("Review & Appeal")
                                }
                            }
                        }
                    }
                    isPeerBlockedByMe -> {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = "You blocked $peerName. Unblock to send text messages.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(onClick = { onUnblockAuthor(otherId, peerName) }) {
                                    Text("Unblock")
                                }
                            }
                        }
                    }
                    isBlockedByPeer -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "You cannot send messages in this conversation right now.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                    else -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                OutlinedTextField(
                                    value = draftText,
                                    onValueChange = { draftText = it.take(2000) },
                                    placeholder = { Text("Write a text message...") },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = selectLiteraryFontFamily(draftText, "Odia")
                                    ),
                                    maxLines = 4,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("chat_message_input")
                                )
                                IconButton(
                                    onClick = {
                                        val payload = draftText
                                        onSendMessage(payload) {
                                            draftText = ""
                                        }
                                    },
                                    enabled = draftText.isNotBlank() && conversation != null,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("send_chat_message_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send text message",
                                        tint = if (draftText.isNotBlank()) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBlockConfirm && otherId.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { showBlockConfirm = false },
            title = { Text("Block $peerName?") },
            text = {
                Text("$peerName will no longer be able to send you private messages or start a new chat with you.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockConfirm = false
                        onBlockAuthor(otherId, peerName)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Block")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showReportDialog && otherId.isNotBlank()) {
        ReportUserDialog(
            authorName = peerName,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                showReportDialog = false
                onReportAuthor(otherId, peerName, reason, details)
            }
        )
    }
}

@Composable
private fun MessageBubbleRow(
    message: DirectMessage,
    isMine: Boolean,
    peerPhotoUrl: String,
    peerProfilePictureUrl: String? = null,
    peerGooglePhotoUrl: String? = null,
    peerDefaultAvatarType: String? = null,
    isSenderVerified: Boolean = false,
    onVerifiedBadgeClick: () -> Unit = {},
    onReportMessage: (() -> Unit)? = null
) {
    Row(
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (!isMine) {
            AuthorAvatar(
                name = message.senderName,
                photoUrl = peerPhotoUrl,
                profilePictureUrl = peerProfilePictureUrl,
                googlePhotoUrl = peerGooglePhotoUrl,
                defaultAvatarType = peerDefaultAvatarType,
                size = 30.dp
            )
            Spacer(Modifier.width(8.dp))
        }

        Surface(
            color = if (isMine) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            },
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isMine) 16.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 16.dp
            ),
            border = if (isMine) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!isMine) {
                    AuthorNameWithBadge(
                        name = message.senderName,
                        isVerified = isSenderVerified,
                        onBadgeClick = onVerifiedBadgeClick,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = selectLiteraryFontFamily(message.senderName, isProse = false),
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        badgeSize = 13.dp
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = selectLiteraryFontFamily(message.text, "Odia"),
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    ),
                    color = if (isMine) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(
                        text = formatMessageTime(message.createdAt),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (isMine) {
                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    if (isMine) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = if (message.isRead) Icons.Default.DoneAll else Icons.Default.Done,
                            contentDescription = if (message.isRead) "Read" else "Sent",
                            tint = if (message.isRead) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                            },
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
        if (!isMine && onReportMessage != null) {
            IconButton(
                onClick = onReportMessage,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("report_message_button_${message.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Flag,
                    contentDescription = "Report message",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ReportUserDialog(
    authorName: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    var selectedReason by remember { mutableStateOf(userReportReasons.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report Author") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Reporting $authorName for editorial review",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                userReportReasons.forEach { reason ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedReason = reason }
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason }
                        )
                        Text(text = reason, style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(600) },
                    label = { Text("Additional context (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(selectedReason, details) }) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun formatMessageTime(ts: Timestamp?): String {
    if (ts == null) return "Sending..."
    val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
    return fmt.format(ts.toDate())
}

private fun formatConversationTimestamp(ts: Timestamp?): String {
    if (ts == null) return ""
    val date = ts.toDate()
    val cal = Calendar.getInstance()
    val todayYear = cal.get(Calendar.YEAR)
    val todayDay = cal.get(Calendar.DAY_OF_YEAR)
    cal.time = date
    val sameDay = cal.get(Calendar.YEAR) == todayYear && cal.get(Calendar.DAY_OF_YEAR) == todayDay
    val fmt = if (sameDay) {
        SimpleDateFormat("h:mm a", Locale.getDefault())
    } else {
        SimpleDateFormat("d MMM", Locale.getDefault())
    }
    return fmt.format(date)
}
