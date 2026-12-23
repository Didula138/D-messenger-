package com.example.ui.screens

import android.widget.Toast
import com.example.data.util.ApkSharingHelper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.ui.theme.glassmorphism
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassAccent
import com.example.ui.theme.liquidGlassPill
import com.example.ui.theme.liquidSheenSweep
import com.example.ui.theme.liquidClickable
import com.example.ui.theme.liquidPress
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.R
import androidx.activity.result.PickVisualMediaRequest
import com.example.data.models.CallLog
import com.example.data.models.Chat
import com.example.data.models.Community
import com.example.data.models.Message
import com.example.data.models.StarredMessageEntry
import com.example.data.models.Status
import com.example.data.models.User
import com.example.ui.viewmodel.ChatViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val StatusRingGradient = androidx.compose.ui.graphics.Brush.linearGradient(
    listOf(Color(0xFF00E5FF), Color(0xFF00A884), Color(0xFF25D366))
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: ChatViewModel,
    onNavigateToChat: (String) -> Unit,
    onNavigateToNewChat: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onInitiateCall: (String, String, String, Boolean) -> Unit,
    onNavigateToProfile: (() -> Unit)? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val isDark = isSystemInDarkTheme()
    val glassTint = if (isDark) com.example.ui.theme.LiquidGlassColors.GlassFrostDark else com.example.ui.theme.LiquidGlassColors.GlassFrostLight
    val primaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextPrimaryDark else com.example.ui.theme.LiquidGlassColors.TextPrimaryLight
    val secondaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextSecondaryDark else com.example.ui.theme.LiquidGlassColors.TextSecondaryLight
    val barGlassAlpha = if (isDark) 0.42f else 0.56f
    val pillGlassAlpha = if (isDark) 0.34f else 0.52f
    val dockGlassAlpha = if (isDark) 0.40f else 0.58f
    val glassBorderAlpha = if (isDark) 0.52f else 0.65f
    val brandAccent = if (isDark) Color(0xFF25D366) else Color(0xFF008069)

    var selectedTab by remember { mutableIntStateOf(0) }
    var activeFilter by remember { mutableStateOf("All") }

    val currentUser by viewModel.currentUserState.collectAsState()
    val chats by viewModel.chatsState.collectAsState()
    val otherUsers by viewModel.otherUsersState.collectAsState()
    val statuses by viewModel.statusesState.collectAsState()
    val callLogs by viewModel.callLogsState.collectAsState()
    val starredMessages by viewModel.starredMessagesState.collectAsState()
    val communities by viewModel.communitiesState.collectAsState()
    val globalMediaQuality by viewModel.mediaQualityState.collectAsState()
    val appUpdateState by viewModel.appUpdateState.collectAsState()
    val pinnedChatIds by viewModel.pinnedChatIdsState.collectAsState()
    val mutedChatIds by viewModel.mutedChatIdsState.collectAsState()

    var showStatusViewer by remember { mutableStateOf<Status?>(null) }
    var showAddStatusDialog by remember { mutableStateOf(false) }
    var newStatusText by remember { mutableStateOf("") }

    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var showStarredDialog by remember { mutableStateOf(false) }
    var showShareAppDialog by remember { mutableStateOf(false) }
    var showStartCallPickerDialog by remember { mutableStateOf(false) }
    var showCreateCommunityDialog by remember { mutableStateOf(false) }
    var addGroupTargetCommunity by remember { mutableStateOf<Community?>(null) }
    var confirmLeaveCommunity by remember { mutableStateOf<Community?>(null) }

    val chatCounts = remember(chats) {
        Triple(
            chats.size,
            chats.count { it.unreadCount > 0 },
            chats.count { it.isGroup }
        )
    }
    val totalUnreadBadge = remember(chats) { chats.sumOf { it.unreadCount } }

    // Filter and sort chats locally (pinned chats stay on top, then sorted by lastMessageTime)
    val filteredChats = remember(chats, searchQuery, activeFilter, pinnedChatIds) {
        val base = if (searchQuery.trim().isEmpty()) {
            chats
        } else {
            chats.filter {
                it.contactName.contains(searchQuery, ignoreCase = true) ||
                it.lastMessage.contains(searchQuery, ignoreCase = true)
            }
        }
        val filtered = when (activeFilter) {
            "Unread" -> base.filter { it.unreadCount > 0 }
            "Groups" -> base.filter { it.isGroup }
            else -> base
        }
        filtered.sortedWith(
            compareByDescending<Chat> { pinnedChatIds.contains(it.chatId) }
                .thenByDescending { it.lastMessageTime }
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        containerColor = Color.Transparent,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                        alpha = barGlassAlpha,
                        borderAlpha = glassBorderAlpha,
                        tint = glassTint,
                        specularHighlight = true
                    )
            ) {
                // Top Header Row - Fluidly morphs between Title Header and Search Bar
                androidx.compose.animation.AnimatedContent(
                    targetState = isSearching,
                    label = "home_search_header_morph",
                    transitionSpec = {
                        (androidx.compose.animation.fadeIn(animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(210)) +
                            androidx.compose.animation.scaleIn(initialScale = 0.96f, animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(210))) togetherWith
                            (androidx.compose.animation.fadeOut(animationSpec = tween(140)) +
                                androidx.compose.animation.scaleOut(targetScale = 0.96f, animationSpec = tween(140)))
                    }
                ) { searching ->
                    if (searching) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                isSearching = false
                                searchQuery = ""
                            }) {
                                Icon(Icons.Default.ArrowBack, contentDescription = "Stop Search", tint = brandAccent)
                            }
                            TextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search chats...", color = secondaryText) },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedTextColor = primaryText,
                                    unfocusedTextColor = primaryText,
                                    cursorColor = brandAccent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                modifier = Modifier.weight(1f).semantics { contentDescription = "Search input field" },
                                singleLine = true
                            )
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear", tint = secondaryText)
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                        Text(
                            text = "D messenger",
                            fontSize = 23.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = brandAccent
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .liquidGlass(CircleShape, alpha = pillGlassAlpha, borderAlpha = glassBorderAlpha, tint = glassTint)
                                        .liquidPress()
                                )
                                IconButton(
                                    onClick = { isSearching = true },
                                    modifier = Modifier.testTag("home_search_button")
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = "Search", tint = primaryText, modifier = Modifier.size(19.dp))
                                }
                            }

                            // WhatsApp Dropdown menu options
                            var showHomeMenu by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .liquidGlass(CircleShape, alpha = pillGlassAlpha, borderAlpha = glassBorderAlpha, tint = glassTint)
                                        .liquidPress()
                                )
                                IconButton(
                                    onClick = { showHomeMenu = !showHomeMenu },
                                    modifier = Modifier.testTag("home_more_button")
                                ) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "More Options", tint = primaryText, modifier = Modifier.size(19.dp))
                                }
                                DropdownMenu(
                                    expanded = showHomeMenu,
                                    onDismissRequest = { showHomeMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("New Group") },
                                        onClick = {
                                            showHomeMenu = false
                                            onNavigateToNewChat()
                                        },
                                        leadingIcon = { Icon(Icons.Default.GroupAdd, contentDescription = null, tint = Color(0xFF008069)) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Starred Messages") },
                                        onClick = {
                                            showHomeMenu = false
                                            showStarredDialog = true
                                        },
                                        leadingIcon = { Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFF008069)) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Share App & Link") },
                                        onClick = {
                                            showHomeMenu = false
                                            showShareAppDialog = true
                                        },
                                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = Color(0xFF008069)) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Profile") },
                                        onClick = {
                                            showHomeMenu = false
                                            onNavigateToProfile?.invoke() ?: onNavigateToSettings()
                                        },
                                        leadingIcon = { Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Color(0xFF008069)) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Settings") },
                                        onClick = {
                                            showHomeMenu = false
                                            onNavigateToSettings()
                                        },
                                        leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null, tint = Color(0xFF008069)) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Log Out") },
                                        onClick = {
                                            showHomeMenu = false
                                            viewModel.logout()
                                        },
                                        leadingIcon = { Icon(Icons.Default.ExitToApp, contentDescription = null, tint = Color.Red) }
                                    )
                                }
                                }
                            }
                        }
                    }
                }

                // Ask Meta AI or Search Pill + Filter Pills (Smoothly expands/collapses on Chats tab)
                AnimatedVisibility(
                    visible = selectedTab == 0,
                    enter = androidx.compose.animation.expandVertically(
                        animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(240)
                    ) + androidx.compose.animation.fadeIn(
                        animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(200)
                    ),
                    exit = androidx.compose.animation.shrinkVertically(
                        animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(180)
                    ) + androidx.compose.animation.fadeOut(
                        animationSpec = tween(140)
                    )
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .heightIn(min = 48.dp)
                                .liquidGlassPill(alpha = pillGlassAlpha, borderAlpha = glassBorderAlpha, tint = glassTint)
                                .liquidClickable { isSearching = true }
                                .padding(horizontal = 16.dp, vertical = 11.dp)
                                .testTag("home_search_pill"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search chats and contacts",
                                tint = brandAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Search chats & contacts...",
                                color = secondaryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Normal
                            )
                        }

                        // Filter Pills: All, Unread, Groups (Translucent Liquid glass pill buttons)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val (allCount, unreadCount, groupsCount) = chatCounts

                            listOf(
                                Triple("All", Icons.Default.Chat, allCount),
                                Triple("Unread", Icons.Default.MarkChatUnread, unreadCount),
                                Triple("Groups", Icons.Default.Groups, groupsCount)
                            ).forEach { (filterName, icon, count) ->
                                val isSelected = activeFilter == filterName
                                val pillScale = animateFloatAsState(
                                    targetValue = if (isSelected) 1.05f else 1.0f,
                                    animationSpec = com.example.ui.theme.LiquidMotion.fluidSpring(),
                                    label = "pill_scale_$filterName"
                                )
                                val contentTint by animateColorAsState(
                                    targetValue = if (isSelected) Color.White else primaryText,
                                    animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(180),
                                    label = "pill_tint_$filterName"
                                )
                                val pillModifier = if (isSelected) {
                                    Modifier
                                        .liquidGlassAccent(
                                            shape = CircleShape,
                                            startColor = Color(0xFF00A884),
                                            endColor = Color(0xFF00D4A8),
                                            alpha = 0.94f,
                                            borderAlpha = 0.72f
                                        )
                                        .liquidSheenSweep(trigger = activeFilter == filterName, shape = CircleShape)
                                } else {
                                    Modifier.liquidGlassPill(
                                        alpha = pillGlassAlpha,
                                        borderAlpha = glassBorderAlpha,
                                        tint = glassTint
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(38.dp)
                                        .graphicsLayer {
                                            scaleX = pillScale.value
                                            scaleY = pillScale.value
                                        }
                                        .then(pillModifier)
                                        .liquidClickable { activeFilter = filterName }
                                        .padding(horizontal = 14.dp)
                                        .testTag("filter_pill_$filterName"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = "$filterName category",
                                            tint = if (isSelected) Color.White else secondaryText,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = filterName,
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = contentTint
                                        )
                                        
                                        // Dynamic count badge
                                        if (count > 0 || filterName == "All") {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isSelected) Color.White.copy(alpha = 0.25f) 
                                                        else if (filterName == "Unread") Color(0xFF25D366)
                                                        else primaryText.copy(alpha = 0.12f)
                                                    )
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = count.toString(),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSelected || filterName == "Unread") Color.White else secondaryText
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
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                val tabs = remember {
                    listOf(
                        Triple(0, "Chats", Icons.Default.ChatBubble to Icons.Default.ChatBubbleOutline),
                        Triple(1, "Updates", Icons.Default.RadioButtonChecked to Icons.Default.RadioButtonChecked),
                        Triple(2, "Communities", Icons.Default.Groups to Icons.Default.Groups),
                        Triple(3, "Calls", Icons.Default.Call to Icons.Default.Call)
                    )
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = CircleShape,
                            alpha = dockGlassAlpha,
                            borderAlpha = glassBorderAlpha,
                            tint = glassTint,
                            specularHighlight = true
                        )
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    val density = LocalDensity.current
                    val tabWidth = maxWidth / tabs.size
                    val targetOffsetPx = with(density) { (tabWidth * selectedTab).toPx() }
                    val slidingOffsetPx = animateFloatAsState(
                        targetValue = targetOffsetPx,
                        animationSpec = com.example.ui.theme.LiquidMotion.fluidSpring(
                            dampingRatio = 0.88f,
                            stiffness = 400f
                        ),
                        label = "dock_sliding_lens_offset"
                    )

                    // Parallel liquid droplet stretch-and-rebound strictly in RenderNode graphicsLayer
                    val lensStretchX = remember { Animatable(1f) }
                    val lensSquashY = remember { Animatable(1f) }
                    var hasRenderedDock by remember { mutableStateOf(false) }
                    LaunchedEffect(selectedTab) {
                        if (!hasRenderedDock) {
                            hasRenderedDock = true
                        } else {
                            lensStretchX.snapTo(1.12f)
                            lensSquashY.snapTo(0.93f)
                            launch { lensStretchX.animateTo(1f, com.example.ui.theme.LiquidMotion.fluidTween(200)) }
                            launch { lensSquashY.animateTo(1f, com.example.ui.theme.LiquidMotion.fluidTween(200)) }
                        }
                    }

                    // Sliding Apple Liquid Glass Lens Pill behind active tab (zero relayout)
                    Box(
                        modifier = Modifier
                            .width(tabWidth)
                            .height(54.dp)
                            .graphicsLayer {
                                translationX = slidingOffsetPx.value
                                scaleX = lensStretchX.value
                                scaleY = lensSquashY.value
                            }
                            .liquidGlassAccent(
                                shape = CircleShape,
                                startColor = Color(0xFF00A884),
                                endColor = Color(0xFF00D4A8),
                                alpha = if (isDark) 0.90f else 0.95f,
                                borderAlpha = 0.76f
                            )
                            .liquidSheenSweep(trigger = selectedTab, shape = CircleShape, durationMillis = 460)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEach { (index, label, icons) ->
                            val isSelected = selectedTab == index
                            val iconScale = animateFloatAsState(
                                targetValue = if (isSelected) 1.14f else 1.0f,
                                animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(190),
                                label = "tab_icon_scale_$index"
                            )
                            val iconLiftPx = animateFloatAsState(
                                targetValue = if (isSelected) with(density) { (-1.5).dp.toPx() } else 0f,
                                animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(190),
                                label = "tab_icon_lift_$index"
                            )
                            val activeContentColor by animateColorAsState(
                                targetValue = if (isSelected) Color.White else secondaryText,
                                animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(180),
                                label = "tab_color_$index"
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .clip(CircleShape)
                                    .liquidClickable(pressedScale = 0.94f) { selectedTab = index }
                                    .testTag("bottom_tab_${label.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    val iconVector = if (isSelected) icons.first else icons.second

                                    BadgedBox(
                                        badge = {
                                            if (index == 0) {
                                                if (totalUnreadBadge > 0) {
                                                    Badge(containerColor = if (isSelected) Color.White else Color(0xFF25D366)) {
                                                        Text(
                                                            text = totalUnreadBadge.toString(),
                                                            color = if (isSelected) Color(0xFF008069) else Color.White,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            } else if (index == 1 && statuses.isNotEmpty()) {
                                                Badge(
                                                    containerColor = if (isSelected) Color.White else Color(0xFF25D366),
                                                    modifier = Modifier.size(6.dp)
                                                )
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = iconVector,
                                            contentDescription = label,
                                            tint = activeContentColor,
                                            modifier = Modifier
                                                .size(21.dp)
                                                .graphicsLayer {
                                                    scaleX = iconScale.value
                                                    scaleY = iconScale.value
                                                    translationY = iconLiftPx.value
                                                }
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = activeContentColor,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            AnimatedContent(
                targetState = selectedTab,
                label = "fab_transition",
                transitionSpec = {
                    (fadeIn(animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(210)) +
                        scaleIn(initialScale = 0.72f, animationSpec = com.example.ui.theme.LiquidMotion.jellySpring())) togetherWith
                        (fadeOut(animationSpec = tween(120)) +
                            scaleOut(targetScale = 0.78f, animationSpec = tween(130)))
                }
            ) { targetTab ->
                when (targetTab) {
                    0 -> {
                        // New chat FAB (Apple Liquid Glass FAB)
                        FloatingActionButton(
                            onClick = onNavigateToNewChat,
                            containerColor = Color.Transparent,
                            contentColor = Color.White,
                            shape = CircleShape,
                            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                            modifier = Modifier
                                .liquidGlassAccent(
                                    shape = CircleShape,
                                    startColor = Color(0xFF00A884),
                                    endColor = Color(0xFF00D494),
                                    alpha = 0.95f,
                                    borderAlpha = 0.65f
                                )
                                .testTag("fab_new_chat")
                                .semantics { contentDescription = "Start New Chat" }
                        ) {
                            Icon(Icons.Default.Chat, contentDescription = null, tint = Color.White)
                        }
                    }
                    1 -> {
                        // New status FAB
                        FloatingActionButton(
                            onClick = { showAddStatusDialog = true },
                            containerColor = Color.Transparent,
                            contentColor = Color.White,
                            shape = CircleShape,
                            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                            modifier = Modifier
                                .liquidGlassAccent(
                                    shape = CircleShape,
                                    startColor = Color(0xFF00A884),
                                    endColor = Color(0xFF00D494),
                                    alpha = 0.95f,
                                    borderAlpha = 0.65f
                                )
                                .testTag("fab_new_status")
                                .semantics { contentDescription = "Add New Status" }
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White)
                        }
                    }
                    2 -> {
                        if (communities.isNotEmpty()) {
                            FloatingActionButton(
                                onClick = { showCreateCommunityDialog = true },
                                containerColor = Color.Transparent,
                                contentColor = Color.White,
                                shape = CircleShape,
                                elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                                modifier = Modifier
                                    .liquidGlassAccent(
                                        shape = CircleShape,
                                        startColor = Color(0xFF00A884),
                                        endColor = Color(0xFF00D494),
                                        alpha = 0.95f,
                                        borderAlpha = 0.65f
                                    )
                                    .testTag("fab_new_community")
                                    .semantics { contentDescription = "Create Community" }
                            ) {
                                Icon(Icons.Default.GroupAdd, contentDescription = null, tint = Color.White)
                            }
                        }
                    }
                    3 -> {
                        // Start a call via contact picker dialog
                        FloatingActionButton(
                            onClick = { showStartCallPickerDialog = true },
                            containerColor = Color.Transparent,
                            contentColor = Color.White,
                            shape = CircleShape,
                            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                            modifier = Modifier
                                .liquidGlassAccent(
                                    shape = CircleShape,
                                    startColor = Color(0xFF00A884),
                                    endColor = Color(0xFF00D494),
                                    alpha = 0.95f,
                                    borderAlpha = 0.65f
                                )
                                .testTag("fab_new_call")
                                .semantics { contentDescription = "Start New Call" }
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null, tint = Color.White)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.Transparent)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = selectedTab,
                        label = "tab_content_transition",
                        transitionSpec = {
                            val slideTween = com.example.ui.theme.LiquidMotion.fluidTween<androidx.compose.ui.unit.IntOffset>(200)
                            val fadeInTween = com.example.ui.theme.LiquidMotion.fluidTween<Float>(170)
                            val fadeOutTween = tween<Float>(110)
                            if (targetState > initialState) {
                                (slideInHorizontally(animationSpec = slideTween) { width -> (width * 0.09f).toInt() } +
                                    fadeIn(animationSpec = fadeInTween)) togetherWith
                                    (slideOutHorizontally(animationSpec = slideTween) { width -> (-width * 0.06f).toInt() } +
                                        fadeOut(animationSpec = fadeOutTween))
                            } else {
                                (slideInHorizontally(animationSpec = slideTween) { width -> (-width * 0.09f).toInt() } +
                                    fadeIn(animationSpec = fadeInTween)) togetherWith
                                    (slideOutHorizontally(animationSpec = slideTween) { width -> (width * 0.06f).toInt() } +
                                        fadeOut(animationSpec = fadeOutTween))
                            }
                        }
                    ) { targetTab ->
                        when (targetTab) {
                            0 -> ChatsList(chats = filteredChats, viewModel = viewModel, onChatClick = onNavigateToChat)
                            1 -> StatusList(
                                currentUser = currentUser,
                                statuses = statuses,
                                onStatusClick = { showStatusViewer = it },
                                onAddStatusClick = { showAddStatusDialog = true }
                            )
                            2 -> CommunitiesList(
                                communities = communities,
                                chats = chats,
                                onOpenChat = onNavigateToChat,
                                onOpenCreateCommunity = { showCreateCommunityDialog = true },
                                onOpenAddGroup = { community -> addGroupTargetCommunity = community },
                                onRequestLeaveCommunity = { community -> confirmLeaveCommunity = community }
                            )
                            3 -> CallLogsList(
                                callLogs = callLogs,
                                onCallClick = { log -> onInitiateCall(log.contactId, log.contactName, log.contactPhotoUrl, log.isVideo) }
                            )
                        }
                    }
                }
            }

            // Fullscreen story status viewer (Polished design feature!)
            showStatusViewer?.let { status ->
                StatusViewerDialog(
                    initialStatus = status,
                    allStatuses = statuses,
                    currentUserId = currentUser?.uid ?: "",
                    viewModel = viewModel,
                    onDismiss = { showStatusViewer = null }
                )
            }

            // Status creation dialog
            if (showAddStatusDialog) {
                val statusBgColors = listOf(
                    0xFF075E54, // Classic Teal
                    0xFF1C273A, // Midnight Blue
                    0xFF673AB7, // Deep Purple
                    0xFFE91E63, // Sunset Pink
                    0xFFE65100, // Burnt Orange
                    0xFF00838F, // Cyan Blue
                    0xFF2E7D32  // Dark Green
                )

                val stockPhotos = listOf(
                    Pair("https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?w=600", "🌅 Sunrise"),
                    Pair("https://images.unsplash.com/photo-1507525428034-b723cf961d3e?w=600", "🏖️ Beach"),
                    Pair("https://images.unsplash.com/photo-1513836279014-a89f7a76ae86?w=600", "🌿 Forest"),
                    Pair("https://images.unsplash.com/photo-1543466835-00a7907e9de1?w=600", "🐕 Puppy"),
                    Pair("https://images.unsplash.com/photo-1519751138087-5bf79df62d5b?w=600", "☕ Cafe")
                )

                val stockVideos = listOf(
                    Pair("https://assets.mixkit.co/videos/preview/mixkit-forest-stream-in-the-sunlight-529-large.mp4", "🌊 Stream"),
                    Pair("https://assets.mixkit.co/videos/preview/mixkit-waves-breaking-in-the-ocean-1527-large.mp4", "🏄‍♂️ Waves"),
                    Pair("https://assets.mixkit.co/videos/preview/mixkit-abstract-glowing-particles-background-1002-large.mp4", "✨ Glow"),
                    Pair("https://assets.mixkit.co/videos/preview/mixkit-rain-falling-on-a-window-pane-1536-large.mp4", "🌧️ Rain")
                )

                var activeStatusType by remember { mutableStateOf("text") } // "text", "photo", "video"
                var selectedBgColorIndex by remember { mutableIntStateOf(0) }
                var selectedPhotoUrl by remember { mutableStateOf(stockPhotos[0].first) }
                var selectedVideoUrl by remember { mutableStateOf(stockVideos[0].first) }
                var statusCaptionText by remember { mutableStateOf("") }
                var localMediaQuality by remember { mutableStateOf(globalMediaQuality) }

                val photoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        val uriStr = uri.toString()
                        viewModel.setSelectedImageUri(uriStr)
                        selectedPhotoUrl = uriStr
                    }
                }

                val videoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        selectedVideoUrl = uri.toString()
                    }
                }

                AlertDialog(
                    onDismissRequest = { showAddStatusDialog = false },
                    title = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Share Status Update", color = brandAccent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(brandAccent.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = when(localMediaQuality) {
                                        "4K Ultra HD" -> "💎 4K"
                                        "HD 1080p" -> "📺 HD"
                                        else -> "⚡ Standard"
                                    },
                                    color = brandAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    },
                    text = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Quality Selector Pill Row
                            Text("Upload Quality & Resolution:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    Triple("Standard", "⚡ Std", MaterialTheme.colorScheme.onSurfaceVariant),
                                    Triple("HD 1080p", "📺 HD", Color(0xFF00A884)),
                                    Triple("4K Ultra HD", "💎 4K", Color(0xFFFFB300))
                                ).forEach { (qualKey, qualLabel, qualColor) ->
                                    val isSelected = localMediaQuality == qualKey
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (isSelected) qualColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant)
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) qualColor else Color.Transparent,
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                            .clickable {
                                                localMediaQuality = qualKey
                                                viewModel.setMediaQuality(qualKey)
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = qualLabel,
                                            color = if (isSelected) qualColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }

                            // High fidelity pill selectors for status type (exactly like modern WhatsApp!)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    Pair("text", "📝 Text"),
                                    Pair("photo", "📸 Photo"),
                                    Pair("video", "🎥 Video")
                                ).forEach { (type, label) ->
                                    val selected = activeStatusType == type
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(if (selected) Color(0xFF00A884) else MaterialTheme.colorScheme.surfaceVariant)
                                            .clickable { activeStatusType = type }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }

                            when (activeStatusType) {
                                "text" -> {
                                    OutlinedTextField(
                                        value = statusCaptionText,
                                        onValueChange = { statusCaptionText = it },
                                        label = { Text("What's on your mind?") },
                                        placeholder = { Text("Type status message...") },
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                            cursorColor = brandAccent,
                                            focusedBorderColor = brandAccent,
                                            focusedLabelColor = brandAccent
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(100.dp)
                                            .testTag("status_text_input")
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Text("Choose Background Color:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(6.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        statusBgColors.forEachIndexed { index, colorVal ->
                                            val isSelected = selectedBgColorIndex == index
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(colorVal))
                                                    .border(
                                                        width = if (isSelected) 3.dp else 1.dp,
                                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                                        shape = CircleShape
                                                    )
                                                    .clickable { selectedBgColorIndex = index },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isSelected) {
                                                    Icon(Icons.Default.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                                "photo" -> {
                                    // Gallery Picker Action Button
                                    Button(
                                        onClick = {
                                            viewModel.setSystemPickerActive(true)
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF008069)),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = Color.White)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Choose Photo from Gallery", color = Color.White, fontWeight = FontWeight.Bold)
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text("Or Select Sample Photo:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(6.dp))

                                    androidx.compose.foundation.lazy.LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        items(stockPhotos) { (url, label) ->
                                            val isSelected = selectedPhotoUrl == url
                                            Box(
                                                modifier = Modifier
                                                    .size(64.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .border(
                                                        width = if (isSelected) 3.dp else 0.dp,
                                                        color = if (isSelected) Color(0xFF00A884) else Color.Transparent,
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .clickable(
                                                        onClick = { selectedPhotoUrl = url },
                                                        onClickLabel = "Select $label",
                                                        role = androidx.compose.ui.semantics.Role.RadioButton
                                                    )
                                                    .semantics {
                                                        contentDescription = "Photo: $label"
                                                        if (isSelected) this.selected = true
                                                    }
                                            ) {
                                                Image(
                                                    painter = rememberAsyncImagePainter(model = url),
                                                    contentDescription = label,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .background(Color.Black.copy(alpha = 0.45f))
                                                        .align(Alignment.BottomCenter)
                                                        .padding(2.dp)
                                                ) {
                                                    Text(label, color = Color.White, fontSize = 9.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    OutlinedTextField(
                                        value = statusCaptionText,
                                        onValueChange = { statusCaptionText = it },
                                        label = { Text("Add a caption (Optional)") },
                                        placeholder = { Text("Type caption...") },
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                            cursorColor = brandAccent,
                                            focusedBorderColor = brandAccent,
                                            focusedLabelColor = brandAccent
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                "video" -> {
                                    // Gallery Video Picker Action Button
                                    Button(
                                        onClick = {
                                            viewModel.setSystemPickerActive(true)
                                            videoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF008069)),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = Color.White)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Choose Video from Gallery", color = Color.White, fontWeight = FontWeight.Bold)
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text("Or Select Sample Video:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(6.dp))

                                    androidx.compose.foundation.lazy.LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        items(stockVideos) { (url, label) ->
                                            val isSelected = selectedVideoUrl == url
                                            Box(
                                                modifier = Modifier
                                                    .width(90.dp)
                                                    .height(64.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(
                                                        brush = androidx.compose.ui.graphics.Brush.linearGradient(
                                                            colors = listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364))
                                                        )
                                                    )
                                                    .border(
                                                        width = if (isSelected) 3.dp else 1.dp,
                                                        color = if (isSelected) Color(0xFF00A884) else Color.White.copy(alpha = 0.2f),
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .clickable(
                                                        onClick = { selectedVideoUrl = url },
                                                        onClickLabel = "Select $label",
                                                        role = androidx.compose.ui.semantics.Role.RadioButton
                                                    )
                                                    .semantics {
                                                        contentDescription = "Video: $label"
                                                        if (isSelected) this.selected = true
                                                    }
                                                    .padding(4.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Icon(Icons.Default.Videocam, contentDescription = "Video", tint = Color.White, modifier = Modifier.size(24.dp))
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    OutlinedTextField(
                                        value = statusCaptionText,
                                        onValueChange = { statusCaptionText = it },
                                        label = { Text("Add a caption (Optional)") },
                                        placeholder = { Text("Type caption...") },
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                            cursorColor = brandAccent,
                                            focusedBorderColor = brandAccent,
                                            focusedLabelColor = brandAccent
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val qualityTag = when(localMediaQuality) {
                                    "4K Ultra HD" -> " 💎 [4K Ultra HD]"
                                    "HD 1080p" -> " 📺 [HD 1080p]"
                                    else -> ""
                                }
                                when (activeStatusType) {
                                    "text" -> {
                                        if (statusCaptionText.trim().isNotEmpty()) {
                                            viewModel.postStatusUpdate(
                                                text = statusCaptionText.trim(),
                                                mediaUrl = null,
                                                backgroundColor = statusBgColors[selectedBgColorIndex].toInt()
                                            )
                                            statusCaptionText = ""
                                            showAddStatusDialog = false
                                        }
                                    }
                                    "photo" -> {
                                        val captionWithQuality = if (statusCaptionText.trim().isNotEmpty()) {
                                            "${statusCaptionText.trim()}$qualityTag"
                                        } else {
                                            qualityTag.trim()
                                        }
                                        viewModel.postStatusUpdate(
                                            text = captionWithQuality,
                                            mediaUrl = selectedPhotoUrl,
                                            backgroundColor = 0xFF000000.toInt()
                                        )
                                        statusCaptionText = ""
                                        showAddStatusDialog = false
                                    }
                                    "video" -> {
                                        val captionWithQuality = if (statusCaptionText.trim().isNotEmpty()) {
                                            "${statusCaptionText.trim()}$qualityTag"
                                        } else {
                                            qualityTag.trim()
                                        }
                                        viewModel.postStatusUpdate(
                                            text = captionWithQuality,
                                            mediaUrl = selectedVideoUrl,
                                            backgroundColor = 0xFF000000.toInt()
                                        )
                                        statusCaptionText = ""
                                        showAddStatusDialog = false
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF008069)),
                            enabled = when (activeStatusType) {
                                "text" -> statusCaptionText.trim().isNotEmpty()
                                "photo" -> selectedPhotoUrl.isNotEmpty()
                                "video" -> selectedVideoUrl.isNotEmpty()
                                else -> false
                            }
                        ) {
                            Text("Share Status")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddStatusDialog = false }) {
                            Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.surface
                )
            }

            // Starred Messages Dialog (Live owner-scoped Firestore + Room store)
            if (showStarredDialog) {
                StarredMessagesDialog(
                    starredMessages = starredMessages,
                    chats = chats,
                    onOpenChat = { targetChatId ->
                        showStarredDialog = false
                        onNavigateToChat(targetChatId)
                    },
                    onUnstar = { entry ->
                        viewModel.toggleStarMessage(
                            chatId = entry.chatId,
                            message = Message(
                                messageId = entry.messageId,
                                senderId = entry.senderId,
                                senderName = entry.senderName,
                                text = entry.text,
                                timestamp = entry.timestamp,
                                mediaUrl = entry.mediaUrl,
                                mediaType = entry.mediaType,
                                isStarred = true
                            )
                        )
                    },
                    onDismiss = { showStarredDialog = false }
                )
            }

            // Contact Picker Dialog for starting a real voice/video call
            if (showStartCallPickerDialog) {
                StartCallPickerDialog(
                    chats = chats,
                    otherUsers = otherUsers,
                    onStartCall = { contactId, contactName, photoUrl, isVideo ->
                        showStartCallPickerDialog = false
                        onInitiateCall(contactId, contactName, photoUrl, isVideo)
                    },
                    onDismiss = { showStartCallPickerDialog = false }
                )
            }

            // Create Community Dialog
            if (showCreateCommunityDialog) {
                CreateCommunityDialog(
                    otherUsers = otherUsers,
                    groupChats = chats.filter { it.isGroup && it.communityId.isEmpty() },
                    onCreate = { name, desc, memberIds, groupIds ->
                        showCreateCommunityDialog = false
                        viewModel.createCommunity(name, desc, memberIds, groupIds) { newId ->
                            if (newId.isNotEmpty()) {
                                Toast.makeText(context, "Community \"$name\" created!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Unable to create community", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onDismiss = { showCreateCommunityDialog = false }
                )
            }

            // Add Group to Community Dialog
            addGroupTargetCommunity?.let { community ->
                AddGroupToCommunityDialog(
                    community = community,
                    otherUsers = otherUsers,
                    onCreateGroup = { groupName, memberIds ->
                        val targetId = community.communityId
                        addGroupTargetCommunity = null
                        viewModel.addGroupToCommunity(targetId, groupName, memberIds) { newChatId ->
                            if (newChatId.isNotEmpty()) {
                                Toast.makeText(context, "Group \"$groupName\" added", Toast.LENGTH_SHORT).show()
                                onNavigateToChat(newChatId)
                            } else {
                                Toast.makeText(context, "Failed to add group", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onDismiss = { addGroupTargetCommunity = null }
                )
            }

            // Confirm Leave Community Dialog
            confirmLeaveCommunity?.let { community ->
                AlertDialog(
                    onDismissRequest = { confirmLeaveCommunity = null },
                    title = { Text("Leave \"${community.name}\"?", fontWeight = FontWeight.Bold) },
                    text = {
                        Text("You will stop receiving announcements from this community.")
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val targetId = community.communityId
                                confirmLeaveCommunity = null
                                viewModel.leaveCommunity(targetId) {
                                    Toast.makeText(context, "Left community", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                            modifier = Modifier.testTag("confirm_leave_community_button")
                        ) {
                            Text("Leave")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmLeaveCommunity = null }) {
                            Text("Cancel")
                        }
                    }
                )
            }

            // Share App & Generate Install Link Dialog
            if (showShareAppDialog) {
                val currentVer = appUpdateState.currentVersion
                val dStoreUrl = "https://d-store.lovable.app"
                val shareApkUrl = "https://d-store.lovable.app/releases/v$currentVer.apk"

                AlertDialog(
                    onDismissRequest = { showShareAppDialog = false },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = Color(0xFF008069),
                            modifier = Modifier.size(32.dp)
                        )
                    },
                    title = {
                        Text(
                            text = "Share App & Download Link",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = brandAccent
                        )
                    },
                    text = {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Share D-Store link or download APK file directly to install (v$currentVer):",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF008069).copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "Official D-Store Download URL:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = brandAccent
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = dStoreUrl,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Direct APK Link: $shareApkUrl",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                            val clip = android.content.ClipData.newPlainText("App Store URL", dStoreUrl)
                                            clipboard.setPrimaryClip(clip)
                                            Toast.makeText(context, "D-Store URL copied to clipboard!\n$dStoreUrl", Toast.LENGTH_LONG).show()
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = brandAccent),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00A884).copy(alpha = 0.5f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Copy Link", fontSize = 12.sp)
                                    }

                                    Button(
                                        onClick = {
                                            ApkSharingHelper.shareInstallLink(context, currentVer)
                                            showShareAppDialog = false
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF008069)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Share Link", fontSize = 12.sp)
                                    }
                                }

                                // Direct APK binary file sharing
                                Button(
                                    onClick = {
                                        ApkSharingHelper.shareInstalledApkFile(context, currentVer)
                                        showShareAppDialog = false
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Android, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share APK File Directly", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showShareAppDialog = false }) {
                            Text("Close", color = brandAccent, fontWeight = FontWeight.Bold)
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.surface
                )
            }
        }
    }
}

// --- List Implementations ---

@Composable
fun ChatsList(chats: List<Chat>, viewModel: ChatViewModel, onChatClick: (String) -> Unit) {
    if (chats.isEmpty()) {
        EmptyStateView(
            icon = Icons.Default.ChatBubbleOutline,
            title = "No Conversations Yet",
            subtitle = "Tap the circular button at the bottom right corner to start a new chat."
        )
    } else {
        val otherUsers by viewModel.otherUsersState.collectAsState()
        val statuses by viewModel.statusesState.collectAsState()
        val drafts by viewModel.draftsState.collectAsState()
        val pinnedChatIds by viewModel.pinnedChatIdsState.collectAsState()
        val mutedChatIds by viewModel.mutedChatIdsState.collectAsState()
        val hasMoreChats by viewModel.hasMoreChatsState.collectAsState()
        val haptics = LocalHapticFeedback.current
        var longPressedChat by remember { mutableStateOf<Chat?>(null) }

        val usersMap = remember(otherUsers) { otherUsers.associateBy { it.uid } }
        val statusUserNames = remember(statuses) { statuses.map { it.userName }.toSet() }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 10.dp, bottom = 90.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                items = chats,
                key = { it.chatId },
                contentType = { "chat_row" }
            ) { chat ->
                val contactUser = if (!chat.isGroup) usersMap[chat.contactId] else null
                val contactName = if (chat.isGroup) {
                    chat.contactName
                } else {
                    contactUser?.name ?: chat.contactName
                }
                val contactPhotoUrl = if (chat.isGroup) {
                    chat.contactPhotoUrl
                } else {
                    contactUser?.photoUrl ?: chat.contactPhotoUrl
                }
                val hasStatus = statusUserNames.contains(contactName)
                val draftText = drafts[chat.chatId]
                val isPinned = pinnedChatIds.contains(chat.chatId)
                val isMuted = mutedChatIds.contains(chat.chatId)

                ChatItemRow(
                    chat = chat,
                    contactUser = contactUser,
                    contactName = contactName,
                    contactPhotoUrl = contactPhotoUrl,
                    hasStatus = hasStatus,
                    draftText = draftText,
                    isPinned = isPinned,
                    isMuted = isMuted,
                    onClick = { onChatClick(chat.chatId) },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        longPressedChat = chat
                    }
                )
            }
            if (hasMoreChats) {
                item(key = "load_more_chats_footer") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        TextButton(
                            onClick = { viewModel.loadMoreChats() },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("load_more_chats_button")
                        ) {
                            Text(
                                text = "Load more chats",
                                color = Color(0xFF00A884),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }

        longPressedChat?.let { targetChat ->
            val targetName = if (targetChat.isGroup) targetChat.contactName else usersMap[targetChat.contactId]?.name ?: targetChat.contactName
            ChatRowOptionsDialog(
                chatName = targetName,
                isPinned = pinnedChatIds.contains(targetChat.chatId),
                isMuted = mutedChatIds.contains(targetChat.chatId),
                hasUnread = targetChat.unreadCount > 0,
                onTogglePin = {
                    viewModel.togglePinChat(targetChat.chatId)
                    longPressedChat = null
                },
                onToggleMute = {
                    viewModel.toggleMuteChat(targetChat.chatId)
                    longPressedChat = null
                },
                onMarkAsRead = {
                    viewModel.markChatMessagesAsRead(targetChat.chatId)
                    longPressedChat = null
                },
                onDeleteChat = {
                    viewModel.deleteChat(targetChat.chatId)
                    longPressedChat = null
                },
                onDismiss = { longPressedChat = null }
            )
        }
    }
}

private val chatTimeFormatterThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
}
private val chatDateFormatterThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMM dd", Locale.getDefault())
}

@Composable
fun ChatItemRow(
    chat: Chat,
    contactUser: User?,
    contactName: String,
    contactPhotoUrl: String,
    hasStatus: Boolean,
    draftText: String?,
    isPinned: Boolean = false,
    isMuted: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val formattedTime = remember(chat.lastMessageTime) {
        if (chat.lastMessageTime > 0) {
            com.example.data.util.TimeUtils.formatChatListRelativeTime(chat.lastMessageTime)
        } else ""
    }

    // Format last seen timestamp for offline users with cached ThreadLocal formatters
    val lastSeenText = remember(contactUser?.isOnline, contactUser?.lastSeen) {
        if (contactUser == null || contactUser.isOnline || contactUser.lastSeen <= 0L) {
            ""
        } else {
            val diff = System.currentTimeMillis() - contactUser.lastSeen
            when {
                diff < 60 * 1000 -> "just now"
                diff < 60 * 60 * 1000 -> "${diff / (60 * 1000)}m ago"
                diff < 24 * 60 * 60 * 1000 -> "today ${chatTimeFormatterThreadLocal.get()!!.format(Date(contactUser.lastSeen))}"
                else -> chatDateFormatterThreadLocal.get()!!.format(Date(contactUser.lastSeen))
            }
        }
    }

    val avatarRequest = remember(contactPhotoUrl, contactName) {
        coil.request.ImageRequest.Builder(context)
            .data(contactPhotoUrl.ifEmpty { "https://api.dicebear.com/7.x/adventurer/png?seed=$contactName" })
            .size(128, 128)
            .crossfade(true)
            .build()
    }

    val isDark = isSystemInDarkTheme()
    val glassTint = if (isDark) com.example.ui.theme.LiquidGlassColors.GlassFrostDark else com.example.ui.theme.LiquidGlassColors.GlassFrostLight
    val primaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextPrimaryDark else com.example.ui.theme.LiquidGlassColors.TextPrimaryLight
    val secondaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextSecondaryDark else com.example.ui.theme.LiquidGlassColors.TextSecondaryLight
    val draftLabelColor = if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706)
    val cardAlpha = if (isDark) 0.38f else 0.58f
    val borderAlpha = if (isDark) 0.45f else 0.58f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                alpha = cardAlpha,
                borderAlpha = borderAlpha,
                tint = glassTint,
                specularHighlight = true
            )
            .liquidClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("chat_row_${chat.chatId}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Contact Avatar with optional luminous status ring and online presence indicator
        Box(
            modifier = if (hasStatus) {
                Modifier
                    .size(54.dp)
                    .border(
                        width = 2.5.dp,
                        brush = StatusRingGradient,
                        shape = CircleShape
                    )
                    .padding(2.5.dp)
            } else {
                Modifier.size(54.dp)
            },
            contentAlignment = Alignment.BottomEnd
        ) {
            Image(
                painter = rememberAsyncImagePainter(model = avatarRequest),
                contentDescription = "Avatar",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(primaryText.copy(alpha = 0.08f)),
                contentScale = ContentScale.Crop
            )
            if (!chat.isGroup && contactUser != null) {
                if (contactUser.isOnline) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .border(2.dp, Color(0xFF25D366).copy(alpha = 0.35f), CircleShape)
                            .padding(1.5.dp)
                            .background(Color(0xFF25D366), CircleShape)
                            .border(1.5.dp, glassTint, CircleShape)
                            .testTag("chat_online_indicator_${chat.chatId}")
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(Color(0xFF8696A0), CircleShape)
                            .border(2.dp, glassTint, CircleShape)
                            .testTag("chat_offline_indicator_${chat.chatId}")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Name & Last message / presence status block
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = contactName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!chat.isGroup && contactUser != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        if (contactUser.isOnline) {
                            Text(
                                text = "• Online",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF25D366),
                                modifier = Modifier.testTag("status_text_online_${chat.chatId}")
                            )
                        } else if (lastSeenText.isNotEmpty()) {
                            Text(
                                text = "• $lastSeenText",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Normal,
                                color = secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("status_text_last_seen_${chat.chatId}")
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formattedTime,
                    fontSize = 12.sp,
                    color = if (chat.unreadCount > 0) Color(0xFF25D366) else secondaryText,
                    fontWeight = if (chat.unreadCount > 0) FontWeight.Bold else FontWeight.Normal
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!draftText.isNullOrEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Draft: ",
                            fontSize = 14.sp,
                            color = draftLabelColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("chat_draft_label_${chat.chatId}")
                        )
                        Text(
                            text = draftText,
                            fontSize = 14.sp,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("chat_draft_text_${chat.chatId}")
                        )
                    }
                } else {
                    Text(
                        text = chat.lastMessage,
                        fontSize = 14.sp,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 6.dp)
                ) {
                    if (isMuted) {
                        Icon(
                            imageVector = Icons.Default.NotificationsOff,
                            contentDescription = "Muted",
                            tint = secondaryText,
                            modifier = Modifier
                                .size(15.dp)
                                .testTag("chat_muted_icon_${chat.chatId}")
                        )
                    }
                    if (isPinned) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = "Pinned",
                            tint = Color(0xFF00A884),
                            modifier = Modifier
                                .size(15.dp)
                                .testTag("chat_pinned_icon_${chat.chatId}")
                        )
                    }
                    if (chat.unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .height(20.dp)
                                .widthIn(min = 20.dp)
                                .liquidGlassAccent(
                                    shape = CircleShape,
                                    startColor = Color(0xFF00A884),
                                    endColor = Color(0xFF00D494),
                                    alpha = 0.95f,
                                    borderAlpha = 0.65f
                                )
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chat.unreadCount.toString(),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatRowOptionsDialog(
    chatName: String,
    isPinned: Boolean,
    isMuted: Boolean,
    hasUnread: Boolean,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onMarkAsRead: () -> Unit,
    onDeleteChat: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val brandAccent = if (isDark) Color(0xFF00D494) else Color(0xFF075E54)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = chatName,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onTogglePin)
                        .padding(horizontal = 4.dp, vertical = 10.dp)
                        .testTag("chat_option_pin"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = null,
                        tint = brandAccent
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (isPinned) "Unpin Chat" else "Pin Chat",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onToggleMute)
                        .padding(horizontal = 4.dp, vertical = 10.dp)
                        .testTag("chat_option_mute"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                        contentDescription = null,
                        tint = brandAccent
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (isMuted) "Unmute Notifications" else "Mute Notifications",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp
                    )
                }

                if (hasUnread) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(onClick = onMarkAsRead)
                            .padding(horizontal = 4.dp, vertical = 10.dp)
                            .testTag("chat_option_mark_read"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.MarkChatRead,
                            contentDescription = null,
                            tint = brandAccent
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Mark as Read",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onDeleteChat)
                        .padding(horizontal = 4.dp, vertical = 10.dp)
                        .testTag("chat_option_delete"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Delete Chat",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 15.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Close", color = brandAccent)
            }
        },
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("chat_row_options_dialog")
    )
}

@Composable
fun StoryAvatarRing(
    imageUrl: String,
    storyCount: Int,
    isViewed: Boolean = false,
    sizeDp: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(sizeDp)
            .drawBehind {
                val strokeWidth = 3.dp.toPx()
                val radius = (size.minDimension - strokeWidth) / 2
                val center = Offset(size.width / 2, size.height / 2)
                val color = if (isViewed) Color(0xFF8696A0) else Color(0xFF00A884)

                val count = if (storyCount <= 0) 1 else storyCount
                if (count == 1) {
                    drawCircle(
                        color = color,
                        radius = radius,
                        center = center,
                        style = Stroke(width = strokeWidth)
                    )
                } else {
                    val gap = if (count > 6) 6f else 10f
                    val sweepAngle = (360f - (count * gap)) / count
                    for (i in 0 until count) {
                        val startAngle = -90f + i * (sweepAngle + gap)
                        drawArc(
                            color = color,
                            startAngle = startAngle,
                            sweepAngle = sweepAngle,
                            useCenter = false,
                            topLeft = Offset(strokeWidth / 2, strokeWidth / 2),
                            size = Size(size.width - strokeWidth, size.height - strokeWidth),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }
            }
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = rememberAsyncImagePainter(
                model = imageUrl.ifEmpty { "https://api.dicebear.com/7.x/adventurer/png?seed=User" }
            ),
            contentDescription = "Story Avatar",
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Color.Gray.copy(alpha = 0.2f)),
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
fun StatusList(
    currentUser: com.example.data.models.User?,
    statuses: List<Status>,
    onStatusClick: (Status) -> Unit,
    onAddStatusClick: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf("All") }
    val myStatuses = remember(statuses, currentUser) {
        statuses.filter { it.userId == (currentUser?.uid ?: "me") || it.userName == "Me" || it.userName == (currentUser?.name ?: "") }
    }
    val otherStatuses = remember(statuses, currentUser) {
        statuses.filterNot { it.userId == (currentUser?.uid ?: "me") || it.userName == "Me" || it.userName == (currentUser?.name ?: "") }
    }

    val groupedOtherStatuses = remember(otherStatuses) {
        otherStatuses.groupBy { it.userName }
    }

    val dailyQuotes = remember {
        listOf(
            Triple("🌅 Morning Mindset", "Start each day with a grateful heart and positive thoughts.", 0xFF00838F),
            Triple("💻 Code & Coffee", "Turn caffeine into clean code & great features.", 0xFF1C273A),
            Triple("✨ Zen Reflection", "Do not dwell in the past, focus the mind on the present.", 0xFF673AB7),
            Triple("🚀 Hustle & Flow", "Consistency is the magic key to turning dreams into reality.", 0xFFE65100)
        )
    }

    val isDark = isSystemInDarkTheme()
    val glassTint = if (isDark) com.example.ui.theme.LiquidGlassColors.GlassFrostDark else com.example.ui.theme.LiquidGlassColors.GlassFrostLight
    val primaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextPrimaryDark else com.example.ui.theme.LiquidGlassColors.TextPrimaryLight
    val secondaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextSecondaryDark else com.example.ui.theme.LiquidGlassColors.TextSecondaryLight
    val cardAlpha = if (isDark) 0.38f else 0.58f
    val pillAlpha = if (isDark) 0.34f else 0.52f
    val borderAlpha = if (isDark) 0.48f else 0.62f

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        // Top Sliding Segmented Liquid Glass Updates Bar
        item {
            val updateFilters = remember { listOf("All", "Recent", "Viewed", "Channels") }
            val activeFilterIndex = updateFilters.indexOf(selectedFilter).coerceAtLeast(0)

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        alpha = pillAlpha,
                        borderAlpha = borderAlpha,
                        tint = glassTint,
                        specularHighlight = true
                    )
                    .padding(4.dp)
            ) {
                val segmentDensity = LocalDensity.current
                val segmentWidth = maxWidth / updateFilters.size
                val targetSegmentPx = with(segmentDensity) { (segmentWidth * activeFilterIndex).toPx() }
                val lensOffsetPx = animateFloatAsState(
                    targetValue = targetSegmentPx,
                    animationSpec = com.example.ui.theme.LiquidMotion.fluidSpring(
                        dampingRatio = 0.88f,
                        stiffness = 400f
                    ),
                    label = "updates_bar_sliding_offset"
                )

                // Sliding emerald Liquid Glass indicator behind active filter (GPU translationX, zero relayout)
                Box(
                    modifier = Modifier
                        .width(segmentWidth)
                        .height(34.dp)
                        .graphicsLayer {
                            translationX = lensOffsetPx.value
                        }
                        .liquidGlassAccent(
                            shape = CircleShape,
                            startColor = Color(0xFF00A884),
                            endColor = Color(0xFF00D4A8),
                            alpha = 0.94f,
                            borderAlpha = 0.72f
                        )
                        .liquidSheenSweep(trigger = selectedFilter, shape = CircleShape, durationMillis = 440)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    updateFilters.forEach { filter ->
                        val isSelected = selectedFilter == filter
                        val labelColor by animateColorAsState(
                            targetValue = if (isSelected) Color.White else primaryText,
                            animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(180),
                            label = "updates_pill_color_$filter"
                        )
                        val textScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.04f else 1.0f,
                            animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(180),
                            label = "updates_pill_scale_$filter"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(CircleShape)
                                .liquidClickable(pressedScale = 0.94f) { selectedFilter = filter },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = filter,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = labelColor,
                                maxLines = 1,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = textScale
                                    scaleY = textScale
                                }
                            )
                        }
                    }
                }
            }
        }

        // Hero "My Status" Liquid Glass Card
        item {
            AnimatedVisibility(
                visible = selectedFilter == "All" || selectedFilter == "Recent",
                enter = androidx.compose.animation.expandVertically(
                    animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(240)
                ) + fadeIn(animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(220)),
                exit = androidx.compose.animation.shrinkVertically(
                    animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(200)
                ) + fadeOut(animationSpec = tween(150))
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(22.dp),
                            alpha = cardAlpha,
                            borderAlpha = borderAlpha,
                            tint = glassTint,
                            specularHighlight = true
                        ),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.liquidClickable {
                                if (myStatuses.isNotEmpty()) {
                                    onStatusClick(myStatuses.first())
                                } else {
                                    onAddStatusClick()
                                }
                            },
                            contentAlignment = Alignment.BottomEnd
                        ) {
                            StoryAvatarRing(
                                imageUrl = currentUser?.photoUrl?.ifEmpty { "https://api.dicebear.com/7.x/adventurer/png?seed=Me" } ?: "",
                                storyCount = myStatuses.size,
                                isViewed = false,
                                sizeDp = 58.dp
                            )
                            if (myStatuses.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF00A884))
                                        .border(2.dp, glassTint, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Add", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    if (myStatuses.isNotEmpty()) {
                                        onStatusClick(myStatuses.first())
                                    } else {
                                        onAddStatusClick()
                                    }
                                }
                        ) {
                            Text(
                                text = "My Status",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryText
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (myStatuses.isNotEmpty()) "${myStatuses.size} status updates • Tap to view" else "Tap to add status update",
                                fontSize = 13.sp,
                                color = secondaryText
                            )
                        }

                        // Quick action buttons in Liquid Glass circles
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .liquidGlassPill(alpha = pillAlpha, borderAlpha = borderAlpha, tint = glassTint)
                                    .liquidClickable(onClick = onAddStatusClick),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Create Text Status", tint = Color(0xFF00A884), modifier = Modifier.size(19.dp))
                            }

                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .liquidGlassPill(alpha = pillAlpha, borderAlpha = borderAlpha, tint = glassTint)
                                    .liquidClickable(onClick = onAddStatusClick),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = "Share Media", tint = Color(0xFF00A884), modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }
            }
        }

        // Status Channels & Daily Inspiration Quotes Carousel
        item {
            AnimatedVisibility(
                visible = selectedFilter == "All" || selectedFilter == "Channels",
                enter = androidx.compose.animation.expandVertically(
                    animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(240)
                ) + fadeIn(animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(220)),
                exit = androidx.compose.animation.shrinkVertically(
                    animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(200)
                ) + fadeOut(animationSpec = tween(150))
            ) {
                Column(modifier = Modifier.padding(vertical = 12.dp)) {
                    Text(
                        text = "DAILY INSPIRATION & CHANNELS",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = secondaryText,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )

                    androidx.compose.foundation.lazy.LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(dailyQuotes) { (title, quote, colorVal) ->
                            val baseColor = Color(colorVal.toLong())
                            Box(
                                modifier = Modifier
                                    .width(205.dp)
                                    .height(114.dp)
                                    .liquidGlassAccent(
                                        shape = RoundedCornerShape(18.dp),
                                        startColor = baseColor,
                                        endColor = baseColor.copy(alpha = 0.78f),
                                        alpha = if (isDark) 0.72f else 0.88f,
                                        borderAlpha = 0.62f
                                    )
                                    .liquidClickable(pressedScale = 0.96f) { onAddStatusClick() }
                                    .padding(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White.copy(alpha = 0.95f)
                                    )
                                    Text(
                                        text = quote,
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Tap to share as status ✨",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section Header: Recent Updates
        if (selectedFilter != "Channels") {
            val sectionList = if (selectedFilter == "Viewed") emptyMap() else groupedOtherStatuses
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (selectedFilter == "Viewed") "VIEWED UPDATES (0)" else "RECENT UPDATES (${sectionList.size})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = secondaryText
                    )
                }
            }

            if (sectionList.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .liquidGlass(
                                shape = RoundedCornerShape(22.dp),
                                alpha = cardAlpha,
                                borderAlpha = borderAlpha,
                                tint = glassTint,
                                specularHighlight = true
                            ),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.MotionPhotosAuto, contentDescription = null, tint = Color(0xFF00A884), modifier = Modifier.size(40.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (selectedFilter == "Viewed") "No viewed updates yet" else "No contact updates yet",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = primaryText
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (selectedFilter == "Viewed") "Stories you watch will appear here." else "Tap + above to share your first story or photo!",
                                fontSize = 13.sp,
                                color = secondaryText,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(items = sectionList.entries.toList(), key = { it.key }) { entry ->
                    val userName = entry.key
                    val userStoryList = entry.value
                    val latestStatus = userStoryList.maxByOrNull { it.timestamp } ?: userStoryList.first()

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .liquidGlass(
                                shape = RoundedCornerShape(22.dp),
                                alpha = cardAlpha,
                                borderAlpha = borderAlpha,
                                tint = glassTint,
                                specularHighlight = true
                            )
                            .liquidClickable { onStatusClick(latestStatus) },
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StoryAvatarRing(
                            imageUrl = latestStatus.userPhotoUrl,
                            storyCount = userStoryList.size,
                            isViewed = false,
                            sizeDp = 58.dp
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userName,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryText
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            val formatter = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
                            val contentTypeText = when {
                                !latestStatus.mediaUrl.isNullOrEmpty() && latestStatus.mediaUrl.contains(".mp4") -> "🎥 Video story"
                                !latestStatus.mediaUrl.isNullOrEmpty() -> "📸 Photo story"
                                else -> "📝 \"${latestStatus.text.take(24)}\""
                            }
                            Text(
                                text = "$contentTypeText • Today, ${formatter.format(Date(latestStatus.timestamp))}",
                                fontSize = 13.sp,
                                color = secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!latestStatus.mediaUrl.isNullOrEmpty()) {
                            Image(
                                painter = rememberAsyncImagePainter(model = latestStatus.mediaUrl),
                                contentDescription = "Thumbnail Preview",
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.LightGray),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(latestStatus.backgroundColor)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.FormatQuote, contentDescription = "Quote", tint = Color.White, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

// --- Story Status Viewer Dialog (Full screen, 1000x better UI!) ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusViewerDialog(
    initialStatus: Status,
    allStatuses: List<Status>,
    currentUserId: String,
    viewModel: ChatViewModel,
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current

    val userStatuses = remember(initialStatus, allStatuses) {
        val userList = allStatuses.filter { it.userName == initialStatus.userName }
        if (userList.isNotEmpty()) userList else listOf(initialStatus)
    }

    var currentIndex by remember { mutableIntStateOf(userStatuses.indexOf(initialStatus).coerceAtLeast(0)) }
    val currentStatus = userStatuses.getOrElse(currentIndex) { initialStatus }
    val isMyStatus = remember(currentStatus, currentUserId) {
        currentStatus.userId == currentUserId || currentStatus.userName == "Me"
    }

    var isPaused by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var replyText by remember { mutableStateOf("") }
    var showViewsSheet by remember { mutableStateOf(false) }

    val isVideo = remember(currentStatus) { currentStatus.mediaUrl?.contains(".mp4") == true }

    LaunchedEffect(key1 = currentIndex, key2 = isPaused) {
        if (!isPaused) {
            val duration = if (isVideo) 8000f else 4000f
            val steps = 80
            val delayTime = (duration / steps).toLong()
            while (progress < 1f && !isPaused) {
                kotlinx.coroutines.delay(delayTime)
                progress += 1f / steps
            }
            if (progress >= 1f) {
                if (currentIndex < userStatuses.size - 1) {
                    currentIndex++
                    progress = 0f
                } else {
                    onDismiss()
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPaused = true
                        tryAwaitRelease()
                        isPaused = false
                    },
                    onTap = { offset ->
                        val screenWidth = size.width
                        if (offset.x < screenWidth * 0.35f) {
                            if (currentIndex > 0) {
                                currentIndex--
                                progress = 0f
                            }
                        } else {
                            if (currentIndex < userStatuses.size - 1) {
                                currentIndex++
                                progress = 0f
                            } else {
                                onDismiss()
                            }
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (isVideo) {
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { ctx ->
                    android.widget.VideoView(ctx).apply {
                        setVideoURI(android.net.Uri.parse(currentStatus.mediaUrl))
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            start()
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else if (!currentStatus.mediaUrl.isNullOrEmpty()) {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    painter = rememberAsyncImagePainter(model = currentStatus.mediaUrl),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.DarkGray),
                    contentScale = ContentScale.Crop,
                    alpha = 0.3f
                )
                Image(
                    painter = rememberAsyncImagePainter(model = currentStatus.mediaUrl),
                    contentDescription = "Status Photo",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(currentStatus.backgroundColor)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = currentStatus.text,
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(32.dp)
                )
            }
        }

        if (!currentStatus.mediaUrl.isNullOrEmpty() && currentStatus.text.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 90.dp)
                    .background(
                        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                        )
                    )
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = currentStatus.text,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Top Controls Header: Segmented progress bars & user header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                userStatuses.indices.forEach { index ->
                    val segmentProgress = when {
                        index < currentIndex -> 1f
                        index == currentIndex -> progress
                        else -> 0f
                    }
                    LinearProgressIndicator(
                        progress = { segmentProgress },
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.3f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = rememberAsyncImagePainter(model = currentStatus.userPhotoUrl),
                    contentDescription = "Avatar",
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.White, CircleShape),
                    contentScale = ContentScale.Crop
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentStatus.userName,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    val formatter = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
                    Text(
                        text = "Today at ${formatter.format(Date(currentStatus.timestamp))} • Story ${currentIndex + 1}/${userStatuses.size}",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp
                    )
                }

                if (isMyStatus) {
                    IconButton(onClick = {
                        viewModel.deleteStatus(currentStatus.statusId)
                        Toast.makeText(context, "Status update deleted", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Status", tint = Color.White)
                    }
                }

                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }

        // Bottom Bar: Reply Bar or My Views Sheet pill
        if (isMyStatus) {
            Button(
                onClick = { showViewsSheet = true },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.2f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 20.dp)
            ) {
                Icon(Icons.Default.RemoveRedEye, contentDescription = "Views", tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("14 Views • Tap for details", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf("❤️", "🔥", "😂", "😮", "👏", "👍").forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                                .clickable {
                                    Toast.makeText(context, "Sent $emoji reaction to ${currentStatus.userName}!", Toast.LENGTH_SHORT).show()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(emoji, fontSize = 18.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = { Text("Reply to ${currentStatus.userName}...", color = Color.White.copy(alpha = 0.6f)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Color.White,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
                            focusedContainerColor = Color.Black.copy(alpha = 0.4f),
                            unfocusedContainerColor = Color.Black.copy(alpha = 0.4f)
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = {
                            if (replyText.trim().isNotEmpty()) {
                                Toast.makeText(context, "Reply sent to ${currentStatus.userName}!", Toast.LENGTH_SHORT).show()
                                replyText = ""
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00A884))
                    ) {
                        Icon(Icons.Default.Send, contentDescription = "Send Reply", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        if (showViewsSheet) {
            ModalBottomSheet(
                onDismissRequest = { showViewsSheet = false },
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Viewed by 14 contacts",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(onClick = {
                            viewModel.deleteStatus(currentStatus.statusId)
                            showViewsSheet = false
                            onDismiss()
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    listOf(
                        Pair("Alex Turner", "10 mins ago"),
                        Pair("Emma Watson", "25 mins ago"),
                        Pair("Sarah Rivera", "1 hour ago"),
                        Pair("AI Assistant", "3 hours ago")
                    ).forEach { (name, time) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = rememberAsyncImagePainter(model = "https://api.dicebear.com/7.x/adventurer/png?seed=$name"),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                                Text(time, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.RemoveRedEye, contentDescription = null, tint = Color(0xFF00A884), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CallLogsList(callLogs: List<CallLog>, onCallClick: (CallLog) -> Unit) {
    if (callLogs.isEmpty()) {
        EmptyStateView(
            icon = Icons.Default.Call,
            title = "No Calls Placed",
            subtitle = "Your audio and video call histories inside Messenger will appear here."
        )
    } else {
        val context = androidx.compose.ui.platform.LocalContext.current
        val isDark = isSystemInDarkTheme()
        val glassTint = if (isDark) com.example.ui.theme.LiquidGlassColors.GlassFrostDark else com.example.ui.theme.LiquidGlassColors.GlassFrostLight
        val primaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextPrimaryDark else com.example.ui.theme.LiquidGlassColors.TextPrimaryLight
        val secondaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextSecondaryDark else com.example.ui.theme.LiquidGlassColors.TextSecondaryLight
        val cardAlpha = if (isDark) 0.38f else 0.58f
        val borderAlpha = if (isDark) 0.45f else 0.58f
        val dateFormatter = remember { SimpleDateFormat("MMMM dd, hh:mm a", Locale.getDefault()) }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 10.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                items = callLogs,
                key = { it.callId },
                contentType = { "call_log_row" }
            ) { log ->
                val formattedDate = remember(log.timestamp) {
                    dateFormatter.format(Date(log.timestamp))
                }
                val avatarRequest = remember(log.contactPhotoUrl, log.contactName) {
                    coil.request.ImageRequest.Builder(context)
                        .data(log.contactPhotoUrl.ifEmpty { "https://api.dicebear.com/7.x/adventurer/png?seed=${log.contactName}" })
                        .size(128, 128)
                        .crossfade(true)
                        .build()
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(22.dp),
                            alpha = cardAlpha,
                            borderAlpha = borderAlpha,
                            tint = glassTint,
                            specularHighlight = true
                        )
                        .liquidClickable { onCallClick(log) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = rememberAsyncImagePainter(model = avatarRequest),
                        contentDescription = "Avatar",
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(primaryText.copy(alpha = 0.08f)),
                        contentScale = ContentScale.Crop
                    )

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = log.contactName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = primaryText)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (log.isIncoming) Icons.Default.CallReceived else Icons.Default.CallMade,
                                contentDescription = "Type",
                                tint = if (log.isMissed) Color(0xFFEF4444) else Color(0xFF25D366),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = formattedDate, fontSize = 13.sp, color = secondaryText)
                        }
                    }

                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .liquidGlass(CircleShape, alpha = cardAlpha, borderAlpha = borderAlpha, tint = glassTint)
                        )
                        IconButton(onClick = { onCallClick(log) }) {
                            Icon(
                                imageVector = if (log.isVideo) Icons.Default.Videocam else Icons.Default.Call,
                                contentDescription = "Call Back",
                                tint = Color(0xFF00A884),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStateView(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    val isDark = isSystemInDarkTheme()
    val glassTint = if (isDark) com.example.ui.theme.LiquidGlassColors.GlassFrostDark else com.example.ui.theme.LiquidGlassColors.GlassFrostLight
    val primaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextPrimaryDark else com.example.ui.theme.LiquidGlassColors.TextPrimaryLight
    val secondaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextSecondaryDark else com.example.ui.theme.LiquidGlassColors.TextSecondaryLight

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .liquidGlass(
                    shape = RoundedCornerShape(28.dp),
                    alpha = if (isDark) 0.38f else 0.62f,
                    borderAlpha = if (isDark) 0.45f else 0.60f,
                    tint = glassTint,
                    specularHighlight = true
                )
                .padding(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color(0xFF00A884),
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryText,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = subtitle,
                    fontSize = 14.sp,
                    color = secondaryText,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun CommunitiesList(
    communities: List<Community>,
    chats: List<Chat>,
    onOpenChat: (String) -> Unit,
    onOpenCreateCommunity: () -> Unit,
    onOpenAddGroup: (Community) -> Unit,
    onRequestLeaveCommunity: (Community) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val glassTint = if (isDark) com.example.ui.theme.LiquidGlassColors.GlassFrostDark else com.example.ui.theme.LiquidGlassColors.GlassFrostLight
    val primaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextPrimaryDark else com.example.ui.theme.LiquidGlassColors.TextPrimaryLight
    val secondaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextSecondaryDark else com.example.ui.theme.LiquidGlassColors.TextSecondaryLight
    val chatsById = remember(chats) { chats.associateBy { it.chatId } }

    if (communities.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .liquidGlass(
                        shape = RoundedCornerShape(28.dp),
                        alpha = if (isDark) 0.40f else 0.64f,
                        borderAlpha = if (isDark) 0.50f else 0.62f,
                        tint = glassTint,
                        specularHighlight = true
                    )
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(110.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .liquidGlassAccent(
                                shape = RoundedCornerShape(24.dp),
                                startColor = Color(0xFF008069).copy(alpha = 0.28f),
                                endColor = Color(0xFF00A884).copy(alpha = 0.22f),
                                borderAlpha = 0.50f
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = "Communities",
                            tint = if (isDark) Color(0xFF25D366) else Color(0xFF008069),
                            modifier = Modifier.size(56.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "Stay connected with communities",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryText,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Communities bring members together in topic-based groups, and make it easy to get announcements. Create your first community below.",
                        fontSize = 14.sp,
                        color = secondaryText,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = onOpenCreateCommunity,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        shape = CircleShape,
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(48.dp)
                            .liquidGlassAccent(
                                shape = CircleShape,
                                startColor = Color(0xFF008069),
                                endColor = Color(0xFF00A884),
                                alpha = 0.95f,
                                borderAlpha = 0.65f
                            )
                            .liquidPress()
                            .testTag("start_community_button")
                    ) {
                        Text("Start your community", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("communities_list"),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "create_community_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(20.dp),
                            alpha = if (isDark) 0.38f else 0.58f,
                            borderAlpha = if (isDark) 0.45f else 0.58f,
                            tint = glassTint,
                            specularHighlight = true
                        )
                        .liquidClickable(onClick = onOpenCreateCommunity)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("start_community_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF00A884).copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.GroupAdd, contentDescription = null, tint = Color(0xFF00A884))
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("New Community", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = primaryText)
                        Text("Organize announcements and topic groups", fontSize = 12.sp, color = secondaryText)
                    }
                    Icon(Icons.Default.Add, contentDescription = "Create", tint = Color(0xFF00A884))
                }
            }

            items(items = communities, key = { it.communityId }) { community ->
                val memberCount = remember(community.memberUidsJson) {
                    community.memberUidsJson.split(",").count { it.isNotBlank() }.coerceAtLeast(1)
                }
                val linkedGroups = remember(community.linkedChatIdsJson, chats) {
                    val linkedSet = community.linkedChatIdsJson.split(",").filter { it.isNotBlank() }.toSet()
                    chats.filter {
                        (it.chatId in linkedSet || it.communityId == community.communityId) &&
                            !it.isAnnouncementChannel &&
                            it.chatId != community.announcementChatId
                    }
                }
                val announcementChat = chatsById[community.announcementChatId]

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = RoundedCornerShape(22.dp),
                            alpha = if (isDark) 0.40f else 0.62f,
                            borderAlpha = if (isDark) 0.48f else 0.60f,
                            tint = glassTint,
                            specularHighlight = true
                        )
                        .padding(14.dp)
                        .testTag("community_card_${community.communityId}")
                ) {
                    // Community Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .liquidGlassAccent(
                                    shape = RoundedCornerShape(14.dp),
                                    startColor = Color(0xFF008069),
                                    endColor = Color(0xFF00A884),
                                    alpha = 0.90f,
                                    borderAlpha = 0.60f
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = community.name,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$memberCount members • ${linkedGroups.size} group(s)",
                                fontSize = 12.sp,
                                color = secondaryText
                            )
                            if (community.description.isNotEmpty()) {
                                Text(
                                    text = community.description,
                                    fontSize = 12.sp,
                                    color = secondaryText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = primaryText.copy(alpha = 0.1f))
                    Spacer(modifier = Modifier.height(8.dp))

                    // Announcements Channel Row
                    if (community.announcementChatId.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF00A884).copy(alpha = 0.12f))
                                .clickable { onOpenChat(community.announcementChatId) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("community_announcements_${community.communityId}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Campaign,
                                contentDescription = "Announcements",
                                tint = Color(0xFF00A884),
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Announcements", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = primaryText)
                                Text(
                                    text = announcementChat?.lastMessage?.ifEmpty { "Community updates & notices" } ?: "Community updates & notices",
                                    fontSize = 12.sp,
                                    color = secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if ((announcementChat?.unreadCount ?: 0) > 0) {
                                Badge(containerColor = Color(0xFF00A884)) {
                                    Text("${announcementChat?.unreadCount}", color = Color.White, fontSize = 10.sp)
                                }
                            }
                        }
                    }

                    // Linked Topic Group Rows
                    linkedGroups.forEach { groupChat ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenChat(groupChat.chatId) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("community_group_${groupChat.chatId}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Forum,
                                contentDescription = null,
                                tint = secondaryText,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(groupChat.contactName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = primaryText)
                                if (groupChat.lastMessage.isNotEmpty()) {
                                    Text(
                                        text = groupChat.lastMessage,
                                        fontSize = 12.sp,
                                        color = secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (groupChat.unreadCount > 0) {
                                Badge(containerColor = Color(0xFF00A884)) {
                                    Text("${groupChat.unreadCount}", color = Color.White, fontSize = 10.sp)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Action Buttons Row: Add Group & Leave Community
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onOpenAddGroup(community) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("add_community_group_${community.communityId}"),
                            shape = CircleShape,
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00A884).copy(alpha = 0.6f))
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFF00A884), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Group", color = Color(0xFF00A884), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }

                        TextButton(
                            onClick = { onRequestLeaveCommunity(community) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("leave_community_${community.communityId}")
                        ) {
                            Text("Leave", color = Color(0xFFE53935), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StarredMessagesDialog(
    starredMessages: List<StarredMessageEntry>,
    chats: List<Chat>,
    onOpenChat: (String) -> Unit,
    onUnstar: (StarredMessageEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val chatsById = remember(chats) { chats.associateBy { it.chatId } }
    val dateFormatter = remember { SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()) }
    val isDark = isSystemInDarkTheme()
    val brandAccent = if (isDark) Color(0xFF00D494) else Color(0xFF075E54)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFFB300))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Starred Messages", fontWeight = FontWeight.Bold, color = brandAccent)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                if (starredMessages.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.StarBorder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No starred messages yet.\nLong-press any message to star it.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items = starredMessages, key = { it.messageId }) { entry ->
                            val chatName = chatsById[entry.chatId]?.contactName ?: "Conversation"
                            val formattedTime = remember(entry.timestamp) {
                                dateFormatter.format(Date(entry.timestamp))
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenChat(entry.chatId) }
                                    .testTag("starred_entry_${entry.messageId}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${entry.senderName.ifEmpty { "Contact" }} • $chatName",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = brandAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = entry.text.ifEmpty {
                                                when (entry.mediaType) {
                                                    "image" -> "📸 Photo"
                                                    "video" -> "🎥 Video"
                                                    "audio" -> "🎤 Voice Message"
                                                    "file" -> "📄 File"
                                                    "poll" -> "📊 Poll"
                                                    else -> "Saved message"
                                                }
                                            },
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = formattedTime,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { onUnstar(entry) },
                                        modifier = Modifier.testTag("unstar_entry_${entry.messageId}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = "Remove star",
                                            tint = Color(0xFFFFB300)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Close", color = brandAccent)
            }
        },
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("starred_messages_dialog")
    )
}

@Composable
fun StartCallPickerDialog(
    chats: List<Chat>,
    otherUsers: List<User>,
    onStartCall: (String, String, String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val brandAccent = if (isDark) Color(0xFF00D494) else Color(0xFF075E54)

    val callContacts = remember(chats, otherUsers) {
        val seenIds = mutableSetOf<String>()
        val result = mutableListOf<Triple<String, String, String>>()
        chats.filter { !it.isGroup && it.contactId.isNotEmpty() }.forEach { chat ->
            if (seenIds.add(chat.contactId)) {
                result.add(Triple(chat.contactId, chat.contactName, chat.contactPhotoUrl))
            }
        }
        otherUsers.forEach { user ->
            if (user.uid.isNotEmpty() && seenIds.add(user.uid)) {
                result.add(Triple(user.uid, user.name, user.photoUrl))
            }
        }
        result
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Start a Call", fontWeight = FontWeight.Bold, color = brandAccent) },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
                if (callContacts.isEmpty()) {
                    Text(
                        text = "No contacts found yet. Start a chat first to place a call.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(callContacts, key = { it.first }) { (uid, name, photoUrl) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    painter = rememberAsyncImagePainter(
                                        model = photoUrl.ifEmpty { "https://api.dicebear.com/7.x/adventurer/png?seed=$name" }
                                    ),
                                    contentDescription = name,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = name,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = { onStartCall(uid, name, photoUrl, false) },
                                    modifier = Modifier.testTag("call_voice_$uid")
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = "Voice Call $name", tint = Color(0xFF00A884))
                                }
                                IconButton(
                                    onClick = { onStartCall(uid, name, photoUrl, true) },
                                    modifier = Modifier.testTag("call_video_$uid")
                                ) {
                                    Icon(Icons.Default.Videocam, contentDescription = "Video Call $name", tint = Color(0xFF00A884))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Close", color = brandAccent)
            }
        },
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("start_call_picker_dialog")
    )
}

@Composable
fun CreateCommunityDialog(
    otherUsers: List<User>,
    groupChats: List<Chat>,
    onCreate: (String, String, List<String>, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    val selectedMemberIds = remember { mutableStateListOf<String>() }
    val selectedGroupIds = remember { mutableStateListOf<String>() }
    val isDark = isSystemInDarkTheme()
    val brandAccent = if (isDark) Color(0xFF00D494) else Color(0xFF075E54)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Community", fontWeight = FontWeight.Bold, color = brandAccent) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Community Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("community_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (Optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("community_desc_input")
                )

                if (otherUsers.isNotEmpty() || groupChats.isNotEmpty()) {
                    LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                        if (groupChats.isNotEmpty()) {
                            item {
                                Text("Link Existing Groups", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            items(groupChats, key = { it.chatId }) { grp ->
                                val isChecked = selectedGroupIds.contains(grp.chatId)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            if (isChecked) selectedGroupIds.remove(grp.chatId)
                                            else selectedGroupIds.add(grp.chatId)
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = {
                                            if (it) selectedGroupIds.add(grp.chatId) else selectedGroupIds.remove(grp.chatId)
                                        }
                                    )
                                    Text(grp.contactName, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                        if (otherUsers.isNotEmpty()) {
                            item {
                                Text("Invite Members", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            items(otherUsers, key = { it.uid }) { user ->
                                val isChecked = selectedMemberIds.contains(user.uid)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            if (isChecked) selectedMemberIds.remove(user.uid)
                                            else selectedMemberIds.add(user.uid)
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = {
                                            if (it) selectedMemberIds.add(user.uid) else selectedMemberIds.remove(user.uid)
                                        }
                                    )
                                    Text(user.name, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name.trim(), description.trim(), selectedMemberIds.toList(), selectedGroupIds.toList()) },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A884)),
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_create_community_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("create_community_dialog")
    )
}

@Composable
fun AddGroupToCommunityDialog(
    community: Community,
    otherUsers: List<User>,
    onCreateGroup: (String, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var groupName by remember { mutableStateOf("") }
    val selectedIds = remember(community.memberUidsJson) {
        mutableStateListOf<String>().apply {
            addAll(community.memberUidsJson.split(",").filter { it.isNotBlank() })
        }
    }
    val isDark = isSystemInDarkTheme()
    val brandAccent = if (isDark) Color(0xFF00D494) else Color(0xFF075E54)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Group to ${community.name}", fontWeight = FontWeight.Bold, color = brandAccent) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text("Topic Group Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("community_group_name_input")
                )
                if (otherUsers.isNotEmpty()) {
                    Text("Members", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                        items(otherUsers, key = { it.uid }) { user ->
                            val isChecked = selectedIds.contains(user.uid)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        if (isChecked) selectedIds.remove(user.uid)
                                        else selectedIds.add(user.uid)
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = {
                                        if (it) {
                                            if (!selectedIds.contains(user.uid)) selectedIds.add(user.uid)
                                        } else {
                                            selectedIds.remove(user.uid)
                                        }
                                    }
                                )
                                Text(user.name, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreateGroup(groupName.trim(), selectedIds.toList()) },
                enabled = groupName.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A884)),
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_add_community_group_button")
            ) {
                Text("Add Group")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("add_community_group_dialog")
    )
}
