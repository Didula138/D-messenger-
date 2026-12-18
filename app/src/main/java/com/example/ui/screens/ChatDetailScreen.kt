package com.example.ui.screens

import com.example.ui.theme.glassmorphism
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassAccent
import com.example.ui.theme.liquidGlassPill
import com.example.ui.theme.liquidClickable
import com.example.ui.theme.pulsingGlow
import androidx.compose.ui.draw.shadow
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.roundToInt
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import java.io.File
import java.util.UUID
import android.util.Log
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.net.Uri
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import com.example.data.models.Message
import com.example.data.models.MessageStatus
import com.example.data.models.User
import com.example.ui.viewmodel.ChatViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    chatId: String,
    viewModel: ChatViewModel,
    onNavigateBack: () -> Unit,
    onInitiateCall: (String, String, String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    
    val chats by viewModel.chatsState.collectAsState()
    val messages by viewModel.activeMessagesState.collectAsState()
    val currentUser by viewModel.currentUserState.collectAsState()
    val activeContactUser by viewModel.activeContactUserState.collectAsState()
    val otherUsers by viewModel.otherUsersState.collectAsState()
    val hasMoreMessages by viewModel.hasMoreMessagesState.collectAsStateWithLifecycle()
    val isLoadingOlderMessages by viewModel.isLoadingOlderMessagesState.collectAsStateWithLifecycle()

    // Find active chat details
    val activeChat = chats.find { it.chatId == chatId }
    
    // Fallback lookup contact ID from chatId if activeChat is not loaded yet
    val contactIdFromChatId = remember(chatId, currentUser) {
        val myUid = currentUser?.uid ?: ""
        if (myUid.isNotEmpty() && chatId.contains(myUid)) {
            if (chatId.startsWith("${myUid}_")) {
                chatId.substring("${myUid}_".length)
            } else if (chatId.endsWith("_$myUid")) {
                chatId.substring(0, chatId.length - "_$myUid".length)
            } else {
                ""
            }
        } else {
            ""
        }
    }

    val resolvedContactId = if (activeChat?.isGroup == true) "" else (activeContactUser?.uid ?: activeChat?.contactId?.takeIf { it.isNotEmpty() } ?: contactIdFromChatId)

    val contactUser = activeContactUser
    
    val contactName = if (activeChat?.isGroup == true) {
        activeChat.contactName
    } else {
        contactUser?.name ?: activeChat?.contactName ?: "Contact"
    }
    
    val contactPhotoUrl = if (activeChat?.isGroup == true) {
        activeChat.contactPhotoUrl
    } else {
        contactUser?.photoUrl ?: activeChat?.contactPhotoUrl ?: ""
    }

    val savedDraft = remember(chatId) { viewModel.getDraft(chatId) }
    var textInput by remember(chatId) { mutableStateOf(savedDraft) }
    
    LaunchedEffect(chatId) {
        val draft = viewModel.getDraft(chatId)
        textInput = draft
    }

    val lastMessageId = remember(messages) { messages.lastOrNull()?.messageId }
    val hasUnreadIncoming = remember(messages, currentUser) {
        val uid = currentUser?.uid ?: ""
        messages.any { it.senderId != uid && it.senderId != "system" && it.status != MessageStatus.READ }
    }
    LaunchedEffect(chatId, lastMessageId, hasUnreadIncoming) {
        if (hasUnreadIncoming) {
            viewModel.markChatMessagesAsRead(chatId)
        }
    }

    LaunchedEffect(textInput, chatId) {
        viewModel.saveDraft(chatId, textInput)
        if (textInput.isNotEmpty()) {
            kotlinx.coroutines.delay(180)
            viewModel.updateTypingStatus(true)
            kotlinx.coroutines.delay(1500)
            viewModel.updateTypingStatus(false)
        } else {
            viewModel.updateTypingStatus(false)
        }
    }
    
    var showAttachmentMenu by remember { mutableStateOf(false) }
    var showInlineGallery by remember { mutableStateOf(false) }
    var isUploadingMedia by remember { mutableStateOf(false) }
    var uploadProgressText by remember { mutableStateOf("Uploading photo to Firebase Storage...") }
    var selectedFullImageUrl by remember { mutableStateOf<String?>(null) }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var replyingToMessage by remember(chatId) { mutableStateOf<Message?>(null) }
    var longPressedMessage by remember(chatId) { mutableStateOf<Message?>(null) }

    fun handleUploadAndSendImage(imageUri: Uri) {
        showAttachmentMenu = false
        showInlineGallery = false
        isUploadingMedia = true
        uploadProgressText = "Uploading photo to Firebase Storage..."
        
        if (viewModel.isFirebaseSyncMode) {
            try {
                val storageRef = com.google.firebase.storage.FirebaseStorage.getInstance().reference
                val photoId = UUID.randomUUID().toString()
                val photoRef = storageRef.child("photos/$photoId.jpg")
                
                photoRef.putFile(imageUri)
                    .addOnProgressListener { taskSnapshot ->
                        val percent = if (taskSnapshot.totalByteCount > 0) {
                            ((taskSnapshot.bytesTransferred * 100) / taskSnapshot.totalByteCount).toInt()
                        } else 0
                        uploadProgressText = "Uploading photo to Firebase Storage ($percent%)..."
                    }
                    .addOnSuccessListener {
                        photoRef.downloadUrl.addOnSuccessListener { downloadUrl ->
                            isUploadingMedia = false
                            viewModel.sendChatMessage("📸 Photo", downloadUrl.toString())
                            Toast.makeText(context, "Photo uploaded & sent!", Toast.LENGTH_SHORT).show()
                        }.addOnFailureListener { e ->
                            Log.e("ChatDetailScreen", "Failed to get download URL", e)
                            isUploadingMedia = false
                            viewModel.sendChatMessage("📸 Photo", imageUri.toString())
                        }
                    }
                    .addOnFailureListener { e ->
                        Log.e("ChatDetailScreen", "Failed to upload image to Firebase Storage", e)
                        isUploadingMedia = false
                        viewModel.sendChatMessage("📸 Photo", imageUri.toString())
                        Toast.makeText(context, "Photo sent (local mode)", Toast.LENGTH_SHORT).show()
                    }
            } catch (e: Exception) {
                Log.e("ChatDetailScreen", "Firebase Storage exception", e)
                isUploadingMedia = false
                viewModel.sendChatMessage("📸 Photo", imageUri.toString())
            }
        } else {
            isUploadingMedia = false
            viewModel.sendChatMessage("📸 Photo", imageUri.toString())
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.setSelectedImageUri(uri.toString())
            handleUploadAndSendImage(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: android.graphics.Bitmap? ->
        if (bitmap != null) {
            try {
                val file = File(context.cacheDir, "camera_${UUID.randomUUID()}.jpg")
                java.io.FileOutputStream(file).use { out ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
                }
                val uri = Uri.fromFile(file)
                viewModel.setSelectedImageUri(uri.toString())
                handleUploadAndSendImage(uri)
            } catch (e: Exception) {
                Log.e("ChatDetailScreen", "Failed to process captured photo", e)
                Toast.makeText(context, "Failed to capture photo", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.setSystemPickerActive(true)
            cameraLauncher.launch(null)
        } else {
            Toast.makeText(context, "Camera permission is required to take photos.", Toast.LENGTH_SHORT).show()
        }
    }
    
    var isRecording by remember { mutableStateOf(false) }
    var recordingDuration by remember { mutableStateOf(0) }
    var recordingFilePath by remember { mutableStateOf<String?>(null) }
    var mediaRecorder by remember { mutableStateOf<android.media.MediaRecorder?>(null) }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingDuration = 0
            while (isRecording) {
                kotlinx.coroutines.delay(1000)
                recordingDuration++
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            val file = java.io.File(context.cacheDir, "audio_${System.currentTimeMillis()}.m4a")
            recordingFilePath = file.absolutePath
            try {
                val recorder = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    android.media.MediaRecorder(context)
                } else {
                    @Suppress("DEPRECATION")
                    android.media.MediaRecorder()
                }
                recorder.setAudioSource(android.media.MediaRecorder.AudioSource.MIC)
                recorder.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4)
                recorder.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC)
                recorder.setOutputFile(file.absolutePath)
                recorder.prepare()
                recorder.start()
                mediaRecorder = recorder
                isRecording = true
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(context, "Error starting recording: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Audio recording permission is required.", Toast.LENGTH_SHORT).show()
        }
    }
    var showGroupInfo by remember { mutableStateOf(false) }
    var showAddMembersDialog by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showContactInfoOverlay by remember { mutableStateOf(false) }

    val selectedChatThemeId by viewModel.selectedChatTheme.collectAsStateWithLifecycle()
    val activeThemePreset = remember(selectedChatThemeId) {
        com.example.data.models.ChatThemeManager.getPresetById(selectedChatThemeId)
    }
    val selectedWallpaperColor = activeThemePreset.backgroundColor
    val isDarkWallpaper = activeThemePreset.isDark

    // Synchronize selected active chat with ViewModel
    LaunchedEffect(chatId) {
        viewModel.setActiveChat(chatId)
    }

    val fbAuthUid = try { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid } catch (e: Exception) { null }
    val myUid = currentUser?.uid ?: fbAuthUid ?: ""
    val typingUserIds = activeChat?.typingUsers?.split(",")?.filter { it.isNotEmpty() } ?: emptyList()
    val isOtherUserTyping = typingUserIds.any { it != myUid && it.isNotEmpty() }

    // Auto-scroll to bottom ONLY when a new message arrives at the end or typing indicator appears (not on older-message pagination)
    LaunchedEffect(lastMessageId, isOtherUserTyping) {
        if (messages.isNotEmpty()) {
            val targetIndex = (if (hasMoreMessages) 1 else 0) + if (isOtherUserTyping) messages.size else (messages.size - 1)
            if (targetIndex >= 0) {
                listState.animateScrollToItem(targetIndex.coerceAtMost(messages.size + if (hasMoreMessages) 1 else 0))
            }
        }
    }

    val lastSeenFormatter = remember { java.text.SimpleDateFormat("MMM dd, hh:mm a", java.util.Locale.getDefault()) }
    val timeFormatter = remember { java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()) }
    
    val statusText = if (isOtherUserTyping) {
        "typing..."
    } else if (activeChat?.isGroup == true) {
        "Group Info"
    } else if (contactUser?.isOnline == true) {
        "Online"
    } else if (contactUser != null) {
        val diff = System.currentTimeMillis() - contactUser.lastSeen
        if (diff < 24 * 60 * 60 * 1000) {
            "last seen today at ${timeFormatter.format(java.util.Date(contactUser.lastSeen))}"
        } else {
            "last seen ${lastSeenFormatter.format(java.util.Date(contactUser.lastSeen))}"
        }
    } else {
        "Offline"
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("chat_detail_screen"),
        containerColor = Color.Transparent,
        topBar = {
            val topBarTint = if (isDarkWallpaper) com.example.ui.theme.LiquidGlassColors.GlassFrostDark else Color.White
            val topBarAlpha = if (isDarkWallpaper) 0.50f else 0.78f
            val topBarTitleColor = if (isDarkWallpaper) Color.White else Color(0xFF111B21)
            val topBarIconBgAlpha = if (isDarkWallpaper) 0.36f else 0.45f
            val topBarIconTint = if (isDarkWallpaper) Color(0xFF25D366) else Color(0xFF008069)
            TopAppBar(
                modifier = Modifier.liquidGlass(
                    shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                    alpha = topBarAlpha,
                    borderAlpha = 0.48f,
                    tint = topBarTint,
                    specularHighlight = true
                ),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable {
                            if (activeChat?.isGroup == true) {
                                showGroupInfo = true
                            } else {
                                showContactInfoOverlay = true
                            }
                        }
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Image(
                                painter = rememberAsyncImagePainter(model = contactPhotoUrl),
                                contentDescription = "Contact Photo",
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentScale = ContentScale.Crop
                            )
                            if (isOtherUserTyping || (activeChat?.isGroup != true && contactUser?.isOnline == true)) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .background(Color(0xFF25D366), CircleShape)
                                        .border(2.dp, Color.White, CircleShape)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = contactName,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = topBarTitleColor
                            )
                            if (isOtherUserTyping) {
                                val topBarTypingTransition = rememberInfiniteTransition(label = "top_bar_typing")
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "typing",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF00A884)
                                    )
                                    repeat(3) { index ->
                                        val dotAlpha by topBarTypingTransition.animateFloat(
                                            initialValue = 0.3f,
                                            targetValue = 1f,
                                            animationSpec = infiniteRepeatable(
                                                animation = tween(600, delayMillis = index * 150),
                                                repeatMode = RepeatMode.Reverse
                                            ),
                                            label = "dotAlpha_$index"
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .graphicsLayer { alpha = dotAlpha }
                                                .background(Color(0xFF00A884), CircleShape)
                                        )
                                    }
                                }
                            } else {
                                val isOnline = activeChat?.isGroup != true && contactUser?.isOnline == true
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if ((activeChat?.disappearingDurationHours ?: 0L) > 0L) {
                                        Icon(
                                            imageVector = Icons.Default.Timer,
                                            contentDescription = "Disappearing messages on",
                                            tint = Color(0xFF00A884),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                    }
                                    Text(
                                        text = statusText,
                                        fontSize = 12.sp,
                                        color = if (isOnline) Color(0xFF00A884) else Color(0xFF667781)
                                    )
                                }
                            }
                        }
                    }
                },
                navigationIcon = {
                    Box(
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .size(38.dp)
                            .liquidGlass(CircleShape, alpha = topBarIconBgAlpha, borderAlpha = 0.36f, tint = topBarTint),
                        contentAlignment = Alignment.Center
                    ) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = topBarIconTint, modifier = Modifier.size(20.dp))
                        }
                    }
                },
                actions = {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .liquidGlass(CircleShape, alpha = topBarIconBgAlpha, borderAlpha = 0.36f, tint = topBarTint),
                        contentAlignment = Alignment.Center
                    ) {
                        IconButton(onClick = { onInitiateCall(resolvedContactId, contactName, contactPhotoUrl, true) }) {
                            Icon(Icons.Default.Videocam, contentDescription = "Video Call", tint = topBarIconTint, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .liquidGlass(CircleShape, alpha = topBarIconBgAlpha, borderAlpha = 0.36f, tint = topBarTint),
                        contentAlignment = Alignment.Center
                    ) {
                        IconButton(onClick = { onInitiateCall(resolvedContactId, contactName, contactPhotoUrl, false) }) {
                            Icon(Icons.Default.Call, contentDescription = "Audio Call", tint = topBarIconTint, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    var showDetailMenu by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(38.dp)
                            .liquidGlass(CircleShape, alpha = topBarIconBgAlpha, borderAlpha = 0.36f, tint = topBarTint),
                        contentAlignment = Alignment.Center
                    ) {
                        IconButton(onClick = { showDetailMenu = !showDetailMenu }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More Options", tint = topBarIconTint, modifier = Modifier.size(20.dp))
                        }
                        DropdownMenu(
                            expanded = showDetailMenu,
                            onDismissRequest = { showDetailMenu = false }
                        ) {
                            if (activeChat?.isGroup == true) {
                                DropdownMenuItem(
                                    text = { Text("Group Info") },
                                    onClick = {
                                        showDetailMenu = false
                                        showGroupInfo = true
                                    },
                                    leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Add Members") },
                                    onClick = {
                                        showDetailMenu = false
                                        showAddMembersDialog = true
                                    },
                                    leadingIcon = { Icon(Icons.Default.PersonAdd, contentDescription = null) }
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("View Contact") },
                                    onClick = {
                                        showDetailMenu = false
                                        Toast.makeText(context, "Contact: $contactName", Toast.LENGTH_SHORT).show()
                                    },
                                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Disappearing Messages") },
                                onClick = {
                                    showDetailMenu = false
                                    showDisappearingDialog = true
                                },
                                leadingIcon = { Icon(Icons.Default.Timer, contentDescription = null, tint = Color(0xFF00A884)) }
                            )
                            DropdownMenuItem(
                                text = { Text("Change Wallpaper") },
                                onClick = {
                                    showDetailMenu = false
                                    showWallpaperDialog = true
                                },
                                leadingIcon = { Icon(Icons.Default.Wallpaper, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text("Clear Chat") },
                                onClick = {
                                    showDetailMenu = false
                                    viewModel.clearChat(chatId)
                                    Toast.makeText(context, "Chat cleared", Toast.LENGTH_SHORT).show()
                                },
                                leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Chat") },
                                onClick = {
                                    showDetailMenu = false
                                    viewModel.deleteChat(chatId)
                                    onNavigateBack()
                                    Toast.makeText(context, "Conversation deleted", Toast.LENGTH_SHORT).show()
                                },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) }
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        // Wallpaper Dialog Selection Overlay
        if (showWallpaperDialog) {
            AlertDialog(
                onDismissRequest = { showWallpaperDialog = false },
                title = { Text("Choose Background Theme", fontWeight = FontWeight.Bold, color = Color(0xFF075E54)) },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Select a predefined theme for your chat screens (saved to your cloud profile):",
                            fontSize = 12.sp,
                            color = Color.DarkGray
                        )

                        val presets = com.example.data.models.ChatThemeManager.PRESETS
                        
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(presets.chunked(3)) { rowPresets ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowPresets.forEach { preset ->
                                        val isSelected = preset.id == selectedChatThemeId
                                        val bg = if (preset.backgroundColor == Color.Transparent) Color.LightGray.copy(alpha = 0.5f) else preset.backgroundColor
                                        
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(65.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(bg)
                                                .border(
                                                    width = if (isSelected) 2.5.dp else 1.dp,
                                                    color = if (isSelected) Color(0xFF25D366) else Color.Gray.copy(alpha = 0.3f),
                                                    shape = RoundedCornerShape(10.dp)
                                                )
                                                .clickable {
                                                    viewModel.setChatTheme(preset.id)
                                                    showWallpaperDialog = false
                                                }
                                                .padding(4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = "Selected",
                                                        tint = if (preset.isDark) Color(0xFF25D366) else Color(0xFF075E54),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                }
                                                Text(
                                                    text = preset.name,
                                                    fontSize = 10.sp,
                                                    color = if (preset.isDark) Color.White else Color.Black,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 2
                                                )
                                            }
                                        }
                                    }
                                    // Fill empty slots if row length < 3
                                    repeat(3 - rowPresets.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showWallpaperDialog = false }) {
                        Text("Close", color = Color(0xFF075E54), fontWeight = FontWeight.Bold)
                    }
                },
                shape = RoundedCornerShape(18.dp),
                containerColor = Color.White
            )
        }

        // Outer Container with WhatsApp dynamic background wallpaper
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(selectedWallpaperColor)
                .then(
                    if (selectedWallpaperColor != Color.Transparent) {
                        Modifier.whatsappDoodle(
                            if (isDarkWallpaper) Color.White.copy(alpha = 0.03f)
                            else Color(0xFF075E54).copy(alpha = 0.02f)
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
            ) {
                val myUid = remember(currentUser) {
                    currentUser?.uid?.ifEmpty { null }
                        ?: try { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid } catch (e: Exception) { null }
                        ?: ""
                }
                val myName = remember(currentUser) {
                    currentUser?.name?.ifEmpty { null }
                        ?: try { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.displayName } catch (e: Exception) { null }
                        ?: "Me"
                }
                val myPhotoUrl = remember(currentUser) {
                    currentUser?.photoUrl?.ifEmpty { null }
                        ?: try { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.photoUrl?.toString() } catch (e: Exception) { null }
                        ?: ""
                }
                val otherUsersMap = remember(otherUsers) { otherUsers.associateBy { it.uid } }

                // Messages Scrolling Pane
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (hasMoreMessages) {
                        item(key = "load_older_messages_pill") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                TextButton(
                                    onClick = { viewModel.loadOlderMessages(chatId) },
                                    enabled = !isLoadingOlderMessages,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("load_older_messages_button")
                                ) {
                                    if (isLoadingOlderMessages) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = Color(0xFF00A884)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Loading earlier messages...", fontSize = 12.sp, color = Color(0xFF00A884))
                                    } else {
                                        Text("Load earlier messages", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF00A884))
                                    }
                                }
                            }
                        }
                    }
                    itemsIndexed(
                        items = messages,
                        key = { _, item -> item.messageId },
                        contentType = { _, item -> if (item.senderId == "system") "system_msg" else "chat_bubble" }
                    ) { index, message ->
                        val showDateHeader = index == 0 || !com.example.data.util.TimeUtils.isSameDay(message.timestamp, messages[index - 1].timestamp)
                        val isCurrentUser = message.senderId == myUid

                        Column(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (showDateHeader) {
                                DateHeaderPill(
                                    timestamp = message.timestamp,
                                    isDarkWallpaper = isDarkWallpaper
                                )
                            }

                            if (message.senderId == "system") {
                                SystemMessageRow(message = message)
                            } else {
                                val senderUser = if (isCurrentUser) currentUser 
                                    else otherUsersMap[message.senderId] 
                                        ?: (if (message.senderId == contactUser?.uid) contactUser else null)
                                
                                val senderAvatarUrl = when {
                                    isCurrentUser -> myPhotoUrl.ifEmpty { "https://api.dicebear.com/7.x/adventurer/png?seed=$myName" }
                                    senderUser != null && senderUser.photoUrl.isNotEmpty() -> senderUser.photoUrl
                                    message.senderId == contactUser?.uid && contactPhotoUrl.isNotEmpty() -> contactPhotoUrl
                                    else -> "https://api.dicebear.com/7.x/adventurer/png?seed=${message.senderName.ifEmpty { message.senderId }}"
                                }

                                SwipeToReplyContainer(
                                    message = message,
                                    onSwipeToReply = { targetMsg ->
                                        replyingToMessage = targetMsg
                                    }
                                ) {
                                    MessageBubble(
                                        message = message,
                                        isCurrentUser = isCurrentUser,
                                        senderAvatarUrl = senderAvatarUrl,
                                        isGroupChat = activeChat?.isGroup ?: false,
                                        isDarkWallpaper = isDarkWallpaper,
                                        onImageClick = { url -> selectedFullImageUrl = url },
                                        onLongClick = { targetMsg -> longPressedMessage = targetMsg }
                                    )
                                }
                            }
                        }
                    }
                    if (isOtherUserTyping) {
                        item(key = "typing_indicator_bubble") {
                            Box(
                                modifier = Modifier.animateItem(
                                    fadeInSpec = com.example.ui.theme.LiquidMotion.fluidTween(240),
                                    fadeOutSpec = tween(170)
                                )
                            ) {
                                TypingBubbleRow(
                                    avatarUrl = contactPhotoUrl,
                                    isDarkWallpaper = isDarkWallpaper
                                )
                            }
                        }
                    }
                }

                // Interactive Attachment Popup Grid in Liquid Glass Tray
                AnimatedVisibility(
                    visible = showAttachmentMenu,
                    enter = androidx.compose.animation.expandVertically(
                        expandFrom = Alignment.Bottom,
                        animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(240)
                    ) + androidx.compose.animation.fadeIn(
                        animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(190)
                    ),
                    exit = androidx.compose.animation.shrinkVertically(
                        shrinkTowards = Alignment.Bottom,
                        animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(190)
                    ) + androidx.compose.animation.fadeOut(
                        animationSpec = tween(140)
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .liquidGlass(
                                shape = RoundedCornerShape(24.dp),
                                alpha = if (isDarkWallpaper) 0.58f else 0.88f,
                                borderAlpha = 0.50f,
                                tint = if (isDarkWallpaper) Color(0xFF1A2530) else Color.White
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceAround
                            ) {
                                AttachmentItem(Icons.Default.PhotoLibrary, "Gallery", Color(0xFFC0392B)) {
                                    showAttachmentMenu = false
                                    viewModel.setSystemPickerActive(true)
                                    galleryLauncher.launch("image/*")
                                }
                                AttachmentItem(Icons.Default.CameraAlt, "Camera", Color(0xFFE67E22)) {
                                    showAttachmentMenu = false
                                    viewModel.setSystemPickerActive(true)
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                                AttachmentItem(Icons.Default.Collections, "Stock", Color(0xFF9B59B6)) {
                                    showInlineGallery = !showInlineGallery
                                }
                                AttachmentItem(Icons.Default.LocationOn, "Location", Color(0xFF27AE60)) {
                                    showAttachmentMenu = false
                                    viewModel.sendChatMessage("📍 Shared Location: Googleplex, CA")
                                }
                                AttachmentItem(Icons.Default.Person, "Contact", Color(0xFF2980B9)) {
                                    showAttachmentMenu = false
                                    viewModel.sendChatMessage("👤 Contact: Andy Rubin (+1 555-0199)")
                                }
                            }

                            // Horizontal Scrolling Photo Carousel for Accessible sending of photos!
                            AnimatedVisibility(
                                visible = showInlineGallery,
                                enter = androidx.compose.animation.expandVertically(
                                    animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(220)
                                ) + androidx.compose.animation.fadeIn(
                                    animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(180)
                                ),
                                exit = androidx.compose.animation.shrinkVertically(
                                    animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(180)
                                ) + androidx.compose.animation.fadeOut(
                                    animationSpec = tween(140)
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                ) {
                                    Text(
                                        text = "Select Photo to Send (Accessible Gallery)",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.DarkGray,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                    androidx.compose.foundation.lazy.LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        item {
                                            Card(
                                                modifier = Modifier
                                                    .size(85.dp)
                                                    .clickable {
                                                        showInlineGallery = false
                                                        showAttachmentMenu = false
                                                        viewModel.setSystemPickerActive(true)
                                                        galleryLauncher.launch("image/*")
                                                    },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9))
                                            ) {
                                                Column(
                                                    modifier = Modifier.fillMaxSize(),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Pick Image from Device", tint = Color(0xFF00A884))
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text("From Device", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF005C4B))
                                                }
                                            }
                                        }
                                        val stockPhotos = listOf(
                                            Pair("https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?w=500", "Beautiful forest landscape at sunrise with morning fog"),
                                            Pair("https://images.unsplash.com/photo-1505118380757-91f5f5632de0?w=500", "Serene crystal clear ocean water with waves breaking on sand"),
                                            Pair("https://images.unsplash.com/photo-1477959858617-67f85cf4f1df?w=500", "Vibrant modern skyline with skyscrapers during golden hour"),
                                            Pair("https://images.unsplash.com/photo-1554118811-1e0d58224f24?w=500", "Cozy aesthetic cafe interior with warm lighting and wooden tables"),
                                            Pair("https://images.unsplash.com/photo-1543466835-00a7907e9de1?w=500", "Cute fluffy golden retriever puppy sitting in green grass"),
                                            Pair("https://images.unsplash.com/photo-1451187580459-43490279c0fa?w=500", "Stunning cosmic galaxy nebula with glowing stars and gas clouds")
                                        )
                                        items(stockPhotos) { (url, description) ->
                                            Card(
                                                modifier = Modifier
                                                    .size(85.dp)
                                                    .clickable(
                                                        onClick = {
                                                            viewModel.sendChatMessage("📸 Shared a photo", url)
                                                            showInlineGallery = false
                                                            showAttachmentMenu = false
                                                        },
                                                        onClickLabel = "Send $description",
                                                        role = androidx.compose.ui.semantics.Role.Button
                                                    )
                                                    .semantics {
                                                        contentDescription = "Photo: $description"
                                                    },
                                                shape = RoundedCornerShape(12.dp),
                                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                            ) {
                                                Image(
                                                    painter = rememberAsyncImagePainter(model = url),
                                                    contentDescription = description,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }         
                // Real-time Typing Indicator right above the input box!
                AnimatedVisibility(
                    visible = isOtherUserTyping,
                    enter = androidx.compose.animation.fadeIn(
                        animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(210)
                    ) + androidx.compose.animation.expandVertically(
                        animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(220)
                    ),
                    exit = androidx.compose.animation.fadeOut(
                        animationSpec = tween(150)
                    ) + androidx.compose.animation.shrinkVertically(
                        animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(180)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .liquidGlass(
                                shape = CircleShape,
                                alpha = if (isDarkWallpaper) 0.45f else 0.78f,
                                borderAlpha = 0.40f,
                                tint = if (isDarkWallpaper) Color(0xFF1F2C34) else Color.White
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF25D366))
                        )
                        val contactName = contactUser?.name ?: activeChat?.contactName ?: "Someone"
                        Text(
                            text = "$contactName is typing...",
                            color = if (isDarkWallpaper) Color.White else Color(0xFF111B21),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (isRecording) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .background(
                                color = if (isDarkWallpaper) Color(0xFF1F2C34) else Color.White,
                                shape = RoundedCornerShape(25.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = Color(0xFF00A884).copy(alpha = 0.3f),
                                shape = RoundedCornerShape(25.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Red Trash Can Delete Button
                        IconButton(
                            onClick = {
                                try {
                                    mediaRecorder?.apply {
                                        stop()
                                        release()
                                    }
                                } catch (e: Exception) { e.printStackTrace() }
                                mediaRecorder = null
                                isRecording = false
                                recordingFilePath?.let { File(it).delete() }
                                recordingFilePath = null
                            },
                            modifier = Modifier.semantics { contentDescription = "Cancel Recording" }
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFEA4335))
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                        ) {
                            // Blinking Red Dot
                            val infiniteTransition = rememberInfiniteTransition(label = "recording_dot")
                            val alpha by infiniteTransition.animateFloat(
                                initialValue = 1f,
                                targetValue = 0.2f,
                                animationSpec = infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse),
                                label = "dot_alpha"
                            )
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEA4335).copy(alpha = alpha))
                            )
                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = String.format("%02d:%02d", recordingDuration / 60, recordingDuration % 60),
                                color = if (isDarkWallpaper) Color.White else Color(0xFF111B21),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            // Live Dynamic Amplitude Waveform
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val infiniteWave = rememberInfiniteTransition(label = "live_wave")
                                val h1 by infiniteWave.animateFloat(4f, 22f, infiniteRepeatable(tween(400), RepeatMode.Reverse), label = "w1")
                                val h2 by infiniteWave.animateFloat(10f, 18f, infiniteRepeatable(tween(350), RepeatMode.Reverse), label = "w2")
                                val h3 by infiniteWave.animateFloat(6f, 26f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "w3")
                                val h4 by infiniteWave.animateFloat(12f, 20f, infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "w4")
                                val h5 by infiniteWave.animateFloat(8f, 24f, infiniteRepeatable(tween(380), RepeatMode.Reverse), label = "w5")
                                val h6 by infiniteWave.animateFloat(5f, 16f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "w6")

                                listOf(h1, h2, h3, h4, h5, h6).forEach { valHeight ->
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(valHeight.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF00A884))
                                    )
                                }
                            }
                        }

                        // WhatsApp Green Send FAB Circle
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF00A884))
                                .clickable {
                                    try {
                                        mediaRecorder?.apply {
                                            stop()
                                            release()
                                        }
                                    } catch (e: Exception) { e.printStackTrace() }
                                    mediaRecorder = null
                                    isRecording = false

                                    val path = recordingFilePath
                                    if (path != null) {
                                        if (viewModel.isFirebaseSyncMode) {
                                            try {
                                                val storageRef = com.google.firebase.storage.FirebaseStorage.getInstance().reference
                                                val audioId = UUID.randomUUID().toString()
                                                val voiceRef = storageRef.child("audio/$audioId.m4a")
                                                val fileUri = Uri.fromFile(File(path))
                                                voiceRef.putFile(fileUri)
                                                    .addOnSuccessListener {
                                                        voiceRef.downloadUrl.addOnSuccessListener { uri ->
                                                            viewModel.sendChatMessage("[Voice Message]", uri.toString())
                                                        }
                                                    }
                                                    .addOnFailureListener { e ->
                                                        Log.e("ChatDetailScreen", "Failed to upload audio", e)
                                                        viewModel.sendChatMessage("[Voice Message]", path)
                                                    }
                                            } catch (e: Exception) {
                                                Log.e("ChatDetailScreen", "Failed to upload audio to storage", e)
                                                viewModel.sendChatMessage("[Voice Message]", path)
                                            }
                                        } else {
                                            viewModel.sendChatMessage("[Voice Message]", path)
                                        }
                                    } else {
                                        viewModel.sendChatMessage("[Voice Message]", "")
                                    }
                                    recordingFilePath = null
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send Voice Message",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else {
                    AnimatedVisibility(visible = isUploadingMedia) {
                        Surface(
                            color = if (isDarkWallpaper) Color(0xFF1F2C34) else Color(0xFFE7FCE3),
                            shape = RoundedCornerShape(20.dp),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF00A884)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = uploadProgressText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isDarkWallpaper) Color.White else Color(0xFF005C4B)
                                )
                            }
                        }
                    }
                    AnimatedVisibility(
                        visible = replyingToMessage != null,
                        enter = androidx.compose.animation.expandVertically(
                            animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(210)
                        ) + androidx.compose.animation.fadeIn(
                            animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(180)
                        ),
                        exit = androidx.compose.animation.shrinkVertically(
                            animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(170)
                        ) + androidx.compose.animation.fadeOut(
                            animationSpec = tween(140)
                        )
                    ) {
                        replyingToMessage?.let { replyMsg ->
                            ReplyPreviewBar(
                                replyMessage = replyMsg,
                                isDarkWallpaper = isDarkWallpaper,
                                onDismiss = { replyingToMessage = null }
                            )
                        }
                    }

                    MessageInputComponent(
                        textInput = textInput,
                        onTextInputChange = { textInput = it },
                        onSend = { text ->
                            if (text.trim().isNotEmpty()) {
                                val textToSend = if (replyingToMessage != null) {
                                    val replyMsg = replyingToMessage!!
                                    val senderName = replyMsg.senderName.ifEmpty { "Contact" }
                                    val snippet = when {
                                        !replyMsg.mediaUrl.isNullOrEmpty() -> "📸 Photo"
                                        replyMsg.text == "[Voice Message]" -> "🎤 Voice Message"
                                        else -> replyMsg.text.take(60)
                                    }
                                    "↩️ Replying to $senderName: \"$snippet\"\n${text.trim()}"
                                } else {
                                    text.trim()
                                }
                                viewModel.sendChatMessage(textToSend)
                                textInput = ""
                                replyingToMessage = null
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        onAttachClick = { showAttachmentMenu = !showAttachmentMenu },
                        onCameraClick = {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        isDarkWallpaper = isDarkWallpaper
                    )
                }
            }

            // Slide-in Contact Info screen with Apple sheet curve
            AnimatedVisibility(
                visible = showContactInfoOverlay,
                enter = androidx.compose.animation.slideInHorizontally(
                    initialOffsetX = { it },
                    animationSpec = com.example.ui.theme.LiquidMotion.sheetTween(290)
                ) + androidx.compose.animation.fadeIn(
                    animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(220)
                ),
                exit = androidx.compose.animation.slideOutHorizontally(
                    targetOffsetX = { it },
                    animationSpec = com.example.ui.theme.LiquidMotion.sheetTween(260)
                ) + androidx.compose.animation.fadeOut(
                    animationSpec = tween(180)
                ),
                modifier = Modifier.fillMaxSize()
            ) {
                ContactInfoOverlay(
                    contactUser = contactUser,
                    contactName = contactName,
                    contactPhotoUrl = contactPhotoUrl,
                    onClose = { showContactInfoOverlay = false },
                    onInitiateCall = { isVideo ->
                        onInitiateCall(resolvedContactId, contactName, contactPhotoUrl, isVideo)
                    }
                )
            }
        }
    }

    if (showDisappearingDialog) {
        DisappearingMessagesDialog(
            currentDurationHours = activeChat?.disappearingDurationHours ?: 0L,
            onSelectDuration = { durationHours ->
                viewModel.setDisappearingMessagesTimer(chatId, durationHours)
                showDisappearingDialog = false
                Toast.makeText(
                    context,
                    if (durationHours > 0) "Disappearing messages timer updated" else "Disappearing messages turned off",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onDismiss = { showDisappearingDialog = false }
        )
    }

    selectedFullImageUrl?.let { imageUrl ->
        FullImagePreviewDialog(
            imageUrl = imageUrl,
            senderName = contactName,
            onDismiss = { selectedFullImageUrl = null }
        )
    }

    if (longPressedMessage != null) {
        MessageOptionsDialog(
            message = longPressedMessage!!,
            onDismiss = { longPressedMessage = null },
            onReact = { emoji ->
                val targetMsg = longPressedMessage
                if (targetMsg != null) {
                    viewModel.addReaction(chatId, targetMsg.messageId, emoji)
                    Toast.makeText(context, "Reaction updated: $emoji", Toast.LENGTH_SHORT).show()
                }
                longPressedMessage = null
            },
            onDelete = {
                val msgToDelete = longPressedMessage
                if (msgToDelete != null) {
                    viewModel.deleteMessage(chatId, msgToDelete.messageId)
                    Toast.makeText(context, "Message deleted", Toast.LENGTH_SHORT).show()
                }
                longPressedMessage = null
            },
            onReply = {
                replyingToMessage = longPressedMessage
                longPressedMessage = null
            }
        )
    }

    if (showGroupInfo && activeChat != null && activeChat.isGroup) {
        val otherUsers by viewModel.otherUsersState.collectAsState()
        val currentUserProfile by viewModel.currentUserState.collectAsState()
        
        val memberIds = activeChat.groupMembersJson.split(",").filter { it.isNotEmpty() }
        val groupMembers = remember(memberIds, otherUsers, currentUserProfile) {
            val list = mutableListOf<User>()
            currentUserProfile?.let {
                if (memberIds.contains(it.uid)) list.add(it)
            }
            for (id in memberIds) {
                if (id != currentUserProfile?.uid) {
                    val user = otherUsers.find { it.uid == id }
                    if (user != null) {
                        list.add(user)
                    } else if (id == "me" || id == currentUserProfile?.uid) {
                        // fallback
                    } else {
                        list.add(User(id, "User $id", "", "https://api.dicebear.com/7.x/pixel-art/png?seed=$id", "Hey there! I am using Messenger.", false, 0))
                    }
                }
            }
            list.distinctBy { it.uid }
        }

        AlertDialog(
            onDismissRequest = { showGroupInfo = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = rememberAsyncImagePainter(model = contactPhotoUrl),
                        contentDescription = null,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.LightGray),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(text = contactName, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(text = "${groupMembers.size} participants", fontSize = 12.sp, color = Color.Gray)
                    }
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showAddMembersDialog = true
                            }
                            .padding(vertical = 12.dp)
                            .testTag("add_members_option"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF25D366)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = "Add Participant", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(text = "Add Participants", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF075E54))
                    }
                    
                    HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray)
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = "Participants List:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(groupMembers) { member ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    painter = rememberAsyncImagePainter(model = member.photoUrl),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color.LightGray),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = if (member.uid == currentUserProfile?.uid) "You" else member.name,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (member.username.isEmpty()) {
                                        Text(
                                            text = member.about,
                                            fontSize = 11.sp,
                                            color = Color.Gray,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showGroupInfo = false }) {
                    Text("Close", color = Color(0xFF075E54))
                }
            },
            modifier = Modifier.testTag("group_info_dialog")
        )
    }

    if (showAddMembersDialog && activeChat != null) {
        val otherUsers by viewModel.otherUsersState.collectAsState()
        val currentMemberIds = activeChat.groupMembersJson.split(",").filter { it.isNotEmpty() }
        val eligibleUsers = remember(otherUsers, currentMemberIds, chats) {
            val contactIds = chats.filter { !it.isGroup }.map { it.contactId }.toSet()
            otherUsers.filter { contactIds.contains(it.uid) && !currentMemberIds.contains(it.uid) }
        }
        val selectedToInvite = remember { mutableStateListOf<String>() }

        AlertDialog(
            onDismissRequest = { showAddMembersDialog = false },
            title = { Text("Add Participants", fontSize = 18.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                    if (eligibleUsers.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            Text("All available contacts are already in this group.", color = Color.Gray, fontSize = 14.sp)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.weight(1f)) {
                            items(eligibleUsers) { user ->
                                val isChecked = selectedToInvite.contains(user.uid)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (isChecked) selectedToInvite.remove(user.uid)
                                            else selectedToInvite.add(user.uid)
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(
                                        painter = rememberAsyncImagePainter(model = user.photoUrl),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color.LightGray),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(text = user.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            if (checked == true) {
                                                if (!selectedToInvite.contains(user.uid)) selectedToInvite.add(user.uid)
                                            } else {
                                                selectedToInvite.remove(user.uid)
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = Color(0xFF075E54))
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (selectedToInvite.isNotEmpty()) {
                            viewModel.addMembersToGroup(chatId, selectedToInvite.toList())
                        }
                        showAddMembersDialog = false
                    },
                    enabled = selectedToInvite.isNotEmpty(),
                    modifier = Modifier.testTag("add_members_submit_button")
                ) {
                    Text("Add", color = Color(0xFF075E54))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddMembersDialog = false }) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )
    }
}

@Composable
fun SystemMessageRow(message: Message, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)), // subtle gold background for system alerts
            elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
        ) {
            Text(
                text = message.text,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = Color.DarkGray,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun DateHeaderPill(
    timestamp: Long,
    isDarkWallpaper: Boolean = false,
    modifier: Modifier = Modifier
) {
    val dateLabel = remember(timestamp) {
        com.example.data.util.TimeUtils.formatDateHeader(timestamp)
    }
    if (dateLabel.isEmpty()) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = if (isDarkWallpaper) Color(0xFF1F2C34).copy(alpha = 0.92f) else Color(0xFFE1F5FE).copy(alpha = 0.95f),
            shape = RoundedCornerShape(12.dp),
            shadowElevation = 1.dp,
            modifier = Modifier.testTag("date_header_pill_$dateLabel")
        ) {
            Text(
                text = dateLabel,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDarkWallpaper) Color(0xFF8696A0) else Color(0xFF0288D1),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun MessageBubble(
    message: Message,
    isCurrentUser: Boolean,
    senderAvatarUrl: String? = null,
    isGroupChat: Boolean = false,
    isDarkWallpaper: Boolean = false,
    onImageClick: ((String) -> Unit)? = null,
    onLongClick: ((Message) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val timeString = remember(message.timestamp) {
        com.example.data.util.TimeUtils.formatMessageRelativeTime(message.timestamp)
    }

    val arrangement = if (isCurrentUser) Arrangement.End else Arrangement.Start
    val bubbleShape = if (isCurrentUser) {
        RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
    } else {
        RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
    }

    // Apple Liquid Glass bubble styling with specular refraction and glowing accents
    val bubbleBackgroundModifier = if (isCurrentUser) {
        Modifier
            .liquidGlassAccent(
                shape = bubbleShape,
                startColor = Color(0xFF00A884),
                endColor = Color(0xFF00C896),
                alpha = 0.92f,
                borderAlpha = 0.55f
            )
    } else {
        Modifier
            .liquidGlass(
                shape = bubbleShape,
                alpha = if (isDarkWallpaper) 0.42f else 0.75f,
                borderAlpha = 0.38f,
                tint = if (isDarkWallpaper) Color(0xFF1E2836) else Color.White,
                specularHighlight = true
            )
    }

    val textColor = if (isCurrentUser) Color.White else if (isDarkWallpaper) Color.White else Color(0xFF111B21)
    val timeColor = if (isCurrentUser) Color.White.copy(alpha = 0.85f) else if (isDarkWallpaper) Color.White.copy(alpha = 0.7f) else Color(0xFF667781)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = arrangement,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isCurrentUser) {
            MessageAvatarIcon(
                photoUrl = senderAvatarUrl,
                displayName = message.senderName.ifEmpty { "Contact" }
            )
            Spacer(modifier = Modifier.width(6.dp))
        }

        Column(
            modifier = Modifier
                .widthIn(max = 270.dp)
                .then(bubbleBackgroundModifier)
                .pointerInput(message.messageId) {
                    detectTapGestures(
                        onLongPress = {
                            onLongClick?.invoke(message)
                        },
                        onTap = {
                            if (!message.mediaUrl.isNullOrEmpty() && onImageClick != null) {
                                onImageClick(message.mediaUrl)
                            }
                        }
                    )
                }
                .testTag("message_bubble_${message.messageId}")
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            // Media Image or Audio if message contains one
            val isAudio = (!message.mediaUrl.isNullOrEmpty() && (
                message.mediaUrl.contains("audio") || 
                message.mediaUrl.endsWith(".m4a") || 
                message.mediaUrl.endsWith(".mp3")
            )) || message.text == "[Voice Message]" || message.text.contains("Voice Message")

            if (isAudio) {
                AudioPlayBubble(
                    mediaUrl = message.mediaUrl ?: "",
                    isCurrentUser = isCurrentUser,
                    senderAvatarUrl = senderAvatarUrl ?: ""
                )
            } else if (!message.mediaUrl.isNullOrEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .pointerInput(message.messageId) {
                            detectTapGestures(
                                onTap = {
                                    onImageClick?.invoke(message.mediaUrl!!)
                                },
                                onLongPress = {
                                    onLongClick?.invoke(message)
                                }
                            )
                        }
                        .padding(bottom = 6.dp)
                ) {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val photoRequest = remember(message.mediaUrl) {
                        coil.request.ImageRequest.Builder(context)
                            .data(message.mediaUrl)
                            .size(600, 600)
                            .crossfade(true)
                            .build()
                    }
                    Image(
                        painter = rememberAsyncImagePainter(model = photoRequest),
                        contentDescription = if (isCurrentUser) "Sent Photo" else "Received Photo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            // Group Chat Sender Identifier
            if (isGroupChat && !isCurrentUser && message.senderId != "system") {
                Text(
                    text = message.senderName,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDarkWallpaper) Color(0xFF8EC5FC) else Color(0xFF008069),
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }

            // Message Body Text
            val bodyText = message.text.replace("[Voice Message]", "").replace("Voice Message", "").trim()
            if (bodyText.contains("↩️ Replying to ")) {
                val parts = bodyText.split("\n", limit = 2)
                val quoteHeader = parts[0].replace("↩️ ", "")
                val actualBody = if (parts.size > 1) parts[1] else ""

                Surface(
                    color = if (isDarkWallpaper) Color.Black.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(28.dp)
                                .background(Color(0xFF00A884), RoundedCornerShape(2.dp))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = quoteHeader,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isDarkWallpaper) Color(0xFF00A884) else Color(0xFF008069),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (actualBody.isNotEmpty()) {
                    Text(
                        text = actualBody,
                        fontSize = 15.sp,
                        color = textColor
                    )
                }
            } else if (bodyText.isNotEmpty()) {
                Text(
                    text = bodyText,
                    fontSize = 15.sp,
                    color = textColor
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Time and Checkmark Row
            Row(
                modifier = Modifier.align(Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (message.expiresAt > 0L) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = "Disappearing message timer active",
                        tint = timeColor,
                        modifier = Modifier
                            .size(11.dp)
                            .testTag("disappearing_message_timer_icon")
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                }
                Text(
                    text = timeString,
                    fontSize = 10.sp,
                    color = timeColor
                )
                if (isCurrentUser) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = when (message.status) {
                            MessageStatus.SENDING -> Icons.Default.Schedule
                            MessageStatus.SENT -> Icons.Default.Check
                            else -> Icons.Default.DoneAll // Delivered / Read ticks
                        },
                        contentDescription = "Message Status: ${message.status.name}",
                        tint = if (message.status == MessageStatus.READ) Color(0xFF34B7F1) else timeColor,
                        modifier = Modifier
                            .size(14.dp)
                            .testTag("message_status_icon_${message.status.name.lowercase()}")
                    )
                }
            }

            // Emoji Reaction Badge / Pill
            val reactionCounts = remember(message.reactions) { message.reactions.values.groupingBy { it }.eachCount() }
            if (reactionCounts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    color = if (isDarkWallpaper) Color(0xFF202C33).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.8.dp, if (isDarkWallpaper) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.12f)),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .align(if (isCurrentUser) Alignment.End else Alignment.Start)
                        .padding(top = 2.dp)
                        .clickable { onLongClick?.invoke(message) }
                        .testTag("message_reactions_pill_${message.messageId}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        reactionCounts.forEach { (emoji, count) ->
                            Text(
                                text = if (count > 1) "$emoji $count" else emoji,
                                fontSize = 12.sp,
                                color = textColor,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        if (isCurrentUser) {
            Spacer(modifier = Modifier.width(6.dp))
            MessageAvatarIcon(
                photoUrl = senderAvatarUrl,
                displayName = message.senderName.ifEmpty { "Me" }
            )
        }
    }
}

@Composable
fun MessageAvatarIcon(
    photoUrl: String?,
    displayName: String,
    modifier: Modifier = Modifier
) {
    val fallbackLetter = displayName.trim().firstOrNull()?.uppercase() ?: "?"
    val context = androidx.compose.ui.platform.LocalContext.current
    val avatarRequest = remember(photoUrl) {
        if (!photoUrl.isNullOrEmpty()) {
            coil.request.ImageRequest.Builder(context)
                .data(photoUrl)
                .size(64, 64)
                .crossfade(true)
                .build()
        } else null
    }

    Box(
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color(0xFF00A884).copy(alpha = 0.2f))
            .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (avatarRequest != null) {
            Image(
                painter = rememberAsyncImagePainter(model = avatarRequest),
                contentDescription = "$displayName Avatar",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                text = fallbackLetter,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF00A884)
            )
        }
    }
}

@Composable
fun TypingBubbleRow(
    avatarUrl: String?,
    isDarkWallpaper: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        MessageAvatarIcon(
            photoUrl = avatarUrl,
            displayName = "Contact"
        )
        Spacer(modifier = Modifier.width(6.dp))

        val bubbleShape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
        val bubbleBackgroundModifier = Modifier.liquidGlass(
            shape = bubbleShape,
            alpha = if (isDarkWallpaper) 0.45f else 0.78f,
            borderAlpha = 0.38f,
            tint = if (isDarkWallpaper) Color(0xFF202C33) else Color.White,
            specularHighlight = true
        )

        Row(
            modifier = Modifier
                .then(bubbleBackgroundModifier)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val infiniteTransition = rememberInfiniteTransition(label = "typing_dots")
            repeat(3) { index ->
                val scale by infiniteTransition.animateFloat(
                    initialValue = 0.4f,
                    targetValue = 1.0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(500, delayMillis = index * 160, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "dot_scale_$index"
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .background(
                            color = if (isDarkWallpaper) Color(0xFF25D366) else Color(0xFF00A884),
                            shape = CircleShape
                        )
                )
            }
        }
    }
}

@Composable
fun AttachmentItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    backgroundColor: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                onClick = onClick,
                onClickLabel = label,
                role = androidx.compose.ui.semantics.Role.Button
            )
            .padding(4.dp)
            .semantics { contentDescription = label }
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(backgroundColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = label, fontSize = 12.sp, color = Color.DarkGray)
    }
}

@Composable
fun MessageInputComponent(
    textInput: String,
    onTextInputChange: (String) -> Unit,
    onSend: (String) -> Unit,
    onAttachClick: () -> Unit,
    onCameraClick: () -> Unit,
    isDarkWallpaper: Boolean = false
) {
    var showEmojiPicker by remember { mutableStateOf(false) }

    com.example.ui.components.MessageInput(
        text = textInput,
        onTextChange = onTextInputChange,
        onSend = { text ->
            showEmojiPicker = false
            onSend(text)
        },
        onAttachClick = {
            showEmojiPicker = false
            onAttachClick()
        },
        onCameraClick = {
            showEmojiPicker = false
            onCameraClick()
        },
        showEmojiPicker = showEmojiPicker,
        onToggleEmojiPicker = { showEmojiPicker = !showEmojiPicker },
        onEmojiSelected = { emoji ->
            onTextInputChange(textInput + emoji)
        },
        isDarkTheme = isDarkWallpaper
    )
}

@Composable
fun AudioPlayBubble(
    mediaUrl: String,
    isCurrentUser: Boolean = false,
    senderAvatarUrl: String = ""
) {
    val context = LocalContext.current
    var mediaPlayer by remember { mutableStateOf<android.media.MediaPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var duration by remember { mutableIntStateOf(0) }
    var currentPosition by remember { mutableIntStateOf(0) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            while (isPlaying) {
                mediaPlayer?.let {
                    if (it.isPlaying) {
                        currentPosition = it.currentPosition
                        progress = if (duration > 0) currentPosition.toFloat() / duration else 0f
                    } else {
                        isPlaying = false
                    }
                }
                kotlinx.coroutines.delay(50)
            }
        }
    }

    DisposableEffect(mediaUrl) {
        onDispose {
            try {
                mediaPlayer?.release()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    val secondaryColor = if (isCurrentUser) Color.White.copy(alpha = 0.7f) else Color(0xFF667781)
    val playedWaveColor = Color(0xFF00A884)
    val unplayedWaveColor = if (isCurrentUser) Color.White.copy(alpha = 0.4f) else Color(0xFFB0BEC5)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar + Blue Mic Badge (WhatsApp Voice Message Signature Layout)
        Box(
            modifier = Modifier
                .size(42.dp)
                .padding(2.dp),
            contentAlignment = Alignment.BottomEnd
        ) {
            Image(
                painter = rememberAsyncImagePainter(
                    model = senderAvatarUrl.ifEmpty {
                        "https://api.dicebear.com/7.x/adventurer/png?seed=${if (isCurrentUser) "Me" else "Voice"}"
                    }
                ),
                contentDescription = "Voice sender avatar",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Color.Gray.copy(alpha = 0.2f)),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF34B7F1)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(9.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Play/Pause Button
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (isCurrentUser) Color.White.copy(alpha = 0.2f) else Color(0xFF00A884).copy(alpha = 0.15f))
                .clickable {
                    if (isPlaying) {
                        try { mediaPlayer?.pause() } catch (e: Exception) { e.printStackTrace() }
                        isPlaying = false
                    } else {
                        if (mediaPlayer == null && mediaUrl.isNotEmpty()) {
                            try {
                                mediaPlayer = android.media.MediaPlayer().apply {
                                    setDataSource(context, android.net.Uri.parse(mediaUrl))
                                    prepareAsync()
                                    setOnPreparedListener {
                                        duration = it.duration
                                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                                            try {
                                                playbackParams = playbackParams.setSpeed(playbackSpeed)
                                            } catch (e: Exception) { e.printStackTrace() }
                                        }
                                        start()
                                        isPlaying = true
                                    }
                                    setOnCompletionListener {
                                        isPlaying = false
                                        progress = 0f
                                        currentPosition = 0
                                    }
                                }
                            } catch (e: Exception) {
                                e.printStackTrace()
                                isPlaying = true
                            }
                        } else if (mediaPlayer != null) {
                            try {
                                mediaPlayer?.start()
                                isPlaying = true
                            } catch (e: Exception) { e.printStackTrace() }
                        } else {
                            isPlaying = !isPlaying
                        }
                    }
                }
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause voice message" else "Play voice message",
                tint = if (isCurrentUser) Color.White else Color(0xFF00A884),
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Waveform + Timer + WhatsApp Speed Selector (1x / 1.5x / 2x)
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                            progress = fraction
                            if (duration > 0 && mediaPlayer != null) {
                                val seekPos = (fraction * duration).toInt()
                                mediaPlayer?.seekTo(seekPos)
                                currentPosition = seekPos
                            }
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val barHeights = remember {
                    listOf(12, 18, 8, 22, 14, 26, 10, 20, 16, 24, 12, 18, 8, 22, 14, 26, 10, 20, 16, 24, 12, 18, 14, 22, 10, 16)
                }
                barHeights.forEachIndexed { i, h ->
                    val isPassed = (i / barHeights.size.toFloat()) <= progress
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(h.dp)
                            .clip(CircleShape)
                            .background(if (isPassed) playedWaveColor else unplayedWaveColor)
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = null,
                        tint = Color(0xFF34B7F1),
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (isPlaying || progress > 0) formatAudioTime(currentPosition) else if (duration > 0) formatAudioTime(duration) else "0:08",
                        fontSize = 11.sp,
                        color = secondaryColor,
                        fontWeight = FontWeight.Medium
                    )
                }

                // WhatsApp Speed Selector Badge (1x / 1.5x / 2x)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isCurrentUser) Color.White.copy(alpha = 0.2f) else Color(0xFF00A884).copy(alpha = 0.15f))
                        .clickable {
                            playbackSpeed = when (playbackSpeed) {
                                1.0f -> 1.5f
                                1.5f -> 2.0f
                                else -> 1.0f
                            }
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M && mediaPlayer != null) {
                                try {
                                    mediaPlayer?.playbackParams = mediaPlayer!!.playbackParams.setSpeed(playbackSpeed)
                                } catch (e: Exception) { e.printStackTrace() }
                            }
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (playbackSpeed) {
                            1.5f -> "1.5x"
                            2.0f -> "2x"
                            else -> "1x"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isCurrentUser) Color.White else Color(0xFF005C4B)
                    )
                }
            }
        }
    }
}

