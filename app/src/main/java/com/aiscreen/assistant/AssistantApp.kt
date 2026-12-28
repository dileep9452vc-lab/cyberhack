package com.aiscreen.assistant

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.aiscreen.assistant.data.AssistantDatabase
import com.aiscreen.assistant.data.SecureCredentialStore
import com.aiscreen.assistant.data.SettingsRepository

class AssistantApp : Application() {
    lateinit var database: AssistantDatabase
        private set
    lateinit var settings: SettingsRepository
        private set
    lateinit var credentialStore: SecureCredentialStore
        private set

    override fun onCreate() {
        super.onCreate()
        database = AssistantDatabase.create(this)
        settings = SettingsRepository(this)
        credentialStore = SecureCredentialStore(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CAPTURE_CHANNEL_ID,
                "Screen Assistant Capture",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Visible indicator shown while screen capture is active."
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        const val CAPTURE_CHANNEL_ID = "screen_assistant_capture"
    }
}