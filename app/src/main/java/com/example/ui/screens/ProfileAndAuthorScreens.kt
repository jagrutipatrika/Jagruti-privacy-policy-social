package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Copyright
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.example.R
import com.example.data.model.AuthFormValidator
import com.example.data.model.AuthorProfile
import com.example.data.model.BlockedUser
import com.example.data.model.BookmarkItem
import com.example.data.model.ConsentRecord
import com.example.data.model.ConsentStatus
import com.example.data.model.DefaultAvatarType
import com.example.data.model.FollowConnectionItem
import com.example.data.model.LegalDocType
import com.example.data.model.LegalDocumentsCatalog
import com.example.data.model.LiteraryPost
import com.example.data.model.LiteraryTaxonomy
import com.example.data.model.ModerationReport
import com.example.data.model.PostType
import com.example.data.model.ProfilePictureResolver
import com.example.data.model.ProfilePictureSource
import com.example.data.model.ReportContentType
import com.example.data.model.ReportDialogRequest
import com.example.data.model.ResolvedLegalDocuments
import com.example.data.model.UserSafetyState
import com.example.data.model.UsernameValidationResult
import com.example.data.model.UsernameValidator
import com.example.ui.components.AuthorAvatar
import com.example.ui.components.AuthorNameWithBadge
import com.example.ui.components.AvatarCropperDialog
import com.example.ui.components.EmptyLiteraryState
import com.example.ui.components.LiteraryPostCard
import com.example.ui.components.NotificationBellButton
import com.example.ui.components.PostTypeBadge
import com.example.ui.theme.OdiaDisplayFontFamily
import com.example.ui.theme.OdiaFontFamily
import com.example.ui.viewmodel.PhotoUploadState
import com.example.ui.viewmodel.UiState
import com.example.util.CropImageResult
import com.example.util.ImageCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    myProfile: AuthorProfile?,
    myPostsState: UiState<List<LiteraryPost>>,
    myFollowersState: UiState<List<FollowConnectionItem>>,
    myFollowingState: UiState<List<FollowConnectionItem>>,
    bookmarks: List<BookmarkItem>,
    myReports: List<ModerationReport>,
    adminReports: List<ModerationReport>,
    blockedUsers: List<BlockedUser>,
    isAdminUser: Boolean,
    isBusy: Boolean,
    photoUploadState: PhotoUploadState,
    emailPhotoUrl: String?,
    bookmarkedIds: Set<String>,
    onUpdateProfile: (String, String, String, String, String, String, (String) -> Unit, () -> Unit) -> Unit,
    onUseEmailProfilePhoto: () -> Unit,
    onSelectDefaultAvatar: (DefaultAvatarType) -> Unit = {},
    onUploadProfilePhoto: (ByteArray, () -> Unit) -> Unit,
    onRemoveProfilePhoto: () -> Unit,
    onClearPhotoError: () -> Unit,
    onUnblockAuthor: (String, String) -> Unit,
    onNotifyMessage: (String) -> Unit,
    onOpenConnections: (Int) -> Unit,
    onOpenReader: (String) -> Unit,
    onToggleBookmark: (LiteraryPost) -> Unit,
    onModerateReport: (ModerationReport, Boolean) -> Unit,
    onNavigateToWrite: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    unreadNotificationsCount: Int = 0,
    pushNotificationsEnabled: Boolean = true,
    onOpenNotifications: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onVerifiedBadgeClick: () -> Unit = {},
    userEmail: String? = null,
    isEmailVerified: Boolean = false,
    linkedProviders: List<String> = emptyList(),
    onLinkGoogle: () -> Unit = {},
    onLinkPassword: (String, String, (String) -> Unit, () -> Unit) -> Unit = { _, _, _, _ -> },
    onSendVerificationEmail: () -> Unit = {},
    onSendPasswordResetEmail: () -> Unit = {},
    legalDocuments: ResolvedLegalDocuments = LegalDocumentsCatalog.defaultBundle(),
    consentStatus: ConsentStatus? = null,
    consentRecords: List<ConsentRecord> = emptyList(),
    onOpenLegalDoc: (LegalDocType) -> Unit = {},
    safetyState: UserSafetyState? = null,
    unreadSafetyNotificationsCount: Int = 0,
    moderatedWorksCount: Int = 0,
    onOpenSafetyCenter: () -> Unit = {},
    onOpenCopyrightForm: () -> Unit = {}
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showEditProfile by remember { mutableStateOf(false) }
    var editProfileError by remember { mutableStateOf<String?>(null) }
    var showLinkPasswordDialog by remember { mutableStateOf(false) }
    var cropSourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showRemovePhotoConfirm by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                ImageCodec.decodeBitmapForCrop(context, uri)
            }
            when (result) {
                is CropImageResult.Success -> cropSourceBitmap = result.bitmap
                is CropImageResult.Rejected -> onNotifyMessage(result.reason)
            }
        }
    }

    val tabs = remember(isAdminUser) {
        if (isAdminUser) {
            listOf("My Works", "Reading List", "Policy & Safety", "Moderation")
        } else {
            listOf("My Works", "Reading List", "Policy & Safety")
        }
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
                .widthIn(max = 720.dp)
                .testTag("profile_lazy_list")
        ) {
            if (safetyState?.hasAnyRestrictionOrWarning() == true || unreadSafetyNotificationsCount > 0 || moderatedWorksCount > 0) {
                item(key = "profile_safety_banner") {
                    AccountModerationBanner(
                        safetyState = safetyState,
                        unreadSafetyCount = unreadSafetyNotificationsCount,
                        moderatedWorksCount = moderatedWorksCount,
                        onOpenSafetyCenter = onOpenSafetyCenter
                    )
                }
            }

            // Author Identity Card
            item(key = "profile_header") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !isBusy) {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .testTag("change_profile_photo_avatar")
                            ) {
                                AuthorAvatar(
                                    name = myProfile?.displayName ?: "Writer",
                                    photoUrl = myProfile?.photoUrl,
                                    profilePictureUrl = myProfile?.profilePictureUrl,
                                    googlePhotoUrl = myProfile?.googlePhotoUrl,
                                    defaultAvatarType = myProfile?.defaultAvatarType,
                                    size = 68.dp,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                                if (photoUploadState is PhotoUploadState.Uploading) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(68.dp)
                                            .align(Alignment.Center)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                                    ) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                        .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoCamera,
                                        contentDescription = "Update profile photo",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                AuthorNameWithBadge(
                                    name = myProfile?.displayName ?: "Loading profile...",
                                    isVerified = myProfile?.isVerified == true,
                                    onBadgeClick = onVerifiedBadgeClick,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = OdiaDisplayFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    badgeSize = 18.dp,
                                    badgeTestTag = "profile_verified_badge"
                                )
                                if (!myProfile?.odiaName.isNullOrBlank()) {
                                    Text(
                                        text = myProfile!!.odiaName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = OdiaFontFamily),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = "@${myProfile?.handle ?: "..."} • ${myProfile?.role ?: "Poet"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NotificationBellButton(
                                    unreadCount = unreadNotificationsCount,
                                    onClick = onOpenNotifications,
                                    testTag = "profile_notification_bell_button"
                                )
                                IconButton(
                                    onClick = { showEditProfile = true },
                                    modifier = Modifier.testTag("edit_profile_button")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit author profile")
                                }
                            }
                        }

                        val resolvedAvatar = myProfile?.resolvedAvatar() ?: ProfilePictureResolver.resolve()
                        val hasCustomPhoto = resolvedAvatar.source == ProfilePictureSource.CUSTOM_UPLOAD
                        val availableGooglePhoto = myProfile?.googlePhotoUrl?.trim()?.takeIf { it.isNotBlank() } ?: emailPhotoUrl
                        val hasEmailPhoto = !availableGooglePhoto.isNullOrBlank()
                        val isUsingEmailPhoto = resolvedAvatar.source == ProfilePictureSource.GOOGLE_ACCOUNT

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (hasEmailPhoto && !isUsingEmailPhoto) {
                                Button(
                                    onClick = {
                                        onClearPhotoError()
                                        onUseEmailProfilePhoto()
                                    },
                                    enabled = !isBusy && photoUploadState !is PhotoUploadState.Uploading,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("use_email_photo_button")
                                ) {
                                    Icon(Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Use Google Photo",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    onClearPhotoError()
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isBusy && photoUploadState !is PhotoUploadState.Uploading,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("upload_photo_button")
                            ) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (!hasCustomPhoto) "Upload Custom Photo" else "Change Photo",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            if (hasCustomPhoto) {
                                TextButton(
                                    onClick = {
                                        onClearPhotoError()
                                        showRemovePhotoConfirm = true
                                    },
                                    enabled = !isBusy && photoUploadState !is PhotoUploadState.Uploading,
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.testTag("remove_photo_button")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remove", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = when (resolvedAvatar.source) {
                                    ProfilePictureSource.CUSTOM_UPLOAD -> "Using your custom uploaded profile picture"
                                    ProfilePictureSource.GOOGLE_ACCOUNT -> "Using your Google account profile picture"
                                    ProfilePictureSource.DEFAULT_MALE -> "Using built-in Male default avatar"
                                    ProfilePictureSource.DEFAULT_FEMALE -> "Using built-in Female default avatar"
                                    ProfilePictureSource.FALLBACK_MONOGRAM -> "Using literary monogram fallback avatar"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("profile_avatar_source_label")
                            )
                        }

                        when (photoUploadState) {
                            is PhotoUploadState.Uploading -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
                                        Text(
                                            text = photoUploadState.stepMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            is PhotoUploadState.Error -> {
                                if (cropSourceBitmap == null) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("profile_photo_error")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ErrorOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = photoUploadState.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = onClearPhotoError,
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Dismiss error",
                                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            PhotoUploadState.Idle -> Unit
                        }

                        if (!myProfile?.bio.isNullOrBlank()) {
                            Text(
                                text = myProfile!!.bio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        val worksCountText = when (myPostsState) {
                            is UiState.Success -> "${myPostsState.data.size}"
                            is UiState.Loading -> "–"
                            is UiState.Error -> "0"
                        }
                        val followersCountText = when (myFollowersState) {
                            is UiState.Success -> "${myFollowersState.data.size}"
                            is UiState.Loading -> "–"
                            is UiState.Error -> "0"
                        }
                        val followingCountText = when (myFollowingState) {
                            is UiState.Success -> "${myFollowingState.data.size}"
                            is UiState.Loading -> "–"
                            is UiState.Error -> "0"
                        }

                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StatPill(
                                label = "Works",
                                value = worksCountText,
                                onClick = { selectedTab = 0 },
                                testTag = "profile_works_stat"
                            )
                            StatPill(
                                label = "Followers",
                                value = followersCountText,
                                onClick = { onOpenConnections(0) },
                                testTag = "profile_followers_stat"
                            )
                            StatPill(
                                label = "Following",
                                value = followingCountText,
                                onClick = { onOpenConnections(1) },
                                testTag = "profile_following_stat"
                            )
                        }
                    }
                }
            }

            // Profile Sub-tabs
            item(key = "profile_tabs") {
                TabRow(
                    selectedTabIndex = selectedTab.coerceAtMost(tabs.lastIndex),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.testTag("profile_tabs")
                ) {
                    tabs.forEachIndexed { idx, title ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    when (myPostsState) {
                        is UiState.Loading -> {
                            item(key = "my_posts_loading") {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                        is UiState.Error -> {
                            item(key = "my_posts_error") {
                                Text(myPostsState.message, color = MaterialTheme.colorScheme.error)
                            }
                        }
                        is UiState.Success -> {
                            if (myPostsState.data.isEmpty()) {
                                item(key = "my_posts_empty") {
                                    EmptyLiteraryState(
                                        title = "ଆପଣଙ୍କ ପ୍ରଥମ ଲେଖା ପ୍ରକାଶ କରନ୍ତୁ",
                                        subtitle = "Your published poems, stories, essays, and reflections will appear here.",
                                        actionLabel = "Start Writing",
                                        onAction = onNavigateToWrite
                                    )
                                }
                            } else {
                                items(myPostsState.data, key = { "my_${it.id}" }) { post ->
                                    LiteraryPostCard(
                                        post = post,
                                        isBookmarked = post.id in bookmarkedIds,
                                        isOwnPost = true,
                                        onOpenReader = { onOpenReader(post.id) },
                                        onOpenAuthor = {},
                                        onToggleBookmark = { onToggleBookmark(post) },
                                        onReport = {},
                                        authorPhotoUrl = myProfile?.photoUrl,
                                        authorProfilePictureUrl = myProfile?.profilePictureUrl,
                                        authorGooglePhotoUrl = myProfile?.googlePhotoUrl,
                                        authorDefaultAvatarType = myProfile?.defaultAvatarType,
                                        authorIsVerified = myProfile?.isVerified == true,
                                        onVerifiedBadgeClick = onVerifiedBadgeClick
                                    )
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (bookmarks.isEmpty()) {
                        item(key = "bookmarks_empty") {
                            EmptyLiteraryState(
                                title = "Reading list is empty",
                                subtitle = "Bookmark poems, stories, and articles from the feed to revisit them anytime."
                            )
                        }
                    } else {
                        items(bookmarks, key = { "bm_${it.postId}" }) { bm ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenReader(bm.postId) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bm.title.ifBlank { "Untitled literary piece" },
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = OdiaFontFamily),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "By ${bm.authorName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    PostTypeBadge(postType = PostType.fromCode(bm.postType))
                                }
                            }
                        }
                    }
                }
                2 -> {
                    item(key = "profile_picture_management_card") {
                        val resolvedAvatar = myProfile?.resolvedAvatar() ?: ProfilePictureResolver.resolve()
                        val selectedDefault = DefaultAvatarType.fromCode(myProfile?.defaultAvatarType)
                        val hasCustomPhoto = resolvedAvatar.source == ProfilePictureSource.CUSTOM_UPLOAD
                        val uploading = photoUploadState is PhotoUploadState.Uploading

                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_picture_management_card")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    AuthorAvatar(
                                        name = myProfile?.displayName ?: "Writer",
                                        photoUrl = myProfile?.photoUrl,
                                        profilePictureUrl = myProfile?.profilePictureUrl,
                                        googlePhotoUrl = myProfile?.googlePhotoUrl,
                                        defaultAvatarType = myProfile?.defaultAvatarType,
                                        size = 56.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Profile Picture Management",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = "Active: ${resolvedAvatar.source.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "Custom photos are resized to 400×400 JPEG (max 5 MB: JPEG, PNG, WebP). Built-in avatars stay bundled on your device.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // Built-in Default Male & Female Avatars
                                Text(
                                    text = "Built-in Default Avatars",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val maleSelected = selectedDefault == DefaultAvatarType.MALE
                                    Surface(
                                        onClick = {
                                            onClearPhotoError()
                                            onSelectDefaultAvatar(DefaultAvatarType.MALE)
                                        },
                                        enabled = !isBusy && !uploading,
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (maleSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        border = BorderStroke(
                                            width = if (maleSelected) 2.dp else 1.dp,
                                            color = if (maleSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("select_male_avatar_button")
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(10.dp)
                                        ) {
                                            Image(
                                                painter = painterResource(id = R.drawable.avatar_default_male),
                                                contentDescription = "Choose Default Male Avatar",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(52.dp)
                                                    .clip(CircleShape)
                                            )
                                            Text(
                                                text = "Choose Default Male Avatar",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (maleSelected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (maleSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (maleSelected) {
                                                Text(
                                                    text = "Selected",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }

                                    val femaleSelected = selectedDefault == DefaultAvatarType.FEMALE
                                    Surface(
                                        onClick = {
                                            onClearPhotoError()
                                            onSelectDefaultAvatar(DefaultAvatarType.FEMALE)
                                        },
                                        enabled = !isBusy && !uploading,
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (femaleSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        border = BorderStroke(
                                            width = if (femaleSelected) 2.dp else 1.dp,
                                            color = if (femaleSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("select_female_avatar_button")
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(10.dp)
                                        ) {
                                            Image(
                                                painter = painterResource(id = R.drawable.avatar_default_female),
                                                contentDescription = "Choose Default Female Avatar",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(52.dp)
                                                    .clip(CircleShape)
                                            )
                                            Text(
                                                text = "Choose Default Female Avatar",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (femaleSelected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (femaleSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (femaleSelected) {
                                                Text(
                                                    text = "Selected",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }

                                // Option 4: Remove Custom Profile Picture
                                OutlinedButton(
                                    onClick = {
                                        onClearPhotoError()
                                        showRemovePhotoConfirm = true
                                    },
                                    enabled = hasCustomPhoto && !isBusy && !uploading,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("manage_remove_photo_button")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (hasCustomPhoto) {
                                            "Remove Custom Profile Picture"
                                        } else {
                                            "Remove Custom Profile Picture (No Custom Photo)"
                                        }
                                    )
                                }

                                when (photoUploadState) {
                                    is PhotoUploadState.Uploading -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                            Text(
                                                text = photoUploadState.stepMessage,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    is PhotoUploadState.Error -> {
                                        Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("manage_photo_error_banner")
                                        ) {
                                            Text(
                                                text = photoUploadState.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                    PhotoUploadState.Idle -> Unit
                                }
                            }
                        }
                    }

                    item(key = "policy_card") {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Jagruti Patrika Community Charter",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                Text(
                                    text = "• Literature comes first: Odia & English poetry, stories, articles, and reflections only.\n" +
                                        "• Text-Only Literary Posts: image attachments, reels, video uploads, video calls, and animated GIFs are disabled in posts.\n" +
                                        "• Originality & Copyright: respect every writer's intellectual property and cite sources.\n" +
                                        "• Transparent Moderation: community reports are reviewed fairly without hidden algorithmic bias.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    text = "Blocked Authors (${blockedUsers.size})",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                if (blockedUsers.isEmpty()) {
                                    Text(
                                        text = "No blocked authors. You can block or report abusive users from any chat conversation.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    blockedUsers.forEach { blocked ->
                                        val blockedId = blocked.blockedAuthorId.ifBlank { blocked.id }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = blocked.blockedName,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(
                                                onClick = { onUnblockAuthor(blockedId, blocked.blockedName) }
                                            ) {
                                                Text("Unblock")
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    text = "Your Submitted Reports (${myReports.size})",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                if (myReports.isEmpty()) {
                                    Text(
                                        text = "You have not submitted any moderation reports.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    myReports.forEach { rep ->
                                        Text(
                                            text = "• ${rep.postTitle}: ${rep.reason} [${rep.status.uppercase()}]",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Account Security & Sign-In Methods",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                                if (!userEmail.isNullOrBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = userEmail,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
                                            )
                                            Text(
                                                text = if (isEmailVerified) "Email verified" else "Email not verified yet",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isEmailVerified) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.error
                                                }
                                            )
                                        }
                                        if (!isEmailVerified) {
                                            TextButton(
                                                onClick = onSendVerificationEmail,
                                                modifier = Modifier.testTag("profile_verify_email_button")
                                            ) {
                                                Text("Verify Email")
                                            }
                                        }
                                    }
                                }
                                val hasGoogleLinked = "google.com" in linkedProviders
                                val hasPasswordLinked = "password" in linkedProviders
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    AssistChip(
                                        onClick = {},
                                        enabled = false,
                                        label = { Text(if (hasGoogleLinked) "Google: Linked" else "Google: Not Linked") }
                                    )
                                    AssistChip(
                                        onClick = {},
                                        enabled = false,
                                        label = { Text(if (hasPasswordLinked) "Password: Linked" else "Password: Not Linked") }
                                    )
                                }
                                if (!hasGoogleLinked) {
                                    OutlinedButton(
                                        onClick = onLinkGoogle,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("profile_link_google_button")
                                    ) {
                                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Link Google Account")
                                    }
                                }
                                if (!hasPasswordLinked) {
                                    OutlinedButton(
                                        onClick = { showLinkPasswordDialog = true },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("profile_link_password_button")
                                    ) {
                                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Add Email & Password Sign-In")
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = onSendPasswordResetEmail,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("profile_send_password_reset_button")
                                    ) {
                                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Send Password Reset Email")
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                OutlinedButton(
                                    onClick = onOpenNotificationSettings,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("profile_notification_settings_button")
                                ) {
                                    Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (pushNotificationsEnabled) {
                                            "Notification Settings (Push On)"
                                        } else {
                                            "Notification Settings (Push Paused)"
                                        }
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                OutlinedButton(
                                    onClick = onOpenSafetyCenter,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("profile_safety_center_button")
                                ) {
                                    Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (unreadSafetyNotificationsCount > 0) {
                                            "Account Safety, Appeals & Notices ($unreadSafetyNotificationsCount)"
                                        } else {
                                            "Account Safety, Appeals & Blocked Authors"
                                        }
                                    )
                                }
                                OutlinedButton(
                                    onClick = onOpenCopyrightForm,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("profile_file_copyright_button")
                                ) {
                                    Icon(Icons.Default.Copyright, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("File Copyright / Plagiarism Complaint")
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Legal Documents & Consent Records",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onOpenLegalDoc(LegalDocType.TERMS) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("profile_open_terms_button")
                                ) {
                                    Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Terms & Conditions (v${legalDocuments.terms.version})",
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (consentStatus?.termsAccepted == true) {
                                        Text(
                                            text = "v${consentStatus.termsVersion}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onOpenLegalDoc(LegalDocType.PRIVACY) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("profile_open_privacy_button")
                                ) {
                                    Icon(Icons.Default.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Privacy Policy (v${legalDocuments.privacy.version})",
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (consentStatus?.privacyAcknowledged == true) {
                                        Text(
                                            text = "v${consentStatus.privacyVersion}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onOpenLegalDoc(LegalDocType.GUIDELINES) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("profile_open_guidelines_button")
                                ) {
                                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Community Guidelines (v${legalDocuments.guidelines.version})",
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (consentStatus?.guidelinesAccepted == true) {
                                        Text(
                                            text = "v${consentStatus.guidelinesVersion}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (consentStatus != null) {
                                    Text(
                                        text = "Latest consent recorded: ${formatConsentDate(consentStatus.updatedAt?.seconds ?: consentStatus.termsAcceptedAt?.seconds)} • ${consentRecords.size} audit record(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Text(
                                            text = "Privacy, Copyright & Legal Support",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = "For privacy requests, copyright/takedown complaints, account deletion or security issues, content reports, and legal inquiries contact ${LegalDocumentsCatalog.CONTACT_EMAIL}.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    openLegalContactEmail(
                                                        context = context,
                                                        subject = "Jagruti Patrika — Legal / Privacy / Account Support",
                                                        body = "Account Email: ${userEmail ?: ""}\nUsername: @${myProfile?.handle ?: ""}\n\nDetails:",
                                                        onFeedbackMessage = onNotifyMessage
                                                    )
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("profile_contact_email_button")
                                            ) {
                                                Icon(Icons.Default.MailOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Email Support", maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = { openLegalWebsite(context, onNotifyMessage) },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("profile_website_button")
                                            ) {
                                                Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Website", maxLines = 1)
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                if (isAdminUser) {
                                    Button(
                                        onClick = onOpenAdminPanel,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("open_admin_panel_button")
                                    ) {
                                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Open Editorial Admin Panel")
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = onSignOut,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Switch to Editorial Admin Account")
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                OutlinedButton(
                                    onClick = onSignOut,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("sign_out_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Sign Out")
                                }
                            }
                        }
                    }
                }
                3 -> {
                    item(key = "admin_header") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Editorial Moderation Queue (${adminReports.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                    if (adminReports.isEmpty()) {
                        item(key = "admin_empty") {
                            EmptyLiteraryState(
                                title = "No moderation reports",
                                subtitle = "All literary discussions and publications are currently clear."
                            )
                        }
                    } else {
                        items(adminReports, key = { "rep_${it.id}" }) { report ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Text(
                                        text = "${report.postTitle} • [${report.status.uppercase()}]",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Reason: ${report.reason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (report.details.isNotBlank()) {
                                        Text(
                                            text = report.details,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    if (report.status == "pending") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onModerateReport(report, true) },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                            ) {
                                                Text("Flag Post")
                                            }
                                            OutlinedButton(
                                                onClick = { onModerateReport(report, false) }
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
            }
        }
    }

    if (showEditProfile && myProfile != null) {
        EditProfileDialog(
            profile = myProfile,
            externalError = editProfileError,
            onClearExternalError = { editProfileError = null },
            onDismiss = {
                editProfileError = null
                showEditProfile = false
            },
            onSave = { name, odiaName, handle, role, bio, location ->
                editProfileError = null
                onUpdateProfile(
                    name,
                    odiaName,
                    handle,
                    role,
                    bio,
                    location,
                    { err -> editProfileError = err },
                    {
                        editProfileError = null
                        showEditProfile = false
                    }
                )
            }
        )
    }

    if (showLinkPasswordDialog) {
        LinkPasswordDialog(
            email = userEmail,
            onDismiss = { showLinkPasswordDialog = false },
            onSubmit = { password, confirm, onError ->
                onLinkPassword(password, confirm, onError) {
                    showLinkPasswordDialog = false
                }
            }
        )
    }

    if (cropSourceBitmap != null) {
        AvatarCropperDialog(
            sourceBitmap = cropSourceBitmap!!,
            photoUploadState = photoUploadState,
            onDismiss = {
                onClearPhotoError()
                cropSourceBitmap?.recycle()
                cropSourceBitmap = null
            },
            onConfirmCrop = { jpegBytes ->
                onUploadProfilePhoto(jpegBytes) {
                    cropSourceBitmap?.recycle()
                    cropSourceBitmap = null
                }
            }
        )
    }

    if (showRemovePhotoConfirm) {
        val hasGoogleFallback = !(myProfile?.googlePhotoUrl.isNullOrBlank())
        val selectedDefault = DefaultAvatarType.fromCode(myProfile?.defaultAvatarType)
        val fallbackDescription = when {
            hasGoogleFallback -> "your Google account profile picture"
            selectedDefault == DefaultAvatarType.MALE -> "your built-in Male default avatar"
            selectedDefault == DefaultAvatarType.FEMALE -> "your built-in Female default avatar"
            else -> "your default literary monogram avatar"
        }
        AlertDialog(
            onDismissRequest = { showRemovePhotoConfirm = false },
            title = { Text("Remove Custom Profile Picture?") },
            text = {
                Text("Your custom uploaded portrait will be deleted from storage, and your profile across posts and chats will show $fallbackDescription.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRemovePhotoConfirm = false
                        onRemoveProfilePhoto()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_remove_photo_button")
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemovePhotoConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthorDetailScreen(
    author: AuthorProfile?,
    postsState: UiState<List<LiteraryPost>>,
    followersState: UiState<List<FollowConnectionItem>>,
    followingState: UiState<List<FollowConnectionItem>>,
    isCurrentUser: Boolean,
    isFollowing: Boolean,
    bookmarkedIds: Set<String>,
    currentUserId: String,
    onBack: () -> Unit,
    onToggleFollow: (AuthorProfile) -> Unit,
    onMessageAuthor: (AuthorProfile) -> Unit,
    onOpenConnections: (Int) -> Unit,
    onOpenReader: (String) -> Unit,
    onToggleBookmark: (LiteraryPost) -> Unit,
    onReportPost: (LiteraryPost) -> Unit,
    onVerifiedBadgeClick: () -> Unit = {},
    isBlockedByMe: Boolean = false,
    onOpenSafetyReport: (ReportDialogRequest) -> Unit = {},
    onOpenCopyrightForm: (ReportDialogRequest) -> Unit = {},
    onBlockAuthor: (String, String) -> Unit = { _, _ -> },
    onUnblockAuthor: (String, String) -> Unit = { _, _ -> }
) {
    var safetyMenuExpanded by remember { mutableStateOf(false) }
    var showBlockAuthorConfirm by remember { mutableStateOf(false) }
    val resolvedAuthorId = author?.authorId?.ifBlank { author.id } ?: ""

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    AuthorNameWithBadge(
                        name = author?.displayName ?: "Author Profile",
                        isVerified = author?.isVerified == true,
                        onBadgeClick = onVerifiedBadgeClick,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = OdiaFontFamily),
                        badgeSize = 15.dp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (!isCurrentUser && author != null && resolvedAuthorId.isNotBlank()) {
                        Box {
                            IconButton(
                                onClick = { safetyMenuExpanded = true },
                                modifier = Modifier.testTag("author_detail_safety_menu_button")
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Author safety options")
                            }
                            DropdownMenu(
                                expanded = safetyMenuExpanded,
                                onDismissRequest = { safetyMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Report Author Profile") },
                                    leadingIcon = { Icon(Icons.Default.Flag, contentDescription = null) },
                                    onClick = {
                                        safetyMenuExpanded = false
                                        onOpenSafetyReport(
                                            ReportDialogRequest(
                                                contentType = ReportContentType.USER_PROFILE,
                                                contentId = resolvedAuthorId,
                                                reportedUserId = resolvedAuthorId,
                                                reportedUserName = author.displayName,
                                                reportedUserHandle = author.handle,
                                                contentPreview = "${author.displayName} (@${author.handle}) • ${author.bio.take(90)}"
                                            )
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Report Username / Profile Info") },
                                    leadingIcon = { Icon(Icons.Default.Flag, contentDescription = null) },
                                    onClick = {
                                        safetyMenuExpanded = false
                                        onOpenSafetyReport(
                                            ReportDialogRequest(
                                                contentType = ReportContentType.USERNAME_PROFILE,
                                                contentId = resolvedAuthorId,
                                                reportedUserId = resolvedAuthorId,
                                                reportedUserName = author.displayName,
                                                reportedUserHandle = author.handle,
                                                contentPreview = "@${author.handle} • ${author.displayName}"
                                            )
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("File Copyright Complaint") },
                                    leadingIcon = { Icon(Icons.Default.Copyright, contentDescription = null) },
                                    onClick = {
                                        safetyMenuExpanded = false
                                        onOpenCopyrightForm(
                                            ReportDialogRequest(
                                                contentType = ReportContentType.USER_PROFILE,
                                                contentId = resolvedAuthorId,
                                                reportedUserId = resolvedAuthorId,
                                                reportedUserName = author.displayName,
                                                reportedUserHandle = author.handle,
                                                contentPreview = "Author profile & works by ${author.displayName}"
                                            )
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isBlockedByMe) "Unblock Author" else "Block Author") },
                                    leadingIcon = { Icon(Icons.Default.Block, contentDescription = null) },
                                    onClick = {
                                        safetyMenuExpanded = false
                                        if (isBlockedByMe) {
                                            onUnblockAuthor(resolvedAuthorId, author.displayName)
                                        } else {
                                            showBlockAuthorConfirm = true
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }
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
            ) {
                if (author != null) {
                    item(key = "author_bio") {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(18.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AuthorAvatar(
                                        name = author.displayName,
                                        photoUrl = author.photoUrl,
                                        profilePictureUrl = author.profilePictureUrl,
                                        googlePhotoUrl = author.googlePhotoUrl,
                                        defaultAvatarType = author.defaultAvatarType,
                                        size = 60.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        AuthorNameWithBadge(
                                            name = author.displayName,
                                            isVerified = author.isVerified,
                                            onBadgeClick = onVerifiedBadgeClick,
                                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = OdiaDisplayFontFamily),
                                            maxLines = 2,
                                            badgeSize = 18.dp,
                                            badgeTestTag = "author_detail_verified_badge"
                                        )
                                        if (author.odiaName.isNotBlank()) {
                                            Text(
                                                text = author.odiaName,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = OdiaFontFamily),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Text(
                                            text = "@${author.handle} • ${author.role} • ${author.location}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (author.bio.isNotBlank()) {
                                    Text(text = author.bio, style = MaterialTheme.typography.bodyMedium)
                                }
                                val worksCountText = when (postsState) {
                                    is UiState.Success -> "${postsState.data.size}"
                                    is UiState.Loading -> "–"
                                    is UiState.Error -> "0"
                                }
                                val authorFollowersCountText = when (followersState) {
                                    is UiState.Success -> "${followersState.data.size}"
                                    is UiState.Loading -> "–"
                                    is UiState.Error -> "0"
                                }
                                val authorFollowingCountText = when (followingState) {
                                    is UiState.Success -> "${followingState.data.size}"
                                    is UiState.Loading -> "–"
                                    is UiState.Error -> "0"
                                }
                                Row(
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    StatPill(
                                        label = "Works",
                                        value = worksCountText,
                                        testTag = "author_works_stat"
                                    )
                                    StatPill(
                                        label = "Followers",
                                        value = authorFollowersCountText,
                                        onClick = { onOpenConnections(0) },
                                        testTag = "author_followers_stat"
                                    )
                                    StatPill(
                                        label = "Following",
                                        value = authorFollowingCountText,
                                        onClick = { onOpenConnections(1) },
                                        testTag = "author_following_stat"
                                    )
                                }
                                if (!isCurrentUser) {
                                    if (!isBlockedByMe) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            OutlinedButton(
                                                onClick = { onMessageAuthor(author) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("author_detail_message_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.MailOutline,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text("Message")
                                            }
                                            if (isFollowing) {
                                                OutlinedButton(
                                                    onClick = { onToggleFollow(author) },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Following")
                                                }
                                            } else {
                                                Button(
                                                    onClick = { onToggleFollow(author) },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Follow")
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                onOpenSafetyReport(
                                                    ReportDialogRequest(
                                                        contentType = ReportContentType.USER_PROFILE,
                                                        contentId = resolvedAuthorId,
                                                        reportedUserId = resolvedAuthorId,
                                                        reportedUserName = author.displayName,
                                                        reportedUserHandle = author.handle,
                                                        contentPreview = "${author.displayName} (@${author.handle})"
                                                    )
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("author_detail_report_button")
                                        ) {
                                            Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Report")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                if (isBlockedByMe) {
                                                    onUnblockAuthor(resolvedAuthorId, author.displayName)
                                                } else {
                                                    showBlockAuthorConfirm = true
                                                }
                                            },
                                            colors = if (!isBlockedByMe) {
                                                ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                            } else {
                                                ButtonDefaults.outlinedButtonColors()
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("author_detail_block_button")
                                        ) {
                                            Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isBlockedByMe) "Unblock" else "Block")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isBlockedByMe && author != null) {
                    item(key = "blocked_author_notice") {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Text(
                                    text = "You blocked ${author.displayName}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Their works and comments are hidden from your feed, and they cannot send you messages, follow you, or comment on your works. Blocking is silent and never notifies the other user.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                OutlinedButton(
                                    onClick = { onUnblockAuthor(resolvedAuthorId, author.displayName) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Unblock ${author.displayName}")
                                }
                            }
                        }
                    }
                } else {
                    when (postsState) {
                        is UiState.Loading -> {
                            item(key = "ap_loading") {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                        is UiState.Error -> {
                            item(key = "ap_error") {
                                Text(postsState.message, color = MaterialTheme.colorScheme.error)
                            }
                        }
                        is UiState.Success -> {
                            if (postsState.data.isEmpty()) {
                                item(key = "ap_empty") {
                                    EmptyLiteraryState(
                                        title = "No published works yet",
                                        subtitle = "Check back soon for new writing from this author."
                                    )
                                }
                            } else {
                                items(postsState.data, key = { "ap_${it.id}" }) { post ->
                                    LiteraryPostCard(
                                        post = post,
                                        isBookmarked = post.id in bookmarkedIds,
                                        isOwnPost = post.authorId == currentUserId,
                                        onOpenReader = { onOpenReader(post.id) },
                                        onOpenAuthor = {},
                                        onToggleBookmark = { onToggleBookmark(post) },
                                        onReport = { onReportPost(post) },
                                        authorPhotoUrl = author?.photoUrl,
                                        authorProfilePictureUrl = author?.profilePictureUrl,
                                        authorGooglePhotoUrl = author?.googlePhotoUrl,
                                        authorDefaultAvatarType = author?.defaultAvatarType,
                                        authorIsVerified = author?.isVerified == true,
                                        onVerifiedBadgeClick = onVerifiedBadgeClick
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBlockAuthorConfirm && author != null && resolvedAuthorId.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { showBlockAuthorConfirm = false },
            title = { Text("Block ${author.displayName}?") },
            text = {
                Text(
                    "${author.displayName} will be unable to send you private messages, follow you, or comment on your works, and their posts and comments will be hidden. They will not be notified."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockAuthorConfirm = false
                        onBlockAuthor(resolvedAuthorId, author.displayName)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Block Author")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBlockAuthorConfirm = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
    testTag: String? = null
) {
    val pillModifier = Modifier
        .defaultMinSize(minWidth = 72.dp, minHeight = 48.dp)
        .clip(RoundedCornerShape(12.dp))
        .let { base ->
            if (onClick != null) {
                base
                    .clickable(role = Role.Button, onClick = onClick)
                    .semantics { contentDescription = "View $label ($value)" }
            } else {
                base
            }
        }
        .let { base ->
            if (testTag != null) base.testTag(testTag) else base
        }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (onClick != null) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        modifier = pillModifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditProfileDialog(
    profile: AuthorProfile,
    externalError: String?,
    onClearExternalError: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String) -> Unit
) {
    var displayName by remember { mutableStateOf(profile.displayName) }
    var odiaName by remember { mutableStateOf(profile.odiaName) }
    var handle by remember { mutableStateOf(profile.handle) }
    var role by remember { mutableStateOf(profile.role) }
    var bio by remember { mutableStateOf(profile.bio) }
    var location by remember { mutableStateOf(profile.location) }

    val handleValidation = remember(handle) { UsernameValidator.validate(handle) }
    val localHandleError = (handleValidation as? UsernameValidationResult.Invalid)?.reason

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Literary Profile") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!externalError.isNullOrBlank()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = externalError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = {
                            displayName = it.take(60)
                            onClearExternalError()
                        },
                        label = { Text("Display Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = odiaName,
                        onValueChange = { odiaName = it.take(60) },
                        label = { Text("Odia Name (ଓଡ଼ିଆ ନାମ)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = handle,
                        onValueChange = {
                            handle = it.removePrefix("@").take(UsernameValidator.MAX_LENGTH)
                            onClearExternalError()
                        },
                        label = { Text("Unique Username (@handle) *") },
                        supportingText = {
                            Text(
                                text = localHandleError
                                    ?: "3–30 chars: English letters, numbers, underscores (_). Case-insensitive unique.",
                                color = if (localHandleError != null) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        },
                        isError = localHandleError != null,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_handle_input")
                    )
                }
                item {
                    Text("Literary Role", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LiteraryTaxonomy.roles.forEach { (en, or) ->
                            FilterChip(
                                selected = role == en,
                                onClick = { role = en },
                                label = { Text("$or • $en", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it.take(80) },
                        label = { Text("City / District") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it.take(300) },
                        label = { Text("Literary Bio") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(displayName, odiaName, handle, role, bio, location) },
                enabled = displayName.trim().length >= 2 && localHandleError == null,
                modifier = Modifier.testTag("edit_profile_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun LinkPasswordDialog(
    email: String?,
    onDismiss: () -> Unit,
    onSubmit: (password: String, confirm: String, onError: (String) -> Unit) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Add Email & Password Sign-In") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Set a password for ${email ?: "your account"} so you can sign in with either Google or Email & Password using the same author profile and UID.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it.take(128)
                        errorMsg = null
                    },
                    label = { Text("New Password *") },
                    supportingText = { Text("Minimum 8 characters with letters and numbers") },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_link_password_input")
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it.take(128)
                        errorMsg = null
                    },
                    label = { Text("Confirm Password *") },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_link_confirm_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val passErr = AuthFormValidator.validatePassword(password)
                    val confirmErr = AuthFormValidator.validateConfirmPassword(password, confirmPassword)
                    if (passErr != null) {
                        errorMsg = passErr
                        return@Button
                    }
                    if (confirmErr != null) {
                        errorMsg = confirmErr
                        return@Button
                    }
                    isSubmitting = true
                    onSubmit(password, confirmPassword) { err ->
                        isSubmitting = false
                        errorMsg = err
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier.testTag("account_link_submit_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text("Link Password")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompleteGoogleProfileDialog(
    profile: AuthorProfile,
    onCheckUsernameAvailability: suspend (String) -> Result<Boolean>,
    onConfirm: (displayName: String, username: String, role: String, location: String, bio: String, onError: (String) -> Unit) -> Unit
) {
    var displayName by remember(profile.authorId) { mutableStateOf(profile.displayName) }
    var username by remember(profile.authorId) { mutableStateOf(profile.handle) }
    var role by remember(profile.authorId) { mutableStateOf(profile.role.ifBlank { "Poet" }) }
    var location by remember(profile.authorId) { mutableStateOf(profile.location.ifBlank { "Odisha" }) }
    var bio by remember(profile.authorId) { mutableStateOf(profile.bio) }
    var availabilityMsg by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var submitError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(username) {
        submitError = null
        val local = UsernameValidator.validate(username)
        if (local is UsernameValidationResult.Invalid) {
            availabilityMsg = false to local.reason
            return@LaunchedEffect
        }
        val valid = local as UsernameValidationResult.Valid
        delay(280)
        onCheckUsernameAvailability(valid.username)
            .onSuccess { available ->
                availabilityMsg = if (available) {
                    true to "@${valid.username} is available"
                } else {
                    false to "Username '@${valid.username}' is already taken."
                }
            }
    }

    AlertDialog(
        onDismissRequest = {},
        title = { Text("Choose Your Unique Author Handle") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text(
                        text = "Welcome to Jagruti Patrika! Confirm your author display name and pick a unique @username for your profile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!submitError.isNullOrBlank()) {
                    item {
                        Text(
                            text = submitError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(60) },
                        label = { Text("Full Name *") },
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("complete_profile_name_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it.removePrefix("@").take(UsernameValidator.MAX_LENGTH) },
                        label = { Text("Unique Username *") },
                        supportingText = {
                            val pair = availabilityMsg
                            if (pair != null) {
                                Text(
                                    text = pair.second,
                                    color = if (pair.first) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                            } else {
                                Text("3–30 characters: English letters, numbers, underscores (_)")
                            }
                        },
                        isError = availabilityMsg?.first == false,
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("complete_profile_username_input")
                    )
                }
                item {
                    Text("Literary Role", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LiteraryTaxonomy.roles.forEach { (en, or) ->
                            FilterChip(
                                selected = role == en,
                                onClick = { if (!isSaving) role = en },
                                label = { Text("$or • $en", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it.take(80) },
                        label = { Text("City / District") },
                        singleLine = true,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isSaving = true
                    submitError = null
                    onConfirm(displayName, username, role, location, bio) { err ->
                        isSaving = false
                        submitError = err
                    }
                },
                enabled = !isSaving && displayName.trim().length >= 2 && availabilityMsg?.first != false,
                modifier = Modifier.testTag("complete_profile_submit_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text("Confirm & Continue")
            }
        }
    )
}

