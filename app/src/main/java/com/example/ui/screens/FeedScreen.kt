package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AuthorProfile
import com.example.data.model.LiteraryPost
import com.example.data.model.UserSafetyState
import com.example.ui.components.EmptyLiteraryState
import com.example.ui.components.LiteraryPostCard
import com.example.ui.components.NotificationBellButton
import com.example.ui.theme.OdiaDisplayFontFamily
import com.example.ui.theme.OdiaFontFamily
import com.example.ui.viewmodel.FeedFilter
import com.example.ui.viewmodel.UiState

@Composable
fun FeedScreen(
    postsState: UiState<List<LiteraryPost>>,
    authorsById: Map<String, AuthorProfile>,
    selectedFilter: FeedFilter,
    selectedLanguage: String,
    bookmarkedIds: Set<String>,
    currentUserId: String,
    onSelectFilter: (FeedFilter) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onOpenReader: (String) -> Unit,
    onOpenAuthor: (String) -> Unit,
    onToggleBookmark: (LiteraryPost) -> Unit,
    onReportPost: (LiteraryPost) -> Unit,
    onNavigateToWrite: () -> Unit,
    modifier: Modifier = Modifier,
    unreadNotificationsCount: Int = 0,
    onOpenNotifications: () -> Unit = {},
    onVerifiedBadgeClick: () -> Unit = {},
    safetyState: UserSafetyState? = null,
    unreadSafetyCount: Int = 0,
    moderatedWorksCount: Int = 0,
    onOpenSafetyCenter: () -> Unit = {}
) {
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
                .testTag("literary_feed_list")
        ) {
            // Editorial Masthead & Banner
            item(key = "masthead") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ଜାଗୃତି ପତ୍ରିକା",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = OdiaDisplayFontFamily,
                                    fontSize = 26.sp,
                                    lineHeight = 36.sp
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "JAGRUTI PATRIKA • LITERARY JOURNAL",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "ଓଡ଼ିଆ ସାହିତ୍ୟ",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = OdiaFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            NotificationBellButton(
                                unreadCount = unreadNotificationsCount,
                                onClick = onOpenNotifications,
                                testTag = "feed_notification_bell_button"
                            )
                        }
                    }

                    Card(
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box {
                            Image(
                                painter = painterResource(id = R.drawable.img_poetry_banner),
                                contentDescription = "Odisha coastal sunrise literary banner",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(126.dp)
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.52f),
                                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                    Text(
                                        text = "Connect. Write. Read. Inspire.",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Share original Odia & English poetry, short stories, essays & reflections.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (safetyState?.hasAnyRestrictionOrWarning() == true || unreadSafetyCount > 0 || moderatedWorksCount > 0) {
                item(key = "feed_safety_banner") {
                    AccountModerationBanner(
                        safetyState = safetyState,
                        unreadSafetyCount = unreadSafetyCount,
                        moderatedWorksCount = moderatedWorksCount,
                        onOpenSafetyCenter = onOpenSafetyCenter
                    )
                }
            }

            // Format Filter Chips
            item(key = "filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(FeedFilter.entries) { filter ->
                            val selected = filter == selectedFilter
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectFilter(filter) },
                                label = {
                                    Text(
                                        text = filter.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = OdiaFontFamily
                                        )
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Script:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        listOf("All", "Odia", "Bilingual", "English").forEach { lang ->
                            val selected = selectedLanguage == lang
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectLanguage(lang) },
                                label = {
                                    Text(
                                        text = if (lang == "Odia") "ଓଡ଼ିଆ" else lang,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = OdiaFontFamily)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier.height(32.dp)
                            )
                        }
                    }
                }
            }

            when (postsState) {
                is UiState.Loading -> {
                    item(key = "loading") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "error") {
                        EmptyLiteraryState(
                            title = "Unable to load literary feed",
                            subtitle = postsState.message
                        )
                    }
                }
                is UiState.Success -> {
                    if (postsState.data.isEmpty()) {
                        item(key = "empty") {
                            EmptyLiteraryState(
                                title = "ସାହିତ୍ୟର ପ୍ରଥମ ପୃଷ୍ଠା ଲେଖନ୍ତୁ",
                                subtitle = "No publications match this filter yet. Be the first writer to share a poem, story, or reflection!",
                                actionLabel = "Write a Literary Piece",
                                onAction = onNavigateToWrite
                            )
                        }
                    } else {
                        items(postsState.data, key = { it.id }) { post ->
                            val authorProfile = authorsById[post.authorId]
                            LiteraryPostCard(
                                post = post,
                                isBookmarked = post.id in bookmarkedIds,
                                isOwnPost = post.authorId == currentUserId,
                                onOpenReader = { onOpenReader(post.id) },
                                onOpenAuthor = { onOpenAuthor(post.authorId) },
                                onToggleBookmark = { onToggleBookmark(post) },
                                onReport = { onReportPost(post) },
                                authorPhotoUrl = authorProfile?.photoUrl,
                                authorProfilePictureUrl = authorProfile?.profilePictureUrl,
                                authorGooglePhotoUrl = authorProfile?.googlePhotoUrl,
                                authorDefaultAvatarType = authorProfile?.defaultAvatarType,
                                authorIsVerified = authorProfile?.isVerified == true,
                                onVerifiedBadgeClick = onVerifiedBadgeClick
                            )
                        }
                    }
                }
            }
        }
    }
}
