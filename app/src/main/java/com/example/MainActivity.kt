package com.example

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import com.example.data.local.AppDatabase
import com.example.data.repository.UnifiedChatRepository
import com.example.ui.screens.*
import com.example.ui.theme.LiquidMotion
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.ChatViewModel

data class ActiveCallState(
    val contactName: String,
    val contactPhotoUrl: String,
    val isVideo: Boolean
)

class MainActivity : FragmentActivity() {

    private val notificationChatIdState = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra("chatId")?.let { chatId ->
            if (chatId.isNotEmpty()) {
                notificationChatIdState.value = chatId
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        intent?.getStringExtra("chatId")?.let { chatId ->
            if (chatId.isNotEmpty()) {
                notificationChatIdState.value = chatId
            }
        }

        // 1. Initialize local offline-first Database & Repository
        val database = AppDatabase.getDatabase(applicationContext)
        val repository = UnifiedChatRepository(applicationContext, database)

        // Request runtime permission for FCM Push Notifications on Android 13+
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        setContent {
            MyApplicationTheme {
                com.example.ui.theme.LiquidBackground {
                    // 2. Initialize the view model using custom constructor factory
                    val viewModel: ChatViewModel by viewModels {
                        ChatViewModel.provideFactory(application, repository)
                    }

                    val navController = rememberNavController()
                    val currentUser by viewModel.currentUserState.collectAsState()
                    val notificationChatId by notificationChatIdState.collectAsState()

                    LaunchedEffect(currentUser, notificationChatId) {
                        val pendingChatId = notificationChatId
                        if (currentUser != null && !pendingChatId.isNullOrEmpty()) {
                            navController.navigate("chat_detail/$pendingChatId")
                            notificationChatIdState.value = null
                        } else if (currentUser == null) {
                            val currentRoute = navController.currentBackStackEntry?.destination?.route
                            if (currentRoute != null && currentRoute != "login" && currentRoute != "splash") {
                                navController.navigate("login") {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        }
                    }

                    // Firestore presence pattern listener bound to active session state
                    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                    DisposableEffect(lifecycleOwner) {
                        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                            when (event) {
                                androidx.lifecycle.Lifecycle.Event.ON_START, androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                                    viewModel.setUserOnlineStatus(true)
                                }
                                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                                    viewModel.setUserOnlineStatus(false)
                                    viewModel.lockApp()
                                }
                                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> {
                                    viewModel.setUserOnlineStatus(false)
                                }
                                else -> {}
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose {
                            lifecycleOwner.lifecycle.removeObserver(observer)
                        }
                    }

                    // Real-time call state flows & App Lock
                    val activeCallSignal by viewModel.activeCallSignalState.collectAsState()
                    val incomingCallSignal by viewModel.incomingCallSignalState.collectAsState()
                    val isAppLocked by viewModel.isAppLocked.collectAsState()
                    val isAppLockEnabled by viewModel.isAppLockEnabled.collectAsState()

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = androidx.compose.ui.graphics.Color.Transparent
                    ) { innerPadding ->
                        androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
                            if (activeCallSignal != null) {
                                CallActiveScreen(
                                    callSignal = activeCallSignal!!,
                                    currentUserId = viewModel.currentUserState.collectAsState().value?.uid ?: "",
                                    callWaitingSignal = incomingCallSignal,
                                    onHangUp = {
                                        viewModel.endCall(activeCallSignal!!.callId)
                                    },
                                    onAnswerCallWaiting = {
                                        incomingCallSignal?.let { incoming ->
                                            viewModel.answerCall(incoming.callId)
                                        }
                                    },
                                    onDeclineCallWaiting = {
                                        incomingCallSignal?.let { incoming ->
                                            viewModel.declineCall(incoming.callId)
                                        }
                                    },
                                    onSimulateCallWaiting = {
                                        viewModel.simulateIncomingCall("Kasun Perera", isVideo = false)
                                    }
                                )
                            } else if (incomingCallSignal != null) {
                                IncomingCallScreen(
                                    callSignal = incomingCallSignal!!,
                                    onAnswer = {
                                        viewModel.answerCall(incomingCallSignal!!.callId)
                                    },
                                    onDecline = {
                                        viewModel.declineCall(incomingCallSignal!!.callId)
                                    }
                                )
                            } else {
                                // Standard app navigation graph
                                NavHost(
                                    navController = navController,
                                    startDestination = "splash",
                                    modifier = Modifier.fillMaxSize(),
                                    enterTransition = {
                                        slideInHorizontally(animationSpec = LiquidMotion.sheetTween(260)) { (it * 0.25f).toInt() } +
                                            fadeIn(animationSpec = LiquidMotion.fluidTween(200))
                                    },
                                    exitTransition = {
                                        slideOutHorizontally(animationSpec = LiquidMotion.sheetTween(260)) { (-it * 0.12f).toInt() } +
                                            fadeOut(animationSpec = tween(170))
                                    },
                                    popEnterTransition = {
                                        slideInHorizontally(animationSpec = LiquidMotion.sheetTween(260)) { (-it * 0.12f).toInt() } +
                                            fadeIn(animationSpec = LiquidMotion.fluidTween(200))
                                    },
                                    popExitTransition = {
                                        slideOutHorizontally(animationSpec = LiquidMotion.sheetTween(260)) { (it * 0.25f).toInt() } +
                                            fadeOut(animationSpec = tween(170))
                                    }
                                ) {
                                    composable("splash") {
                                        SplashScreen(
                                            viewModel = viewModel,
                                            onNavigateNext = { destination ->
                                                navController.navigate(destination) {
                                                    popUpTo("splash") { inclusive = true }
                                                }
                                            }
                                        )
                                    }

                                    composable("login") {
                                        LoginScreen(
                                            viewModel = viewModel,
                                            onLoginSuccess = {
                                                navController.navigate("home") {
                                                    popUpTo("login") { inclusive = true }
                                                }
                                            }
                                        )
                                    }

                                    composable("home") {
                                        HomeScreen(
                                            viewModel = viewModel,
                                            onNavigateToChat = { chatId ->
                                                navController.navigate("chat_detail/$chatId")
                                            },
                                            onNavigateToNewChat = {
                                                navController.navigate("new_chat")
                                            },
                                            onNavigateToSettings = {
                                                navController.navigate("settings")
                                            },
                                            onNavigateToProfile = {
                                                navController.navigate("profile")
                                            },
                                            onInitiateCall = { receiverId, name, photo, isVideo ->
                                                viewModel.initiateCallWithReceiver(receiverId, name, photo, isVideo)
                                            }
                                        )
                                    }

                                    composable(
                                        route = "chat_detail/{chatId}",
                                        arguments = listOf(navArgument("chatId") { type = NavType.StringType })
                                    ) { backStackEntry ->
                                        val chatId = backStackEntry.arguments?.getString("chatId") ?: ""
                                        ChatDetailScreen(
                                            chatId = chatId,
                                            viewModel = viewModel,
                                            onNavigateBack = {
                                                viewModel.setActiveChat(null)
                                                navController.popBackStack()
                                            },
                                            onInitiateCall = { receiverId, name, photo, isVideo ->
                                                viewModel.initiateCallWithReceiver(receiverId, name, photo, isVideo)
                                            }
                                        )
                                    }

                                    composable("new_chat") {
                                        NewChatScreen(
                                            viewModel = viewModel,
                                            onNavigateBack = {
                                                navController.popBackStack()
                                            },
                                            onChatStarted = { chatId ->
                                                // Pop the contacts selector list so going back from Chat returns to Home screen directly
                                                navController.navigate("chat_detail/$chatId") {
                                                    popUpTo("new_chat") { inclusive = true }
                                                }
                                            },
                                            onNavigateToProfile = { userId ->
                                                navController.navigate("user_profile/$userId")
                                            }
                                        )
                                    }

                                    composable("settings") {
                                        SettingsScreen(
                                            viewModel = viewModel,
                                            onNavigateBack = {
                                                navController.popBackStack()
                                            },
                                            onSignOut = {
                                                navController.navigate("login") {
                                                    popUpTo("home") { inclusive = true }
                                                }
                                            },
                                            onNavigateToProfile = {
                                                navController.navigate("profile")
                                            }
                                        )
                                    }

                                    composable("profile") {
                                        ProfileManagementScreen(
                                            viewModel = viewModel,
                                            onNavigateBack = {
                                                navController.popBackStack()
                                            }
                                        )
                                    }

                                    composable(
                                        route = "user_profile/{userId}",
                                        arguments = listOf(navArgument("userId") { type = NavType.StringType })
                                    ) { backStackEntry ->
                                        val targetUserId = backStackEntry.arguments?.getString("userId") ?: ""
                                        UserProfileScreen(
                                            userId = targetUserId,
                                            viewModel = viewModel,
                                            onNavigateBack = {
                                                navController.popBackStack()
                                            },
                                            onNavigateToChat = { chatId ->
                                                navController.navigate("chat_detail/$chatId")
                                            },
                                            onInitiateCall = { receiverId, name, photo, isVideo ->
                                                viewModel.initiateCallWithReceiver(receiverId, name, photo, isVideo)
                                            }
                                        )
                                    }
                                }
                            }

                            if (currentUser != null && isAppLockEnabled && isAppLocked) {
                                AppLockScreen(
                                    viewModel = viewModel,
                                    onUnlocked = {
                                        viewModel.unlockApp()
                                    },
                                    onForgotPinSignOut = {
                                        viewModel.logout()
                                        navController.navigate("login") {
                                            popUpTo("home") { inclusive = true }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
