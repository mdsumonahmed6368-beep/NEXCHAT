package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.CallDirection
import com.example.ui.screens.ai.AiStudioScreen
import com.example.ui.screens.home.ActiveCallOverlay
import com.example.ui.screens.home.CallsScreen
import com.example.ui.screens.home.ChatDetailScreen
import com.example.ui.screens.home.ChatsScreen
import com.example.ui.screens.home.CommunitiesScreen
import com.example.ui.screens.home.HomeShell
import com.example.ui.screens.home.HomeTab
import com.example.ui.screens.home.ProfileScreen
import com.example.ui.screens.home.StoriesScreen
import com.example.ui.screens.home.StoryViewerOverlay
import com.example.ui.screens.onboarding.PermissionsIntroScreen
import com.example.ui.screens.onboarding.ProfileSetupScreen
import com.example.ui.screens.onboarding.StatusSetupScreen
import com.example.ui.screens.settings.SettingsCatalog
import com.example.ui.screens.settings.SettingsDetailScreen
import com.example.ui.screens.settings.SettingsHubScreen
import com.example.ui.screens.studio.ThemeStudioScreen
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.FuturisticBackdrop
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassOutlinedButton
import com.example.ui.theme.LocalNexVisualConfig
import com.example.ui.theme.NeonPrimaryButton
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DataLoadState
import com.example.ui.viewmodel.NexAiViewModel
import com.example.ui.viewmodel.NexChatViewModel
import kotlinx.coroutines.launch

object NexRoutes {
    const val PROFILE_SETUP = "profile_setup"
    const val STATUS_SETUP = "status_setup"
    const val PERMISSIONS = "permissions_intro"
    const val HOME = "home"
    const val CHAT_DETAIL = "chat_detail/{chatId}"
    const val AI_STUDIO = "ai_studio"
    const val THEME_STUDIO = "theme_studio"
    const val SETTINGS_HUB = "settings_hub"
    const val SETTINGS_DETAIL = "settings_detail/{sectionId}"
    const val EDIT_PROFILE = "edit_profile"
    const val CREATE_STATUS = "create_status"

    fun chatDetail(id: String) = "chat_detail/$id"
    fun settingsDetail(id: String) = "settings_detail/$id"
}

