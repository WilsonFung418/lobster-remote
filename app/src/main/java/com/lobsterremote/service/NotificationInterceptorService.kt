package com.lobsterremote.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.os.Build

class NotificationInterceptorService : NotificationListenerService() {

    companion object {
        private var instance: NotificationInterceptorService? = null
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn?.let {
            val extras = it.notification.extras
            val title = extras.getCharSequence("android.title")?.toString() ?: ""
            val text = extras.getCharSequence("android.text")?.toString() ?: ""

            // Forward to OpenClaw via RemoteService if needed
            // This can be used to notify OpenClaw of incoming notifications
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // Handle notification removal
    }

    fun getActiveNotificationsList(): List<StatusBarNotification> {
        return activeNotifications?.toList() ?: emptyList()
    }

    fun replyToNotification(packageName: String, key: String, text: String): Boolean {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val snoozeManager = getSystemService(android.app.NotificationManager::class.java)
                // Direct reply is complex - would need to use SendExclusive app
            }
            return false
        } catch (e: Exception) {
            return false
        }
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }
}