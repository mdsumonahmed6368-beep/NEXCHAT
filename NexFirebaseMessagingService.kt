package com.example.data.fcm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.logFirestoreError
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

private const val TAG = "NexFCM"
private const val PREFS_NAME = "nexchat_fcm_prefs"
private const val KEY_LAST_TOKEN = "last_fcm_token"

const val CALL_CHANNEL_ID = "nexchat_incoming_calls"
const val MESSAGE_CHANNEL_ID = "nexchat_messages"
const val ACTION_INCOMING_CALL_ACCEPT = "com.example.ACTION_CALL_ACCEPT"
const val ACTION_INCOMING_CALL_DECLINE = "com.example.ACTION_CALL_DECLINE"
const val EXTRA_CALL_SESSION_ID = "extra_call_session_id"
const val EXTRA_CALL_CHANNEL_NAME = "extra_call_channel_name"
const val EXTRA_CALL_CALLER_UID = "extra_call_caller_uid"
const val EXTRA_CALL_CALLER_NAME = "extra_call_caller_name"
const val EXTRA_CALL_IS_VIDEO = "extra_call_is_video"
const val EXTRA_CHAT_CONVERSATION_ID = "extra_chat_conversation_id"

object FcmTokenRegistrar {
    private fun tokenDocId(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray())
        return "tok_" + digest.take(12).joinToString("") { "%02x".format(it) }
    }

    fun cacheToken(context: Context, token: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_TOKEN, token)
            .apply()
    }

    fun getCachedToken(context: Context): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_TOKEN, null)

    suspend fun syncCurrentToken(context: Context, db: FirebaseFirestore, auth: FirebaseAuth = FirebaseAuth.getInstance()) {
        val uid = auth.currentUser?.uid ?: return
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            if (token.length < 20) return
            cacheToken(context, token)
            val docId = tokenDocId(token)
            db.collection("users").document(uid)
                .collection("fcm_tokens").document(docId)
                .set(
                    mapOf(
                        "userId" to uid,
                        "token" to token,
                        "platform" to "android",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Unable to sync FCM token: ${e.message}")
        }
    }

    suspend fun removeCurrentToken(context: Context, db: FirebaseFirestore, uid: String) {
        val token = getCachedToken(context) ?: return
        try {
            val docId = tokenDocId(token)
            db.collection("users").document(uid)
                .collection("fcm_tokens").document(docId)
                .delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, OperationType.DELETE, "users/$uid/fcm_tokens")
        }
    }

    fun ensureCallChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = nm.getNotificationChannel(CALL_CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CALL_CHANNEL_ID,
                    "Incoming Calls",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "High-priority alerts for incoming NEXCHAT audio and video calls."
                    enableVibration(true)
                    setShowBadge(true)
                }
                nm.createNotificationChannel(channel)
            }
            if (nm.getNotificationChannel(MESSAGE_CHANNEL_ID) == null) {
                val msgChannel = NotificationChannel(
                    MESSAGE_CHANNEL_ID,
                    "Messages",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Real-time notifications for new NEXCHAT messages."
                    enableVibration(true)
                    setShowBadge(true)
                }
                nm.createNotificationChannel(msgChannel)
            }
        }
    }
}

/**
 * Handles FCM token refresh and real incoming call data payloads.
 *
 * NOTE: Background/terminated-app push delivery requires a trusted backend (e.g., Firebase Cloud
 * Function triggered on /call_sessions/{callId} create) to send high-priority FCM data messages
 * using the Firebase Admin SDK to tokens stored under /users/{calleeUid}/fcm_tokens.
 */
class NexFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        FcmTokenRegistrar.cacheToken(applicationContext, token)
        val auth = FirebaseAuth.getInstance()
        val uid = auth.currentUser?.uid ?: return
        serviceScope.launch {
            runCatching {
                val db = FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
                FcmTokenRegistrar.syncCurrentToken(applicationContext, db, auth)
            }.onFailure {
                Log.w(TAG, "Failed saving refreshed FCM token for uid=$uid: ${it.message}")
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        when (data["type"]) {
            "incoming_call" -> handleIncomingCall(data)
            "chat_message" -> handleChatMessage(data)
            else -> return
        }
    }

    private fun handleChatMessage(data: Map<String, String>) {
        val conversationId = data["conversationId"]?.takeIf { it.isNotBlank() } ?: return
        val senderId = data["senderId"].orEmpty()
        val currentUid = FirebaseAuth.getInstance().currentUser?.uid
        if (currentUid != null && senderId == currentUid) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val senderName = data["senderName"]?.takeIf { it.isNotBlank() } ?: "NEXCHAT"
        val preview = data["preview"]?.takeIf { it.isNotBlank() } ?: "New message"
        FcmTokenRegistrar.ensureCallChannel(this)

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CHAT_CONVERSATION_ID, conversationId)
        }
        val reqCode = conversationId.hashCode()
        val openPi = PendingIntent.getActivity(
            this,
            reqCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, MESSAGE_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(senderName)
            .setContentText(preview)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .build()

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(reqCode, notification)
    }

    private fun handleIncomingCall(data: Map<String, String>) {
        val sessionId = data["sessionId"]?.takeIf { it.isNotBlank() } ?: return
        val channelName = data["channelName"]?.takeIf { it.isNotBlank() } ?: return
        val callerUid = data["callerUid"]?.takeIf { it.isNotBlank() } ?: return
        val callerName = data["callerName"]?.takeIf { it.isNotBlank() } ?: "NEXCHAT Caller"
        val isVideo = data["video"]?.equals("true", ignoreCase = true) == true
        val expiresAtMs = data["expiresAtMs"]?.toLongOrNull() ?: 0L

        // Drop expired call invitations so stale notifications never ring the user.
        if (expiresAtMs > 0L && System.currentTimeMillis() > expiresAtMs) {
            Log.i(TAG, "Ignoring expired incoming call invite session=$sessionId")
            return
        }

        // Verify caller matches current signed-in session (never ring for wrong account).
        val calleeUid = data["calleeUid"]
        val currentUid = FirebaseAuth.getInstance().currentUser?.uid
        if (calleeUid != null && currentUid != null && calleeUid != currentUid) {
            Log.w(TAG, "Ignoring call invite addressed to different UID.")
            return
        }

        // Respect Android 13+ notification runtime permission.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "POST_NOTIFICATIONS not granted; cannot display incoming call notification.")
            return
        }

        FcmTokenRegistrar.ensureCallChannel(this)

        val acceptIntent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_INCOMING_CALL_ACCEPT
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_SESSION_ID, sessionId)
            putExtra(EXTRA_CALL_CHANNEL_NAME, channelName)
            putExtra(EXTRA_CALL_CALLER_UID, callerUid)
            putExtra(EXTRA_CALL_CALLER_NAME, callerName)
            putExtra(EXTRA_CALL_IS_VIDEO, isVideo)
        }
        val declineIntent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_INCOMING_CALL_DECLINE
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_SESSION_ID, sessionId)
        }
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_SESSION_ID, sessionId)
            putExtra(EXTRA_CALL_CHANNEL_NAME, channelName)
            putExtra(EXTRA_CALL_CALLER_UID, callerUid)
            putExtra(EXTRA_CALL_CALLER_NAME, callerName)
            putExtra(EXTRA_CALL_IS_VIDEO, isVideo)
        }

        val reqCode = sessionId.hashCode()
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openPi = PendingIntent.getActivity(this, reqCode, openIntent, piFlags)
        val acceptPi = PendingIntent.getActivity(this, reqCode + 1, acceptIntent, piFlags)
        val declinePi = PendingIntent.getActivity(this, reqCode + 2, declineIntent, piFlags)

        val notification = NotificationCompat.Builder(this, CALL_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(if (isVideo) "Incoming Video Call" else "Incoming Voice Call")
            .setContentText("$callerName is calling you on NEXCHAT")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .setFullScreenIntent(openPi, true)
            .addAction(0, "Decline", declinePi)
            .addAction(0, "Accept", acceptPi)
            .build()

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(reqCode, notification)
    }
}
