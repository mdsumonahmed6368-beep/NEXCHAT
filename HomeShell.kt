package com.example.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.FuturisticBackdrop
import com.example.ui.theme.LocalNexVisualConfig
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

enum class HomeTab(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CHATS("chats", "Chats", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    CALLS("calls", "Calls", Icons.Rounded.Call, Icons.Outlined.Call),
    COMMUNITIES("communities", "Groups", Icons.Rounded.Groups, Icons.Outlined.Groups),
    STORIES("stories", "Stories", Icons.Rounded.AutoStories, Icons.Outlined.AutoStories),
    PROFILE("profile", "Profile", Icons.Rounded.Person, Icons.Outlined.Person)
}

@Composable
fun HomeShell(
    selectedTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit,
    unreadChatsCount: Int,
    missedCallsCount: Int,
    content: @Composable (Modifier) -> Unit
) {
    val visualConfig = LocalNexVisualConfig.current
    val primary = visualConfig.accentPreset.primary
    val secondary = visualConfig.accentPreset.secondary

    FuturisticBackdrop {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val useRail = maxWidth >= 720.dp

            if (useRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        containerColor = Color.White.copy(alpha = 0.06f),
                        contentColor = TextPrimary,
                        modifier = Modifier
                            .fillMaxHeight()
                            .border(1.dp, Color.White.copy(alpha = 0.14f))
                    ) {
                        Spacer(Modifier.height(16.dp))
                        HomeTab.entries.forEach { tab ->
                            val selected = tab == selectedTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onSelectTab(tab) },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        badge = when (tab) {
                                            HomeTab.CHATS -> unreadChatsCount
                                            HomeTab.CALLS -> missedCallsCount
                                            else -> 0
                                        }
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = primary,
                                    selectedTextColor = primary,
                                    indicatorColor = primary.copy(alpha = 0.18f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag("nav_${tab.id}")
                            )
                        }
                    }
                    content(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    content(Modifier.fillMaxSize().padding(bottom = 86.dp))

                    val isFloating = visualConfig.navBarStyle != "Edge Dock"
                    val dockShape = if (isFloating) RoundedCornerShape(26.dp) else RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                    val outerPadding = if (isFloating) 12.dp else 0.dp

                    Surface(
                        shape = dockShape,
                        color = DeepNavy.copy(alpha = 0.84f),
                        border = BorderStroke(
                            1.dp,
                            Brush.horizontalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.22f),
                                    primary.copy(alpha = 0.35f),
                                    secondary.copy(alpha = 0.35f)
                                )
                            )
                        ),
                        shadowElevation = 12.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = outerPadding, vertical = if (isFloating) 8.dp else 0.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HomeTab.entries.forEach { tab ->
                                val selected = tab == selectedTab
                                val badge = when (tab) {
                                    HomeTab.CHATS -> unreadChatsCount
                                    HomeTab.CALLS -> missedCallsCount
                                    else -> 0
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(
                                            if (selected) primary.copy(alpha = 0.16f) else Color.Transparent
                                        )
                                        .clickable { onSelectTab(tab) }
                                        .padding(vertical = 8.dp)
                                        .testTag("nav_${tab.id}"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    TabIconWithBadge(tab = tab, selected = selected, badge = badge)
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) primary else TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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

@Composable
private fun TabIconWithBadge(tab: HomeTab, selected: Boolean, badge: Int) {
    val primary = LocalNexVisualConfig.current.accentPreset.primary
    Box(modifier = Modifier.size(26.dp), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = tab.label,
            tint = if (selected) primary else TextMuted,
            modifier = Modifier.size(22.dp)
        )
        if (badge > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (badge > 9) "9+" else badge.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = DeepNavy,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
