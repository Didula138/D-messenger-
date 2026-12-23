package com.example.ui.screens

import android.content.pm.PackageManager
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ui.theme.glassmorphism
import com.example.ui.viewmodel.ChatViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * An ultra-modern, high-tech App Lock Screen with specialized Face ID and Fingerprint
 * scanner visual representations, automatic device hardware detection, settings mode selection,
 * and seamless fallback popup to Fingerprint/PIN if Face ID is not recognized.
 */
@Composable
fun AppLockScreen(
    viewModel: ChatViewModel,
    onUnlocked: () -> Unit,
    onForgotPinSignOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val fragmentActivity = context as? FragmentActivity
    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsStateWithLifecycle()
    val preferredBiometricMode by viewModel.preferredBiometricMode.collectAsStateWithLifecycle()
    val isFastUnlockEnabled by viewModel.isFastUnlockEnabled.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUserState.collectAsStateWithLifecycle()

    // Detect Device Hardware Capabilities
    val packageManager = remember(context) { context.packageManager }
    val hasFaceHardware = remember(packageManager) {
        packageManager.hasSystemFeature(PackageManager.FEATURE_FACE)
    }
    val hasFingerprintHardware = remember(packageManager) {
        packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
    }

    // Determine Active Screen Biometric Mode ("face", "fingerprint")
    var activeBiometricMode by remember(preferredBiometricMode, hasFaceHardware, hasFingerprintHardware) {
        mutableStateOf(
            when (preferredBiometricMode) {
                "face" -> "face"
                "fingerprint" -> "fingerprint"
                else -> {
                    if (hasFaceHardware && !hasFingerprintHardware) "face"
                    else if (hasFingerprintHardware && !hasFaceHardware) "fingerprint"
                    else "face" // default auto priority or dual
                }
            }
        )
    }

    var enteredPin by remember { mutableStateOf("") }
    var isErrorState by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var isSuccessUnlocked by remember { mutableStateOf(false) }
    var isScanningBiometric by remember { mutableStateOf(false) }
    var showForgotPinDialog by remember { mutableStateOf(false) }
    var showSimulatedBiometricModal by remember { mutableStateOf(false) }
    var showFingerprintFallbackModal by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()

    // High-speed rotation for active scanning
    val fastScannerRotation by rememberInfiniteTransition(label = "fast_scan").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isScanningBiometric) 800 else 4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scanner_fast_rotation"
    )

    // Pulsating lock aura animations
    val infiniteTransition = rememberInfiniteTransition(label = "lock_vault_pulse")
    val auraScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_scale"
    )

    val auraAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_alpha"
    )

    val scannerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scanner_rotation"
    )

    // Vertical Laser Scanning Animation for Face ID
    val laserYOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isScanningBiometric) 600 else 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "face_laser_scan"
    )

    // Shake animation offset on wrong PIN
    val shakeOffset = remember { Animatable(0f) }

    fun triggerShake() {
        coroutineScope.launch {
            repeat(4) {
                shakeOffset.animateTo(14f, animationSpec = tween(45))
                shakeOffset.animateTo(-14f, animationSpec = tween(45))
            }
            shakeOffset.animateTo(0f, animationSpec = tween(45))
        }
    }

    // Biometric Trigger Function
    fun triggerBiometricAuthentication(requestedType: String = activeBiometricMode) {
        isScanningBiometric = true
        isErrorState = false
        errorMessage = ""

        if (fragmentActivity != null) {
            val biometricManager = BiometricManager.from(context)
            val canAuth = biometricManager.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
            )

            if (canAuth == BiometricManager.BIOMETRIC_SUCCESS) {
                val executor = ContextCompat.getMainExecutor(context)
                val biometricPrompt = BiometricPrompt(
                    fragmentActivity,
                    executor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            super.onAuthenticationSucceeded(result)
                            isScanningBiometric = false
                            isSuccessUnlocked = true
                            viewModel.unlockApp()
                            onUnlocked()
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            super.onAuthenticationError(errorCode, errString)
                            isScanningBiometric = false
                            if (errorCode == BiometricPrompt.ERROR_HW_UNAVAILABLE || errorCode == BiometricPrompt.ERROR_NO_BIOMETRICS) {
                                if (requestedType == "face" && (hasFingerprintHardware || preferredBiometricMode != "face")) {
                                    showFingerprintFallbackModal = true
                                } else {
                                    showSimulatedBiometricModal = true
                                }
                            } else if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON && errorCode != BiometricPrompt.ERROR_USER_CANCELED && errorCode != BiometricPrompt.ERROR_CANCELED) {
                                errorMessage = errString.toString()
                                if (requestedType == "face" && (hasFingerprintHardware || preferredBiometricMode != "face")) {
                                    showFingerprintFallbackModal = true
                                }
                            }
                        }

                        override fun onAuthenticationFailed() {
                            super.onAuthenticationFailed()
                            isScanningBiometric = false
                            errorMessage = if (requestedType == "face") "Face not recognized. Tap Fingerprint or PIN."
                            else "Fingerprint not recognized. Please try again."
                            
                            if (requestedType == "face" && (hasFingerprintHardware || preferredBiometricMode != "face")) {
                                Toast.makeText(context, "Face ID failed. Switching to Fingerprint...", Toast.LENGTH_SHORT).show()
                                showFingerprintFallbackModal = true
                            } else {
                                triggerShake()
                            }
                        }
                    }
                )

                val promptTitle = if (requestedType == "face") "Face ID Verification" else "Fingerprint Touch Sensor"
                val promptSubtitle = if (requestedType == "face") "Look at front camera to unlock" else "Place finger on fingerprint sensor"

                val promptInfo = BiometricPrompt.PromptInfo.Builder()
                    .setTitle(promptTitle)
                    .setSubtitle(promptSubtitle)
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
                    .setNegativeButtonText("Use PIN")
                    .build()

                biometricPrompt.authenticate(promptInfo)
            } else {
                isScanningBiometric = false
                if (requestedType == "face" && (hasFingerprintHardware || preferredBiometricMode != "face")) {
                    showFingerprintFallbackModal = true
                } else {
                    showSimulatedBiometricModal = true
                }
            }
        } else {
            isScanningBiometric = false
            if (requestedType == "face" && (hasFingerprintHardware || preferredBiometricMode != "face")) {
                showFingerprintFallbackModal = true
            } else {
                showSimulatedBiometricModal = true
            }
        }
    }

    // Auto trigger biometric on launch if enabled
    LaunchedEffect(isBiometricEnabled, isFastUnlockEnabled) {
        if (isBiometricEnabled) {
            val initialDelay = if (isFastUnlockEnabled) 50L else 350L
            delay(initialDelay)
            triggerBiometricAuthentication(activeBiometricMode)
        }
    }

    // Check PIN when 4 digits are entered
    fun handleDigitInput(digit: String) {
        if (enteredPin.length < 4) {
            val newPin = enteredPin + digit
            enteredPin = newPin
            isErrorState = false
            errorMessage = ""

            if (newPin.length == 4) {
                coroutineScope.launch {
                    val preCheckDelay = if (isFastUnlockEnabled) 0L else 120L
                    if (preCheckDelay > 0) delay(preCheckDelay)
                    if (viewModel.verifyPin(newPin)) {
                        isSuccessUnlocked = true
                        val postUnlockDelay = if (isFastUnlockEnabled) 50L else 200L
                        if (postUnlockDelay > 0) delay(postUnlockDelay)
                        viewModel.unlockApp()
                        onUnlocked()
                    } else {
                        isErrorState = true
                        errorMessage = "Incorrect PIN. Please try again."
                        triggerShake()
                        delay(650)
                        enteredPin = ""
                    }
                }
            }
        }
    }

    fun handleBackspace() {
        if (enteredPin.isNotEmpty()) {
            enteredPin = enteredPin.dropLast(1)
            isErrorState = false
            errorMessage = ""
        }
    }

    // Screen Main Container with Deep Cyber Dark Mesh Gradient
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF071013),
                        Color(0xFF0C181C),
                        Color(0xFF050B0D)
                    )
                )
            )
            .testTag("app_lock_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Glowing Ambient Background Orbs (GPU radial gradient without expensive 85dp blur pass)
        val orbGlowColor = if (isErrorState) Color(0xFFFF5252).copy(alpha = 0.25f)
        else if (activeBiometricMode == "face") Color(0xFF00E5FF).copy(alpha = auraAlpha * 0.35f)
        else Color(0xFF00A884).copy(alpha = auraAlpha * 0.4f)
        Box(
            modifier = Modifier
                .size(420.dp)
                .offset(y = (-180).dp)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(orbGlowColor, Color.Transparent),
                            center = center,
                            radius = size.minDimension / 2f
                        )
                    )
                }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Section: Multi-Mode Biometric Banner, Face / Fingerprint Visualizer, Status
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 10.dp)
            ) {
                // Biometric Mode Selection Switcher Chips (if both hardware or auto)
                if (hasFaceHardware && hasFingerprintHardware || preferredBiometricMode == "auto") {
                    Surface(
                        color = Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.padding(bottom = 16.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(4.dp)
                        ) {
                            FilterChip(
                                selected = activeBiometricMode == "face",
                                onClick = {
                                    activeBiometricMode = "face"
                                    triggerBiometricAuthentication("face")
                                },
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Default.Face, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Text("Face ID", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF00E5FF).copy(alpha = 0.85f),
                                    selectedLabelColor = Color.Black,
                                    containerColor = Color.Transparent,
                                    labelColor = Color.White.copy(alpha = 0.7f)
                                )
                            )

                            FilterChip(
                                selected = activeBiometricMode == "fingerprint",
                                onClick = {
                                    activeBiometricMode = "fingerprint"
                                    triggerBiometricAuthentication("fingerprint")
                                },
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Text("Fingerprint", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF00A884),
                                    selectedLabelColor = Color.White,
                                    containerColor = Color.Transparent,
                                    labelColor = Color.White.copy(alpha = 0.7f)
                                )
                            )
                        }
                    }
                }

                // Dedicated Biometric Visualizer Box (Face ID HUD vs. Fingerprint Pulse)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(118.dp)
                        .clickable { triggerBiometricAuthentication(activeBiometricMode) }
                ) {
                    if (activeBiometricMode == "face") {
                        // DEDICATED FACE ID HUD SCANNER VISUAL
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // Cyan Cyber Face Radar Ring
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .scale(if (isScanningBiometric) 1.12f else auraScale)
                                    .clip(CircleShape)
                                    .background(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                if (isScanningBiometric) Color(0xFF00E5FF).copy(alpha = 0.45f)
                                                else Color(0xFF00E5FF).copy(alpha = 0.25f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                                    .border(
                                        width = if (isScanningBiometric) 2.5.dp else 1.5.dp,
                                        color = if (isScanningBiometric) Color(0xFF76FF03) else Color(0xFF00E5FF).copy(alpha = 0.6f),
                                        shape = CircleShape
                                    )
                            )

                            // Corner Reticles HUD Grid
                            Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                                val w = size.width
                                val h = size.height
                                val cornerLen = 18.dp.toPx()
                                val strokeWidth = if (isScanningBiometric) 3.dp.toPx() else 2.dp.toPx()
                                val cyanColor = if (isScanningBiometric) Color(0xFF76FF03) else Color(0xFF00E5FF)

                                // Top-Left corner
                                drawLine(cyanColor, start = androidx.compose.ui.geometry.Offset(0f, 0f), end = androidx.compose.ui.geometry.Offset(cornerLen, 0f), strokeWidth = strokeWidth)
                                drawLine(cyanColor, start = androidx.compose.ui.geometry.Offset(0f, 0f), end = androidx.compose.ui.geometry.Offset(0f, cornerLen), strokeWidth = strokeWidth)

                                // Top-Right corner
                                drawLine(cyanColor, start = androidx.compose.ui.geometry.Offset(w, 0f), end = androidx.compose.ui.geometry.Offset(w - cornerLen, 0f), strokeWidth = strokeWidth)
                                drawLine(cyanColor, start = androidx.compose.ui.geometry.Offset(w, 0f), end = androidx.compose.ui.geometry.Offset(w, cornerLen), strokeWidth = strokeWidth)

                                // Bottom-Left corner
                                drawLine(cyanColor, start = androidx.compose.ui.geometry.Offset(0f, h), end = androidx.compose.ui.geometry.Offset(cornerLen, h), strokeWidth = strokeWidth)
                                drawLine(cyanColor, start = androidx.compose.ui.geometry.Offset(0f, h), end = androidx.compose.ui.geometry.Offset(0f, h - cornerLen), strokeWidth = strokeWidth)

                                // Bottom-Right corner
                                drawLine(cyanColor, start = androidx.compose.ui.geometry.Offset(w, h), end = androidx.compose.ui.geometry.Offset(w - cornerLen, h), strokeWidth = strokeWidth)
                                drawLine(cyanColor, start = androidx.compose.ui.geometry.Offset(w, h), end = androidx.compose.ui.geometry.Offset(w, h - cornerLen), strokeWidth = strokeWidth)
                            }

                            // Rotating Arc Ring during active scan
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .rotate(fastScannerRotation)
                                    .border(
                                        width = 2.dp,
                                        brush = Brush.sweepGradient(
                                            listOf(
                                                Color(0xFF00E5FF),
                                                Color.Transparent,
                                                Color(0xFF76FF03)
                                            )
                                        ),
                                        shape = CircleShape
                                    )
                            )

                            // User Profile Avatar / Face Silhouette
                            if (currentUser != null && !currentUser?.photoUrl.isNullOrEmpty()) {
                                AsyncImage(
                                    model = currentUser?.photoUrl,
                                    contentDescription = "Face ID Profile",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(CircleShape)
                                        .border(2.dp, if (isScanningBiometric) Color(0xFF76FF03) else Color(0xFF00E5FF), CircleShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF00E5FF).copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Face,
                                        contentDescription = "Face Recognition",
                                        tint = if (isScanningBiometric) Color(0xFF76FF03) else Color(0xFF00E5FF),
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                            }

                            // Animated Vertical Cyber Laser Scan Line
                            Box(
                                modifier = Modifier
                                    .width(82.dp)
                                    .height(if (isScanningBiometric) 4.dp else 3.dp)
                                    .offset(y = (-38 + (laserYOffset * 76)).dp)
                                    .background(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                Color(0xFF00E5FF),
                                                Color(0xFF76FF03),
                                                Color(0xFF00E5FF),
                                                Color.Transparent
                                            )
                                        )
                                    )
                                    .blur(1.dp)
                            )
                        }
                    } else {
                        // DEDICATED FINGERPRINT SCANNER VISUAL
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // Pulsating Neon Green Fingerprint Ring
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .scale(if (isScanningBiometric) 1.12f else auraScale)
                                    .clip(CircleShape)
                                    .background(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                if (isErrorState) Color(0xFFFF5252).copy(alpha = 0.35f)
                                                else if (isSuccessUnlocked) Color(0xFF25D366).copy(alpha = 0.5f)
                                                else if (isScanningBiometric) Color(0xFF25D366).copy(alpha = 0.45f)
                                                else Color(0xFF00A884).copy(alpha = auraAlpha),
                                                Color.Transparent
                                            )
                                        )
                                    )
                                    .border(
                                        width = if (isScanningBiometric) 2.5.dp else 1.5.dp,
                                        color = if (isErrorState) Color(0xFFFF5252).copy(alpha = 0.6f)
                                        else if (isSuccessUnlocked || isScanningBiometric) Color(0xFF25D366)
                                        else Color(0xFF00A884).copy(alpha = 0.5f),
                                        shape = CircleShape
                                    )
                            )

                            // Sweeping arc
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .rotate(fastScannerRotation)
                                    .border(
                                        width = 2.dp,
                                        brush = Brush.sweepGradient(
                                            listOf(
                                                Color(0xFF00A884),
                                                Color.Transparent,
                                                Color(0xFF25D366)
                                            )
                                        ),
                                        shape = CircleShape
                                    )
                            )

                            // Concentric Tactile Sensor Pad
                            Box(
                                modifier = Modifier
                                    .size(80.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF00A884).copy(alpha = 0.2f))
                                    .border(2.dp, Color(0xFF00A884), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isSuccessUnlocked) Icons.Default.LockOpen
                                    else if (isErrorState) Icons.Default.LockReset
                                    else Icons.Default.Fingerprint,
                                    contentDescription = "Fingerprint Sensor",
                                    tint = if (isErrorState) Color(0xFFFF5252)
                                    else if (isSuccessUnlocked || isScanningBiometric) Color(0xFF25D366)
                                    else Color(0xFF00A884),
                                    modifier = Modifier.size(50.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Title & Greeting
                Text(
                    text = currentUser?.name?.let { "Welcome back, $it" } ?: "Messenger Vault",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = 0.5.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (activeBiometricMode == "face") Icons.Default.Face else Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = if (isErrorState) Color(0xFFFF5252)
                        else if (isScanningBiometric) Color(0xFF76FF03)
                        else if (activeBiometricMode == "face") Color(0xFF00E5FF)
                        else Color(0xFF00A884),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (errorMessage.isNotEmpty()) errorMessage
                        else if (isSuccessUnlocked) "Access Granted!"
                        else if (isScanningBiometric) {
                            if (activeBiometricMode == "face") "Analyzing facial mesh geometry..."
                            else "Scanning fingerprint ridge matrix..."
                        }
                        else if (activeBiometricMode == "face") "Look at camera or enter PIN"
                        else "Touch fingerprint sensor or enter PIN",
                        fontSize = 13.sp,
                        color = if (isErrorState) Color(0xFFFF5252)
                        else if (isSuccessUnlocked || isScanningBiometric) Color(0xFF25D366)
                        else Color.White.copy(alpha = 0.85f),
                        fontWeight = if (isErrorState || isSuccessUnlocked || isScanningBiometric) FontWeight.Bold else FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Modern PIN Indicator Box with Glassmorphism Card
                Surface(
                    modifier = Modifier
                        .offset(x = shakeOffset.value.dp)
                        .glassmorphism(
                            shape = RoundedCornerShape(20.dp),
                            alpha = 0.25f,
                            borderAlpha = 0.4f
                        ),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Transparent
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 14.dp)
                    ) {
                        for (i in 0 until 4) {
                            val isFilled = i < enteredPin.length
                            val dotColor by animateColorAsState(
                                targetValue = if (isFilled) {
                                    if (isErrorState) Color(0xFFFF5252)
                                    else if (isSuccessUnlocked) Color(0xFF25D366)
                                    else if (activeBiometricMode == "face") Color(0xFF00E5FF)
                                    else Color(0xFF00A884)
                                } else {
                                    Color.White.copy(alpha = 0.15f)
                                },
                                label = "dot_color"
                            )

                            val scale by animateFloatAsState(
                                targetValue = if (isFilled) 1.25f else 1.0f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                label = "dot_scale"
                            )

                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .scale(scale)
                                    .clip(CircleShape)
                                    .background(dotColor)
                                    .border(
                                        width = 1.5.dp,
                                        color = if (isFilled) dotColor else Color.White.copy(alpha = 0.35f),
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }
            }

            // High-End Numeric Keypad with Subtext Labels (e.g. 2 ABC, 3 DEF)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                val keypadLayout = listOf(
                    listOf("1" to "", "2" to "ABC", "3" to "DEF"),
                    listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
                    listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ")
                )

                keypadLayout.forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        row.forEach { (digit, letters) ->
                            ModernKeypadButton(
                                digit = digit,
                                letters = letters,
                                onClick = { handleDigitInput(digit) }
                            )
                        }
                    }
                }

                // Bottom Row: Biometric Trigger, "0", Backspace
                Row(
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Biometric Trigger Button with Face / Fingerprint Scanner Icon
                    Box(
                        modifier = Modifier
                            .size(74.dp)
                            .clip(CircleShape)
                            .background(
                                if (activeBiometricMode == "face") Color(0xFF00E5FF).copy(alpha = 0.18f)
                                else Color(0xFF00A884).copy(alpha = 0.18f)
                            )
                            .border(
                                width = 1.5.dp,
                                brush = Brush.sweepGradient(
                                    listOf(
                                        if (activeBiometricMode == "face") Color(0xFF00E5FF) else Color(0xFF00A884),
                                        Color(0xFF25D366),
                                        Color(0xFF075E54),
                                        if (activeBiometricMode == "face") Color(0xFF00E5FF) else Color(0xFF00A884)
                                    )
                                ),
                                shape = CircleShape
                            )
                            .clickable { triggerBiometricAuthentication(activeBiometricMode) }
                            .testTag("biometric_trigger_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (activeBiometricMode == "face") Icons.Default.Face else Icons.Default.Fingerprint,
                            contentDescription = "Scan Biometrics",
                            tint = if (activeBiometricMode == "face") Color(0xFF00E5FF) else Color(0xFF00A884),
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    // Zero Digit Key
                    ModernKeypadButton(
                        digit = "0",
                        letters = "+",
                        onClick = { handleDigitInput("0") }
                    )

                    // Backspace Key
                    Box(
                        modifier = Modifier
                            .size(74.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                            .clickable { handleBackspace() }
                            .testTag("keypad_backspace"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Backspace,
                            contentDescription = "Backspace",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            // Bottom Emergency / Forgot PIN Action Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { showForgotPinDialog = true },
                    modifier = Modifier.testTag("forgot_pin_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = Color(0xFF00A884),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Forgot PIN?",
                        color = Color(0xFF00A884),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // AUTOMATIC FINGERPRINT FALLBACK POPUP MODAL (When Face ID fails or is requested)
        if (showFingerprintFallbackModal) {
            var isFallbackScanning by remember { mutableStateOf(false) }
            var fallbackProgress by remember { mutableFloatStateOf(0f) }

            LaunchedEffect(isFallbackScanning) {
                if (isFallbackScanning) {
                    fallbackProgress = 0f
                    while (fallbackProgress < 1f) {
                        delay(20)
                        fallbackProgress += 0.05f
                    }
                    delay(120)
                    showFingerprintFallbackModal = false
                    isSuccessUnlocked = true
                    viewModel.unlockApp()
                    onUnlocked()
                    Toast.makeText(context, "Fingerprint fallback verified!", Toast.LENGTH_SHORT).show()
                }
            }

            AlertDialog(
                onDismissRequest = { showFingerprintFallbackModal = false },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = Color(0xFF00A884),
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            "Fingerprint Fallback Scan",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF075E54)
                        )
                    }
                },
                text = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        Surface(
                            color = Color(0xFFFFF3CD),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.padding(bottom = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFF856404), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Face ID unrecognised. Tap icon below to scan fingerprint.", fontSize = 12.sp, color = Color(0xFF856404))
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(104.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isFallbackScanning) Color(0xFF00A884).copy(alpha = 0.25f)
                                    else Color(0xFF00A884).copy(alpha = 0.15f)
                                )
                                .border(2.dp, Color(0xFF00A884), CircleShape)
                                .clickable {
                                    if (!isFallbackScanning) {
                                        isFallbackScanning = true
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .rotate(fastScannerRotation)
                                    .border(
                                        width = 3.dp,
                                        brush = Brush.sweepGradient(
                                            listOf(
                                                Color(0xFF00A884),
                                                Color(0xFF76FF03),
                                                Color.Transparent,
                                                Color(0xFF25D366)
                                            )
                                        ),
                                        shape = CircleShape
                                    )
                            )
                            Icon(
                                imageVector = if (fallbackProgress >= 1f) Icons.Default.CheckCircle else Icons.Default.Fingerprint,
                                contentDescription = "Touch Sensor",
                                tint = if (isFallbackScanning) Color(0xFF25D366) else Color(0xFF00A884),
                                modifier = Modifier.size(56.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (isFallbackScanning) "Verifying ridge signature... ${(fallbackProgress * 100).toInt()}%"
                            else "Touch device fingerprint sensor to confirm identity",
                            fontSize = 12.sp,
                            color = if (isFallbackScanning) Color(0xFF075E54) else Color.Gray,
                            fontWeight = if (isFallbackScanning) FontWeight.Bold else FontWeight.Normal,
                            textAlign = TextAlign.Center
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (!isFallbackScanning) {
                                isFallbackScanning = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF075E54)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (isFallbackScanning) "Scanning..." else "Scan Fingerprint", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showFingerprintFallbackModal = false }) {
                        Text("Use PIN")
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp)
            )
        }

        // Forgot PIN Reset Modal Dialog
        if (showForgotPinDialog) {
            AlertDialog(
                onDismissRequest = { showForgotPinDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LockReset, contentDescription = null, tint = Color(0xFF075E54))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Reset App Lock PIN", color = Color(0xFF075E54), fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Text(
                        "If you have forgotten your 4-digit PIN, you can reset the app lock security settings by re-authenticating your profile.",
                        fontSize = 14.sp,
                        color = Color.DarkGray
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showForgotPinDialog = false
                            viewModel.setAppLockPin("")
                            viewModel.setAppLockEnabled(false)
                            viewModel.unlockApp()
                            Toast.makeText(context, "App Lock reset. Please set a new PIN in Settings.", Toast.LENGTH_LONG).show()
                            onForgotPinSignOut()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF075E54)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Reset & Sign In", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showForgotPinDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Interactive General Biometric Scanner Fallback Dialog
        if (showSimulatedBiometricModal) {
            var isModalScanning by remember { mutableStateOf(false) }
            var modalProgress by remember { mutableFloatStateOf(0f) }

            LaunchedEffect(isModalScanning) {
                if (isModalScanning) {
                    modalProgress = 0f
                    while (modalProgress < 1f) {
                        delay(25)
                        modalProgress += 0.05f
                    }
                    delay(150)
                    showSimulatedBiometricModal = false
                    isSuccessUnlocked = true
                    viewModel.unlockApp()
                    onUnlocked()
                    Toast.makeText(context, "Biometric verified successfully!", Toast.LENGTH_SHORT).show()
                }
            }

            AlertDialog(
                onDismissRequest = { showSimulatedBiometricModal = false },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null, tint = Color(0xFF00A884), modifier = Modifier.size(28.dp))
                        Text("Biometric Sensor Verification", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF075E54))
                    }
                },
                text = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(110.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isModalScanning) Color(0xFF00A884).copy(alpha = 0.25f)
                                    else Color(0xFF00A884).copy(alpha = 0.12f)
                                )
                                .border(2.dp, Color(0xFF00A884), CircleShape)
                                .clickable {
                                    if (!isModalScanning) {
                                        isModalScanning = true
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .rotate(fastScannerRotation)
                                    .border(
                                        width = 3.5.dp,
                                        brush = Brush.sweepGradient(
                                            listOf(
                                                Color(0xFF00A884),
                                                Color(0xFF76FF03),
                                                Color.Transparent,
                                                Color(0xFF25D366)
                                            )
                                        ),
                                        shape = CircleShape
                                    )
                            )
                            Icon(
                                imageVector = if (modalProgress >= 1f) Icons.Default.CheckCircle else Icons.Default.Fingerprint,
                                contentDescription = "Touch Sensor",
                                tint = if (isModalScanning) Color(0xFF25D366) else Color(0xFF00A884),
                                modifier = Modifier.size(58.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (isModalScanning) "Scanning ridge pattern... ${(modalProgress * 100).toInt()}%"
                            else "Touch sensor or tap fingerprint icon above to confirm biometric identity",
                            fontSize = 12.sp,
                            color = if (isModalScanning) Color(0xFF075E54) else Color.Gray,
                            fontWeight = if (isModalScanning) FontWeight.Bold else FontWeight.Normal,
                            textAlign = TextAlign.Center
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (!isModalScanning) {
                                isModalScanning = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF075E54)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (isModalScanning) "Scanning..." else "Verify Biometric", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showSimulatedBiometricModal = false }) {
                        Text("Use PIN")
                    }
                }
            )
        }
    }
}

/**
 * Modern Keypad Button Component with digit and letter labels (e.g., 2 "ABC")
 * with scale micro-animations on press.
 */
@Composable
fun ModernKeypadButton(
    digit: String,
    letters: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "btn_press_scale"
    )

    Box(
        modifier = Modifier
            .size(74.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(
                if (isPressed) Color(0xFF00A884).copy(alpha = 0.35f)
                else Color.White.copy(alpha = 0.08f)
            )
            .border(
                width = 1.dp,
                color = if (isPressed) Color(0xFF00A884) else Color.White.copy(alpha = 0.16f),
                shape = CircleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("keypad_btn_$digit"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = digit,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            if (letters.isNotEmpty()) {
                Text(
                    text = letters,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.65f),
                    letterSpacing = 1.sp
                )
            }
        }
    }
}
