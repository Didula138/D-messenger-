package com.example.data.models

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "users",
    indices = [
        Index(value = ["username"]),
        Index(value = ["isOnline"])
    ]
)
data class User(
    @PrimaryKey val uid: String = "",
    val name: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val about: String = "Hey there! I am using Messenger.",
    val isOnline: Boolean = false,
    val lastSeen: Long = System.currentTimeMillis(),
    val username: String = "",
    val password: String = "",
    val accountType: String = "ORIGINAL_OWNER", // "ORIGINAL_OWNER", "SECONDARY_ACCOUNT", "REQUESTED_USERNAME"
    val ownerUid: String = "",
    val usernameRequestStatus: String = "APPROVED", // "APPROVED", "PENDING_APPROVAL", "REJECTED"
    val accountLabel: String = "Primary Account",
    val phoneNumber: String = ""
)

@Entity(
    tableName = "chats",
    indices = [
        Index(value = ["lastMessageTime"]),
        Index(value = ["contactId"])
    ]
)
data class Chat(
    @PrimaryKey val chatId: String = "",
    val contactId: String = "",
    val contactName: String = "",
    val contactPhotoUrl: String = "",
    val lastMessage: String = "",
    val lastMessageTime: Long = System.currentTimeMillis(),
    val unreadCount: Int = 0,
    val isGroup: Boolean = false,
    val groupMembersJson: String = "", // Comma-separated list of User UIDs in the group
    val typingUsers: String = "", // Comma-separated list of User UIDs currently typing
    val disappearingDurationHours: Long = 0L, // 0L = Disabled, 1L = 1 hour, 24L = 24 hours, 168L = 7 days, 2160L = 90 days
    val communityId: String = "",
    val isAnnouncementChannel: Boolean = false,
    val pinnedMessageId: String = "",
    val pinnedMessageText: String = "",
    val pinnedMessageSender: String = ""
)

@Entity(
    tableName = "messages",
    indices = [
        Index(value = ["chatId", "timestamp"]),
        Index(value = ["expiresAt"]),
        Index(value = ["senderId"])
    ]
)
data class Message(
    @PrimaryKey val messageId: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val status: MessageStatus = MessageStatus.SENT,
    val mediaUrl: String? = null,
    val expiresAt: Long = 0L, // 0L = No expiration. Otherwise, timestamp in millis when message expires.
    val reactions: Map<String, String> = emptyMap(), // Map of userId -> emoji symbol (e.g. "uid123" -> "❤️")
    val isEdited: Boolean = false,
    val editedAt: Long = 0L,
    val forwardedFrom: String = "",
    val mediaType: String = "text", // "text", "image", "video", "file", "audio", "poll"
    val fileName: String = "",
    val isStarred: Boolean = false,
    val pollQuestion: String = "",
    val pollOptionsJson: String = "", // JSON array string of option labels
    val pollAllowMultiple: Boolean = false,
    val pollVotes: Map<String, String> = emptyMap() // Map of voterUid -> comma-separated option indexes
)

@Entity(
    tableName = "starred_messages",
    indices = [
        Index(value = ["starredAt"]),
        Index(value = ["chatId"])
    ]
)
data class StarredMessageEntry(
    @PrimaryKey val messageId: String = "",
    val chatId: String = "",
    val chatName: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val mediaUrl: String? = null,
    val mediaType: String = "text",
    val fileName: String = "",
    val timestamp: Long = 0L,
    val starredAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "communities",
    indices = [
        Index(value = ["createdAt"])
    ]
)
data class Community(
    @PrimaryKey val communityId: String = "",
    val name: String = "",
    val description: String = "",
    val photoUrl: String = "",
    val creatorId: String = "",
    val adminUidsJson: String = "",
    val memberUidsJson: String = "",
    val announcementChatId: String = "",
    val linkedChatIdsJson: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

enum class MessageStatus {
    SENDING, SENT, DELIVERED, READ
}

@Entity(tableName = "statuses")
data class Status(
    @PrimaryKey val statusId: String = "",
    val userId: String = "",
    val userName: String = "",
    val userPhotoUrl: String = "",
    val text: String = "",
    val mediaUrl: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val backgroundColor: Int = 0xFF075E54.toInt() // Classic WhatsApp teal color
)

@Entity(
    tableName = "call_logs",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["contactId"])
    ]
)
data class CallLog(
    @PrimaryKey val callId: String = "",
    val contactId: String = "",
    val contactName: String = "",
    val contactPhotoUrl: String = "",
    val isVideo: Boolean = false,
    val isIncoming: Boolean = true,
    val isMissed: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class CallSignal(
    val callId: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerPhotoUrl: String = "",
    val receiverId: String = "",
    val receiverName: String = "",
    val receiverPhotoUrl: String = "",
    val isVideo: Boolean = false,
    val status: String = "ringing", // "ringing", "connected", "declined", "ended", "no_answer"
    val timestamp: Long = System.currentTimeMillis()
)

enum class UpdateStage {
    IDLE,
    CHECKING,
    UPDATE_AVAILABLE,
    DOWNLOADING,
    VERIFYING_INTEGRITY,
    PRESERVING_DATA,
    READY_TO_INSTALL,
    INSTALLING,
    INSTALLED_SUCCESSFULLY
}

data class AppUpdateInfo(
    val versionName: String = "1.2.0",
    val versionCode: Int = 2,
    val releaseNotes: String = "⚡ Real-time cloud sync engine optimization\n🛡️ Zero-Data-Loss background migration for Room DB & local contacts\n🎨 UI performance enhancements & liquid animations\n📞 HD crystal clear audio/video calls",
    val isMandatory: Boolean = false,
    val downloadSize: String = "18.4 MB",
    val downloadUrl: String = "https://update.aistudio.app/releases/v1.2.0.apk",
    val publishedDate: String = "July 27, 2026",
    val minRequiredVersion: String = "1.0.0"
)

data class AppUpdateState(
    val currentVersion: String = "1.0.0",
    val currentBuildNumber: Int = 1,
    val updateInfo: AppUpdateInfo? = null,
    val isUpdateAvailable: Boolean = false,
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val stage: UpdateStage = UpdateStage.IDLE,
    val statusMessage: String = "",
    val lastCheckedTimestamp: Long = System.currentTimeMillis(),
    val autoCheckEnabled: Boolean = true,
    val dataPreservationVerified: Boolean = true,
    val showDismissedBanner: Boolean = false,
    val showUpdateDialog: Boolean = false,
    val lastUpdatedVersion: String = ""
)
