package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.rememberAsyncImagePainter
import com.example.data.models.CallSignal
import com.example.data.util.CallAudioEngine
import com.example.ui.theme.glassmorphism
import kotlinx.coroutines.delay

@Composable
fun LocalCameraPreview(
    modifier: Modifier = Modifier,
    isCameraOn: Boolean = true,
    isFrontCamera: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasCameraPermission = permissions[Manifest.permission.CAMERA] == true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.CAMERA,
                    Manifest.permission.RECORD_AUDIO
                )
            )
        }
    }

    if (!isCameraOn || !hasCameraPermission) {
        Box(
            modifier = modifier.background(Color(0xFF1E272C)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = if (!hasCameraPermission) Icons.Default.CameraAlt else Icons.Default.VideocamOff,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (!hasCameraPermission) "Camera Permission Required" else "Camera Off",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp
                )
            }
        }
        return
    }

    val cameraProviderFuture = remember(context) { ProcessCameraProvider.getInstance(context) }

    AndroidView(
        factory = { ctx ->
            PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
        },
        modifier = modifier,
        update = { previewView ->
            cameraProviderFuture.addListener({
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val cameraSelector = if (isFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview
                    )
                } catch (e: Exception) {
                    Log.e("LocalCameraPreview", "Camera preview binding failed", e)
                }
            }, ContextCompat.getMainExecutor(context))
        }
    )
}

@Composable
fun AudioWaveformVisualizer(
    modifier: Modifier = Modifier,
    isSpeaking: Boolean,
    voiceLevel: Float,
    barCount: Int = 5,
    activeColor: Color = Color(0xFF25D366)
) {
    val infiniteTransition = rememberInfiniteTransition(label = "audio_wave")
    val waveAnim by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(380, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wave_anim"
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until barCount) {
            val factor = if (isSpeaking) {
                val offset = ((i % 3) * 0.2f)
                ((voiceLevel * 0.7f + waveAnim * 0.4f + offset).coerceIn(0.2f, 1f))
            } else {
                0.15f
            }
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((20.dp * factor).coerceAtLeast(4.dp))
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isSpeaking) activeColor else Color.White.copy(alpha = 0.3f))
            )
        }
    }
}

@Composable
fun CallActiveScreen(
    callSignal: CallSignal,
    currentUserId: String = "",
    callWaitingSignal: CallSignal? = null,
    onHangUp: () -> Unit,
    onAnswerCallWaiting: () -> Unit = {},
    onDeclineCallWaiting: () -> Unit = {},
    onSimulateCallWaiting: () -> Unit = {}
) {
    val isCaller = currentUserId.isNotEmpty() && currentUserId == callSignal.callerId
    val resolvedContactName = if (isCaller) {
        callSignal.receiverName.ifEmpty { "User" }
    } else {
        callSignal.callerName.ifEmpty { "User" }
    }
    val resolvedPhotoUrl = if (isCaller) {
        callSignal.receiverPhotoUrl.ifEmpty { "https://api.dicebear.com/7.x/adventurer/png?seed=$resolvedContactName" }
    } else {
        callSignal.callerPhotoUrl.ifEmpty { "https://api.dicebear.com/7.x/adventurer/png?seed=$resolvedContactName" }
    }
    val remoteUid = if (isCaller) callSignal.receiverId else callSignal.callerId
    val myUid = currentUserId.ifEmpty { if (isCaller) callSignal.callerId else callSignal.receiverId }

    CallActiveScreen(
        callId = callSignal.callId,
        myUserId = myUid,
        remoteUserId = remoteUid,
        contactName = resolvedContactName,
        contactPhotoUrl = resolvedPhotoUrl,
        isVideo = callSignal.isVideo,
        externalStatus = callSignal.status,
        callWaitingSignal = callWaitingSignal,
        onHangUp = onHangUp,
        onAnswerCallWaiting = onAnswerCallWaiting,
        onDeclineCallWaiting = onDeclineCallWaiting,
        onSimulateCallWaiting = onSimulateCallWaiting
    )
}

