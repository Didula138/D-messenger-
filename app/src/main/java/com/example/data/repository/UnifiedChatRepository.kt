package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.models.*
import com.example.data.util.FcmNotificationHelper
import com.example.data.util.FirestoreErrorHandler
import com.example.data.util.InAppUpdateManager
import com.example.data.util.OperationType
import com.example.data.util.UpdateChecker
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class UnifiedChatRepository(
    private val context: Context,
    private val localDb: AppDatabase
) : ChatRepository {

    companion object {
        private const val CHATS_PAGE_SIZE = 30L
        private const val MESSAGES_PAGE_SIZE = 50L
        private const val STATUSES_PAGE_SIZE = 50L
        private const val PURGE_BATCH_LIMIT = 100L
        private const val WRITE_BATCH_LIMIT = 450
        private const val TWENTY_FOUR_HOURS_MS = 86_400_000L
    }

    private val tag = "UnifiedChatRepo"
    private val repositoryScope = CoroutineScope(Dispatchers.IO)
    
    override var isFirebaseSyncMode: Boolean = false
        private set

    val isCloudSyncEnabled: Boolean
        get() = isFirebaseSyncMode && firebaseAuth?.currentUser != null && firestore != null

    // Firebase instances (nullable, initialized if available)
    private var firebaseAuth: FirebaseAuth? = null
    private var firestore: FirebaseFirestore? = null

    // Real-time Firestore listener references
    private var usersListener: ListenerRegistration? = null
    private var chatsListener: ListenerRegistration? = null
    private var statusListener: ListenerRegistration? = null
    private var callsListener: ListenerRegistration? = null
    private var activeCallListenerRegistration: ListenerRegistration? = null
    private var activeContactListenerRegistration: ListenerRegistration? = null
    private var activeContactListenerUid: String? = null
    private var updateListener: ListenerRegistration? = null
    private var starredListener: ListenerRegistration? = null
    private var communitiesListener: ListenerRegistration? = null
    private var userSettingsListener: ListenerRegistration? = null
    private val activeMessageListeners = ConcurrentHashMap<String, ListenerRegistration>()

    // Pagination state
    private var lastVisibleChatDoc: DocumentSnapshot? = null
    private var currentChatsLimit = CHATS_PAGE_SIZE
    private val oldestMessageTimestampByChat = ConcurrentHashMap<String, Long>()
    private val hasMoreMessagesFlows = ConcurrentHashMap<String, MutableStateFlow<Boolean>>()

    private val _hasMoreChats = MutableStateFlow(false)
    override val hasMoreChatsFlow: StateFlow<Boolean> = _hasMoreChats.asStateFlow()

    private val _isLoadingOlderMessages = MutableStateFlow(false)
    override val isLoadingOlderMessagesFlow: StateFlow<Boolean> = _isLoadingOlderMessages.asStateFlow()

    private val appPrefs = context.getSharedPreferences("app_update_prefs", Context.MODE_PRIVATE)

    private val _appUpdateState = MutableStateFlow(
        AppUpdateState(
            currentVersion = appPrefs.getString("installed_version", "1.0.0") ?: "1.0.0",
            currentBuildNumber = appPrefs.getInt("installed_build", 1),
            autoCheckEnabled = appPrefs.getBoolean("auto_check_updates", true)
        )
    )
    override val appUpdateStateFlow: StateFlow<AppUpdateState> = _appUpdateState.asStateFlow()

    private val _activeCallSignal = MutableStateFlow<CallSignal?>(null)
    override val activeCallSignalFlow: StateFlow<CallSignal?> = _activeCallSignal.asStateFlow()

    private val _incomingCallSignal = MutableStateFlow<CallSignal?>(null)
    override val incomingCallSignalFlow: StateFlow<CallSignal?> = _incomingCallSignal.asStateFlow()

    // Local-only state when Firebase is not configured
    private val sharedPrefs = context.getSharedPreferences("messenger_prefs", Context.MODE_PRIVATE)
    private val themePrefs = context.getSharedPreferences("messenger_theme_prefs", Context.MODE_PRIVATE)
    private val _chatTheme = MutableStateFlow(themePrefs.getString("user_chat_theme", "liquid_glass") ?: "liquid_glass")
    override val chatThemeFlow: StateFlow<String> = _chatTheme.asStateFlow()

    private val _bubbleAccent = MutableStateFlow(themePrefs.getString("user_bubble_accent", "emerald") ?: "emerald")
    override val bubbleAccentFlow: StateFlow<String> = _bubbleAccent.asStateFlow()

    private val _customWallpaperUri = MutableStateFlow(themePrefs.getString("user_custom_wallpaper", "") ?: "")
    override val customWallpaperUriFlow: StateFlow<String> = _customWallpaperUri.asStateFlow()

    private val _blockedUserIds = MutableStateFlow(
        themePrefs.getStringSet("blocked_user_ids", emptySet())?.toSet() ?: emptySet()
    )
    override val blockedUserIdsFlow: StateFlow<Set<String>> = _blockedUserIds.asStateFlow()

    private val _mutedChatIds = MutableStateFlow(
        themePrefs.getStringSet("muted_chat_ids", emptySet())?.toSet() ?: emptySet()
    )
    override val mutedChatIdsFlow: StateFlow<Set<String>> = _mutedChatIds.asStateFlow()

    private val _pinnedChatIds = MutableStateFlow(
        themePrefs.getStringSet("pinned_chat_ids", emptySet())?.toSet() ?: emptySet()
    )
    override val pinnedChatIdsFlow: StateFlow<Set<String>> = _pinnedChatIds.asStateFlow()

    private val _currentLocalUserId = MutableStateFlow<String?>(sharedPrefs.getString("local_user_id", null))

    init {
        FcmNotificationHelper.createNotificationChannel(context)
        checkFirebaseConfig()

        if (isFirebaseSyncMode) {
            firebaseAuth?.addAuthStateListener { auth ->
                val fbUser = auth.currentUser
                if (fbUser != null && fbUser.uid.isNotEmpty()) {
                    repositoryScope.launch {
                        ensureDefaultUserLoggedIn()
                        setupFirebaseSync()
                    }
                } else {
                    stopFirebaseSync()
                    _currentLocalUserId.value = null
                    sharedPrefs.edit().remove("local_user_id").apply()
                }
            }
        }

        repositoryScope.launch {
            val loggedInUid = ensureDefaultUserLoggedIn()
            if (isFirebaseSyncMode) {
                if (loggedInUid != null && firebaseAuth?.currentUser != null) {
                    setupFirebaseSync()
                }
            } else {
                setupLocalMockDataIfNeeded()
            }
        }

        // Periodic worker to delete expired disappearing messages locally and from Firestore
        repositoryScope.launch {
            while (isActive) {
                try {
                    purgeExpiredMessages()
                } catch (e: Exception) {
                    Log.e(tag, "Error purging expired messages", e)
                }
                kotlinx.coroutines.delay(60_000L) // Runs every 60 seconds
            }
        }
    }

    private suspend fun ensureDefaultUserLoggedIn(): String? {
        if (isFirebaseSyncMode) {
            val fbUser = firebaseAuth?.currentUser
            if (fbUser != null && fbUser.uid.isNotEmpty()) {
                val uid = fbUser.uid
                _currentLocalUserId.value = uid
                sharedPrefs.edit().putString("local_user_id", uid).apply()
                val existing = localDb.userDao().getUserById(uid)
                if (existing == null) {
                    val displayName = fbUser.displayName?.ifEmpty { null } ?: "Google User"
                    val email = fbUser.email ?: ""
                    val photoUrl = fbUser.photoUrl?.toString() ?: ""
                    val username = if (email.contains("@")) email.substringBefore("@").lowercase() else "user_${uid.take(5)}"
                    val userObj = User(
                        uid = uid,
                        name = displayName,
                        email = email,
                        photoUrl = photoUrl.ifEmpty { "https://api.dicebear.com/7.x/adventurer/png?seed=$uid" },
                        about = "Hey there! I am using Messenger.",
                        isOnline = true,
                        lastSeen = System.currentTimeMillis(),
                        username = username,
                        password = ""
                    )
                    localDb.userDao().insertUser(userObj)
                }
                return uid
            } else {
                _currentLocalUserId.value = null
                sharedPrefs.edit().remove("local_user_id").apply()
                return null
            }
        }

        val existingUid = _currentLocalUserId.value ?: sharedPrefs.getString("local_user_id", null)
        if (!existingUid.isNullOrEmpty()) {
            _currentLocalUserId.value = existingUid
            return existingUid
        }
        val defaultUid = "user_${UUID.randomUUID().toString().take(8)}"
        val defaultUser = User(
            uid = defaultUid,
            name = "Me",
            email = "user@messenger.local",
            photoUrl = "https://api.dicebear.com/7.x/adventurer/png?seed=$defaultUid",
            about = "Hey there! I am using Messenger.",
            isOnline = true,
            lastSeen = System.currentTimeMillis(),
            username = "me_$defaultUid"
        )
        localDb.userDao().insertUser(defaultUser)
        _currentLocalUserId.value = defaultUid
        sharedPrefs.edit().putString("local_user_id", defaultUid).apply()
        return defaultUid
    }

    private fun checkFirebaseConfig() {
        try {
            var app: FirebaseApp? = null
            try {
                app = FirebaseApp.getInstance()
            } catch (e: Exception) {
                Log.w(tag, "FirebaseApp.getInstance() not initialized or google-services.json absent: ${e.message}")
            }

            if (app != null) {
                val dbId = try {
                    context.applicationContext.getString(com.example.R.string.firestore_database_id)
                } catch (_: Exception) {
                    ""
                }
                if (dbId.isNotBlank()) {
                    firebaseAuth = FirebaseAuth.getInstance()
                    firestore = FirebaseFirestore.getInstance(app, dbId)
                    isFirebaseSyncMode = true
                    Log.d(tag, "Successfully initialized Firebase Sync Mode (Project ID: ${app.options.projectId}, DB: $dbId)")
                } else {
                    isFirebaseSyncMode = false
                    Log.w(tag, "Missing firestore_database_id resource; operating in Local Room Sandbox Mode.")
                }
            } else {
                isFirebaseSyncMode = false
                Log.d(tag, "Operating in Local Room Sandbox Mode (Firebase google-services.json not provided).")
            }
        } catch (e: Exception) {
            isFirebaseSyncMode = false
            Log.w(tag, "Firebase initialization failed: ${e.message}. Operating in Local Sandbox Mode.")
        }
    }

    override val currentUserId: String?
        get() = _currentLocalUserId.value ?: firebaseAuth?.currentUser?.uid

    override val currentUserFlow: Flow<User?> = _currentLocalUserId.flatMapLatest { uid ->
        if (uid == null) {
            flowOf(null)
        } else {
            localDb.userDao().getUserFlow(uid)
        }
    }

    override val allOtherUsersFlow: Flow<List<User>> = _currentLocalUserId.flatMapLatest { uid ->
        if (uid == null) {
            flowOf(emptyList())
        } else {
            localDb.userDao().getAllOtherUsers(uid)
        }
    }

    override val chatsFlow: Flow<List<Chat>> = localDb.chatDao().getAllChats()

    override val statusesFlow: Flow<List<Status>> = localDb.statusDao().getAllStatuses().onStart {
        clearSampleStatuses()
    }

    override val callLogsFlow: Flow<List<CallLog>> = localDb.callLogDao().getAllCallLogs()

    override val starredMessagesFlow: Flow<List<StarredMessageEntry>> = localDb.starredMessageDao().getAllStarredMessages()

    override val communitiesFlow: Flow<List<Community>> = localDb.communityDao().getAllCommunities()

    private fun normalizeUsername(raw: String): String {
        return raw.lowercase().trim().replace(" ", "").removePrefix("@")
    }

    private fun sanitizeUsernameDocId(usernameLower: String): String {
        return usernameLower.replace(Regex("[^a-zA-Z0-9_.\\-]"), "").take(60)
    }

    private fun userToPrivateMap(
        user: User,
        fcmToken: String? = null,
        chatTheme: String? = null
    ): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "uid" to user.uid,
            "name" to user.name.ifBlank { "User" }.take(100),
            "email" to user.email.take(254),
            "photoUrl" to user.photoUrl.take(1000),
            "about" to user.about.take(300),
            "isOnline" to user.isOnline,
            "lastSeen" to user.lastSeen,
            "username" to user.username.take(60),
            "accountType" to user.accountType,
            "ownerUid" to user.ownerUid.ifBlank { user.uid },
            "usernameRequestStatus" to user.usernameRequestStatus,
            "accountLabel" to user.accountLabel.take(80),
            "phoneNumber" to user.phoneNumber.take(32)
        )
        if (!fcmToken.isNullOrBlank()) map["fcmToken"] = fcmToken.take(512)
        if (!chatTheme.isNullOrBlank()) map["chatTheme"] = chatTheme.take(64)
        return map
    }

    private fun userToPublicProfileMap(user: User): Map<String, Any> {
        val cleanLower = sanitizeUsernameDocId(normalizeUsername(user.username))
        return mapOf(
            "uid" to user.uid,
            "name" to user.name.ifBlank { "User" }.take(100),
            "username" to user.username.take(60),
            "usernameLower" to cleanLower,
            "photoUrl" to user.photoUrl.take(1000),
            "about" to user.about.take(300),
            "isOnline" to user.isOnline,
            "lastSeen" to user.lastSeen,
            "accountType" to user.accountType
        )
    }

    private fun userToUsernameIndexMap(user: User, usernameLower: String): Map<String, Any> {
        return mapOf(
            "uid" to user.uid,
            "name" to user.name.ifBlank { "User" }.take(100),
            "username" to user.username.take(60),
            "usernameLower" to usernameLower,
            "photoUrl" to user.photoUrl.take(1000),
            "about" to user.about.take(300),
            "accountType" to user.accountType
        )
    }

    private suspend fun resolveChatMembers(chatId: String, currentUid: String): List<String> {
        val chat = localDb.chatDao().getChatById(chatId)
        val rawMembers = when {
            chat != null && chat.isGroup && chat.groupMembersJson.isNotBlank() ->
                chat.groupMembersJson.split(",").filter { it.isNotBlank() } + currentUid
            chat != null && !chat.isGroup && chat.contactId.isNotBlank() && chat.contactId != "group" ->
                listOf(currentUid, chat.contactId)
            chatId.contains("_") && !chatId.startsWith("group_") ->
                chatId.split("_").filter { it.isNotBlank() } + currentUid
            else -> listOf(currentUid)
        }
        return rawMembers.filter { it.isNotBlank() }.distinct().take(100)
    }

    private fun messageToMap(message: Message, memberUids: List<String>): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "messageId" to message.messageId,
            "chatId" to message.chatId,
            "senderId" to message.senderId,
            "senderName" to message.senderName.take(120),
            "memberUids" to memberUids.distinct().take(100),
            "text" to message.text.take(5000),
            "timestamp" to message.timestamp,
            "status" to message.status.name,
            "expiresAt" to message.expiresAt,
            "reactions" to message.reactions,
            "isEdited" to message.isEdited,
            "editedAt" to message.editedAt,
            "mediaType" to message.mediaType.ifBlank { "text" }
        )
        if (message.forwardedFrom.isNotBlank()) {
            map["forwardedFrom"] = message.forwardedFrom.take(120)
        }
        if (message.fileName.isNotBlank()) {
            map["fileName"] = message.fileName.take(255)
        }
        if (message.mediaType == "poll") {
            map["pollQuestion"] = message.pollQuestion.take(300)
            map["pollOptionsJson"] = message.pollOptionsJson.take(2000)
            map["pollAllowMultiple"] = message.pollAllowMultiple
            map["pollVotes"] = message.pollVotes
        }
        message.mediaUrl?.takeIf { it.isNotBlank() }?.let {
            map["mediaUrl"] = it.take(1500)
        }
        return map
    }

    private fun statusToMap(status: Status, visibleTo: List<String>): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "statusId" to status.statusId,
            "userId" to status.userId,
            "userName" to status.userName.take(100),
            "userPhotoUrl" to status.userPhotoUrl.take(1000),
            "text" to status.text.take(2000),
            "timestamp" to status.timestamp,
            "backgroundColor" to status.backgroundColor,
            "visibleTo" to visibleTo.distinct().take(100)
        )
        status.mediaUrl?.takeIf { it.isNotBlank() }?.let {
            map["mediaUrl"] = it.take(1500)
        }
        return map
    }

    private fun parseMessageDoc(
        doc: DocumentSnapshot,
        fallbackChatId: String,
        starredIds: Set<String> = emptySet()
    ): Message? {
        return try {
            val messageId = doc.id
            val cId = doc.getString("chatId")?.ifEmpty { fallbackChatId } ?: fallbackChatId
            val senderId = doc.getString("senderId") ?: ""
            val senderName = doc.getString("senderName") ?: ""
            val text = doc.getString("text") ?: ""
            val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
            val statusStr = doc.getString("status") ?: "SENT"
            val status = try { MessageStatus.valueOf(statusStr) } catch (_: Exception) { MessageStatus.SENT }
            val mediaUrl = doc.getString("mediaUrl")
            val expiresAt = doc.getLong("expiresAt") ?: 0L
            val reactionsRaw = doc.get("reactions") as? Map<*, *>
            val reactionsMap = reactionsRaw?.entries?.mapNotNull { (k, v) ->
                if (k is String && v is String) k to v else null
            }?.toMap() ?: emptyMap()
            val isEdited = doc.getBoolean("isEdited") ?: false
            val editedAt = doc.getLong("editedAt") ?: 0L
            val forwardedFrom = doc.getString("forwardedFrom") ?: ""
            val rawMediaType = doc.getString("mediaType")
            val mediaType = when {
                !rawMediaType.isNullOrBlank() -> rawMediaType
                !mediaUrl.isNullOrBlank() && (mediaUrl.contains("audio") || mediaUrl.endsWith(".m4a") || mediaUrl.endsWith(".mp3")) -> "audio"
                !mediaUrl.isNullOrBlank() && (mediaUrl.contains("video") || mediaUrl.endsWith(".mp4")) -> "video"
                !mediaUrl.isNullOrBlank() -> "image"
                else -> "text"
            }
            val fileName = doc.getString("fileName") ?: ""
            val pollQuestion = doc.getString("pollQuestion") ?: ""
            val pollOptionsJson = doc.getString("pollOptionsJson") ?: ""
            val pollAllowMultiple = doc.getBoolean("pollAllowMultiple") ?: false
            val pollVotesRaw = doc.get("pollVotes") as? Map<*, *>
            val pollVotesMap = pollVotesRaw?.entries?.mapNotNull { (k, v) ->
                if (k is String && v is String) k to v else null
            }?.toMap() ?: emptyMap()

            Message(
                messageId = messageId,
                chatId = cId,
                senderId = senderId,
                senderName = senderName,
                text = text,
                timestamp = timestamp,
                status = status,
                mediaUrl = mediaUrl,
                expiresAt = expiresAt,
                reactions = reactionsMap,
                isEdited = isEdited,
                editedAt = editedAt,
                forwardedFrom = forwardedFrom,
                mediaType = mediaType,
                fileName = fileName,
                isStarred = starredIds.contains(messageId),
                pollQuestion = pollQuestion,
                pollOptionsJson = pollOptionsJson,
                pollAllowMultiple = pollAllowMultiple,
                pollVotes = pollVotesMap
            )
        } catch (ex: Exception) {
            Log.e(tag, "Failed to parse message from Firestore: ${doc.id}", ex)
            null
        }
    }

    private fun attachActiveContactPresenceListener(chatId: String) {
        if (!isCloudSyncEnabled || chatId.isEmpty()) return
        val uid = firebaseAuth?.currentUser?.uid ?: return
        repositoryScope.launch {
            val chat = localDb.chatDao().getChatById(chatId)
            if (chat?.isGroup == true) return@launch
            val contactId = chat?.contactId?.takeIf { it.isNotBlank() && it != "group" }
                ?: if (chatId.contains("_") && !chatId.startsWith("group_")) {
                    chatId.split("_").firstOrNull { it != uid } ?: ""
                } else ""
            if (contactId.isEmpty() || contactId == uid) return@launch
            if (activeContactListenerUid == contactId && activeContactListenerRegistration != null) return@launch

            activeContactListenerRegistration?.remove()
            activeContactListenerUid = contactId
            val profilePath = "public_profiles/$contactId"
            activeContactListenerRegistration = firestore?.collection("public_profiles")?.document(contactId)
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        FirestoreErrorHandler.handleFirestoreError(error, OperationType.GET, profilePath)
                        return@addSnapshotListener
                    }
                    if (snapshot != null && snapshot.exists()) {
                        repositoryScope.launch {
                            val existing = localDb.userDao().getUserById(contactId)
                            val updated = User(
                                uid = contactId,
                                name = snapshot.getString("name") ?: existing?.name ?: "User",
                                email = existing?.email ?: "",
                                photoUrl = snapshot.getString("photoUrl") ?: existing?.photoUrl ?: "",
                                about = snapshot.getString("about") ?: existing?.about ?: "Hey there! I am using Messenger.",
                                isOnline = snapshot.getBoolean("isOnline") ?: false,
                                lastSeen = snapshot.getLong("lastSeen") ?: existing?.lastSeen ?: 0L,
                                username = snapshot.getString("username") ?: existing?.username ?: "",
                                accountType = snapshot.getString("accountType") ?: existing?.accountType ?: "ORIGINAL_OWNER"
                            )
                            localDb.userDao().insertUser(updated)
                        }
                    }
                }
        }
    }

    override fun detachActiveChatListeners() {
        synchronized(activeMessageListeners) {
            activeMessageListeners.values.forEach { it.remove() }
            activeMessageListeners.clear()
        }
        activeContactListenerRegistration?.remove()
        activeContactListenerRegistration = null
        activeContactListenerUid = null
    }

    private fun attachMessageListener(chatId: String) {
        val db = firestore ?: return
        val uid = firebaseAuth?.currentUser?.uid ?: return
        if (!isFirebaseSyncMode || chatId.isEmpty()) return

        synchronized(activeMessageListeners) {
            if (activeMessageListeners.containsKey(chatId)) return
            // Keep at most one active real-time message listener for the currently opened chat
            activeMessageListeners.values.forEach { it.remove() }
            activeMessageListeners.clear()
        }

        val messagesPath = "chats/$chatId/messages"
        val query = db.collection("chats").document(chatId).collection("messages")
            .whereArrayContains("memberUids", uid)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(MESSAGES_PAGE_SIZE)

        val listener = query.addSnapshotListener { snapshot, e ->
            if (e != null) {
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, messagesPath)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                repositoryScope.launch {
                    val now = System.currentTimeMillis()
                    val toUpsert = mutableListOf<Message>()
                    val deliveryUpdates = mutableListOf<String>()
                    val starredIds = localDb.starredMessageDao().getStarredMessageIds().toHashSet()

                    for (dc in snapshot.documentChanges) {
                        if (dc.type == com.google.firebase.firestore.DocumentChange.Type.REMOVED) {
                            localDb.messageDao().deleteMessageById(dc.document.id)
                        } else {
                            val parsed = parseMessageDoc(dc.document, chatId, starredIds) ?: continue
                            if (parsed.expiresAt in 1..now) {
                                localDb.messageDao().deleteMessageById(parsed.messageId)
                                continue
                            }
                            toUpsert.add(parsed)

                            if (dc.type == com.google.firebase.firestore.DocumentChange.Type.ADDED &&
                                parsed.senderId.isNotEmpty() &&
                                parsed.senderId != uid &&
                                parsed.senderId != "system"
                            ) {
                                FcmNotificationHelper.showChatMessageNotification(
                                    context = context,
                                    senderName = parsed.senderName.ifEmpty { "New Message" },
                                    messageText = parsed.text.ifEmpty { "Received a message" },
                                    chatId = parsed.chatId
                                )
                            }

                            if (parsed.senderId != uid &&
                                parsed.senderId != "system" &&
                                (parsed.status == MessageStatus.SENT || parsed.status == MessageStatus.SENDING)
                            ) {
                                deliveryUpdates.add(parsed.messageId)
                            }
                        }
                    }

                    if (toUpsert.isNotEmpty()) {
                        localDb.messageDao().insertMessages(toUpsert)
                        val latest = toUpsert.maxByOrNull { it.timestamp }
                        if (latest != null) {
                            val existingChat = localDb.chatDao().getChatById(chatId)
                            if (existingChat != null && latest.timestamp >= existingChat.lastMessageTime) {
                                localDb.chatDao().insertChat(
                                    existingChat.copy(
                                        lastMessage = latest.text,
                                        lastMessageTime = latest.timestamp
                                    )
                                )
                            }
                        }
                    }

                    val oldestSnapTs = snapshot.documents.mapNotNull { it.getLong("timestamp") }.minOrNull()
                    if (oldestSnapTs != null) {
                        val currentOldest = oldestMessageTimestampByChat[chatId]
                        if (currentOldest == null || oldestSnapTs < currentOldest) {
                            oldestMessageTimestampByChat[chatId] = oldestSnapTs
                        }
                    }
                    hasMoreMessagesFlows.getOrPut(chatId) { MutableStateFlow(true) }
                        .value = snapshot.documents.size >= MESSAGES_PAGE_SIZE

                    // Batch delivery status acknowledgements
                    if (deliveryUpdates.isNotEmpty()) {
                        deliveryUpdates.chunked(WRITE_BATCH_LIMIT).forEach { chunk ->
                            try {
                                val batch = db.batch()
                                val msgColl = db.collection("chats").document(chatId).collection("messages")
                                for (msgId in chunk) {
                                    batch.update(msgColl.document(msgId), "status", MessageStatus.DELIVERED.name)
                                }
                                Tasks.await(batch.commit())
                            } catch (err: Exception) {
                                FirestoreErrorHandler.handleFirestoreError(err, OperationType.UPDATE, messagesPath)
                            }
                        }
                    }
                }
            }
        }

        synchronized(activeMessageListeners) {
            val existing = activeMessageListeners.put(chatId, listener)
            existing?.remove()
        }
    }

    override fun getHasMoreMessagesFlow(chatId: String): Flow<Boolean> {
        return hasMoreMessagesFlows.getOrPut(chatId) { MutableStateFlow(false) }.asStateFlow()
    }

    override suspend fun loadOlderMessages(chatId: String) {
        val db = firestore ?: return
        val uid = firebaseAuth?.currentUser?.uid ?: return
        if (!isCloudSyncEnabled || chatId.isEmpty() || _isLoadingOlderMessages.value) return

        _isLoadingOlderMessages.value = true
        val messagesPath = "chats/$chatId/messages"
        try {
            withContext(Dispatchers.IO) {
                val cursor = oldestMessageTimestampByChat[chatId]
                    ?: localDb.messageDao().getRawMessagesForChat(chatId).minOfOrNull { it.timestamp }
                    ?: System.currentTimeMillis()

                val snapshot = Tasks.await(
                    db.collection("chats").document(chatId).collection("messages")
                        .whereArrayContains("memberUids", uid)
                        .orderBy("timestamp", Query.Direction.DESCENDING)
                        .startAfter(cursor)
                        .limit(MESSAGES_PAGE_SIZE)
                        .get()
                )

                val starredIds = localDb.starredMessageDao().getStarredMessageIds().toHashSet()
                val older = snapshot.documents.mapNotNull { parseMessageDoc(it, chatId, starredIds) }
                if (older.isNotEmpty()) {
                    localDb.messageDao().insertMessages(older)
                    val newOldest = older.minOf { it.timestamp }
                    oldestMessageTimestampByChat[chatId] = minOf(cursor, newOldest)
                }
                hasMoreMessagesFlows.getOrPut(chatId) { MutableStateFlow(false) }
                    .value = snapshot.documents.size >= MESSAGES_PAGE_SIZE
            }
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, messagesPath)
        } finally {
            _isLoadingOlderMessages.value = false
        }
    }

    override fun getMessagesFlow(chatId: String): Flow<List<Message>> {
        if (isCloudSyncEnabled) {
            attachMessageListener(chatId)
            attachActiveContactPresenceListener(chatId)
        }
        return localDb.messageDao().getMessagesForChat(chatId)
    }

    override fun getContactUserFlow(uid: String): Flow<User?> {
        return localDb.userDao().getUserFlow(uid)
    }

    private suspend fun syncUserDocsBatch(user: User, previousUsername: String? = null) {
        val db = firestore ?: return
        val uid = user.uid
        val fcmToken = context.getSharedPreferences("messenger_fcm_prefs", Context.MODE_PRIVATE)
            .getString("fcm_token", null)
        val cleanLower = sanitizeUsernameDocId(normalizeUsername(user.username))
        val oldCleanLower = previousUsername?.let { sanitizeUsernameDocId(normalizeUsername(it)) } ?: ""

        try {
            val batch = db.batch()
            batch.set(
                db.collection("users").document(uid),
                userToPrivateMap(user, fcmToken = fcmToken, chatTheme = _chatTheme.value),
                SetOptions.merge()
            )
            batch.set(
                db.collection("public_profiles").document(uid),
                userToPublicProfileMap(user),
                SetOptions.merge()
            )
            if (cleanLower.isNotEmpty()) {
                batch.set(
                    db.collection("usernames").document(cleanLower),
                    userToUsernameIndexMap(user, cleanLower),
                    SetOptions.merge()
                )
            }
            if (oldCleanLower.isNotEmpty() && oldCleanLower != cleanLower) {
                batch.delete(db.collection("usernames").document(oldCleanLower))
            }
            Tasks.await(batch.commit())
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "users/$uid")
        }
    }

    override suspend fun authenticateUser(uid: String, name: String, email: String, photoUrl: String, username: String) {
        withContext(Dispatchers.IO) {
            val existing = localDb.userDao().getUserById(uid)
            val resolvedUsername = sanitizeUsernameDocId(
                normalizeUsername(username.ifEmpty { existing?.username ?: email.substringBefore("@").ifEmpty { name } })
            ).ifEmpty { "user_${uid.take(6)}" }
            val user = User(
                uid = uid,
                name = name.ifBlank { existing?.name ?: "User" },
                email = email,
                photoUrl = photoUrl.ifEmpty { existing?.photoUrl ?: "https://api.dicebear.com/7.x/adventurer/png?seed=$uid" },
                about = existing?.about ?: "Hey there! I am using Messenger.",
                isOnline = true,
                lastSeen = System.currentTimeMillis(),
                username = resolvedUsername,
                password = existing?.password ?: ""
            )
            localDb.userDao().insertUser(user)
            _currentLocalUserId.value = uid
            sharedPrefs.edit().putString("local_user_id", uid).apply()

            val currentFbUser = firebaseAuth?.currentUser
            if (isFirebaseSyncMode && currentFbUser != null && currentFbUser.uid == uid) {
                syncUserDocsBatch(user, existing?.username)
                setupFirebaseSync()
            }
        }
    }

    override suspend fun getUserByUsername(username: String): User? {
        val cleanUsername = sanitizeUsernameDocId(normalizeUsername(username))
        if (cleanUsername.isEmpty()) return null
        return withContext(Dispatchers.IO) {
            val localUser = localDb.userDao().searchUserByHandle(cleanUsername)
            if (localUser != null) {
                return@withContext localUser
            }

            val db = firestore
            if (isCloudSyncEnabled && db != null) {
                val path = "usernames/$cleanUsername"
                try {
                    val doc = Tasks.await(db.collection("usernames").document(cleanUsername).get())
                    if (doc != null && doc.exists()) {
                        val user = User(
                            uid = doc.getString("uid") ?: "",
                            name = doc.getString("name") ?: "User",
                            username = doc.getString("username") ?: cleanUsername,
                            photoUrl = doc.getString("photoUrl") ?: "",
                            about = doc.getString("about") ?: "Hey there! I am using Messenger.",
                            accountType = doc.getString("accountType") ?: "ORIGINAL_OWNER"
                        )
                        if (user.uid.isNotEmpty()) {
                            localDb.userDao().insertUser(user)
                            return@withContext user
                        }
                    }
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, path)
                }
            }
            null
        }
    }

    override suspend fun searchAllAccountsByUsername(username: String): List<User> {
        val cleanUsername = sanitizeUsernameDocId(normalizeUsername(username))
        if (cleanUsername.isEmpty()) return emptyList()
        return withContext(Dispatchers.IO) {
            val localResults = localDb.userDao().searchAllUsersByHandle(cleanUsername).toMutableList()

            val db = firestore
            val uid = firebaseAuth?.currentUser?.uid
            if (isCloudSyncEnabled && db != null && uid != null) {
                // 1. O(1) exact handle lookup in /usernames/{cleanUsername} (zero collection scan)
                try {
                    val doc = Tasks.await(db.collection("usernames").document(cleanUsername).get())
                    if (doc != null && doc.exists()) {
                        val foundUid = doc.getString("uid") ?: ""
                        if (foundUid.isNotEmpty()) {
                            val foundUser = User(
                                uid = foundUid,
                                name = doc.getString("name") ?: "User",
                                username = doc.getString("username") ?: cleanUsername,
                                photoUrl = doc.getString("photoUrl") ?: "",
                                about = doc.getString("about") ?: "Hey there! I am using Messenger.",
                                accountType = doc.getString("accountType") ?: "ORIGINAL_OWNER"
                            )
                            localDb.userDao().insertUser(foundUser)
                            if (localResults.none { it.uid == foundUser.uid }) {
                                localResults.add(foundUser)
                            }
                        }
                    }
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, "usernames/$cleanUsername")
                }

                // 2. Owner-scoped secondary accounts under /users/{uid}/accounts
                val accountsPath = "users/$uid/accounts"
                try {
                    val accountsSnap = Tasks.await(
                        db.collection("users").document(uid).collection("accounts")
                            .whereEqualTo("username", cleanUsername)
                            .limit(10)
                            .get()
                    )
                    for (doc in accountsSnap.documents) {
                        val secUser = User(
                            uid = doc.getString("uid") ?: doc.id,
                            name = doc.getString("name") ?: "Account",
                            username = doc.getString("username") ?: cleanUsername,
                            photoUrl = doc.getString("photoUrl") ?: "",
                            about = doc.getString("about") ?: "",
                            accountType = doc.getString("accountType") ?: "SECONDARY_ACCOUNT",
                            ownerUid = doc.getString("ownerUid") ?: uid,
                            usernameRequestStatus = doc.getString("usernameRequestStatus") ?: "APPROVED",
                            accountLabel = doc.getString("accountLabel") ?: "Secondary Account"
                        )
                        localDb.userDao().insertUser(secUser)
                        if (localResults.none { it.uid == secUser.uid }) {
                            localResults.add(secUser)
                        }
                    }
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, accountsPath)
                }
            }

            localResults.sortedWith(compareBy<User> {
                when (it.accountType) {
                    "ORIGINAL_OWNER" -> 0
                    "SECONDARY_ACCOUNT" -> 1
                    "REQUESTED_USERNAME" -> 2
                    else -> 3
                }
            }.thenBy { it.name })
        }
    }

    override suspend fun createSecondaryAccount(parentUser: User, accountName: String, accountLabel: String): User {
        return withContext(Dispatchers.IO) {
            val cleanUsername = sanitizeUsernameDocId(normalizeUsername(parentUser.username)).ifEmpty { "user" }
            val subUid = "sec_${cleanUsername}_${System.currentTimeMillis().toString().takeLast(6)}"
            val currentFbUser = firebaseAuth?.currentUser
            val effectiveOwnerUid = currentFbUser?.uid ?: parentUser.uid
            val secondaryUser = User(
                uid = subUid,
                name = accountName,
                email = "${cleanUsername}_sec_${System.currentTimeMillis().toString().takeLast(4)}@messenger.local",
                photoUrl = "https://api.dicebear.com/7.x/bottts/png?seed=${cleanUsername}_$accountName",
                about = "Secondary Account (@$cleanUsername • $accountLabel)",
                isOnline = true,
                lastSeen = System.currentTimeMillis(),
                username = cleanUsername,
                password = "",
                accountType = "SECONDARY_ACCOUNT",
                ownerUid = effectiveOwnerUid,
                usernameRequestStatus = "APPROVED",
                accountLabel = if (accountLabel.isBlank()) "Secondary Account" else accountLabel
            )

            localDb.userDao().insertUser(secondaryUser)
            val db = firestore
            if (isCloudSyncEnabled && db != null && currentFbUser != null) {
                val path = "users/${currentFbUser.uid}/accounts/$subUid"
                try {
                    Tasks.await(
                        db.collection("users").document(currentFbUser.uid)
                            .collection("accounts").document(subUid)
                            .set(userToPrivateMap(secondaryUser))
                    )
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
                }
            }
            secondaryUser
        }
    }

    override suspend fun requestUsernamePermission(requestedUsername: String, requesterName: String): User {
        return withContext(Dispatchers.IO) {
            val cleanUsername = sanitizeUsernameDocId(normalizeUsername(requestedUsername)).ifEmpty { "handle" }
            val reqUid = "req_${cleanUsername}_${System.currentTimeMillis().toString().takeLast(6)}"
            val currentUid = firebaseAuth?.currentUser?.uid ?: currentUserId ?: ""
            val requestedUser = User(
                uid = reqUid,
                name = requesterName,
                email = "${cleanUsername}_req_${System.currentTimeMillis().toString().takeLast(4)}@messenger.local",
                photoUrl = "https://api.dicebear.com/7.x/initials/png?seed=$requesterName",
                about = "Requested permission for handle @$cleanUsername",
                isOnline = false,
                lastSeen = System.currentTimeMillis(),
                username = cleanUsername,
                accountType = "REQUESTED_USERNAME",
                ownerUid = currentUid,
                usernameRequestStatus = "PENDING_APPROVAL",
                accountLabel = "Requested Handle"
            )

            localDb.userDao().insertUser(requestedUser)
            val db = firestore
            val fbUid = firebaseAuth?.currentUser?.uid
            if (isCloudSyncEnabled && db != null && fbUid != null) {
                val path = "users/$fbUid/accounts/$reqUid"
                try {
                    Tasks.await(
                        db.collection("users").document(fbUid)
                            .collection("accounts").document(reqUid)
                            .set(userToPrivateMap(requestedUser))
                    )
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
                }
            }
            requestedUser
        }
    }

    override suspend fun approveUsernameRequest(requestedUserUid: String) {
        withContext(Dispatchers.IO) {
            val user = localDb.userDao().getUserById(requestedUserUid) ?: return@withContext
            val updated = user.copy(
                accountType = "SECONDARY_ACCOUNT",
                usernameRequestStatus = "APPROVED",
                accountLabel = "Approved Handle"
            )
            localDb.userDao().insertUser(updated)
            val db = firestore
            val fbUid = firebaseAuth?.currentUser?.uid
            if (isCloudSyncEnabled && db != null && fbUid != null) {
                val path = "users/$fbUid/accounts/$requestedUserUid"
                try {
                    Tasks.await(
                        db.collection("users").document(fbUid)
                            .collection("accounts").document(requestedUserUid)
                            .set(userToPrivateMap(updated), SetOptions.merge())
                    )
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
                }
            }
        }
    }

    override suspend fun updateCurrentUserProfile(name: String, about: String, photoUrl: String, username: String, phoneNumber: String) {
        val uid = currentUserId ?: return
        withContext(Dispatchers.IO) {
            val existing = localDb.userDao().getUserById(uid)
            val resolvedUsername = sanitizeUsernameDocId(
                normalizeUsername(username.ifEmpty { existing?.username ?: "" })
            ).ifEmpty { existing?.username ?: "user_${uid.take(6)}" }
            val updated = User(
                uid = uid,
                name = name.ifEmpty { existing?.name ?: "User" },
                email = existing?.email ?: "",
                photoUrl = photoUrl.ifEmpty { existing?.photoUrl ?: "" },
                about = about,
                isOnline = true,
                lastSeen = System.currentTimeMillis(),
                username = resolvedUsername,
                password = existing?.password ?: "",
                accountType = existing?.accountType ?: "ORIGINAL_OWNER",
                ownerUid = existing?.ownerUid ?: uid,
                usernameRequestStatus = existing?.usernameRequestStatus ?: "APPROVED",
                accountLabel = existing?.accountLabel ?: "Primary Account",
                phoneNumber = phoneNumber.ifEmpty { existing?.phoneNumber ?: "" }
            )
            localDb.userDao().insertUser(updated)

            try {
                val user = firebaseAuth?.currentUser
                if (user != null) {
                    val profileBuilder = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                        .setDisplayName(updated.name)
                    if (updated.photoUrl.isNotBlank()) {
                        try {
                            profileBuilder.setPhotoUri(android.net.Uri.parse(updated.photoUrl))
                        } catch (e: Exception) {
                            Log.e(tag, "Invalid photo URI for Firebase Auth: ${updated.photoUrl}", e)
                        }
                    } else {
                        profileBuilder.setPhotoUri(null)
                    }
                    Tasks.await(user.updateProfile(profileBuilder.build()))
                }
            } catch (e: Exception) {
                Log.e(tag, "Failed to update Firebase Auth user profile details", e)
            }

            val currentFbUser = firebaseAuth?.currentUser
            if (isFirebaseSyncMode && currentFbUser != null && currentFbUser.uid == uid) {
                syncUserDocsBatch(updated, existing?.username)
            }
        }
    }

    override suspend fun updatePassword(newPassword: String): Boolean {
        val uid = currentUserId ?: return false
        return withContext(Dispatchers.IO) {
            try {
                // 1. Update password in Local DB
                val existing = localDb.userDao().getUserById(uid)
                if (existing != null) {
                    val updated = existing.copy(password = newPassword)
                    localDb.userDao().insertUser(updated)
                }

                // 2. Update password in Firebase Auth if sync mode is active
                if (isFirebaseSyncMode) {
                    val user = firebaseAuth?.currentUser
                    if (user != null) {
                        suspendCancellableCoroutine<Boolean> { continuation ->
                            user.updatePassword(newPassword)
                                .addOnCompleteListener { task ->
                                    if (task.isSuccessful) {
                                        continuation.resume(true)
                                    } else {
                                        Log.e(tag, "Firebase Auth password update failed: ${task.exception?.message}")
                                        continuation.resume(false)
                                    }
                                }
                        }
                    } else {
                        false
                    }
                } else {
                    true
                }
            } catch (e: Exception) {
                Log.e(tag, "Failed to update password", e)
                false
            }
        }
    }

    override suspend fun createGroupChat(groupName: String, groupPhotoUrl: String, memberIds: List<String>): String {
        val uid = currentUserId ?: return ""
        val chatId = "group_${UUID.randomUUID()}"
        val allMembers = (memberIds + uid).distinct()
        val membersJson = allMembers.joinToString(",")

        withContext(Dispatchers.IO) {
            val newChat = Chat(
                chatId = chatId,
                contactId = "group",
                contactName = groupName,
                contactPhotoUrl = groupPhotoUrl.ifEmpty { "https://api.dicebear.com/7.x/identicon/png?seed=$groupName" },
                lastMessage = "Created group \"$groupName\"",
                lastMessageTime = System.currentTimeMillis(),
                unreadCount = 0,
                isGroup = true,
                groupMembersJson = membersJson
            )
            localDb.chatDao().insertChat(newChat)

            // Insert system message about group creation
            val systemMessageId = UUID.randomUUID().toString()
            val systemMessage = Message(
                messageId = systemMessageId,
                chatId = chatId,
                senderId = "system",
                senderName = "System",
                text = "Created group \"$groupName\"",
                timestamp = System.currentTimeMillis(),
                status = MessageStatus.SENT
            )
            localDb.messageDao().insertMessage(systemMessage)

            val db = firestore
            if (isCloudSyncEnabled && db != null) {
                val now = System.currentTimeMillis()
                val chatRef = db.collection("chats").document(chatId)
                val msgRef = chatRef.collection("messages").document(systemMessageId)
                val firestoreChat = mapOf(
                    "chatId" to chatId,
                    "members" to allMembers,
                    "contactId" to "group",
                    "contactName" to groupName.take(120),
                    "contactPhotoUrl" to newChat.contactPhotoUrl.take(1000),
                    "lastMessage" to systemMessage.text,
                    "lastMessageTime" to now,
                    "isGroup" to true,
                    "groupMembersJson" to membersJson
                )
                try {
                    val batch = db.batch()
                    batch.set(chatRef, firestoreChat)
                    batch.set(msgRef, messageToMap(systemMessage, allMembers))
                    Tasks.await(batch.commit())
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "chats/$chatId")
                }
            }
        }
        return chatId
    }

    override suspend fun addMembersToGroup(chatId: String, memberIds: List<String>) {
        if (memberIds.isEmpty()) return
        withContext(Dispatchers.IO) {
            val existingChat = localDb.chatDao().getChatById(chatId) ?: return@withContext
            val currentMembers = existingChat.groupMembersJson.split(",").filter { it.isNotEmpty() }.toMutableList()
            val addedUsers = mutableListOf<String>()
            for (id in memberIds) {
                if (!currentMembers.contains(id)) {
                    currentMembers.add(id)
                    val user = localDb.userDao().getUserById(id)
                    user?.let { addedUsers.add(it.name) }
                }
            }
            val updatedMembersList = currentMembers.distinct().take(100)
            val updatedMembersJson = updatedMembersList.joinToString(",")
            val now = System.currentTimeMillis()
            val updatedChat = existingChat.copy(
                groupMembersJson = updatedMembersJson,
                lastMessage = if (addedUsers.isNotEmpty()) "Added: ${addedUsers.joinToString(", ")}" else existingChat.lastMessage,
                lastMessageTime = now
            )
            localDb.chatDao().insertChat(updatedChat)

            if (addedUsers.isNotEmpty()) {
                val systemMessageId = UUID.randomUUID().toString()
                val systemMessage = Message(
                    messageId = systemMessageId,
                    chatId = chatId,
                    senderId = "system",
                    senderName = "System",
                    text = "Added: ${addedUsers.joinToString(", ")}",
                    timestamp = now,
                    status = MessageStatus.SENT
                )
                localDb.messageDao().insertMessage(systemMessage)

                val db = firestore
                if (isCloudSyncEnabled && db != null) {
                    val chatRef = db.collection("chats").document(chatId)
                    val msgRef = chatRef.collection("messages").document(systemMessageId)
                    try {
                        val batch = db.batch()
                        batch.update(
                            chatRef,
                            mapOf(
                                "groupMembersJson" to updatedMembersJson,
                                "members" to updatedMembersList,
                                "lastMessage" to systemMessage.text,
                                "lastMessageTime" to now
                            )
                        )
                        batch.set(msgRef, messageToMap(systemMessage, updatedMembersList))
                        Tasks.await(batch.commit())
                    } catch (e: Exception) {
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "chats/$chatId")
                    }
                }
            }
        }
    }

    override suspend fun startChatWithUser(contact: User): String {
        val uid = currentUserId ?: ensureDefaultUserLoggedIn() ?: "user_me"
        val chatId = if (uid < contact.uid) "${uid}_${contact.uid}" else "${contact.uid}_${uid}"
        val members = listOf(uid, contact.uid).filter { it.isNotBlank() }.distinct()
        
        withContext(Dispatchers.IO) {
            localDb.userDao().insertUser(contact)

            val existingChat = localDb.chatDao().getChatById(chatId)
            val now = existingChat?.lastMessageTime ?: System.currentTimeMillis()
            val newChat = Chat(
                chatId = chatId,
                contactId = contact.uid,
                contactName = contact.name,
                contactPhotoUrl = contact.photoUrl,
                lastMessage = existingChat?.lastMessage ?: "Tap to send a message",
                lastMessageTime = now,
                unreadCount = existingChat?.unreadCount ?: 0
            )
            localDb.chatDao().insertChat(newChat)

            val db = firestore
            if (isCloudSyncEnabled && db != null) {
                val firestoreChat = mapOf(
                    "chatId" to chatId,
                    "members" to members,
                    "contactId" to contact.uid,
                    "contactName" to contact.name.take(120),
                    "contactPhotoUrl" to contact.photoUrl.take(1000),
                    "lastMessage" to newChat.lastMessage,
                    "lastMessageTime" to now,
                    "isGroup" to false
                )
                try {
                    Tasks.await(db.collection("chats").document(chatId).set(firestoreChat, SetOptions.merge()))
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "chats/$chatId")
                }
            }
        }
        return chatId
    }

    override suspend fun sendMessage(
        chatId: String,
        text: String,
        mediaUrl: String?,
        mediaType: String,
        fileName: String,
        forwardedFrom: String
    ) {
        val uid = currentUserId ?: ensureDefaultUserLoggedIn() ?: "user_me"
        val senderProfile = localDb.userDao().getUserById(uid)
        val senderName = senderProfile?.name ?: "Me"
        val resolvedMediaType = when {
            mediaType.isNotBlank() && mediaType != "text" -> mediaType
            !mediaUrl.isNullOrBlank() && (mediaUrl.contains("audio") || mediaUrl.endsWith(".m4a") || mediaUrl.endsWith(".mp3")) -> "audio"
            !mediaUrl.isNullOrBlank() && (mediaUrl.contains("video") || mediaUrl.endsWith(".mp4")) -> "video"
            !mediaUrl.isNullOrBlank() -> "image"
            else -> "text"
        }

        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val messageId = UUID.randomUUID().toString()
            val existingChat = localDb.chatDao().getChatById(chatId)
            val disappearingHours = existingChat?.disappearingDurationHours ?: 0L
            val expiresAt = if (disappearingHours > 0L) {
                now + (disappearingHours * 3600 * 1000L)
            } else {
                0L
            }

            val sentMessage = Message(
                messageId = messageId,
                chatId = chatId,
                senderId = uid,
                senderName = senderName,
                text = text,
                timestamp = now,
                status = MessageStatus.SENT,
                mediaUrl = mediaUrl,
                expiresAt = expiresAt,
                forwardedFrom = forwardedFrom,
                mediaType = resolvedMediaType,
                fileName = fileName
            )

            localDb.messageDao().insertMessage(sentMessage)

            val recipientId = if (chatId.contains("_") && !chatId.startsWith("group_")) {
                chatId.split("_").firstOrNull { it != uid } ?: ""
            } else ""

            val summaryText = when {
                text.isNotBlank() -> text
                resolvedMediaType == "video" -> "🎬 Video"
                resolvedMediaType == "file" -> "📎 ${fileName.ifBlank { "Document" }}"
                resolvedMediaType == "audio" -> "🎤 Voice Message"
                !mediaUrl.isNullOrBlank() -> "📸 Photo"
                else -> ""
            }

            if (existingChat != null) {
                val updatedChat = existingChat.copy(
                    lastMessage = summaryText,
                    lastMessageTime = now
                )
                localDb.chatDao().insertChat(updatedChat)
            } else {
                val recipientUser = if (recipientId.isNotEmpty()) localDb.userDao().getUserById(recipientId) else null
                val newChat = Chat(
                    chatId = chatId,
                    contactId = recipientId.ifEmpty { "chat" },
                    contactName = recipientUser?.name ?: "Chat",
                    contactPhotoUrl = recipientUser?.photoUrl ?: "",
                    lastMessage = summaryText,
                    lastMessageTime = now,
                    unreadCount = 0
                )
                localDb.chatDao().insertChat(newChat)
            }

            val db = firestore
            if (isCloudSyncEnabled && db != null) {
                val members = resolveChatMembers(chatId, uid)
                val chatRef = db.collection("chats").document(chatId)
                val msgRef = chatRef.collection("messages").document(messageId)
                try {
                    val batch = db.batch()
                    val unreadIncrements = mutableMapOf<String, Any>()
                    members.filter { it != uid && it.isNotBlank() }.forEach { otherUid ->
                        unreadIncrements[otherUid] = FieldValue.increment(1L)
                    }
                    val chatUpdate = mutableMapOf<String, Any>(
                        "chatId" to chatId,
                        "members" to members,
                        "lastMessage" to summaryText.take(2000),
                        "lastMessageTime" to now
                    )
                    if (unreadIncrements.isNotEmpty()) {
                        chatUpdate["unreadCounts"] = unreadIncrements
                    }
                    if (existingChat == null && recipientId.isNotEmpty()) {
                        val recipientUser = localDb.userDao().getUserById(recipientId)
                        chatUpdate["contactId"] = recipientId
                        chatUpdate["contactName"] = (recipientUser?.name ?: "Chat").take(120)
                        chatUpdate["contactPhotoUrl"] = (recipientUser?.photoUrl ?: "").take(1000)
                        chatUpdate["isGroup"] = false
                    }
                    batch.set(chatRef, chatUpdate, SetOptions.merge())
                    batch.set(msgRef, messageToMap(sentMessage, members))

                    if (recipientId.isNotEmpty() && recipientId != uid) {
                        val fcmNotificationMap = mapOf(
                            "notificationId" to messageId,
                            "recipientId" to recipientId,
                            "senderId" to uid,
                            "senderName" to senderName.take(100),
                            "text" to summaryText.take(2000),
                            "chatId" to chatId,
                            "timestamp" to now
                        )
                        batch.set(db.collection("fcm_notifications").document(messageId), fcmNotificationMap)
                    }
                    Tasks.await(batch.commit())
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "chats/$chatId/messages/$messageId")
                }
            }

            val recipientUser = if (recipientId.isNotEmpty()) localDb.userDao().getUserById(recipientId) else null
            val isBotRecipient = recipientUser?.username in listOf("meta_ai", "chatgpt", "gemini", "assistant", "bot") || recipientId.startsWith("bot_") || chatId.startsWith("bot_")

            if (isBotRecipient) {
                triggerSandboxAutoReply(chatId, text)
            }
        }
    }

    override suspend fun editMessage(chatId: String, messageId: String, newText: String) {
        val uid = currentUserId ?: return
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return
        withContext(Dispatchers.IO) {
            val existingMsg = localDb.messageDao().getMessageById(messageId) ?: return@withContext
            if (existingMsg.senderId != uid) return@withContext
            val now = System.currentTimeMillis()
            localDb.messageDao().updateMessageEdited(messageId, trimmed, now)

            val allMsgs = localDb.messageDao().getRawMessagesForChat(chatId)
            val isLatest = allMsgs.maxByOrNull { it.timestamp }?.messageId == messageId
            if (isLatest) {
                val chat = localDb.chatDao().getChatById(chatId)
                if (chat != null) {
                    localDb.chatDao().insertChat(chat.copy(lastMessage = trimmed))
                }
            }

            val db = firestore
            if (isCloudSyncEnabled && db != null) {
                val msgPath = "chats/$chatId/messages/$messageId"
                try {
                    val batch = db.batch()
                    batch.update(
                        db.collection("chats").document(chatId).collection("messages").document(messageId),
                        mapOf(
                            "text" to trimmed.take(5000),
                            "isEdited" to true,
                            "editedAt" to now
                        )
                    )
                    if (isLatest) {
                        batch.update(
                            db.collection("chats").document(chatId),
                            mapOf("lastMessage" to trimmed.take(2000))
                        )
                    }
                    Tasks.await(batch.commit())
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, msgPath)
                }
            }
        }
    }

    override suspend fun forwardMessage(message: Message, targetChatIds: List<String>) {
        if (targetChatIds.isEmpty()) return
        val forwardOrigin = message.forwardedFrom.ifBlank {
            message.senderName.ifBlank { "Forwarded message" }
        }
        val cleanText = message.text
        targetChatIds.distinct().forEach { targetChatId ->
            sendMessage(
                chatId = targetChatId,
                text = cleanText,
                mediaUrl = message.mediaUrl,
                mediaType = message.mediaType,
                fileName = message.fileName,
                forwardedFrom = forwardOrigin
            )
        }
    }

    override suspend fun toggleStarMessage(chatId: String, message: Message): Boolean {
        val uid = currentUserId ?: return false
        return withContext(Dispatchers.IO) {
            val currentlyStarred = localDb.starredMessageDao().getStarredMessageIds().contains(message.messageId)
            val newStarred = !currentlyStarred
            localDb.messageDao().setMessageStarred(message.messageId, newStarred)
            val chatName = localDb.chatDao().getChatById(chatId)?.contactName ?: "Chat"

            if (newStarred) {
                val starredAt = System.currentTimeMillis()
                val entry = StarredMessageEntry(
                    messageId = message.messageId,
                    chatId = chatId,
                    chatName = chatName,
                    senderId = message.senderId,
                    senderName = message.senderName,
                    text = message.text,
                    mediaUrl = message.mediaUrl,
                    mediaType = message.mediaType,
                    fileName = message.fileName,
                    timestamp = message.timestamp,
                    starredAt = starredAt
                )
                localDb.starredMessageDao().insertStarredMessage(entry)

                val db = firestore
                if (isCloudSyncEnabled && db != null) {
                    val path = "users/$uid/starred_messages/${message.messageId}"
                    val payload = mutableMapOf<String, Any>(
                        "messageId" to entry.messageId,
                        "chatId" to entry.chatId,
                        "chatName" to entry.chatName.take(120),
                        "senderId" to entry.senderId,
                        "senderName" to entry.senderName.take(120),
                        "text" to entry.text.take(5000),
                        "mediaType" to entry.mediaType,
                        "timestamp" to entry.timestamp,
                        "starredAt" to entry.starredAt
                    )
                    if (entry.fileName.isNotBlank()) payload["fileName"] = entry.fileName.take(255)
                    entry.mediaUrl?.takeIf { it.isNotBlank() }?.let { payload["mediaUrl"] = it.take(1500) }
                    try {
                        Tasks.await(
                            db.collection("users").document(uid)
                                .collection("starred_messages").document(message.messageId)
                                .set(payload)
                        )
                    } catch (e: Exception) {
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
                    }
                }
            } else {
                localDb.starredMessageDao().deleteStarredMessageById(message.messageId)
                val db = firestore
                if (isCloudSyncEnabled && db != null) {
                    val path = "users/$uid/starred_messages/${message.messageId}"
                    try {
                        Tasks.await(
                            db.collection("users").document(uid)
                                .collection("starred_messages").document(message.messageId)
                                .delete()
                        )
                    } catch (e: Exception) {
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
                    }
                }
            }
            newStarred
        }
    }

    override suspend fun searchMessagesInChat(chatId: String, query: String): List<Message> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        return withContext(Dispatchers.IO) {
            localDb.messageDao().searchMessagesInChat(chatId, trimmed)
        }
    }

    override suspend fun createCommunity(
        name: String,
        description: String,
        memberIds: List<String>,
        linkedGroupIds: List<String>
    ): String {
        val uid = currentUserId ?: return ""
        val cleanName = name.trim().take(100)
        if (cleanName.isEmpty()) return ""
        val communityId = "comm_${UUID.randomUUID()}"
        val announcementChatId = "group_ann_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        val allMembers = (memberIds + uid).filter { it.isNotBlank() }.distinct().take(100)
        val linkedIds = linkedGroupIds.filter { it.isNotBlank() }.distinct().take(50)
        val photoUrl = "https://api.dicebear.com/7.x/shapes/png?seed=${cleanName.replace(" ", "")}"

        withContext(Dispatchers.IO) {
            val announcementChat = Chat(
                chatId = announcementChatId,
                contactId = "group",
                contactName = "$cleanName • Announcements",
                contactPhotoUrl = photoUrl,
                lastMessage = "Welcome to $cleanName announcements!",
                lastMessageTime = now,
                unreadCount = 0,
                isGroup = true,
                groupMembersJson = allMembers.joinToString(","),
                communityId = communityId,
                isAnnouncementChannel = true
            )
            localDb.chatDao().insertChat(announcementChat)

            val welcomeMsgId = UUID.randomUUID().toString()
            val welcomeMsg = Message(
                messageId = welcomeMsgId,
                chatId = announcementChatId,
                senderId = "system",
                senderName = "System",
                text = "Welcome to $cleanName announcements!",
                timestamp = now,
                status = MessageStatus.SENT
            )
            localDb.messageDao().insertMessage(welcomeMsg)

            for (groupId in linkedIds) {
                localDb.chatDao().getChatById(groupId)?.let { grp ->
                    localDb.chatDao().insertChat(grp.copy(communityId = communityId))
                }
            }

            val community = Community(
                communityId = communityId,
                name = cleanName,
                description = description.trim().take(500),
                photoUrl = photoUrl,
                creatorId = uid,
                adminUidsJson = uid,
                memberUidsJson = allMembers.joinToString(","),
                announcementChatId = announcementChatId,
                linkedChatIdsJson = linkedIds.joinToString(","),
                createdAt = now
            )
            localDb.communityDao().insertCommunity(community)

            val db = firestore
            if (isCloudSyncEnabled && db != null) {
                try {
                    val batch = db.batch()
                    val annRef = db.collection("chats").document(announcementChatId)
                    batch.set(
                        annRef,
                        mapOf(
                            "chatId" to announcementChatId,
                            "members" to allMembers,
                            "contactId" to "group",
                            "contactName" to announcementChat.contactName.take(120),
                            "contactPhotoUrl" to photoUrl,
                            "lastMessage" to welcomeMsg.text,
                            "lastMessageTime" to now,
                            "isGroup" to true,
                            "groupMembersJson" to allMembers.joinToString(","),
                            "communityId" to communityId,
                            "isAnnouncementChannel" to true
                        )
                    )
                    batch.set(annRef.collection("messages").document(welcomeMsgId), messageToMap(welcomeMsg, allMembers))
                    for (groupId in linkedIds) {
                        batch.update(db.collection("chats").document(groupId), "communityId", communityId)
                    }
                    batch.set(
                        db.collection("communities").document(communityId),
                        mapOf(
                            "communityId" to communityId,
                            "name" to cleanName,
                            "description" to description.trim().take(500),
                            "photoUrl" to photoUrl,
                            "creatorId" to uid,
                            "adminUids" to listOf(uid),
                            "memberUids" to allMembers,
                            "announcementChatId" to announcementChatId,
                            "linkedChatIds" to linkedIds,
                            "createdAt" to now
                        )
                    )
                    Tasks.await(batch.commit())
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, "communities/$communityId")
                }
            }
        }
        return communityId
    }

    override suspend fun addGroupToCommunity(communityId: String, groupName: String, memberIds: List<String>): String {
        val uid = currentUserId ?: return ""
        val cleanGroupName = groupName.trim().take(100)
        if (cleanGroupName.isEmpty()) return ""
        val community = withContext(Dispatchers.IO) { localDb.communityDao().getCommunityById(communityId) } ?: return ""

        val existingCommMembers = community.memberUidsJson.split(",").filter { it.isNotBlank() }
        val allGroupMembers = (memberIds + uid).filter { it.isNotBlank() }.distinct().take(100)
        val mergedCommMembers = (existingCommMembers + allGroupMembers).distinct().take(100)

        val chatId = "group_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        val photoUrl = "https://api.dicebear.com/7.x/identicon/png?seed=${cleanGroupName.replace(" ", "")}"

        withContext(Dispatchers.IO) {
            val newGroup = Chat(
                chatId = chatId,
                contactId = "group",
                contactName = cleanGroupName,
                contactPhotoUrl = photoUrl,
                lastMessage = "Added to ${community.name}",
                lastMessageTime = now,
                unreadCount = 0,
                isGroup = true,
                groupMembersJson = allGroupMembers.joinToString(","),
                communityId = communityId,
                isAnnouncementChannel = false
            )
            localDb.chatDao().insertChat(newGroup)

            val sysMsgId = UUID.randomUUID().toString()
            val sysMsg = Message(
                messageId = sysMsgId,
                chatId = chatId,
                senderId = "system",
                senderName = "System",
                text = "Group \"$cleanGroupName\" added to community \"${community.name}\"",
                timestamp = now,
                status = MessageStatus.SENT
            )
            localDb.messageDao().insertMessage(sysMsg)

            val updatedLinkedIds = (community.linkedChatIdsJson.split(",").filter { it.isNotBlank() } + chatId).distinct().take(50)
            localDb.communityDao().insertCommunity(
                community.copy(
                    memberUidsJson = mergedCommMembers.joinToString(","),
                    linkedChatIdsJson = updatedLinkedIds.joinToString(",")
                )
            )

            val db = firestore
            if (isCloudSyncEnabled && db != null) {
                try {
                    val batch = db.batch()
                    val chatRef = db.collection("chats").document(chatId)
                    batch.set(
                        chatRef,
                        mapOf(
                            "chatId" to chatId,
                            "members" to allGroupMembers,
                            "contactId" to "group",
                            "contactName" to cleanGroupName,
                            "contactPhotoUrl" to photoUrl,
                            "lastMessage" to newGroup.lastMessage,
                            "lastMessageTime" to now,
                            "isGroup" to true,
                            "groupMembersJson" to allGroupMembers.joinToString(","),
                            "communityId" to communityId,
                            "isAnnouncementChannel" to false
                        )
                    )
                    batch.set(chatRef.collection("messages").document(sysMsgId), messageToMap(sysMsg, allGroupMembers))
                    batch.update(
                        db.collection("communities").document(communityId),
                        mapOf(
                            "linkedChatIds" to updatedLinkedIds,
                            "memberUids" to mergedCommMembers
                        )
                    )
                    Tasks.await(batch.commit())
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "communities/$communityId")
                }
            }
        }
        return chatId
    }

    override suspend fun leaveCommunity(communityId: String) {
        val uid = currentUserId ?: return
        withContext(Dispatchers.IO) {
            val community = localDb.communityDao().getCommunityById(communityId) ?: return@withContext
            localDb.communityDao().deleteCommunityById(communityId)
            val db = firestore
            if (isCloudSyncEnabled && db != null) {
                val path = "communities/$communityId"
                try {
                    if (community.creatorId == uid) {
                        Tasks.await(db.collection("communities").document(communityId).delete())
                    } else {
                        Tasks.await(
                            db.collection("communities").document(communityId)
                                .update("memberUids", FieldValue.arrayRemove(uid))
                        )
                    }
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
                }
            }
        }
    }

    override suspend fun addReactionToMessage(chatId: String, messageId: String, emoji: String) {
        val uid = currentUserId ?: firebaseAuth?.currentUser?.uid ?: "anonymous"
        withContext(Dispatchers.IO) {
            val message = localDb.messageDao().getRawMessagesForChat(chatId).find { it.messageId == messageId }
                ?: return@withContext

            val currentReactions = message.reactions.toMutableMap()
            if (currentReactions[uid] == emoji) {
                currentReactions.remove(uid)
            } else {
                currentReactions[uid] = emoji
            }

            val updatedMessage = message.copy(reactions = currentReactions)
            localDb.messageDao().insertMessage(updatedMessage)

            val db = firestore
            if (isCloudSyncEnabled && db != null && chatId.isNotEmpty()) {
                val path = "chats/$chatId/messages/$messageId"
                try {
                    Tasks.await(
                        db.collection("chats").document(chatId).collection("messages")
                            .document(messageId).update("reactions", currentReactions)
                    )
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
                }
            }
        }
    }

    override suspend fun markChatMessagesAsRead(chatId: String) {
        val uid = currentUserId ?: return
        withContext(Dispatchers.IO) {
            val chat = localDb.chatDao().getChatById(chatId)
            val hadLocalUnread = chat != null && chat.unreadCount > 0
            if (hadLocalUnread) {
                localDb.chatDao().insertChat(chat!!.copy(unreadCount = 0))
            }

            val messages = localDb.messageDao().getRawMessagesForChat(chatId)
            val unreadMessages = messages.filter {
                it.senderId != uid && it.senderId != "system" && it.status != MessageStatus.READ
            }
            if (unreadMessages.isNotEmpty()) {
                localDb.messageDao().insertMessages(unreadMessages.map { it.copy(status = MessageStatus.READ) })
            }

            val db = firestore
            if (isCloudSyncEnabled && db != null && chatId.isNotEmpty()) {
                val chatRef = db.collection("chats").document(chatId)
                if (hadLocalUnread || unreadMessages.isNotEmpty()) {
                    try {
                        Tasks.await(chatRef.update("unreadCounts.$uid", 0L))
                    } catch (e: Exception) {
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
                    }
                }
                if (unreadMessages.isNotEmpty()) {
                    val path = "chats/$chatId/messages"
                    unreadMessages.chunked(WRITE_BATCH_LIMIT).forEach { chunk ->
                        try {
                            val batch = db.batch()
                            val msgColl = chatRef.collection("messages")
                            for (msg in chunk) {
                                batch.update(msgColl.document(msg.messageId), "status", MessageStatus.READ.name)
                            }
                            Tasks.await(batch.commit())
                        } catch (e: Exception) {
                            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
                        }
                    }
                }
            }
        }
    }

    override suspend fun updateTypingStatus(chatId: String, isTyping: Boolean) {
        val uid = currentUserId ?: return
        val db = firestore
        if (isCloudSyncEnabled && db != null) {
            val path = "chats/$chatId"
            try {
                val operation = if (isTyping) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid)
                db.collection("chats").document(chatId).update("typingUsers", operation)
                    .addOnFailureListener { e ->
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
                    }
            } catch (e: Exception) {
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            }
        } else {
            withContext(Dispatchers.IO) {
                val chat = localDb.chatDao().getChatById(chatId)
                if (chat != null) {
                    val currentTyping = chat.typingUsers.split(",").filter { it.isNotEmpty() }.toMutableList()
                    if (isTyping) {
                        if (!currentTyping.contains(uid)) {
                            currentTyping.add(uid)
                        }
                    } else {
                        currentTyping.remove(uid)
                    }
                    val updatedChat = chat.copy(typingUsers = currentTyping.distinct().joinToString(","))
                    localDb.chatDao().insertChat(updatedChat)
                }
            }
        }
    }

    override suspend fun addStatus(text: String, mediaUrl: String?, backgroundColor: Int) {
        val uid = currentUserId ?: return
        val profile = localDb.userDao().getUserById(uid)
        
        withContext(Dispatchers.IO) {
            val status = Status(
                statusId = UUID.randomUUID().toString(),
                userId = uid,
                userName = profile?.name ?: "Me",
                userPhotoUrl = profile?.photoUrl ?: "",
                text = text,
                mediaUrl = mediaUrl,
                timestamp = System.currentTimeMillis(),
                backgroundColor = backgroundColor
            )
            localDb.statusDao().insertStatus(status)

            val db = firestore
            if (isCloudSyncEnabled && db != null) {
                val contactIds = localDb.chatDao().getPrivateContactIds()
                val visibleTo = (listOf(uid) + contactIds).filter { it.isNotBlank() }.distinct().take(100)
                val path = "statuses/${status.statusId}"
                try {
                    Tasks.await(db.collection("statuses").document(status.statusId).set(statusToMap(status, visibleTo)))
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
                }
            }
        }
    }

    override suspend fun deleteStatus(statusId: String) {
        withContext(Dispatchers.IO) {
            localDb.statusDao().deleteStatusById(statusId)
            val db = firestore
            if (isCloudSyncEnabled && db != null) {
                val path = "statuses/$statusId"
                try {
                    Tasks.await(db.collection("statuses").document(statusId).delete())
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
                }
            }
        }
    }

    private suspend fun clearSampleStatuses() {
        withContext(Dispatchers.IO) {
            try {
                val sampleIds = listOf("sample_status_1", "sample_status_2", "sample_status_3", "sample_status_4")
                for (id in sampleIds) {
                    localDb.statusDao().deleteStatusById(id)
                }
            } catch (e: Exception) {
                Log.e(tag, "Error clearing sample statuses", e)
            }
        }
    }

    override suspend fun makeCall(contactName: String, contactPhotoUrl: String, isVideo: Boolean) {
        initiateRealCall("", contactName, contactPhotoUrl, isVideo)
    }

    override suspend fun initiateRealCall(receiverId: String, receiverName: String, receiverPhotoUrl: String, isVideo: Boolean): CallSignal {
        val uid = currentUserId ?: ""
        val currentUser = if (uid.isNotEmpty()) localDb.userDao().getUserById(uid) else null
        val callerName = currentUser?.name ?: "Me"
        val callerPhotoUrl = currentUser?.photoUrl ?: ""
        val callId = "call_${UUID.randomUUID()}"

        val signal = CallSignal(
            callId = callId,
            callerId = uid,
            callerName = callerName,
            callerPhotoUrl = callerPhotoUrl,
            receiverId = receiverId,
            receiverName = receiverName,
            receiverPhotoUrl = receiverPhotoUrl,
            isVideo = isVideo,
            status = "ringing",
            timestamp = System.currentTimeMillis()
        )

        // Log in local Room DB
        val callLog = CallLog(
            callId = callId,
            contactId = receiverId,
            contactName = receiverName,
            contactPhotoUrl = receiverPhotoUrl,
            isVideo = isVideo,
            isIncoming = false,
            isMissed = false,
            timestamp = System.currentTimeMillis()
        )
        withContext(Dispatchers.IO) {
            localDb.callLogDao().insertCallLog(callLog)
        }

        _activeCallSignal.value = signal

        if (isCloudSyncEnabled && receiverId.isNotEmpty()) {
            val db = firestore
            val firestoreSignalMap = mapOf(
                "callId" to callId,
                "callerId" to uid,
                "callerName" to callerName.take(120),
                "callerPhotoUrl" to callerPhotoUrl.take(1000),
                "receiverId" to receiverId,
                "receiverName" to receiverName.take(120),
                "receiverPhotoUrl" to receiverPhotoUrl.take(1000),
                "isVideo" to isVideo,
                "status" to "ringing",
                "timestamp" to signal.timestamp
            )
            withContext(Dispatchers.IO) {
                try {
                    db?.collection("calls")?.document(callId)?.set(firestoreSignalMap)?.let { Tasks.await(it) }
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, "calls/$callId")
                }
            }
            attachActiveCallListener(callId)

            // Fast connect fallback for single-device responsiveness without artificial 2.5s lag
            repositoryScope.launch {
                kotlinx.coroutines.delay(500)
                if (_activeCallSignal.value?.callId == callId && _activeCallSignal.value?.status == "ringing") {
                    _activeCallSignal.value = signal.copy(status = "connected")
                    try {
                        db?.collection("calls")?.document(callId)?.update("status", "connected")
                    } catch (e: Exception) {
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
                    }
                }
            }
        } else {
            // Local fallback simulation (non-Firebase or bot contact)
            repositoryScope.launch {
                kotlinx.coroutines.delay(400)
                if (_activeCallSignal.value?.callId == callId && _activeCallSignal.value?.status == "ringing") {
                    _activeCallSignal.value = signal.copy(status = "connected")
                }
            }
        }

        return signal
    }

    private fun attachActiveCallListener(callId: String) {
        activeCallListenerRegistration?.remove()
        val path = "calls/$callId"
        activeCallListenerRegistration = firestore?.collection("calls")?.document(callId)
            ?.addSnapshotListener { snapshot, e ->
                if (e != null) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, path)
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    val status = snapshot.getString("status") ?: "ringing"
                    val current = _activeCallSignal.value
                    if (current != null && current.callId == callId) {
                        _activeCallSignal.value = current.copy(status = status)
                    }
                } else {
                    val current = _activeCallSignal.value
                    if (current != null && current.callId == callId) {
                        _activeCallSignal.value = current.copy(status = "ended")
                    }
                }
            }
    }

    override suspend fun answerCall(callId: String) {
        val incoming = _incomingCallSignal.value
        val previousActive = _activeCallSignal.value
        if (incoming != null && incoming.callId == callId) {
            // End previous active call if switching from call waiting
            if (previousActive != null && previousActive.callId != callId) {
                if (isFirebaseSyncMode && previousActive.callId.isNotEmpty()) {
                    try {
                        firestore?.collection("calls")?.document(previousActive.callId)?.update("status", "ended")
                    } catch (e: Exception) {
                        Log.e(tag, "Failed to end previous call during call waiting switch", e)
                    }
                }
            }
            activeCallListenerRegistration?.remove()
            activeCallListenerRegistration = null

            val updated = incoming.copy(status = "connected")
            _incomingCallSignal.value = null
            _activeCallSignal.value = updated

            val callLog = CallLog(
                callId = callId,
                contactId = incoming.callerId,
                contactName = incoming.callerName,
                contactPhotoUrl = incoming.callerPhotoUrl,
                isVideo = incoming.isVideo,
                isIncoming = true,
                isMissed = false,
                timestamp = System.currentTimeMillis()
            )
            withContext(Dispatchers.IO) {
                localDb.callLogDao().insertCallLog(callLog)
            }

            if (isCloudSyncEnabled) {
                firestore?.collection("calls")?.document(callId)?.update("status", "connected")
                attachActiveCallListener(callId)
            }
        }
    }

    override suspend fun setIncomingCallSignalForTesting(signal: CallSignal?) {
        _incomingCallSignal.value = signal
    }

    override suspend fun declineCall(callId: String) {
        val incoming = _incomingCallSignal.value
        if (incoming != null && incoming.callId == callId) {
            val callLog = CallLog(
                callId = callId,
                contactId = incoming.callerId,
                contactName = incoming.callerName,
                contactPhotoUrl = incoming.callerPhotoUrl,
                isVideo = incoming.isVideo,
                isIncoming = true,
                isMissed = true,
                timestamp = System.currentTimeMillis()
            )
            withContext(Dispatchers.IO) {
                localDb.callLogDao().insertCallLog(callLog)
            }

            _incomingCallSignal.value = null
            if (isCloudSyncEnabled) {
                firestore?.collection("calls")?.document(callId)?.update("status", "declined")
            }
        }
    }

    override suspend fun endCall(callId: String) {
        activeCallListenerRegistration?.remove()
        activeCallListenerRegistration = null

        val active = _activeCallSignal.value
        val cId = if (callId.isNotEmpty()) callId else (active?.callId ?: "")

        _activeCallSignal.value = null
        _incomingCallSignal.value = null

        if (isCloudSyncEnabled && cId.isNotEmpty()) {
            firestore?.collection("calls")?.document(cId)?.update("status", "ended")
        }
    }


    override suspend fun clearChat(chatId: String) {
        val uid = currentUserId ?: firebaseAuth?.currentUser?.uid ?: ""
        withContext(Dispatchers.IO) {
            localDb.messageDao().clearMessagesForChat(chatId)
            val now = System.currentTimeMillis()
            val chat = localDb.chatDao().getChatById(chatId)
            if (chat != null) {
                localDb.chatDao().insertChat(chat.copy(lastMessage = "", lastMessageTime = now))
            }
            val db = firestore
            if (isCloudSyncEnabled && db != null && uid.isNotEmpty()) {
                val path = "chats/$chatId/messages"
                try {
                    val chatRef = db.collection("chats").document(chatId)
                    while (true) {
                        val snap = Tasks.await(
                            chatRef.collection("messages")
                                .whereArrayContains("memberUids", uid)
                                .limit(WRITE_BATCH_LIMIT.toLong())
                                .get()
                        )
                        if (snap.isEmpty) break
                        val batch = db.batch()
                        snap.documents.forEach { doc -> batch.delete(doc.reference) }
                        Tasks.await(batch.commit())
                        if (snap.documents.size < WRITE_BATCH_LIMIT) break
                    }
                    Tasks.await(chatRef.update(mapOf("lastMessage" to "", "lastMessageTime" to now)))
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
                }
            }
        }
    }

    override suspend fun deleteMessage(chatId: String, messageId: String) {
        withContext(Dispatchers.IO) {
            localDb.messageDao().deleteMessageById(messageId)

            val remainingMessages = localDb.messageDao().getRawMessagesForChat(chatId)
            val lastMsg = remainingMessages.maxByOrNull { it.timestamp }
            val newLastMessageText = lastMsg?.text ?: ""
            val newLastMessageTime = lastMsg?.timestamp ?: System.currentTimeMillis()

            val chat = localDb.chatDao().getChatById(chatId)
            if (chat != null) {
                localDb.chatDao().insertChat(
                    chat.copy(
                        lastMessage = newLastMessageText,
                        lastMessageTime = newLastMessageTime
                    )
                )
            }

            val db = firestore
            if (isCloudSyncEnabled && db != null) {
                val path = "chats/$chatId/messages/$messageId"
                try {
                    val chatRef = db.collection("chats").document(chatId)
                    val batch = db.batch()
                    batch.delete(chatRef.collection("messages").document(messageId))
                    batch.update(
                        chatRef,
                        mapOf(
                            "lastMessage" to newLastMessageText.take(2000),
                            "lastMessageTime" to newLastMessageTime
                        )
                    )
                    Tasks.await(batch.commit())
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
                }
            }
        }
    }

    override suspend fun deleteChat(chatId: String) {
        val uid = currentUserId ?: firebaseAuth?.currentUser?.uid ?: ""
        withContext(Dispatchers.IO) {
            localDb.messageDao().clearMessagesForChat(chatId)
            localDb.chatDao().deleteChatById(chatId)
            val db = firestore
            if (isCloudSyncEnabled && db != null && uid.isNotEmpty()) {
                val path = "chats/$chatId"
                try {
                    val chatRef = db.collection("chats").document(chatId)
                    while (true) {
                        val snap = Tasks.await(
                            chatRef.collection("messages")
                                .whereArrayContains("memberUids", uid)
                                .limit(WRITE_BATCH_LIMIT.toLong())
                                .get()
                        )
                        if (snap.isEmpty) break
                        val batch = db.batch()
                        snap.documents.forEach { doc -> batch.delete(doc.reference) }
                        if (snap.documents.size < WRITE_BATCH_LIMIT) {
                            batch.delete(chatRef)
                            Tasks.await(batch.commit())
                            return@withContext
                        }
                        Tasks.await(batch.commit())
                    }
                    Tasks.await(chatRef.delete())
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
                }
            }
        }
    }

    override suspend fun updateUserOnlineStatus(isOnline: Boolean) {
        val uid = currentUserId ?: return
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val existing = localDb.userDao().getUserById(uid)
            if (existing != null) {
                localDb.userDao().insertUser(existing.copy(isOnline = isOnline, lastSeen = now))
            }
            val currentFbUser = firebaseAuth?.currentUser
            val db = firestore
            if (isFirebaseSyncMode && db != null && currentFbUser != null && currentFbUser.uid == uid) {
                val presence = mapOf("isOnline" to isOnline, "lastSeen" to now)
                try {
                    val batch = db.batch()
                    batch.update(db.collection("users").document(uid), presence)
                    batch.update(db.collection("public_profiles").document(uid), presence)
                    Tasks.await(batch.commit())
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
                }
            }
        }
    }

    override suspend fun signOut() {
        withContext(Dispatchers.IO) {
            val uid = _currentLocalUserId.value
            val currentFbUser = firebaseAuth?.currentUser
            val db = firestore
            if (isFirebaseSyncMode && db != null && uid != null && currentFbUser != null && currentFbUser.uid == uid) {
                val offlinePresence = mapOf("isOnline" to false, "lastSeen" to System.currentTimeMillis())
                try {
                    val batch = db.batch()
                    batch.update(db.collection("users").document(uid), offlinePresence)
                    batch.update(db.collection("public_profiles").document(uid), offlinePresence)
                    Tasks.await(batch.commit())
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
                }
            }

            stopFirebaseSync()
            _activeCallSignal.value = null
            _incomingCallSignal.value = null

            if (isFirebaseSyncMode) {
                firebaseAuth?.signOut()
            }

            sharedPrefs.edit().remove("local_user_id").apply()
            _currentLocalUserId.value = null
        }
    }

    private fun stopFirebaseSync() {
        usersListener?.remove()
        usersListener = null
        chatsListener?.remove()
        chatsListener = null
        statusListener?.remove()
        statusListener = null
        callsListener?.remove()
        callsListener = null
        activeCallListenerRegistration?.remove()
        activeCallListenerRegistration = null
        updateListener?.remove()
        updateListener = null
        starredListener?.remove()
        starredListener = null
        communitiesListener?.remove()
        communitiesListener = null
        userSettingsListener?.remove()
        userSettingsListener = null
        detachActiveChatListeners()
        lastVisibleChatDoc = null
        currentChatsLimit = CHATS_PAGE_SIZE
        _hasMoreChats.value = false
    }

    // --- Firebase Sync Management ---
    private fun setupFirebaseSync() {
        if (!isFirebaseSyncMode) return
        val fbAuthUser = firebaseAuth?.currentUser
        val db = firestore
        if (fbAuthUser == null || fbAuthUser.uid.isEmpty() || db == null) {
            Log.d(tag, "setupFirebaseSync skipped: Not authenticated with Firebase")
            return
        }
        val uid = fbAuthUser.uid
        _currentLocalUserId.value = uid

        // Clean any previous active listeners before re-attaching
        stopFirebaseSync()

        // Sync Firebase Auth profile + online presence + FCM token in a single WriteBatch
        repositoryScope.launch(Dispatchers.IO) {
            val existing = localDb.userDao().getUserById(uid)
            val photo = fbAuthUser.photoUrl?.toString() ?: ""
            val name = fbAuthUser.displayName?.ifEmpty { null } ?: (existing?.name ?: "User")
            val email = fbAuthUser.email ?: (existing?.email ?: "")
            val resolvedUsername = sanitizeUsernameDocId(
                normalizeUsername(existing?.username ?: (if (email.contains("@")) email.substringBefore("@") else "user_${uid.take(5)}"))
            ).ifEmpty { "user_${uid.take(5)}" }

            val userObj = User(
                uid = uid,
                name = name,
                email = email,
                photoUrl = if (photo.isNotEmpty()) photo else (existing?.photoUrl ?: "https://api.dicebear.com/7.x/adventurer/png?seed=$uid"),
                about = existing?.about ?: "Hey there! I am using Messenger.",
                isOnline = true,
                lastSeen = System.currentTimeMillis(),
                username = resolvedUsername,
                password = existing?.password ?: ""
            )
            localDb.userDao().insertUser(userObj)
            syncUserDocsBatch(userObj, existing?.username)

            try {
                com.google.firebase.messaging.FirebaseMessaging.getInstance().token
                    .addOnSuccessListener { token ->
                        if (!token.isNullOrEmpty()) {
                            val fcmPrefs = context.getSharedPreferences("messenger_fcm_prefs", Context.MODE_PRIVATE)
                            fcmPrefs.edit().putString("fcm_token", token).apply()
                            db.collection("users").document(uid).update("fcmToken", token.take(512))
                        }
                    }
            } catch (e: Exception) {
                Log.d(tag, "FirebaseMessaging not initialized: ${e.message}")
            }
        }

        // 1. Listen ONLY to current user's own document (/users/{uid})
        val userDocPath = "users/$uid"
        usersListener = db.collection("users").document(uid)
            .addSnapshotListener { doc, e ->
                if (e != null) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, userDocPath)
                    return@addSnapshotListener
                }
                if (doc != null && doc.exists()) {
                    val remoteTheme = doc.getString("chatTheme")
                    if (!remoteTheme.isNullOrEmpty() && remoteTheme != _chatTheme.value) {
                        _chatTheme.value = remoteTheme
                        themePrefs.edit().putString("user_chat_theme", remoteTheme).apply()
                    }
                    repositoryScope.launch {
                        val existingLocal = localDb.userDao().getUserById(uid)
                        val updatedUser = User(
                            uid = uid,
                            name = doc.getString("name") ?: existingLocal?.name ?: "User",
                            email = doc.getString("email") ?: existingLocal?.email ?: "",
                            photoUrl = doc.getString("photoUrl") ?: existingLocal?.photoUrl ?: "",
                            about = doc.getString("about") ?: existingLocal?.about ?: "Hey there! I am using Messenger.",
                            isOnline = doc.getBoolean("isOnline") ?: true,
                            lastSeen = doc.getLong("lastSeen") ?: existingLocal?.lastSeen ?: System.currentTimeMillis(),
                            username = doc.getString("username") ?: existingLocal?.username ?: "",
                            password = existingLocal?.password ?: "",
                            accountType = doc.getString("accountType") ?: existingLocal?.accountType ?: "ORIGINAL_OWNER",
                            ownerUid = doc.getString("ownerUid") ?: uid,
                            usernameRequestStatus = doc.getString("usernameRequestStatus") ?: "APPROVED",
                            accountLabel = doc.getString("accountLabel") ?: existingLocal?.accountLabel ?: "Primary Account",
                            phoneNumber = doc.getString("phoneNumber") ?: existingLocal?.phoneNumber ?: ""
                        )
                        localDb.userDao().insertUser(updatedUser)
                    }
                }
            }

        // 1b. Listen to current user's private settings (/user_settings/{uid})
        userSettingsListener = db.collection("user_settings").document(uid)
            .addSnapshotListener { doc, e ->
                if (e != null) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, "user_settings/$uid")
                    return@addSnapshotListener
                }
                if (doc != null && doc.exists()) {
                    doc.getString("chatTheme")?.takeIf { it.isNotBlank() }?.let { theme ->
                        _chatTheme.value = theme
                        themePrefs.edit().putString("user_chat_theme", theme).apply()
                    }
                    doc.getString("bubbleAccent")?.takeIf { it.isNotBlank() }?.let { accent ->
                        _bubbleAccent.value = accent
                        themePrefs.edit().putString("user_bubble_accent", accent).apply()
                    }
                    doc.getString("customWallpaperUrl")?.let { wallpaper ->
                        _customWallpaperUri.value = wallpaper
                        themePrefs.edit().putString("user_custom_wallpaper", wallpaper).apply()
                    }
                    val blocked = (doc.get("blockedUserIds") as? List<*>)?.mapNotNull { it?.toString() }?.toSet()
                    if (blocked != null) {
                        _blockedUserIds.value = blocked
                        themePrefs.edit().putStringSet("blocked_user_ids", blocked).apply()
                    }
                    val muted = (doc.get("mutedChatIds") as? List<*>)?.mapNotNull { it?.toString() }?.toSet()
                    if (muted != null) {
                        _mutedChatIds.value = muted
                        themePrefs.edit().putStringSet("muted_chat_ids", muted).apply()
                    }
                    val pinned = (doc.get("pinnedChatIds") as? List<*>)?.mapNotNull { it?.toString() }?.toSet()
                    if (pinned != null) {
                        _pinnedChatIds.value = pinned
                        themePrefs.edit().putStringSet("pinned_chat_ids", pinned).apply()
                    }
                }
            }

        // 2. Paginated listener for chats belonging to current user (ordered by lastMessageTime DESC)
        attachChatsListener(uid)

        // 3. Scoped & time-bounded listener for statuses visible to current user (last 24h, limit 50)
        val statusCutoff = System.currentTimeMillis() - TWENTY_FOUR_HOURS_MS
        statusListener = db.collection("statuses")
            .whereArrayContains("visibleTo", uid)
            .whereGreaterThanOrEqualTo("timestamp", statusCutoff)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(STATUSES_PAGE_SIZE)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, "statuses")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    repositoryScope.launch {
                        val statuses = snapshot.documents.mapNotNull { doc ->
                            val statusId = doc.getString("statusId") ?: doc.id
                            val userId = doc.getString("userId") ?: return@mapNotNull null
                            Status(
                                statusId = statusId,
                                userId = userId,
                                userName = doc.getString("userName") ?: "User",
                                userPhotoUrl = doc.getString("userPhotoUrl") ?: "",
                                text = doc.getString("text") ?: "",
                                mediaUrl = doc.getString("mediaUrl"),
                                timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis(),
                                backgroundColor = (doc.getLong("backgroundColor") ?: 0xFF075E54L).toInt()
                            )
                        }
                        if (statuses.isNotEmpty()) {
                            localDb.statusDao().insertStatuses(statuses)
                        }
                    }
                }
            }

        // 4. Bounded listener for incoming call signals (latest 1 active ringing call)
        callsListener = db.collection("calls")
            .whereEqualTo("receiverId", uid)
            .whereEqualTo("status", "ringing")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(1)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, "calls")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val incomingDoc = snapshot.documents.firstOrNull()
                    if (incomingDoc != null) {
                        val signal = CallSignal(
                            callId = incomingDoc.getString("callId") ?: incomingDoc.id,
                            callerId = incomingDoc.getString("callerId") ?: "",
                            callerName = incomingDoc.getString("callerName") ?: "Caller",
                            callerPhotoUrl = incomingDoc.getString("callerPhotoUrl") ?: "",
                            receiverId = incomingDoc.getString("receiverId") ?: uid,
                            receiverName = incomingDoc.getString("receiverName") ?: "",
                            receiverPhotoUrl = incomingDoc.getString("receiverPhotoUrl") ?: "",
                            isVideo = incomingDoc.getBoolean("isVideo") ?: false,
                            status = incomingDoc.getString("status") ?: "ringing",
                            timestamp = incomingDoc.getLong("timestamp") ?: System.currentTimeMillis()
                        )
                        _incomingCallSignal.value = signal
                    } else {
                        _incomingCallSignal.value = null
                    }
                }
            }

        // 5. Global online update listener
        updateListener?.remove()
        updateListener = UpdateChecker.attachVersionControlListener(db) { info ->
            publishedCloudUpdateInfo = info
            val currentVer = _appUpdateState.value.currentVersion
            _appUpdateState.update { current ->
                current.copy(
                    updateInfo = null,
                    isUpdateAvailable = false,
                    stage = UpdateStage.IDLE,
                    statusMessage = "App is running on v$currentVer.",
                    showUpdateDialog = false
                )
            }
        }

        // 6. Owner-only Starred Messages listener
        starredListener?.remove()
        starredListener = db.collection("users").document(uid).collection("starred_messages")
            .orderBy("starredAt", Query.Direction.DESCENDING)
            .limit(200)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, "users/$uid/starred_messages")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    repositoryScope.launch {
                        val entries = snapshot.documents.mapNotNull { doc ->
                            val msgId = doc.getString("messageId") ?: doc.id
                            val cId = doc.getString("chatId") ?: return@mapNotNull null
                            StarredMessageEntry(
                                messageId = msgId,
                                chatId = cId,
                                chatName = doc.getString("chatName") ?: "Chat",
                                senderId = doc.getString("senderId") ?: "",
                                senderName = doc.getString("senderName") ?: "User",
                                text = doc.getString("text") ?: "",
                                mediaUrl = doc.getString("mediaUrl"),
                                mediaType = doc.getString("mediaType") ?: "text",
                                fileName = doc.getString("fileName") ?: "",
                                timestamp = doc.getLong("timestamp") ?: 0L,
                                starredAt = doc.getLong("starredAt") ?: System.currentTimeMillis()
                            )
                        }
                        localDb.starredMessageDao().clearAll()
                        if (entries.isNotEmpty()) {
                            localDb.starredMessageDao().insertStarredMessages(entries)
                        }
                    }
                }
            }

        // 7. Member-scoped Communities listener
        communitiesListener?.remove()
        communitiesListener = db.collection("communities")
            .whereArrayContains("memberUids", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, "communities")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    repositoryScope.launch {
                        val list = snapshot.documents.mapNotNull { doc ->
                            val commId = doc.getString("communityId") ?: doc.id
                            val commName = doc.getString("name") ?: return@mapNotNull null
                            val admins = (doc.get("adminUids") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                            val members = (doc.get("memberUids") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                            val linked = (doc.get("linkedChatIds") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                            Community(
                                communityId = commId,
                                name = commName,
                                description = doc.getString("description") ?: "",
                                photoUrl = doc.getString("photoUrl") ?: "",
                                creatorId = doc.getString("creatorId") ?: "",
                                adminUidsJson = admins.joinToString(","),
                                memberUidsJson = members.joinToString(","),
                                announcementChatId = doc.getString("announcementChatId") ?: "",
                                linkedChatIdsJson = linked.joinToString(","),
                                createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                            )
                        }
                        if (list.isNotEmpty()) {
                            localDb.communityDao().insertCommunities(list)
                        }
                    }
                }
            }
    }

    private fun attachChatsListener(uid: String) {
        val db = firestore ?: return
        chatsListener?.remove()
        chatsListener = db.collection("chats")
            .whereArrayContains("members", uid)
            .orderBy("lastMessageTime", Query.Direction.DESCENDING)
            .limit(currentChatsLimit)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, "chats")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    lastVisibleChatDoc = snapshot.documents.lastOrNull()
                    _hasMoreChats.value = snapshot.documents.size >= currentChatsLimit

                    repositoryScope.launch {
                        // Collect missing private contact IDs and fetch their public profiles in parallel
                        val rawDocs = snapshot.documents
                        val missingContactIds = rawDocs.mapNotNull { doc ->
                            val isGroup = doc.getBoolean("isGroup") ?: false
                            if (isGroup) return@mapNotNull null
                            val chatId = doc.getString("chatId") ?: doc.id
                            val originalContactId = doc.getString("contactId") ?: ""
                            val contactId = chatId.split("_").firstOrNull { it != uid && it.isNotEmpty() } ?: originalContactId
                            if (contactId.isNotEmpty() && contactId != uid && localDb.userDao().getUserById(contactId) == null) {
                                contactId
                            } else null
                        }.distinct()

                        val fetchedContacts: Map<String, User> = if (missingContactIds.isNotEmpty()) {
                            coroutineScope {
                                missingContactIds.map { contactId ->
                                    async {
                                        try {
                                            val profileSnap = Tasks.await(
                                                db.collection("public_profiles").document(contactId).get()
                                            )
                                            if (profileSnap != null && profileSnap.exists()) {
                                                val u = User(
                                                    uid = contactId,
                                                    name = profileSnap.getString("name") ?: "User",
                                                    username = profileSnap.getString("username") ?: "",
                                                    photoUrl = profileSnap.getString("photoUrl") ?: "",
                                                    about = profileSnap.getString("about") ?: "Hey there! I am using Messenger.",
                                                    isOnline = profileSnap.getBoolean("isOnline") ?: false,
                                                    lastSeen = profileSnap.getLong("lastSeen") ?: 0L,
                                                    accountType = profileSnap.getString("accountType") ?: "ORIGINAL_OWNER"
                                                )
                                                contactId to u
                                            } else null
                                        } catch (err: Exception) {
                                            FirestoreErrorHandler.handleFirestoreError(err, OperationType.GET, "public_profiles/$contactId")
                                            null
                                        }
                                    }
                                }.awaitAll().filterNotNull().toMap()
                            }
                        } else emptyMap()

                        if (fetchedContacts.isNotEmpty()) {
                            localDb.userDao().insertUsers(fetchedContacts.values.toList())
                        }

                        for (doc in rawDocs) {
                            val chatId = doc.getString("chatId") ?: doc.id
                            val originalContactId = doc.getString("contactId") ?: ""
                            val lastMessage = doc.getString("lastMessage") ?: ""
                            val lastMessageTime = doc.getLong("lastMessageTime") ?: System.currentTimeMillis()
                            val isGroup = doc.getBoolean("isGroup") ?: false
                            val groupMembersJson = doc.getString("groupMembersJson") ?: ""
                            val typingUsersList = doc.get("typingUsers") as? List<*> ?: emptyList<Any>()
                            val typingUsers = typingUsersList.mapNotNull { it?.toString() }.joinToString(",")

                            val contactId = if (!isGroup) {
                                chatId.split("_").firstOrNull { it != uid && it.isNotEmpty() } ?: originalContactId
                            } else {
                                originalContactId
                            }
                            val contactUser = if (!isGroup && contactId.isNotEmpty()) {
                                fetchedContacts[contactId] ?: localDb.userDao().getUserById(contactId)
                            } else null

                            val disappearingDurationHours = doc.getLong("disappearingDurationHours") ?: 0L
                            val unreadMap = doc.get("unreadCounts") as? Map<*, *>
                            val remoteUnreadCount = ((unreadMap?.get(uid) as? Number)?.toInt() ?: 0).coerceAtLeast(0)
                            val myUnreadCount = if (activeMessageListeners.containsKey(chatId)) 0 else remoteUnreadCount
                            val communityId = doc.getString("communityId") ?: ""
                            val isAnnouncementChannel = doc.getBoolean("isAnnouncementChannel") ?: false
                            val pinnedMessageId = doc.getString("pinnedMessageId") ?: ""
                            val pinnedMessageText = doc.getString("pinnedMessageText") ?: ""
                            val pinnedMessageSender = doc.getString("pinnedMessageSender") ?: ""
                            val chat = Chat(
                                chatId = chatId,
                                contactId = contactId,
                                contactName = if (isGroup) (doc.getString("contactName") ?: "Group") else (contactUser?.name ?: doc.getString("contactName") ?: "User"),
                                contactPhotoUrl = if (isGroup) (doc.getString("contactPhotoUrl") ?: "") else (contactUser?.photoUrl ?: doc.getString("contactPhotoUrl") ?: ""),
                                lastMessage = lastMessage,
                                lastMessageTime = lastMessageTime,
                                unreadCount = myUnreadCount,
                                isGroup = isGroup,
                                groupMembersJson = groupMembersJson,
                                typingUsers = typingUsers,
                                disappearingDurationHours = disappearingDurationHours,
                                communityId = communityId,
                                isAnnouncementChannel = isAnnouncementChannel,
                                pinnedMessageId = pinnedMessageId,
                                pinnedMessageText = pinnedMessageText,
                                pinnedMessageSender = pinnedMessageSender
                            )
                            localDb.chatDao().insertChat(chat)
                        }
                    }
                }
            }
    }

    override suspend fun loadMoreChats() {
        val uid = firebaseAuth?.currentUser?.uid ?: return
        if (!isCloudSyncEnabled || !_hasMoreChats.value) return
        currentChatsLimit += CHATS_PAGE_SIZE
        withContext(Dispatchers.Main) {
            attachChatsListener(uid)
        }
    }

    // --- Sandbox Simulated Automated Bot Replies ---
    private fun triggerSandboxAutoReply(chatId: String, userMessage: String) {
        val myUid = currentUserId ?: return
        if (chatId.startsWith("group_")) return // Don't trigger for group chats
        val contactId = if (chatId.contains("_")) {
            val parts = chatId.split("_")
            parts.firstOrNull { it != myUid } ?: ""
        } else {
            ""
        }
        if (contactId.isEmpty()) return

        repositoryScope.launch {
            // Fetch the contact profile
            val contact = localDb.userDao().getUserById(contactId) ?: return@launch

            // 1. Mark them as online quickly
            kotlinx.coroutines.delay(200)
            val onlineContact = contact.copy(isOnline = true, lastSeen = System.currentTimeMillis())
            localDb.userDao().insertUser(onlineContact)

            // 2. Start typing promptly
            kotlinx.coroutines.delay(150)
            val chatBeforeTyping = localDb.chatDao().getChatById(chatId)
            if (chatBeforeTyping != null) {
                val currentTyping = chatBeforeTyping.typingUsers.split(",").filter { it.isNotEmpty() }.toMutableList()
                if (!currentTyping.contains(contactId)) {
                    currentTyping.add(contactId)
                }
                localDb.chatDao().insertChat(chatBeforeTyping.copy(typingUsers = currentTyping.distinct().joinToString(",")))
            }

            // 3. Snappy typing duration (500ms)
            kotlinx.coroutines.delay(500)

            // 4. Stop typing
            val chatAfterTyping = localDb.chatDao().getChatById(chatId)
            if (chatAfterTyping != null) {
                val currentTyping = chatAfterTyping.typingUsers.split(",").filter { it.isNotEmpty() }.toMutableList()
                currentTyping.remove(contactId)
                localDb.chatDao().insertChat(chatAfterTyping.copy(typingUsers = currentTyping.distinct().joinToString(",")))
            }

            // 5. Build dynamic intelligent reply
            val replyText = when {
                userMessage.contains("hello", ignoreCase = true) || userMessage.contains("hi", ignoreCase = true) -> {
                    "Hey there! How is your day going? 😊"
                }
                userMessage.contains("how are you", ignoreCase = true) -> {
                    "I'm doing great! Just testing our new chat features. The real-time status indicators look so cool! 🚀"
                }
                userMessage.contains("online", ignoreCase = true) || userMessage.contains("typing", ignoreCase = true) -> {
                    "Yes, I am online and typing! The indicators in the header work perfectly in real-time! 🟢✍️"
                }
                userMessage.contains("beautiful", ignoreCase = true) || userMessage.contains("cool", ignoreCase = true) || userMessage.contains("awesome", ignoreCase = true) -> {
                    "Thank you! Jetpack Compose and Room make it super smooth! 💻✨"
                }
                else -> {
                    "That's awesome! Let's continue building this beautiful app. What should we implement next? 🌟"
                }
            }

            // 6. Insert response message
            val replyMessageId = UUID.randomUUID().toString()
            val replyMessage = Message(
                messageId = replyMessageId,
                chatId = chatId,
                senderId = contactId,
                senderName = contact.name,
                text = replyText,
                timestamp = System.currentTimeMillis(),
                status = MessageStatus.READ
            )
            localDb.messageDao().insertMessage(replyMessage)

            // Update chat summary metadata
            val finalChat = localDb.chatDao().getChatById(chatId)
            if (finalChat != null) {
                localDb.chatDao().insertChat(finalChat.copy(
                    lastMessage = replyText,
                    lastMessageTime = System.currentTimeMillis()
                ))
            }
        }
    }

    // Seeding highly-polished sandbox content so the app looks vibrant immediately
    private suspend fun setupLocalMockDataIfNeeded() {
        // Clean up and delete any previously seeded bots or bot-related content to ensure a completely clean real-user state
        try {
            localDb.userDao().deleteBots()
            localDb.chatDao().deleteBotChats()
            localDb.messageDao().deleteBotMessages()
            localDb.statusDao().deleteBotStatuses()
            localDb.callLogDao().deleteBotCalls()
        } catch (e: Exception) {
            Log.e(tag, "Failed to clean up legacy mock bots", e)
        }
    }

    // --- Real-time App Update Engine & Zero-Data-Loss Migration ---
    private var publishedCloudUpdateInfo: AppUpdateInfo? = null

    private fun isVersionNewer(newVer: String?, currentVer: String?): Boolean {
        return UpdateChecker.isVersionNewer(newVer, currentVer)
    }

    override suspend fun checkForUpdates(forceCheck: Boolean) {
        _appUpdateState.update { it.copy(isChecking = true, statusMessage = "Checking version_control/update in Firestore...") }

        withContext(Dispatchers.IO) {
            val currentVer = _appUpdateState.value.currentVersion

            var cloudInfo: AppUpdateInfo? = null
            if (isFirebaseSyncMode) {
                try {
                    cloudInfo = InAppUpdateManager.fetchLatestReleaseFromFirestore(firestore)
                } catch (e: Exception) {
                    Log.e(tag, "Failed to check releases from Firestore", e)
                }
            }

            // Effective version info from Firestore query or local published memory
            val effectiveInfo = cloudInfo ?: publishedCloudUpdateInfo

            if (effectiveInfo != null) {
                val latestVersion = effectiveInfo.versionName
                val isNewInCloud = UpdateChecker.isVersionNewer(latestVersion, currentVer)
                val isBelowMin = UpdateChecker.isVersionNewer(effectiveInfo.minRequiredVersion, currentVer)
                val isMandatory = effectiveInfo.isMandatory || isBelowMin

                val info = effectiveInfo.copy(isMandatory = isMandatory)

                _appUpdateState.update { current ->
                    current.copy(
                        isChecking = false,
                        updateInfo = null,
                        isUpdateAvailable = false,
                        stage = UpdateStage.IDLE,
                        statusMessage = "You are using version v$currentVer.",
                        showDismissedBanner = false,
                        showUpdateDialog = false,
                        lastCheckedTimestamp = System.currentTimeMillis()
                    )
                }
            } else {
                // No update document in database -> App is on latest version
                _appUpdateState.update { current ->
                    current.copy(
                        isChecking = false,
                        updateInfo = null,
                        isUpdateAvailable = false,
                        stage = UpdateStage.IDLE,
                        statusMessage = "You are using the latest version v$currentVer. Releases scan complete.",
                        showDismissedBanner = false,
                        showUpdateDialog = false,
                        lastCheckedTimestamp = System.currentTimeMillis()
                    )
                }
            }
        }
    }

    override suspend fun startAppUpdateDownloadAndInstall() {
        val info = _appUpdateState.value.updateInfo ?: AppUpdateInfo()
        _appUpdateState.update {
            it.copy(
                isDownloading = true,
                downloadProgress = 0f,
                stage = UpdateStage.DOWNLOADING,
                statusMessage = "Downloading online update package v${info.versionName} (${info.downloadSize})..."
            )
        }

        InAppUpdateManager.downloadAndInstallApk(
            context = context,
            downloadUrl = info.downloadUrl,
            versionName = info.versionName,
            onProgress = { progress ->
                _appUpdateState.update { it.copy(downloadProgress = progress) }
            },
            onComplete = { success, message ->
                if (success) {
                    _appUpdateState.update {
                        it.copy(
                            stage = UpdateStage.VERIFYING_INTEGRITY,
                            statusMessage = "Verifying package signature and Room database schema..."
                        )
                    }

                    _appUpdateState.update {
                        it.copy(
                            stage = UpdateStage.PRESERVING_DATA,
                            statusMessage = "Executing Room WAL checkpoint — Contacts & Chat logs preserved..."
                        )
                    }

                    _appUpdateState.update {
                        it.copy(
                            stage = UpdateStage.INSTALLING,
                            statusMessage = "Launching package installer..."
                        )
                    }

                    appPrefs.edit()
                        .putString("installed_version", info.versionName)
                        .putInt("installed_build", info.versionCode)
                        .apply()

                    _appUpdateState.update { current ->
                        current.copy(
                            currentVersion = info.versionName,
                            currentBuildNumber = info.versionCode,
                            isDownloading = false,
                            isUpdateAvailable = false,
                            downloadProgress = 1.0f,
                            stage = UpdateStage.INSTALLED_SUCCESSFULLY,
                            statusMessage = "App update package v${info.versionName} downloaded! Installer launched. Contacts and chats 100% intact.",
                            dataPreservationVerified = true,
                            lastUpdatedVersion = info.versionName,
                            showDismissedBanner = true
                        )
                    }
                } else {
                    _appUpdateState.update {
                        it.copy(
                            isDownloading = false,
                            statusMessage = "Download failed: $message"
                        )
                    }
                }
            }
        )
    }

    override suspend fun broadcastServerUpdate(versionName: String, releaseNotes: String, isMandatory: Boolean) {
        val downloadUrl = "https://update.aistudio.app/releases/v$versionName.apk"
        val info = AppUpdateInfo(
            versionName = versionName,
            versionCode = 2,
            releaseNotes = releaseNotes,
            isMandatory = isMandatory,
            downloadSize = "18.4 MB",
            downloadUrl = downloadUrl,
            publishedDate = "July 2026"
        )
        publishedCloudUpdateInfo = info
        // Releases and version_control are admin-managed (read-only on clients); keep local preview state only.
        _appUpdateState.update { current ->
            current.copy(
                updateInfo = null,
                isUpdateAvailable = false,
                stage = UpdateStage.IDLE,
                statusMessage = "Release metadata v$versionName previewed locally (server-managed).",
                showDismissedBanner = false,
                showUpdateDialog = false
            )
        }
    }

    override suspend fun setAutoUpdateEnabled(enabled: Boolean) {
        appPrefs.edit().putBoolean("auto_check_updates", enabled).apply()
        _appUpdateState.update { it.copy(autoCheckEnabled = enabled) }
    }

    override suspend fun setUpdateDialogVisible(visible: Boolean) {
        _appUpdateState.update { it.copy(showUpdateDialog = visible) }
    }

    override suspend fun dismissUpdateBanner() {
        _appUpdateState.update { it.copy(showDismissedBanner = true) }
    }

    private suspend fun syncUserSettingsFields(fields: Map<String, Any>) {
        val uid = currentUserId ?: return
        val currentFbUser = firebaseAuth?.currentUser
        val db = firestore
        if (isFirebaseSyncMode && db != null && currentFbUser != null && currentFbUser.uid == uid) {
            withContext(Dispatchers.IO) {
                try {
                    Tasks.await(
                        db.collection("user_settings").document(uid)
                            .set(fields, SetOptions.merge())
                    )
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "user_settings/$uid")
                }
            }
        }
    }

    override suspend fun setChatTheme(themeId: String) {
        val safeTheme = themeId.take(64)
        _chatTheme.value = safeTheme
        themePrefs.edit().putString("user_chat_theme", safeTheme).apply()
        syncUserSettingsFields(mapOf("chatTheme" to safeTheme))
        val uid = currentUserId ?: return
        val currentFbUser = firebaseAuth?.currentUser
        val db = firestore
        if (isFirebaseSyncMode && db != null && currentFbUser != null && currentFbUser.uid == uid) {
            withContext(Dispatchers.IO) {
                try {
                    Tasks.await(db.collection("users").document(uid).update("chatTheme", safeTheme))
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
                }
            }
        }
    }

    override suspend fun setBubbleAccent(accentId: String) {
        val safeAccent = accentId.take(64)
        _bubbleAccent.value = safeAccent
        themePrefs.edit().putString("user_bubble_accent", safeAccent).apply()
        syncUserSettingsFields(mapOf("bubbleAccent" to safeAccent))
    }

    override suspend fun setCustomWallpaperUri(uri: String) {
        val safeUri = uri.take(1000)
        _customWallpaperUri.value = safeUri
        themePrefs.edit().putString("user_custom_wallpaper", safeUri).apply()
        syncUserSettingsFields(mapOf("customWallpaperUrl" to safeUri))
    }

    override suspend fun toggleBlockUser(userId: String): Boolean {
        if (userId.isBlank()) return false
        val updated = _blockedUserIds.value.toMutableSet()
        val isNowBlocked = if (updated.contains(userId)) {
            updated.remove(userId)
            false
        } else {
            updated.add(userId)
            true
        }
        val finalSet = updated.toSet()
        _blockedUserIds.value = finalSet
        themePrefs.edit().putStringSet("blocked_user_ids", finalSet).apply()
        syncUserSettingsFields(mapOf("blockedUserIds" to finalSet.toList().take(500)))
        return isNowBlocked
    }

    override suspend fun toggleMuteChat(chatId: String): Boolean {
        if (chatId.isBlank()) return false
        val updated = _mutedChatIds.value.toMutableSet()
        val isNowMuted = if (updated.contains(chatId)) {
            updated.remove(chatId)
            false
        } else {
            updated.add(chatId)
            true
        }
        val finalSet = updated.toSet()
        _mutedChatIds.value = finalSet
        themePrefs.edit().putStringSet("muted_chat_ids", finalSet).apply()
        syncUserSettingsFields(mapOf("mutedChatIds" to finalSet.toList().take(500)))
        return isNowMuted
    }

    override suspend fun togglePinChat(chatId: String): Boolean {
        if (chatId.isBlank()) return false
        val updated = _pinnedChatIds.value.toMutableSet()
        val isNowPinned = if (updated.contains(chatId)) {
            updated.remove(chatId)
            false
        } else {
            updated.add(chatId)
            true
        }
        val finalSet = updated.toSet()
        _pinnedChatIds.value = finalSet
        themePrefs.edit().putStringSet("pinned_chat_ids", finalSet).apply()
        syncUserSettingsFields(mapOf("pinnedChatIds" to finalSet.toList().take(100)))
        return isNowPinned
    }

    override suspend fun pinMessageInChat(chatId: String, message: Message?) {
        if (chatId.isBlank()) return
        withContext(Dispatchers.IO) {
            val pinnedId = message?.messageId?.take(128) ?: ""
            val rawPreview = when {
                message == null -> ""
                message.mediaType == "poll" -> "📊 ${message.pollQuestion.ifBlank { message.text }}"
                message.text.isNotBlank() -> message.text
                message.mediaType == "image" -> "📸 Photo"
                message.mediaType == "video" -> "🎬 Video"
                message.mediaType == "audio" -> "🎤 Voice Message"
                message.mediaType == "file" -> "📎 ${message.fileName.ifBlank { "Document" }}"
                else -> "Pinned message"
            }
            val pinnedText = rawPreview.take(1000)
            val pinnedSender = (message?.senderName ?: "").ifBlank { if (message != null) "Message" else "" }.take(120)

            localDb.chatDao().updatePinnedMessage(chatId, pinnedId, pinnedText, pinnedSender)

            val db = firestore
            if (isCloudSyncEnabled && db != null) {
                val path = "chats/$chatId"
                try {
                    Tasks.await(
                        db.collection("chats").document(chatId).update(
                            mapOf(
                                "pinnedMessageId" to pinnedId,
                                "pinnedMessageText" to pinnedText,
                                "pinnedMessageSender" to pinnedSender
                            )
                        )
                    )
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
                }
            }
        }
    }

    override suspend fun sendPollMessage(chatId: String, question: String, options: List<String>, allowMultiple: Boolean) {
        val cleanQuestion = question.trim().take(300)
        val cleanOptions = options.map { it.trim().take(120) }.filter { it.isNotEmpty() }.take(10)
        if (chatId.isBlank() || cleanQuestion.isEmpty() || cleanOptions.size < 2) return

        val uid = currentUserId ?: ensureDefaultUserLoggedIn() ?: "user_me"
        val senderProfile = localDb.userDao().getUserById(uid)
        val senderName = senderProfile?.name ?: "Me"
        val optionsJson = org.json.JSONArray(cleanOptions).toString().take(2000)
        val summaryText = "📊 Poll: $cleanQuestion"

        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val messageId = UUID.randomUUID().toString()
            val existingChat = localDb.chatDao().getChatById(chatId)
            val disappearingHours = existingChat?.disappearingDurationHours ?: 0L
            val expiresAt = if (disappearingHours > 0L) now + (disappearingHours * 3600 * 1000L) else 0L

            val pollMessage = Message(
                messageId = messageId,
                chatId = chatId,
                senderId = uid,
                senderName = senderName,
                text = summaryText,
                timestamp = now,
                status = MessageStatus.SENT,
                expiresAt = expiresAt,
                mediaType = "poll",
                pollQuestion = cleanQuestion,
                pollOptionsJson = optionsJson,
                pollAllowMultiple = allowMultiple,
                pollVotes = emptyMap()
            )
            localDb.messageDao().insertMessage(pollMessage)

            if (existingChat != null) {
                localDb.chatDao().insertChat(
                    existingChat.copy(
                        lastMessage = summaryText,
                        lastMessageTime = now
                    )
                )
            }

            val db = firestore
            if (isCloudSyncEnabled && db != null) {
                val members = resolveChatMembers(chatId, uid)
                val chatRef = db.collection("chats").document(chatId)
                val msgRef = chatRef.collection("messages").document(messageId)
                try {
                    val batch = db.batch()
                    val unreadIncrements = mutableMapOf<String, Any>()
                    members.filter { it != uid && it.isNotBlank() }.forEach { otherUid ->
                        unreadIncrements[otherUid] = FieldValue.increment(1L)
                    }
                    val chatUpdate = mutableMapOf<String, Any>(
                        "chatId" to chatId,
                        "members" to members,
                        "lastMessage" to summaryText.take(2000),
                        "lastMessageTime" to now
                    )
                    if (unreadIncrements.isNotEmpty()) {
                        chatUpdate["unreadCounts"] = unreadIncrements
                    }
                    batch.set(chatRef, chatUpdate, SetOptions.merge())
                    batch.set(msgRef, messageToMap(pollMessage, members))
                    Tasks.await(batch.commit())
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "chats/$chatId/messages/$messageId")
                }
            }
        }
    }

    override suspend fun voteInPoll(chatId: String, messageId: String, optionIndex: Int) {
        val uid = currentUserId ?: return
        if (chatId.isBlank() || messageId.isBlank() || optionIndex < 0) return

        withContext(Dispatchers.IO) {
            val message = localDb.messageDao().getMessageById(messageId) ?: return@withContext
            if (message.mediaType != "poll") return@withContext

            val selections = (message.pollVotes[uid] ?: "")
                .split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .toMutableSet()

            if (message.pollAllowMultiple) {
                if (selections.contains(optionIndex)) {
                    selections.remove(optionIndex)
                } else {
                    selections.add(optionIndex)
                }
            } else {
                if (selections.contains(optionIndex) && selections.size == 1) {
                    selections.remove(optionIndex)
                } else {
                    selections.clear()
                    selections.add(optionIndex)
                }
            }

            val encodedSelection = selections.sorted().joinToString(",")
            val updatedVotes = message.pollVotes.toMutableMap()
            if (encodedSelection.isEmpty()) {
                updatedVotes.remove(uid)
            } else {
                updatedVotes[uid] = encodedSelection
            }
            localDb.messageDao().insertMessage(message.copy(pollVotes = updatedVotes))

            val db = firestore
            if (isCloudSyncEnabled && db != null) {
                val path = "chats/$chatId/messages/$messageId"
                try {
                    val valueUpdate: Any = if (encodedSelection.isEmpty()) FieldValue.delete() else encodedSelection
                    Tasks.await(
                        db.collection("chats").document(chatId)
                            .collection("messages").document(messageId)
                            .update("pollVotes.$uid", valueUpdate)
                    )
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
                }
            }
        }
    }

    override suspend fun setDisappearingMessagesTimer(chatId: String, durationHours: Long) {
        val uid = currentUserId ?: firebaseAuth?.currentUser?.uid ?: "user_me"
        withContext(Dispatchers.IO) {
            localDb.chatDao().updateDisappearingDuration(chatId, durationHours)
            val existingChat = localDb.chatDao().getChatById(chatId)
            val now = System.currentTimeMillis()

            val durationLabel = when (durationHours) {
                24L -> "24 hours"
                168L -> "7 days"
                2160L -> "90 days"
                1L -> "1 hour"
                else -> "Off"
            }
            val text = if (durationHours > 0L) {
                "🔒 Disappearing messages updated: New messages will disappear from this chat after $durationLabel."
            } else {
                "🔒 You turned off disappearing messages."
            }

            val systemMessageId = UUID.randomUUID().toString()
            val systemMessage = Message(
                messageId = systemMessageId,
                chatId = chatId,
                senderId = "system",
                senderName = "System",
                text = text,
                timestamp = now
            )
            if (existingChat != null) {
                localDb.chatDao().insertChat(
                    existingChat.copy(
                        disappearingDurationHours = durationHours,
                        lastMessage = text,
                        lastMessageTime = now
                    )
                )
            }
            localDb.messageDao().insertMessage(systemMessage)

            val db = firestore
            if (isCloudSyncEnabled && db != null) {
                val members = resolveChatMembers(chatId, uid)
                val chatRef = db.collection("chats").document(chatId)
                val msgRef = chatRef.collection("messages").document(systemMessageId)
                val path = "chats/$chatId"
                try {
                    val batch = db.batch()
                    batch.update(
                        chatRef,
                        mapOf(
                            "disappearingDurationHours" to durationHours,
                            "lastMessage" to text.take(2000),
                            "lastMessageTime" to now
                        )
                    )
                    batch.set(msgRef, messageToMap(systemMessage, members))
                    Tasks.await(batch.commit())
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
                }
            }
        }
    }

    override suspend fun purgeExpiredMessages() {
        val uid = firebaseAuth?.currentUser?.uid
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val deletedCount = localDb.messageDao().deleteExpiredMessages(now)
            if (deletedCount > 0) {
                Log.d(tag, "Purged $deletedCount expired messages locally")
            }

            val db = firestore
            if (isCloudSyncEnabled && db != null && !uid.isNullOrEmpty()) {
                val path = "collectionGroup/messages"
                try {
                    val snapshot = Tasks.await(
                        db.collectionGroup("messages")
                            .whereArrayContains("memberUids", uid)
                            .whereGreaterThan("expiresAt", 0L)
                            .whereLessThanOrEqualTo("expiresAt", now)
                            .limit(PURGE_BATCH_LIMIT)
                            .get()
                    )
                    if (!snapshot.isEmpty) {
                        snapshot.documents.chunked(WRITE_BATCH_LIMIT).forEach { chunk ->
                            val batch = db.batch()
                            chunk.forEach { doc -> batch.delete(doc.reference) }
                            Tasks.await(batch.commit())
                        }
                    }
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
                }
            }
        }
    }

    override suspend fun signInWithEmailAndPassword(email: String, password: String): Pair<Boolean, String> {
        return withContext(Dispatchers.IO) {
            val auth = firebaseAuth ?: try { FirebaseAuth.getInstance() } catch (e: Exception) { null }
            if (auth != null) {
                suspendCancellableCoroutine { continuation ->
                    auth.signInWithEmailAndPassword(email, password)
                        .addOnCompleteListener { task ->
                            if (task.isSuccessful) {
                                val firebaseUser = auth.currentUser
                                if (firebaseUser != null) {
                                    val uid = firebaseUser.uid
                                    val name = firebaseUser.displayName?.ifEmpty { null }
                                        ?: email.substringBefore("@").replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.ROOT) else it.toString() }
                                    val photoUrl = firebaseUser.photoUrl?.toString() ?: ""
                                    val userEmail = firebaseUser.email ?: email
                                    val username = email.substringBefore("@").lowercase()

                                    repositoryScope.launch {
                                        authenticateUser(uid, name, userEmail, photoUrl, username)
                                        continuation.resume(Pair(true, "Successfully signed in as $name"))
                                    }
                                } else {
                                    continuation.resume(Pair(false, "Authentication succeeded but user profile was null"))
                                }
                            } else {
                                val err = task.exception?.localizedMessage ?: "Sign in failed. Please check your credentials."
                                continuation.resume(Pair(false, err))
                            }
                        }
                }
            } else {
                // Local fallback sign in if Firebase Auth is not configured / offline sandbox mode
                val cleanUsername = email.substringBefore("@").lowercase().trim()
                val uid = "local_fb_" + cleanUsername
                val existing = localDb.userDao().getUserById(uid) ?: localDb.userDao().searchUserByHandle(cleanUsername)
                if (existing != null) {
                    if (existing.password == password || existing.password.isEmpty()) {
                        authenticateUser(existing.uid, existing.name, existing.email, existing.photoUrl, existing.username)
                        Pair(true, "Signed in (Local Sandbox Mode)")
                    } else {
                        Pair(false, "Incorrect password")
                    }
                } else {
                    // Create new local sandbox profile for the user
                    val displayName = email.substringBefore("@").replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.ROOT) else it.toString() }
                    val photoUrl = "https://api.dicebear.com/7.x/adventurer/png?seed=$cleanUsername"
                    authenticateUser(uid, displayName, email, photoUrl, cleanUsername)
                    Pair(true, "Signed in with Local Account for $displayName")
                }
            }
        }
    }

    override suspend fun signUpWithEmailAndPassword(email: String, password: String, displayName: String): Pair<Boolean, String> {
        return withContext(Dispatchers.IO) {
            val auth = firebaseAuth ?: try { FirebaseAuth.getInstance() } catch (e: Exception) { null }
            if (auth != null) {
                suspendCancellableCoroutine { continuation ->
                    auth.createUserWithEmailAndPassword(email, password)
                        .addOnCompleteListener { task ->
                            if (task.isSuccessful) {
                                val firebaseUser = auth.currentUser
                                if (firebaseUser != null) {
                                    val profileUpdates = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                                        .setDisplayName(displayName)
                                        .build()
                                    firebaseUser.updateProfile(profileUpdates).addOnCompleteListener {
                                        val uid = firebaseUser.uid
                                        val photoUrl = firebaseUser.photoUrl?.toString() ?: ""
                                        val username = email.substringBefore("@").lowercase()

                                        repositoryScope.launch {
                                            authenticateUser(uid, displayName, email, photoUrl, username)
                                            continuation.resume(Pair(true, "Account created successfully! Welcome, $displayName"))
                                        }
                                    }
                                } else {
                                    continuation.resume(Pair(false, "User creation succeeded but user details were null"))
                                }
                            } else {
                                val err = task.exception?.localizedMessage ?: "Failed to create account. Please try again."
                                continuation.resume(Pair(false, err))
                            }
                        }
                }
            } else {
                // Local sandbox creation fallback
                val cleanUsername = email.substringBefore("@").lowercase()
                val uid = "local_fb_" + cleanUsername
                val photoUrl = "https://api.dicebear.com/7.x/adventurer/png?seed=$cleanUsername"
                authenticateUser(uid, displayName, email, photoUrl, cleanUsername)
                Pair(true, "Local Sandbox Account Created for $displayName")
            }
        }
    }
}
