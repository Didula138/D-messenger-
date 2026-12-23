package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import com.example.ui.theme.LiquidGlassColors
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassAccent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.ui.viewmodel.ChatViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileManagementScreen(
    viewModel: ChatViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val currentUser by viewModel.currentUserState.collectAsState()
    val selectedImageUri by viewModel.selectedImageUri.collectAsState()

    var nameInput by remember { mutableStateOf(currentUser?.name ?: "") }
    var aboutInput by remember { mutableStateOf(currentUser?.about ?: "") }
    var avatarInput by remember { mutableStateOf(currentUser?.photoUrl ?: "") }
    var usernameInput by remember { mutableStateOf(currentUser?.username ?: "") }
    var phoneInput by remember { mutableStateOf(currentUser?.phoneNumber ?: "") }

    var isUploading by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableIntStateOf(0) }
    var uploadStatusMessage by remember { mutableStateOf("") }

    LaunchedEffect(currentUser) {
        currentUser?.let {
            if (nameInput.isEmpty()) nameInput = it.name
            if (aboutInput.isEmpty()) aboutInput = it.about
            if (avatarInput.isEmpty()) avatarInput = it.photoUrl
            if (usernameInput.isEmpty()) usernameInput = it.username
            if (phoneInput.isEmpty()) phoneInput = it.phoneNumber
        }
    }

    LaunchedEffect(selectedImageUri) {
        if (!selectedImageUri.isNullOrEmpty()) {
            avatarInput = selectedImageUri!!
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val uriStr = uri.toString()
            viewModel.setSelectedImageUri(uriStr)
            avatarInput = uriStr
        }
    }

    val isFirebaseSync = viewModel.isFirebaseSyncMode
    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
    val primaryText = if (isDark) LiquidGlassColors.TextPrimaryDark else LiquidGlassColors.TextPrimaryLight
    val secondaryText = if (isDark) LiquidGlassColors.TextSecondaryDark else LiquidGlassColors.TextSecondaryLight
    val glassTint = if (isDark) LiquidGlassColors.GlassFrostDark else LiquidGlassColors.GlassFrostLight
    val glassAlpha = if (isDark) 0.72f else 0.78f
    val glassBorderAlpha = if (isDark) 0.35f else 0.50f

    Scaffold(
        containerColor = Color.Transparent,
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_management_screen"),
        topBar = {
            TopAppBar(
                modifier = Modifier.liquidGlass(
                    shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                    alpha = if (isDark) 0.80f else 0.86f,
                    borderAlpha = glassBorderAlpha,
                    tint = glassTint,
                    specularHighlight = true
                ),
                title = {
                    Column {
                        Text(
                            text = "Profile Management",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText
                        )
                        Text(
                            text = if (isFirebaseSync) "Firebase Storage Sync Active" else "Local Sandbox Mode",
                            fontSize = 11.sp,
                            color = if (isFirebaseSync) Color(0xFF00A884) else secondaryText
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("profile_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF008069)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.Transparent)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Main Profile Edit Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(24.dp),
                        alpha = glassAlpha,
                        borderAlpha = glassBorderAlpha,
                        tint = glassTint,
                        specularHighlight = true
                    ),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Edit Profile & Photo",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryText
                    )

                    // Avatar Image Display with Overlay Camera Button
                    Box(
                        contentAlignment = Alignment.BottomEnd,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        val displayUrl = avatarInput.ifEmpty {
                            "https://api.dicebear.com/7.x/adventurer/png?seed=${nameInput.ifEmpty { "User" }}"
                        }

                        Image(
                            painter = rememberAsyncImagePainter(model = displayUrl),
                            contentDescription = "Profile Photo",
                            modifier = Modifier
                                .size(110.dp)
                                .clip(CircleShape)
                                .border(3.dp, Color(0xFF25D366), CircleShape)
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentScale = ContentScale.Crop
                        )

                        // Camera / Pick Photo Floating Action Button
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF075E54))
                                .border(2.dp, Color.White, CircleShape)
                                .clickable {
                                    viewModel.setSystemPickerActive(true)
                                    imagePickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .semantics { contentDescription = "Change Profile Picture" }
                                .testTag("change_profile_photo_fab"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoCamera,
                                contentDescription = "Camera",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Quick Actions for Avatar
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.setSystemPickerActive(true)
                                imagePickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, secondaryText.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = primaryText),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("pick_gallery_photo_btn")
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF008069))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Gallery Photo", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                val randomSeed = (1..1000).random().toString()
                                val newAvatar = "https://api.dicebear.com/7.x/adventurer/png?seed=$randomSeed"
                                avatarInput = newAvatar
                                viewModel.setSelectedImageUri(null)
                                Toast.makeText(context, "Generated new avatar seed!", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, secondaryText.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = primaryText),
                            modifier = Modifier.testTag("generate_avatar_btn")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF008069))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Random Avatar", fontSize = 12.sp)
                        }
                    }

                    HorizontalDivider(color = secondaryText.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 4.dp))

                    // Display Name Input (Saved to Firebase Auth & User Profile)
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name (Firebase Auth)", color = secondaryText) },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = Color(0xFF008069)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = primaryText,
                            unfocusedTextColor = primaryText,
                            cursorColor = Color(0xFF008069),
                            focusedBorderColor = Color(0xFF00A884),
                            unfocusedBorderColor = secondaryText.copy(alpha = 0.45f),
                            focusedLabelColor = Color(0xFF008069)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                            .semantics { contentDescription = "Display Name Input" }
                    )

                    // Profile Picture URL Input (Saved to Firebase Auth photoUri & User Profile)
                    OutlinedTextField(
                        value = avatarInput,
                        onValueChange = { avatarInput = it },
                        label = { Text("Profile Picture URL (Firebase Auth)", color = secondaryText) },
                        leadingIcon = { Icon(Icons.Default.Link, contentDescription = null, tint = Color(0xFF008069)) },
                        trailingIcon = {
                            if (avatarInput.isNotEmpty()) {
                                IconButton(onClick = { avatarInput = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear URL", tint = secondaryText)
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = primaryText,
                            unfocusedTextColor = primaryText,
                            cursorColor = Color(0xFF008069),
                            focusedBorderColor = Color(0xFF00A884),
                            unfocusedBorderColor = secondaryText.copy(alpha = 0.45f),
                            focusedLabelColor = Color(0xFF008069)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_photo_url_input")
                            .semantics { contentDescription = "Profile Picture URL Input" }
                    )

                    // Username Input
                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { usernameInput = it },
                        label = { Text("Username (@handle)", color = secondaryText) },
                        leadingIcon = { Icon(Icons.Default.AlternateEmail, contentDescription = null, tint = Color(0xFF008069)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = primaryText,
                            unfocusedTextColor = primaryText,
                            cursorColor = Color(0xFF008069),
                            focusedBorderColor = Color(0xFF00A884),
                            unfocusedBorderColor = secondaryText.copy(alpha = 0.45f),
                            focusedLabelColor = Color(0xFF008069)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_username_input")
                            .semantics { contentDescription = "Username Input" }
                    )

                    // About / Bio Status Input
                    OutlinedTextField(
                        value = aboutInput,
                        onValueChange = { aboutInput = it },
                        label = { Text("About / Status", color = secondaryText) },
                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFF008069)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = primaryText,
                            unfocusedTextColor = primaryText,
                            cursorColor = Color(0xFF008069),
                            focusedBorderColor = Color(0xFF00A884),
                            unfocusedBorderColor = secondaryText.copy(alpha = 0.45f),
                            focusedLabelColor = Color(0xFF008069)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_about_input")
                            .semantics { contentDescription = "About Status Input" }
                    )

                    // Phone Number Input
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text("Phone Number", color = secondaryText) },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = Color(0xFF008069)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = primaryText,
                            unfocusedTextColor = primaryText,
                            cursorColor = Color(0xFF008069),
                            focusedBorderColor = Color(0xFF00A884),
                            unfocusedBorderColor = secondaryText.copy(alpha = 0.45f),
                            focusedLabelColor = Color(0xFF008069)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_phone_input")
                            .semantics { contentDescription = "Phone Number Input" }
                    )

                    // Firebase Storage Upload Progress Card Banner
                    AnimatedVisibility(
                        visible = isUploading,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.4f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF25D366)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = Color(0xFF25D366),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = uploadStatusMessage.ifEmpty { "Uploading profile picture to Firebase Storage..." },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { uploadProgress / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = Color(0xFF25D366),
                                    trackColor = Color.White.copy(alpha = 0.2f)
                                )
                            }
                        }
                    }

                    // Save Profile Button
                    Button(
                        enabled = !isUploading && nameInput.trim().isNotEmpty(),
                        onClick = {
                            isUploading = true
                            uploadProgress = 0
                            uploadStatusMessage = "Saving profile & uploading image to Firebase Storage..."

                            viewModel.uploadProfilePictureAndSave(
                                context = context,
                                name = nameInput.trim(),
                                about = aboutInput.trim(),
                                photoUriStr = avatarInput.trim(),
                                username = usernameInput.trim(),
                                phoneNumber = phoneInput.trim(),
                                onProgress = { pct ->
                                    uploadProgress = pct
                                    uploadStatusMessage = "Uploading profile picture to Firebase Storage ($pct%)..."
                                },
                                onSuccess = { msg ->
                                    isUploading = false
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                },
                                onError = { err ->
                                    isUploading = false
                                    Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_profile_button")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isUploading) "Uploading to Firebase Storage..." else "Save Profile to Firebase",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                    }
                }
            }

            // Live Profile Card Preview
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(24.dp),
                        alpha = glassAlpha,
                        borderAlpha = glassBorderAlpha,
                        tint = glassTint,
                        specularHighlight = true
                    ),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Live Contact Card Preview",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryText
                    )

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = primaryText.copy(alpha = 0.06f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, secondaryText.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            val previewPhoto = avatarInput.ifEmpty {
                                "https://api.dicebear.com/7.x/adventurer/png?seed=${nameInput.ifEmpty { "User" }}"
                            }

                            Box(contentAlignment = Alignment.BottomEnd) {
                                Image(
                                    painter = rememberAsyncImagePainter(model = previewPhoto),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(primaryText.copy(alpha = 0.1f)),
                                    contentScale = ContentScale.Crop
                                )
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF25D366))
                                        .border(1.5.dp, Color.White, CircleShape)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = nameInput.ifEmpty { "Your Display Name" },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = primaryText
                                    )
                                    if (usernameInput.isNotEmpty()) {
                                        Text(
                                            text = "@${usernameInput.removePrefix("@")}",
                                            fontSize = 12.sp,
                                            color = Color(0xFF00A884),
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(2.dp))

                                Text(
                                    text = aboutInput.ifEmpty { "Hey there! I am using Messenger." },
                                    fontSize = 13.sp,
                                    color = secondaryText,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
