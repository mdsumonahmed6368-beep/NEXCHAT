package com.example.data.firebase

import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.DirectoryUser
import com.example.data.model.UserProfile
import com.example.data.repository.PersistedAppState
import com.example.data.repository.defaultChoices
import com.example.data.repository.defaultSliders
import com.example.data.repository.defaultToggles
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.GradientPreset
import com.example.ui.theme.NexFontOption
import com.example.ui.theme.NexVisualConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val USERNAME_REGEX = Regex("^[a-zA-Z0-9_]{3,24}$")

internal fun formatRelativeTime(ms: Long): String {
    if (ms <= 0L) return "Just now"
    val diffSec = ((System.currentTimeMillis() - ms) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "Now"
        diffSec < 3600 -> "${diffSec / 60}m"
        diffSec < 86400 -> "${diffSec / 3600}h"
        diffSec < 604800 -> "${diffSec / 86400}d"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(ms))
    }
}

internal fun formatLastSeen(ms: Long): String {
    if (ms <= 0L) return "Offline"
    val diffSec = ((System.currentTimeMillis() - ms) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "Last seen just now"
        diffSec < 3600 -> "Last seen ${diffSec / 60}m ago"
        diffSec < 86400 -> "Last seen ${diffSec / 3600}h ago"
        diffSec < 604800 -> "Last seen ${diffSec / 86400}d ago"
        else -> "Last seen ${SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(ms))}"
    }
}

internal fun formatShortClock(ms: Long): String {
    if (ms <= 0L) return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))
}

internal fun initialsFor(name: String): String =
    name.split(" ")
        .mapNotNull { it.firstOrNull()?.uppercaseChar()?.toString() }
        .joinToString("")
        .take(2)
        .ifBlank { "NX" }

internal fun colorPairFor(seed: String): Pair<Long, Long> {
    val palette = listOf(
        0xFF00E5FFL to 0xFF7C4DFFL,
        0xFF7C4DFFL to 0xFFB388FFL,
        0xFF00E6A8L to 0xFF448AFFL,
        0xFFFF6E7FL to 0xFF7C4DFFL,
        0xFF448AFFL to 0xFF00E5FFL
    )
    val idx = (seed.hashCode() and 0x7FFFFFFF) % palette.size
    return palette[idx]
}

