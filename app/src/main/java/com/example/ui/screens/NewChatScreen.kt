package com.example.ui.screens

import com.example.ui.theme.liquidClickable
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassAccent
import androidx.compose.foundation.Image
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.data.models.User
import com.example.ui.viewmodel.ChatViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatScreen(
    viewModel: ChatViewModel,
    onNavigateBack: () -> Unit,
    onChatStarted: (String) -> Unit,
    onNavigateToProfile: (String) -> Unit = {}
) {
    val contacts by viewModel.otherUsersState.collectAsState()
    val activeChats by viewModel.chatsState.collectAsState()
    
    // Group creation states
    var isCreatingGroup by remember { mutableStateOf(false) }
    var groupName by remember { mutableStateOf("") }
    val selectedMembers = remember { mutableStateListOf<String>() }
    var showAddContactDialog by remember { mutableStateOf(false) }

    // Privacy-aware active group members (only users we already have an active private chat with)
    val activeGroupMembers = remember(activeChats, contacts) {
        val contactIds = activeChats.filter { !it.isGroup }.map { it.contactId }.toSet()
        contacts.filter { contactIds.contains(it.uid) }
    }

    // Inline Contact Search by Username states
    var contactSearchUsername by remember { mutableStateOf("") }
    var isSearchingContact by remember { mutableStateOf(false) }
    var foundContactAccounts by remember { mutableStateOf<List<User>>(emptyList()) }
    var contactSearchPerformed by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    Scaffold(
        containerColor = Color.Transparent,
        modifier = Modifier
            .fillMaxSize()
            .testTag("new_chat_screen"),
        topBar = {
            TopAppBar(
                modifier = Modifier.liquidGlass(
                    shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                    alpha = 0.84f,
                    borderAlpha = 0.45f,
                    specularHighlight = true
                ),
                title = {
                    Column {
                        Text(
                            text = if (isCreatingGroup) "New Group" else "Add New Chat",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF111B21)
                        )
                        Text(
                            text = if (isCreatingGroup) {
                                "${selectedMembers.size} of ${activeGroupMembers.size} selected"
                            } else {
                                "Search by username handle"
                            },
                            fontSize = 12.sp,
                            color = Color(0xFF667781)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (isCreatingGroup) {
                                isCreatingGroup = false
                                groupName = ""
                                selectedMembers.clear()
                            } else {
                                onNavigateBack()
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color(0xFF008069))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        },
        floatingActionButton = {
            if (isCreatingGroup && groupName.trim().isNotEmpty() && selectedMembers.isNotEmpty()) {
                FloatingActionButton(
                    onClick = {
                        viewModel.createGroupChat(
                            groupName = groupName.trim(),
                            groupPhotoUrl = "https://api.dicebear.com/7.x/identicon/png?seed=$groupName",
                            memberIds = selectedMembers.toList(),
                            onGroupCreated = onChatStarted
                        )
                    },
                    containerColor = Color(0xFF25D366),
                    contentColor = Color.White,
                    modifier = Modifier.testTag("create_group_submit_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Create Group")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.Transparent)
        ) {
            if (isCreatingGroup) {
                // Group Setup Fields
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(20.dp),
                            alpha = 0.68f,
                            borderAlpha = 0.38f,
                            specularHighlight = true
                        ),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Color.LightGray),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(32.dp), tint = Color.Gray)
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            OutlinedTextField(
                                value = groupName,
                                onValueChange = { groupName = it },
                                label = { Text("Group Name") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.Black,
                                    unfocusedTextColor = Color.Black,
                                    cursorColor = Color(0xFF075E54),
                                    focusedBorderColor = Color(0xFF075E54),
                                    focusedLabelColor = Color(0xFF075E54)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("group_name_input")
                                    .semantics { contentDescription = "Group Name Input Field" },
                                singleLine = true
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "SELECT PARTICIPANTS (FROM ACTIVE CONTACTS)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray
                        )
                    }
                }

                // Member selection list from existing active contacts
                if (activeGroupMembers.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Start a private chat with contacts first to add them to a group.",
                            color = Color.Gray,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(activeGroupMembers) { contact ->
                            val isSelected = selectedMembers.contains(contact.uid)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isSelected) {
                                            selectedMembers.remove(contact.uid)
                                        } else {
                                            selectedMembers.add(contact.uid)
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(contentAlignment = Alignment.BottomEnd) {
                                    Image(
                                        painter = rememberAsyncImagePainter(model = contact.photoUrl),
                                        contentDescription = "Contact Photo",
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(Color.LightGray),
                                        contentScale = ContentScale.Crop
                                    )
                                    if (contact.isOnline) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .background(Color(0xFF25D366), CircleShape)
                                                .border(2.dp, Color.White, CircleShape)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = contact.name,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.Black
                                        )
                                        Text(
                                            text = if (contact.isOnline) "• Online" else "• Offline",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (contact.isOnline) Color(0xFF25D366) else Color.Gray
                                        )
                                    }
                                    Text(
                                        text = "@${contact.username}",
                                        fontSize = 13.sp,
                                        color = Color.Gray,
                                        maxLines = 1
                                    )
                                }
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        if (checked == true) {
                                            if (!selectedMembers.contains(contact.uid)) {
                                                selectedMembers.add(contact.uid)
                                            }
                                        } else {
                                            selectedMembers.remove(contact.uid)
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = Color(0xFF075E54)
                                    )
                                )
                            }
                            HorizontalDivider(modifier = Modifier.padding(start = 76.dp), thickness = 0.5.dp, color = Color.LightGray)
                        }
                    }
                }
            } else {
                // Main selection options
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .liquidGlass(
                                    shape = RoundedCornerShape(20.dp),
                                    alpha = 0.72f,
                                    borderAlpha = 0.42f,
                                    specularHighlight = true
                                )
                                .liquidClickable { isCreatingGroup = true }
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                                .testTag("new_group_option"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .liquidGlassAccent(
                                        shape = CircleShape,
                                        startColor = Color(0xFF00A884),
                                        endColor = Color(0xFF00D494)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.GroupAdd, contentDescription = "New Group", tint = Color.White)
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "New Group Chat",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF111B21)
                                )
                                Text(
                                    text = "Create a private encrypted group",
                                    fontSize = 12.sp,
                                    color = Color(0xFF667781)
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .liquidGlass(
                                    shape = RoundedCornerShape(20.dp),
                                    alpha = 0.72f,
                                    borderAlpha = 0.42f,
                                    specularHighlight = true
                                )
                                .liquidClickable { showAddContactDialog = true }
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                                .testTag("new_contact_option"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .liquidGlassAccent(
                                        shape = CircleShape,
                                        startColor = Color(0xFF008069),
                                        endColor = Color(0xFF00A884)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = "New Contact", tint = Color.White)
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "New Contact",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF111B21)
                                )
                                Text(
                                    text = "Add a contact by username",
                                    fontSize = 12.sp,
                                    color = Color(0xFF667781)
                                )
                            }
                        }
                    }

                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                                .liquidGlass(
                                    shape = RoundedCornerShape(24.dp),
                                    alpha = 0.75f,
                                    borderAlpha = 0.45f,
                                    specularHighlight = true
                                ),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = "Start Secure Chat",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF075E54)
                                )
                                Text(
                                    text = "To preserve privacy, other users are not listed. Enter a user's exact username handle to search and connect.",
                                    fontSize = 12.sp,
                                    color = Color(0xFF667781),
                                    lineHeight = 16.sp
                                )

                                OutlinedTextField(
                                    value = contactSearchUsername,
                                    onValueChange = { 
                                        contactSearchUsername = it 
                                        contactSearchPerformed = false
                                        foundContactAccounts = emptyList()
                                    },
                                    label = { Text("Username Handle") },
                                    placeholder = { Text("e.g. elon, sundar") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.Black,
                                        unfocusedTextColor = Color.Black,
                                        cursorColor = Color(0xFF075E54),
                                        focusedBorderColor = Color(0xFF075E54),
                                        focusedLabelColor = Color(0xFF075E54)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("contact_username_search_input")
                                        .semantics { contentDescription = "Contact Username Search Input" },
                                    trailingIcon = {
                                        if (isSearchingContact) {
                                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = Color(0xFF075E54))
                                        } else {
                                            IconButton(
                                                onClick = {
                                                    val searchVal = contactSearchUsername.trim().lowercase()
                                                    if (searchVal.isNotEmpty()) {
                                                        isSearchingContact = true
                                                        coroutineScope.launch {
                                                            val accounts = viewModel.searchAllAccountsByUsername(searchVal)
                                                            foundContactAccounts = accounts
                                                            contactSearchPerformed = true
                                                            isSearchingContact = false
                                                        }
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.Default.Search, contentDescription = "Search", tint = Color(0xFF075E54))
                                            }
                                        }
                                    }
                                )

                                if (contactSearchPerformed) {
                                    /* search results */
                                    if (foundContactAccounts.isNotEmpty()) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            foundContactAccounts.forEach { contact ->
                                                Card(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .liquidGlass(
                                                            shape = RoundedCornerShape(16.dp),
                                                            alpha = 0.80f,
                                                            borderAlpha = 0.50f,
                                                            tint = Color(0xFFE8F5E9)
                                                        ),
                                                    shape = RoundedCornerShape(16.dp),
                                                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(12.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Image(
                                                            painter = rememberAsyncImagePainter(model = contact.photoUrl),
                                                            contentDescription = "Contact Photo",
                                                            modifier = Modifier
                                                                .size(50.dp)
                                                                .clip(CircleShape)
                                                                .background(Color.LightGray),
                                                            contentScale = ContentScale.Crop
                                                        )
                                                        Spacer(modifier = Modifier.width(12.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                                Text(
                                                                    text = contact.name,
                                                                    fontWeight = FontWeight.Bold,
                                                                    fontSize = 15.sp,
                                                                    color = Color.Black
                                                                )
                                                                Text(
                                                                    text = if (contact.isOnline) "• Online" else "• Offline",
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.Medium,
                                                                    color = if (contact.isOnline) Color(0xFF25D366) else Color.Gray
                                                                )
                                                            }
                                                            Text(
                                                                text = "@${contact.username}",
                                                                fontSize = 12.sp,
                                                                color = Color(0xFF075E54),
                                                                fontWeight = FontWeight.SemiBold
                                                            )
                                                            Spacer(modifier = Modifier.height(4.dp))
                                                            when (contact.accountType) {
                                                                "ORIGINAL_OWNER" -> {
                                                                    Surface(
                                                                        shape = RoundedCornerShape(6.dp),
                                                                        color = Color(0xFF008069)
                                                                    ) {
                                                                        Text(
                                                                            text = "👑 Original Owner",
                                                                            fontSize = 10.sp,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = Color.White,
                                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                        )
                                                                    }
                                                                }
                                                                "SECONDARY_ACCOUNT" -> {
                                                                    Surface(
                                                                        shape = RoundedCornerShape(6.dp),
                                                                        color = Color(0xFF5E35B1)
                                                                    ) {
                                                                        Text(
                                                                            text = "📱 Second Account (${contact.accountLabel})",
                                                                            fontSize = 10.sp,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = Color.White,
                                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                        )
                                                                    }
                                                                }
                                                                "REQUESTED_USERNAME" -> {
                                                                    Surface(
                                                                        shape = RoundedCornerShape(6.dp),
                                                                        color = Color(0xFFE65100)
                                                                    ) {
                                                                        Text(
                                                                            text = "⏳ Request Username (${contact.usernameRequestStatus})",
                                                                            fontSize = 10.sp,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = Color.White,
                                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                        )
                                                                    }
                                                                }
                                                                else -> {}
                                                            }
                                                        }
                                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                            OutlinedButton(
                                                                onClick = {
                                                                    onNavigateToProfile(contact.uid)
                                                                },
                                                                shape = RoundedCornerShape(8.dp),
                                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                                modifier = Modifier.testTag("view_profile_btn")
                                                            ) {
                                                                Text("Profile", color = Color(0xFF075E54), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                            }
                                                            Button(
                                                                onClick = {
                                                                    viewModel.startChatWithContact(contact, onChatStarted)
                                                                },
                                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF075E54)),
                                                                shape = RoundedCornerShape(8.dp),
                                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                                modifier = Modifier.testTag("start_chat_btn")
                                                            ) {
                                                                Text("Chat", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0))
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "User not found. Please verify the username handle and try again.",
                                                    fontSize = 12.sp,
                                                    color = Color.Black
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

            // Create New Contact Dialog
            if (showAddContactDialog) {
                var nameInput by remember { mutableStateOf("") }
                var usernameInput by remember { mutableStateOf("") }
                var errorMsg by remember { mutableStateOf("") }

                AlertDialog(
                    onDismissRequest = { showAddContactDialog = false },
                    title = { Text("Create New Contact", fontWeight = FontWeight.Bold, color = Color(0xFF008069)) },
                    text = {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Add a custom contact directly to your local sandbox database.", fontSize = 13.sp, color = Color.Gray)
                            
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it },
                                label = { Text("Full Name") },
                                placeholder = { Text("e.g. John Doe") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("add_contact_name_input").semantics { contentDescription = "Add Contact Full Name Input Field" },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFF008069),
                                    focusedLabelColor = Color(0xFF008069)
                                )
                            )

                            OutlinedTextField(
                                value = usernameInput,
                                onValueChange = { usernameInput = it },
                                label = { Text("Username Handle") },
                                placeholder = { Text("e.g. johndoe (no spaces)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("add_contact_username_input").semantics { contentDescription = "Add Contact Username Input Field" },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFF008069),
                                    focusedLabelColor = Color(0xFF008069)
                                )
                            )

                            if (errorMsg.isNotEmpty()) {
                                Text(errorMsg, color = Color.Red, fontSize = 12.sp)
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (nameInput.trim().isEmpty() || usernameInput.trim().isEmpty()) {
                                    errorMsg = "Both name and username are required."
                                    return@Button
                                }
                                val cleanUsername = usernameInput.trim().lowercase().replace(" ", "")
                                if (cleanUsername.isEmpty()) {
                                    errorMsg = "Username cannot be empty."
                                    return@Button
                                }
                                coroutineScope.launch {
                                    // Check if username already exists
                                    val existingUser = viewModel.getUserByUsername(cleanUsername)
                                    if (existingUser != null) {
                                        errorMsg = "Username handle already exists!"
                                    } else {
                                        viewModel.createAndAddSandboxUser(
                                            name = nameInput.trim(),
                                            username = cleanUsername
                                        ) { newUser ->
                                            showAddContactDialog = false
                                            viewModel.startChatWithContact(newUser) { chatId ->
                                                onChatStarted(chatId)
                                            }
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF008069))
                        ) {
                            Text("Create & Chat")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddContactDialog = false }) {
                            Text("Cancel", color = Color.Gray)
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = Color.White
                )
            }
        }
    }
}
