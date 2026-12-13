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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LiteraryLanguage
import com.example.data.model.LiteraryTaxonomy
import com.example.data.model.PostType
import com.example.data.model.UserSafetyState
import com.example.ui.components.postTypeIcon
import com.example.ui.theme.OdiaDisplayFontFamily
import com.example.ui.theme.OdiaFontFamily
import com.example.ui.theme.selectLiteraryFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComposeScreen(
    isBusy: Boolean,
    isAdminUser: Boolean = false,
    onShowMessage: (String) -> Unit,
    onPublish: (
        postType: String,
        category: String,
        language: String,
        title: String,
        body: String,
        tagsRaw: String,
        notifyAllAuthors: Boolean
    ) -> Unit,
    modifier: Modifier = Modifier,
    safetyState: UserSafetyState? = null,
    unreadSafetyCount: Int = 0,
    onOpenSafetyCenter: () -> Unit = {}
) {
    var selectedType by rememberSaveable { mutableStateOf(PostType.POETRY) }
    var selectedLanguage by rememberSaveable { mutableStateOf(LiteraryLanguage.ODIA) }
    var selectedCategory by rememberSaveable { mutableStateOf(LiteraryTaxonomy.creatableCategories.first().first) }
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var tagsRaw by rememberSaveable { mutableStateOf("") }
    var notifyAllAuthors by rememberSaveable { mutableStateOf(false) }
    var showConfirmBroadcast by remember { mutableStateOf(false) }

    val wordCount = remember(body) {
        body.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val estMinutes = remember(wordCount) { maxOf(1, (wordCount + 149) / 150) }

    val requiresTitle = selectedType.code in PostType.titleRequiredCodes

    fun attemptPublish(broadcast: Boolean) {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (requiresTitle && cleanTitle.isBlank()) {
            onShowMessage("Please provide a title for your poetry, story, or article.")
            return
        }
        if (cleanBody.isBlank()) {
            onShowMessage("Please write your literary text before publishing.")
            return
        }
        onPublish(
            selectedType.code,
            selectedCategory,
            selectedLanguage.code,
            title,
            body,
            tagsRaw,
            broadcast
        )
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("compose_lazy_column")
        ) {
            item(key = "compose_header") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "ସୃଷ୍ଟି • Literary Studio",
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = OdiaDisplayFontFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Compose original Odia & English poetry, short stories, articles, and literary reflections.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (safetyState?.hasAnyRestrictionOrWarning() == true || unreadSafetyCount > 0) {
                item(key = "compose_safety_banner") {
                    AccountModerationBanner(
                        safetyState = safetyState,
                        unreadSafetyCount = unreadSafetyCount,
                        moderatedWorksCount = 0,
                        onOpenSafetyCenter = onOpenSafetyCenter
                    )
                }
            }

            // Format Selector (Text-Only Literary Formats)
            item(key = "format_selector") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "1. Literary Format",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PostType.creatableTypes.forEach { type ->
                            val selected = type == selectedType
                            FilterChip(
                                selected = selected,
                                onClick = { selectedType = type },
                                leadingIcon = {
                                    Icon(
                                        imageVector = postTypeIcon(type),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "${type.labelOr} • ${type.labelEn}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = OdiaFontFamily)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("format_chip_${type.code.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Language & Category Selector
            item(key = "lang_cat_selector") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "2. Script & Language",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiteraryLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = selectedLanguage == lang,
                                onClick = { selectedLanguage = lang },
                                label = {
                                    Text(
                                        text = lang.label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = OdiaFontFamily)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                        }
                    }

                    Text(
                        text = "3. Genre / Category",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LiteraryTaxonomy.creatableCategories.forEach { (en, or) ->
                            FilterChip(
                                selected = selectedCategory == en,
                                onClick = { selectedCategory = en },
                                label = {
                                    Text(
                                        text = "$or • $en",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = OdiaFontFamily)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Manuscript Editor (Text-Only Literary Content)
            item(key = "editor") {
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
                        modifier = Modifier.padding(16.dp)
                    ) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it.take(160) },
                            label = {
                                Text(
                                    if (requiresTitle) {
                                        "Title (ଶୀର୍ଷକ) *"
                                    } else {
                                        "Title (Optional)"
                                    }
                                )
                            },
                            textStyle = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = selectLiteraryFontFamily(title, selectedLanguage.code),
                                lineHeight = 28.sp
                            ),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("compose_title_input")
                        )

                        OutlinedTextField(
                            value = body,
                            onValueChange = { body = it.take(20000) },
                            label = {
                                Text(
                                    when (selectedType) {
                                        PostType.POETRY -> "Write your poem (stanzas & line breaks preserved) *"
                                        PostType.STORY -> "Write your story *"
                                        PostType.ARTICLE -> "Write your article or essay *"
                                        PostType.TEXT -> "Share your literary thought or quote *"
                                        PostType.PHOTO -> "Write your literary text *"
                                    }
                                )
                            },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = selectLiteraryFontFamily(body, selectedLanguage.code),
                                fontSize = 16.sp,
                                lineHeight = 28.sp
                            ),
                            minLines = if (selectedType == PostType.STORY || selectedType == PostType.ARTICLE) 8 else 5,
                            maxLines = 18,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("compose_body_input")
                        )

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "$wordCount words • ~$estMinutes min read",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${body.length}/20000",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedTextField(
                            value = tagsRaw,
                            onValueChange = { tagsRaw = it.take(120) },
                            label = { Text("Tags (comma-separated, max 5)") },
                            placeholder = { Text("odia, poetry, cuttack, heritage") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("compose_tags_input")
                        )
                    }
                }
            }

            // Charter & Publish CTA
            item(key = "publish_footer") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Original literature charter: Text-only literary submissions — credit original authors, preserve Odia spelling, and publish original writing (no images, videos, or GIFs).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    if (isAdminUser) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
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
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Notify all registered authors",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            text = "Send official Admin post notification on publish",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = notifyAllAuthors,
                                    onCheckedChange = { notifyAllAuthors = it },
                                    modifier = Modifier.testTag("compose_admin_notify_switch")
                                )
                            }
                        }
                    }

                    val isPublishingBlocked = safetyState?.isPublishingBlocked() == true
                    if (isPublishingBlocked) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("compose_publishing_blocked_notice")
                        ) {
                            Text(
                                text = "Publishing is currently restricted on your account. Review your Account Safety status to view details or submit an appeal.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (isAdminUser && notifyAllAuthors) {
                                if (requiresTitle && title.isBlank()) {
                                    onShowMessage("Please provide a title for your poetry, story, or article.")
                                } else if (body.isBlank()) {
                                    onShowMessage("Please write your literary text before publishing.")
                                } else {
                                    showConfirmBroadcast = true
                                }
                            } else {
                                attemptPublish(broadcast = false)
                            }
                        },
                        enabled = !isBusy && !isPublishingBlocked,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("publish_work_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Publishing...")
                        } else {
                            Icon(
                                imageVector = Icons.Default.Publish,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isAdminUser && notifyAllAuthors) {
                                    "Publish & Notify All Authors"
                                } else {
                                    "Publish to Jagruti Patrika"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showConfirmBroadcast) {
        AlertDialog(
            onDismissRequest = { showConfirmBroadcast = false },
            title = { Text("Notify All Registered Authors?") },
            text = {
                Text("Publish this work and send a notification to all registered Jagruti Patrika authors?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmBroadcast = false
                        attemptPublish(broadcast = true)
                    }
                ) {
                    Text("Publish & Notify")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmBroadcast = false }) { Text("Cancel") }
            }
        )
    }
}
