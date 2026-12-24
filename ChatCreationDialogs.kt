package com.example.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DirectoryUser
import com.example.ui.theme.AvatarOrb
import com.example.ui.theme.DeepNavyElevated
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LocalNexVisualConfig
import com.example.ui.theme.NexTextField
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun NewDirectChatDialog(
    directory: List<DirectoryUser>,
    onDismiss: () -> Unit,
    onSelectPeer: (DirectoryUser) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val primary = LocalNexVisualConfig.current.accentPreset.primary
    val filtered = remember(directory, query) {
        directory.filter { user ->
            query.isBlank() ||
                user.displayName.contains(query, ignoreCase = true) ||
                user.username.contains(query, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepNavyElevated,
        title = { Text("Start New Chat", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NexTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = "Search NEXCHAT directory",
                    leadingIcon = Icons.Rounded.Search,
                    testTag = "directory_search_input"
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = if (directory.isEmpty()) {
                            "No other users have signed in yet. Invite a friend to NEXCHAT to message them live!"
                        } else {
                            "No users match \"$query\"."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.userId }) { user ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(10.dp),
                                onClick = {
                                    onSelectPeer(user)
                                    onDismiss()
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AvatarOrb(
                                        initials = user.initials,
                                        size = 40.dp,
                                        primaryColor = primary,
                                        isOnline = user.isOnline
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            user.displayName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = TextPrimary
                                        )
                                        Text(user.username, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = primary) }
        }
    )
}

@Composable
fun NewGroupChatDialog(
    directory: List<DirectoryUser>,
    onDismiss: () -> Unit,
    onCreate: (title: String, members: List<DirectoryUser>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateListOf<String>() }
    val primary = LocalNexVisualConfig.current.accentPreset.primary

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepNavyElevated,
        title = { Text("Create Group Chat", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NexTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Group name",
                    testTag = "new_group_title_input"
                )
                Text("Add Members (${selectedIds.size} selected)", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                if (directory.isEmpty()) {
                    Text(
                        "You can create the group now and members can join as they sign in.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(directory, key = { it.userId }) { user ->
                            val isSelected = user.userId in selectedIds
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(10.dp),
                                borderColor = if (isSelected) primary else null,
                                onClick = {
                                    if (isSelected) selectedIds.remove(user.userId)
                                    else selectedIds.add(user.userId)
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AvatarOrb(initials = user.initials, size = 36.dp, primaryColor = primary)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(user.displayName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                        Text(user.username, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    if (isSelected) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = OnlineGreen)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val chosen = directory.filter { it.userId in selectedIds }
                    onCreate(title.ifBlank { "New Group" }, chosen)
                    onDismiss()
                },
                enabled = title.trim().isNotEmpty()
            ) {
                Text("Create", color = if (title.trim().isNotEmpty()) primary else TextMuted)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}
