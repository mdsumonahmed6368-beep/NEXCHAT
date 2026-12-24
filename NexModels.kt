package com.example.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class DirectoryUser(
    val userId: String,
    val displayName: String,
    val username: String,
    val bio: String = "",
    val isOnline: Boolean = true,
    val lastSeenAtMs: Long = 0L
) {
    val initials: String
        get() = displayName.split(" ")
            .mapNotNull { it.firstOrNull()?.uppercaseChar()?.toString() }
            .joinToString("")
            .take(2)
            .ifBlank { "NX" }
}

@Immutable
data class UserProfile(
    val userId: String = "",
    val fullName: String = "",
    val displayName: String = "",
    val username: String = "",
    val email: String = "",
    val bio: String = "",
    val dateOfBirth: String = "",
    val photoUri: String? = null,
    val accentHex: Long = 0xFF00E5FF
)

@Immutable
data class StatusPost(
    val id: String,
    val authorId: String = "",
    val authorName: String,
    val initials: String,
    val text: String,
    val emoji: String = "✨",
    val backgroundPresetId: String = "cyber",
    val imageUri: String? = null,
    val privacy: String = "Everyone",
    val timestampLabel: String = "Just now",
    val createdAtMs: Long = 0L,
    val isMine: Boolean = false,
    val isViewed: Boolean = false,
    val reactions: Map<String, Int> = emptyMap(),
    val primaryColorHex: Long = 0xFF00E5FF,
    val secondaryColorHex: Long = 0xFF7C4DFF
)

@Immutable
data class ChatMessage(
    val id: String,
    val senderId: String = "",
    val senderName: String,
    val text: String,
    val timestamp: String,
    val createdAtMs: Long = 0L,
    val isFromMe: Boolean,
    val isRead: Boolean = false,
    val isPending: Boolean = false,
    val readBy: List<String> = emptyList(),
    val isEdited: Boolean = false,
    val isVoiceNote: Boolean = false,
    val voiceDurationSec: Int = 0,
    val attachmentLabel: String? = null,
    val replyToText: String? = null,
    val reactions: List<String> = emptyList(),
    val translatedText: String? = null
)

@Immutable
data class Conversation(
    val id: String,
    val title: String,
    val initials: String,
    val subtitle: String,
    val timestamp: String,
    val updatedAtMs: Long = 0L,
    val lastSenderId: String? = null,
    val lastReadAtMs: Long = 0L,
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: List<String> = emptyList(),
    val unreadCount: Int = 0,
    val isOnline: Boolean = false,
    val peerLastSeenAtMs: Long = 0L,
    val isTyping: Boolean = false,
    val typingLabel: String? = null,
    val isGroup: Boolean = false,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isMuted: Boolean = false,
    val memberCount: Int = 2,
    val primaryColorHex: Long = 0xFF00E5FF,
    val secondaryColorHex: Long = 0xFF7C4DFF,
    val messages: List<ChatMessage> = emptyList()
)

@Immutable
enum class CallDirection { INCOMING, OUTGOING, MISSED }

@Immutable
data class CallRecord(
    val id: String,
    val name: String,
    val initials: String,
    val peerUid: String? = null,
    val direction: CallDirection,
    val isVideo: Boolean,
    val isGroup: Boolean = false,
    val durationLabel: String,
    val timestampLabel: String,
    val createdAtMs: Long = 0L,
    val primaryColorHex: Long = 0xFF00E5FF,
    val secondaryColorHex: Long = 0xFF7C4DFF
)

@Immutable
data class CommunityItem(
    val id: String,
    val creatorId: String = "",
    val name: String,
    val category: String,
    val type: String, // "Public Group", "Private Group", "Channel"
    val visibility: String = "public",
    val description: String,
    val memberCount: Int,
    val memberUids: List<String> = emptyList(),
    val admins: List<String>,
    val isJoined: Boolean = false,
    val createdAtMs: Long = 0L,
    val primaryColorHex: Long = 0xFF00E5FF,
    val secondaryColorHex: Long = 0xFF7C4DFF
)

@Immutable
data class AiBotProfile(
    val id: String,
    val name: String,
    val role: String,
    val description: String,
    val systemInstruction: String,
    val samplePrompt: String
)

@Immutable
data class ActiveCallState(
    val sessionId: String? = null,
    val channelName: String,
    val name: String,
    val initials: String,
    val peerUid: String? = null,
    val isVideo: Boolean,
    val isIncoming: Boolean,
    val isMuted: Boolean = false,
    val isSpeaker: Boolean = true,
    val isCameraOff: Boolean = false,
    val isConnected: Boolean = false,
    val peerAnswered: Boolean = false,
    val statusLabel: String = "Connecting...",
    val elapsedSeconds: Int = 0
)

@Immutable
enum class SettingValueStatus(val badge: String) {
    LOCAL("CLOUD"),
    PREVIEW("PREVIEW"),
    BACKEND("LIVE AI")
}

@Immutable
data class SettingsProfilePreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val accentId: String,
    val gradientId: String,
    val glow: Float,
    val animations: Boolean,
    val dndEnabled: Boolean
)
