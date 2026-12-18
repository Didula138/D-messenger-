package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.models.Chat
import com.example.data.models.User
import com.example.ui.viewmodel.ChatViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A dedicated ChatListScreen component that queries Firestore via [ChatViewModel]
 * to display a list of active conversations for the authenticated user, complete with
 * real-time online/offline presence tracking indicators.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    viewModel: ChatViewModel,
    onNavigateToChat: (String) -> Unit,
    onNavigateToNewChat: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Automatically update presence status in Firestore when user enters or leaves ChatListScreen
    DisposableEffect(Unit) {
        viewModel.setUserOnlineStatus(true)
        onDispose {
            viewModel.setUserOnlineStatus(false)
        }
    }

    // Observe real-time Firestore active chats and user presence states from ChatViewModel
    val chats by viewModel.chatsState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUserState.collectAsStateWithLifecycle()
    val otherUsers by viewModel.otherUsersState.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var isSearchActive by remember { mutableStateOf(false) }
    var selectedFilterTab by remember { mutableStateOf("All") }
    var showMenuOverflow by remember { mutableStateOf(false) }

    // Filter conversations based on search query and selected filter chip (All, Unread, Online, Groups)
    val filteredChats = remember(chats, searchQuery, selectedFilterTab, otherUsers) {
        chats.filter { chat ->
            val matchesSearch = searchQuery.isBlank() ||
                    chat.contactName.contains(searchQuery, ignoreCase = true) ||
                    chat.lastMessage.contains(searchQuery, ignoreCase = true)

            val contact = if (!chat.isGroup) otherUsers.find { it.uid == chat.contactId } else null

            val matchesTab = when (selectedFilterTab) {
                "Unread" -> chat.unreadCount > 0
                "Online" -> !chat.isGroup && contact?.isOnline == true
                "Groups" -> chat.isGroup
                else -> true
            }

            matchesSearch && matchesTab
        }.sortedByDescending { it.lastMessageTime }
    }

    val unreadTotal = remember(chats) { chats.sumOf { it.unreadCount } }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("chat_list_screen"),
        topBar = {
            TopAppBar(
                title = {
                    if (isSearchActive) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search conversations...", fontSize = 15.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF00A884),
                                unfocusedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 8.dp)
                                .testTag("chat_list_search_input")
                        )
                    } else {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Chats",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                    color = Color(0xFF00A884)
                                )
                                if (unreadTotal > 0) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Badge(
                                        containerColor = Color(0xFF00A884),
                                        contentColor = Color.White
                                    ) {
                                        Text("$unreadTotal", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            if (currentUser != null) {
                                Text(
                                    text = currentUser?.name ?: "Connected to Firestore",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                },
                actions = {
                    // Search toggle button
                    IconButton(
                        onClick = {
                            isSearchActive = !isSearchActive
                            if (!isSearchActive) searchQuery = ""
                        },
                        modifier = Modifier.testTag("search_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isSearchActive) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = if (isSearchActive) "Close Search" else "Search Chats"
                        )
                    }

                    // Profile Avatar button
                    IconButton(
                        onClick = onNavigateToProfile,
                        modifier = Modifier.testTag("profile_avatar_button")
                    ) {
                        if (currentUser?.photoUrl.isNullOrEmpty()) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = "Profile",
                                tint = Color(0xFF00A884),
                                modifier = Modifier.size(32.dp)
                            )
                        } else {
                            AsyncImage(
                                model = currentUser?.photoUrl,
                                contentDescription = "Profile Photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }

                    // Overflow Menu
                    IconButton(
                        onClick = { showMenuOverflow = true },
                        modifier = Modifier.testTag("chat_list_menu_button")
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More Options")
                    }

                    DropdownMenu(
                        expanded = showMenuOverflow,
                        onDismissRequest = { showMenuOverflow = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("New Group") },
                            leadingIcon = { Icon(Icons.Default.GroupAdd, contentDescription = null) },
                            onClick = {
                                showMenuOverflow = false
                                onNavigateToNewChat()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Mark All Read") },
                            leadingIcon = { Icon(Icons.Default.DoneAll, contentDescription = null) },
                            onClick = {
                                showMenuOverflow = false
                                chats.forEach { viewModel.markChatMessagesAsRead(it.chatId) }
                                Toast.makeText(context, "All chats marked as read", Toast.LENGTH_SHORT).show()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Settings") },
                            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                            onClick = {
                                showMenuOverflow = false
                                onNavigateToSettings()
                            }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNavigateToNewChat,
                containerColor = Color(0xFF00A884),
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier
                    .testTag("fab_new_chat")
                    .semantics { contentDescription = "Start New Chat" }
            ) {
                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Filter Chips Bar (All, Unread, Online, Groups)
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filters = listOf("All", "Unread", "Online", "Groups")
                items(filters) { filter ->
                    val isSelected = selectedFilterTab == filter
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedFilterTab = filter },
                        label = { Text(filter) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF00A884).copy(alpha = 0.2f),
                            selectedLabelColor = Color(0xFF00A884)
                        ),
                        modifier = Modifier.testTag("filter_chip_$filter")
                    )
                }
            }

            // Chat Conversations List View
            if (filteredChats.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            tint = Color(0xFF00A884),
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (searchQuery.isNotEmpty()) "No chats matching '$searchQuery'" else "No Active Conversations Yet",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tap the green chat button below to select a contact and start messaging on Firestore.",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = onNavigateToNewChat,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A884)),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Start New Chat", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                val otherUsers by viewModel.otherUsersState.collectAsStateWithLifecycle()
                val usersMap = remember(otherUsers) { otherUsers.associateBy { it.uid } }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(
                        items = filteredChats,
                        key = { it.chatId }
                    ) { chat ->
                        val contactUser = if (!chat.isGroup) usersMap[chat.contactId] else null
                        ChatConversationRow(
                            chat = chat,
                            contactUser = contactUser,
                            onClick = { onNavigateToChat(chat.chatId) }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 76.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Individual chat conversation list item row component displaying contact info,
 * real-time online/offline presence indicator badges on user avatars,
 * message preview, unread count badge, and timestamp.
 */
@Composable
fun ChatConversationRow(
    chat: Chat,
    contactUser: User?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val formattedTime = remember(chat.lastMessageTime) {
        if (chat.lastMessageTime > 0) {
            com.example.data.util.TimeUtils.formatChatListRelativeTime(chat.lastMessageTime)
        } else ""
    }

    val contactName = if (chat.isGroup) chat.contactName else (contactUser?.name ?: chat.contactName)
    val contactPhotoUrl = if (chat.isGroup) chat.contactPhotoUrl else (contactUser?.photoUrl ?: chat.contactPhotoUrl)

    val avatarRequest = remember(contactPhotoUrl) {
        if (contactPhotoUrl.isNotEmpty()) {
            coil.request.ImageRequest.Builder(context)
                .data(contactPhotoUrl)
                .size(128, 128)
                .crossfade(true)
                .build()
        } else null
    }

    // Calculate last seen string for offline contacts
    val lastSeenText = remember(contactUser?.isOnline, contactUser?.lastSeen) {
        if (contactUser == null || contactUser.isOnline || contactUser.lastSeen <= 0L) {
            ""
        } else {
            val diff = System.currentTimeMillis() - contactUser.lastSeen
            when {
                diff < 60 * 1000 -> "just now"
                diff < 60 * 60 * 1000 -> "${diff / (60 * 1000)}m ago"
                diff < 24 * 60 * 60 * 1000 -> "today ${SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(contactUser.lastSeen))}"
                else -> SimpleDateFormat("MMM dd", Locale.getDefault()).format(Date(contactUser.lastSeen))
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Contact Avatar Container with Online/Offline Status Indicator Badges
        Box(
            modifier = Modifier.size(52.dp),
            contentAlignment = Alignment.BottomEnd
        ) {
            if (avatarRequest != null) {
                AsyncImage(
                    model = avatarRequest,
                    contentDescription = contactName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF00A884).copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = contactName.take(1).uppercase(),
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF00A884),
                        fontSize = 20.sp
                    )
                }
            }

            // Real-time Firestore Online/Offline Avatar Status Indicators
            if (!chat.isGroup && contactUser != null) {
                if (contactUser.isOnline) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .background(Color(0xFF25D366), CircleShape)
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                            .testTag("chat_online_indicator_${chat.chatId}")
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(Color(0xFF8696A0), CircleShape)
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                            .testTag("chat_offline_indicator_${chat.chatId}")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        // Contact Name, Presence Status Label and Message Preview
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = contactName,
                        fontWeight = if (chat.unreadCount > 0) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Textual Presence Indicator Badge beside contact name
                    if (!chat.isGroup && contactUser != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        if (contactUser.isOnline) {
                            Text(
                                text = "• Online",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF25D366),
                                modifier = Modifier.testTag("status_text_online_${chat.chatId}")
                            )
                        } else if (lastSeenText.isNotEmpty()) {
                            Text(
                                text = "• $lastSeenText",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Normal,
                                color = Color(0xFF8696A0),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("status_text_offline_${chat.chatId}")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = formattedTime,
                    fontSize = 12.sp,
                    color = if (chat.unreadCount > 0) Color(0xFF00A884) else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (chat.unreadCount > 0) FontWeight.Bold else FontWeight.Normal
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = chat.lastMessage.ifEmpty { "No messages yet" },
                    fontSize = 14.sp,
                    color = if (chat.unreadCount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (chat.unreadCount > 0) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Badge(
                        containerColor = Color(0xFF00A884),
                        contentColor = Color.White
                    ) {
                        Text(
                            text = if (chat.unreadCount > 99) "99+" else "${chat.unreadCount}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}
