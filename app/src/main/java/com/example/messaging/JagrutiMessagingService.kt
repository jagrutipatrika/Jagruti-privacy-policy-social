package com.example.messaging

import android.util.Log
import com.example.data.repository.LiteraryRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class JagrutiMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val cleanToken = token.trim()
        if (cleanToken.length < 10) return

        val uid = Firebase.auth.currentUser?.uid ?: return
        val deviceId = PushTokenManager.getOrCreateDeviceId(applicationContext)
        val pushEnabled = PushTokenManager.isPushEnabledLocally(applicationContext, uid)
        val deviceLabel = PushTokenManager.deviceLabel()

        serviceScope.launch {
            runCatching {
                val repo = LiteraryRepository(applicationContext)
                repo.upsertDeviceToken(
                    deviceId = deviceId,
                    fcmToken = cleanToken,
                    deviceLabel = deviceLabel,
                    pushEnabled = pushEnabled
                )
                PushTokenManager.syncTopicSubscription(pushEnabled)
            }.onFailure { err ->
                Log.w(TAG, "Failed saving refreshed FCM token", err)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val currentUid = Firebase.auth.currentUser?.uid ?: return
        if (!PushTokenManager.isPushEnabledLocally(applicationContext, currentUid)) {
            return
        }

        val data = message.data
        val postId = data["postId"]?.trim().orEmpty()
        val notificationId = data["notificationId"]?.trim().orEmpty().ifBlank { postId }
        if (postId.isBlank()) return

        val headerTitle = data["headerTitle"]?.takeIf { it.isNotBlank() }
            ?: message.notification?.title
            ?: NotificationHelper.DEFAULT_HEADER_TITLE
        val postTitle = data["postTitle"]?.takeIf { it.isNotBlank() }
            ?: message.notification?.title
            ?: "Official Notice"
        val previewText = data["previewText"]?.takeIf { it.isNotBlank() }
            ?: message.notification?.body
            ?: "A new announcement has been published by Jagruti Patrika Admin."
        val announcementType = data["announcementType"]?.takeIf { it.isNotBlank() } ?: "Announcement"
        val publishedAtMillis = data["publishedAtMillis"]?.toLongOrNull() ?: message.sentTime

        NotificationHelper.showAdminPostNotification(
            context = applicationContext,
            postId = postId,
            notificationId = notificationId,
            headerTitle = headerTitle,
            postTitle = postTitle,
            previewText = previewText,
            announcementType = announcementType,
            publishedAtMillis = publishedAtMillis
        )
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "JagrutiFCMService"
    }
}
