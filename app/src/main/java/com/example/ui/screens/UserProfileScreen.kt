package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.rememberAsyncImagePainter
import com.example.data.models.User
import com.example.ui.theme.LiquidBackground
import com.example.ui.theme.LiquidGlassColors
import com.example.ui.theme.LiquidMotion
import com.example.ui.theme.liquidClickable
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassAccent
import com.example.ui.theme.liquidGlassPill
import com.example.ui.viewmodel.ChatViewModel
import kotlinx.coroutines.launch

/**
 * Dedicated "View Other User Profile" Screen.
 * Displays profile photo, name, username handle, online status, bio, quick actions
 * (Message, Audio Call, Video Call, Share), contact info, shared media, common groups,
 * and block/mute options.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(
    userId: String,
    viewModel: ChatViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToChat: (String) -> Unit,
    onInitiateCall: (receiverId: String, name: String, photoUrl: String, isVideo: Boolean) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var userProfile by remember { mutableStateOf<User?>(null) }
    var isLoadingUser by remember { mutableStateOf(true) }
    var showHdAvatarDialog by remember { mutableStateOf(false) }
    var previewMediaUrl by remember { mutableStateOf<String?>(null) }
    var activeTab by remember { mutableIntStateOf(0) } // 0: About, 1: Media, 2: Groups

    val otherUsers by viewModel.otherUsersState.collectAsState()
    val chats by viewModel.chatsState.collectAsState()
    val blockedUserIds by viewModel.blockedUserIdsState.collectAsState()
    val mutedChatIds by viewModel.mutedChatIdsState.collectAsState()

    val directChat = remember(chats, userId) {
        chats.firstOrNull { !it.isGroup && it.contactId == userId }
    }
    val directChatId = directChat?.chatId ?: ""
    val isBlocked = blockedUserIds.contains(userId)
    val isMuted = directChatId.isNotEmpty() && mutedChatIds.contains(directChatId)

    val chatMessages by remember(directChatId) {
        if (directChatId.isNotEmpty()) {
            viewModel.getMessagesFlowForChat(directChatId)
        } else {
            kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }.collectAsState(initial = emptyList())

    val sharedMediaMessages = remember(chatMessages) {
        chatMessages.filter { msg ->
            !msg.mediaUrl.isNullOrBlank() &&
                (msg.mediaType == "image" || msg.mediaType == "video" || msg.mediaType == "file")
        }.reversed()
    }

    // Fetch or resolve target user details
    LaunchedEffect(userId, otherUsers) {
        val foundInMemory = otherUsers.find { it.uid == userId }
        if (foundInMemory != null) {
            userProfile = foundInMemory
            isLoadingUser = false
        } else {
            coroutineScope.launch {
                val fetched = viewModel.getUserById(userId)
                if (fetched != null) {
                    userProfile = fetched
                } else {
                    val displayName = userId.replace("local_", "").replace("_", " ")
                        .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                    userProfile = User(
                        uid = userId,
                        name = displayName,
                        username = userId.replace("local_", ""),
                        email = "",
                        photoUrl = "https://api.dicebear.com/7.x/adventurer/png?seed=$userId",
                        about = "Hey there! I am using D messenger.",
                        isOnline = false,
                        phoneNumber = ""
                    )
                }
                isLoadingUser = false
            }
        }
    }

    val user = userProfile
    val contactName = user?.name ?: "User Profile"
    val avatarUrl = user?.photoUrl?.ifEmpty { "https://api.dicebear.com/7.x/adventurer/png?seed=$contactName" }
        ?: "https://api.dicebear.com/7.x/adventurer/png?seed=$contactName"
    val handle = if (!user?.username.isNullOrEmpty()) "@${user?.username}" else "@user"
    val phoneNumber = user?.phoneNumber?.trim().orEmpty()
    val emailAddress = user?.email?.trim().orEmpty()

    // Find common groups with this user
    val commonGroups = remember(chats, userId) {
        chats.filter { chat ->
            chat.isGroup && chat.groupMembersJson.split(",").contains(userId)
        }
    }

    val isDark = isSystemInDarkTheme()
    val glassTint = if (isDark) LiquidGlassColors.GlassFrostDark else LiquidGlassColors.GlassFrostLight
    val glassAlpha = if (isDark) 0.56f else 0.74f
    val glassBorderAlpha = if (isDark) 0.30f else 0.52f
    val primaryText = if (isDark) LiquidGlassColors.TextPrimaryDark else LiquidGlassColors.TextPrimaryLight
    val secondaryText = if (isDark) LiquidGlassColors.TextSecondaryDark else LiquidGlassColors.TextSecondaryLight
    val accentEmerald = Color(0xFF00A884)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

    LiquidBackground(isDarkTheme = isDark) {
        Scaffold(
            containerColor = Color.Transparent,
            modifier = Modifier
                .fillMaxSize()
                .testTag("user_profile_screen"),
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "User Profile",
                            fontWeight = FontWeight.Bold,
                            color = primaryText,
                            fontSize = 18.sp
                        )
                    },
                    navigationIcon = {
                        Box(
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .size(48.dp)
                                .liquidClickable { onNavigateBack() }
                                .testTag("user_profile_back_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .liquidGlassPill(alpha = if (isDark) 0.45f else 0.75f, borderAlpha = glassBorderAlpha, tint = glassTint),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = primaryText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    },
                    actions = {
                        Box(
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(48.dp)
                                .liquidClickable {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = ClipData.newPlainText("User Handle", "$contactName ($handle)")
                                    clipboard.setPrimaryClip(clip)
                                    Toast.makeText(context, "Copied profile info to clipboard", Toast.LENGTH_SHORT).show()
                                }
                                .testTag("user_profile_share_top_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .liquidGlassPill(alpha = if (isDark) 0.45f else 0.75f, borderAlpha = glassBorderAlpha, tint = glassTint),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share Profile",
                                    tint = primaryText,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        ) { innerPadding ->
            if (isLoadingUser) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = accentEmerald)
                }
            } else if (user != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Header Banner & Overlapping Avatar Section
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .padding(horizontal = 16.dp)
                    ) {
                        // Adaptive gradient cover banner in Liquid Glass Frame
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .liquidGlass(
                                    shape = RoundedCornerShape(28.dp),
                                    alpha = glassAlpha,
                                    borderAlpha = glassBorderAlpha,
                                    tint = glassTint
                                )
                                .clip(RoundedCornerShape(28.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = if (isDark) {
                                            listOf(Color(0xFF0A3A31), Color(0xFF0E5347), Color(0xFF13364C))
                                        } else {
                                            listOf(Color(0xFF008069), Color(0xFF00A884), Color(0xFF26C6DA))
                                        }
                                    )
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                (if (isDark) LiquidGlassColors.SubstrateDark1 else LiquidGlassColors.SubstrateLight1).copy(alpha = 0.65f)
                                            )
                                        )
                                    )
                            )
                        }

                    // Avatar in Center
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(y = (-6).dp)
                            .size(124.dp)
                            .liquidGlassPill(alpha = 0.85f, borderAlpha = 0.7f, tint = glassTint)
                            .border(3.dp, accentEmerald, CircleShape)
                            .liquidClickable { showHdAvatarDialog = true }
                            .semantics { contentDescription = "View Profile Photo HD" }
                            .testTag("other_user_avatar"),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = rememberAsyncImagePainter(model = avatarUrl),
                            contentDescription = "Avatar Photo",
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }
                }

                // Name & Status Title Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = contactName,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = handle,
                        fontSize = 14.sp,
                        color = accentEmerald,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Online Badge Pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .liquidGlassPill(
                                alpha = if (isDark) 0.45f else 0.72f,
                                borderAlpha = glassBorderAlpha,
                                tint = glassTint
                            )
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    if (user.isOnline) Color(0xFF25D366) else secondaryText.copy(alpha = 0.5f),
                                    CircleShape
                                )
                        )
                        Text(
                            text = if (user.isOnline) "Online Now" else "Last seen recently",
                            fontSize = 12.sp,
                            color = if (user.isOnline) accentEmerald else secondaryText,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Quick Action Buttons Row in Liquid Glass Dock
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(24.dp),
                            alpha = glassAlpha,
                            borderAlpha = glassBorderAlpha,
                            tint = glassTint
                        )
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    QuickActionButton(
                        icon = Icons.Default.Chat,
                        label = "Message",
                        color = accentEmerald,
                        labelColor = primaryText,
                        testTag = "user_profile_chat_btn",
                        onClick = {
                            viewModel.startChatWithContact(user) { chatId ->
                                onNavigateToChat(chatId)
                            }
                        }
                    )

                    QuickActionButton(
                        icon = Icons.Default.Call,
                        label = "Audio",
                        color = Color(0xFF007AFF),
                        labelColor = primaryText,
                        testTag = "user_profile_audio_call_btn",
                        onClick = {
                            onInitiateCall(user.uid, contactName, avatarUrl, false)
                        }
                    )

                    QuickActionButton(
                        icon = Icons.Default.Videocam,
                        label = "Video",
                        color = Color(0xFF007AFF),
                        labelColor = primaryText,
                        testTag = "user_profile_video_call_btn",
                        onClick = {
                            onInitiateCall(user.uid, contactName, avatarUrl, true)
                        }
                    )

                    QuickActionButton(
                        icon = Icons.Default.Share,
                        label = "Share",
                        color = Color(0xFFE91E63),
                        labelColor = primaryText,
                        testTag = "user_profile_share_btn",
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val details = buildString {
                                append("Contact: $contactName\nHandle: $handle")
                                if (phoneNumber.isNotEmpty()) append("\nPhone: $phoneNumber")
                            }
                            val clip = ClipData.newPlainText("Contact", details)
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(context, "Contact card copied!", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Liquid Glass Segmented Capsule Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            alpha = if (isDark) 0.45f else 0.68f,
                            borderAlpha = glassBorderAlpha,
                            tint = glassTint
                        )
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabTitles = listOf(
                        "About & Info",
                        "Media (${sharedMediaMessages.size})",
                        "Groups (${commonGroups.size})"
                    )
                    tabTitles.forEachIndexed { index, title ->
                        val isSelected = activeTab == index
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .then(
                                    if (isSelected) {
                                        Modifier.liquidGlassAccent(shape = CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .liquidClickable { activeTab = index }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = title,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else secondaryText,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Tab Content View with Fluid Directional Slide
                AnimatedContent(
                    targetState = activeTab,
                    label = "user_profile_tab_slide",
                    transitionSpec = {
                        val slideTween = LiquidMotion.fluidTween<androidx.compose.ui.unit.IntOffset>(240)
                        if (targetState > initialState) {
                            (slideInHorizontally(animationSpec = slideTween) { (it * 0.18f).toInt() } +
                                fadeIn(animationSpec = LiquidMotion.fluidTween(200))) togetherWith
                                (slideOutHorizontally(animationSpec = slideTween) { -(it * 0.18f).toInt() } +
                                    fadeOut(animationSpec = tween(150)))
                        } else {
                            (slideInHorizontally(animationSpec = slideTween) { -(it * 0.18f).toInt() } +
                                fadeIn(animationSpec = LiquidMotion.fluidTween(200))) togetherWith
                                (slideOutHorizontally(animationSpec = slideTween) { (it * 0.18f).toInt() } +
                                    fadeOut(animationSpec = tween(150)))
                        }
                    }
                ) { tabIndex ->
                    when (tabIndex) {
                    0 -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Bio Card
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlass(
                                        shape = RoundedCornerShape(22.dp),
                                        alpha = glassAlpha,
                                        borderAlpha = glassBorderAlpha,
                                        tint = glassTint
                                    )
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "ABOUT",
                                        fontSize = 11.sp,
                                        letterSpacing = 0.8.sp,
                                        color = accentEmerald,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = user.about.ifEmpty { "Hey there! I am using Messenger." },
                                        fontSize = 15.sp,
                                        color = primaryText,
                                        fontWeight = FontWeight.Normal
                                    )
                                }
                            }

                            // Contact Details Card
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlass(
                                        shape = RoundedCornerShape(22.dp),
                                        alpha = glassAlpha,
                                        borderAlpha = glassBorderAlpha,
                                        tint = glassTint
                                    )
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "CONTACT DETAILS",
                                        fontSize = 11.sp,
                                        letterSpacing = 0.8.sp,
                                        color = accentEmerald,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))

                                    // Phone (only show real phone if user added one)
                                    if (phoneNumber.isNotEmpty()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Phone, contentDescription = null, tint = secondaryText, modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column {
                                                Text(phoneNumber, color = primaryText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                                Text("Mobile Phone", color = secondaryText, fontSize = 11.sp)
                                            }
                                        }
                                        HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 4.dp))
                                    }

                                    // Email (if present)
                                    if (emailAddress.isNotEmpty()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Email, contentDescription = null, tint = secondaryText, modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column {
                                                Text(emailAddress, color = primaryText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                                Text("Email Address", color = secondaryText, fontSize = 11.sp)
                                            }
                                        }
                                        HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 4.dp))
                                    }

                                    // Handle
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = accentEmerald, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(handle, color = primaryText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                            Text("D messenger Handle", color = secondaryText, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }

                            // Notification & Privacy Settings Card
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlass(
                                        shape = RoundedCornerShape(22.dp),
                                        alpha = glassAlpha,
                                        borderAlpha = glassBorderAlpha,
                                        tint = glassTint
                                    )
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "NOTIFICATIONS & PRIVACY",
                                        fontSize = 11.sp,
                                        letterSpacing = 0.8.sp,
                                        color = accentEmerald,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = if (isMuted) Icons.Default.NotificationsOff else Icons.Default.Notifications,
                                                contentDescription = null,
                                                tint = secondaryText,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text("Mute Notifications", color = primaryText, fontSize = 14.sp)
                                        }
                                        Switch(
                                            checked = isMuted,
                                            onCheckedChange = {
                                                if (directChatId.isNotEmpty()) {
                                                    viewModel.toggleMuteChat(directChatId) { mutedNow ->
                                                        Toast.makeText(
                                                            context,
                                                            if (mutedNow) "Notifications muted for $contactName" else "Notifications unmuted",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                } else {
                                                    Toast.makeText(context, "Start a chat with $contactName first to mute notifications", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            modifier = Modifier.testTag("user_profile_mute_switch"),
                                            colors = SwitchDefaults.colors(checkedThumbColor = accentEmerald, checkedTrackColor = accentEmerald.copy(alpha = 0.35f))
                                        )
                                    }

                                    HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 8.dp))

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .liquidClickable {
                                                viewModel.toggleBlockUser(userId) { blockedNow ->
                                                    Toast.makeText(
                                                        context,
                                                        if (blockedNow) "Blocked $contactName" else "Unblocked $contactName",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                            .padding(vertical = 6.dp)
                                            .testTag("user_profile_block_row"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Block,
                                            contentDescription = null,
                                            tint = if (isBlocked) accentEmerald else Color(0xFFEF4444),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = if (isBlocked) "Unblock $contactName" else "Block $contactName",
                                            color = if (isBlocked) accentEmerald else Color(0xFFEF4444),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }

                                    HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 8.dp))

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .liquidClickable {
                                                Toast.makeText(context, "Report submitted for review. Thank you!", Toast.LENGTH_LONG).show()
                                            }
                                            .padding(vertical = 6.dp)
                                            .testTag("user_profile_report_row"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ThumbDown,
                                            contentDescription = null,
                                            tint = Color(0xFFEF4444),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = "Report Contact",
                                            color = Color(0xFFEF4444),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Text(
                                text = "Photos, Videos & Files Shared in Chat",
                                fontSize = 13.sp,
                                color = secondaryText,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                            if (sharedMediaMessages.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .liquidGlass(
                                            shape = RoundedCornerShape(22.dp),
                                            alpha = glassAlpha,
                                            borderAlpha = glassBorderAlpha,
                                            tint = glassTint
                                        )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PhotoLibrary,
                                            contentDescription = null,
                                            tint = secondaryText,
                                            modifier = Modifier.size(40.dp)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "No shared media or files yet",
                                            color = secondaryText,
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(3),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 120.dp, max = 360.dp)
                                ) {
                                    items(sharedMediaMessages, key = { it.messageId }) { msg ->
                                        Box(
                                            modifier = Modifier
                                                .aspectRatio(1f)
                                                .liquidGlass(
                                                    shape = RoundedCornerShape(14.dp),
                                                    alpha = glassAlpha,
                                                    borderAlpha = glassBorderAlpha,
                                                    tint = glassTint
                                                )
                                                .clickable {
                                                    if (msg.mediaType == "image" && !msg.mediaUrl.isNullOrBlank()) {
                                                        previewMediaUrl = msg.mediaUrl
                                                    } else if (directChatId.isNotEmpty()) {
                                                        onNavigateToChat(directChatId)
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            when (msg.mediaType) {
                                                "image" -> {
                                                    Image(
                                                        painter = rememberAsyncImagePainter(model = msg.mediaUrl),
                                                        contentDescription = "Shared Photo",
                                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)),
                                                        contentScale = ContentScale.Crop
                                                    )
                                                }
                                                "video" -> {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .clip(RoundedCornerShape(14.dp))
                                                            .background(Color(0xFF0F2027)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.PlayCircleFilled,
                                                            contentDescription = "Shared Video",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(34.dp)
                                                        )
                                                    }
                                                }
                                                else -> {
                                                    Column(
                                                        modifier = Modifier.padding(8.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.InsertDriveFile,
                                                            contentDescription = "Shared File",
                                                            tint = accentEmerald,
                                                            modifier = Modifier.size(28.dp)
                                                        )
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        Text(
                                                            text = msg.fileName.ifEmpty { "File" },
                                                            fontSize = 10.sp,
                                                            color = primaryText,
                                                            maxLines = 2,
                                                            textAlign = TextAlign.Center
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (commonGroups.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .liquidGlass(
                                            shape = RoundedCornerShape(22.dp),
                                            alpha = glassAlpha,
                                            borderAlpha = glassBorderAlpha,
                                            tint = glassTint
                                        )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Group,
                                            contentDescription = null,
                                            tint = secondaryText,
                                            modifier = Modifier.size(40.dp)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text("No groups in common", color = secondaryText, fontSize = 14.sp)
                                    }
                                }
                            } else {
                                commonGroups.forEach { group ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .liquidGlass(
                                                shape = RoundedCornerShape(18.dp),
                                                alpha = glassAlpha,
                                                borderAlpha = glassBorderAlpha,
                                                tint = glassTint
                                            )
                                            .liquidClickable { onNavigateToChat(group.chatId) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Image(
                                                painter = rememberAsyncImagePainter(
                                                    model = group.contactPhotoUrl.ifEmpty { "https://api.dicebear.com/7.x/identicon/png?seed=${group.contactName}" }
                                                ),
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(CircleShape),
                                                contentScale = ContentScale.Crop
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column {
                                                Text(group.contactName, color = primaryText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                                Text("${group.groupMembersJson.split(",").size} members", color = secondaryText, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
    }

    // HD Avatar Viewer Dialog
    if (showHdAvatarDialog) {
        Dialog(
            onDismissRequest = { showHdAvatarDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.9f))
                    .clickable { showHdAvatarDialog = false },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = rememberAsyncImagePainter(model = avatarUrl),
                        contentDescription = "Full Size Profile Photo",
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .border(2.dp, Color(0xFF25D366), RoundedCornerShape(24.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = contactName,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap anywhere to close",
                        color = Color.LightGray,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }

    // Shared Media Lightbox Dialog
    previewMediaUrl?.let { mediaUrl ->
        Dialog(
            onDismissRequest = { previewMediaUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { previewMediaUrl = null },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = rememberAsyncImagePainter(model = mediaUrl),
                    contentDescription = "Shared Photo Preview",
                    modifier = Modifier
                        .fillMaxWidth(0.94f)
                        .clip(RoundedCornerShape(18.dp)),
                    contentScale = ContentScale.Fit
                )
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
    labelColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .liquidClickable { onClick() }
            .padding(8.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .liquidGlassPill(
                    alpha = 0.25f,
                    borderAlpha = 0.55f,
                    tint = color
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            color = labelColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}
