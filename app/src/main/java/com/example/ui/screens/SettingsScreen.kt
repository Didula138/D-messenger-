package com.example.ui.screens

import com.example.data.util.ApkSharingHelper
import com.example.ui.theme.glassmorphism
import com.example.ui.theme.liquidGlass
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Image
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.example.ui.viewmodel.ChatViewModel

enum class SettingsCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val badgeColor: Color
) {
    ALL("all", "All Settings", "Full overview of all settings", Icons.Default.Settings, Color(0xFF00A884)),
    APPLOCK("app_lock", "App Lock & Security", "PIN code, Fingerprint & Fast Unlock", Icons.Default.Security, Color(0xFF25D366)),
    PROFILE("profile", "Profile & Account", "Display Name, Avatar & Status", Icons.Default.Person, Color(0xFF008069)),
    THEMES("themes", "Chat Themes", "Wallpapers & Background presets", Icons.Default.Palette, Color(0xFF00A884)),
    MEDIA("media", "Media Quality", "Photo & Video HD / 4K upload", Icons.Default.HighQuality, Color(0xFFFFB300)),
    SHARING("sharing", "App Distribution", "Share D-Store link & APK file", Icons.Default.Share, Color(0xFF0288D1)),
    PASSWORD("password", "Auth & Password", "Change account password", Icons.Default.VpnKey, Color(0xFFE53935))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: ChatViewModel,
    onNavigateBack: () -> Unit,
    onSignOut: () -> Unit,
    onNavigateToProfile: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val currentUser by viewModel.currentUserState.collectAsState()
    val selectedQuality by viewModel.mediaQualityState.collectAsState()
    val appUpdateState by viewModel.appUpdateState.collectAsState()

    val selectedChatThemeId by viewModel.selectedChatTheme.collectAsStateWithLifecycle()
    val selectedBubbleAccentId by viewModel.selectedBubbleAccent.collectAsStateWithLifecycle()
    val customWallpaperUri by viewModel.customWallpaperUri.collectAsStateWithLifecycle()
    val activeThemePreset = remember(selectedChatThemeId) {
        com.example.data.models.ChatThemeManager.getPresetById(selectedChatThemeId)
    }
    val activeBubbleAccent = remember(selectedBubbleAccentId) {
        com.example.data.models.ChatThemeManager.getBubbleAccentById(selectedBubbleAccentId)
    }
    var showThemeDialog by remember { mutableStateOf(false) }

    val customWallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
            viewModel.setCustomWallpaperUri(uri.toString())
            viewModel.setChatTheme("custom_wallpaper")
            Toast.makeText(context, "Custom chat wallpaper applied!", Toast.LENGTH_SHORT).show()
        }
    }

    var nameInput by remember { mutableStateOf(currentUser?.name ?: "") }
    var aboutInput by remember { mutableStateOf(currentUser?.about ?: "") }
    var avatarInput by remember { mutableStateOf(currentUser?.photoUrl ?: "") }
    var usernameInput by remember { mutableStateOf(currentUser?.username ?: "") }

    var newPasswordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    var selectedCategory by remember { mutableStateOf(SettingsCategory.ALL) }
    var showSignOutConfirmModal by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedCategory != SettingsCategory.ALL) {
        selectedCategory = SettingsCategory.ALL
    }

    val isAppLockEnabled by viewModel.isAppLockEnabled.collectAsState()
    val appLockPin by viewModel.appLockPin.collectAsState()
    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsState()
    val preferredBiometricMode by viewModel.preferredBiometricMode.collectAsState()
    val isFastUnlockEnabled by viewModel.isFastUnlockEnabled.collectAsState()
    val selectedImageUri by viewModel.selectedImageUri.collectAsState()

    var showPinSetupModal by remember { mutableStateOf(false) }
    var pendingEnableBiometricAfterPin by remember { mutableStateOf(false) }
    var setupPinInput by remember { mutableStateOf("") }
    var setupPinConfirm by remember { mutableStateOf("") }
    var setupPinError by remember { mutableStateOf("") }

    var showPublishModal by remember { mutableStateOf(false) }
    var publishVersionInput by remember { mutableStateOf("") }
    var publishNotesInput by remember { mutableStateOf("") }
    var publishIsMandatory by remember { mutableStateOf(false) }

    LaunchedEffect(currentUser, selectedImageUri) {
        currentUser?.let {
            if (nameInput.isEmpty()) nameInput = it.name
            if (aboutInput.isEmpty()) aboutInput = it.about
            if (avatarInput.isEmpty() || !selectedImageUri.isNullOrEmpty()) {
                avatarInput = selectedImageUri ?: it.photoUrl
            }
            if (usernameInput.isEmpty()) usernameInput = it.username
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val uriStr = uri.toString()
            viewModel.setSelectedImageUri(uriStr)
            avatarInput = uriStr
        }
    }

    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
    val primaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextPrimaryDark else com.example.ui.theme.LiquidGlassColors.TextPrimaryLight
    val secondaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextSecondaryDark else com.example.ui.theme.LiquidGlassColors.TextSecondaryLight
    val glassTint = if (isDark) com.example.ui.theme.LiquidGlassColors.GlassFrostDark else com.example.ui.theme.LiquidGlassColors.GlassFrostLight
    val glassAlpha = if (isDark) 0.72f else 0.78f
    val glassBorderAlpha = if (isDark) 0.35f else 0.50f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_screen"),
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
                        Text(
                            text = if (selectedCategory == SettingsCategory.ALL) "Settings" else selectedCategory.title,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (selectedCategory != SettingsCategory.ALL) {
                                    selectedCategory = SettingsCategory.ALL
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // MAIN MENU MODE
            if (selectedCategory == SettingsCategory.ALL) {
                // Profile Header Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = RoundedCornerShape(22.dp),
                            alpha = glassAlpha,
                            borderAlpha = glassBorderAlpha,
                            tint = glassTint,
                            specularHighlight = true
                        )
                        .clickable { selectedCategory = SettingsCategory.PROFILE },
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Image(
                            painter = rememberAsyncImagePainter(
                                model = avatarInput.ifEmpty { "https://api.dicebear.com/7.x/adventurer/png?seed=$nameInput" }
                            ),
                            contentDescription = "Profile Photo",
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .border(2.dp, Color(0xFF00A884), CircleShape)
                                .background(primaryText.copy(alpha = 0.08f)),
                            contentScale = ContentScale.Crop
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = nameInput.ifEmpty { "User" },
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryText
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (aboutInput.isNotBlank()) aboutInput else "Hey there! I am using Messenger.",
                                fontSize = 13.sp,
                                color = secondaryText,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Edit Profile",
                            tint = Color(0xFF00A884),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // MENU SECTION 1: ACCOUNT & SECURITY
                SettingsSectionHeader("ACCOUNT & SECURITY")

                SettingsMenuItemRow(
                    title = "Profile & Account",
                    subtitle = "Display name, username, status & photo",
                    icon = Icons.Default.Person,
                    iconBgColor = Color(0xFF00A884),
                    onClick = { selectedCategory = SettingsCategory.PROFILE }
                )

                SettingsMenuItemRow(
                    title = "App Lock & Security",
                    subtitle = "PIN code, Fingerprint & Fast Unlock",
                    icon = Icons.Default.Security,
                    iconBgColor = Color(0xFF25D366),
                    badgeText = if (isAppLockEnabled) "ON" else "OFF",
                    badgeColor = if (isAppLockEnabled) Color(0xFF25D366) else Color.Gray,
                    onClick = { selectedCategory = SettingsCategory.APPLOCK }
                )

                SettingsMenuItemRow(
                    title = "Password & Auth Security",
                    subtitle = "Change account password and security options",
                    icon = Icons.Default.VpnKey,
                    iconBgColor = Color(0xFF0288D1),
                    onClick = { selectedCategory = SettingsCategory.PASSWORD }
                )

                // MENU SECTION 2: APPEARANCE & MEDIA
                SettingsSectionHeader("APPEARANCE & MEDIA")

                SettingsMenuItemRow(
                    title = "Chat Themes & Wallpapers",
                    subtitle = "Wallpapers, colors & theme presets",
                    icon = Icons.Default.Palette,
                    iconBgColor = Color(0xFF00A884),
                    badgeText = activeThemePreset.name,
                    badgeColor = Color(0xFF25D366),
                    onClick = { selectedCategory = SettingsCategory.THEMES }
                )

                SettingsMenuItemRow(
                    title = "Media Upload Quality",
                    subtitle = "Photo & video resolution settings",
                    icon = Icons.Default.HighQuality,
                    iconBgColor = Color(0xFFFFB300),
                    badgeText = selectedQuality,
                    badgeColor = Color(0xFFFFB300),
                    onClick = { selectedCategory = SettingsCategory.MEDIA }
                )

                // MENU SECTION 3: APP & UPDATES
                SettingsSectionHeader("APP & UPDATES")

                SettingsMenuItemRow(
                    title = "App Distribution & Updates",
                    subtitle = "Version ${appUpdateState.currentVersion} • Share APK file",
                    icon = Icons.Default.Share,
                    iconBgColor = Color(0xFF9C27B0),
                    badgeText = if (appUpdateState.isUpdateAvailable) "UPDATE" else "v${appUpdateState.currentVersion}",
                    badgeColor = if (appUpdateState.isUpdateAvailable) Color(0xFFFFB300) else Color(0xFF0288D1),
                    onClick = { selectedCategory = SettingsCategory.SHARING }
                )

                // MENU SECTION 4: SESSION
                SettingsSectionHeader("SESSION")

                SettingsMenuItemRow(
                    title = "Sign Out Current Session",
                    subtitle = "Log out from this account on this device",
                    icon = Icons.Default.Logout,
                    iconBgColor = Color(0xFFE53935),
                    titleColor = Color(0xFFFF5252),
                    onClick = { showSignOutConfirmModal = true }
                )
            }

            // Profile Information Card
            if (selectedCategory == SettingsCategory.PROFILE) {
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
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CategoryHeaderBadge("Profile & Account Info", Icons.Default.Person, Color(0xFF00A884))

                        // Avatar Image Display
                        Box(
                            contentAlignment = Alignment.BottomEnd,
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            Image(
                                painter = rememberAsyncImagePainter(
                                    model = avatarInput.ifEmpty { "https://api.dicebear.com/7.x/adventurer/png?seed=$nameInput" }
                                ),
                                contentDescription = "My Photo",
                                modifier = Modifier
                                    .size(100.dp)
                                    .clip(CircleShape)
                                    .border(2.5.dp, Color(0xFF00A884), CircleShape)
                                    .background(primaryText.copy(alpha = 0.08f)),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF075E54))
                                    .clickable {
                                        // Set random fun seed
                                        val randomSeed = (1..100).random().toString()
                                        avatarInput = "https://api.dicebear.com/7.x/adventurer/png?seed=$randomSeed"
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh Seed", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }

                        // Name Edit Input
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("Display Name", color = secondaryText) },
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
                                .testTag("settings_name_input")
                                .semantics { contentDescription = "Edit Display Name" }
                        )

                        // Profile Picture URL Edit Input
                        OutlinedTextField(
                            value = avatarInput,
                            onValueChange = { avatarInput = it },
                            label = { Text("Profile Picture URL", color = secondaryText) },
                            singleLine = true,
                            trailingIcon = {
                                if (avatarInput.isNotEmpty()) {
                                    IconButton(onClick = { avatarInput = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear", tint = secondaryText)
                                    }
                                }
                            },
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
                                .testTag("settings_photo_url_input")
                                .semantics { contentDescription = "Edit Profile Picture URL" }
                        )

                        // Username Edit Input
                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = { usernameInput = it },
                            label = { Text("Username", color = secondaryText) },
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
                                .testTag("settings_username_input")
                                .semantics { contentDescription = "Edit Username" }
                        )

                        // About Edit Input
                        OutlinedTextField(
                            value = aboutInput,
                            onValueChange = { aboutInput = it },
                            label = { Text("About Status", color = secondaryText) },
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
                                .testTag("settings_about_input")
                                .semantics { contentDescription = "Edit About Status" }
                        )

                        // Custom Photo Image Picker
                        Button(
                            onClick = {
                                viewModel.setSystemPickerActive(true)
                                imagePickerLauncher.launch(
                                    androidx.activity.result.PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E2A30)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = "Pick Photo", tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (avatarInput.isNotEmpty() && avatarInput != currentUser?.photoUrl) "Image Selected" else "Choose from Gallery", color = Color.White)
                        }

                        if (onNavigateToProfile != null) {
                            OutlinedButton(
                                onClick = { onNavigateToProfile.invoke() },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = primaryText),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00A884)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("open_profile_management_btn")
                            ) {
                                Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Color(0xFF00A884))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Open Dedicated Profile View", color = primaryText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.uploadProfilePictureAndSave(
                                    context = context,
                                    name = nameInput.trim(),
                                    about = aboutInput.trim(),
                                    photoUriStr = avatarInput.trim(),
                                    username = usernameInput.trim(),
                                    onProgress = { },
                                    onSuccess = { msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    },
                                    onError = { err ->
                                        Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                    }
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF075E54)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_save_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Profile Changes")
                        }
                    }
                }
            }

            // Media Upload Quality Card (Standard, HD 1080p, 4K Ultra HD)
            if (selectedCategory == SettingsCategory.MEDIA) {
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.HighQuality,
                                contentDescription = null,
                                tint = Color(0xFFFFB300)
                            )
                            Column {
                                Text(
                                    text = "Media Upload Quality",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryText
                                )
                                Text(
                                    text = "Resolution for Statuses, Chats & Profile Photo",
                                    fontSize = 12.sp,
                                    color = secondaryText
                                )
                            }
                        }

                        HorizontalDivider(color = secondaryText.copy(alpha = 0.2f))

                        listOf(
                            Triple("Standard", "⚡ Standard Quality", "Saves data, faster upload speed with default compression"),
                            Triple("HD 1080p", "📺 HD Quality (1080p)", "Clear high-definition video and photo uploads"),
                            Triple("4K Ultra HD", "💎 4K Ultra HD Quality", "Maximum uncompressed crystal clear resolution (Up to 4K)")
                        ).forEach { (qualityKey, label, desc) ->
                            val isSelected = selectedQuality == qualityKey
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) Color(0xFF00A884).copy(alpha = 0.16f) else primaryText.copy(alpha = 0.05f))
                                    .border(
                                        width = if (isSelected) 1.5.dp else 0.dp,
                                        color = if (isSelected) Color(0xFF00A884) else Color.Transparent,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { viewModel.setMediaQuality(qualityKey) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { viewModel.setMediaQuality(qualityKey) },
                                    colors = RadioButtonDefaults.colors(selectedColor = Color(0xFF00A884), unselectedColor = secondaryText)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = label,
                                            color = primaryText,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        if (qualityKey == "4K Ultra HD") {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color(0xFFFFB300))
                                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                            ) {
                                                Text("4K", color = Color.Black, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                    Text(
                                        text = desc,
                                        color = secondaryText,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // App Lock & Biometric Security Setup Card
            val biometricManager = remember(context) { androidx.biometric.BiometricManager.from(context) }
            val biometricSupportStatus = remember(biometricManager) {
                when (biometricManager.canAuthenticate(
                    androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
                )) {
                    androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS -> "Fingerprint & Face ID Hardware Supported"
                    androidx.biometric.BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "Supported (Register in Phone Settings)"
                    else -> "Biometric Supported (Fingerprint / Face ID)"
                }
            }

            if (selectedCategory == SettingsCategory.APPLOCK) {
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = "App Lock Security",
                            tint = Color(0xFF00A884)
                        )
                        Text(
                            text = "App Lock & Biometrics",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText
                        )
                    }

                    HorizontalDivider(color = secondaryText.copy(alpha = 0.2f))

                    // 1. Enable App Lock Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable App Lock",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryText
                            )
                            Text(
                                text = if (isAppLockEnabled) "App locks automatically when opened" else "Lock protection disabled",
                                fontSize = 12.sp,
                                color = secondaryText
                            )
                        }
                        Switch(
                            checked = isAppLockEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && appLockPin.length != 4) {
                                    pendingEnableBiometricAfterPin = false
                                    showPinSetupModal = true
                                } else {
                                    viewModel.setAppLockEnabled(enabled)
                                    Toast.makeText(context, if (enabled) "App Lock Enabled" else "App Lock Disabled", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF00A884)
                            ),
                            modifier = Modifier.testTag("app_lock_switch")
                        )
                    }

                    // 2. Set or Change PIN Button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(primaryText.copy(alpha = 0.06f))
                            .clickable {
                                pendingEnableBiometricAfterPin = false
                                showPinSetupModal = true
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("setup_pin_row"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Pin, contentDescription = null, tint = Color(0xFF008069))
                            Column {
                                Text(
                                    text = if (appLockPin.length != 4) "Create 4-Digit PIN" else "Change 4-Digit PIN",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryText
                                )
                                Text(
                                    text = if (appLockPin.length != 4) "Required before enabling App Lock" else "Custom PIN configured (****)",
                                    fontSize = 11.sp,
                                    color = secondaryText
                                )
                            }
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = secondaryText)
                    }

                    // 3. Biometric Unlock Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Fingerprint / Face ID Unlock",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryText
                            )
                            Text(
                                text = biometricSupportStatus,
                                fontSize = 12.sp,
                                color = Color(0xFF00A884)
                            )
                        }
                        Switch(
                            checked = isBiometricEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && appLockPin.length != 4) {
                                    pendingEnableBiometricAfterPin = true
                                    showPinSetupModal = true
                                    Toast.makeText(context, "Create a 4-digit PIN first to enable Biometric Unlock", Toast.LENGTH_SHORT).show()
                                } else {
                                    viewModel.setBiometricEnabled(enabled)
                                    Toast.makeText(context, if (enabled) "Biometric unlock enabled" else "Biometric unlock disabled", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF00A884)
                            ),
                            modifier = Modifier.testTag("biometric_switch")
                        )
                    }

                    if (isBiometricEnabled) {
                        HorizontalDivider(color = secondaryText.copy(alpha = 0.15f))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Biometric Mode Preference",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryText
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val modes = listOf(
                                    "auto" to "Auto / Both",
                                    "face" to "Face ID",
                                    "fingerprint" to "Fingerprint"
                                )
                                modes.forEach { (modeKey, modeLabel) ->
                                    val isSelected = preferredBiometricMode == modeKey
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { viewModel.setPreferredBiometricMode(modeKey) },
                                        label = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = when(modeKey) {
                                                        "face" -> Icons.Default.Face
                                                        "fingerprint" -> Icons.Default.Fingerprint
                                                        else -> Icons.Default.AutoMode
                                                    },
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(modeLabel, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                                            }
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFF00A884),
                                            selectedLabelColor = Color.White,
                                            containerColor = primaryText.copy(alpha = 0.08f),
                                            labelColor = primaryText
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // 4. High-Speed Fast Unlock Switch
                    HorizontalDivider(color = secondaryText.copy(alpha = 0.15f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "⚡ High-Speed Fast Unlock",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryText
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFFFFD700))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text("FAST", color = Color.Black, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = if (isFastUnlockEnabled) "Instant biometric & zero-delay PIN verification" else "Standard unlock delay active",
                                fontSize = 12.sp,
                                color = secondaryText
                            )
                        }
                        Switch(
                            checked = isFastUnlockEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.setFastUnlockEnabled(enabled)
                                Toast.makeText(context, if (enabled) "Fast Unlock Enabled ⚡" else "Standard Delay Enabled", Toast.LENGTH_SHORT).show()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFFFFD700)
                            ),
                            modifier = Modifier.testTag("fast_unlock_switch")
                        )
                    }

                    // 5. Lock App Now Action
                    if (isAppLockEnabled && appLockPin.isNotEmpty()) {
                        Button(
                            onClick = {
                                viewModel.lockApp()
                                Toast.makeText(context, "App Locked!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A884)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lock_app_now_btn")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Lock App Now", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // PIN Setup Modal Dialog
            if (showPinSetupModal) {
                AlertDialog(
                    onDismissRequest = {
                        showPinSetupModal = false
                        pendingEnableBiometricAfterPin = false
                        setupPinInput = ""
                        setupPinConfirm = ""
                        setupPinError = ""
                    },
                    title = { Text("Create Your 4-Digit PIN", color = Color(0xFF075E54), fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Choose your own 4-digit passcode to lock and unlock D messenger.", fontSize = 13.sp, color = Color.DarkGray)

                            OutlinedTextField(
                                value = setupPinInput,
                                onValueChange = { if (it.length <= 4 && it.all { char -> char.isDigit() }) setupPinInput = it },
                                label = { Text("Enter 4-Digit PIN") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pin_setup_input")
                            )

                            OutlinedTextField(
                                value = setupPinConfirm,
                                onValueChange = { if (it.length <= 4 && it.all { char -> char.isDigit() }) setupPinConfirm = it },
                                label = { Text("Confirm 4-Digit PIN") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pin_setup_confirm_input")
                            )

                            if (setupPinError.isNotEmpty()) {
                                Text(setupPinError, color = Color.Red, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (setupPinInput.length != 4) {
                                    setupPinError = "PIN must be exactly 4 digits."
                                    return@Button
                                }
                                if (setupPinInput != setupPinConfirm) {
                                    setupPinError = "PIN codes do not match."
                                    return@Button
                                }
                                viewModel.setAppLockEnabled(true, setupPinInput)
                                if (pendingEnableBiometricAfterPin) {
                                    viewModel.setBiometricEnabled(true)
                                }
                                val bioAlsoEnabled = pendingEnableBiometricAfterPin
                                pendingEnableBiometricAfterPin = false
                                showPinSetupModal = false
                                setupPinInput = ""
                                setupPinConfirm = ""
                                setupPinError = ""
                                Toast.makeText(
                                    context,
                                    if (bioAlsoEnabled) "Custom PIN saved & Biometric Lock enabled!" else "Custom 4-Digit PIN saved & App Lock enabled!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF075E54)),
                            modifier = Modifier.testTag("pin_setup_save_button")
                        ) {
                            Text("Save PIN & Enable Lock")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            showPinSetupModal = false
                            pendingEnableBiometricAfterPin = false
                            setupPinInput = ""
                            setupPinConfirm = ""
                            setupPinError = ""
                        }) {
                            Text("Cancel")
                        }
                    }
                )
            }

            // Security & Password Card
            if (selectedCategory == SettingsCategory.PASSWORD) {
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
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Lock Icon",
                            tint = Color(0xFF008069)
                        )
                        Text(
                            text = "Security & Password",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = secondaryText.copy(alpha = 0.25f))

                    OutlinedTextField(
                        value = newPasswordInput,
                        onValueChange = { newPasswordInput = it },
                        label = { Text("New Password", color = secondaryText) },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            val image = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(imageVector = image, contentDescription = "Toggle password visibility", tint = secondaryText)
                            }
                        },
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
                            .testTag("settings_new_password_input")
                            .semantics { contentDescription = "New Password" }
                    )

                    OutlinedTextField(
                        value = confirmPasswordInput,
                        onValueChange = { confirmPasswordInput = it },
                        label = { Text("Confirm New Password", color = secondaryText) },
                        singleLine = true,
                        visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            val image = if (confirmPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                            IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                Icon(imageVector = image, contentDescription = "Toggle password visibility", tint = secondaryText)
                            }
                        },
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
                            .testTag("settings_confirm_password_input")
                            .semantics { contentDescription = "Confirm New Password" }
                    )

                    Button(
                        onClick = {
                            if (newPasswordInput.isEmpty()) {
                                Toast.makeText(context, "Please enter a new password.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            if (newPasswordInput != confirmPasswordInput) {
                                Toast.makeText(context, "Passwords do not match.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            viewModel.updatePassword(newPasswordInput) { success, msg ->
                                if (success) {
                                    newPasswordInput = ""
                                    confirmPasswordInput = ""
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF075E54)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_update_password_button")
                    ) {
                        Icon(Icons.Default.VpnKey, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Update Password")
                    }
                }
            }
        }

            // Chat Background Themes & Wallpapers Card
            if (selectedCategory == SettingsCategory.THEMES) {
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = "Chat Themes",
                                tint = Color(0xFF00A884)
                            )
                            Text(
                                text = "Chat Backgrounds & Themes",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryText
                            )
                        }

                        // Current active theme pill badge
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = primaryText.copy(alpha = 0.08f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, secondaryText.copy(alpha = 0.25f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(if (activeThemePreset.backgroundColor == Color.Transparent) Color.LightGray else activeThemePreset.backgroundColor)
                                        .border(0.5.dp, primaryText.copy(alpha = 0.4f), CircleShape)
                                )
                                Text(
                                    text = activeThemePreset.name,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryText
                                )
                            }
                        }
                    }

                    Text(
                        text = "Customize chat wallpapers and outgoing bubble colors across all conversations.",
                        fontSize = 12.sp,
                        color = secondaryText
                    )

                    Text(
                        text = "Bubble Accent Color (${activeBubbleAccent.name})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.example.data.models.ChatThemeManager.BUBBLE_ACCENTS.forEach { accent ->
                            val isSelected = accent.id == selectedBubbleAccentId
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        androidx.compose.ui.graphics.Brush.linearGradient(
                                            listOf(accent.startColor, accent.endColor)
                                        )
                                    )
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) primaryText else secondaryText.copy(alpha = 0.35f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        viewModel.setBubbleAccent(accent.id)
                                        Toast.makeText(context, "Bubble accent: ${accent.name}", Toast.LENGTH_SHORT).show()
                                    }
                                    .testTag("settings_bubble_accent_${accent.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = accent.name,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showThemeDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A884)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("choose_chat_theme_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Wallpaper,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Wallpapers",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.setSystemPickerActive(true)
                                customWallpaperPickerLauncher.launch(
                                    androidx.activity.result.PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = primaryText),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00A884).copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_pick_custom_wallpaper_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = null,
                                tint = Color(0xFF00A884),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (customWallpaperUri.isNotBlank() && selectedChatThemeId == "custom_wallpaper") "Change Photo" else "Custom Photo",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            // Chat Theme Selection Modal Overlay
            if (showThemeDialog) {
                AlertDialog(
                    onDismissRequest = { showThemeDialog = false },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Palette, contentDescription = null, tint = Color(0xFF00A884))
                            Text("Select Chat Background Theme", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        }
                    },
                    text = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 400.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Choose a wallpaper preset or custom photo. Synced across your devices.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                                    .height(68.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(bg)
                                                    .border(
                                                        width = if (isSelected) 2.5.dp else 1.dp,
                                                        color = if (isSelected) Color(0xFF25D366) else Color.Gray.copy(alpha = 0.3f),
                                                        shape = RoundedCornerShape(10.dp)
                                                    )
                                                    .clickable {
                                                        if (preset.id == "custom_wallpaper") {
                                                            showThemeDialog = false
                                                            viewModel.setSystemPickerActive(true)
                                                            customWallpaperPickerLauncher.launch(
                                                                androidx.activity.result.PickVisualMediaRequest(
                                                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                                                )
                                                            )
                                                        } else {
                                                            viewModel.setChatTheme(preset.id)
                                                            showThemeDialog = false
                                                            Toast.makeText(context, "Chat theme set to '${preset.name}'!", Toast.LENGTH_SHORT).show()
                                                        }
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
                                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                        maxLines = 2
                                                    )
                                                }
                                            }
                                        }
                                        repeat(3 - rowPresets.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showThemeDialog = false }) {
                            Text("Close", color = Color(0xFF00A884), fontWeight = FontWeight.Bold)
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.surface
                )
            }
                    }
                }
            }

            // Share App & Install Download URL Card
            val shareAppVer = appUpdateState.currentVersion
            val dStoreStoreUrl = "https://d-store.lovable.app"
            val shareApkDownloadUrl = "https://d-store.lovable.app/releases/v$shareAppVer.apk"

            if (selectedCategory == SettingsCategory.SHARING) {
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share App",
                            tint = Color(0xFF00A884)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Share App & Install Link",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryText
                            )
                            Text(
                                text = "Share D-Store link or download APK file directly (v$shareAppVer)",
                                fontSize = 12.sp,
                                color = secondaryText
                            )
                        }
                    }

                    HorizontalDivider(color = secondaryText.copy(alpha = 0.2f))

                    // Generated URL display box
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDark) Color.Black.copy(alpha = 0.35f) else Color(0xFF00A884).copy(alpha = 0.08f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00A884).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Official D-Store App Link:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF008069)
                                )
                                Text(
                                    text = "v$shareAppVer",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier
                                        .background(Color(0xFF008069), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = dStoreStoreUrl,
                                fontSize = 13.sp,
                                color = primaryText,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Direct APK: $shareApkDownloadUrl",
                                fontSize = 11.sp,
                                color = secondaryText,
                                fontWeight = FontWeight.Normal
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
                            // Share via Intent
                            Button(
                                onClick = {
                                    com.example.data.util.ApkSharingHelper.shareInstallLink(context, shareAppVer)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF008069)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("share_app_intent_btn")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share Link", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            // Copy Link
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    val clip = android.content.ClipData.newPlainText("App Store URL", dStoreStoreUrl)
                                    clipboard.setPrimaryClip(clip)
                                    Toast.makeText(context, "D-Store URL copied to clipboard!\n$dStoreStoreUrl", Toast.LENGTH_LONG).show()
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = primaryText),
                                border = androidx.compose.foundation.BorderStroke(1.dp, secondaryText.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("copy_install_url_btn")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy Link", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Save APK to Downloads Button
                        Button(
                            onClick = {
                                com.example.data.util.ApkSharingHelper.saveApkToDownloads(context, shareAppVer)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A884)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("save_apk_to_downloads_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save APK File to Device Downloads", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }

                        // Direct APK File Share Button
                        OutlinedButton(
                            onClick = {
                                com.example.data.util.ApkSharingHelper.shareInstalledApkFile(context, shareAppVer)
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = primaryText),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00A884)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("share_apk_file_btn")
                        ) {
                            Icon(Icons.Default.Android, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share APK File Directly", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Danger/Sign out Zone
            if (selectedCategory == SettingsCategory.PROFILE) {
                Button(
                    onClick = {
                        showSignOutConfirmModal = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC0392B)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_sign_out_button")
                ) {
                    Icon(Icons.Default.ExitToApp, contentDescription = "Logout")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out Current Session")
                }
            }
        }
    }

    if (showSignOutConfirmModal) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirmModal = false },
            title = { Text("Sign Out Current Session?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to sign out? Your chats and data will remain safe on your device.", color = Color.White.copy(alpha = 0.8f)) },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirmModal = false
                        viewModel.logout()
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC0392B))
                ) {
                    Text("Sign Out", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirmModal = false }) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.8f))
                }
            },
            containerColor = Color(0xFF1F2C34),
            shape = RoundedCornerShape(20.dp)
        )
    }
}
}

