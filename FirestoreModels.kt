package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class UserAccountDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String? = null,
    val displayName: String = "",
    val username: String = "",
    val email: String? = null,
    val bio: String? = null,
    val dateOfBirth: String? = null,
    val photoUrl: String? = null,
    val onboardingCompleted: Boolean = false,
    val activeSettingsProfileId: String? = null,
    val accentPresetId: String? = null,
    val gradientPresetId: String? = null,
    val fontOptionId: String? = null,
    val fontScale: Double? = null,
    val glassAlpha: Double? = null,
    val neonGlowIntensity: Double? = null,
    val cornerRadiusDp: Double? = null,
    val bubbleStyle: String? = null,
    val navBarStyle: String? = null,
    val wallpaperStyle: String? = null,
    val animationsEnabled: Boolean = true,
    val appIconStyle: String? = null,
    val notificationSound: String? = null,
    val toggles: Map<String, Boolean> = emptyMap(),
    val choices: Map<String, String> = emptyMap(),
    val sliders: Map<String, Double> = emptyMap(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectoryEntryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val bio: String? = null,
    val online: Boolean = true,
    val lastSeenAtMs: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConversationDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val initials: String? = null,
    val conversationType: String = "direct",
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: List<String> = emptyList(),
    val lastMessage: String? = null,
    val lastSenderId: String? = null,
    val pinnedBy: List<String> = emptyList(),
    val archivedBy: List<String> = emptyList(),
    val mutedBy: List<String> = emptyList(),
    val lastReadAtMsBy: Map<String, Long> = emptyMap(),
    val unreadCountBy: Map<String, Long> = emptyMap(),
    val typingBy: Map<String, Long> = emptyMap(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MessageDoc(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val text: String = "",
    val replyToText: String? = null,
    val translatedText: String? = null,
    val attachmentLabel: String? = null,
    val voiceNote: Boolean = false,
    val voiceDurationSec: Long = 0L,
    val edited: Boolean = false,
    val reactions: List<String> = emptyList(),
    val readBy: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallLogDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val peerName: String = "",
    val peerInitials: String? = null,
    val peerUid: String? = null,
    val direction: String = "OUTGOING",
    val video: Boolean = false,
    val group: Boolean = false,
    val durationLabel: String = "00:00",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityDoc(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val name: String = "",
    val category: String = "General",
    val communityType: String = "Public Group",
    val visibility: String = "public",
    val description: String = "",
    val memberUids: List<String> = emptyList(),
    val adminNames: List<String> = emptyList(),
    val memberCount: Long = 1L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryDoc(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorInitials: String = "NX",
    val text: String = "",
    val emoji: String = "✨",
    val backgroundPresetId: String = "cyber",
    val privacy: String = "Everyone",
    val visibility: String = "public",
    val allowedViewerUids: List<String> = emptyList(),
    val reactions: Map<String, Long> = emptyMap(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiThreadDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val botId: String = "",
    val botName: String = "",
    val role: String = "user",
    val text: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallSessionDoc(
    @DocumentId val id: String = "",
    val channelName: String = "",
    val callerUid: String = "",
    val callerName: String = "",
    val callerInitials: String? = null,
    val calleeUid: String = "",
    val calleeName: String = "",
    val calleeInitials: String? = null,
    val video: Boolean = false,
    val status: String = "ringing",
    val participantUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FcmTokenDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val token: String = "",
    val platform: String = "android",
    val updatedAt: Timestamp? = null
)
