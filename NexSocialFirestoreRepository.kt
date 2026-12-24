package com.example.data.firebase

import com.example.data.model.CallDirection
import com.example.data.model.CallRecord
import com.example.data.model.CommunityItem
import com.example.data.model.StatusPost
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await
import java.util.UUID

class NexSocialFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val usersCol = db.collection("users")
    private val communitiesCol = db.collection("communities")
    private val storiesCol = db.collection("stories")

    // ---- Call Logs (/users/{uid}/calls) ----
    fun observeCalls(uid: String): Flow<List<CallRecord>> = callbackFlow {
        val reg = usersCol.document(uid).collection("calls")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { docSnap ->
                    val dto = docSnap.toObject(CallLogDoc::class.java) ?: return@mapNotNull null
                    val createdMs = docSnap.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.toDate()?.time ?: System.currentTimeMillis()
                    val (c1, c2) = colorPairFor(dto.peerName)
                    val dir = runCatching { CallDirection.valueOf(dto.direction) }.getOrDefault(CallDirection.OUTGOING)
                    CallRecord(
                        id = docSnap.id,
                        name = dto.peerName,
                        initials = dto.peerInitials?.takeIf { it.isNotBlank() } ?: initialsFor(dto.peerName),
                        peerUid = dto.peerUid,
                        direction = dir,
                        isVideo = dto.video,
                        isGroup = dto.group,
                        durationLabel = dto.durationLabel,
                        timestampLabel = formatRelativeTime(createdMs),
                        createdAtMs = createdMs,
                        primaryColorHex = c1,
                        secondaryColorHex = c2
                    )
                }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun logCall(
        uid: String,
        peerName: String,
        peerInitials: String,
        direction: CallDirection,
        isVideo: Boolean,
        isGroup: Boolean,
        durationLabel: String,
        peerUid: String? = null
    ): Result<String> = runCatching {
        val callId = "call_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val payload = mapOf<String, Any?>(
            "userId" to uid,
            "peerName" to peerName.trim().ifBlank { "Contact" }.take(100),
            "peerInitials" to peerInitials.take(4).ifBlank { initialsFor(peerName) },
            "peerUid" to peerUid?.take(128),
            "direction" to direction.name,
            "video" to isVideo,
            "group" to isGroup,
            "durationLabel" to durationLabel.take(40).ifBlank { "00:00" },
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        usersCol.document(uid).collection("calls").document(callId).set(payload).await()
        callId
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.CREATE, "users/$uid/calls", auth)
    }

    // ---- Communities (merge public + joined queries) ----
    private fun observeCommunitiesQuery(query: Query, uid: String): Flow<List<CommunityItem>> = callbackFlow {
        val reg = query.addSnapshotListener { snap, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val list = snap?.documents.orEmpty().mapNotNull { docSnap ->
                val dto = docSnap.toObject(CommunityDoc::class.java) ?: return@mapNotNull null
                val createdMs = docSnap.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.toDate()?.time ?: System.currentTimeMillis()
                val (c1, c2) = colorPairFor(dto.name)
                CommunityItem(
                    id = docSnap.id,
                    creatorId = dto.creatorId,
                    name = dto.name,
                    category = dto.category,
                    type = dto.communityType,
                    visibility = dto.visibility,
                    description = dto.description,
                    memberCount = dto.memberCount.toInt(),
                    memberUids = dto.memberUids,
                    admins = dto.adminNames,
                    isJoined = uid in dto.memberUids,
                    createdAtMs = createdMs,
                    primaryColorHex = c1,
                    secondaryColorHex = c2
                )
            }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeCommunities(uid: String): Flow<List<CommunityItem>> {
        val publicFlow = observeCommunitiesQuery(
            communitiesCol.whereEqualTo("visibility", "public"),
            uid
        )
        val mineFlow = observeCommunitiesQuery(
            communitiesCol.whereArrayContains("memberUids", uid),
            uid
        )
        return combine(publicFlow, mineFlow) { pub, mine ->
            (pub + mine)
                .associateBy { it.id }
                .values
                .sortedWith(compareByDescending<CommunityItem> { it.isJoined }.thenByDescending { it.memberCount })
        }
    }

    suspend fun createCommunity(
        creatorUid: String,
        creatorName: String,
        name: String,
        category: String,
        communityType: String,
        description: String
    ): Result<String> = runCatching {
        val id = "comm_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val validType = when (communityType) {
            "Private Group", "Channel" -> communityType
            else -> "Public Group"
        }
        val visibility = if (validType == "Private Group") "private" else "public"
        val payload = mapOf(
            "creatorId" to creatorUid,
            "name" to name.trim().ifBlank { "Community" }.take(80),
            "category" to category.trim().ifBlank { "General" }.take(40),
            "communityType" to validType,
            "visibility" to visibility,
            "description" to description.trim().take(500),
            "memberUids" to listOf(creatorUid),
            "adminNames" to listOf(creatorName.trim().ifBlank { "Founder" }.take(60)),
            "memberCount" to 1L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        communitiesCol.document(id).set(payload).await()
        id
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.CREATE, "communities", auth)
    }

    suspend fun toggleJoinCommunity(communityId: String, uid: String): Result<Boolean> = runCatching {
        val ref = communitiesCol.document(communityId)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            val rawMembers = (snap.get("memberUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val alreadyJoined = uid in rawMembers
            val nextMembers = if (alreadyJoined) {
                rawMembers.filterNot { it == uid }
            } else {
                (rawMembers + uid).distinct()
            }
            tx.update(
                ref,
                mapOf(
                    "memberUids" to nextMembers,
                    "memberCount" to nextMembers.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            !alreadyJoined
        }.await()
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "communities/$communityId", auth)
    }

    // ---- Stories (merge public + own stories) ----
    private fun observeStoriesQuery(query: Query, uid: String): Flow<List<StatusPost>> = callbackFlow {
        val reg = query.addSnapshotListener { snap, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            val list = snap?.documents.orEmpty().mapNotNull { docSnap ->
                val dto = docSnap.toObject(StoryDoc::class.java) ?: return@mapNotNull null
                val createdMs = docSnap.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.toDate()?.time ?: System.currentTimeMillis()
                val (c1, c2) = colorPairFor(dto.authorName)
                StatusPost(
                    id = docSnap.id,
                    authorId = dto.authorId,
                    authorName = dto.authorName,
                    initials = dto.authorInitials,
                    text = dto.text,
                    emoji = dto.emoji,
                    backgroundPresetId = dto.backgroundPresetId,
                    privacy = dto.privacy,
                    timestampLabel = formatRelativeTime(createdMs),
                    createdAtMs = createdMs,
                    isMine = dto.authorId == uid,
                    reactions = dto.reactions.mapValues { it.value.toInt() },
                    primaryColorHex = c1,
                    secondaryColorHex = c2
                )
            }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeStories(uid: String): Flow<List<StatusPost>> {
        val publicFlow = observeStoriesQuery(
            storiesCol.whereEqualTo("visibility", "public"),
            uid
        )
        val mineFlow = observeStoriesQuery(
            storiesCol.whereEqualTo("authorId", uid),
            uid
        )
        val sharedFlow = observeStoriesQuery(
            storiesCol.whereArrayContains("allowedViewerUids", uid),
            uid
        )
        return combine(publicFlow, mineFlow, sharedFlow) { pub, mine, shared ->
            (pub + mine + shared)
                .associateBy { it.id }
                .values
                .sortedWith(compareByDescending<StatusPost> { it.isMine }.thenByDescending { it.createdAtMs })
        }
    }

    suspend fun createStory(
        authorUid: String,
        authorName: String,
        text: String,
        emoji: String,
        bgPresetId: String,
        privacy: String,
        allowedViewerUids: List<String> = emptyList()
    ): Result<String> = runCatching {
        val id = "story_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val validPrivacy = when (privacy) {
            "Everyone", "Contacts", "Close Friends", "Only Me" -> privacy
            else -> "Only Me"
        }
        // Only "Everyone" stories may ever be public; restricted audiences stay private and
        // require explicit allowedViewerUids authorization in Firestore Rules.
        val visibility = if (validPrivacy == "Everyone") "public" else "private"
        val safeAllowedViewers = when (validPrivacy) {
            "Only Me", "Everyone" -> emptyList()
            else -> allowedViewerUids.filter { it.isNotBlank() && it != authorUid }.distinct().take(50)
        }
        val payload = mapOf(
            "authorId" to authorUid,
            "authorName" to authorName.trim().ifBlank { "NEXCHAT User" }.take(80),
            "authorInitials" to initialsFor(authorName).take(4),
            "text" to text.trim().ifBlank { "New status update" }.take(500),
            "emoji" to emoji.ifBlank { "✨" }.take(16),
            "backgroundPresetId" to bgPresetId.take(32),
            "privacy" to validPrivacy,
            "visibility" to visibility,
            "allowedViewerUids" to safeAllowedViewers,
            "reactions" to emptyMap<String, Long>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        storiesCol.document(id).set(payload).await()
        id
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.CREATE, "stories", auth)
    }

    suspend fun reactToStory(storyId: String, emoji: String): Result<Unit> = runCatching {
        require(emoji in ALLOWED_STORY_REACTIONS) { "Unsupported story reaction emoji." }
        storiesCol.document(storyId).update(
            mapOf(
                "reactions.$emoji" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "stories/$storyId", auth)
    }

    companion object {
        val ALLOWED_STORY_REACTIONS = setOf("❤️", "🔥", "✨", "👏", "💜")
    }

    suspend fun deleteStory(storyId: String): Result<Unit> = runCatching {
        storiesCol.document(storyId).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.DELETE, "stories/$storyId", auth)
    }

    // ---- Persisted Gemini AI Threads (/users/{uid}/ai_threads) ----
    fun observeAiThreads(uid: String): Flow<List<AiThreadDoc>> = callbackFlow {
        val reg = usersCol.document(uid).collection("ai_threads")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val items = snap?.documents.orEmpty().mapNotNull { it.toObject(AiThreadDoc::class.java) }
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    suspend fun saveAiMessage(
        uid: String,
        botId: String,
        botName: String,
        role: String,
        text: String
    ): Result<String> = runCatching {
        val id = "ai_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val safeRole = if (role == "model") "model" else "user"
        val payload = mapOf(
            "userId" to uid,
            "botId" to botId.take(64),
            "botName" to botName.take(80),
            "role" to safeRole,
            "text" to text.trim().take(8000),
            "createdAt" to FieldValue.serverTimestamp()
        )
        usersCol.document(uid).collection("ai_threads").document(id).set(payload).await()
        id
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.CREATE, "users/$uid/ai_threads", auth)
    }

    suspend fun clearAiBotThread(uid: String, botId: String): Result<Unit> = runCatching {
        val col = usersCol.document(uid).collection("ai_threads")
        val snap = col.whereEqualTo("botId", botId).get().await()
        if (!snap.isEmpty) {
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.DELETE, "users/$uid/ai_threads", auth)
    }

    // ---- Real-Time Agora Call Signaling (/call_sessions) ----
    private val callSessionsCol = db.collection("call_sessions")

    fun observeCallSessions(uid: String): Flow<List<CallSessionDoc>> = callbackFlow {
        val reg = callSessionsCol
            .whereArrayContains("participantUids", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val nowMs = System.currentTimeMillis()
                val list = snap?.documents.orEmpty().mapNotNull { docSnap ->
                    val dto = itToSession(docSnap) ?: return@mapNotNull null
                    val updatedMs = docSnap.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.toDate()?.time ?: nowMs
                    // Filter out stale ringing calls older than 90 seconds
                    if (dto.status == "ringing" && (nowMs - updatedMs) > 90_000L) {
                        return@mapNotNull null
                    }
                    dto
                }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    private fun itToSession(docSnap: DocumentSnapshot): CallSessionDoc? =
        docSnap.toObject(CallSessionDoc::class.java)

    suspend fun createCallSession(
        callerUid: String,
        callerName: String,
        calleeUid: String,
        calleeName: String,
        isVideo: Boolean
    ): Result<Pair<String, String>> = runCatching {
        val sessionId = "cs_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val channelName = "nex_$sessionId"
        val payload = mapOf(
            "channelName" to channelName,
            "callerUid" to callerUid,
            "callerName" to callerName.trim().ifBlank { "Caller" }.take(80),
            "callerInitials" to initialsFor(callerName).take(4),
            "calleeUid" to calleeUid,
            "calleeName" to calleeName.trim().ifBlank { "Contact" }.take(80),
            "calleeInitials" to initialsFor(calleeName).take(4),
            "video" to isVideo,
            "status" to "ringing",
            "participantUids" to listOf(callerUid, calleeUid),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        callSessionsCol.document(sessionId).set(payload).await()
        sessionId to channelName
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.CREATE, "call_sessions", auth)
    }

    suspend fun updateCallSessionStatus(sessionId: String, status: String): Result<Unit> = runCatching {
        callSessionsCol.document(sessionId).update(
            mapOf(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        logFirestoreError(e, OperationType.UPDATE, "call_sessions/$sessionId", auth)
    }
}