class NexFirestoreRepository(
    val db: FirebaseFirestore,
    val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val usersCol = db.collection("users")
    private val directoryCol = db.collection("directory")
    private val usernamesCol = db.collection("usernames")
    private val conversationsCol = db.collection("conversations")

    fun observeUserState(uid: String): Flow<PersistedAppState?> = callbackFlow {
        val path = "users/$uid"
        val reg = usersCol.document(uid).addSnapshotListener { snap, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snap == null || !snap.exists()) {
                trySend(null)
                return@addSnapshotListener
            }
            try {
                val doc = snap.toObject(UserAccountDoc::class.java)
                trySend(doc?.toPersistedAppState(snap, uid))
            } catch (e: Exception) {
                close(e)
            }
        }
        awaitClose { reg.remove() }
    }

    suspend fun ensureUserAccount(user: FirebaseUser): Result<Unit> = runCatching {
        val uid = user.uid
        val userRef = usersCol.document(uid)
        val dirRef = directoryCol.document(uid)
        val existing = userRef.get().await()
        val displayName = user.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: user.email?.substringBefore("@")?.takeIf { it.isNotEmpty() }
            ?: "NEXCHAT User"
        val rawUsername = "@" + displayName.lowercase(Locale.getDefault())
            .replace(Regex("[^a-z0-9_]"), "")
            .take(18)
            .ifBlank { "user_${uid.take(6)}" }
        val safePhoto = user.photoUrl?.toString()?.takeIf { it.length <= 600 && it.startsWith("https://") }

        if (!existing.exists()) {
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "fullName" to displayName.take(100),
                "displayName" to displayName.take(80),
                "username" to rawUsername.take(40),
                "email" to user.email?.take(160),
                "bio" to "Connected on NEXCHAT.",
                "photoUrl" to safePhoto,
                "onboardingCompleted" to false,
                "activeSettingsProfileId" to "balanced",
                "accentPresetId" to AccentPreset.CYBER_NEON.id,
                "gradientPresetId" to GradientPreset.DEEP_COSMOS.id,
                "fontOptionId" to NexFontOption.PLUS_JAKARTA.id,
                "fontScale" to 1.0,
                "glassAlpha" to 0.10,
                "neonGlowIntensity" to 0.65,
                "cornerRadiusDp" to 20.0,
                "bubbleStyle" to "Glass Pill",
                "navBarStyle" to "Floating Glass",
                "wallpaperStyle" to "Orbital Grid",
                "animationsEnabled" to true,
                "appIconStyle" to "Prism Cyan",
                "notificationSound" to "Pulse Chime",
                "toggles" to defaultToggles(),
                "choices" to defaultChoices(),
                "sliders" to defaultSliders().mapValues { it.value.toDouble() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            userRef.set(payload).await()
        }

        val savedChoices = existing.get("choices") as? Map<*, *>
        val savedToggles = existing.get("toggles") as? Map<*, *>
        val shareLastSeen = savedChoices?.get("privacy_last_seen") != "Nobody"
        val allowOnline = savedToggles?.get("privacy_online_status") != false

        val existingDir = dirRef.get().await()
        if (!existingDir.exists()) {
            val dirPayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "displayName" to displayName.take(80),
                "username" to rawUsername.take(40),
                "bio" to "Connected on NEXCHAT.",
                "online" to allowOnline,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (shareLastSeen) {
                dirPayload["lastSeenAtMs"] = System.currentTimeMillis()
            }
            dirRef.set(dirPayload).await()
        } else {
            val dirUpdates = mutableMapOf<String, Any>(
                "online" to allowOnline,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (shareLastSeen) {
                dirUpdates["lastSeenAtMs"] = System.currentTimeMillis()
            } else {
                dirUpdates["lastSeenAtMs"] = FieldValue.delete()
            }
            dirRef.update(dirUpdates).await()
        }
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.WRITE, "users/${user.uid}", auth)
    }

    suspend fun setOnlineStatus(
        uid: String,
        online: Boolean,
        shareLastSeen: Boolean = true
    ): Result<Unit> = runCatching {
        val updates = mutableMapOf<String, Any>(
            "online" to online,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!shareLastSeen) {
            updates["lastSeenAtMs"] = FieldValue.delete()
        } else if (!online) {
            updates["lastSeenAtMs"] = System.currentTimeMillis()
        }
        directoryCol.document(uid).update(updates).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "directory/$uid", auth)
    }

    suspend fun setOnboardingCompleted(uid: String, completed: Boolean): Result<Unit> = runCatching {
        usersCol.document(uid).update(
            mapOf(
                "onboardingCompleted" to completed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "users/$uid", auth)
    }

    suspend fun saveProfile(uid: String, profile: UserProfile): Result<Unit> = runCatching {
        val safeDisplay = profile.displayName.trim()
        require(safeDisplay.length in 2..80) { "Display name must be between 2 and 80 characters." }

        val rawHandle = profile.username.trim().removePrefix("@").lowercase(Locale.getDefault())
        require(USERNAME_REGEX.matches(rawHandle)) {
            "Username must be 3–24 characters using only letters, numbers, or underscores."
        }
        val safeUser = "@$rawHandle"

        val safeFull = profile.fullName.trim().ifBlank { safeDisplay }.take(100)
        val safeBio = profile.bio.trim().take(280)
        // Only persist real HTTPS URLs; local content:// URIs cannot be shared without Firebase Storage.
        val safePhoto = profile.photoUri?.takeIf { it.startsWith("https://") && it.length <= 600 }

        val updates = mutableMapOf<String, Any>(
            "fullName" to safeFull,
            "displayName" to safeDisplay,
            "username" to safeUser,
            "bio" to safeBio,
            "dateOfBirth" to profile.dateOfBirth.trim().take(32),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (profile.email.isNotBlank()) updates["email"] = profile.email.trim().take(160)
        if (safePhoto != null) updates["photoUrl"] = safePhoto

        val userRef = usersCol.document(uid)
        val dirRef = directoryCol.document(uid)
        val newHandleRef = usernamesCol.document(rawHandle)

        // Atomically reserve /usernames/{handle} and release the user's previous handle.
        db.runTransaction { tx ->
            val userSnap = tx.get(userRef)
            val dirSnap = tx.get(dirRef)
            val newHandleSnap = tx.get(newHandleRef)

            val oldHandle = userSnap.getString("username")
                ?.trim()
                ?.removePrefix("@")
                ?.lowercase(Locale.getDefault())
            val oldHandleSnap = if (
                !oldHandle.isNullOrBlank() &&
                oldHandle != rawHandle &&
                USERNAME_REGEX.matches(oldHandle)
            ) {
                tx.get(usernamesCol.document(oldHandle))
            } else null

            val takenByOther = newHandleSnap.exists() && newHandleSnap.getString("userId") != uid
            if (takenByOther) {
                throw IllegalArgumentException("Username $safeUser is already taken. Please choose another.")
            }

            if (!newHandleSnap.exists()) {
                tx.set(
                    newHandleRef,
                    mapOf(
                        "userId" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (oldHandleSnap != null && oldHandleSnap.exists() && oldHandleSnap.getString("userId") == uid) {
                tx.delete(oldHandleSnap.reference)
            }

            tx.update(userRef, updates)

            val savedChoices = userSnap.get("choices") as? Map<*, *>
            val shareLastSeen = savedChoices?.get("privacy_last_seen") != "Nobody"
            val savedToggles = userSnap.get("toggles") as? Map<*, *>
            val allowOnline = savedToggles?.get("privacy_online_status") != false

            if (dirSnap.exists()) {
                val dirUpdates = mutableMapOf<String, Any>(
                    "displayName" to safeDisplay,
                    "username" to safeUser,
                    "bio" to safeBio,
                    "online" to allowOnline,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!shareLastSeen) {
                    dirUpdates["lastSeenAtMs"] = FieldValue.delete()
                }
                tx.update(dirRef, dirUpdates)
            } else {
                val dirCreate = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeDisplay,
                    "username" to safeUser,
                    "bio" to safeBio,
                    "online" to allowOnline,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.set(dirRef, dirCreate)
            }
            Unit
        }.await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        if (e !is IllegalArgumentException) {
            logFirestoreError(e, OperationType.UPDATE, "users/$uid", auth)
        }
    }

    suspend fun saveVisualConfig(uid: String, config: NexVisualConfig): Result<Unit> = runCatching {
        usersCol.document(uid).update(
            mapOf(
                "accentPresetId" to config.accentPreset.id,
                "gradientPresetId" to config.gradientPreset.id,
                "fontOptionId" to config.fontOption.id,
                "fontScale" to config.fontScale.toDouble().coerceIn(0.7, 1.5),
                "glassAlpha" to config.glassAlpha.toDouble().coerceIn(0.01, 0.4),
                "neonGlowIntensity" to config.neonGlowIntensity.toDouble().coerceIn(0.0, 1.0),
                "cornerRadiusDp" to config.cornerRadiusDp.toDouble().coerceIn(4.0, 36.0),
                "bubbleStyle" to config.bubbleStyle.take(40),
                "navBarStyle" to config.navBarStyle.take(40),
                "wallpaperStyle" to config.wallpaperStyle.take(40),
                "animationsEnabled" to config.animationsEnabled,
                "appIconStyle" to config.appIconStyle.take(40),
                "notificationSound" to config.notificationSound.take(40),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "users/$uid", auth)
    }

    suspend fun setToggle(uid: String, id: String, value: Boolean): Result<Unit> = runCatching {
        usersCol.document(uid).update(
            mapOf(
                "toggles.$id" to value,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "users/$uid", auth)
    }

    suspend fun setChoice(uid: String, id: String, value: String): Result<Unit> = runCatching {
        usersCol.document(uid).update(
            mapOf(
                "choices.$id" to value.take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "users/$uid", auth)
    }

    suspend fun setSlider(uid: String, id: String, value: Float): Result<Unit> = runCatching {
        usersCol.document(uid).update(
            mapOf(
                "sliders.$id" to value.toDouble(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "users/$uid", auth)
    }

    suspend fun setActiveSettingsProfile(
        uid: String,
        profileId: String,
        dndEnabled: Boolean,
        visualConfig: NexVisualConfig
    ): Result<Unit> = runCatching {
        usersCol.document(uid).update(
            mapOf(
                "activeSettingsProfileId" to profileId.take(40),
                "toggles.notif_dnd" to dndEnabled,
                "accentPresetId" to visualConfig.accentPreset.id,
                "gradientPresetId" to visualConfig.gradientPreset.id,
                "neonGlowIntensity" to visualConfig.neonGlowIntensity.toDouble().coerceIn(0.0, 1.0),
                "animationsEnabled" to visualConfig.animationsEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "users/$uid", auth)
    }

    suspend fun resetSettingsSection(
        uid: String,
        toggleIds: List<String>,
        choiceIds: List<String>,
        sliderIds: List<String>
    ): Result<Unit> = runCatching {
        val defT = defaultToggles()
        val defC = defaultChoices()
        val defS = defaultSliders()
        val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        toggleIds.forEach { id -> defT[id]?.let { updates["toggles.$id"] = it } }
        choiceIds.forEach { id -> defC[id]?.let { updates["choices.$id"] = it } }
        sliderIds.forEach { id -> defS[id]?.let { updates["sliders.$id"] = it.toDouble() } }
        usersCol.document(uid).update(updates).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "users/$uid", auth)
    }

    suspend fun resetAllSettingsAndTheme(uid: String): Result<Unit> = runCatching {
        usersCol.document(uid).set(
            mapOf(
                "activeSettingsProfileId" to "balanced",
                "accentPresetId" to AccentPreset.CYBER_NEON.id,
                "gradientPresetId" to GradientPreset.DEEP_COSMOS.id,
                "fontOptionId" to NexFontOption.PLUS_JAKARTA.id,
                "fontScale" to 1.0,
                "glassAlpha" to 0.10,
                "neonGlowIntensity" to 0.65,
                "cornerRadiusDp" to 20.0,
                "bubbleStyle" to "Glass Pill",
                "navBarStyle" to "Floating Glass",
                "wallpaperStyle" to "Orbital Grid",
                "animationsEnabled" to true,
                "appIconStyle" to "Prism Cyan",
                "notificationSound" to "Pulse Chime",
                "toggles" to defaultToggles(),
                "choices" to defaultChoices(),
                "sliders" to defaultSliders().mapValues { it.value.toDouble() },
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "users/$uid", auth)
    }

    fun observeDirectory(excludeUid: String): Flow<List<DirectoryUser>> = callbackFlow {
        val reg = directoryCol.addSnapshotListener { snap, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val list = snap?.documents.orEmpty().mapNotNull { docSnap ->
                val dto = docSnap.toObject(DirectoryEntryDoc::class.java) ?: return@mapNotNull null
                if (dto.userId == excludeUid || dto.userId.isBlank()) return@mapNotNull null
                DirectoryUser(
                    userId = dto.userId,
                    displayName = dto.displayName.ifBlank { "NEXCHAT User" },
                    username = dto.username.ifBlank { "@user" },
                    bio = dto.bio.orEmpty(),
                    isOnline = dto.online,
                    lastSeenAtMs = dto.lastSeenAtMs
                )
            }.sortedBy { it.displayName.lowercase(Locale.getDefault()) }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeConversations(uid: String): Flow<List<Conversation>> = callbackFlow {
        val reg = conversationsCol
            .whereArrayContains("memberUids", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val nowMs = System.currentTimeMillis()
                val convos = snap?.documents.orEmpty().mapNotNull { docSnap ->
                    val dto = docSnap.toObject(ConversationDoc::class.java) ?: return@mapNotNull null
                    val updatedMs = docSnap.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.toDate()?.time ?: nowMs
                    val lastReadMs = dto.lastReadAtMsBy[uid] ?: 0L
                    val hasUnread = !dto.lastSenderId.isNullOrBlank() &&
                        dto.lastSenderId != uid &&
                        updatedMs > lastReadMs
                    val liveUnread = dto.unreadCountBy[uid]?.toInt()?.coerceAtLeast(0)
                        ?: if (hasUnread) 1 else 0
                    val typingPeerIds = dto.typingBy.entries
                        .filter { (typerId, ts) -> typerId != uid && (nowMs - ts) in -5_000L..12_000L }
                        .map { it.key }
                    val isTyping = typingPeerIds.isNotEmpty()
                    val typingLabel = when (typingPeerIds.size) {
                        0 -> null
                        1 -> if (dto.conversationType == "group") "Someone is typing..." else "typing..."
                        else -> "${typingPeerIds.size} people typing..."
                    }
                    val (c1, c2) = colorPairFor(docSnap.id)
                    Conversation(
                        id = docSnap.id,
                        title = dto.title.ifBlank { "Conversation" },
                        initials = dto.initials?.takeIf { it.isNotBlank() } ?: initialsFor(dto.title),
                        subtitle = dto.lastMessage?.takeIf { it.isNotBlank() } ?: "No messages yet",
                        timestamp = formatRelativeTime(updatedMs),
                        updatedAtMs = updatedMs,
                        lastSenderId = dto.lastSenderId,
                        lastReadAtMs = lastReadMs,
                        createdBy = dto.createdBy,
                        memberUids = dto.memberUids,
                        memberNames = dto.memberNames,
                        unreadCount = liveUnread,
                        isTyping = isTyping,
                        typingLabel = typingLabel,
                        isGroup = dto.conversationType == "group",
                        isPinned = uid in dto.pinnedBy,
                        isArchived = uid in dto.archivedBy,
                        isMuted = uid in dto.mutedBy,
                        memberCount = dto.memberUids.size.coerceAtLeast(1),
                        primaryColorHex = c1,
                        secondaryColorHex = c2
                    )
                }.sortedWith(compareByDescending<Conversation> { it.isPinned }.thenByDescending { it.updatedAtMs })
                trySend(convos)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createOrOpenDirectConversation(
        myUid: String,
        myName: String,
        peer: DirectoryUser
    ): Result<String> = runCatching {
        require(myUid.isNotBlank() && peer.userId.isNotBlank() && peer.userId != myUid) { "Invalid conversation peer." }
        val sorted = listOf(myUid, peer.userId).sorted()
        val convoId = "dm_${sorted[0].take(20)}_${sorted[1].take(20)}".replace(Regex("[^a-zA-Z0-9_-]"), "")

        suspend fun findExistingDirectId(preferServer: Boolean): String? {
            val query = conversationsCol.whereArrayContains("memberUids", myUid)
            val snap = if (preferServer) {
                try {
                    query.get(com.google.firebase.firestore.Source.SERVER).await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (e is com.google.firebase.firestore.FirebaseFirestoreException &&
                        e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
                    ) {
                        throw e
                    }
                    query.get().await()
                }
            } else {
                query.get().await()
            }
            return snap.documents.firstOrNull { doc ->
                doc.id == convoId || (
                    doc.getString("conversationType") == "direct" &&
                        (doc.get("memberUids") as? List<*>)?.contains(peer.userId) == true
                    )
            }?.id
        }

        findExistingDirectId(preferServer = true)?.let { return@runCatching it }

        val safePeerTitle = peer.displayName.trim().ifBlank { "Conversation" }.take(100)
        val safeMyName = myName.trim().ifBlank { "Member" }.take(80)
        val ref = conversationsCol.document(convoId)
        val payload = mapOf(
            "title" to safePeerTitle,
            "initials" to initialsFor(safePeerTitle).take(4),
            "conversationType" to "direct",
            "createdBy" to myUid,
            "memberUids" to sorted,
            "memberNames" to listOf(safeMyName, safePeerTitle.take(80)),
            "lastMessage" to "Started a conversation",
            "lastSenderId" to myUid,
            "pinnedBy" to emptyList<String>(),
            "archivedBy" to emptyList<String>(),
            "mutedBy" to emptyList<String>(),
            "lastReadAtMsBy" to mapOf(myUid to System.currentTimeMillis()),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            ref.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // If peer created the exact same dm_ doc concurrently or cache was stale, re-query server and reuse it.
            val recovered = try {
                findExistingDirectId(preferServer = true)
            } catch (qErr: CancellationException) {
                throw qErr
            } catch (_: Exception) {
                null
            }
            if (recovered != null) return@runCatching recovered
            logFirestoreError(e, OperationType.CREATE, "conversations/$convoId", auth)
            throw e
        }
        convoId
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.WRITE, "conversations", auth)
    }

    suspend fun createGroupConversation(
        myUid: String,
        myName: String,
        title: String,
        memberPeers: List<DirectoryUser>
    ): Result<String> = runCatching {
        val convoId = "grp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val memberUids = (listOf(myUid) + memberPeers.map { it.userId }).distinct().take(50)
        val memberNames = (listOf(myName.take(80)) + memberPeers.map { it.displayName.take(80) }).distinct().take(50)
        val safeTitle = title.trim().ifBlank { "New Group" }.take(100)
        val payload = mapOf(
            "title" to safeTitle,
            "initials" to initialsFor(safeTitle).take(4),
            "conversationType" to "group",
            "createdBy" to myUid,
            "memberUids" to memberUids,
            "memberNames" to memberNames,
            "lastMessage" to "Group created by $myName",
            "lastSenderId" to myUid,
            "pinnedBy" to emptyList<String>(),
            "archivedBy" to emptyList<String>(),
            "mutedBy" to emptyList<String>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        conversationsCol.document(convoId).set(payload).await()
        convoId
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.CREATE, "conversations", auth)
    }

    suspend fun togglePinConversation(convoId: String, uid: String, pin: Boolean): Result<Unit> = runCatching {
        val op = if (pin) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid)
        conversationsCol.document(convoId).update(
            mapOf("pinnedBy" to op, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "conversations/$convoId", auth)
    }

    suspend fun toggleArchiveConversation(convoId: String, uid: String, archive: Boolean): Result<Unit> = runCatching {
        val op = if (archive) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid)
        conversationsCol.document(convoId).update(
            mapOf("archivedBy" to op, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "conversations/$convoId", auth)
    }

    suspend fun toggleMuteConversation(convoId: String, uid: String, mute: Boolean): Result<Unit> = runCatching {
        val op = if (mute) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid)
        conversationsCol.document(convoId).update(
            mapOf("mutedBy" to op)
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "conversations/$convoId", auth)
    }

    suspend fun deleteConversation(convoId: String): Result<Unit> = runCatching {
        conversationsCol.document(convoId).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.DELETE, "conversations/$convoId", auth)
    }

    fun observeBlockedUids(uid: String): Flow<Set<String>> = callbackFlow {
        val reg = usersCol.document(uid).collection("blocked")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val ids = snap?.documents.orEmpty().map { it.id }.toSet()
                trySend(ids)
            }
        awaitClose { reg.remove() }
    }

    suspend fun blockUser(uid: String, blockedUid: String, displayName: String?): Result<Unit> = runCatching {
        require(blockedUid.isNotBlank() && blockedUid != uid) { "Cannot block your own account." }
        val payload = mapOf<String, Any?>(
            "blockedUid" to blockedUid,
            "displayName" to displayName?.trim()?.take(80)?.ifBlank { null },
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        usersCol.document(uid).collection("blocked").document(blockedUid).set(payload).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.CREATE, "users/$uid/blocked/$blockedUid", auth)
    }

    suspend fun unblockUser(uid: String, blockedUid: String): Result<Unit> = runCatching {
        usersCol.document(uid).collection("blocked").document(blockedUid).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.DELETE, "users/$uid/blocked/$blockedUid", auth)
    }

    suspend fun submitReport(
        reporterUid: String,
        targetType: String,
        targetId: String,
        reason: String,
        details: String? = null
    ): Result<Unit> = runCatching {
        val safeReason = reason.trim().take(500)
        require(safeReason.length >= 3) { "Please provide a brief reason for the report." }
        val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val payload = mapOf<String, Any?>(
            "reporterUid" to reporterUid,
            "targetType" to targetType,
            "targetId" to targetId.take(128),
            "reason" to safeReason,
            "details" to details?.trim()?.take(1000)?.ifBlank { null },
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        db.collection("reports").document(reportId).set(payload).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.CREATE, "reports", auth)
    }

    suspend fun deleteAccountData(uid: String): Result<Unit> = runCatching {
        val userRef = usersCol.document(uid)
        val userSnap = runCatching { userRef.get().await() }.getOrNull()
        val currentHandle = userSnap?.getString("username")
            ?.trim()
            ?.removePrefix("@")
            ?.lowercase(Locale.getDefault())
        suspend fun deleteSubcollection(name: String) {
            val snap = userRef.collection(name).get().await()
            val docs = snap.documents
            for (chunk in docs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
        listOf("fcm_tokens", "calls", "ai_threads", "blocked").forEach { sub ->
            runCatching { deleteSubcollection(sub) }
        }
        if (!currentHandle.isNullOrBlank() && USERNAME_REGEX.matches(currentHandle)) {
            runCatching {
                val handleSnap = usernamesCol.document(currentHandle).get().await()
                if (handleSnap.exists() && handleSnap.getString("userId") == uid) {
                    handleSnap.reference.delete().await()
                }
            }
        }
        runCatching { directoryCol.document(uid).delete().await() }
        userRef.delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.DELETE, "users/$uid", auth)
    }

    suspend fun setTypingStatus(convoId: String, uid: String, isTyping: Boolean): Result<Unit> = runCatching {
        val value: Any = if (isTyping) System.currentTimeMillis() else FieldValue.delete()
        conversationsCol.document(convoId).update(
            mapOf("typingBy.$uid" to value)
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "conversations/$convoId", auth)
    }

    suspend fun markConversationRead(convoId: String, uid: String): Result<Unit> = runCatching {
        conversationsCol.document(convoId).update(
            mapOf(
                "lastReadAtMsBy.$uid" to System.currentTimeMillis(),
                "unreadCountBy.$uid" to 0L
            )
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "conversations/$convoId", auth)
    }

    suspend fun markMessagesRead(convoId: String, uid: String, messageIds: List<String>): Result<Unit> = runCatching {
        if (messageIds.isEmpty()) return@runCatching Unit
        val batch = db.batch()
        val msgCol = conversationsCol.document(convoId).collection("messages")
        messageIds.take(40).forEach { id ->
            batch.update(
                msgCol.document(id),
                mapOf(
                    "readBy" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "conversations/$convoId/messages", auth)
    }

    fun observeMessages(convoId: String, uid: String): Flow<List<ChatMessage>> = callbackFlow {
        val reg = conversationsCol.document(convoId).collection("messages")
            .whereArrayContains("memberUids", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val messages = snap?.documents.orEmpty().mapNotNull { docSnap ->
                    val dto = docSnap.toObject(MessageDoc::class.java) ?: return@mapNotNull null
                    val createdMs = docSnap.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.toDate()?.time ?: System.currentTimeMillis()
                    val isPending = docSnap.metadata.hasPendingWrites()
                    val readByOther = dto.readBy.any { it != dto.senderId }
                    ChatMessage(
                        id = docSnap.id,
                        senderId = dto.senderId,
                        senderName = dto.senderName.ifBlank { "Member" },
                        text = dto.text,
                        timestamp = formatShortClock(createdMs),
                        createdAtMs = createdMs,
                        isFromMe = dto.senderId == uid,
                        isRead = readByOther,
                        isPending = isPending,
                        readBy = dto.readBy,
                        isEdited = dto.edited,
                        isVoiceNote = dto.voiceNote,
                        voiceDurationSec = dto.voiceDurationSec.toInt(),
                        attachmentLabel = dto.attachmentLabel,
                        replyToText = dto.replyToText,
                        reactions = dto.reactions,
                        translatedText = dto.translatedText
                    )
                }.sortedBy { it.createdAtMs }
                trySend(messages)
            }
        awaitClose { reg.remove() }
    }

    suspend fun sendMessage(
        convoId: String,
        senderUid: String,
        senderName: String,
        memberUids: List<String>,
        text: String,
        replyToText: String? = null,
        voiceNote: Boolean = false,
        voiceDurationSec: Int = 0,
        attachmentLabel: String? = null
    ): Result<String> = runCatching {
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val safeText = text.trim().take(4000)
        val safeMembers = if (senderUid in memberUids) memberUids else (memberUids + senderUid).distinct()
        val msgPayload = mapOf<String, Any?>(
            "conversationId" to convoId,
            "senderId" to senderUid,
            "senderName" to senderName.ifBlank { "Member" }.take(80),
            "memberUids" to safeMembers,
            "text" to safeText,
            "replyToText" to replyToText?.take(300),
            "attachmentLabel" to attachmentLabel?.take(120),
            "voiceNote" to voiceNote,
            "voiceDurationSec" to voiceDurationSec.coerceIn(0, 3600),
            "edited" to false,
            "reactions" to emptyList<String>(),
            "readBy" to listOf(senderUid),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        val preview = when {
            voiceNote -> "Voice note (${voiceDurationSec}s)"
            !attachmentLabel.isNullOrBlank() -> attachmentLabel.take(120)
            else -> safeText.take(200)
        }

        val convoUpdates = mutableMapOf<String, Any>(
            "lastMessage" to preview,
            "lastSenderId" to senderUid,
            "lastReadAtMsBy.$senderUid" to System.currentTimeMillis(),
            "unreadCountBy.$senderUid" to 0L,
            "typingBy.$senderUid" to FieldValue.delete(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        safeMembers.filter { it != senderUid }.forEach { peerId ->
            convoUpdates["unreadCountBy.$peerId"] = FieldValue.increment(1L)
        }

        // Atomic write so message creation, unread counts, typing reset, and preview stay synchronized.
        val convoRef = conversationsCol.document(convoId)
        val msgRef = convoRef.collection("messages").document(msgId)
        val batch = db.batch()
        batch.set(msgRef, msgPayload)
        batch.update(convoRef, convoUpdates)
        batch.commit().await()
        msgId
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.CREATE, "conversations/$convoId/messages", auth)
    }

    suspend fun editMessage(convoId: String, messageId: String, newText: String): Result<Unit> = runCatching {
        conversationsCol.document(convoId).collection("messages").document(messageId).update(
            mapOf(
                "text" to newText.trim().take(4000),
                "edited" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "conversations/$convoId/messages/$messageId", auth)
    }

    suspend fun deleteMessage(convoId: String, messageId: String): Result<Unit> = runCatching {
        conversationsCol.document(convoId).collection("messages").document(messageId).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.DELETE, "conversations/$convoId/messages/$messageId", auth)
    }

    suspend fun toggleMessageReaction(
        convoId: String,
        messageId: String,
        emoji: String,
        add: Boolean
    ): Result<Unit> = runCatching {
        val op = if (add) FieldValue.arrayUnion(emoji) else FieldValue.arrayRemove(emoji)
        conversationsCol.document(convoId).collection("messages").document(messageId).update(
            mapOf(
                "reactions" to op,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "conversations/$convoId/messages/$messageId", auth)
    }

    suspend fun attachTranslation(
        convoId: String,
        messageId: String,
        translatedText: String
    ): Result<Unit> = runCatching {
        conversationsCol.document(convoId).collection("messages").document(messageId).update(
            mapOf(
                "translatedText" to translatedText.take(4000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "conversations/$convoId/messages/$messageId", auth)
    }

    private fun UserAccountDoc.toPersistedAppState(snap: DocumentSnapshot, uid: String): PersistedAppState {
        val updatedMs = snap.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: 0L
        val syncedLabel = if (updatedMs > 0L) {
            "Synced ${SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(updatedMs))}"
        } else "Synced to Cloud"

        val mergedToggles = defaultToggles().toMutableMap().apply {
            toggles.forEach { (k, v) -> this[k] = v }
        }
        val mergedChoices = defaultChoices().toMutableMap().apply {
            choices.forEach { (k, v) -> this[k] = v }
        }
        val mergedSliders = defaultSliders().toMutableMap().apply {
            sliders.forEach { (k, v) -> this[k] = v.toFloat() }
        }
        val font = NexFontOption.entries.firstOrNull { it.id == fontOptionId } ?: NexFontOption.PLUS_JAKARTA

        return PersistedAppState(
            onboardingCompleted = onboardingCompleted,
            profile = UserProfile(
                userId = userId.ifBlank { uid },
                fullName = fullName.orEmpty().ifBlank { displayName },
                displayName = displayName,
                username = username,
                email = email.orEmpty(),
                bio = bio.orEmpty(),
                dateOfBirth = dateOfBirth.orEmpty(),
                photoUri = photoUrl
            ),
            visualConfig = NexVisualConfig(
                accentPreset = AccentPreset.fromId(accentPresetId ?: AccentPreset.CYBER_NEON.id),
                gradientPreset = GradientPreset.fromId(gradientPresetId ?: GradientPreset.DEEP_COSMOS.id),
                fontOption = font,
                fontScale = fontScale?.toFloat()?.coerceIn(0.85f, 1.25f) ?: 1.0f,
                glassAlpha = glassAlpha?.toFloat()?.coerceIn(0.06f, 0.24f) ?: 0.10f,
                neonGlowIntensity = neonGlowIntensity?.toFloat()?.coerceIn(0f, 1f) ?: 0.65f,
                cornerRadiusDp = cornerRadiusDp?.toFloat()?.coerceIn(10f, 30f) ?: 20f,
                bubbleStyle = bubbleStyle ?: "Glass Pill",
                navBarStyle = navBarStyle ?: "Floating Glass",
                wallpaperStyle = wallpaperStyle ?: "Orbital Grid",
                animationsEnabled = animationsEnabled,
                appIconStyle = appIconStyle ?: "Prism Cyan",
                notificationSound = notificationSound ?: "Pulse Chime"
            ),
            toggles = mergedToggles,
            choices = mergedChoices,
            sliders = mergedSliders,
            activeSettingsProfileId = activeSettingsProfileId ?: "balanced",
            lastSyncedLabel = syncedLabel
        )
    }
}
