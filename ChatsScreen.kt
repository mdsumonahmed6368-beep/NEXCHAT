package com.example.ui.screens.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.PersonAdd
import com.example.data.firebase.formatLastSeen
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.DirectoryUser
import com.example.ui.theme.AvatarOrb
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.DeepNavyElevated
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.FuturisticBackdrop
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LocalNexVisualConfig
import com.example.ui.theme.NexTextField
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.StatusPill
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AiToolUiState

@Composable
fun ChatsScreen(
    conversations: List<Conversation>,
    directory: List<DirectoryUser>,
    onOpenChat: (String) -> Unit,
    onStartDirectChat: (DirectoryUser) -> Unit,
    onCreateGroupChat: (String, List<DirectoryUser>) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleArchive: (String) -> Unit,
    onOpenAiStudio: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var showNewDirect by remember { mutableStateOf(false) }
    var showNewGroup by remember { mutableStateOf(false) }
    val primary = LocalNexVisualConfig.current.accentPreset.primary

    val filtered = remember(conversations, search, filter) {
        conversations
            .filter { convo ->
                when (filter) {
                    "Pinned" -> convo.isPinned && !convo.isArchived
                    "Archived" -> convo.isArchived
                    "Groups" -> convo.isGroup && !convo.isArchived
                    else -> !convo.isArchived
                }
            }
            .filter { convo ->
                search.isBlank() ||
                    convo.title.contains(search, ignoreCase = true) ||
                    convo.subtitle.contains(search, ignoreCase = true)
            }
            .sortedByDescending { it.isPinned }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("NEXCHAT", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                Text("Cloud Sync · AI Live via Gemini", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Row {
                IconButton(onClick = { showNewDirect = true }, modifier = Modifier.testTag("chats_new_direct_button")) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = "Start new chat", tint = primary)
                }
                IconButton(onClick = { showNewGroup = true }, modifier = Modifier.testTag("chats_new_group_button")) {
                    Icon(Icons.Rounded.GroupAdd, contentDescription = "Create group chat", tint = TextPrimary)
                }
                IconButton(onClick = onOpenAiStudio, modifier = Modifier.testTag("chats_open_ai_button")) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "Open Gemini AI Studio", tint = primary)
                }
                IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("chats_open_settings_button")) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Open Settings", tint = TextPrimary)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        NexTextField(
            value = search,
            onValueChange = { search = it },
            label = "Search conversations",
            leadingIcon = Icons.Rounded.Search,
            testTag = "chats_search_input"
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Pinned", "Groups", "Archived").forEach { tab ->
                FilterChip(
                    selected = filter == tab,
                    onClick = { filter = tab },
                    label = { Text(tab) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = primary.copy(alpha = 0.22f),
                        selectedLabelColor = primary
                    )
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        // Quick Gemini AI Hub banner
        GlassCard(
            modifier = Modifier.fillMaxWidth().testTag("chats_ai_banner"),
            borderColor = primary.copy(alpha = 0.45f),
            onClick = onOpenAiStudio
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(primary, LocalNexVisualConfig.current.accentPreset.secondary))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = DeepNavy, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Gemini AI Assistant & Tools", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                    Text("Smart replies, translate, rewrite & summarize live", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                StatusPill("LIVE", OnlineGreen)
            }
        }

        Spacer(Modifier.height(12.dp))
        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (conversations.isEmpty()) "No conversations yet. Tap + above to start chatting!" else "No conversations match this filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = { showNewDirect = true }) { Text("New Chat", color = primary) }
                        TextButton(onClick = { showNewGroup = true }) { Text("New Group", color = primary) }
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filtered, key = { it.id }) { convo ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().testTag("chat_item_${convo.id}"),
                        onClick = { onOpenChat(convo.id) },
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AvatarOrb(
                                initials = convo.initials,
                                size = 50.dp,
                                primaryColor = Color(convo.primaryColorHex),
                                secondaryColor = Color(convo.secondaryColorHex),
                                isOnline = convo.isOnline,
                                hasUnreadRing = convo.unreadCount > 0
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = convo.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (convo.isPinned) {
                                        Icon(Icons.Rounded.PushPin, contentDescription = "Pinned", tint = primary, modifier = Modifier.size(14.dp))
                                    }
                                    if (convo.isMuted) {
                                        Icon(Icons.Rounded.NotificationsOff, contentDescription = "Muted", tint = TextMuted, modifier = Modifier.size(14.dp))
                                    }
                                    if (convo.isGroup) {
                                        StatusPill("${convo.memberCount}", LocalNexVisualConfig.current.accentPreset.tertiary)
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = if (convo.isTyping) (convo.typingLabel ?: "typing...") else convo.subtitle,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontStyle = if (convo.isTyping) FontStyle.Italic else FontStyle.Normal
                                    ),
                                    color = if (convo.isTyping) primary else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (convo.unreadCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .widthIn(min = 22.dp)
                                                .height(22.dp)
                                                .clip(CircleShape)
                                                .background(primary)
                                                .padding(horizontal = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                if (convo.unreadCount > 9) "9+" else convo.unreadCount.toString(),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = DeepNavy
                                            )
                                        }
                                    }
                                    Text(convo.timestamp, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onTogglePin(convo.id) },
                                        modifier = Modifier.testTag("chat_pin_${convo.id}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.PushPin,
                                            contentDescription = if (convo.isPinned) "Unpin chat" else "Pin chat",
                                            tint = if (convo.isPinned) primary else TextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onToggleArchive(convo.id) },
                                        modifier = Modifier.testTag("chat_archive_${convo.id}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Archive,
                                            contentDescription = if (convo.isArchived) "Unarchive" else "Archive",
                                            tint = TextMuted,
                                            modifier = Modifier.size(18.dp)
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

    if (showNewDirect) {
        NewDirectChatDialog(
            directory = directory,
            onDismiss = { showNewDirect = false },
            onSelectPeer = onStartDirectChat
        )
    }

    if (showNewGroup) {
        NewGroupChatDialog(
            directory = directory,
            onDismiss = { showNewGroup = false },
            onCreate = onCreateGroupChat
        )
    }
}

@Composable
fun ChatDetailScreen(
    conversation: Conversation,
    allConversations: List<Conversation>,
    defaultTranslateLang: String,
    smartReplies: List<String>,
    smartRepliesLoading: Boolean,
    smartRepliesError: String?,
    summaryState: AiToolUiState,
    onBack: () -> Unit,
    onSendMessage: (text: String, replyTo: String?, isVoice: Boolean, voiceSec: Int, attachment: String?) -> Unit,
    onEditMessage: (messageId: String, newText: String) -> Unit,
    onDeleteMessage: (messageId: String) -> Unit,
    onToggleReaction: (messageId: String, emoji: String) -> Unit,
    onForwardMessage: (targetConvoId: String, text: String) -> Unit,
    onTogglePin: () -> Unit,
    onStartCall: (isVideo: Boolean) -> Unit,
    onGenerateSmartReplies: (String) -> Unit,
    onSummarizeChat: (String) -> Unit,
    onClearSummary: () -> Unit,
    onTranslateMessage: (messageId: String, text: String, lang: String) -> Unit,
    onTypingChanged: (Boolean) -> Unit = {},
    isPeerBlocked: Boolean = false,
    onToggleMute: () -> Unit = {},
    onToggleBlockPeer: () -> Unit = {},
    onReportConversation: (reason: String, details: String) -> Unit = { _, _ -> },
    onDeleteConversation: () -> Unit = {}
) {
    val visualConfig = LocalNexVisualConfig.current
    val primary = visualConfig.accentPreset.primary
    val secondary = visualConfig.accentPreset.secondary

    var inputText by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<String?>(null) }
    var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editBuffer by remember { mutableStateOf("") }
    var forwardingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showSearchBar by remember { mutableStateOf(false) }
    var messageSearchQuery by remember { mutableStateOf("") }
    var showChatOptions by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("Spam or unwanted messages") }
    var reportDetails by remember { mutableStateOf("") }
    var showDeleteConvoConfirm by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            onTypingChanged(false)
            onSendMessage("Shared an image attachment", replyTo, false, 0, "Photo attached")
            replyTo = null
        }
    }

    DisposableEffect(conversation.id) {
        onDispose { onTypingChanged(false) }
    }

    val visibleMessages = remember(conversation.messages, messageSearchQuery) {
        val q = messageSearchQuery.trim()
        if (q.isEmpty()) conversation.messages
        else conversation.messages.filter {
            it.text.contains(q, ignoreCase = true) ||
                it.senderName.contains(q, ignoreCase = true) ||
                (it.translatedText?.contains(q, ignoreCase = true) == true)
        }
    }
    val messageItems = remember(visibleMessages) {
        buildMessageTimeline(visibleMessages)
    }
    val totalListCount = messageItems.size + if (conversation.isTyping && messageSearchQuery.isBlank()) 1 else 0

    LaunchedEffect(totalListCount) {
        if (totalListCount > 0) {
            listState.animateScrollToItem(totalListCount - 1)
        }
    }

    val conversationSnippet = remember(conversation.messages) {
        conversation.messages.takeLast(8).joinToString("\n") { "${it.senderName}: ${it.text}" }
    }

    FuturisticBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
        ) {
            // Top Bar
            Surface(
                color = DeepNavy.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        onTypingChanged(false)
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    AvatarOrb(
                        initials = conversation.initials,
                        size = 40.dp,
                        primaryColor = Color(conversation.primaryColorHex),
                        secondaryColor = Color(conversation.secondaryColorHex),
                        isOnline = conversation.isOnline
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(conversation.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val statusText = when {
                            isPeerBlocked -> "Blocked"
                            conversation.isTyping -> conversation.typingLabel ?: "typing..."
                            conversation.isGroup -> "${conversation.memberCount} members · Real-time"
                            conversation.isOnline -> "Online now"
                            conversation.peerLastSeenAtMs > 0L -> formatLastSeen(conversation.peerLastSeenAtMs)
                            else -> "Offline"
                        }
                        val statusColor = when {
                            isPeerBlocked -> ErrorRose
                            conversation.isTyping -> primary
                            conversation.isGroup || conversation.isOnline -> OnlineGreen
                            else -> TextMuted
                        }
                        Text(
                            statusText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontStyle = if (conversation.isTyping) FontStyle.Italic else FontStyle.Normal
                            ),
                            color = statusColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onStartCall(false) },
                        modifier = Modifier.testTag("chat_detail_voice_call_button")
                    ) {
                        Icon(
                            Icons.Rounded.Call,
                            contentDescription = if (conversation.isGroup) "1:1 voice calls only" else "Voice call",
                            tint = if (conversation.isGroup) TextMuted else TextPrimary
                        )
                    }
                    IconButton(
                        onClick = { onStartCall(true) },
                        modifier = Modifier.testTag("chat_detail_video_call_button")
                    ) {
                        Icon(
                            Icons.Rounded.Videocam,
                            contentDescription = if (conversation.isGroup) "1:1 video calls only" else "Video call",
                            tint = if (conversation.isGroup) TextMuted else TextPrimary
                        )
                    }
                    IconButton(
                        onClick = { showChatOptions = true },
                        modifier = Modifier.testTag("chat_detail_options_button")
                    ) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Chat options", tint = TextPrimary)
                    }
                }
            }

            if (showSearchBar) {
                Surface(
                    color = DeepNavy.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, primary.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NexTextField(
                            value = messageSearchQuery,
                            onValueChange = { messageSearchQuery = it },
                            label = "Search messages in thread",
                            leadingIcon = Icons.Rounded.Search,
                            modifier = Modifier.weight(1f),
                            testTag = "chat_detail_search_input"
                        )
                        IconButton(
                            onClick = {
                                messageSearchQuery = ""
                                showSearchBar = false
                            }
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close search", tint = TextSecondary)
                        }
                    }
                }
            }

            // Live Gemini Summary card
            if (summaryState !is AiToolUiState.Idle) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    borderColor = primary.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = primary, modifier = Modifier.size(16.dp))
                            Text("Gemini Thread Summary", style = MaterialTheme.typography.labelLarge, color = primary)
                        }
                        IconButton(onClick = onClearSummary) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss summary", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    when (summaryState) {
                        is AiToolUiState.Loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = primary)
                            Text("Summarizing conversation...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        is AiToolUiState.Streaming -> Text(summaryState.text, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        is AiToolUiState.Success -> Text(summaryState.text, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        is AiToolUiState.Error -> Text(summaryState.message, style = MaterialTheme.typography.bodySmall, color = ErrorRose)
                        is AiToolUiState.Idle -> Unit
                    }
                }
            }

            // Message list
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                items(
                    items = messageItems,
                    key = { item ->
                        when (item) {
                            is TimelineEntry.DateHeader -> "date_${item.dayKey}"
                            is TimelineEntry.MessageRow -> item.message.id
                        }
                    }
                ) { entry ->
                    when (entry) {
                        is TimelineEntry.DateHeader -> {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.White.copy(alpha = 0.09f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                                ) {
                                    Text(
                                        text = entry.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        is TimelineEntry.MessageRow -> {
                            val msg = entry.message
                            val align = if (msg.isFromMe) Alignment.End else Alignment.Start
                            val radius = when (visualConfig.bubbleStyle) {
                                "Sharp Cyber" -> 8.dp
                                "Soft Card" -> 22.dp
                        else -> 18.dp
                    }
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = align) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 300.dp)
                                .clip(RoundedCornerShape(radius))
                                .background(
                                    if (msg.isFromMe) {
                                        Brush.linearGradient(
                                            listOf(primary.copy(alpha = 0.28f), secondary.copy(alpha = 0.34f))
                                        )
                                    } else {
                                        Brush.linearGradient(
                                            listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.08f))
                                        )
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (msg.isFromMe) primary.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.18f),
                                    RoundedCornerShape(radius)
                                )
                                .clickable { selectedMessage = msg }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Column {
                                if (!msg.isFromMe && conversation.isGroup) {
                                    Text(msg.senderName, style = MaterialTheme.typography.labelSmall, color = primary)
                                    Spacer(Modifier.height(2.dp))
                                }
                                if (msg.replyToText != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.White.copy(alpha = 0.09f))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            msg.replyToText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                }
                                if (msg.isVoiceNote) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Rounded.GraphicEq, contentDescription = "Voice note", tint = primary)
                                        Text("Voice note · 0:${msg.voiceDurationSec.toString().padStart(2, '0')}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                    }
                                    if (msg.text.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(msg.text, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                } else {
                                    Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                }
                                if (msg.translatedText != null) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Translated: ${msg.translatedText}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                        color = primary
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    if (msg.isEdited) {
                                        Text("edited", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    }
                                    Text(msg.timestamp, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    if (msg.isFromMe) {
                                        val receiptIcon = when {
                                            msg.isPending -> Icons.Rounded.Schedule
                                            msg.isRead -> Icons.Rounded.DoneAll
                                            else -> Icons.Rounded.Done
                                        }
                                        val receiptDesc = when {
                                            msg.isPending -> "Sending"
                                            msg.isRead -> "Read"
                                            else -> "Sent"
                                        }
                                        val receiptTint = when {
                                            msg.isRead -> primary
                                            else -> TextMuted
                                        }
                                        Icon(
                                            receiptIcon,
                                            contentDescription = receiptDesc,
                                            tint = receiptTint,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (msg.reactions.isNotEmpty()) {
                            Spacer(Modifier.height(2.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                            ) {
                                Text(
                                    msg.reactions.joinToString(" "),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                        }
                    }
                }
                if (conversation.isTyping) {
                    item(key = "typing_indicator") {
                        TypingIndicatorBubble(
                            label = conversation.typingLabel ?: "typing...",
                            primary = primary
                        )
                    }
                }
            }

            // Gemini Smart Replies strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { onGenerateSmartReplies(conversationSnippet) },
                    shape = RoundedCornerShape(50),
                    color = primary.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, primary.copy(alpha = 0.5f)),
                    modifier = Modifier.height(48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (smartRepliesLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = primary)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = primary, modifier = Modifier.size(16.dp))
                        }
                        Text("Smart Replies", style = MaterialTheme.typography.labelMedium, color = primary)
                    }
                }
                smartReplies.forEach { reply ->
                    Surface(
                        onClick = {
                            onSendMessage(reply, replyTo, false, 0, null)
                            replyTo = null
                        },
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Text(reply, style = MaterialTheme.typography.labelMedium, color = TextPrimary, maxLines = 1)
                        }
                    }
                }
                if (smartRepliesError != null) {
                    Text(smartRepliesError, style = MaterialTheme.typography.labelSmall, color = ErrorRose)
                }
            }

            if (replyTo != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null, tint = primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Replying to: $replyTo", style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    IconButton(onClick = { replyTo = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel reply", tint = TextMuted, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Composer
            Surface(
                color = DeepNavy.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = "Attach image", tint = TextSecondary)
                    }
                    NexTextField(
                        value = inputText,
                        onValueChange = {
                            inputText = it
                            onTypingChanged(it.isNotBlank())
                        },
                        label = "Message...",
                        modifier = Modifier.weight(1f),
                        testTag = "chat_message_input"
                    )
                    Spacer(Modifier.width(4.dp))
                    if (inputText.isBlank()) {
                        IconButton(onClick = {
                            onTypingChanged(false)
                            onSendMessage("Voice clip preview", replyTo, true, 9, null)
                            replyTo = null
                        }) {
                            Icon(Icons.Rounded.Mic, contentDescription = "Send voice note preview", tint = primary)
                        }
                    } else {
                        Surface(
                            onClick = {
                                onTypingChanged(false)
                                onSendMessage(inputText, replyTo, false, 0, null)
                                inputText = ""
                                replyTo = null
                            },
                            shape = CircleShape,
                            color = primary,
                            modifier = Modifier.size(48.dp).testTag("chat_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send message", tint = DeepNavy, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // Message Action Dialog (Reply / React / Translate / Forward / Edit / Delete)
    selectedMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { selectedMessage = null },
            containerColor = DeepNavyElevated,
            title = { Text("Message Actions", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(msg.text, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("❤️", "🔥", "👍", "✨", "😂").forEach { emoji ->
                            Surface(
                                onClick = {
                                    onToggleReaction(msg.id, emoji)
                                    selectedMessage = null
                                },
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.12f),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) { Text(emoji) }
                            }
                        }
                    }
                    ActionRow("Reply", Icons.AutoMirrored.Rounded.Reply) {
                        replyTo = msg.text
                        selectedMessage = null
                    }
                    ActionRow("Translate ($defaultTranslateLang · Gemini)", Icons.Rounded.Translate) {
                        onTranslateMessage(msg.id, msg.text, defaultTranslateLang)
                        selectedMessage = null
                    }
                    ActionRow("Forward", Icons.AutoMirrored.Rounded.Forward) {
                        forwardingMessage = msg
                        selectedMessage = null
                    }
                    if (msg.isFromMe) {
                        ActionRow("Edit Message", Icons.Rounded.Edit) {
                            editBuffer = msg.text
                            editingMessage = msg
                            selectedMessage = null
                        }
                        ActionRow("Delete Message", Icons.Rounded.DeleteOutline, tint = ErrorRose) {
                            onDeleteMessage(msg.id)
                            selectedMessage = null
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedMessage = null }) { Text("Close", color = primary) }
            }
        )
    }

    editingMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            containerColor = DeepNavyElevated,
            title = { Text("Edit Message", color = TextPrimary) },
            text = {
                NexTextField(value = editBuffer, onValueChange = { editBuffer = it }, label = "Updated text", singleLine = false, maxLines = 3)
            },
            confirmButton = {
                TextButton(onClick = {
                    onEditMessage(msg.id, editBuffer)
                    editingMessage = null
                }) { Text("Save", color = primary) }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    forwardingMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { forwardingMessage = null },
            containerColor = DeepNavyElevated,
            title = { Text("Forward To...", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    allConversations.filterNot { it.id == conversation.id }.forEach { target ->
                        ActionRow(target.title, Icons.AutoMirrored.Rounded.Send) {
                            onForwardMessage(target.id, msg.text)
                            forwardingMessage = null
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { forwardingMessage = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (showChatOptions) {
        AlertDialog(
            onDismissRequest = { showChatOptions = false },
            containerColor = DeepNavyElevated,
            title = { Text("Chat Options", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionRow("Search Messages", Icons.Rounded.Search) {
                        showSearchBar = true
                        showChatOptions = false
                    }
                    ActionRow("Summarize with Gemini", Icons.Rounded.Summarize, tint = primary) {
                        onSummarizeChat(conversationSnippet)
                        showChatOptions = false
                    }
                    ActionRow(if (conversation.isPinned) "Unpin Chat" else "Pin Chat", Icons.Rounded.PushPin) {
                        onTogglePin()
                        showChatOptions = false
                    }
                    ActionRow(
                        if (conversation.isMuted) "Unmute Notifications" else "Mute Notifications",
                        if (conversation.isMuted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff
                    ) {
                        onToggleMute()
                        showChatOptions = false
                    }
                    if (!conversation.isGroup) {
                        ActionRow(
                            if (isPeerBlocked) "Unblock User" else "Block User",
                            Icons.Rounded.Block,
                            tint = ErrorRose
                        ) {
                            onToggleBlockPeer()
                            showChatOptions = false
                        }
                    }
                    ActionRow("Report Conversation", Icons.Rounded.Flag, tint = ErrorRose) {
                        showChatOptions = false
                        showReportDialog = true
                    }
                    ActionRow("Delete Conversation", Icons.Rounded.DeleteOutline, tint = ErrorRose) {
                        showChatOptions = false
                        showDeleteConvoConfirm = true
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showChatOptions = false }) { Text("Close", color = primary) }
            }
        )
    }

    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = DeepNavyElevated,
            title = { Text("Report Conversation", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Reports are submitted to NEXCHAT safety review in Cloud Firestore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    NexTextField(
                        value = reportReason,
                        onValueChange = { reportReason = it },
                        label = "Reason"
                    )
                    NexTextField(
                        value = reportDetails,
                        onValueChange = { reportDetails = it },
                        label = "Optional details",
                        singleLine = false,
                        maxLines = 3
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onReportConversation(reportReason, reportDetails)
                    reportDetails = ""
                    showReportDialog = false
                }) { Text("Submit Report", color = ErrorRose) }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (showDeleteConvoConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConvoConfirm = false },
            containerColor = DeepNavyElevated,
            title = { Text("Delete Conversation?", color = TextPrimary) },
            text = {
                Text(
                    "Only the conversation creator can permanently delete this thread document from Cloud Firestore.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConvoConfirm = false
                    onDeleteConversation()
                }) { Text("Delete", color = ErrorRose) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConvoConfirm = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun ActionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color = TextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = tint)
    }
}

private sealed interface TimelineEntry {
    data class DateHeader(val dayKey: String, val label: String) : TimelineEntry
    data class MessageRow(val message: ChatMessage) : TimelineEntry
}

private fun buildMessageTimeline(messages: List<ChatMessage>): List<TimelineEntry> {
    if (messages.isEmpty()) return emptyList()
    val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    val displayFmt = SimpleDateFormat("MMM d", Locale.getDefault())
    val nowCal = Calendar.getInstance()
    val todayKey = dayFmt.format(nowCal.time)
    nowCal.add(Calendar.DAY_OF_YEAR, -1)
    val yesterdayKey = dayFmt.format(nowCal.time)

    val result = mutableListOf<TimelineEntry>()
    var lastDayKey: String? = null
    for (msg in messages) {
        val ts = if (msg.createdAtMs > 0L) msg.createdAtMs else System.currentTimeMillis()
        val key = dayFmt.format(Date(ts))
        if (key != lastDayKey) {
            val label = when (key) {
                todayKey -> "Today"
                yesterdayKey -> "Yesterday"
                else -> displayFmt.format(Date(ts))
            }
            result.add(TimelineEntry.DateHeader(dayKey = key, label = label))
            lastDayKey = key
        }
        result.add(TimelineEntry.MessageRow(msg))
    }
    return result
}

@Composable
private fun TypingIndicatorBubble(label: String, primary: Color) {
    val transition = rememberInfiniteTransition(label = "typingDots")
    val d1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "d1"
    )
    val d2 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 150), RepeatMode.Reverse),
        label = "d2"
    )
    val d3 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 300), RepeatMode.Reverse),
        label = "d3"
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(Modifier.size(7.dp).alpha(d1).clip(CircleShape).background(primary))
                Box(Modifier.size(7.dp).alpha(d2).clip(CircleShape).background(primary))
                Box(Modifier.size(7.dp).alpha(d3).clip(CircleShape).background(primary))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                    color = TextSecondary
                )
            }
        }
    }
}
