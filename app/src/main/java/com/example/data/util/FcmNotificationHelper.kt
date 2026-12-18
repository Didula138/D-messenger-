package com.example.data.util

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.MainActivity

/**
 * Helper class for creating notification channels and displaying push notifications
 * for incoming chat messages when the app is in foreground, background, or closed state.
 */
object FcmNotificationHelper {
    private const val TAG = "FcmNotificationHelper"
    const val CHANNEL_ID = NotificationChannelManager.CHAT_MESSAGES_CHANNEL_ID

    /**
     * Creates all Android Notification Channels required for FCM notifications.
     */
    fun createNotificationChannel(context: Context) {
        val channelManager = NotificationChannelManager(context)
        channelManager.createAllNotificationChannels()
    }

    /**
     * Displays a system push notification for a new incoming message using NotificationChannelManager.
     */
    fun showChatMessageNotification(
        context: Context,
        senderName: String,
        messageText: String,
        chatId: String? = null,
        notificationId: Int = (System.currentTimeMillis() % 100000).toInt()
    ) {
        try {
            val channelManager = NotificationChannelManager(context)

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                if (!chatId.isNullOrEmpty()) {
                    putExtra("chatId", chatId)
                }
            }

            val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }

            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                pendingIntentFlags
            )

            val title = if (senderName.isNotEmpty()) senderName else "New Chat Message"
            val text = if (messageText.isNotEmpty()) messageText else "You received a new message"

            val notificationBuilder = channelManager.buildStyledNotification(
                channelId = NotificationChannelManager.CHAT_MESSAGES_CHANNEL_ID,
                title = title,
                body = text,
                pendingIntent = pendingIntent
            )

            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            notificationManager?.notify(notificationId, notificationBuilder.build())
            Log.d(TAG, "Posted push notification [$notificationId] from $senderName: $text")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to display FCM chat message notification", e)
        }
    }
}