@Composable
fun NexChatNavApp(
    chatViewModel: NexChatViewModel,
    aiViewModel: NexAiViewModel,
    onSignOut: () -> Unit,
    pendingOpenChatId: String? = null,
    onConsumeOpenChatId: () -> Unit = {}
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val dataState by chatViewModel.dataState.collectAsStateWithLifecycle()
    val prefsState by chatViewModel.prefsState.collectAsStateWithLifecycle()
    val directory by chatViewModel.directory.collectAsStateWithLifecycle()
    val conversations by chatViewModel.conversations.collectAsStateWithLifecycle()
    val blockedUids by chatViewModel.blockedUids.collectAsStateWithLifecycle()
    val callHistory by chatViewModel.callHistory.collectAsStateWithLifecycle()
    val communities by chatViewModel.communities.collectAsStateWithLifecycle()
    val stories by chatViewModel.stories.collectAsStateWithLifecycle()
    val activeCall by chatViewModel.activeCall.collectAsStateWithLifecycle()
    val activeStoryId by chatViewModel.activeStoryId.collectAsStateWithLifecycle()
    val feedback by chatViewModel.feedbackMessage.collectAsStateWithLifecycle()

    val selectedBot by aiViewModel.selectedBot.collectAsStateWithLifecycle()
    val aiMessages by aiViewModel.assistantMessages.collectAsStateWithLifecycle()
    val aiAssistantState by aiViewModel.assistantState.collectAsStateWithLifecycle()
    val aiToolState by aiViewModel.toolState.collectAsStateWithLifecycle()
    val smartReplies by aiViewModel.smartReplies.collectAsStateWithLifecycle()
    val smartRepliesLoading by aiViewModel.smartRepliesLoading.collectAsStateWithLifecycle()
    val smartRepliesError by aiViewModel.smartRepliesError.collectAsStateWithLifecycle()
    val summaryState by aiViewModel.chatSummary.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(HomeTab.CHATS) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        feedback?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            chatViewModel.clearToast()
        }
    }

    val unreadChats = remember(conversations) { conversations.filterNot { it.isArchived }.sumOf { it.unreadCount } }
    val missedCalls = remember(callHistory) { callHistory.count { it.direction == CallDirection.MISSED } }
    val defaultLang = prefsState.choices["ai_translate_lang"] ?: "Spanish"
    val defaultTone = prefsState.choices["ai_default_tone"] ?: "Friendly & Clear"

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        when (val state = dataState) {
            is DataLoadState.Loading -> {
                CloudSyncLoadingView()
                return@Scaffold
            }
            is DataLoadState.Error -> {
                CloudSyncErrorView(
                    message = state.message,
                    onRetry = { chatViewModel.retryInitialization() },
                    onSignOut = onSignOut
                )
                return@Scaffold
            }
            is DataLoadState.Ready -> Unit
        }

        // Compute start destination once after cloud account state is ready so new users cannot bypass onboarding
        // and existing users go straight to Home without flashing Profile Setup.
        val initialDestination = remember {
            if (prefsState.onboardingCompleted) NexRoutes.HOME else NexRoutes.PROFILE_SETUP
        }

        LaunchedEffect(pendingOpenChatId, prefsState.onboardingCompleted) {
            val targetId = pendingOpenChatId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
            if (prefsState.onboardingCompleted) {
                chatViewModel.selectConversation(targetId)
                aiViewModel.clearChatSummary()
                navController.navigate(NexRoutes.chatDetail(targetId)) {
                    launchSingleTop = true
                }
                onConsumeOpenChatId()
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = initialDestination
            ) {
                composable(NexRoutes.PROFILE_SETUP) {
                    var isSaving by remember { mutableStateOf(false) }
                    var saveError by remember { mutableStateOf<String?>(null) }

                    ProfileSetupScreen(
                        initialProfile = prefsState.profile,
                        isMandatory = true,
                        isSaving = isSaving,
                        externalError = saveError,
                        onSkip = null,
                        onContinue = { updated ->
                            if (!isSaving) {
                                isSaving = true
                                saveError = null
                                scope.launch {
                                    chatViewModel.saveProfileBlocking(updated)
                                        .onSuccess {
                                            navController.navigate(NexRoutes.STATUS_SETUP) {
                                                popUpTo(NexRoutes.PROFILE_SETUP) { inclusive = true }
                                            }
                                        }
                                        .onFailure { e ->
                                            saveError = e.localizedMessage
                                                ?: "Could not save your profile to Firestore. Check your connection and retry."
                                        }
                                    isSaving = false
                                }
                            }
                        }
                    )
                }

                composable(NexRoutes.STATUS_SETUP) {
                    var isSaving by remember { mutableStateOf(false) }
                    var saveError by remember { mutableStateOf<String?>(null) }

                    StatusSetupScreen(
                        isSaving = isSaving,
                        externalError = saveError,
                        onSkip = { navController.navigate(NexRoutes.PERMISSIONS) },
                        onShare = { text, emoji, bg, uri, privacy ->
                            if (!isSaving) {
                                isSaving = true
                                saveError = null
                                scope.launch {
                                    chatViewModel.saveStatusBlocking(text, emoji, bg, uri, privacy)
                                        .onSuccess { navController.navigate(NexRoutes.PERMISSIONS) }
                                        .onFailure { e ->
                                            saveError = e.localizedMessage
                                                ?: "Could not publish status. Check your connection or tap Skip."
                                        }
                                    isSaving = false
                                }
                            }
                        }
                    )
                }

                composable(NexRoutes.PERMISSIONS) {
                    var isSaving by remember { mutableStateOf(false) }

                    PermissionsIntroScreen(
                        isSaving = isSaving,
                        onFinish = {
                            if (!isSaving) {
                                isSaving = true
                                scope.launch {
                                    chatViewModel.completeOnboardingBlocking()
                                        .onSuccess {
                                            navController.navigate(NexRoutes.HOME) {
                                                popUpTo(0) { inclusive = true }
                                            }
                                        }
                                    isSaving = false
                                }
                            }
                        }
                    )
                }

                composable(NexRoutes.HOME) {
                    BackHandler(enabled = selectedTab != HomeTab.CHATS) {
                        selectedTab = HomeTab.CHATS
                    }
                    HomeShell(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it },
                        unreadChatsCount = unreadChats,
                        missedCallsCount = missedCalls
                    ) { contentModifier ->
                        when (selectedTab) {
                            HomeTab.CHATS -> ChatsScreen(
                                conversations = conversations,
                                directory = directory,
                                onOpenChat = { id ->
                                    chatViewModel.selectConversation(id)
                                    aiViewModel.clearChatSummary()
                                    navController.navigate(NexRoutes.chatDetail(id))
                                },
                                onStartDirectChat = { peer ->
                                    chatViewModel.startDirectChat(peer) { id ->
                                        aiViewModel.clearChatSummary()
                                        navController.navigate(NexRoutes.chatDetail(id))
                                    }
                                },
                                onCreateGroupChat = { title, members ->
                                    chatViewModel.createGroupChat(title, members) { id ->
                                        aiViewModel.clearChatSummary()
                                        navController.navigate(NexRoutes.chatDetail(id))
                                    }
                                },
                                onTogglePin = { chatViewModel.togglePin(it) },
                                onToggleArchive = { chatViewModel.toggleArchive(it) },
                                onOpenAiStudio = { navController.navigate(NexRoutes.AI_STUDIO) },
                                onOpenSettings = { navController.navigate(NexRoutes.SETTINGS_HUB) },
                                modifier = contentModifier
                            )
                            HomeTab.CALLS -> CallsScreen(
                                calls = callHistory,
                                directory = directory,
                                onStartCall = { name, initials, isVideo, peerUid ->
                                    chatViewModel.startCall(name, initials, isVideo, peerUid)
                                },
                                modifier = contentModifier
                            )
                            HomeTab.COMMUNITIES -> CommunitiesScreen(
                                communities = communities,
                                onToggleJoin = { chatViewModel.toggleJoinCommunity(it) },
                                onCreateCommunity = { name, category, type, desc ->
                                    chatViewModel.createCommunity(name, category, type, desc)
                                },
                                modifier = contentModifier
                            )
                            HomeTab.STORIES -> StoriesScreen(
                                stories = stories,
                                currentUserInitials = prefsState.profile.displayName
                                    .split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar()?.toString() }
                                    .joinToString("").take(2).ifBlank { "NX" },
                                onCreateStatus = { navController.navigate(NexRoutes.CREATE_STATUS) },
                                onOpenStory = { chatViewModel.openStory(it) },
                                onOpenPrivacySettings = { navController.navigate(NexRoutes.settingsDetail("stories")) },
                                modifier = contentModifier
                            )
                            HomeTab.PROFILE -> ProfileScreen(
                                profile = prefsState.profile,
                                lastSyncedLabel = prefsState.lastSyncedLabel,
                                onEditProfile = { navController.navigate(NexRoutes.EDIT_PROFILE) },
                                onOpenThemeStudio = { navController.navigate(NexRoutes.THEME_STUDIO) },
                                onOpenAiStudio = { navController.navigate(NexRoutes.AI_STUDIO) },
                                onOpenSettings = { navController.navigate(NexRoutes.SETTINGS_HUB) },
                                onOpenPrivacySettings = { navController.navigate(NexRoutes.settingsDetail("privacy")) },
                                onSignOut = onSignOut,
                                onDeleteAccount = { chatViewModel.deleteAccount { onSignOut() } },
                                modifier = contentModifier
                            )
                        }
                    }
                }

                composable(
                    route = NexRoutes.CHAT_DETAIL,
                    arguments = listOf(navArgument("chatId") { type = NavType.StringType })
                ) { entry ->
                    val chatId = entry.arguments?.getString("chatId").orEmpty()
                    LaunchedEffect(chatId) {
                        chatViewModel.selectConversation(chatId)
                    }
                    DisposableEffect(chatId) {
                        onDispose {
                            chatViewModel.onUserTyping(chatId, false)
                            chatViewModel.selectConversation(null)
                        }
                    }
                    val conversation = conversations.firstOrNull { it.id == chatId }
                    if (conversation != null) {
                        LaunchedEffect(chatId, conversation.messages) {
                            chatViewModel.markActiveMessagesRead(chatId, conversation.messages)
                        }
                        val peerUid = if (!conversation.isGroup) conversation.memberUids.firstOrNull { it != chatViewModel.uid } else null
                        ChatDetailScreen(
                            conversation = conversation,
                            allConversations = conversations,
                            defaultTranslateLang = defaultLang,
                            smartReplies = smartReplies,
                            smartRepliesLoading = smartRepliesLoading,
                            smartRepliesError = smartRepliesError,
                            summaryState = summaryState,
                            onBack = {
                                chatViewModel.selectConversation(null)
                                navController.popBackStack()
                            },
                            onSendMessage = { text, reply, isVoice, sec, att ->
                                chatViewModel.sendMessage(chatId, text, reply, isVoice, sec, att)
                            },
                            onEditMessage = { msgId, newText ->
                                chatViewModel.editMessage(chatId, msgId, newText)
                            },
                            onDeleteMessage = { msgId ->
                                chatViewModel.deleteMessage(chatId, msgId)
                            },
                            onToggleReaction = { msgId, emoji ->
                                chatViewModel.toggleReaction(chatId, msgId, emoji)
                            },
                            onForwardMessage = { targetId, text ->
                                chatViewModel.forwardMessage(targetId, text)
                            },
                            onTogglePin = { chatViewModel.togglePin(chatId) },
                            onStartCall = { isVideo ->
                                if (conversation.isGroup) {
                                    chatViewModel.showToast("Live Agora calling currently supports 1:1 conversations only.")
                                } else {
                                    chatViewModel.startCall(
                                        name = conversation.title,
                                        initials = conversation.initials,
                                        isVideo = isVideo,
                                        peerUid = peerUid,
                                        channelOverride = "nex_${conversation.id.take(30)}"
                                    )
                                }
                            },
                            onGenerateSmartReplies = { aiViewModel.loadSmartRepliesForChat(it) },
                            onSummarizeChat = { aiViewModel.summarizeChat(it) },
                            onClearSummary = { aiViewModel.clearChatSummary() },
                            onTranslateMessage = { msgId, text, lang ->
                                chatViewModel.showToast("Translating with Gemini...")
                                aiViewModel.translateSingleMessage(text, lang) { translated ->
                                    chatViewModel.attachTranslation(chatId, msgId, translated)
                                }
                            },
                            onTypingChanged = { hasText ->
                                chatViewModel.onUserTyping(chatId, hasText)
                            },
                            isPeerBlocked = peerUid != null && peerUid in blockedUids,
                            onToggleMute = { chatViewModel.toggleMuteConversation(chatId) },
                            onToggleBlockPeer = {
                                if (peerUid != null) {
                                    chatViewModel.toggleBlockUser(peerUid, conversation.title)
                                }
                            },
                            onReportConversation = { reason, details ->
                                chatViewModel.reportTarget(
                                    targetType = "conversation",
                                    targetId = chatId,
                                    reason = reason,
                                    details = details
                                )
                            },
                            onDeleteConversation = {
                                chatViewModel.deleteConversation(chatId) {
                                    navController.popBackStack()
                                }
                            }
                        )
                    } else {
                        ConversationMissingView(
                            onBack = {
                                chatViewModel.selectConversation(null)
                                navController.popBackStack()
                            }
                        )
                    }
                }

                composable(NexRoutes.AI_STUDIO) {
                    AiStudioScreen(
                        selectedBot = selectedBot,
                        messages = aiMessages,
                        assistantState = aiAssistantState,
                        toolState = aiToolState,
                        defaultTranslateLang = defaultLang,
                        defaultTone = defaultTone,
                        onBack = { navController.popBackStack() },
                        onSelectBot = { aiViewModel.selectBot(it) },
                        onClearChat = { aiViewModel.clearAssistantChat() },
                        onSendMessage = { aiViewModel.sendAssistantMessage(it) },
                        onRunTool = { tool, input, target -> aiViewModel.runAiTool(tool, input, target) }
                    )
                }

                composable(NexRoutes.THEME_STUDIO) {
                    ThemeStudioScreen(
                        config = prefsState.visualConfig,
                        onUpdate = { transform -> chatViewModel.updateVisualConfig(transform) },
                        onReset = { chatViewModel.resetAllSettings() },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(NexRoutes.SETTINGS_HUB) {
                    SettingsHubScreen(
                        prefsState = prefsState,
                        onBack = { navController.popBackStack() },
                        onOpenSection = { id -> navController.navigate(NexRoutes.settingsDetail(id)) },
                        onOpenThemeStudio = { navController.navigate(NexRoutes.THEME_STUDIO) },
                        onOpenAiStudio = { navController.navigate(NexRoutes.AI_STUDIO) },
                        onToggleQuickSetting = { id, value -> chatViewModel.setToggle(id, value) },
                        onApplyProfile = { chatViewModel.applySettingsProfile(it) },
                        onResetAll = { chatViewModel.resetAllSettings() }
                    )
                }

                composable(
                    route = NexRoutes.SETTINGS_DETAIL,
                    arguments = listOf(navArgument("sectionId") { type = NavType.StringType })
                ) { entry ->
                    val sectionId = entry.arguments?.getString("sectionId").orEmpty()
                    val section = SettingsCatalog.findSection(sectionId) ?: SettingsCatalog.sections.first()
                    SettingsDetailScreen(
                        section = section,
                        prefsState = prefsState,
                        onBack = { navController.popBackStack() },
                        onToggle = { id, v -> chatViewModel.setToggle(id, v) },
                        onChoice = { id, v -> chatViewModel.setChoice(id, v) },
                        onSlider = { id, v -> chatViewModel.setSlider(id, v) },
                        onAction = { actionId ->
                            when (actionId) {
                                "open_theme_studio" -> navController.navigate(NexRoutes.THEME_STUDIO)
                                "open_ai_studio" -> navController.navigate(NexRoutes.AI_STUDIO)
                                "open_profile_edit" -> navController.navigate(NexRoutes.EDIT_PROFILE)
                                "clear_cache" -> {
                                    val cleared = runCatching { context.cacheDir.deleteRecursively() }.getOrDefault(false)
                                    chatViewModel.showToast(if (cleared) "App cache cleared." else "Cache is already empty.")
                                }
                                "account_export" -> chatViewModel.showToast("Account data is synced in Cloud Firestore.")
                                "account_delete" -> chatViewModel.deleteAccount { onSignOut() }
                                "trigger_sync_preview" -> chatViewModel.showToast("Cloud sync active (${prefsState.lastSyncedLabel}).")
                                "reset_onboarding" -> {
                                    scope.launch {
                                        chatViewModel.resetOnboardingBlocking()
                                            .onSuccess {
                                                navController.navigate(NexRoutes.PROFILE_SETUP) {
                                                    popUpTo(0) { inclusive = true }
                                                }
                                            }
                                    }
                                }
                            }
                        },
                        onResetSection = { t, c, s -> chatViewModel.resetSection(t, c, s) }
                    )
                }

                composable(NexRoutes.EDIT_PROFILE) {
                    var isSaving by remember { mutableStateOf(false) }
                    var saveError by remember { mutableStateOf<String?>(null) }

                    ProfileSetupScreen(
                        initialProfile = prefsState.profile,
                        isMandatory = false,
                        isSaving = isSaving,
                        externalError = saveError,
                        onSkip = { if (!isSaving) navController.popBackStack() },
                        onContinue = { updated ->
                            if (!isSaving) {
                                isSaving = true
                                saveError = null
                                scope.launch {
                                    chatViewModel.saveProfileBlocking(updated)
                                        .onSuccess { navController.popBackStack() }
                                        .onFailure { e ->
                                            saveError = e.localizedMessage
                                                ?: "Could not update your profile. Please retry."
                                        }
                                    isSaving = false
                                }
                            }
                        }
                    )
                }

                composable(NexRoutes.CREATE_STATUS) {
                    var isSaving by remember { mutableStateOf(false) }
                    var saveError by remember { mutableStateOf<String?>(null) }

                    StatusSetupScreen(
                        isSaving = isSaving,
                        externalError = saveError,
                        onSkip = { if (!isSaving) navController.popBackStack() },
                        onShare = { text, emoji, bg, uri, privacy ->
                            if (!isSaving) {
                                isSaving = true
                                saveError = null
                                scope.launch {
                                    chatViewModel.saveStatusBlocking(text, emoji, bg, uri, privacy)
                                        .onSuccess { navController.popBackStack() }
                                        .onFailure { e ->
                                            saveError = e.localizedMessage
                                                ?: "Could not publish status. Please retry."
                                        }
                                    isSaving = false
                                }
                            }
                        }
                    )
                }
            }

            // Fullscreen Active Call Overlay (Agora RTC)
            activeCall?.let { call ->
                BackHandler { chatViewModel.endCall() }
                ActiveCallOverlay(
                    call = call,
                    onAccept = { chatViewModel.acceptIncomingCall() },
                    onToggleMute = { chatViewModel.toggleMute() },
                    onToggleSpeaker = { chatViewModel.toggleSpeaker() },
                    onToggleCamera = { chatViewModel.toggleCamera() },
                    onEnd = { chatViewModel.endCall() }
                )
            }

            // Fullscreen Story Viewer Overlay
            activeStoryId?.let { id ->
                val story = stories.firstOrNull { it.id == id }
                if (story != null) {
                    BackHandler { chatViewModel.closeStory() }
                    StoryViewerOverlay(
                        story = story,
                        onClose = { chatViewModel.closeStory() },
                        onReact = { emoji -> chatViewModel.reactToStory(story.id, emoji) },
                        onDelete = if (story.isMine) { { chatViewModel.deleteStory(story.id) } } else null
                    )
                }
            }
        }
    }
}

@Composable
private fun CloudSyncLoadingView() {
    val primary = LocalNexVisualConfig.current.accentPreset.primary
    FuturisticBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = primary, strokeWidth = 3.dp)
                    Text(
                        "Syncing NEXCHAT Cloud...",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        "Loading your profile, onboarding state, and encrypted TLS sessions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun CloudSyncErrorView(
    message: String,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
    FuturisticBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
                borderColor = ErrorRose.copy(alpha = 0.55f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = ErrorRose,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        "Cloud Connection Issue",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        message,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    NeonPrimaryButton(
                        text = "Retry Connection",
                        leadingIcon = Icons.Rounded.Refresh,
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "cloud_sync_retry_button"
                    )
                    GlassOutlinedButton(
                        text = "Sign Out",
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "cloud_sync_sign_out_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationMissingView(onBack: () -> Unit) {
    FuturisticBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Conversation Unavailable",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        "This thread may still be syncing or is no longer accessible for your account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    GlassOutlinedButton(
                        text = "Back to Chats",
                        leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "conversation_missing_back_button"
                    )
                }
            }
        }
    }
}

