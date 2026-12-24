package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.fcm.ACTION_INCOMING_CALL_ACCEPT
import com.example.data.fcm.ACTION_INCOMING_CALL_DECLINE
import com.example.data.fcm.EXTRA_CALL_CALLER_NAME
import com.example.data.fcm.EXTRA_CALL_CALLER_UID
import com.example.data.fcm.EXTRA_CALL_CHANNEL_NAME
import com.example.data.fcm.EXTRA_CALL_IS_VIDEO
import com.example.data.fcm.EXTRA_CALL_SESSION_ID
import com.example.data.fcm.EXTRA_CHAT_CONVERSATION_ID
import com.example.data.fcm.FcmTokenRegistrar
import com.example.data.firebase.AuthResult
import com.example.data.firebase.GoogleAuthHelper
import com.example.data.firebase.NexFirestoreRepository
import com.example.data.firebase.NexSocialFirestoreRepository
import com.example.data.firebase.authStateFlow
import com.example.ui.navigation.NexChatNavApp
import com.example.ui.screens.home.GuestPreviewHome
import com.example.ui.screens.onboarding.AuthGateScreen
import com.example.ui.screens.onboarding.WelcomeScreen
import com.example.ui.theme.NexChatTheme
import com.example.ui.viewmodel.NexAiViewModel
import com.example.ui.viewmodel.NexChatViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private data class PendingCallIntent(
    val sessionId: String,
    val channelName: String,
    val callerUid: String,
    val callerName: String,
    val isVideo: Boolean,
    val autoAccept: Boolean,
    val declineOnly: Boolean
)

class MainActivity : ComponentActivity() {

