package com.example.ui.components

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.AuthorProfile
import com.example.data.model.DefaultAvatarType
import com.example.data.model.LiteraryPost
import com.example.data.model.PostType
import com.example.data.model.ProfilePictureResolver
import com.example.ui.theme.OdiaFontFamily
import com.example.ui.theme.selectLiteraryFontFamily
import com.example.util.ImageCodec

@Composable
fun AuthorAvatar(
    name: String,
    photoUrl: String? = null,
    size: Dp = 42.dp,
    modifier: Modifier = Modifier,
    profilePictureUrl: String? = null,
    googlePhotoUrl: String? = null,
    defaultAvatarType: String? = null
) {
    val initials = remember(name) {
        name.trim().split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "JP" }
    }
    val resolved = remember(profilePictureUrl, googlePhotoUrl, photoUrl, defaultAvatarType) {
        ProfilePictureResolver.resolve(
            profilePictureUrl = profilePictureUrl,
            googlePhotoUrl = googlePhotoUrl,
            legacyPhotoUrl = photoUrl,
            defaultAvatarType = defaultAvatarType
        )
    }

    val avatarModifier = modifier
        .size(size)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.primaryContainer)
        .border(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f), CircleShape)

    val normalizedUrl = resolved.imageUrl.orEmpty()
    if (normalizedUrl.isNotBlank()) {
        val context = LocalContext.current
        androidx.compose.runtime.key(normalizedUrl, resolved.defaultAvatar) {
            val request = remember(context, normalizedUrl) {
                ImageRequest.Builder(context)
                    .data(normalizedUrl)
                    .memoryCacheKey(normalizedUrl)
                    .diskCacheKey(normalizedUrl)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .crossfade(true)
                    .build()
            }
            SubcomposeAsyncImage(
                model = request,
                contentDescription = "$name profile picture",
                contentScale = ContentScale.Crop,
                loading = {
                    DefaultAvatarArtwork(
                        name = name,
                        initials = initials,
                        defaultAvatar = resolved.defaultAvatar,
                        size = size
                    )
                },
                error = {
                    DefaultAvatarArtwork(
                        name = name,
                        initials = initials,
                        defaultAvatar = resolved.defaultAvatar,
                        size = size
                    )
                },
                modifier = avatarModifier
            )
        }
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = avatarModifier
        ) {
            DefaultAvatarArtwork(
                name = name,
                initials = initials,
                defaultAvatar = resolved.defaultAvatar,
                size = size
            )
        }
    }
}

@Composable
fun AuthorAvatar(
    author: AuthorProfile?,
    nameFallback: String = "Writer",
    size: Dp = 42.dp,
    modifier: Modifier = Modifier
) {
    AuthorAvatar(
        name = author?.displayName?.ifBlank { nameFallback } ?: nameFallback,
        photoUrl = author?.photoUrl,
        size = size,
        modifier = modifier,
        profilePictureUrl = author?.profilePictureUrl,
        googlePhotoUrl = author?.googlePhotoUrl,
        defaultAvatarType = author?.defaultAvatarType
    )
}

@Composable
fun DefaultAvatarArtwork(
    name: String,
    initials: String,
    defaultAvatar: DefaultAvatarType,
    size: Dp = 42.dp
) {
    when (defaultAvatar) {
        DefaultAvatarType.MALE -> Image(
            painter = painterResource(id = R.drawable.avatar_default_male),
            contentDescription = "$name built-in male avatar",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        DefaultAvatarType.FEMALE -> Image(
            painter = painterResource(id = R.drawable.avatar_default_female),
            contentDescription = "$name built-in female avatar",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        DefaultAvatarType.NONE -> Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = "$name monogram avatar" }
        ) {
            val fontSizeSp = (size.value * 0.34f).coerceIn(11f, 24f).sp
            Text(
                text = initials,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSizeSp
                ),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

val VerifiedBadgeBlue = Color(0xFF1D9BF0)

@Composable
fun VerifiedAuthorBadge(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
    testTag: String? = null
) {
    val badgeModifier = modifier
        .clip(CircleShape)
        .clickable(role = Role.Button, onClick = onClick)
        .semantics { contentDescription = "Verified Author – Jagruti Patrika" }
        .padding(2.dp)
        .let { base -> if (testTag != null) base.testTag(testTag) else base }

    Box(
        contentAlignment = Alignment.Center,
        modifier = badgeModifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(VerifiedBadgeBlue)
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * 0.68f)
            )
        }
    }
}

@Composable
fun AuthorNameWithBadge(
    name: String,
    isVerified: Boolean,
    onBadgeClick: () -> Unit,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    maxLines: Int = 1,
    badgeSize: Dp = 16.dp,
    badgeTestTag: String? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        Text(
            text = name,
            style = style,
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (isVerified) {
            Spacer(Modifier.width(3.dp))
            VerifiedAuthorBadge(
                onClick = onBadgeClick,
                size = badgeSize,
                testTag = badgeTestTag
            )
        }
    }
}

fun postTypeIcon(type: PostType): ImageVector = when (type) {
    PostType.POETRY -> Icons.Default.FormatQuote
    PostType.STORY -> Icons.AutoMirrored.Filled.MenuBook
    PostType.ARTICLE -> Icons.AutoMirrored.Filled.Article
    PostType.PHOTO -> Icons.Default.PhotoLibrary
    PostType.TEXT -> Icons.Default.EditNote
}