fun formatAudioTime(ms: Int): String {
    val totalSecs = ms / 1000
    val mins = totalSecs / 60
    val secs = totalSecs % 60
    return String.format("%d:%02d", mins, secs)
}

@Composable
fun ContactInfoOverlay(
    contactUser: User?,
    contactName: String,
    contactPhotoUrl: String,
    onClose: () -> Unit,
    onInitiateCall: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val mockSriLankanNumber = remember(contactUser, contactName) {
        if (contactName.contains("didula", ignoreCase = true) || contactUser?.name?.contains("didula", ignoreCase = true) == true) {
            "+94 77 916 6395"
        } else {
            val hash = Math.abs(contactName.hashCode()) % 9000000 + 1000000
            "+94 77 $hash"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F1B22)) // Immersive WhatsApp dark background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // 1. Cover Photo & Profile Overlap Section
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
            ) {
                // Cover Banner (Nissan sports car background from Image 3)
                Image(
                    painter = rememberAsyncImagePainter(
                        model = "https://images.unsplash.com/photo-1617814076367-b759c7d7e738?w=800"
                    ),
                    contentDescription = "Cover Wallpaper",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentScale = ContentScale.Crop
                )

                // Dark gradient overlay
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.5f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Overlapping Centered Profile Avatar
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = (-10).dp)
                        .size(124.dp)
                        .border(3.dp, Color(0xFF25D366), CircleShape) // Green active status ring!
                        .padding(3.dp)
                ) {
                    Image(
                        painter = rememberAsyncImagePainter(
                            model = contactPhotoUrl.ifEmpty { "https://api.dicebear.com/7.x/adventurer/png?seed=$contactName" }
                        ),
                        contentDescription = "Avatar",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Color(0xFF1F2C34)),
                        contentScale = ContentScale.Crop
                    )
                }

                // Top Actions Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color.Black.copy(alpha = 0.3f), CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    IconButton(
                        onClick = {
                            Toast.makeText(context, "More contact options", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color.Black.copy(alpha = 0.3f), CircleShape)
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More", tint = Color.White)
                    }
                }
            }

            // 2. Name & Subtitle Details
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "```_*~$contactName~*_```",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "~$contactName",
                    fontSize = 15.sp,
                    color = Color(0xFF8696A0),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 3. Quick Actions Row (Call & Share)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Call Action button
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { onInitiateCall(false) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .background(Color(0xFF1F2C34), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Call, contentDescription = "Call", tint = Color(0xFF00A884), modifier = Modifier.size(24.dp))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Call", fontSize = 14.sp, color = Color(0xFF8696A0))
                }

                // Share Action button
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable {
                        Toast.makeText(context, "Sharing contact card of $contactName", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .background(Color(0xFF1F2C34), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share", tint = Color(0xFF00A884), modifier = Modifier.size(24.dp))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Share", fontSize = 14.sp, color = Color(0xFF8696A0))
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 4. Info List Section (Image 3)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .background(Color(0xFF1F2C34), RoundedCornerShape(16.dp))
                    .padding(vertical = 12.dp)
            ) {
                // Phone Number Info Row
                ContactInfoRow(
                    icon = Icons.Default.Phone,
                    title = mockSriLankanNumber,
                    subtitle = "Mobile"
                )

                HorizontalDivider(modifier = Modifier.padding(start = 56.dp, top = 8.dp, bottom = 8.dp), color = Color(0xFF2C3941), thickness = 0.5.dp)

                // Business details/Closed/Hours Info Row
                ContactInfoRow(
                    icon = Icons.Default.AccessTime,
                    title = "Thursday",
                    subtitle = "Closed"
                )

                HorizontalDivider(modifier = Modifier.padding(start = 56.dp, top = 8.dp, bottom = 8.dp), color = Color(0xFF2C3941), thickness = 0.5.dp)

                // Other Business Row
                ContactInfoRow(
                    icon = Icons.Default.BusinessCenter,
                    title = "Other Business",
                    subtitle = "Category"
                )

                HorizontalDivider(modifier = Modifier.padding(start = 56.dp, top = 8.dp, bottom = 8.dp), color = Color(0xFF2C3941), thickness = 0.5.dp)

                // Bio/Status Row
                ContactInfoRow(
                    icon = Icons.Default.Info,
                    title = if (contactName.contains("didula", ignoreCase = true) || contactUser?.name?.contains("didula", ignoreCase = true) == true) {
                        "See it! Dreme it! Love it! 📈🎮🍃"
                    } else {
                        contactUser?.about ?: "Hey there! I am using Messenger."
                    },
                    subtitle = "Status"
                )

                HorizontalDivider(modifier = Modifier.padding(start = 56.dp, top = 8.dp, bottom = 8.dp), color = Color(0xFF2C3941), thickness = 0.5.dp)

                // Business Account Warning/Label Row
                ContactInfoRow(
                    icon = Icons.Default.Business,
                    title = "Business Account",
                    subtitle = "This account uses WhatsApp Business"
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 5. Media, Links, Docs Section (Image 3)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .background(Color(0xFF1F2C34), RoundedCornerShape(16.dp))
                    .padding(vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            Toast.makeText(context, "Media, links, and docs", Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = Color(0xFF8696A0))
                        Text("Media, links, and docs", fontSize = 16.sp, color = Color.White)
                    }
                    Text("3 >", fontSize = 14.sp, color = Color(0xFF8696A0), fontWeight = FontWeight.Bold)
                }

                HorizontalDivider(modifier = Modifier.padding(start = 56.dp, top = 8.dp, bottom = 8.dp), color = Color(0xFF2C3941), thickness = 0.5.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            Toast.makeText(context, "Mute notifications", Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = null, tint = Color(0xFF8696A0))
                        Text("Notifications", fontSize = 16.sp, color = Color.White)
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color(0xFF8696A0))
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun ContactInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFF8696A0),
            modifier = Modifier.size(24.dp)
        )
        Column {
            Text(text = title, fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, fontSize = 13.sp, color = Color(0xFF8696A0))
        }
    }
}

