package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Copyright
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AuthorProfile
import com.example.data.model.ContentModerationStatus
import com.example.data.model.LiteraryComment
import com.example.data.model.LiteraryPost
import com.example.data.model.LiteraryTaxonomy
import com.example.data.model.PostType
import com.example.data.model.ReportContentType
import com.example.data.model.ReportDialogRequest
import com.example.data.model.UserSafetyState
import com.example.ui.components.AuthorAvatar
import com.example.ui.components.AuthorNameWithBadge
import com.example.ui.components.DecodedStaticImage
import com.example.ui.components.EmptyLiteraryState
import com.example.ui.components.PostTypeBadge
import com.example.ui.theme.OdiaFontFamily
import com.example.ui.theme.selectLiteraryFontFamily
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PostReaderScreen(
    postState: UiState<LiteraryPost?>,
    commentsState: UiState<List<LiteraryComment>>,
    authorsById: Map<String, AuthorProfile>,
    isAppreciated: Boolean,
    isBookmarked: Boolean,
    currentUserId: String,
    isAdminUser: Boolean,
    onBack: () -> Unit,
    onOpenAuthor: (String) -> Unit,
    onToggleAppreciation: (String) -> Unit,
    onToggleBookmark: (LiteraryPost) -> Unit,
    onAddComment: (String, String, () -> Unit) -> Unit,
    onDeleteComment: (String, String) -> Unit,
    onEditPost: (LiteraryPost, String, String) -> Unit,
    onDeletePost: (String) -> Unit,
    onSubmitReport: (LiteraryPost, String, String) -> Unit,
    onVerifiedBadgeClick: () -> Unit = {},
    safetyState: UserSafetyState? = null,
    onOpenSafetyCenter: () -> Unit = {},
    onRequestSafetyReport: ((ReportDialogRequest) -> Unit)? = null,
    onOpenCopyrightForm: (ReportDialogRequest) -> Unit = {}
) {
    var fontSizeSp by rememberSaveable { mutableFloatStateOf(17f) }
    var commentDraft by rememberSaveable { mutableStateOf("") }
    var showReportDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val loadedPost = (postState as? UiState.Success)?.data

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = loadedPost?.typeEnum?.labelOr ?: "ପଠନ",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = OdiaFontFamily)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("reader_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { fontSizeSp = (fontSizeSp - 1.5f).coerceAtLeast(14f) }) {
                        Icon(Icons.Default.TextDecrease, contentDescription = "Decrease text size")
                    }
                    IconButton(onClick = { fontSizeSp = (fontSizeSp + 1.5f).coerceAtMost(24f) }) {
                        Icon(Icons.Default.TextIncrease, contentDescription = "Increase text size")
                    }
                    if (loadedPost != null) {
                        IconButton(onClick = { onToggleBookmark(loadedPost) }) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Bookmark work",
                                tint = if (isBookmarked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (loadedPost.authorId == currentUserId) {
                            val isModerated = ContentModerationStatus.isRestricted(loadedPost.status)
                            if (!isModerated) {
                                IconButton(onClick = { showEditDialog = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit work")
                                }
                            }
                            IconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete work")
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    if (onRequestSafetyReport != null) {
                                        onRequestSafetyReport(
                                            ReportDialogRequest(
                                                contentType = ReportContentType.fromPost(loadedPost),
                                                contentId = loadedPost.id,
                                                reportedUserId = loadedPost.authorId,
                                                reportedUserName = loadedPost.authorName,
                                                reportedUserHandle = loadedPost.authorHandle,
                                                contentPreview = loadedPost.title.ifBlank { loadedPost.body.take(90) },
                                                postId = loadedPost.id
                                            )
                                        )
                                    } else {
                                        showReportDialog = true
                                    }
                                },
                                modifier = Modifier.testTag("reader_report_post_button")
                            ) {
                                Icon(Icons.Default.Flag, contentDescription = "Report content")
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (postState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    EmptyLiteraryState(
                        title = "Unable to open publication",
                        subtitle = postState.message
                    )
                }
                is UiState.Success -> {
                    val post = postState.data
                    if (post == null) {
                        EmptyLiteraryState(
                            title = "Publication unavailable",
                            subtitle = "This work may have been removed or archived by its author."
                        )
                    } else {
                        val titleFont = remember(post.title, post.language) {
                            selectLiteraryFontFamily(post.title, post.language, isProse = true)
                        }
                        val bodyFont = remember(post.body, post.language) {
                            selectLiteraryFontFamily(post.body, post.language, isProse = true)
                        }
                        val goldColor = MaterialTheme.colorScheme.secondary

                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 720.dp)
                        ) {
                            if (ContentModerationStatus.isRestricted(post.status)) {
                                item(key = "reader_moderation_notice") {
                                    val modStatus = ContentModerationStatus.fromCode(post.status)
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(12.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Warning,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                                Text(
                                                    text = "Moderation Status: ${modStatus.displayLabel}",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                            }
                                            if (post.moderationReason.isNotBlank()) {
                                                Text(
                                                    text = post.moderationReason,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                            }
                                            if (post.authorId == currentUserId) {
                                                OutlinedButton(onClick = onOpenSafetyCenter) {
                                                    Text("Appeal / Copyright Counter-Notice")
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Metadata & Badges
                            item(key = "reader_meta") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    PostTypeBadge(postType = post.typeEnum)
                                    Text(
                                        text = "${post.language} • ${post.category} • ${post.readingMinutes} min read",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Title
                            if (post.title.isNotBlank()) {
                                item(key = "reader_title") {
                                    Text(
                                        text = post.title,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = titleFont,
                                            fontSize = (fontSizeSp + 6f).sp,
                                            lineHeight = ((fontSizeSp + 6f) * 1.45f).sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }

                            // Author Chip Row
                            item(key = "reader_author") {
                                Card(
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenAuthor(post.authorId) }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        val postAuthorProfile = authorsById[post.authorId]
                                        AuthorAvatar(
                                            name = post.authorName,
                                            photoUrl = postAuthorProfile?.photoUrl,
                                            profilePictureUrl = postAuthorProfile?.profilePictureUrl,
                                            googlePhotoUrl = postAuthorProfile?.googlePhotoUrl,
                                            defaultAvatarType = postAuthorProfile?.defaultAvatarType,
                                            size = 40.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            AuthorNameWithBadge(
                                                name = post.authorName,
                                                isVerified = postAuthorProfile?.isVerified == true,
                                                onBadgeClick = onVerifiedBadgeClick,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontFamily = OdiaFontFamily,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                badgeSize = 15.dp,
                                                badgeTestTag = "reader_author_verified_badge"
                                            )
                                            Text(
                                                text = "@${post.authorHandle} • ${post.authorRole}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Text(
                                            text = "View Profile →",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            // Static Photo (if attached)
                            if (!post.imageBase64.isNullOrBlank()) {
                                item(key = "reader_image") {
                                    DecodedStaticImage(
                                        base64 = post.imageBase64,
                                        contentDescription = post.title.ifBlank { "Literary photograph" },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 180.dp, max = 340.dp)
                                            .clip(MaterialTheme.shapes.large)
                                    )
                                }
                            }

                            // Full Literary Body preserving Odia matras, conjuncts, line breaks & stanzas
                            item(key = "reader_body") {
                                val stanzaModifier = if (post.typeEnum == PostType.POETRY) {
                                    Modifier
                                        .fillMaxWidth()
                                        .drawBehind {
                                            drawLine(
                                                color = goldColor.copy(alpha = 0.75f),
                                                start = Offset(0f, 6f),
                                                end = Offset(0f, size.height - 6f),
                                                strokeWidth = 6f
                                            )
                                        }
                                        .padding(start = 16.dp, top = 4.dp, bottom = 4.dp)
                                } else {
                                    Modifier.fillMaxWidth()
                                }

                                Text(
                                    text = post.body,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = bodyFont,
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = (fontSizeSp * 1.72f).sp
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = stanzaModifier
                                )
                            }

                            // Tags & Copyright Respect Notice
                            item(key = "reader_tags_copyright") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (post.tags.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            post.tags.forEach { tag ->
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        text = "#$tag",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Text(
                                        text = "© Original literary work by ${post.authorName}. Respect author copyright when sharing or quoting.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (post.authorId != currentUserId) {
                                        TextButton(
                                            onClick = {
                                                onOpenCopyrightForm(
                                                    ReportDialogRequest(
                                                        contentType = ReportContentType.fromPost(post),
                                                        contentId = post.id,
                                                        reportedUserId = post.authorId,
                                                        reportedUserName = post.authorName,
                                                        reportedUserHandle = post.authorHandle,
                                                        contentPreview = post.title.ifBlank { post.body.take(80) },
                                                        postId = post.id
                                                    )
                                                )
                                            }
                                        ) {
                                            Icon(Icons.Default.Copyright, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Report Copyright / Plagiarism Issue")
                                        }
                                    }
                                }
                            }

                            // Appreciation Bar
                            item(key = "reader_actions") {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (isAppreciated) {
                                        Button(
                                            onClick = { onToggleAppreciation(post.id) },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier.testTag("appreciate_button")
                                        ) {
                                            Icon(Icons.Default.Favorite, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Appreciated (${post.appreciationCount})")
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = { onToggleAppreciation(post.id) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("appreciate_button")
                                        ) {
                                            Icon(Icons.Default.FavoriteBorder, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Appreciate (${post.appreciationCount})")
                                        }
                                    }

                                    Text(
                                        text = "${post.commentCount} discussions",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Literary Discussion Input
                            item(key = "comment_composer") {
                                val publishingBlocked = safetyState?.isPublishingBlocked() == true
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "ସାହିତ୍ୟ ଆଲୋଚନା • Literary Discussion",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = OdiaFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    )
                                    if (publishingBlocked) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.padding(12.dp)
                                            ) {
                                                Text(
                                                    text = "Commenting is disabled due to an active publishing restriction.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(onClick = onOpenSafetyCenter) {
                                                    Text("Appeal")
                                                }
                                            }
                                        }
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            OutlinedTextField(
                                                value = commentDraft,
                                                onValueChange = { commentDraft = it.take(1000) },
                                                placeholder = { Text("Share thoughtful literary feedback...") },
                                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFamily = selectLiteraryFontFamily(commentDraft, "Odia")
                                                ),
                                                maxLines = 4,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("comment_input")
                                            )
                                            IconButton(
                                                onClick = {
                                                    onAddComment(post.id, commentDraft) {
                                                        commentDraft = ""
                                                    }
                                                },
                                                enabled = commentDraft.isNotBlank(),
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("send_comment_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                                    contentDescription = "Post discussion comment",
                                                    tint = if (commentDraft.isNotBlank()) {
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

                            // Comments List
                            when (commentsState) {
                                is UiState.Loading -> {
                                    item(key = "comments_loading") {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                    }
                                }
                                is UiState.Error -> {
                                    item(key = "comments_error") {
                                        Text(
                                            text = commentsState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                is UiState.Success -> {
                                    if (commentsState.data.isEmpty()) {
                                        item(key = "comments_empty") {
                                            Text(
                                                text = "No reflections yet. Start the literary conversation!",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    } else {
                                        items(commentsState.data, key = { it.id }) { comment ->
                                            Card(
                                                shape = MaterialTheme.shapes.medium,
                                                colors = CardDefaults.cardColors(
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                                ),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.Top,
                                                    modifier = Modifier.padding(12.dp)
                                                ) {
                                                    val commentAuthor = authorsById[comment.authorId]
                                                    AuthorAvatar(
                                                        name = comment.authorName,
                                                        photoUrl = commentAuthor?.photoUrl,
                                                        profilePictureUrl = commentAuthor?.profilePictureUrl,
                                                        googlePhotoUrl = commentAuthor?.googlePhotoUrl,
                                                        defaultAvatarType = commentAuthor?.defaultAvatarType,
                                                        size = 34.dp
                                                    )
                                                    Spacer(Modifier.width(10.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            AuthorNameWithBadge(
                                                                name = comment.authorName,
                                                                isVerified = commentAuthor?.isVerified == true,
                                                                onBadgeClick = onVerifiedBadgeClick,
                                                                style = MaterialTheme.typography.labelMedium.copy(
                                                                    fontFamily = OdiaFontFamily,
                                                                    fontWeight = FontWeight.SemiBold
                                                                ),
                                                                color = MaterialTheme.colorScheme.primary,
                                                                badgeSize = 14.dp,
                                                                modifier = Modifier.weight(1f, fill = false)
                                                            )
                                                            Text(
                                                                text = " • ${comment.authorRole}",
                                                                style = MaterialTheme.typography.labelMedium,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1
                                                            )
                                                        }
                                                        Spacer(Modifier.height(4.dp))
                                                        Text(
                                                            text = comment.body,
                                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                                fontFamily = selectLiteraryFontFamily(comment.body, "Odia"),
                                                                lineHeight = 23.sp
                                                            )
                                                        )
                                                    }
                                                    if (comment.authorId != currentUserId && onRequestSafetyReport != null) {
                                                        IconButton(
                                                            onClick = {
                                                                onRequestSafetyReport(
                                                                    ReportDialogRequest(
                                                                        contentType = ReportContentType.COMMENT,
                                                                        contentId = comment.id,
                                                                        reportedUserId = comment.authorId,
                                                                        reportedUserName = comment.authorName,
                                                                        reportedUserHandle = commentAuthor?.handle ?: "",
                                                                        contentPreview = comment.body.take(120),
                                                                        postId = post.id
                                                                    )
                                                                )
                                                            },
                                                            modifier = Modifier
                                                                .size(48.dp)
                                                                .testTag("report_comment_button_${comment.id}")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Flag,
                                                                contentDescription = "Report comment",
                                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }
                                                    if (comment.authorId == currentUserId || isAdminUser) {
                                                        IconButton(
                                                            onClick = { onDeleteComment(post.id, comment.id) },
                                                            modifier = Modifier.size(48.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.DeleteOutline,
                                                                contentDescription = "Delete comment",
                                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.size(18.dp)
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

                        if (showReportDialog) {
                            ReportPostDialog(
                                postTitle = post.title.ifBlank { post.body.take(40) },
                                onDismiss = { showReportDialog = false },
                                onSubmit = { reason, details ->
                                    onSubmitReport(post, reason, details)
                                    showReportDialog = false
                                }
                            )
                        }

                        if (showEditDialog) {
                            EditPostDialog(
                                post = post,
                                onDismiss = { showEditDialog = false },
                                onSave = { newTitle, newBody ->
                                    onEditPost(post, newTitle, newBody)
                                    showEditDialog = false
                                }
                            )
                        }

                        if (showDeleteConfirm) {
                            AlertDialog(
                                onDismissRequest = { showDeleteConfirm = false },
                                title = { Text("Delete Publication?") },
                                text = { Text("This literary work and its discussion thread will be permanently removed.") },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            showDeleteConfirm = false
                                            onDeletePost(post.id)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        Text("Delete")
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReportPostDialog(
    postTitle: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    var selectedReason by remember { mutableStateOf(LiteraryTaxonomy.reportReasons.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report Content / Copyright") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Reporting: \"$postTitle\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LiteraryTaxonomy.reportReasons.forEach { reason ->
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
                    label = { Text("Additional details") },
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

@Composable
private fun EditPostDialog(
    post: LiteraryPost,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var title by remember { mutableStateOf(post.title) }
    var body by remember { mutableStateOf(post.body) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Literary Work") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(160) },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it.take(20000) },
                    label = { Text("Content") },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, body) },
                enabled = body.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
