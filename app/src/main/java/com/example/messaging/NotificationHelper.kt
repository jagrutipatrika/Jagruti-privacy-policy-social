package com.example.messaging

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NotificationHelper {
    const val CHANNEL_ID = "jagruti_admin_announcements"
    const val TOPIC_ADMIN_ANNOUNCEMENTS = "jagruti_admin_announcements"
    const val EXTRA_NOTIFICATION_POST_ID = "jagruti_extra_post_id"
    const val EXTRA_NOTIFICATION_ID = "jagruti_extra_notification_id"
    const val DEFAULT_HEADER_TITLE = "ଜାଗୃତି ପତ୍ରିକା – ନୂତନ ସୂଚନା"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val appCtx = context.applicationContext
            val manager = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing != null) return

            val channel = NotificationChannel(
                CHANNEL_ID,
                appCtx.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = appCtx.getString(R.string.notification_channel_description)
                enableLights(true)
                enableVibration(true)
                setShowBadge(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context.applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun formatPublishedDateTime(millis: Long): String {
        val safeMillis = if (millis > 0L) millis else System.currentTimeMillis()
        val formatter = SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault())
        return formatter.format(Date(safeMillis))
    }

    fun buildPostTapPendingIntent(
        context: Context,
        postId: String,
        notificationId: String
    ): PendingIntent {
        val appCtx = context.applicationContext
        val intent = Intent(appCtx, MainActivity::class.java).apply {
            action = "com.example.action.OPEN_ADMIN_POST"
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_POST_ID, postId)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val requestCode = (postId.ifBlank { notificationId }).hashCode()
        return PendingIntent.getActivity(
            appCtx,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    @SuppressLint("MissingPermission")
    fun showAdminPostNotification(
        context: Context,
        postId: String,
        notificationId: String,
        headerTitle: String,
        postTitle: String,
        previewText: String,
        announcementType: String,
        publishedAtMillis: Long
    ) {
        val appCtx = context.applicationContext
        if (!hasNotificationPermission(appCtx)) return
        createNotificationChannel(appCtx)

        val resolvedHeader = headerTitle.ifBlank { DEFAULT_HEADER_TITLE }
        val resolvedPostTitle = postTitle.ifBlank { "New Announcement from Jagruti Patrika" }
        val resolvedPreview = previewText.ifBlank {
            "A new announcement has been published by Jagruti Patrika Admin. Tap to read more."
        }
        val formattedTime = formatPublishedDateTime(publishedAtMillis)
        val expandedText = buildString {
            append(resolvedPostTitle)
            append("\n")
            append(resolvedPreview)
            append("\n\nPublished: ")
            append(formattedTime)
        }

        val pendingIntent = buildPostTapPendingIntent(appCtx, postId, notificationId)

        val builder = NotificationCompat.Builder(appCtx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_patrika)
            .setColor(ContextCompat.getColor(appCtx, R.color.jagruti_green))
            .setContentTitle(resolvedHeader)
            .setContentText("$resolvedPostTitle — $resolvedPreview")
            .setSubText("Jagruti Patrika • ${announcementType.ifBlank { "Announcement" }}")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(resolvedHeader)
                    .bigText(expandedText)
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setWhen(if (publishedAtMillis > 0L) publishedAtMillis else System.currentTimeMillis())
            .setShowWhen(true)
            .setContentIntent(pendingIntent)

        val systemNotificationId = ("jagruti_admin_" + notificationId.ifBlank { postId }).hashCode()
        runCatching {
            NotificationManagerCompat.from(appCtx).notify(systemNotificationId, builder.build())
        }
    }

    fun extractNotificationTarget(intent: Intent?): Pair<String?, String?> {
        if (intent == null) return null to null
        val postId = intent.getStringExtra(EXTRA_NOTIFICATION_POST_ID)
            ?: intent.getStringExtra("postId")
        val notificationId = intent.getStringExtra(EXTRA_NOTIFICATION_ID)
            ?: intent.getStringExtra("notificationId")
            ?: postId
        return postId?.takeIf { it.isNotBlank() } to notificationId?.takeIf { it.isNotBlank() }
    }

    fun clearNotificationIntentExtras(intent: Intent?) {
        intent?.removeExtra(EXTRA_NOTIFICATION_POST_ID)
        intent?.removeExtra(EXTRA_NOTIFICATION_ID)
        intent?.removeExtra("postId")
        intent?.removeExtra("notificationId")
    }
}
