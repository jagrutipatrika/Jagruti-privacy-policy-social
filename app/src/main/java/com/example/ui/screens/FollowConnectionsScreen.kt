package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AuthorProfile
import com.example.data.model.FollowConnectionItem
import com.example.ui.components.AuthorAvatar
import com.example.ui.components.AuthorNameWithBadge
import com.example.ui.components.EmptyLiteraryState
import com.example.ui.theme.OdiaDisplayFontFamily
import com.example.ui.theme.OdiaFontFamily
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowConnectionsScreen(
    authorId: String,
    authorProfile: AuthorProfile?,
    initialTab: Int,
    followersState: UiState<List<FollowConnectionItem>>,
    followingState: UiState<List<FollowConnectionItem>>,
    myFollowingIds: Set<String>,
    currentUserId: String,
    onBack: () -> Unit,
    onOpenAuthor: (String) -> Unit,
    onToggleFollow: (AuthorProfile) -> Unit,
    onVerifiedBadgeClick: () -> Unit = {}
) {
    var selectedTab by rememberSaveable(authorId, initialTab) {
        mutableIntStateOf(initialTab.coerceIn(0, 1))
    }

    val followersCountText = when (followersState) {
        is UiState.Success -> "${followersState.data.size}"
        is UiState.Loading -> "–"
        is UiState.Error -> "0"
    }
    val followingCountText = when (followingState) {
        is UiState.Success -> "${followingState.data.size}"
        is UiState.Loading -> "–"
        is UiState.Error -> "0"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        AuthorNameWithBadge(
                            name = authorProfile?.displayName?.ifBlank { "Literary Connections" }
                                ?: "Literary Connections",
                            isVerified = authorProfile?.isVerified == true,
                            onBadgeClick = onVerifiedBadgeClick,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = OdiaDisplayFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            badgeSize = 15.dp
                        )
                        Text(
                            text = if (selectedTab == 0) "Followers" else "Following",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("connections_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Text(
                                text = "Followers ($followersCountText)",
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("tab_followers_list")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text(
                                text = "Following ($followingCountText)",
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag("tab_following_list")
                    )
                }

                val activeState = if (selectedTab == 0) followersState else followingState
                when (activeState) {
                    is UiState.Loading -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp)
                                .testTag("connections_loading")
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp)
                                .testTag("connections_error")
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = activeState.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                    is UiState.Success -> {
                        val itemsList = activeState.data
                        if (itemsList.isEmpty()) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp)
                                    .testTag("connections_empty_state")
                            ) {
                                EmptyLiteraryState(
                                    title = if (selectedTab == 0) {
                                        "No followers yet"
                                    } else {
                                        "Not following anyone yet"
                                    },
                                    subtitle = if (selectedTab == 0) {
                                        "Readers and writers who follow this profile will appear here."
                                    } else {
                                        "Authors followed by this profile will appear here."
                                    }
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("connections_author_list")
                            ) {
                                items(itemsList, key = { "${selectedTab}_${it.authorId}" }) { item ->
                                    val targetProfile = item.profile ?: AuthorProfile(
                                        id = item.authorId,
                                        authorId = item.authorId,
                                        displayName = item.displayName,
                                        odiaName = item.odiaName,
                                        handle = item.handle,
                                        role = item.role,
                                        photoUrl = item.photoUrl,
                                        profilePictureUrl = item.profilePictureUrl,
                                        googlePhotoUrl = item.googlePhotoUrl,
                                        defaultAvatarType = item.defaultAvatarType
                                    )
                                    val isSelf = item.authorId == currentUserId
                                    val isFollowingItem = item.authorId in myFollowingIds
                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                        ),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenAuthor(item.authorId) }
                                            .testTag("connection_author_row_${item.authorId}")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(14.dp)
                                        ) {
                                            AuthorAvatar(
                                                name = item.displayName,
                                                photoUrl = item.profile?.photoUrl?.ifBlank { item.photoUrl } ?: item.photoUrl,
                                                profilePictureUrl = item.profile?.profilePictureUrl?.ifBlank { item.profilePictureUrl } ?: item.profilePictureUrl,
                                                googlePhotoUrl = item.profile?.googlePhotoUrl?.ifBlank { item.googlePhotoUrl } ?: item.googlePhotoUrl,
                                                defaultAvatarType = item.profile?.defaultAvatarType?.ifBlank { item.defaultAvatarType } ?: item.defaultAvatarType,
                                                size = 48.dp
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                AuthorNameWithBadge(
                                                    name = item.displayName,
                                                    isVerified = item.isVerified || item.profile?.isVerified == true,
                                                    onBadgeClick = onVerifiedBadgeClick,
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontFamily = OdiaFontFamily,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    badgeSize = 15.dp,
                                                    badgeTestTag = "connection_verified_badge_${item.authorId}"
                                                )
                                                if (item.odiaName.isNotBlank()) {
                                                    Text(
                                                        text = item.odiaName,
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            fontFamily = OdiaFontFamily
                                                        ),
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                val usernameLine = buildString {
                                                    if (item.handle.isNotBlank()) {
                                                        append("@${item.handle}")
                                                    } else {
                                                        append("@writer")
                                                    }
                                                    if (item.role.isNotBlank()) {
                                                        append(" • ${item.role}")
                                                    }
                                                }
                                                Text(
                                                    text = usernameLine,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (!isSelf) {
                                                Spacer(Modifier.width(8.dp))
                                                if (isFollowingItem) {
                                                    OutlinedButton(
                                                        onClick = { onToggleFollow(targetProfile) },
                                                        shape = RoundedCornerShape(10.dp),
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                        modifier = Modifier
                                                            .defaultMinSize(minHeight = 48.dp)
                                                            .testTag("connection_follow_button_${item.authorId}")
                                                    ) {
                                                        Text("Following", style = MaterialTheme.typography.labelMedium)
                                                    }
                                                } else {
                                                    Button(
                                                        onClick = { onToggleFollow(targetProfile) },
                                                        shape = RoundedCornerShape(10.dp),
                                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                                        modifier = Modifier
                                                            .defaultMinSize(minHeight = 48.dp)
                                                            .testTag("connection_follow_button_${item.authorId}")
                                                    ) {
                                                        Text("Follow", style = MaterialTheme.typography.labelMedium)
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
    }
}
