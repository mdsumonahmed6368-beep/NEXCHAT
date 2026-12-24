package com.example.ui.screens.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AiBotProfile
import com.example.data.model.NexPresets
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.FuturisticBackdrop
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LocalNexVisualConfig
import com.example.ui.theme.NeonPrimaryButton
import com.example.ui.theme.NexTextField
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.StatusPill
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AiChatBubble
import com.example.ui.viewmodel.AiToolUiState

@Composable
fun AiStudioScreen(
    selectedBot: AiBotProfile,
    messages: List<AiChatBubble>,
    assistantState: AiToolUiState,
    toolState: AiToolUiState,
    defaultTranslateLang: String,
    defaultTone: String,
    onBack: () -> Unit,
    onSelectBot: (AiBotProfile) -> Unit,
    onClearChat: () -> Unit,
    onSendMessage: (String) -> Unit,
    onRunTool: (tool: String, input: String, target: String) -> Unit
) {
    var mode by remember { mutableStateOf("Assistant & Bots") }
    var chatInput by remember { mutableStateOf("") }
    var selectedTool by remember { mutableStateOf("Translate") }
    var toolInput by remember { mutableStateOf("") }
    var toolTarget by remember(defaultTranslateLang, defaultTone, selectedTool) {
        mutableStateOf(
            when (selectedTool) {
                "Translate" -> defaultTranslateLang
                "Rewrite" -> defaultTone
                else -> ""
            }
        )
    }

    val primary = LocalNexVisualConfig.current.accentPreset.primary
    val secondary = LocalNexVisualConfig.current.accentPreset.secondary
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, assistantState) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    FuturisticBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Image(
                    painter = painterResource(id = R.drawable.img_ai_assistant_orb),
                    contentDescription = stringResource(R.string.cd_ai_orb),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .border(1.dp, primary.copy(alpha = 0.65f), CircleShape)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Gemini AI Studio", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                    Text("Firebase AI Logic · No API key needed", style = MaterialTheme.typography.labelSmall, color = OnlineGreen)
                }
                if (mode == "Assistant & Bots") {
                    IconButton(onClick = onClearChat) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear chat", tint = TextSecondary)
                    }
                }
            }

            // Mode switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Assistant & Bots", "Quick AI Tools").forEach { tab ->
                    FilterChip(
                        selected = mode == tab,
                        onClick = { mode = tab },
                        label = { Text(tab) },
                        leadingIcon = if (tab == "Assistant & Bots") {
                            { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primary.copy(alpha = 0.22f),
                            selectedLabelColor = primary,
                            selectedLeadingIconColor = primary
                        )
                    )
                }
            }

            if (mode == "Assistant & Bots") {
                // Bot selector strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NexPresets.aiBots.forEach { bot ->
                        val active = bot.id == selectedBot.id
                        GlassCard(
                            modifier = Modifier.width(168.dp),
                            borderColor = if (active) primary else Color.White.copy(alpha = 0.16f),
                            contentPadding = PaddingValues(10.dp),
                            onClick = { onSelectBot(bot) }
                        ) {
                            Text(bot.name, style = MaterialTheme.typography.labelLarge, color = if (active) primary else TextPrimary, maxLines = 1)
                            Text(bot.role, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
                        }
                    }
                }

                // Sample prompt quick pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { chatInput = selectedBot.samplePrompt },
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                    ) {
                        Text(
                            text = "Try sample prompt",
                            style = MaterialTheme.typography.labelSmall,
                            color = primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                // Chat thread
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 10.dp)
                ) {
                    items(messages, key = { it.id }) { bubble ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (bubble.isUser) Alignment.End else Alignment.Start
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 310.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        if (bubble.isUser) {
                                            Brush.linearGradient(listOf(primary.copy(alpha = 0.3f), secondary.copy(alpha = 0.35f)))
                                        } else {
                                            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.08f)))
                                        }
                                    )
                                    .border(
                                        1.dp,
                                        if (bubble.isUser) primary.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.18f),
                                        RoundedCornerShape(18.dp)
                                    )
                                    .padding(12.dp)
                            ) {
                                Column {
                                    if (!bubble.isUser) {
                                        Text(bubble.botName, style = MaterialTheme.typography.labelSmall, color = primary)
                                        Spacer(Modifier.height(2.dp))
                                    }
                                    Text(bubble.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                }
                            }
                        }
                    }
                    if (assistantState is AiToolUiState.Loading) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = primary)
                                Text("${selectedBot.name} is thinking...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                    if (assistantState is AiToolUiState.Error) {
                        item {
                            GlassCard(borderColor = ErrorRose.copy(alpha = 0.55f)) {
                                Text("Error: ${assistantState.message}", style = MaterialTheme.typography.bodySmall, color = ErrorRose)
                            }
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
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NexTextField(
                            value = chatInput,
                            onValueChange = { chatInput = it },
                            label = "Ask ${selectedBot.name}...",
                            modifier = Modifier.weight(1f),
                            testTag = "ai_chat_input"
                        )
                        Surface(
                            onClick = {
                                if (chatInput.isNotBlank()) {
                                    onSendMessage(chatInput)
                                    chatInput = ""
                                }
                            },
                            shape = CircleShape,
                            color = primary,
                            modifier = Modifier.size(48.dp).testTag("ai_chat_send")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send to Gemini", tint = DeepNavy, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            } else {
                // Quick AI Tools panel
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val tools = listOf(
                            "Translate" to Icons.Rounded.Translate,
                            "Rewrite" to Icons.Rounded.EditNote,
                            "Summarize" to Icons.Rounded.Summarize,
                            "AI Search" to Icons.Rounded.Search
                        )
                        tools.forEach { (name, icon) ->
                            FilterChip(
                                selected = selectedTool == name,
                                onClick = { selectedTool = name },
                                label = { Text(name) },
                                leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = secondary.copy(alpha = 0.25f),
                                    selectedLabelColor = TextPrimary,
                                    selectedLeadingIconColor = primary
                                )
                            )
                        }
                    }

                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            NexTextField(
                                value = toolInput,
                                onValueChange = { toolInput = it },
                                label = when (selectedTool) {
                                    "Translate" -> "Message to translate"
                                    "Rewrite" -> "Draft message to rewrite"
                                    "Summarize" -> "Paste chat notes to summarize"
                                    else -> "Describe what you're searching for"
                                },
                                singleLine = false,
                                maxLines = 5,
                                testTag = "ai_tool_input"
                            )
                            if (selectedTool == "Translate" || selectedTool == "Rewrite") {
                                NexTextField(
                                    value = toolTarget,
                                    onValueChange = { toolTarget = it },
                                    label = if (selectedTool == "Translate") "Target language" else "Desired tone"
                                )
                            }
                            NeonPrimaryButton(
                                text = "Run $selectedTool with Gemini",
                                onClick = { onRunTool(selectedTool, toolInput, toolTarget) },
                                leadingIcon = Icons.Rounded.AutoAwesome,
                                loading = toolState is AiToolUiState.Loading,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "ai_tool_run_button"
                            )
                        }
                    }

                    when (toolState) {
                        is AiToolUiState.Streaming -> GlassCard(borderColor = primary.copy(alpha = 0.5f)) {
                            StatusPill("STREAMING", primary)
                            Spacer(Modifier.height(8.dp))
                            Text(toolState.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                        is AiToolUiState.Success -> GlassCard(borderColor = OnlineGreen.copy(alpha = 0.5f)) {
                            StatusPill("GEMINI OUTPUT", OnlineGreen)
                            Spacer(Modifier.height(8.dp))
                            Text(toolState.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                        is AiToolUiState.Error -> GlassCard(borderColor = ErrorRose.copy(alpha = 0.55f)) {
                            Text(toolState.message, style = MaterialTheme.typography.bodySmall, color = ErrorRose)
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}
