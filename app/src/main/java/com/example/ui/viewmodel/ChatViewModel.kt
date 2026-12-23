package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.models.*
import com.example.data.repository.ChatRepository
import com.example.data.repository.UnifiedChatRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class ChatViewModel(
    application: Application,
    private val repository: ChatRepository
) : AndroidViewModel(application) {

    // Exposure of sync mode state
    val isFirebaseSyncMode: Boolean = repository.isFirebaseSyncMode

    // Core states
    val currentUserState: StateFlow<User?> = repository.currentUserFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val otherUsersState: StateFlow<List<User>> = repository.allOtherUsersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chatsState: StateFlow<List<Chat>> = repository.chatsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val statusesState: StateFlow<List<Status>> = repository.statusesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val callLogsState: StateFlow<List<CallLog>> = repository.callLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val starredMessagesState: StateFlow<List<StarredMessageEntry>> = repository.starredMessagesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val communitiesState: StateFlow<List<Community>> = repository.communitiesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeCallSignalState: StateFlow<CallSignal?> = repository.activeCallSignalFlow
    val incomingCallSignalState: StateFlow<CallSignal?> = repository.incomingCallSignalFlow
    val appUpdateState: StateFlow<AppUpdateState> = repository.appUpdateStateFlow
    val selectedChatTheme: StateFlow<String> = repository.chatThemeFlow
    val selectedBubbleAccent: StateFlow<String> = repository.bubbleAccentFlow
    val customWallpaperUri: StateFlow<String> = repository.customWallpaperUriFlow
    val blockedUserIdsState: StateFlow<Set<String>> = repository.blockedUserIdsFlow
    val mutedChatIdsState: StateFlow<Set<String>> = repository.mutedChatIdsFlow
    val pinnedChatIdsState: StateFlow<Set<String>> = repository.pinnedChatIdsFlow

    private var typingAutoClearJob: kotlinx.coroutines.Job? = null

    // Active message state management
    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    val activeMessagesState: StateFlow<List<Message>> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId == null) flowOf(emptyList())
            else repository.getMessagesFlow(chatId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hasMoreChatsState: StateFlow<Boolean> = repository.hasMoreChatsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isLoadingOlderMessagesState: StateFlow<Boolean> = repository.isLoadingOlderMessagesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val hasMoreMessagesState: StateFlow<Boolean> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId == null) flowOf(false)
            else repository.getHasMoreMessagesFlow(chatId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val activeContactUserState: StateFlow<User?> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId == null) flowOf(null)
            else repository.chatsFlow.map { chats -> chats.find { it.chatId == chatId } }
                .flatMapLatest { chat -> 
                    val contactId = chat?.contactId
                    if (contactId.isNullOrEmpty() || chat?.isGroup == true) flowOf(null)
                    else repository.getContactUserFlow(contactId)
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Media Upload Quality State: "Standard", "HD 1080p", "4K Ultra HD"
    private val _mediaQualityState = MutableStateFlow("4K Ultra HD")
    val mediaQualityState: StateFlow<String> = _mediaQualityState.asStateFlow()

    fun setMediaQuality(quality: String) {
        _mediaQualityState.value = quality
    }

    // Message Drafts Local Persistence Management
    private val draftPrefs = getApplication<Application>().getSharedPreferences("messenger_message_drafts_prefs", Context.MODE_PRIVATE)

    private val _draftsState = MutableStateFlow<Map<String, String>>(loadInitialDrafts())
    val draftsState: StateFlow<Map<String, String>> = _draftsState.asStateFlow()

    private fun loadInitialDrafts(): Map<String, String> {
        val allEntries = draftPrefs.all
        val map = mutableMapOf<String, String>()
        for ((key, value) in allEntries) {
            if (value is String && value.isNotEmpty()) {
                map[key] = value
            }
        }
        return map
    }

    fun getDraft(chatId: String): String {
        if (chatId.isEmpty()) return ""
        return _draftsState.value[chatId] ?: draftPrefs.getString(chatId, "") ?: ""
    }

    fun saveDraft(chatId: String, text: String) {
        if (chatId.isEmpty()) return
        val currentMap = _draftsState.value.toMutableMap()
        if (text.isEmpty()) {
            currentMap.remove(chatId)
            draftPrefs.edit().remove(chatId).apply()
        } else {
            currentMap[chatId] = text
            draftPrefs.edit().putString(chatId, text).apply()
        }
        _draftsState.value = currentMap
    }

    fun clearDraft(chatId: String) {
        saveDraft(chatId, "")
    }

    // App Lock & Security State Management
    private val appLockPrefs = getApplication<Application>().getSharedPreferences("messenger_app_lock_prefs", Context.MODE_PRIVATE)
    private val imageRecoveryPrefs = getApplication<Application>().getSharedPreferences("messenger_image_recovery_prefs", Context.MODE_PRIVATE)

    private val _selectedImageUri = MutableStateFlow<String?>(
        imageRecoveryPrefs.getString("persisted_selected_image_uri", null)
    )
    val selectedImageUri: StateFlow<String?> = _selectedImageUri.asStateFlow()

    fun setSelectedImageUri(uri: String?) {
        _selectedImageUri.value = uri
        if (!uri.isNullOrEmpty()) {
            imageRecoveryPrefs.edit().putString("persisted_selected_image_uri", uri).apply()
        } else {
            imageRecoveryPrefs.edit().remove("persisted_selected_image_uri").apply()
        }
    }

    fun clearSelectedImageUri() {
        setSelectedImageUri(null)
    }

    fun restoreSelectedImageUri(): String? {
        val uri = imageRecoveryPrefs.getString("persisted_selected_image_uri", null)
        _selectedImageUri.value = uri
        return uri
    }

    private val hasCustomPinStored: Boolean = appLockPrefs.getBoolean("app_lock_custom_pin_set", false)
    private val initialPinValue: String = run {
        val raw = appLockPrefs.getString("app_lock_pin", "") ?: ""
        if (hasCustomPinStored || (raw.isNotEmpty() && raw != "1234")) raw else ""
    }
    private val initialAppLockEnabled: Boolean =
        initialPinValue.length == 4 && appLockPrefs.getBoolean("app_lock_enabled", false)

    private val _isAppLockEnabled = MutableStateFlow(initialAppLockEnabled)
    val isAppLockEnabled: StateFlow<Boolean> = _isAppLockEnabled.asStateFlow()

    private val _appLockPin = MutableStateFlow(initialPinValue)
    val appLockPin: StateFlow<String> = _appLockPin.asStateFlow()

    val hasCustomPin: StateFlow<Boolean> = _appLockPin
        .map { it.length == 4 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialPinValue.length == 4)

    private val _isBiometricEnabled = MutableStateFlow(
        initialAppLockEnabled && appLockPrefs.getBoolean("app_lock_biometric_enabled", false)
    )
    val isBiometricEnabled: StateFlow<Boolean> = _isBiometricEnabled.asStateFlow()

    private val _preferredBiometricMode = MutableStateFlow(appLockPrefs.getString("app_lock_biometric_mode", "auto") ?: "auto")
    val preferredBiometricMode: StateFlow<String> = _preferredBiometricMode.asStateFlow()

    private val _isFastUnlockEnabled = MutableStateFlow(appLockPrefs.getBoolean("app_lock_fast_unlock", true))
    val isFastUnlockEnabled: StateFlow<Boolean> = _isFastUnlockEnabled.asStateFlow()

    private val _isAppLocked = MutableStateFlow(initialAppLockEnabled)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private var isSystemPickerActive = false

    fun setSystemPickerActive(active: Boolean) {
        isSystemPickerActive = active
    }

    fun lockApp() {
        if (_isAppLockEnabled.value && _appLockPin.value.length == 4) {
            if (isSystemPickerActive) {
                isSystemPickerActive = false
                return
            }
            _isAppLocked.value = true
        }
    }

    fun unlockApp() {
        _isAppLocked.value = false
        restoreSelectedImageUri()
    }

    fun setAppLockEnabled(enabled: Boolean, pin: String = "") {
        if (pin.length == 4) {
            _appLockPin.value = pin
            appLockPrefs.edit()
                .putString("app_lock_pin", pin)
                .putBoolean("app_lock_custom_pin_set", true)
                .apply()
        }
        if (enabled && _appLockPin.value.length != 4) {
            return
        }
        _isAppLockEnabled.value = enabled
        appLockPrefs.edit().putBoolean("app_lock_enabled", enabled).apply()
        if (!enabled) {
            _isAppLocked.value = false
            _isBiometricEnabled.value = false
            appLockPrefs.edit().putBoolean("app_lock_biometric_enabled", false).apply()
        }
    }

    fun setAppLockPin(pin: String) {
        _appLockPin.value = pin
        appLockPrefs.edit()
            .putString("app_lock_pin", pin)
            .putBoolean("app_lock_custom_pin_set", pin.length == 4)
            .apply()
    }

    fun setBiometricEnabled(enabled: Boolean) {
        if (enabled && _appLockPin.value.length != 4) {
            return
        }
        _isBiometricEnabled.value = enabled
        appLockPrefs.edit().putBoolean("app_lock_biometric_enabled", enabled).apply()
        if (enabled) {
            _isAppLockEnabled.value = true
            appLockPrefs.edit().putBoolean("app_lock_enabled", true).apply()
        }
    }

    fun setPreferredBiometricMode(mode: String) {
        _preferredBiometricMode.value = mode
        appLockPrefs.edit().putString("app_lock_biometric_mode", mode).apply()
    }

    fun setFastUnlockEnabled(enabled: Boolean) {
        _isFastUnlockEnabled.value = enabled
        appLockPrefs.edit().putBoolean("app_lock_fast_unlock", enabled).apply()
    }

    fun verifyPin(inputPin: String): Boolean {
        val currentPin = _appLockPin.value
        val matches = currentPin.length == 4 && inputPin == currentPin
        if (matches) {
            _isAppLocked.value = false
            restoreSelectedImageUri()
        }
        return matches
    }

    // UI state states
    private val _isAuthenticating = MutableStateFlow(false)
    val isAuthenticating: StateFlow<Boolean> = _isAuthenticating.asStateFlow()

    fun setActiveChat(chatId: String?) {
        val previousChatId = _activeChatId.value
        if (previousChatId != null && previousChatId != chatId) {
            typingAutoClearJob?.cancel()
            viewModelScope.launch {
                repository.updateTypingStatus(previousChatId, false)
            }
        }
        _activeChatId.value = chatId
        if (chatId == null) {
            repository.detachActiveChatListeners()
        }
    }

    fun getMessagesFlowForChat(chatId: String): Flow<List<Message>> {
        return repository.getMessagesFlow(chatId)
    }

    fun loadMoreChats() {
        viewModelScope.launch {
            repository.loadMoreChats()
        }
    }

    fun loadOlderMessages(chatId: String) {
        viewModelScope.launch {
            repository.loadOlderMessages(chatId)
        }
    }

    fun loginWithGoogleCredentials(uid: String, name: String, email: String, photoUrl: String) {
        loginWithGoogleUser(uid, name, email, photoUrl, "")
    }

    fun loginWithGoogleUser(uid: String, name: String, email: String, photoUrl: String, username: String) {
        viewModelScope.launch {
            _isAuthenticating.value = true
            try {
                repository.authenticateUser(uid, name, email, photoUrl, username)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isAuthenticating.value = false
            }
        }
    }

    fun signInWithEmailAndPassword(email: String, password: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _isAuthenticating.value = true
            try {
                val (success, message) = repository.signInWithEmailAndPassword(email.trim(), password)
                onResult(success, message)
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "Sign in failed")
            } finally {
                _isAuthenticating.value = false
            }
        }
    }

    fun signUpWithEmailAndPassword(email: String, password: String, displayName: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _isAuthenticating.value = true
            try {
                val (success, message) = repository.signUpWithEmailAndPassword(email.trim(), password, displayName.trim())
                onResult(success, message)
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "Sign up failed")
            } finally {
                _isAuthenticating.value = false
            }
        }
    }

    fun loginSandboxQuick(name: String, username: String) {
        viewModelScope.launch {
            _isAuthenticating.value = true
            try {
                // Generate local sandbox profile
                val cleanUsername = username.lowercase().trim().replace(" ", "")
                val uid = "local_" + cleanUsername
                val photo = "https://api.dicebear.com/7.x/adventurer/png?seed=$cleanUsername"
                repository.authenticateUser(uid, name, "$uid@sandbox.local", photo, cleanUsername)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isAuthenticating.value = false
            }
        }
    }

    suspend fun getUserByUsername(username: String): User? {
        return repository.getUserByUsername(username)
    }

    suspend fun searchAllAccountsByUsername(username: String): List<User> {
        return repository.searchAllAccountsByUsername(username)
    }

    fun createSecondaryAccount(parentUser: User, accountName: String, accountLabel: String, onUserCreated: (User) -> Unit) {
        viewModelScope.launch {
            val secUser = repository.createSecondaryAccount(parentUser, accountName, accountLabel)
            onUserCreated(secUser)
        }
    }

    fun requestUsernamePermission(requestedUsername: String, requesterName: String, onRequestCreated: (User) -> Unit) {
        viewModelScope.launch {
            val reqUser = repository.requestUsernamePermission(requestedUsername, requesterName)
            onRequestCreated(reqUser)
        }
    }

    fun approveUsernameRequest(requestedUserUid: String, onApproved: () -> Unit) {
        viewModelScope.launch {
            repository.approveUsernameRequest(requestedUserUid)
            onApproved()
        }
    }

    suspend fun getUserById(uid: String): User? {
        return AppDatabase.getDatabase(getApplication()).userDao().getUserById(uid)
    }

    fun loginUserLocal(username: String, passwordInput: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val formattedUsername = username.lowercase().trim().replace(" ", "")
            if (formattedUsername.isEmpty() || passwordInput.isEmpty()) {
                onResult(false, "Username and password cannot be empty")
                return@launch
            }
            val uid = "local_$formattedUsername"
            val existing = AppDatabase.getDatabase(getApplication()).userDao().getUserById(uid)
            if (existing == null) {
                onResult(false, "User does not exist. Please sign up!")
            } else if (existing.password != passwordInput) {
                onResult(false, "Incorrect password. Please try again.")
            } else {
                repository.authenticateUser(uid, existing.name, existing.email, existing.photoUrl, formattedUsername)
                onResult(true, "Login successful")
            }
        }
    }

    fun registerUserLocal(name: String, username: String, passwordInput: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val formattedUsername = username.lowercase().trim().replace(" ", "")
            if (formattedUsername.isEmpty() || passwordInput.isEmpty()) {
                onResult(false, "Username and password cannot be empty")
                return@launch
            }
            val uid = "local_$formattedUsername"
            val existing = AppDatabase.getDatabase(getApplication()).userDao().getUserById(uid)
            if (existing != null) {
                onResult(false, "Username already exists!")
                return@launch
            }

            val newUser = User(
                uid = uid,
                name = name,
                email = "$formattedUsername@sandbox.local",
                photoUrl = "https://api.dicebear.com/7.x/adventurer/png?seed=$formattedUsername",
                about = "Hey there! I am using Messenger.",
                isOnline = true,
                lastSeen = System.currentTimeMillis(),
                username = formattedUsername,
                password = passwordInput
            )
            AppDatabase.getDatabase(getApplication()).userDao().insertUser(newUser)
            repository.authenticateUser(uid, name, newUser.email, newUser.photoUrl, formattedUsername)
            onResult(true, "Registration successful")
        }
    }

    fun createAndAddSandboxUser(name: String, username: String, onUserCreated: (User) -> Unit) {
        viewModelScope.launch {
            val formattedUsername = username.lowercase().trim().replace(" ", "")
            val uid = "local_$formattedUsername"
            val newUser = User(
                uid = uid,
                name = name,
                email = "$formattedUsername@sandbox.local",
                photoUrl = "https://api.dicebear.com/7.x/pixel-art/png?seed=$formattedUsername",
                about = "Hey there! I was created via Username Contact Lookup.",
                isOnline = true,
                lastSeen = System.currentTimeMillis(),
                username = formattedUsername
            )
            AppDatabase.getDatabase(getApplication()).userDao().insertUser(newUser)
            onUserCreated(newUser)
        }
    }

    fun updateProfile(name: String, about: String, photoUrl: String, username: String, phoneNumber: String = "") {
        viewModelScope.launch {
            repository.updateCurrentUserProfile(name, about, photoUrl, username, phoneNumber)
        }
    }

    fun uploadProfilePictureAndSave(
        context: Context,
        name: String,
        about: String,
        photoUriStr: String,
        username: String,
        phoneNumber: String = "",
        onProgress: (Int) -> Unit,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val uid = repository.currentUserId ?: "user_${System.currentTimeMillis()}"
            val isUriScheme = photoUriStr.startsWith("content://") || photoUriStr.startsWith("file://")

            if (!isUriScheme || !repository.isFirebaseSyncMode) {
                // If already a remote URL, http(s), or dicebear, or local sandbox mode, save directly
                repository.updateCurrentUserProfile(name, about, photoUriStr, username, phoneNumber)
                setSelectedImageUri(null)
                onSuccess("Profile updated successfully!")
                return@launch
            }

            try {
                val imageUri = android.net.Uri.parse(photoUriStr)
                val storageRef = com.google.firebase.storage.FirebaseStorage.getInstance().reference
                val photoRef = storageRef.child("profile_photos/${uid}_${System.currentTimeMillis()}.jpg")

                photoRef.putFile(imageUri)
                    .addOnProgressListener { task ->
                        val percent = if (task.totalByteCount > 0) {
                            ((task.bytesTransferred * 100) / task.totalByteCount).toInt()
                        } else 0
                        onProgress(percent)
                    }
                    .addOnSuccessListener {
                        photoRef.downloadUrl.addOnSuccessListener { downloadUrl ->
                            val finalUrl = downloadUrl.toString()
                            viewModelScope.launch {
                                repository.updateCurrentUserProfile(name, about, finalUrl, username, phoneNumber)
                                setSelectedImageUri(null)
                                onSuccess("Profile photo uploaded to Firebase Storage and saved!")
                            }
                        }.addOnFailureListener { e ->
                            viewModelScope.launch {
                                repository.updateCurrentUserProfile(name, about, photoUriStr, username, phoneNumber)
                                setSelectedImageUri(null)
                                onError("Uploaded photo but URL resolution failed (${e.message}). Saved profile.")
                            }
                        }
                    }
                    .addOnFailureListener { e ->
                        viewModelScope.launch {
                            repository.updateCurrentUserProfile(name, about, photoUriStr, username, phoneNumber)
                            setSelectedImageUri(null)
                            onError("Firebase Storage upload failed (${e.message}). Saved profile locally.")
                        }
                    }
            } catch (e: Exception) {
                repository.updateCurrentUserProfile(name, about, photoUriStr, username, phoneNumber)
                setSelectedImageUri(null)
                onError("Upload exception (${e.message}). Saved profile locally.")
            }
        }
    }

    fun updatePassword(newPassword: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val success = repository.updatePassword(newPassword)
            if (success) {
                onResult(true, "Password updated successfully!")
            } else {
                onResult(false, "Failed to update password.")
            }
        }
    }

    fun startChatWithContact(contact: User, onChatStarted: (String) -> Unit) {
        viewModelScope.launch {
            val chatId = repository.startChatWithUser(contact)
            if (chatId.isNotEmpty()) {
                _activeChatId.value = chatId
                onChatStarted(chatId)
            }
        }
    }

    fun createGroupChat(groupName: String, groupPhotoUrl: String, memberIds: List<String>, onGroupCreated: (String) -> Unit) {
        viewModelScope.launch {
            val chatId = repository.createGroupChat(groupName, groupPhotoUrl, memberIds)
            if (chatId.isNotEmpty()) {
                _activeChatId.value = chatId
                onGroupCreated(chatId)
            }
        }
    }

    fun addMembersToGroup(chatId: String, memberIds: List<String>) {
        viewModelScope.launch {
            repository.addMembersToGroup(chatId, memberIds)
        }
    }

    fun sendChatMessage(
        text: String,
        mediaUrl: String? = null,
        mediaType: String = "text",
        fileName: String = "",
        forwardedFrom: String = ""
    ) {
        val chatId = _activeChatId.value ?: return
        if (text.trim().isEmpty() && mediaUrl == null) return
        clearDraft(chatId)
        typingAutoClearJob?.cancel()
        viewModelScope.launch {
            repository.updateTypingStatus(chatId, false)
            repository.sendMessage(
                chatId = chatId,
                text = text,
                mediaUrl = mediaUrl,
                mediaType = mediaType,
                fileName = fileName,
                forwardedFrom = forwardedFrom
            )
        }
    }

    fun editMessage(chatId: String, messageId: String, newText: String) {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.editMessage(chatId, messageId, trimmed)
        }
    }

    fun forwardMessage(message: Message, targetChatIds: List<String>, onDone: (Int) -> Unit = {}) {
        if (targetChatIds.isEmpty()) return
        viewModelScope.launch {
            repository.forwardMessage(message, targetChatIds)
            onDone(targetChatIds.size)
        }
    }

    fun toggleStarMessage(chatId: String, message: Message, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val isNowStarred = repository.toggleStarMessage(chatId, message)
            onResult(isNowStarred)
        }
    }

    suspend fun searchMessagesInChat(chatId: String, query: String): List<Message> {
        return repository.searchMessagesInChat(chatId, query)
    }

    fun createCommunity(
        name: String,
        description: String,
        memberIds: List<String>,
        linkedGroupIds: List<String> = emptyList(),
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val id = repository.createCommunity(name, description, memberIds, linkedGroupIds)
            if (id.isNotEmpty()) {
                onCreated(id)
            }
        }
    }

    fun addGroupToCommunity(
        communityId: String,
        groupName: String,
        memberIds: List<String>,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val chatId = repository.addGroupToCommunity(communityId, groupName, memberIds)
            if (chatId.isNotEmpty()) {
                onCreated(chatId)
            }
        }
    }

    fun leaveCommunity(communityId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.leaveCommunity(communityId)
            onDone()
        }
    }

    fun setDisappearingMessagesTimer(chatId: String, durationHours: Long) {
        viewModelScope.launch {
            repository.setDisappearingMessagesTimer(chatId, durationHours)
        }
    }

    fun purgeExpiredMessages() {
        viewModelScope.launch {
            repository.purgeExpiredMessages()
        }
    }

    fun markChatMessagesAsRead(chatId: String) {
        viewModelScope.launch {
            repository.markChatMessagesAsRead(chatId)
        }
    }

    fun updateTypingStatus(isTyping: Boolean) {
        val chatId = _activeChatId.value ?: return
        typingAutoClearJob?.cancel()
        viewModelScope.launch {
            repository.updateTypingStatus(chatId, isTyping)
        }
        if (isTyping) {
            typingAutoClearJob = viewModelScope.launch {
                kotlinx.coroutines.delay(4500L)
                repository.updateTypingStatus(chatId, false)
            }
        }
    }

    fun postStatusUpdate(text: String, mediaUrl: String? = null, backgroundColor: Int = 0xFF075E54.toInt()) {
        viewModelScope.launch {
            repository.addStatus(text, mediaUrl, backgroundColor)
        }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            repository.deleteStatus(statusId)
        }
    }

    fun initiateCall(contactName: String, contactPhotoUrl: String, isVideo: Boolean) {
        viewModelScope.launch {
            val fallbackReceiverId = activeContactUserState.value?.uid ?: ""
            repository.initiateRealCall(fallbackReceiverId, contactName, contactPhotoUrl, isVideo)
        }
    }

    fun initiateCallWithReceiver(receiverId: String, contactName: String, contactPhotoUrl: String, isVideo: Boolean) {
        viewModelScope.launch {
            repository.initiateRealCall(receiverId, contactName, contactPhotoUrl, isVideo)
        }
    }

    fun answerCall(callId: String) {
        viewModelScope.launch {
            repository.answerCall(callId)
        }
    }

    fun declineCall(callId: String) {
        viewModelScope.launch {
            repository.declineCall(callId)
        }
    }

    fun endCall(callId: String) {
        viewModelScope.launch {
            repository.endCall(callId)
        }
    }

    fun simulateIncomingCall(callerName: String = "Kasun Perera", isVideo: Boolean = false) {
        viewModelScope.launch {
            val callId = "call_sim_${System.currentTimeMillis()}"
            val myUid = currentUserState.value?.uid ?: "current_user"
            val signal = CallSignal(
                callId = callId,
                callerId = "sim_user_${System.currentTimeMillis()}",
                callerName = callerName,
                callerPhotoUrl = "https://api.dicebear.com/7.x/adventurer/png?seed=$callerName",
                receiverId = myUid,
                receiverName = currentUserState.value?.name ?: "Me",
                receiverPhotoUrl = currentUserState.value?.photoUrl ?: "",
                isVideo = isVideo,
                status = "ringing",
                timestamp = System.currentTimeMillis()
            )
            repository.setIncomingCallSignalForTesting(signal)
        }
    }


    fun clearChat(chatId: String) {
        viewModelScope.launch {
            repository.clearChat(chatId)
        }
    }

    fun deleteMessage(chatId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMessage(chatId, messageId)
        }
    }

    fun addReaction(chatId: String, messageId: String, emoji: String) {
        viewModelScope.launch {
            repository.addReactionToMessage(chatId, messageId, emoji)
        }
    }

    fun deleteChat(chatId: String) {
        viewModelScope.launch {
            repository.deleteChat(chatId)
        }
    }

    fun setUserOnlineStatus(isOnline: Boolean) {
        viewModelScope.launch {
            repository.updateUserOnlineStatus(isOnline)
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.signOut()
            _activeChatId.value = null
        }
    }

    // App Update actions
    fun checkForUpdates(forceCheck: Boolean = false) {
        viewModelScope.launch {
            repository.checkForUpdates(forceCheck)
        }
    }

    fun startAppUpdateDownloadAndInstall() {
        viewModelScope.launch {
            repository.startAppUpdateDownloadAndInstall()
        }
    }

    fun broadcastServerUpdate(versionName: String, releaseNotes: String, isMandatory: Boolean = false) {
        viewModelScope.launch {
            repository.broadcastServerUpdate(versionName, releaseNotes, isMandatory)
        }
    }

    fun setAutoUpdateEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoUpdateEnabled(enabled)
        }
    }

    fun setUpdateDialogVisible(visible: Boolean) {
        viewModelScope.launch {
            repository.setUpdateDialogVisible(visible)
        }
    }

    fun dismissUpdateBanner() {
        viewModelScope.launch {
            repository.dismissUpdateBanner()
        }
    }

    fun setChatTheme(themeId: String) {
        viewModelScope.launch {
            repository.setChatTheme(themeId)
        }
    }

    fun setBubbleAccent(accentId: String) {
        viewModelScope.launch {
            repository.setBubbleAccent(accentId)
        }
    }

    fun setCustomWallpaperUri(uri: String) {
        viewModelScope.launch {
            repository.setCustomWallpaperUri(uri)
        }
    }

    fun toggleBlockUser(userId: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val isNowBlocked = repository.toggleBlockUser(userId)
            onResult(isNowBlocked)
        }
    }

    fun toggleMuteChat(chatId: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val isNowMuted = repository.toggleMuteChat(chatId)
            onResult(isNowMuted)
        }
    }

    fun togglePinChat(chatId: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val isNowPinned = repository.togglePinChat(chatId)
            onResult(isNowPinned)
        }
    }

    fun pinMessageInChat(chatId: String, message: Message?) {
        viewModelScope.launch {
            repository.pinMessageInChat(chatId, message)
        }
    }

    fun sendPollMessage(question: String, options: List<String>, allowMultiple: Boolean) {
        val chatId = _activeChatId.value ?: return
        viewModelScope.launch {
            repository.sendPollMessage(chatId, question, options, allowMultiple)
        }
    }

    fun voteInPoll(chatId: String, messageId: String, optionIndex: Int) {
        viewModelScope.launch {
            repository.voteInPoll(chatId, messageId, optionIndex)
        }
    }

    // Factory to easily construct this ViewModel in MainActivity or screens
    companion object {
        fun provideFactory(
            application: Application,
            repository: ChatRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ChatViewModel(application, repository) as T
            }
        }
    }
}
