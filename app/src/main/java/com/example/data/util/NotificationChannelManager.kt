package com.example.data.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat

/**
 * Data class representing user-customizable preferences for FCM push notification behavior & styling.
 */
data class NotificationSettings(
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val lightsEnabled: Boolean = true,
    val showPreviews: Boolean = true,
    val headsUpAlertsEnabled: Boolean = true,
    val ledColorHex: String = "#00A884" // Emerald Green accent
)

/**
 * Notification Channel Management class to create, configure, and customize
 * the visual style and behavior of incoming FCM push notification alerts when
 * the app is in foreground, background, or closed states.
 */
class NotificationChannelManager(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        createAllNotificationChannels()
    }

    /**
     * Initializes all app notification channels with configured sound, vibration, and visual styles.
     */
    fun createAllNotificationChannels() {
        createChatMessagesChannel()
        createGroupChatsChannel()
        createAppUpdatesChannel()
        createCallsChannel()
    }

    /**
     * Creates or updates the primary 1-on-1 Chat Messages Channel.
     */
    fun createChatMessagesChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && notificationManager != null) {
            val settings = getNotificationSettings()
            val importance = if (settings.headsUpAlertsEnabled) {
                NotificationManager.IMPORTANCE_HIGH
            } else {
                NotificationManager.IMPORTANCE_DEFAULT
            }

            val channel = NotificationChannel(
                CHAT_MESSAGES_CHANNEL_ID,
                "💬 Direct Chat Messages",
                importance
            ).apply {
                description = "Incoming 1-on-1 direct chat message alerts and popup banners"
                enableLights(settings.lightsEnabled)
                lightColor = parseColorSafely(settings.ledColorHex, Color.GREEN)
                enableVibration(settings.vibrationEnabled)
                if (settings.vibrationEnabled) {
                    vibrationPattern = longArrayOf(0, 250, 100, 250)
                }
                setShowBadge(true)
                lockscreenVisibility = if (settings.showPreviews) {
                    Notification.VISIBILITY_PUBLIC
                } else {
                    Notification.VISIBILITY_PRIVATE
                }

                if (settings.soundEnabled) {
                    val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    val audioAttributes = AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_INSTANT)
                        .build()
                    setSound(defaultSoundUri, audioAttributes)
                } else {
                    setSound(null, null)
                }
            }

            notificationManager.createNotificationChannel(channel)
            Log.d(TAG, "Created/Updated Notification Channel: $CHAT_MESSAGES_CHANNEL_ID")
        }
    }

    /**
     * Creates or updates the Group Chat Messages Channel.
     */
    fun createGroupChatsChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && notificationManager != null) {
            val settings = getNotificationSettings()
            val channel = NotificationChannel(
                GROUP_CHATS_CHANNEL_ID,
                "👥 Group Chat Messages",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming group message alerts and team discussions"
                enableLights(settings.lightsEnabled)
                lightColor = Color.BLUE
                enableVibration(settings.vibrationEnabled)
                if (settings.vibrationEnabled) {
                    vibrationPattern = longArrayOf(0, 150, 80, 150, 80, 200)
                }
                setShowBadge(true)
            }
            notificationManager.createNotificationChannel(channel)
            Log.d(TAG, "Created/Updated Notification Channel: $GROUP_CHATS_CHANNEL_ID")
        }
    }

    /**
     * Creates the App Updates & System Announcements Channel.
     */
    fun createAppUpdatesChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && notificationManager != null) {
            val channel = NotificationChannel(
                APP_UPDATES_CHANNEL_ID,
                "🚀 App Updates & Announcements",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Subtle notifications for new app versions and releases"
                enableLights(true)
                lightColor = Color.CYAN
                setShowBadge(true)
            }
            notificationManager.createNotificationChannel(channel)
            Log.d(TAG, "Created/Updated Notification Channel: $APP_UPDATES_CHANNEL_ID")
        }
    }

    /**
     * Creates the Voice & Video Calls Notification Channel.
     */
    fun createCallsChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && notificationManager != null) {
            val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .build()

            val channel = NotificationChannel(
                CALLS_CHANNEL_ID,
                "📞 Incoming Audio & Video Calls",
                NotificationManager.IMPORTANCE_MAX
            ).apply {
                description = "Full-screen alert banners for incoming calls"
                enableLights(true)
                lightColor = Color.GREEN
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 1000, 500, 1000)
                setSound(ringtoneUri, audioAttributes)
                setShowBadge(true)
            }
            notificationManager.createNotificationChannel(channel)
            Log.d(TAG, "Created/Updated Notification Channel: $CALLS_CHANNEL_ID")
        }
    }

    /**
     * Retrieves user-customized notification preferences from SharedPreferences.
     */
    fun getNotificationSettings(): NotificationSettings {
        return NotificationSettings(
            soundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true),
            vibrationEnabled = prefs.getBoolean(KEY_VIBRATION_ENABLED, true),
            lightsEnabled = prefs.getBoolean(KEY_LIGHTS_ENABLED, true),
            showPreviews = prefs.getBoolean(KEY_SHOW_PREVIEWS, true),
            headsUpAlertsEnabled = prefs.getBoolean(KEY_HEADS_UP_ALERTS, true),
            ledColorHex = prefs.getString(KEY_LED_COLOR, "#00A884") ?: "#00A884"
        )
    }

    /**
     * Saves updated notification settings and re-initializes notification channels.
     */
    fun saveNotificationSettings(settings: NotificationSettings) {
        prefs.edit().apply {
            putBoolean(KEY_SOUND_ENABLED, settings.soundEnabled)
            putBoolean(KEY_VIBRATION_ENABLED, settings.vibrationEnabled)
            putBoolean(KEY_LIGHTS_ENABLED, settings.lightsEnabled)
            putBoolean(KEY_SHOW_PREVIEWS, settings.showPreviews)
            putBoolean(KEY_HEADS_UP_ALERTS, settings.headsUpAlertsEnabled)
            putString(KEY_LED_COLOR, settings.ledColorHex)
            apply()
        }
        createAllNotificationChannels()
        Log.d(TAG, "Saved new NotificationSettings and refreshed channels: $settings")
    }

    /**
     * Creates a fully styled NotificationCompat.Builder customized with channel settings,
     * message preview privacy, sounds, and vibration behaviors.
     */
    fun buildStyledNotification(
        channelId: String = CHAT_MESSAGES_CHANNEL_ID,
        title: String,
        body: String,
        pendingIntent: PendingIntent? = null,
        smallIconRes: Int = android.R.drawable.stat_notify_chat
    ): NotificationCompat.Builder {

        val settings = getNotificationSettings()

        val displayTitle = if (title.isNotEmpty()) "💬 $title" else "💬 New Message"
        val displayBody = if (settings.showPreviews) {
            if (body.isNotEmpty()) body else "You received a new message"
        } else {
            "New message received"
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(smallIconRes)
            .setContentTitle(displayTitle)
            .setContentText(displayBody)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)

        if (pendingIntent != null) {
            builder.setContentIntent(pendingIntent)
        }

        // Apply Priority & Visibility
        if (settings.headsUpAlertsEnabled) {
            builder.setPriority(NotificationCompat.PRIORITY_HIGH)
        } else {
            builder.setPriority(NotificationCompat.PRIORITY_DEFAULT)
        }

        builder.setVisibility(
            if (settings.showPreviews) NotificationCompat.VISIBILITY_PUBLIC
            else NotificationCompat.VISIBILITY_PRIVATE
        )

        // Apply Custom Sound
        if (settings.soundEnabled) {
            val defaultSoundUri: Uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            builder.setSound(defaultSoundUri)
        } else {
            builder.setSound(null)
        }

        // Apply Custom Vibration Pattern
        if (settings.vibrationEnabled) {
            builder.setVibrate(longArrayOf(0, 250, 100, 250))
        } else {
            builder.setVibrate(longArrayOf(0))
        }

        // Apply Custom LED Lights
        if (settings.lightsEnabled) {
            val color = parseColorSafely(settings.ledColorHex, Color.GREEN)
            builder.setLights(color, 500, 1000)
        }

        return builder
    }

    private fun parseColorSafely(hex: String, fallback: Int): Int {
        return try {
            Color.parseColor(hex)
        } catch (e: Exception) {
            fallback
        }
    }

    companion object {
        private const val TAG = "NotificationChannelMgr"
        private const val PREFS_NAME = "messenger_notification_settings"

        const val CHAT_MESSAGES_CHANNEL_ID = "chat_messages_channel"
        const val GROUP_CHATS_CHANNEL_ID = "group_chats_channel"
        const val APP_UPDATES_CHANNEL_ID = "app_updates_channel"
        const val CALLS_CHANNEL_ID = "calls_channel"

        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_VIBRATION_ENABLED = "vibration_enabled"
        private const val KEY_LIGHTS_ENABLED = "lights_enabled"
        private const val KEY_SHOW_PREVIEWS = "show_previews"
        private const val KEY_HEADS_UP_ALERTS = "heads_up_alerts"
        private const val KEY_LED_COLOR = "led_color"
    }
}
