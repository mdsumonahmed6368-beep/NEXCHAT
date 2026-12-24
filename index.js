const { onRequest } = require("firebase-functions/v2/https");
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { defineSecret } = require("firebase-functions/params");
const logger = require("firebase-functions/logger");
const admin = require("firebase-admin");
const { getFirestore } = require("firebase-admin/firestore");
const { RtcTokenBuilder, RtcRole } = require("agora-token");

admin.initializeApp();

const DATABASE_ID =
  process.env.FIRESTORE_DB_ID ||
  "ai-studio-android-nexchat-daa69084-63ba-41c3-baa8-6e463a66f3e1";
const REGION = process.env.FUNCTION_REGION || "asia-southeast1";

const db = getFirestore(DATABASE_ID);

// Store real values in Firebase Secret Manager (NEVER in client code or Git):
//   firebase functions:secrets:set AGORA_APP_ID
//   firebase functions:secrets:set AGORA_APP_CERTIFICATE
const AGORA_APP_ID = defineSecret("AGORA_APP_ID");
const AGORA_APP_CERTIFICATE = defineSecret("AGORA_APP_CERTIFICATE");

const CHANNEL_REGEX = /^[a-zA-Z0-9_-]{3,64}$/;
const TOKEN_TTL_SECONDS = 3600; // 1 hour short-lived token
const CALL_INVITE_TTL_MS = 90 * 1000; // 90 seconds

/**
 * Removes invalid or unregistered FCM tokens so future pushes stay fast and clean.
 */
async function cleanupInvalidTokens(uid, tokenDocs, batchResponse) {
  const deletes = [];
  batchResponse.responses.forEach((resp, idx) => {
    if (!resp.success && resp.error) {
      const code = resp.error.code || "";
      if (
        code === "messaging/registration-token-not-registered" ||
        code === "messaging/invalid-registration-token"
      ) {
        const ref = tokenDocs[idx]?.ref;
        if (ref) deletes.push(ref.delete());
      }
    }
  });
  if (deletes.length > 0) {
    await Promise.allSettled(deletes);
    logger.info(`Cleaned up ${deletes.length} stale FCM token(s) for user ${uid}`);
  }
}

/**
 * HTTPS endpoint matching Android AgoraTokenClient.kt:
 *   POST Authorization: Bearer <Firebase ID Token>
 *   Body: { "channelName": "nex_cs_...", "uid": 0, "role": "publisher" }
 *   Response: { "token": "...", "expiresAt": 1700000000000 }
 */
exports.mintAgoraToken = onRequest(
  {
    region: REGION,
    secrets: [AGORA_APP_ID, AGORA_APP_CERTIFICATE],
    cors: false,
  },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ error: "Method not allowed. Use POST." });
      return;
    }

    const authHeader = req.get("Authorization") || "";
    if (!authHeader.startsWith("Bearer ")) {
      res.status(401).json({ error: "Missing Firebase Bearer token." });
      return;
    }

    let decoded;
    try {
      const idToken = authHeader.slice("Bearer ".length).trim();
      decoded = await admin.auth().verifyIdToken(idToken);
    } catch (err) {
      logger.warn("Invalid Firebase ID token on mintAgoraToken", err);
      res.status(401).json({ error: "Invalid or expired Firebase auth token." });
      return;
    }

    const callerUid = decoded.uid;
    const channelName = String(req.body?.channelName || "").trim();
    const numericUid = Number.isInteger(req.body?.uid) && req.body.uid >= 0 ? req.body.uid : 0;
    const role = req.body?.role === "subscriber" ? RtcRole.SUBSCRIBER : RtcRole.PUBLISHER;

    if (!CHANNEL_REGEX.test(channelName)) {
      res.status(400).json({ error: "Invalid Agora channelName format." });
      return;
    }

    try {
      // Verify the authenticated caller is an actual participant of an active call session.
      const sessionSnap = await db
        .collection("call_sessions")
        .where("channelName", "==", channelName)
        .where("participantUids", "array-contains", callerUid)
        .limit(1)
        .get();

      if (sessionSnap.empty) {
        res.status(403).json({ error: "Caller is not authorized for this call channel." });
        return;
      }

      const appId = AGORA_APP_ID.value().trim();
      const appCert = AGORA_APP_CERTIFICATE.value().trim();
      if (!appId || !appCert) {
        res.status(500).json({ error: "Agora server secrets are not configured." });
        return;
      }

      const nowSec = Math.floor(Date.now() / 1000);
      const privilegeExpireSec = nowSec + TOKEN_TTL_SECONDS;
      const token = RtcTokenBuilder.buildTokenWithUid(
        appId,
        appCert,
        channelName,
        numericUid,
        role,
        privilegeExpireSec,
        privilegeExpireSec
      );

      res.status(200).json({
        token,
        expiresAt: privilegeExpireSec * 1000,
      });
    } catch (err) {
      logger.error("Failed to mint Agora RTC token", err);
      res.status(500).json({ error: "Unable to generate Agora token." });
    }
  }
);

/**
 * Sends a high-priority incoming call FCM data push when a call_sessions doc is created.
 * Payload keys match Android NexFirebaseMessagingService.kt exactly.
 */
