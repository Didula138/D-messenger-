package com.example.data.repository

import com.example.data.models.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface ChatRepository {
    val isFirebaseSyncMode: Boolean
    val currentUserId: String?
    val currentUserFlow: Flow<User?>
    val allOtherUsersFlow: Flow<List<User>>
    val chatsFlow: Flow<List<Chat>>
    val statusesFlow: Flow<List<Status>>
    val callLogsFlow: Flow<List<CallLog>>
    val starredMessagesFlow: Flow<List<StarredMessageEntry>>
    val communitiesFlow: Flow<List<Community>>
    val activeCallSignalFlow: StateFlow<CallSignal?>
    val incomingCallSignalFlow: StateFlow<CallSignal?>
    val appUpdateStateFlow: StateFlow<AppUpdateState>
    val chatThemeFlow: StateFlow<String>
    val bubbleAccentFlow: StateFlow<String>
    val customWallpaperUriFlow: StateFlow<String>
    val blockedUserIdsFlow: StateFlow<Set<String>>
    val mutedChatIdsFlow: StateFlow<Set<String>>
    val pinnedChatIdsFlow: StateFlow<Set<String>>
    val hasMoreChatsFlow: StateFlow<Boolean>
    val isLoadingOlderMessagesFlow: StateFlow<Boolean>

    fun getHasMoreMessagesFlow(chatId: String): Flow<Boolean>
    fun getMessagesFlow(chatId: String): Flow<List<Message>>
    fun getContactUserFlow(uid: String): Flow<User?>
    suspend fun loadMoreChats()
    suspend fun loadOlderMessages(chatId: String)
    fun detachActiveChatListeners()
    
    suspend fun authenticateUser(uid: String, name: String, email: String, photoUrl: String, username: String = "")
    suspend fun getUserByUsername(username: String): User?
    suspend fun searchAllAccountsByUsername(username: String): List<User>
    suspend fun createSecondaryAccount(parentUser: User, accountName: String, accountLabel: String): User
    suspend fun requestUsernamePermission(requestedUsername: String, requesterName: String): User
    suspend fun approveUsernameRequest(requestedUserUid: String)
    suspend fun updateCurrentUserProfile(name: String, about: String, photoUrl: String, username: String, phoneNumber: String = "")
    suspend fun updatePassword(newPassword: String): Boolean
    suspend fun startChatWithUser(contact: User): String
    suspend fun createGroupChat(groupName: String, groupPhotoUrl: String, memberIds: List<String>): String
    suspend fun addMembersToGroup(chatId: String, memberIds: List<String>)
    suspend fun sendMessage(
        chatId: String,
        text: String,
        mediaUrl: String? = null,
        mediaType: String = "text",
        fileName: String = "",
        forwardedFrom: String = ""
    )
    suspend fun editMessage(chatId: String, messageId: String, newText: String)
    suspend fun forwardMessage(message: Message, targetChatIds: List<String>)
    suspend fun toggleStarMessage(chatId: String, message: Message): Boolean
    suspend fun searchMessagesInChat(chatId: String, query: String): List<Message>
    suspend fun createCommunity(
        name: String,
        description: String,
        memberIds: List<String>,
        linkedGroupIds: List<String> = emptyList()
    ): String
    suspend fun addGroupToCommunity(communityId: String, groupName: String, memberIds: List<String>): String
    suspend fun leaveCommunity(communityId: String)
    suspend fun addReactionToMessage(chatId: String, messageId: String, emoji: String)
    suspend fun deleteMessage(chatId: String, messageId: String)
    suspend fun markChatMessagesAsRead(chatId: String)
    suspend fun updateTypingStatus(chatId: String, isTyping: Boolean)
    suspend fun addStatus(text: String, mediaUrl: String? = null, backgroundColor: Int = 0xFF075E54.toInt())
    suspend fun deleteStatus(statusId: String)
    suspend fun makeCall(contactName: String, contactPhotoUrl: String, isVideo: Boolean)
    suspend fun initiateRealCall(receiverId: String, receiverName: String, receiverPhotoUrl: String, isVideo: Boolean): CallSignal
    suspend fun answerCall(callId: String)
    suspend fun declineCall(callId: String)
    suspend fun endCall(callId: String)
    suspend fun clearChat(chatId: String)
    suspend fun deleteChat(chatId: String)
    suspend fun updateUserOnlineStatus(isOnline: Boolean)
    suspend fun checkForUpdates(forceCheck: Boolean = false)
    suspend fun startAppUpdateDownloadAndInstall()
    suspend fun broadcastServerUpdate(versionName: String, releaseNotes: String, isMandatory: Boolean = false)
    suspend fun setAutoUpdateEnabled(enabled: Boolean)
    suspend fun setUpdateDialogVisible(visible: Boolean)
    suspend fun dismissUpdateBanner()
    suspend fun setChatTheme(themeId: String)
    suspend fun setBubbleAccent(accentId: String)
    suspend fun setCustomWallpaperUri(uri: String)
    suspend fun toggleBlockUser(userId: String): Boolean
    suspend fun toggleMuteChat(chatId: String): Boolean
    suspend fun togglePinChat(chatId: String): Boolean
    suspend fun pinMessageInChat(chatId: String, message: Message?)
    suspend fun sendPollMessage(chatId: String, question: String, options: List<String>, allowMultiple: Boolean)
    suspend fun voteInPoll(chatId: String, messageId: String, optionIndex: Int)
    suspend fun setDisappearingMessagesTimer(chatId: String, durationHours: Long)
    suspend fun purgeExpiredMessages()
    suspend fun setIncomingCallSignalForTesting(signal: CallSignal?)
    suspend fun signInWithEmailAndPassword(email: String, password: String): Pair<Boolean, String>
    suspend fun signUpWithEmailAndPassword(email: String, password: String, displayName: String): Pair<Boolean, String>
    suspend fun signOut()
}