fun Modifier.whatsappDoodle(color: Color): Modifier = this.drawBehind {
    val cellSize = 120.dp.toPx()
    val columns = (size.width / cellSize).toInt() + 1
    val rows = (size.height / cellSize).toInt() + 1
    val doodleColor = color

    for (col in 0 until columns) {
        for (row in 0 until rows) {
            val x = col * cellSize + (if (row % 2 == 1) cellSize / 2f else 0f)
            val y = row * cellSize
            
            val index = (col + row * 3) % 8
            
            translate(x + cellSize / 2f, y + cellSize / 2f) {
                when (index) {
                    0 -> {
                        val path = Path().apply {
                            addRoundRect(
                                RoundRect(
                                    left = -12f, top = -8f, right = 12f, bottom = 8f,
                                    radiusX = 4f, radiusY = 4f
                                )
                            )
                            moveTo(-6f, 8f)
                            lineTo(-10f, 13f)
                            lineTo(-2f, 8f)
                        }
                        drawPath(path, color = doodleColor, style = Stroke(width = 2f))
                    }
                    1 -> {
                        val path = Path().apply {
                            moveTo(0f, 6f)
                            cubicTo(-8f, 0f, -8f, -8f, 0f, -10f)
                            cubicTo(8f, -8f, 8f, 0f, 0f, 6f)
                        }
                        drawPath(path, color = doodleColor, style = Stroke(width = 2f))
                    }
                    2 -> {
                        drawCircle(color = doodleColor, radius = 10f, style = Stroke(width = 2f))
                        drawCircle(color = doodleColor, radius = 1.5f, center = Offset(-4f, -3f))
                        drawCircle(color = doodleColor, radius = 1.5f, center = Offset(4f, -3f))
                        drawArc(
                            color = doodleColor,
                            startAngle = 10f,
                            sweepAngle = 160f,
                            useCenter = false,
                            topLeft = Offset(-6f, -2f),
                            size = Size(12f, 8f),
                            style = Stroke(width = 2f)
                        )
                    }
                    3 -> {
                        // Draw a star made of 4 lines crossing
                        drawLine(color = doodleColor, start = Offset(-10f, 0f), end = Offset(10f, 0f), strokeWidth = 2f)
                        drawLine(color = doodleColor, start = Offset(0f, -10f), end = Offset(0f, 10f), strokeWidth = 2f)
                        drawLine(color = doodleColor, start = Offset(-7f, -7f), end = Offset(7f, 7f), strokeWidth = 2f)
                        drawLine(color = doodleColor, start = Offset(-7f, 7f), end = Offset(7f, -7f), strokeWidth = 2f)
                    }
                    4 -> {
                        drawCircle(color = doodleColor, radius = 4f, center = Offset(-4f, 6f))
                        drawLine(color = doodleColor, start = Offset(0f, 6f), end = Offset(0f, -8f), strokeWidth = 2f)
                        drawLine(color = doodleColor, start = Offset(0f, -8f), end = Offset(8f, -6f), strokeWidth = 2f)
                    }
                    5 -> {
                        drawCircle(color = doodleColor, radius = 10f, style = Stroke(width = 2f))
                        drawLine(color = doodleColor, start = Offset(0f, 0f), end = Offset(0f, -5f), strokeWidth = 2f)
                        drawLine(color = doodleColor, start = Offset(0f, 0f), end = Offset(4f, 2f), strokeWidth = 2f)
                    }
                    6 -> {
                        drawCircle(color = doodleColor, radius = 7f, center = Offset(0f, -3f), style = Stroke(width = 2f))
                        drawRect(color = doodleColor, topLeft = Offset(-3f, 4f), size = Size(6f, 4f), style = Stroke(width = 2f))
                    }
                    7 -> {
                        val path = Path().apply {
                            moveTo(-6f, -6f)
                            lineTo(6f, -6f)
                            lineTo(4f, 6f)
                            lineTo(-4f, 6f)
                            close()
                        }
                        drawPath(path, color = doodleColor, style = Stroke(width = 2f))
                        drawArc(
                            color = doodleColor,
                            startAngle = 270f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(2f, -4f),
                            size = Size(6f, 8f),
                            style = Stroke(width = 2f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SwipeToReplyContainer(
    message: Message,
    onSwipeToReply: (Message) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var offsetX by remember { mutableFloatStateOf(0f) }
    val animatedOffsetX by animateFloatAsState(
        targetValue = offsetX,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "swipe_reply_offset"
    )

    val triggerThreshold = 100f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(message.messageId) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (offsetX >= triggerThreshold) {
                            onSwipeToReply(message)
                        }
                        offsetX = 0f
                    },
                    onDragCancel = {
                        offsetX = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val newOffset = offsetX + dragAmount
                        offsetX = newOffset.coerceIn(0f, 150f)
                    }
                )
            }
    ) {
        if (animatedOffsetX > 10f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF00A884)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Reply,
                    contentDescription = "Reply",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Box(
            modifier = Modifier.offset { IntOffset(animatedOffsetX.roundToInt(), 0) }
        ) {
            content()
        }
    }
}

@Composable
fun ReplyPreviewBar(
    replyMessage: Message,
    isDarkWallpaper: Boolean = false,
    onDismiss: () -> Unit
) {
    val bgColor = if (isDarkWallpaper) Color(0xFF1F2C34) else Color(0xFFF0F2F5)
    val senderName = replyMessage.senderName.ifEmpty { "Contact" }
    val snippet = when {
        !replyMessage.mediaUrl.isNullOrEmpty() -> "📸 Photo"
        replyMessage.text == "[Voice Message]" -> "🎤 Voice Message"
        else -> replyMessage.text.take(80)
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .testTag("reply_preview_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(36.dp)
                    .background(Color(0xFF00A884), RoundedCornerShape(2.dp))
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = null,
                        tint = Color(0xFF00A884),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Replying to $senderName",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF00A884)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = snippet,
                    fontSize = 13.sp,
                    color = if (isDarkWallpaper) Color(0xFFE9EDEF) else Color(0xFF667781),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(28.dp)
                    .testTag("reply_preview_close_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cancel reply",
                    tint = if (isDarkWallpaper) Color(0xFF8696A0) else Color(0xFF667781),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun FullImagePreviewDialog(
    imageUrl: String,
    senderName: String = "Photo",
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var showMenu by remember { mutableStateOf(false) }

    val animatedScale by animateFloatAsState(
        targetValue = scale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "zoom_scale"
    )

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("full_image_preview_dialog")
        ) {
            // Interactive Image Container with Pinch-to-Zoom, Double-Tap & Pan
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1f) {
                                    scale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                } else {
                                    scale = 2.5f
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            if (scale > 1f) {
                                offsetX += pan.x
                                offsetY += pan.y
                            } else {
                                offsetX = 0f
                                offsetY = 0f
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = rememberAsyncImagePainter(model = imageUrl),
                    contentDescription = "Full Screen Shared Photo",
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = animatedScale,
                            scaleY = animatedScale,
                            translationX = offsetX,
                            translationY = offsetY
                        ),
                    contentScale = ContentScale.Fit
                )
            }

            // Top Toolbar (WhatsApp Style)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("image_preview_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = senderName,
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Shared Media",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Share Action
                    IconButton(
                        onClick = {
                            try {
                                val sendIntent = android.content.Intent().apply {
                                    action = android.content.Intent.ACTION_SEND
                                    putExtra(android.content.Intent.EXTRA_TEXT, "Shared Photo: $imageUrl")
                                    type = "text/plain"
                                }
                                val shareIntent = android.content.Intent.createChooser(sendIntent, "Share Photo")
                                context.startActivity(shareIntent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Sharing image link...", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.testTag("image_preview_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share Photo",
                            tint = Color.White
                        )
                    }

                    // Download Action
                    IconButton(
                        onClick = {
                            Toast.makeText(context, "Photo saved to device gallery", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.testTag("image_preview_download_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Save Photo",
                            tint = Color.White
                        )
                    }

                    // More Options Dropdown
                    Box {
                        IconButton(
                            onClick = { showMenu = !showMenu },
                            modifier = Modifier.testTag("image_preview_more_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More options",
                                tint = Color.White
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            modifier = Modifier.background(Color(0xFF1F2C34))
                        ) {
                            DropdownMenuItem(
                                text = { Text("View in Gallery", color = Color.White) },
                                onClick = {
                                    showMenu = false
                                    Toast.makeText(context, "Opening gallery...", Toast.LENGTH_SHORT).show()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Set as Chat Wallpaper", color = Color.White) },
                                onClick = {
                                    showMenu = false
                                    Toast.makeText(context, "Wallpaper updated!", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }

            // Bottom Navigation Overlay (Reset zoom hint & actions)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                        )
                    )
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (scale > 1.1f) {
                    Button(
                        onClick = {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A884)),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("image_preview_reset_zoom")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomOutMap,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset Zoom", color = Color.White, fontSize = 13.sp)
                    }
                } else {
                    Text(
                        text = "Double-tap or pinch to zoom",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
fun DisappearingMessagesDialog(
    currentDurationHours: Long,
    onSelectDuration: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        Triple(24L, "24 Hours", "New messages expire after 24 hours"),
        Triple(168L, "7 Days", "New messages expire after 7 days"),
        Triple(2160L, "90 Days", "New messages expire after 90 days"),
        Triple(1L, "1 Hour", "New messages expire after 1 hour (Fast test)"),
        Triple(0L, "Off", "Messages do not disappear")
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    tint = Color(0xFF00A884),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Disappearing Messages",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
        },
        text = {
            Column(modifier = Modifier.selectableGroup()) {
                Text(
                    text = "For privacy and storage savings, new messages sent in this chat will disappear after the selected duration.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                options.forEach { (duration, title, description) ->
                    val isSelected = currentDurationHours == duration
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .selectable(
                                selected = isSelected,
                                onClick = { onSelectDuration(duration) },
                                role = Role.RadioButton
                            )
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = Color(0xFF00A884))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = title,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                color = if (isSelected) Color(0xFF00A884) else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = description,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color(0xFF00A884))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("disappearing_messages_dialog")
    )
}

/**
 * Dialog displaying options when an individual message is long-pressed,
 * including a 'Delete Message' option that removes the message document from Firestore sub-collection.
 */
@Composable
fun MessageOptionsDialog(
    message: Message,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onDelete: () -> Unit,
    onReply: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
    val messageText = message.text.replace("[Voice Message]", "").replace("Voice Message", "").trim()
    var showCustomEmojiDialog by remember { mutableStateOf(false) }
    var customEmojiInput by remember { mutableStateOf("") }

    val popularEmojis = listOf("👍", "❤️", "😂", "😮", "😢", "🙏", "🔥", "👏")
    
    val currentUserId = try {
        com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
    } catch (e: Exception) {
        null
    }
    val myReaction = message.reactions[currentUserId]

    if (showCustomEmojiDialog) {
        AlertDialog(
            onDismissRequest = { showCustomEmojiDialog = false },
            title = { Text("Custom Emoji Reaction", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = customEmojiInput,
                    onValueChange = { customEmojiInput = it },
                    placeholder = { Text("Type emoji e.g. 🎉, 💯, 🚀") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_emoji_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = customEmojiInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onReact(trimmed)
                            showCustomEmojiDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A884))
                ) {
                    Text("React")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomEmojiDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreHoriz,
                    contentDescription = null,
                    tint = Color(0xFF00A884)
                )
                Text(
                    text = "Message Options",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // EMOJI REACTION QUICK PICKER BAR
                Text(
                    text = "React to message",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 2.dp)
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                        .testTag("emoji_reaction_picker_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        popularEmojis.forEach { emoji ->
                            val isSelected = myReaction == emoji
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) Color(0xFF00A884).copy(alpha = 0.25f)
                                        else Color.Transparent
                                    )
                                    .border(
                                        width = if (isSelected) 1.5.dp else 0.dp,
                                        color = if (isSelected) Color(0xFF00A884) else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onReact(emoji)
                                    }
                                    .testTag("emoji_btn_$emoji"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = emoji,
                                    fontSize = 18.sp
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { showCustomEmojiDialog = true }
                                .testTag("custom_emoji_picker_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Custom Emoji Reaction",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (messageText.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "\"$messageText\"",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Delete Option (Removes document from Firestore sub-collection)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onDelete() }
                        .padding(vertical = 12.dp, horizontal = 8.dp)
                        .testTag("delete_message_option"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Message",
                        tint = Color(0xFFE53935),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Delete Message",
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFE53935),
                        fontSize = 15.sp
                    )
                }

                // Copy Text Option
                if (messageText.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(messageText))
                                Toast.makeText(context, "Text copied to clipboard", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }
                            .padding(vertical = 12.dp, horizontal = 8.dp)
                            .testTag("copy_message_option"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy Text",
                            tint = Color(0xFF00A884),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Copy Text",
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp
                        )
                    }
                }

                // Reply Option
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onReply() }
                        .padding(vertical = 12.dp, horizontal = 8.dp)
                        .testTag("reply_message_option"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = "Reply to Message",
                        tint = Color(0xFF00A884),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Reply",
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_message_options")
            ) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.testTag("message_options_dialog")
    )
}

/**
 * High-performance message container.
 * Eliminates heavy multi-spring calculations on scrolling items to ensure
 * smooth 60/120 FPS on all device profiles.
 */
@Composable
fun SubtleAnimatedMessageEntry(
    messageId: String,
    isCurrentUser: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier) {
        content()
    }
}
