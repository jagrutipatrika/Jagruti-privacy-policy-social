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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AuthorProfile
import com.example.data.model.LiteraryPost
import com.example.data.model.LiteraryTaxonomy
import com.example.data.model.UserSafetyState
import com.example.ui.components.AuthorDirectoryCard
import com.example.ui.components.EmptyLiteraryState
import com.example.ui.components.LiteraryPostCard
import com.example.ui.components.NotificationBellButton
import com.example.ui.theme.OdiaDisplayFontFamily
import com.example.ui.theme.OdiaFontFamily
import com.example.ui.viewmodel.UiState

@Composable
fun DiscoverScreen(
    query: String,
    authorsState: UiState<List<AuthorProfile>>,
    authorsById: Map<String, AuthorProfile>,
    postsState: UiState<List<LiteraryPost>>,
    publishedPostCountsByAuthor: Map<String, Int>,
    followingIds: Set<String>,
    bookmarkedIds: Set<String>,
    currentUserId: String,
    onQueryChange: (String) -> Unit,
    onOpenAuthor: (String) -> Unit,
    onToggleFollow: (AuthorProfile) -> Unit,
    onMessageAuthor: (AuthorProfile) -> Unit,
    onOpenReader: (String) -> Unit,
    onToggleBookmark: (LiteraryPost) -> Unit,
    onReportPost: (LiteraryPost) -> Unit,
    modifier: Modifier = Modifier,
    unreadNotificationsCount: Int = 0,
    onOpenNotifications: () -> Unit = {},
    onVerifiedBadgeClick: () -> Unit = {},
    safetyState: UserSafetyState? = null,
    unreadSafetyCount: Int = 0,
    moderatedWorksCount: Int = 0,
    onOpenSafetyCenter: () -> Unit = {}
) {
    var selectedGenre by remember { mutableStateOf<String?>(null) }

    val cleanQuery = query.trim().lowercase()

    val matchingAuthors = remember(authorsState, cleanQuery) {
        when (authorsState) {
            is UiState.Success -> authorsState.data.filter { author ->
                cleanQuery.isBlank() ||
                    author.displayName.lowercase().contains(cleanQuery) ||
                    author.odiaName.lowercase().contains(cleanQuery) ||
                    author.handle.lowercase().contains(cleanQuery) ||
                    author.role.lowercase().contains(cleanQuery) ||
                    author.location.lowercase().contains(cleanQuery)
            }
            else -> emptyList()
        }
    }

    val matchingPosts = remember(postsState, cleanQuery, selectedGenre) {
        when (postsState) {
            is UiState.Success -> postsState.data.filter { post ->
                val matchesGenre = selectedGenre == null || post.category.equals(selectedGenre, ignoreCase = true)
                val matchesQuery = cleanQuery.isBlank() ||
                    post.title.lowercase().contains(cleanQuery) ||
                    post.body.lowercase().contains(cleanQuery) ||
                    post.authorName.lowercase().contains(cleanQuery) ||
                    post.tags.any { it.lowercase().contains(cleanQuery) }
                matchesGenre && matchesQuery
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ଅନ୍ୱେଷଣ • Discover",
                                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = OdiaDisplayFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Explore Odia poets, storytellers, educators, and literary genres.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        NotificationBellButton(
                            unreadCount = unreadNotificationsCount,
                            onClick = onOpenNotifications,
                            testTag = "discover_notification_bell_button"
                        )
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        placeholder = {
                            Text(
                                "Search writers, poems, stories, or #tags...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                        },
                        trailingIcon = {
                            if (query.isNotBlank()) {
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("discover_search_input")
                    )
                }
            }

            if (safetyState?.hasAnyRestrictionOrWarning() == true || unreadSafetyCount > 0 || moderatedWorksCount > 0) {
                item(key = "discover_safety_banner") {
                    AccountModerationBanner(
                        safetyState = safetyState,
                        unreadSafetyCount = unreadSafetyCount,
                        moderatedWorksCount = moderatedWorksCount,
                        onOpenSafetyCenter = onOpenSafetyCenter
                    )
                }
            }

            // Genre Spotlight
            item(key = "genres") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Literary Genres",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedGenre == null,
                                onClick = { selectedGenre = null },
                                label = { Text("All Genres") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                        items(LiteraryTaxonomy.categories) { (en, or) ->
                            val selected = selectedGenre == en
                            FilterChip(
                                selected = selected,
                                onClick = { selectedGenre = if (selected) null else en },
                                label = {
                                    Text(
                                        text = "$or • $en",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = OdiaFontFamily)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }
            }

            // Writers Directory Section
            item(key = "writers_title") {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "ଲେଖକ ସମାଜ • Writers Community",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = OdiaFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${matchingAuthors.size} members",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            when (authorsState) {
                is UiState.Loading -> {
                    item(key = "authors_loading") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxWidth().padding(24.dp)
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "authors_error") {
                        Text(
                            text = authorsState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                is UiState.Success -> {
                    if (matchingAuthors.isEmpty()) {
                        item(key = "authors_empty") {
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No writers matched \"$query\".",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(matchingAuthors, key = { "author_${it.id}" }) { author ->
                            val authorId = author.authorId.ifBlank { author.id }
                            AuthorDirectoryCard(
                                author = author,
                                isCurrentUser = authorId == currentUserId,
                                isFollowing = authorId in followingIds,
                                worksCount = publishedPostCountsByAuthor[authorId] ?: 0,
                                onOpenAuthor = { onOpenAuthor(authorId) },
                                onToggleFollow = { onToggleFollow(author) },
                                onMessageAuthor = { onMessageAuthor(author) },
                                onVerifiedBadgeClick = onVerifiedBadgeClick
                            )
                        }
                    }
                }
            }

            // Matching Publications
            item(key = "works_title") {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (selectedGenre != null) "Works in $selectedGenre" else "ସାହିତ୍ୟ କୃତି • Publications",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = OdiaFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (postsState is UiState.Success) {
                if (matchingPosts.isEmpty()) {
                    item(key = "works_empty") {
                        EmptyLiteraryState(
                            title = "No matching literary works",
                            subtitle = "Try another keyword, clear your genre filter, or explore the Writers Community above."
                        )
                    }
                } else {
                    items(matchingPosts, key = { "discover_post_${it.id}" }) { post ->
                        val postAuthor = authorsById[post.authorId]
                        LiteraryPostCard(
                            post = post,
                            isBookmarked = post.id in bookmarkedIds,
                            isOwnPost = post.authorId == currentUserId,
                            onOpenReader = { onOpenReader(post.id) },
                            onOpenAuthor = { onOpenAuthor(post.authorId) },
                            onToggleBookmark = { onToggleBookmark(post) },
                            onReport = { onReportPost(post) },
                            authorPhotoUrl = postAuthor?.photoUrl,
                            authorProfilePictureUrl = postAuthor?.profilePictureUrl,
                            authorGooglePhotoUrl = postAuthor?.googlePhotoUrl,
                            authorDefaultAvatarType = postAuthor?.defaultAvatarType,
                            authorIsVerified = postAuthor?.isVerified == true,
                            onVerifiedBadgeClick = onVerifiedBadgeClick
                        )
                    }
                }
            }
        }
    }
}
