package com.lobsterremote

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class LobsterRemoteApp : Application() {

    companion object {
        const val CHANNEL_ID = "lobster_remote_service"
        const val CHANNEL_NAME = "Lobster Remote"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Lobster Remote control service running"
                setShowBadge(false)
            }

            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }
}