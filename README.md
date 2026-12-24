# NEXCHAT Firebase Cloud Functions

This backend provides:
1. **`mintAgoraToken`** — Authenticated HTTPS endpoint returning short-lived Agora RTC tokens (`{ token, expiresAt }`) after verifying the caller's Firebase Auth ID token and `/call_sessions` membership.
2. **`onCallSessionCreated`** — Sends high-priority FCM incoming call pushes to the callee's device tokens under `/users/{calleeUid}/fcm_tokens`.
3. **`onConversationMessageCreated`** — Sends FCM chat message notifications to other conversation members.

## Setup & Deploy

```bash
cd functions
npm install

# Store Agora secrets securely in Google Secret Manager (never in Android APK)
firebase functions:secrets:set AGORA_APP_ID
firebase functions:secrets:set AGORA_APP_CERTIFICATE

# Deploy all Cloud Functions
firebase deploy --only functions
```

After deploying, copy the printed **`mintAgoraToken` HTTPS URL** into the AI Studio **Secrets** panel as:
- `AGORA_TOKEN_SERVER_URL`
- `AGORA_APP_ID`

*(Keep `AGORA_APP_CERTIFICATE` only in Firebase Secret Manager — never put it in the Android app.)*