exports.onCallSessionCreated = onDocumentCreated(
  {
    region: REGION,
    database: DATABASE_ID,
    document: "call_sessions/{callId}",
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const call = snap.data() || {};
    const callId = event.params.callId;
    if (call.status !== "ringing" || !call.calleeUid || !call.channelName) return;

    const calleeRef = db.collection("users").doc(call.calleeUid);
    const [blockedSnap, calleeDocSnap, tokensSnap] = await Promise.all([
      call.callerUid ? calleeRef.collection("blocked").doc(call.callerUid).get() : Promise.resolve(null),
      calleeRef.get(),
      calleeRef.collection("fcm_tokens").get(),
    ]);

    if (blockedSnap && blockedSnap.exists) {
      logger.info(`Suppressing incoming call push from blocked caller for callee ${call.calleeUid}`);
      return;
    }
    const calleeData = calleeDocSnap.exists ? calleeDocSnap.data() || {} : {};
    const toggles = calleeData.toggles || {};
    const choices = calleeData.choices || {};
    if (toggles.notif_calls === false || toggles.notif_dnd === true || choices.privacy_calls === "Nobody") {
      logger.info(`Suppressing incoming call push due to callee notification/privacy settings for ${call.calleeUid}`);
      return;
    }

    if (tokensSnap.empty) {
      logger.info(`No FCM tokens registered for callee ${call.calleeUid}`);
      return;
    }

    const tokens = tokensSnap.docs
      .map((d) => d.get("token"))
      .filter((t) => typeof t === "string" && t.length >= 20);
    if (tokens.length === 0) return;

    const expiresAtMs = Date.now() + CALL_INVITE_TTL_MS;
    const message = {
      tokens,
      android: {
        priority: "high",
        ttl: CALL_INVITE_TTL_MS,
      },
      data: {
        type: "incoming_call",
        sessionId: String(callId),
        channelName: String(call.channelName),
        callerUid: String(call.callerUid || ""),
        callerName: String(call.callerName || "NEXCHAT Caller"),
        calleeUid: String(call.calleeUid),
        video: call.video ? "true" : "false",
        expiresAtMs: String(expiresAtMs),
      },
    };

    const batchResp = await admin.messaging().sendEachForMulticast(message);
    await cleanupInvalidTokens(call.calleeUid, tokensSnap.docs, batchResp);
  }
);

/**
 * Sends FCM push notifications for new conversation messages to eligible members
 * (respecting muted conversations, blocked senders, and notification/DND settings).
 */
exports.onConversationMessageCreated = onDocumentCreated(
  {
    region: REGION,
    database: DATABASE_ID,
    document: "conversations/{conversationId}/messages/{messageId}",
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const msg = snap.data() || {};
    const conversationId = event.params.conversationId;
    const senderId = String(msg.senderId || "");
    const senderName = String(msg.senderName || "NEXCHAT");
    const memberUids = Array.isArray(msg.memberUids) ? msg.memberUids : [];
    const rawRecipients = memberUids.filter((uid) => typeof uid === "string" && uid !== senderId);
    if (rawRecipients.length === 0) return;

    const convoSnap = await db.collection("conversations").doc(conversationId).get();
    const mutedList = convoSnap.exists && Array.isArray(convoSnap.get("mutedBy"))
      ? convoSnap.get("mutedBy")
      : [];
    const mutedSet = new Set(mutedList.filter((u) => typeof u === "string"));
    const recipients = rawRecipients.filter((uid) => !mutedSet.has(uid));
    if (recipients.length === 0) return;

    const preview = msg.voiceNote
      ? `Voice note (${msg.voiceDurationSec || 0}s)`
      : msg.attachmentLabel
        ? String(msg.attachmentLabel)
        : String(msg.text || "New message").slice(0, 140);

    await Promise.allSettled(
      recipients.map(async (recipientUid) => {
        const recipientRef = db.collection("users").doc(recipientUid);
        const [blockedSnap, recipientDocSnap, tokensSnap] = await Promise.all([
          senderId ? recipientRef.collection("blocked").doc(senderId).get() : Promise.resolve(null),
          recipientRef.get(),
          recipientRef.collection("fcm_tokens").get(),
        ]);

        if (blockedSnap && blockedSnap.exists) return;
        const recipientData = recipientDocSnap.exists ? recipientDocSnap.data() || {} : {};
        const toggles = recipientData.toggles || {};
        if (toggles.notif_messages === false || toggles.notif_dnd === true) return;
        if (tokensSnap.empty) return;

        const tokens = tokensSnap.docs
          .map((d) => d.get("token"))
          .filter((t) => typeof t === "string" && t.length >= 20);
        if (tokens.length === 0) return;

        const batchResp = await admin.messaging().sendEachForMulticast({
          tokens,
          android: {
            priority: "high",
          },
          data: {
            type: "chat_message",
            conversationId: String(conversationId),
            senderId,
            senderName,
            preview,
          },
        });
        await cleanupInvalidTokens(recipientUid, tokensSnap.docs, batchResp);
      })
    );
  }
);
