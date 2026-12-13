package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AnnouncementCategory
import com.example.data.model.AuthorProfile
import com.example.data.model.NotificationFeedItem
import com.example.data.model.NotificationPreferences
import com.example.data.model.UserDeviceToken
import com.example.ui.components.AuthorAvatar
import com.example.ui.components.EmptyLiteraryState
import com.example.ui.theme.OdiaDisplayFontFamily
import com.example.ui.theme.OdiaFontFamily
import com.example.ui.viewmodel.UiState
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<NotificationFeedItem>>,
    unreadCount: Int,
    pushEnabled: Boolean,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNotificationPost: (NotificationFeedItem) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    modifier: Modifier = Modifier,
    authorsById: Map<String, AuthorProfile> = emptyMap(),
    unreadSafetyCount: Int = 0,
    totalSafetyNotificationsCount: Int = 0,
    onOpenSafetyCenter: () -> Unit = {}
) {
    var filterMode by rememberSaveable { mutableStateOf("all") }

    val allItems = (notificationsState as? UiState.Success)?.data ?: emptyList()
    val visibleItems = remember(allItems, filterMode) {
        if (filterMode == "unread") allItems.filter { !it.isRead } else allItems
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "ସୂଚନା କେନ୍ଦ୍ର • Notifications",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = OdiaDisplayFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = if (unreadCount > 0) "$unreadCount unread announcement(s)" else "All caught up",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("notifications_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (unreadCount > 0) {
                        TextButton(
                            onClick = onMarkAllRead,
                            modifier = Modifier.testTag("mark_all_notifications_read_button")
                        ) {
                            Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mark all read", maxLines = 1)
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("notification_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Notification Settings")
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .testTag("notifications_list")
            ) {
                if (totalSafetyNotificationsCount > 0 || unreadSafetyCount > 0) {
                    item(key = "safety_notices_card") {
                        Card(
                            onClick = onOpenSafetyCenter,
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = if (unreadSafetyCount > 0) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                }
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (unreadSafetyCount > 0) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("notifications_safety_center_card")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = null,
                                    tint = if (unreadSafetyCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Account Safety & Moderation Notices",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (unreadSafetyCount > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (unreadSafetyCount > 0) {
                                            "$unreadSafetyCount unread moderation notice(s) • Tap to review or appeal"
                                        } else {
                                            "$totalSafetyNotificationsCount confidential notice(s) on your account"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (unreadSafetyCount > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Open Safety Center",
                                    tint = if (unreadSafetyCount > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                if (!pushEnabled) {
                    item(key = "push_paused_banner") {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Device push alerts are paused",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "You still receive every Admin announcement here in real time.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                                TextButton(onClick = onOpenSettings) {
                                    Text("Settings")
                                }
                            }
                        }
                    }
                }

                item(key = "filter_chips") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = filterMode == "all",
                            onClick = { filterMode = "all" },
                            label = { Text("All (${allItems.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("notifications_filter_all")
                        )
                        FilterChip(
                            selected = filterMode == "unread",
                            onClick = { filterMode = "unread" },
                            label = { Text("Unread ($unreadCount)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("notifications_filter_unread")
                        )
                    }
                }

                when (notificationsState) {
                    is UiState.Loading -> {
                        item(key = "notif_loading") {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxWidth().padding(36.dp)
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is UiState.Error -> {
                        item(key = "notif_error") {
                            EmptyLiteraryState(
                                title = "Unable to load notifications",
                                subtitle = notificationsState.message
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (visibleItems.isEmpty()) {
                            item(key = "notif_empty") {
                                EmptyLiteraryState(
                                    title = if (filterMode == "unread") "No unread notifications" else "No announcements yet",
                                    subtitle = if (filterMode == "unread") {
                                        "You have read all notifications from Jagruti Patrika."
                                    } else {
                                        "Official announcements, literary competitions, open mics, and magazine updates from Jagruti Patrika Admin will appear here."
                                    }
                                )
                            }
                        } else {
                            items(visibleItems, key = { "notif_${it.id}" }) { item ->
                                NotificationCard(
                                    item = item,
                                    author = authorsById[item.notification.authorId],
                                    onOpen = { onOpenNotificationPost(item) },
                                    onMarkRead = { onMarkNotificationRead(item.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(
    item: NotificationFeedItem,
    author: AuthorProfile? = null,
    onOpen: () -> Unit,
    onMarkRead: () -> Unit
) {
    val notif = item.notification
    val category = AnnouncementCategory.fromCode(notif.announcementType)
    val timestampLabel = remember(notif.publishedAt) {
        formatNotificationTimestamp(notif.publishedAt)
    }

    Card(
        onClick = onOpen,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (!item.isRead) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            }
        ),
        border = BorderStroke(
            width = if (!item.isRead) 1.2.dp else 1.dp,
            color = if (!item.isRead) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("notification_card_${item.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (!item.isRead) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.Campaign,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = notif.headerTitle.ifBlank { "ଜାଗୃତି ପତ୍ରିକା – ନୂତନ ସୂଚନା" },
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = OdiaFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "${category.labelOr} • ${notif.announcementType}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = OdiaFontFamily),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = notif.postTitle,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = OdiaDisplayFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = notif.previewText,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = OdiaFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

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
                    val senderDisplayName = author?.displayName?.ifBlank { null }
                        ?: notif.authorName.ifBlank { "Jagruti Patrika Admin" }
                    AuthorAvatar(
                        name = senderDisplayName,
                        photoUrl = author?.photoUrl,
                        profilePictureUrl = author?.profilePictureUrl,
                        googlePhotoUrl = author?.googlePhotoUrl,
                        defaultAvatarType = author?.defaultAvatarType,
                        size = 34.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "By $senderDisplayName",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (timestampLabel.isNotBlank()) {
                            Text(
                                text = timestampLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!item.isRead) {
                        TextButton(
                            onClick = onMarkRead,
                            modifier = Modifier.testTag("mark_read_button_${item.id}")
                        ) {
                            Text("Mark read", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Read announcement",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsScreen(
    preferences: NotificationPreferences,
    userDevices: List<UserDeviceToken>,
    currentDeviceId: String,
    hasOsPermission: Boolean,
    onRequestOsPermission: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onTogglePushNotifications: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Notification Settings",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = OdiaDisplayFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("notification_settings_back_button")) {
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
            ) {
                item(key = "push_toggle_card") {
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (preferences.pushEnabled) {
                                            Icons.Default.NotificationsActive
                                        } else {
                                            Icons.Default.NotificationsOff
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column {
                                        Text(
                                            text = "Push Notifications",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = if (preferences.pushEnabled) {
                                                "Receiving alerts for new Admin announcements & magazine notices"
                                            } else {
                                                "Push alerts paused on your devices"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = preferences.pushEnabled,
                                    onCheckedChange = onTogglePushNotifications,
                                    modifier = Modifier.testTag("push_notifications_switch")
                                )
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Important: Disabling push notifications stops device pop-up alerts only. All official Jagruti Patrika announcements continue appearing in your In-App Notification Centre.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }

                item(key = "os_permission_card") {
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (hasOsPermission) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = if (hasOsPermission) {
                                        "Device Notification Permission Granted"
                                    } else {
                                        "Device Notification Permission Needed"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            Text(
                                text = if (hasOsPermission) {
                                    "Android is permitted to display alerts for Jagruti Patrika."
                                } else {
                                    "Grant notification permission so alerts for events, competitions, and new magazine releases reach your notification shade."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!hasOsPermission) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onRequestOsPermission,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("grant_notification_permission_button")
                                    ) {
                                        Text("Allow Notifications")
                                    }
                                    OutlinedButton(
                                        onClick = onOpenSystemSettings,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("App Settings")
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onOpenSystemSettings,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Android Channel Preferences")
                                }
                            }
                        }
                    }
                }

                item(key = "registered_devices_card") {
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Devices, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "Registered Push Devices (${userDevices.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            if (userDevices.isEmpty()) {
                                Text(
                                    text = "This device token will appear here automatically as soon as Firebase Cloud Messaging completes registration.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                userDevices.forEach { dev ->
                                    val isCurrent = dev.deviceId == currentDeviceId
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = dev.deviceLabel.ifBlank { "Android Device" },
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                            )
                                            Text(
                                                text = if (dev.pushEnabled) "Push active" else "Push paused",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isCurrent) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "This Device",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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

private fun formatNotificationTimestamp(ts: Timestamp?): String {
    ts ?: return ""
    return runCatching {
        SimpleDateFormat("dd MMM yyyy • h:mm a", Locale.getDefault()).format(ts.toDate())
    }.getOrDefault("")
}