    private var pendingCallIntent by mutableStateOf<PendingCallIntent?>(null)
    private var pendingOpenChatId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or Firebase operations.
        configureAppCheck(this, intent)
        FcmTokenRegistrar.ensureCallChannel(this)
        pendingCallIntent = extractCallIntent(intent)
        pendingOpenChatId = extractChatId(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val auth = remember { FirebaseAuth.getInstance() }
            val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

            var showAuthScreen by remember { mutableStateOf(false) }
            var guestPreviewMode by remember { mutableStateOf(false) }
            var authTitle by remember { mutableStateOf("Sign in to NEXCHAT") }
            var authLoading by remember { mutableStateOf(false) }
            var authError by remember { mutableStateOf<String?>(null) }

            // Attempt silent Google Sign-In once on cold launch without hiding the UI.
            LaunchedEffect(Unit) {
                if (auth.currentUser == null) {
                    GoogleAuthHelper.attemptAutoSignIn(context, auth)
                }
            }

            val user = currentUser
            LaunchedEffect(user?.uid) {
                if (user != null) {
                    guestPreviewMode = false
                    showAuthScreen = false
                }
            }

            if (user == null) {
                NexChatTheme {
                    if (guestPreviewMode) {
                        GuestPreviewHome(
                            onRequestSignIn = {
                                guestPreviewMode = false
                                showAuthScreen = true
                                authError = null
                            }
                        )
                    } else if (!showAuthScreen) {
                        WelcomeScreen(
                            onGetStarted = {
                                authTitle = "Sign in to NEXCHAT"
                                authError = null
                                showAuthScreen = true
                            }
                        )
                    } else {
                        BackHandler(enabled = !authLoading) { showAuthScreen = false }
                        AuthGateScreen(
                            loading = authLoading,
                            errorMessage = authError,
                            title = authTitle,
                            onBack = { if (!authLoading) showAuthScreen = false },
                            onSkip = {
                                if (!authLoading) {
                                    authError = null
                                    guestPreviewMode = true
                                }
                            },
                            onGoogleSignIn = {
                                if (!authLoading) {
                                    authLoading = true
                                    authError = null
                                    scope.launch {
                                        when (val res = GoogleAuthHelper.signInWithGoogle(context, auth)) {
                                            is AuthResult.Success -> authError = null
                                            is AuthResult.Cancelled -> authError = null
                                            is AuthResult.Error -> authError = res.message
                                        }
                                        authLoading = false
                                    }
                                }
                            }
                        )
                    }
                }
            } else {
                val db = remember {
                    FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
                }
                val repo = remember(db) { NexFirestoreRepository(db, auth) }
                val socialRepo = remember(db) { NexSocialFirestoreRepository(db, auth) }

                // Register FCM device token whenever authenticated user changes.
                LaunchedEffect(user.uid) {
                    FcmTokenRegistrar.syncCurrentToken(context, db, auth)
                }

                key(user.uid) {
                    val chatViewModel: NexChatViewModel = viewModel(
                        key = "chat_${user.uid}",
                        factory = viewModelFactory {
                            initializer { NexChatViewModel(repo, socialRepo, user) }
                        }
                    )
                    val aiViewModel: NexAiViewModel = viewModel(
                        key = "ai_${user.uid}",
                        factory = viewModelFactory {
                            initializer { NexAiViewModel(socialRepo, user.uid) }
                        }
                    )
                    val prefsState by chatViewModel.prefsState.collectAsStateWithLifecycle()
                    val lifecycleOwner = LocalLifecycleOwner.current

                    // Sync live online/offline presence whenever app moves between foreground and background.
                    DisposableEffect(lifecycleOwner, user.uid) {
                        val observer = LifecycleEventObserver { _, event ->
                            when (event) {
                                Lifecycle.Event.ON_START -> chatViewModel.updatePresence(true)
                                Lifecycle.Event.ON_STOP -> chatViewModel.updatePresence(false)
                                else -> Unit
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    // Keep AI model preference synchronized with settings.
                    LaunchedEffect(prefsState.choices["ai_model_mode"]) {
                        aiViewModel.setPreferredModelMode(prefsState.choices["ai_model_mode"].orEmpty())
                    }

                    // Consume any incoming call notification action intent.
                    LaunchedEffect(pendingCallIntent) {
                        pendingCallIntent?.let { call ->
                            chatViewModel.handleIncomingCallAction(
                                sessionId = call.sessionId,
                                channelName = call.channelName,
                                callerUid = call.callerUid,
                                callerName = call.callerName,
                                isVideo = call.isVideo,
                                autoAccept = call.autoAccept,
                                declineOnly = call.declineOnly
                            )
                            pendingCallIntent = null
                        }
                    }

                    NexChatTheme(visualConfig = prefsState.visualConfig) {
                        NexChatNavApp(
                            chatViewModel = chatViewModel,
                            aiViewModel = aiViewModel,
                            onSignOut = {
                                scope.launch {
                                    chatViewModel.prepareSignOut()
                                    FcmTokenRegistrar.removeCurrentToken(context, db, user.uid)
                                    GoogleAuthHelper.signOut(context, auth)
                                    showAuthScreen = false
                                }
                            },
                            pendingOpenChatId = pendingOpenChatId,
                            onConsumeOpenChatId = { pendingOpenChatId = null }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractCallIntent(intent)?.let { pendingCallIntent = it }
        extractChatId(intent)?.let { pendingOpenChatId = it }
    }

    private fun extractChatId(intent: Intent?): String? =
        intent?.getStringExtra(EXTRA_CHAT_CONVERSATION_ID)?.takeIf { it.isNotBlank() }

    private fun extractCallIntent(intent: Intent?): PendingCallIntent? {
        if (intent == null) return null
        val sessionId = intent.getStringExtra(EXTRA_CALL_SESSION_ID)?.takeIf { it.isNotBlank() } ?: return null
        val action = intent.action
        val declineOnly = action == ACTION_INCOMING_CALL_DECLINE
        val channelName = intent.getStringExtra(EXTRA_CALL_CHANNEL_NAME).orEmpty()
        val callerUid = intent.getStringExtra(EXTRA_CALL_CALLER_UID).orEmpty()
        val callerName = intent.getStringExtra(EXTRA_CALL_CALLER_NAME) ?: "NEXCHAT Caller"
        val isVideo = intent.getBooleanExtra(EXTRA_CALL_IS_VIDEO, false)
        if (!declineOnly && (channelName.isBlank() || callerUid.isBlank())) return null
        return PendingCallIntent(
            sessionId = sessionId,
            channelName = channelName,
            callerUid = callerUid,
            callerName = callerName,
            isVideo = isVideo,
            autoAccept = action == ACTION_INCOMING_CALL_ACCEPT,
            declineOnly = declineOnly
        )
    }
}