@Composable
fun CallActiveScreen(
    callId: String = "",
    myUserId: String = "",
    remoteUserId: String = "",
    contactName: String,
    contactPhotoUrl: String,
    isVideo: Boolean,
    externalStatus: String = "ringing",
    callWaitingSignal: CallSignal? = null,
    onHangUp: () -> Unit,
    onAnswerCallWaiting: () -> Unit = {},
    onDeclineCallWaiting: () -> Unit = {},
    onSimulateCallWaiting: () -> Unit = {}
) {
    val context = LocalContext.current
    var secondsElapsed by remember { mutableIntStateOf(0) }
    var isCameraOn by remember { mutableStateOf(true) }
    var isFrontCamera by remember { mutableStateOf(true) }
    var isSwappedView by remember { mutableStateOf(false) }

    // Initialize CallAudioEngine for live audio streaming & voice assistance
    val audioEngine = remember(callId) {
        CallAudioEngine(
            context = context,
            callId = callId,
            myUserId = myUserId,
            remoteUserId = remoteUserId,
            remoteUserName = contactName,
            isVideo = isVideo
        )
    }

    DisposableEffect(audioEngine) {
        onDispose {
            audioEngine.release()
        }
    }

    // Collect audio states from engine
    val localVoiceLevel by audioEngine.localVoiceLevel.collectAsState()
    val remoteVoiceLevel by audioEngine.remoteVoiceLevel.collectAsState()
    val isRemoteSpeaking by audioEngine.isRemoteSpeaking.collectAsState()
    val isLocalSpeaking by audioEngine.isLocalSpeaking.collectAsState()
    val isAudioMuted by audioEngine.isMuted.collectAsState()
    val isAudioSpeakerOn by audioEngine.isSpeakerOn.collectAsState()
    val remoteSpeechText by audioEngine.remoteSpeechText.collectAsState()

    // Request RECORD_AUDIO on all calls and CAMERA on video calls
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms[Manifest.permission.RECORD_AUDIO] == true && externalStatus == "connected") {
            audioEngine.onConnected()
        }
    }

    LaunchedEffect(Unit) {
        val neededPermissions = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            neededPermissions.add(Manifest.permission.RECORD_AUDIO)
        }
        if (isVideo && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            neededPermissions.add(Manifest.permission.CAMERA)
        }
        if (neededPermissions.isNotEmpty()) {
            permissionLauncher.launch(neededPermissions.toTypedArray())
        }
    }

    // Handle Call Status & Audio Engine lifecycle
    LaunchedEffect(externalStatus) {
        if (externalStatus == "ringing") {
            audioEngine.onRinging()
        } else if (externalStatus == "connected") {
            audioEngine.onConnected()
            while (true) {
                delay(1000)
                secondsElapsed++
            }
        } else if (externalStatus == "declined" || externalStatus == "no_answer" || externalStatus == "ended") {
            audioEngine.playCallEndedTone()
            delay(450)
            onHangUp()
        }
    }

    val displayStatusText = when (externalStatus) {
        "connected" -> {
            val minutes = secondsElapsed / 60
            val seconds = secondsElapsed % 60
            String.format(java.util.Locale.getDefault(), "%02d:%02d", minutes, seconds)
        }
        "declined" -> "Call Declined"
        "no_answer" -> "No Answer"
        "ended" -> "Call Ended"
        else -> "Ringing..."
    }

    // Ripple animations for Ringing state
    val infiniteTransition = rememberInfiniteTransition(label = "calling_ripple")
    val rippleScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple_scale"
    )
    val rippleAlpha by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isVideo) Color(0xFF0F1B21) else Color(0xFF111E25))
            .testTag("call_active_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Fullscreen Video View
        if (isVideo && externalStatus == "connected") {
            Box(modifier = Modifier.fillMaxSize()) {
                if (!isSwappedView) {
                    // Fullscreen: Remote Contact Video
                    Image(
                        painter = rememberAsyncImagePainter(
                            model = contactPhotoUrl.ifEmpty {
                                "https://api.dicebear.com/7.x/adventurer/png?seed=$contactName"
                            }
                        ),
                        contentDescription = "Contact Video Fullscreen",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.2f))
                    )
                } else {
                    // Fullscreen: Local Real Camera Feed
                    LocalCameraPreview(
                        modifier = Modifier.fillMaxSize(),
                        isCameraOn = isCameraOn,
                        isFrontCamera = isFrontCamera
                    )
                }

                // Top Status Header Overlay
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = contactName.ifEmpty { "User" },
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFFFFB300))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("4K HD", color = Color.Black, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            text = displayStatusText,
                            color = Color(0xFF25D366),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Actions: Simulate Call Waiting & Flip Camera
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onSimulateCallWaiting,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhoneCallback,
                                contentDescription = "Simulate Incoming Call Waiting",
                                tint = Color(0xFF25D366)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = { isFrontCamera = !isFrontCamera },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.4f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cameraswitch,
                                contentDescription = "Switch Camera",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Floating Picture-in-Picture (PiP) Window (Click to swap views!)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 80.dp, end = 16.dp)
                        .size(110.dp, 160.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                        .background(Color.Black)
                        .clickable { isSwappedView = !isSwappedView }
                ) {
                    if (!isSwappedView) {
                        // PiP: Local Real Camera Feed
                        LocalCameraPreview(
                            modifier = Modifier.fillMaxSize(),
                            isCameraOn = isCameraOn,
                            isFrontCamera = isFrontCamera
                        )
                    } else {
                        // PiP: Remote Contact Video
                        Image(
                            painter = rememberAsyncImagePainter(
                                model = contactPhotoUrl.ifEmpty {
                                    "https://api.dicebear.com/7.x/adventurer/png?seed=$contactName"
                                }
                            ),
                            contentDescription = "Remote Contact PiP",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }

                    // Small indicator badge
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (!isSwappedView) "You" else contactName.take(6),
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Call Info overlay (Non-video or Ringing/Ended state)
        if (!isVideo || externalStatus != "connected") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = 48.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(modifier = Modifier.size(36.dp))
                        Text(
                            text = if (isVideo) "Messenger Video Call" else "Messenger Voice Call",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        IconButton(
                            onClick = onSimulateCallWaiting,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.15f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhoneCallback,
                                contentDescription = "Simulate Call Waiting",
                                tint = Color(0xFF25D366),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = contactName.ifEmpty { "User" },
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = displayStatusText,
                            color = if (externalStatus == "connected") Color(0xFF25D366) else if (externalStatus == "declined" || externalStatus == "no_answer") Color(0xFFE74C3C) else Color.White.copy(alpha = 0.8f),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (externalStatus == "connected") {
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.15f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (isAudioSpeakerOn) "🔊 Speaker" else "📞 Earpiece",
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    // Speaking badge & Waveform
                    if (externalStatus == "connected") {
                        Spacer(modifier = Modifier.height(10.dp))
                        if (isRemoteSpeaking) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF25D366).copy(alpha = 0.2f))
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                AudioWaveformVisualizer(
                                    isSpeaking = true,
                                    voiceLevel = remoteVoiceLevel,
                                    activeColor = Color(0xFF25D366)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "$contactName is speaking... 🎙️🔊",
                                    color = Color(0xFF25D366),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else if (isLocalSpeaking) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                AudioWaveformVisualizer(
                                    isSpeaking = true,
                                    voiceLevel = localVoiceLevel,
                                    activeColor = Color(0xFF00E676)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Microphone active 🎙️",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Big Avatar & Ringing / Speaking Visualizer
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(240.dp)
                    ) {
                        if (externalStatus == "ringing") {
                            Canvas(modifier = Modifier.size(240.dp)) {
                                drawCircle(
                                    color = Color(0xFF25D366).copy(alpha = rippleAlpha),
                                    radius = 100.dp.toPx() * rippleScale
                                )
                            }
                        } else if (isRemoteSpeaking) {
                            // Pulsing speaking wave ring around avatar
                            Canvas(modifier = Modifier.size(240.dp)) {
                                drawCircle(
                                    color = Color(0xFF25D366).copy(alpha = (0.25f + remoteVoiceLevel * 0.4f).coerceIn(0.1f, 0.7f)),
                                    radius = (65.dp.toPx() + remoteVoiceLevel * 30.dp.toPx())
                                )
                            }
                        }

                        Image(
                            painter = rememberAsyncImagePainter(
                                model = contactPhotoUrl.ifEmpty {
                                    "https://api.dicebear.com/7.x/adventurer/png?seed=$contactName"
                                }
                            ),
                            contentDescription = "Contact Photo Center",
                            modifier = Modifier
                                .size(130.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (isRemoteSpeaking) 3.dp else 1.dp,
                                    color = if (isRemoteSpeaking) Color(0xFF25D366) else Color.White.copy(alpha = 0.3f),
                                    shape = CircleShape
                                )
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentScale = ContentScale.Crop
                        )
                    }

                    // Live Speech Subtitle
                    if (remoteSpeechText.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 28.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black.copy(alpha = 0.45f))
                                .border(0.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "“$remoteSpeechText”",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontStyle = FontStyle.Italic
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        // Bottom Action Controls Area (Mute, Camera On/Off, Flip, Speaker, End Call)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isVideo) {
                    // Toggle Camera On/Off
                    CallActionButton(
                        icon = if (isCameraOn) Icons.Default.Videocam else Icons.Default.VideocamOff,
                        label = if (isCameraOn) "Camera On" else "Camera Off",
                        isActive = isCameraOn,
                        onClick = { isCameraOn = !isCameraOn }
                    )

                    // Flip Camera (Front/Back)
                    CallActionButton(
                        icon = Icons.Default.Cameraswitch,
                        label = if (isFrontCamera) "Front Cam" else "Back Cam",
                        isActive = true,
                        onClick = { isFrontCamera = !isFrontCamera }
                    )
                }

                // Mute Mic Button
                CallActionButton(
                    icon = if (isAudioMuted) Icons.Default.MicOff else Icons.Default.Mic,
                    label = if (isAudioMuted) "Unmute" else "Mute",
                    isActive = !isAudioMuted,
                    onClick = {
                        audioEngine.toggleMute(!isAudioMuted)
                    }
                )

                // Speaker Button
                CallActionButton(
                    icon = if (isAudioSpeakerOn) Icons.Default.VolumeUp else Icons.Default.VolumeMute,
                    label = if (isAudioSpeakerOn) "Speaker" else "Earpiece",
                    isActive = isAudioSpeakerOn,
                    onClick = {
                        audioEngine.setSpeakerphone(!isAudioSpeakerOn)
                    }
                )

                // Hang Up Button
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE74C3C))
                        .clickable(onClick = onHangUp)
                        .testTag("hang_up_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = "Hang Up",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }

        // Call Waiting Overlay (shows up whenever an incoming call arrives while on this call!)
        if (callWaitingSignal != null) {
            CallWaitingOverlay(
                incomingSignal = callWaitingSignal,
                onAnswer = onAnswerCallWaiting,
                onDecline = onDeclineCallWaiting
            )
        }
    }
}

@Composable
fun IncomingCallScreen(
    callSignal: CallSignal,
    onAnswer: () -> Unit,
    onDecline: () -> Unit
) {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        var toneGen: ToneGenerator? = null
        try {
            toneGen = ToneGenerator(AudioManager.STREAM_RING, 85)
            toneGen.startTone(ToneGenerator.TONE_SUP_RINGTONE)
        } catch (e: Exception) {
            Log.e("IncomingCallScreen", "Failed to start incoming ringtone", e)
        }
        onDispose {
            try {
                toneGen?.stopTone()
                toneGen?.release()
            } catch (e: Exception) {
                Log.e("IncomingCallScreen", "Failed to release incoming ringtone", e)
            }
        }
    }
    val infiniteTransition = rememberInfiniteTransition(label = "incoming_call_ripple")
    val rippleScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "incoming_ripple_scale"
    )
    val rippleAlpha by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "incoming_ripple_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F1B21))
            .testTag("incoming_call_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 60.dp, bottom = 60.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (callSignal.isVideo) "Incoming Video Call" else "Incoming Voice Call",
                    color = Color(0xFF25D366),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = callSignal.callerName.ifEmpty { "Incoming Call" },
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(260.dp)
            ) {
                Canvas(modifier = Modifier.size(260.dp)) {
                    drawCircle(
                        color = Color(0xFF25D366).copy(alpha = rippleAlpha),
                        radius = 110.dp.toPx() * rippleScale
                    )
                }

                Image(
                    painter = rememberAsyncImagePainter(
                        model = callSignal.callerPhotoUrl.ifEmpty {
                            "https://api.dicebear.com/7.x/adventurer/png?seed=${callSignal.callerName}"
                        }
                    ),
                    contentDescription = "Caller Photo",
                    modifier = Modifier
                        .size(130.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                    contentScale = ContentScale.Crop
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE74C3C))
                            .clickable(onClick = onDecline)
                            .testTag("decline_call_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CallEnd,
                            contentDescription = "Decline Call",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Decline", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF25D366))
                            .clickable(onClick = onAnswer)
                            .testTag("answer_call_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = "Answer Call",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Answer", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
fun CallActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(if (isActive) Color.White else Color.White.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) Color(0xFF111E25) else Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 12.sp
        )
    }
}

@Composable
fun CallWaitingOverlay(
    incomingSignal: CallSignal,
    onAnswer: () -> Unit,
    onDecline: () -> Unit
) {
    // Generate soft dual-pip Call Waiting tone periodically using coroutine delay
    LaunchedEffect(Unit) {
        var toneGen: ToneGenerator? = null
        try {
            toneGen = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 80)
            while (isActive) {
                try {
                    toneGen.startTone(ToneGenerator.TONE_PROP_BEEP2, 300)
                } catch (e: Exception) {
                    // Ignore
                }
                delay(3500)
            }
        } catch (e: Exception) {
            Log.e("CallWaitingOverlay", "Tone generator error", e)
        } finally {
            try {
                toneGen?.stopTone()
                toneGen?.release()
            } catch (e: Exception) {
                // Ignore
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "cw_ripple")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .testTag("call_waiting_overlay"),
        contentAlignment = Alignment.TopCenter
    ) {
        Card(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .border(1.5.dp, Color(0xFF25D366).copy(alpha = pulseAlpha), RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2830).copy(alpha = 0.98f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 18.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Call Waiting Header Badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF25D366).copy(alpha = 0.2f))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PhoneCallback,
                        contentDescription = "Call Waiting",
                        tint = Color(0xFF25D366),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "CALL WAITING",
                        color = Color(0xFF25D366),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Caller Photo with animated glow border
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = rememberAsyncImagePainter(
                            model = incomingSignal.callerPhotoUrl.ifEmpty {
                                "https://api.dicebear.com/7.x/adventurer/png?seed=${incomingSignal.callerName}"
                            }
                        ),
                        contentDescription = "Waiting Caller Photo",
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .border(2.5.dp, Color(0xFF25D366), CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = incomingSignal.callerName.ifEmpty { "Incoming Caller" },
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (incomingSignal.isVideo) "Incoming Video Call..." else "Incoming Voice Call...",
                    color = Color(0xFF25D366),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Accepting will end your current call and connect this one.",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Action buttons: Decline vs End & Accept
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Decline
                    Button(
                        onClick = onDecline,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE74C3C)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp)
                            .height(48.dp)
                            .testTag("call_waiting_decline")
                    ) {
                        Icon(Icons.Default.CallEnd, contentDescription = "Decline", tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Decline", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }

                    // End & Accept
                    Button(
                        onClick = onAnswer,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .padding(start = 6.dp)
                            .height(48.dp)
                            .testTag("call_waiting_accept")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = "End & Accept", tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("End & Accept", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}