@Composable
fun PostTypeBadge(
    postType: PostType,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = postTypeIcon(postType),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "${postType.labelOr} • ${postType.labelEn}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = OdiaFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
fun DecodedStaticImage(
    base64: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(base64) { ImageCodec.decodeBase64ToImageBitmap(base64) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiteraryPostCard(
    post: LiteraryPost,
    isBookmarked: Boolean,
    isOwnPost: Boolean,
    onOpenReader: () -> Unit,
    onOpenAuthor: () -> Unit,
    onToggleBookmark: () -> Unit,
    onReport: () -> Unit,
    modifier: Modifier = Modifier,
    authorPhotoUrl: String? = null,
    authorProfilePictureUrl: String? = null,
    authorGooglePhotoUrl: String? = null,
    authorDefaultAvatarType: String? = null,
    authorIsVerified: Boolean = false,
    onVerifiedBadgeClick: () -> Unit = {}
) {
    val postType = post.typeEnum
    val titleFont = remember(post.title, post.language) {
        selectLiteraryFontFamily(post.title, post.language, isProse = true)
    }
    val bodyFont = remember(post.body, post.language) {
        selectLiteraryFontFamily(post.body, post.language, isProse = true)
    }
    val goldAccent = MaterialTheme.colorScheme.secondary

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenReader)
            .testTag("post_card_${post.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Author Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenAuthor)
                        .padding(vertical = 2.dp)
                ) {
                    AuthorAvatar(
                        name = post.authorName,
                        photoUrl = authorPhotoUrl,
                        profilePictureUrl = authorProfilePictureUrl,
                        googlePhotoUrl = authorGooglePhotoUrl,
                        defaultAvatarType = authorDefaultAvatarType
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        AuthorNameWithBadge(
                            name = post.authorName,
                            isVerified = authorIsVerified,
                            onBadgeClick = onVerifiedBadgeClick,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = selectLiteraryFontFamily(post.authorName, isProse = false),
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            badgeSize = 15.dp
                        )
                        Text(
                            text = "${post.authorRole} • ${post.readingMinutes} min read",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                PostTypeBadge(postType = postType)
            }

            Spacer(Modifier.height(12.dp))

            // Title (if present)
            if (post.title.isNotBlank()) {
                Text(
                    text = post.title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = titleFont,
                        fontSize = 19.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
            }

            // Static Photo Preview (for PHOTO posts or posts with attached image)
            if (!post.imageBase64.isNullOrBlank()) {
                DecodedStaticImage(
                    base64 = post.imageBase64,
                    contentDescription = post.title.ifBlank { "Literary photo post by ${post.authorName}" },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 230.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
                Spacer(Modifier.height(10.dp))
            }

            // Literary Body Excerpt preserving Odia line breaks & stanzas
            val excerptModifier = if (postType == PostType.POETRY) {
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawLine(
                            color = goldAccent.copy(alpha = 0.7f),
                            start = Offset(0f, 4f),
                            end = Offset(0f, size.height - 4f),
                            strokeWidth = 6f
                        )
                    }
                    .padding(start = 12.dp)
            } else {
                Modifier.fillMaxWidth()
            }

            Text(
                text = post.body,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = bodyFont,
                    fontSize = 15.5.sp,
                    lineHeight = 27.sp
                ),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                maxLines = if (postType == PostType.POETRY) 6 else 4,
                overflow = TextOverflow.Ellipsis,
                modifier = excerptModifier
            )

            if (post.tags.isNotEmpty() || post.language.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${post.language} • ${post.category}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    post.tags.take(3).forEach { tag ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(6.dp))

            // Footer Action Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.FavoriteBorder,
                            contentDescription = "Appreciations",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "${post.appreciationCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.ChatBubbleOutline,
                            contentDescription = "Discussions",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "${post.commentCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Read full →",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (isBookmarked) "Remove bookmark" else "Save to reading list",
                            tint = if (isBookmarked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!isOwnPost) {
                        IconButton(
                            onClick = onReport,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Flag,
                                contentDescription = "Report content or copyright issue",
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

@Composable
fun AuthorDirectoryCard(
    author: AuthorProfile,
    isCurrentUser: Boolean,
    isFollowing: Boolean,
    onOpenAuthor: () -> Unit,
    onToggleFollow: () -> Unit,
    modifier: Modifier = Modifier,
    worksCount: Int = author.postsCount.toInt(),
    onMessageAuthor: (() -> Unit)? = null,
    onVerifiedBadgeClick: () -> Unit = {}
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenAuthor)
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
                size = 48.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                AuthorNameWithBadge(
                    name = if (author.odiaName.isNotBlank()) {
                        "${author.displayName} (${author.odiaName})"
                    } else author.displayName,
                    isVerified = author.isVerified,
                    onBadgeClick = onVerifiedBadgeClick,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = OdiaFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    badgeSize = 15.dp
                )
                Text(
                    text = "@${author.handle} • ${author.role}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (author.bio.isNotBlank()) {
                    Text(
                        text = author.bio,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Text(
                    text = "$worksCount works • ${author.followerCount} followers • ${author.location}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (!isCurrentUser) {
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (onMessageAuthor != null) {
                        IconButton(
                            onClick = onMessageAuthor,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("message_author_${author.authorId.ifBlank { author.id }}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MailOutline,
                                contentDescription = "Message ${author.displayName}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (isFollowing) {
                        OutlinedButton(
                            onClick = onToggleFollow,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Text("Following", style = MaterialTheme.typography.labelMedium)
                        }
                    } else {
                        Button(
                            onClick = onToggleFollow,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Text("Follow", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyLiteraryState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(28.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_literary_empty),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(160.dp)
                .clip(MaterialTheme.shapes.large)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = OdiaFontFamily),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}
