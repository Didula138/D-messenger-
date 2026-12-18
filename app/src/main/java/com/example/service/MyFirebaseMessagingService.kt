package com.example.service

import android.content.Context
import android.util.Log
import com.example.data.util.FcmNotificationHelper
import com.example.data.util.FirestoreErrorHandler
import com.example.data.util.FirestoreProvider
import com.example.data.util.OperationType
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Custom Firebase Messaging Service handling incoming FCM push notification payloads
 * and registration token refreshes when new chat messages arrive.
 */
class MyFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "New FCM Token generated: $token")

        // Save token to SharedPreferences
        val prefs = getSharedPreferences("messenger_fcm_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("fcm_token", token).apply()

        // Sync token to Firestore if user is signed in
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        val db = FirestoreProvider.getInstance(applicationContext)
        if (!uid.isNullOrEmpty() && db != null) {
            val path = "users/$uid"
            try {
                db.collection("users")
                    .document(uid)
                    .update("fcmToken", token.take(512))
                    .addOnFailureListener { e ->
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
                    }
            } catch (e: Exception) {
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d(TAG, "FCM Push Message received from: ${remoteMessage.from}")

        var title = remoteMessage.notification?.title ?: ""
        var body = remoteMessage.notification?.body ?: ""
        val chatId = remoteMessage.data["chatId"] ?: ""
        val senderName = remoteMessage.data["senderName"] ?: title
        val text = remoteMessage.data["text"] ?: body

        if (title.isEmpty()) {
            title = senderName.ifEmpty { "New Message" }
        }
        if (body.isEmpty()) {
            body = text.ifEmpty { "You received a new message" }
        }

        Log.d(TAG, "Displaying FCM push notification: $title - $body (chatId: $chatId)")

        FcmNotificationHelper.showChatMessageNotification(
            context = applicationContext,
            senderName = title,
            messageText = body,
            chatId = chatId
        )
    }

    companion object {
        private const val TAG = "MyFCMService"
    }
}
