package com.example.messaging

import android.content.Context
import android.os.Build
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import java.util.UUID

object PushTokenManager {
    private const val TAG = "JagrutiPushTokenMgr"
    private const val PREFS_NAME = "jagruti_push_prefs"
    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_PUSH_ENABLED_PREFIX = "push_enabled_"

    fun getOrCreateDeviceId(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_DEVICE_ID, null)?.trim()
        if (!existing.isNullOrBlank() && existing.matches(Regex("^[a-zA-Z0-9_-]{8,64}$"))) {
            return existing
        }
        val generated = "dev_" + UUID.randomUUID().toString().replace("-", "").take(24)
        prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
        return generated
    }

    fun setPushEnabledLocally(context: Context, uid: String, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_PUSH_ENABLED_PREFIX + uid, enabled).apply()
    }

    fun isPushEnabledLocally(context: Context, uid: String?): Boolean {
        if (uid.isNullOrBlank()) return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_PUSH_ENABLED_PREFIX + uid, true)
    }

    fun deviceLabel(): String {
        val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        val raw = when {
            manufacturer.isNotBlank() && model.startsWith(manufacturer, ignoreCase = true) -> model
            manufacturer.isNotBlank() && model.isNotBlank() -> "$manufacturer $model"
            model.isNotBlank() -> model
            else -> "Android Device"
        }
        return raw.take(80)
    }

    suspend fun fetchCurrentFcmToken(): String? {
        return try {
            FirebaseMessaging.getInstance().token.await()?.trim()?.takeIf { it.length >= 10 }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to fetch FCM registration token cleanly", e)
            null
        }
    }

    suspend fun syncTopicSubscription(enabled: Boolean) {
        try {
            val messaging = FirebaseMessaging.getInstance()
            if (enabled) {
                messaging.subscribeToTopic(NotificationHelper.TOPIC_ADMIN_ANNOUNCEMENTS).await()
            } else {
                messaging.unsubscribeFromTopic(NotificationHelper.TOPIC_ADMIN_ANNOUNCEMENTS).await()
            }
        } catch (e: Exception) {
            Log.w(TAG, "FCM topic subscription update failed (enabled=$enabled)", e)
        }
    }
}
