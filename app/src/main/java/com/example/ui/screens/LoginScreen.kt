package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.ui.theme.liquidGlass
import com.example.ui.viewmodel.ChatViewModel
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    viewModel: ChatViewModel,
    onLoginSuccess: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isAuthenticating by viewModel.isAuthenticating.collectAsState()
    val currentUser by viewModel.currentUserState.collectAsState()

    val sharedPrefs = remember { context.getSharedPreferences("messenger_prefs", android.content.Context.MODE_PRIVATE) }

    // Local Sandbox toggle state
    var showSandboxInput by remember { mutableStateOf(false) }
    var sandboxUsernameInput by remember { mutableStateOf(sharedPrefs.getString("saved_username", "") ?: "") }

    // Redirect automatically when user authenticates
    LaunchedEffect(currentUser) {
        if (currentUser != null) {
            onLoginSuccess()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF075E54), // WhatsApp classic teal
                        Color(0xFF128C7E),
                        Color(0xFF0B141A)
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Section: App Branding & Logo
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 28.dp, bottom = 20.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_messenger_logo),
                    contentDescription = "Messenger Logo",
                    modifier = Modifier
                        .size(100.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .testTag("app_logo"),
                    contentScale = ContentScale.Crop
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Messenger",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = 0.5.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "End-to-end messaging, HD calls & real-time cloud sync",
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
            }

            // Main Auth Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .liquidGlass(
                        shape = RoundedCornerShape(28.dp),
                        alpha = 0.24f,
                        borderAlpha = 0.55f,
                        tint = Color.White,
                        specularHighlight = true
                    ),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (viewModel.isFirebaseSyncMode) {
                        Text(
                            text = "Cloud Synchronization",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Sign in with your Google account to access real-time chats, voice and video calling, and instant message delivery.",
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        Spacer(modifier = Modifier.height(24.dp))

                        // Primary Google Sign-In Button
                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    try {
                                        val credentialManager = CredentialManager.create(context)
                                        val serverClientId = context.getString(R.string.default_web_client_id)
                                        val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(serverClientId)
                                            .build()

                                        val request = GetCredentialRequest.Builder()
                                            .addCredentialOption(signInWithGoogleOption)
                                            .build()

                                        val result = credentialManager.getCredential(
                                            context = context,
                                            request = request
                                        )

                                        val credential = result.credential
                                        if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                                            val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data)
                                            val authCredential = GoogleAuthProvider.getCredential(googleIdToken.idToken, null)
                                            val authResult = FirebaseAuth.getInstance().signInWithCredential(authCredential).await()
                                            val fbUser = authResult.user
                                            if (fbUser != null) {
                                                val displayName = fbUser.displayName ?: googleIdToken.displayName ?: "Google User"
                                                val email = fbUser.email ?: ""
                                                val photoUrl = fbUser.photoUrl?.toString() ?: ""
                                                val username = email.substringBefore("@").lowercase().filter { it.isLetterOrDigit() || it == '_' }.ifEmpty { "user_${fbUser.uid.take(5)}" }
                                                viewModel.loginWithGoogleUser(
                                                    uid = fbUser.uid,
                                                    name = displayName,
                                                    email = email,
                                                    photoUrl = photoUrl,
                                                    username = username
                                                )
                                                onLoginSuccess()
                                            }
                                        }
                                    } catch (e: GetCredentialCancellationException) {
                                        android.util.Log.w("LoginScreen", "Google Sign-In was cancelled by user: ${e.message}")
                                    } catch (e: Exception) {
                                        android.util.Log.e("LoginScreen", "Google Sign-In failed", e)
                                        Toast.makeText(context, "Google Sign-In: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF075E54)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("google_signin_button"),
                            shape = RoundedCornerShape(27.dp),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Google Icon",
                                modifier = Modifier.size(22.dp),
                                tint = Color(0xFF075E54)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Sign in with Google",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Sandbox Toggle Button
                        TextButton(
                            onClick = { showSandboxInput = !showSandboxInput },
                            modifier = Modifier.testTag("quick_sandbox_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = "Sandbox",
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (showSandboxInput) "Hide Local Sandbox" else "Or explore in Local Sandbox Mode",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        AnimatedVisibility(
                            visible = showSandboxInput,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                OutlinedTextField(
                                    value = sandboxUsernameInput,
                                    onValueChange = { sandboxUsernameInput = it },
                                    label = { Text("Choose Handle (e.g. alex)", color = Color.White.copy(alpha = 0.9f)) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        cursorColor = Color(0xFF00A884),
                                        focusedBorderColor = Color(0xFF00A884),
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
                                        focusedLabelColor = Color(0xFF00A884)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("sandbox_handle_input")
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        if (sandboxUsernameInput.trim().isNotEmpty()) {
                                            val handle = sandboxUsernameInput.trim()
                                            sharedPrefs.edit().putString("saved_username", handle).apply()
                                            viewModel.loginSandboxQuick(handle.replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.ROOT) else it.toString() }, handle)
                                            onLoginSuccess()
                                        } else {
                                            Toast.makeText(context, "Please enter a username", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A884)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("sandbox_submit_button")
                                ) {
                                    Text("Launch Local Session", color = Color.White, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    } else {
                        // Offline Sandbox Mode Only
                        Text(
                            text = "Local Sandbox Mode",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Enter a handle to launch an on-device local database sandbox session.",
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = sandboxUsernameInput,
                            onValueChange = { sandboxUsernameInput = it },
                            label = { Text("Username Handle", color = Color.White) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                cursorColor = Color(0xFF00A884),
                                focusedBorderColor = Color(0xFF00A884),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sandbox_handle_input")
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                if (sandboxUsernameInput.trim().isNotEmpty()) {
                                    val handle = sandboxUsernameInput.trim()
                                    sharedPrefs.edit().putString("saved_username", handle).apply()
                                    viewModel.loginSandboxQuick(handle.replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.ROOT) else it.toString() }, handle)
                                    onLoginSuccess()
                                } else {
                                    Toast.makeText(context, "Please enter a username", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A884)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("sandbox_submit_button")
                        ) {
                            Text("Launch Local Sandbox", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Footer Notice
            Text(
                text = "Powered by Firebase Firestore & Authentication. Protected with zero-trust security rules.",
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 8.dp, top = 8.dp)
            )
        }

        // Global Authenticating Overlay Spinner
        if (isAuthenticating) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                    modifier = Modifier.padding(32.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = Color(0xFF00A884))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Authenticating with Firebase...",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
