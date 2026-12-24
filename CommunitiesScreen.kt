package com.example.ui.screens.home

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.data.model.CommunityItem
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.DeepNavyElevated
import com.example.ui.theme.GlassCard
import com.example.ui.theme.LocalNexVisualConfig
import com.example.ui.theme.NexTextField
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.StatusPill
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CommunitiesScreen(
    communities: List<CommunityItem>,
    onToggleJoin: (String) -> Unit,
    onCreateCommunity: (name: String, category: String, type: String, description: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var selectedCommunity by remember { mutableStateOf<CommunityItem?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val primary = LocalNexVisualConfig.current.accentPreset.primary
    val secondary = LocalNexVisualConfig.current.accentPreset.secondary

    val filtered = remember(communities, search, filter) {
        communities
            .filter { item ->
                when (filter) {
                    "Joined" -> item.isJoined
                    "Public" -> item.type == "Public Group"
                    "Channels" -> item.type == "Channel"
                    "Private" -> item.type == "Private Group"
                    else -> true
                }
            }
            .filter { item ->
                search.isBlank() ||
                    item.name.contains(search, ignoreCase = true) ||
                    item.category.contains(search, ignoreCase = true)
            }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 18.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Communities", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                    Text("Live groups, private vaults & channels", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusPill("LIVE", OnlineGreen)
                    IconButton(onClick = { showCreateDialog = true }, modifier = Modifier.testTag("communities_create_button")) {
                        Icon(Icons.Rounded.Add, contentDescription = "Create community", tint = primary)
                    }
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 7.5f)
                    .clip(RoundedCornerShape(22.dp))
                    .border(
                        1.dp,
                        Brush.linearGradient(listOf(primary.copy(alpha = 0.5f), secondary.copy(alpha = 0.5f))),
                        RoundedCornerShape(22.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_community_banner),
                    contentDescription = stringResource(R.string.cd_community_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0A1128))))
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Text("Global Spaces & Channels", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                    Text("Create public groups, channels, or invite-only vaults synced in real time.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }

        item {
            NexTextField(
                value = search,
                onValueChange = { search = it },
                label = "Search groups & channels",
                leadingIcon = Icons.Rounded.Search
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("All", "Joined", "Public", "Channels", "Private").forEach { tab ->
                    FilterChip(
                        selected = filter == tab,
                        onClick = { filter = tab },
                        label = { Text(tab) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primary.copy(alpha = 0.2f),
                            selectedLabelColor = primary
                        )
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("No communities found yet.", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                        TextButton(onClick = { showCreateDialog = true }) {
                            Text("Create the first community", color = primary)
                        }
                    }
                }
            }
        }

        items(filtered, key = { it.id }) { item ->
            val icon = when (item.type) {
                "Channel" -> Icons.Rounded.Campaign
                "Private Group" -> Icons.Rounded.Lock
                else -> Icons.Rounded.Public
            }
            val itemAccent = Color(item.primaryColorHex)

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { selectedCommunity = item }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(itemAccent.copy(alpha = 0.16f))
                            .border(1.dp, itemAccent.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = item.type, tint = itemAccent, modifier = Modifier.size(24.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                        Spacer(Modifier.height(2.dp))
                        Text("${item.type} · ${item.memberCount} members", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Spacer(Modifier.height(4.dp))
                        Text(item.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 2)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(item.category.uppercase(), Color(item.secondaryColorHex))
                    Surface(
                        onClick = { onToggleJoin(item.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (item.isJoined) Color.White.copy(alpha = 0.10f) else primary,
                        border = BorderStroke(1.dp, if (item.isJoined) Color.White.copy(alpha = 0.25f) else primary),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (item.isJoined) "Joined" else "Join",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (item.isJoined) OnlineGreen else DeepNavy
                            )
                        }
                    }
                }
            }
        }
    }

    selectedCommunity?.let { item ->
        val liveItem = communities.firstOrNull { it.id == item.id } ?: item
        AlertDialog(
            onDismissRequest = { selectedCommunity = null },
            containerColor = DeepNavyElevated,
            title = { Text(liveItem.name, color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill("${liveItem.type} · ${liveItem.memberCount} members", Color(liveItem.primaryColorHex))
                    Text(liveItem.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
                        Text("Admins: ${liveItem.admins.joinToString(", ").ifBlank { "Creator" }}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onToggleJoin(liveItem.id)
                    selectedCommunity = null
                }) {
                    Text(if (liveItem.isJoined) "Leave" else "Join", color = primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedCommunity = null }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Community") }
        var description by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("Public Group") }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = DeepNavyElevated,
            title = { Text("Create Community", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NexTextField(value = name, onValueChange = { name = it }, label = "Community name")
                    NexTextField(value = category, onValueChange = { category = it }, label = "Category (Design, Tech, etc.)")
                    NexTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = "Description",
                        singleLine = false,
                        maxLines = 3
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Public Group", "Channel", "Private Group").forEach { option ->
                            FilterChip(
                                selected = type == option,
                                onClick = { type = option },
                                label = { Text(option) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreateCommunity(name, category, type, description)
                        showCreateDialog = false
                    },
                    enabled = name.trim().isNotEmpty()
                ) {
                    Text("Publish", color = if (name.trim().isNotEmpty()) primary else TextMuted)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}