@Composable
fun SettingsSectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = Color(0xFF008069),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 8.dp, bottom = 4.dp)
    )
}

@Composable
fun SettingsMenuItemRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBgColor: Color,
    badgeText: String? = null,
    badgeColor: Color = Color(0xFF00A884),
    titleColor: Color? = null,
    onClick: () -> Unit
) {
    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
    val primaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextPrimaryDark else com.example.ui.theme.LiquidGlassColors.TextPrimaryLight
    val secondaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextSecondaryDark else com.example.ui.theme.LiquidGlassColors.TextSecondaryLight
    val glassTint = if (isDark) com.example.ui.theme.LiquidGlassColors.GlassFrostDark else com.example.ui.theme.LiquidGlassColors.GlassFrostLight
    val resolvedTitleColor = titleColor ?: primaryText

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(18.dp),
                alpha = if (isDark) 0.72f else 0.78f,
                borderAlpha = if (isDark) 0.35f else 0.48f,
                tint = glassTint,
                specularHighlight = true
            )
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconBgColor.copy(alpha = 0.16f))
                    .border(1.dp, iconBgColor.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconBgColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = resolvedTitleColor
                )
                if (subtitle.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
            if (badgeText != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = badgeColor.copy(alpha = 0.16f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = secondaryText.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun CategoryHeaderBadge(
    categoryTitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badgeColor: Color = Color(0xFF00A884)
) {
    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
    val primaryText = if (isDark) com.example.ui.theme.LiquidGlassColors.TextPrimaryDark else com.example.ui.theme.LiquidGlassColors.TextPrimaryLight
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = badgeColor.copy(alpha = 0.16f),
            border = androidx.compose.foundation.BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = categoryTitle.uppercase(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryText
                )
            }
        }
    }
}
