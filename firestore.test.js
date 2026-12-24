const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const rulesTestingPath = require.resolve("@firebase/rules-unit-testing");
const firebase = require(require.resolve("firebase/compat/app", { paths: [rulesTestingPath] }));
require(require.resolve("firebase/compat/firestore", { paths: [rulesTestingPath] }));
const serverTimestamp = () => firebase.firestore.FieldValue.serverTimestamp();

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("directory").get());
  await assertFails(db.collection("conversations").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(
    db.collection("stories").doc("s1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorInitials: "AL",
      text: "Hello",
      emoji: "✨",
      backgroundPresetId: "cyber",
      privacy: "Everyone",
      visibility: "public",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("User accounts are strictly isolated to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      username: "@alice",
      email: "alice@example.com",
      onboardingCompleted: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijack",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Conversations & denormalized messages enforce memberUids", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc("convo_1").set({
      title: "Alice & Bob",
      initials: "AB",
      conversationType: "direct",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      lastMessage: "Hello",
      lastSenderId: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("conversations").doc("convo_1").collection("messages").doc("msg_1").set({
      conversationId: "convo_1",
      senderId: BOB_UID,
      senderName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Hey Alice!",
      voiceNote: false,
      voiceDurationSec: 0,
      edited: false,
      reactions: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("conversations").doc("convo_1").collection("messages").doc("msg_1").update({
      readBy: [BOB_UID, ALICE_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(charlieDb.collection("conversations").doc("convo_1").get());
  await assertFails(
    charlieDb.collection("conversations").doc("convo_1").collection("messages").doc("msg_1").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc("convo_1").collection("messages").get()
  );
  const charlieQuery = await assertSucceeds(
    charlieDb.collection("conversations").doc("convo_1").collection("messages").where("memberUids", "array-contains", "charlie_789").get()
  );
  assert.equal(charlieQuery.size, 0);
  await assertFails(
    charlieDb.collection("conversations").doc("convo_1").collection("messages").doc("msg_2").set({
      conversationId: "convo_1",
      senderId: "charlie_789",
      senderName: "Charlie",
      memberUids: [ALICE_UID, BOB_UID, "charlie_789"],
      text: "Intrusion",
      voiceNote: false,
      voiceDurationSec: 0,
      edited: false,
      reactions: [],
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Stories and Communities validate ownership and public queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("stories").doc("story_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorInitials: "AL",
      text: "Live on NEXCHAT",
      emoji: "🚀",
      backgroundPresetId: "cyber",
      privacy: "Everyone",
      visibility: "public",
      reactions: {},
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("stories").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("stories").doc("story_1").delete());

  await assertSucceeds(
    aliceDb.collection("communities").doc("comm_1").set({
      creatorId: ALICE_UID,
      name: "Compose Guild",
      category: "Dev",
      communityType: "Public Group",
      visibility: "public",
      description: "Kotlin & Compose",
      memberUids: [ALICE_UID],
      adminNames: ["Alice"],
      memberCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("communities").where("visibility", "==", "public").get());
  await assertSucceeds(
    bobDb.collection("communities").doc("comm_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberCount: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("communities").doc("comm_1").delete());
});

test("Call sessions restrict signaling strictly to caller and callee", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("call_sessions").doc("sess_1").set({
      channelName: "nex_sess_1",
      callerUid: ALICE_UID,
      callerName: "Alice",
      callerInitials: "AL",
      calleeUid: BOB_UID,
      calleeName: "Bob",
      calleeInitials: "BO",
      video: true,
      status: "ringing",
      participantUids: [ALICE_UID, BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("call_sessions").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("call_sessions").doc("sess_1").update({
      status: "accepted",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(charlieDb.collection("call_sessions").doc("sess_1").get());
  await assertFails(
    charlieDb.collection("call_sessions").doc("sess_1").update({
      status: "ended",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    aliceDb.collection("call_sessions").doc("sess_self").set({
      channelName: "nex_self",
      callerUid: ALICE_UID,
      callerName: "Alice",
      calleeUid: ALICE_UID,
      calleeName: "Alice",
      video: false,
      status: "ringing",
      participantUids: [ALICE_UID, ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("FCM tokens are strictly isolated to their owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("dev_1").set({
      userId: ALICE_UID,
      token: "fcm_valid_sample_token_1234567890abcdef",
      platform: "android",
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("dev_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").get()
  );
});

test("Direct chat creation via member-filtered query avoids missing-doc PERMISSION_DENIED", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const now = new Date(Date.now() - 1000);

  // Reading a non-existent deterministic dm_ conversation returns exists=false without PERMISSION_DENIED.
  const missingDoc = await assertSucceeds(
    aliceDb.collection("conversations").doc("dm_alice_bob_new").get()
  );
  assert.equal(missingDoc.exists, false);

  // Querying by memberUids succeeds with zero rows, then creating the dm_ doc succeeds.
  const preQuery = await assertSucceeds(
    aliceDb.collection("conversations").where("memberUids", "array-contains", ALICE_UID).get()
  );
  assert.equal(preQuery.size, 0);

  await assertSucceeds(
    aliceDb.collection("conversations").doc("dm_alice_bob_new").set({
      title: "Bob",
      initials: "BO",
      conversationType: "direct",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: ["Alice", "Bob"],
      lastMessage: "Started a conversation",
      lastSenderId: ALICE_UID,
      pinnedBy: [],
      archivedBy: [],
      mutedBy: [],
      lastReadAtMsBy: { [ALICE_UID]: Date.now() },
      createdAt: now,
      updatedAt: now,
    })
  );

  // Once the document exists, non-members are still denied read access.
  await assertFails(charlieDb.collection("conversations").doc("dm_alice_bob_new").get());

  // Updating read cursor without bumping updatedAt succeeds.
  await assertSucceeds(
    aliceDb.collection("conversations").doc("dm_alice_bob_new").update({
      [`lastReadAtMsBy.${ALICE_UID}`]: Date.now(),
      [`unreadCountBy.${ALICE_UID}`]: 0,
    })
  );

  // Typing indicators and self-read updates succeed for members; arbitrary peer unread edits fail without message send.
  await assertSucceeds(
    aliceDb.collection("conversations").doc("dm_alice_bob_new").update({
      [`typingBy.${ALICE_UID}`]: Date.now(),
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc("dm_alice_bob_new").update({
      [`unreadCountBy.${BOB_UID}`]: 1,
    })
  );
  await assertFails(
    charlieDb.collection("conversations").doc("dm_alice_bob_new").update({
      [`typingBy.charlie_789`]: Date.now(),
    })
  );

  // Members can mute/unmute without bumping updatedAt; outsiders cannot.
  await assertSucceeds(
    aliceDb.collection("conversations").doc("dm_alice_bob_new").update({
      mutedBy: [ALICE_UID],
    })
  );
  await assertFails(
    charlieDb.collection("conversations").doc("dm_alice_bob_new").update({
      mutedBy: ["charlie_789"],
    })
  );
});

test("Directory lastSeenAtMs, owner-only blocked list, and create-only reports", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      username: "@alice",
      bio: "Online",
      online: false,
      lastSeenAtMs: Date.now() - 5000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner can block another user, cannot self-block, and outsiders cannot read/write.
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(BOB_UID).set({
      blockedUid: BOB_UID,
      displayName: "Bob",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(ALICE_UID).set({
      blockedUid: ALICE_UID,
      createdAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("blocked").doc(BOB_UID).get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("blocked").get()
  );

  // Authenticated users can create reports for themselves, but cannot read, list, update, or delete them.
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterUid: ALICE_UID,
      targetType: "conversation",
      targetId: "convo_1",
      reason: "Spam messages",
      details: "Repeated unwanted links",
      createdAt: now,
    })
  );
  await assertFails(
    bobDb.collection("reports").doc("rep_spoof").set({
      reporterUid: ALICE_UID,
      targetType: "user",
      targetId: BOB_UID,
      reason: "Impersonation",
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection("reports").doc("rep_1").get());
  await assertFails(aliceDb.collection("reports").get());
  await assertFails(aliceDb.collection("reports").doc("rep_1").delete());
});

test("Story privacy enforces visibility=private for non-Everyone and allowedViewerUids authorization", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const now = new Date(Date.now() - 1000);

  // Contacts & Close Friends MUST NOT be saved as public.
  await assertFails(
    aliceDb.collection("stories").doc("st_contacts_pub").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorInitials: "AL",
      text: "Leak attempt",
      emoji: "✨",
      backgroundPresetId: "cyber",
      privacy: "Contacts",
      visibility: "public",
      allowedViewerUids: [BOB_UID],
      reactions: {},
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("stories").doc("st_cf_pub").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorInitials: "AL",
      text: "Leak attempt 2",
      emoji: "✨",
      backgroundPresetId: "cyber",
      privacy: "Close Friends",
      visibility: "public",
      allowedViewerUids: [BOB_UID],
      reactions: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Only Me MUST NOT include allowedViewerUids.
  await assertFails(
    aliceDb.collection("stories").doc("st_onlyme_leak").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorInitials: "AL",
      text: "Private",
      emoji: "✨",
      backgroundPresetId: "cyber",
      privacy: "Only Me",
      visibility: "private",
      allowedViewerUids: [BOB_UID],
      reactions: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid private story shared explicitly with Bob via allowedViewerUids.
  await assertSucceeds(
    aliceDb.collection("stories").doc("st_shared").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorInitials: "AL",
      text: "Close circle update",
      emoji: "💜",
      backgroundPresetId: "violet",
      privacy: "Close Friends",
      visibility: "private",
      allowedViewerUids: [BOB_UID],
      reactions: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can get & list via allowedViewerUids; Charlie cannot.
  await assertSucceeds(bobDb.collection("stories").doc("st_shared").get());
  const bobShared = await assertSucceeds(
    bobDb.collection("stories").where("allowedViewerUids", "array-contains", BOB_UID).get()
  );
  assert.equal(bobShared.size, 1);
  await assertFails(charlieDb.collection("stories").doc("st_shared").get());
  const charlieShared = await assertSucceeds(
    charlieDb.collection("stories").where("allowedViewerUids", "array-contains", "charlie_789").get()
  );
  assert.equal(charlieShared.size, 0);
  const pubOnly = await assertSucceeds(
    charlieDb.collection("stories").where("visibility", "==", "public").get()
  );
  assert.equal(pubOnly.size, 0);
});

test("Story reactions allow only single allowed emoji +1 by authorized viewers", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("stories").doc("st_react").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorInitials: "AL",
      text: "React test",
      emoji: "🔥",
      backgroundPresetId: "cyber",
      privacy: "Close Friends",
      visibility: "private",
      allowedViewerUids: [BOB_UID],
      reactions: { "🔥": 1 },
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid single increment by authorized viewer Bob.
  await assertSucceeds(
    bobDb.collection("stories").doc("st_react").update({
      "reactions.🔥": 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid new allowed emoji starting at 1.
  await assertSucceeds(
    bobDb.collection("stories").doc("st_react").update({
      "reactions.💜": 1,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Unauthorized viewer Charlie cannot react.
  await assertFails(
    charlieDb.collection("stories").doc("st_react").update({
      "reactions.✨": 1,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Map wipe/replace, invalid emoji, decrement, and +10 jump all fail.
  await assertFails(
    bobDb.collection("stories").doc("st_react").update({
      reactions: {},
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    bobDb.collection("stories").doc("st_react").update({
      "reactions.💩": 1,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    bobDb.collection("stories").doc("st_react").update({
      "reactions.🔥": 1,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    bobDb.collection("stories").doc("st_react").update({
      "reactions.🔥": 12,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  // Multi-emoji change in one write fails.
  await assertFails(
    bobDb.collection("stories").doc("st_react").update({
      "reactions.🔥": 3,
      "reactions.❤️": 1,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("isStringList validates elements beyond index 0", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(
    aliceDb.collection("conversations").doc("convo_bad_list").set({
      title: "Bad List",
      conversationType: "group",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, 12345],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("conversations").doc("convo_bad_names").set({
      title: "Bad Names",
      conversationType: "group",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID],
      memberNames: ["Alice", "Bob", { evil: true }],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("stories").doc("st_bad_viewers").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorInitials: "AL",
      text: "Bad viewers",
      emoji: "✨",
      backgroundPresetId: "cyber",
      privacy: "Contacts",
      visibility: "private",
      allowedViewerUids: [BOB_UID, 99],
      reactions: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("stories").doc("st_bad_null").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorInitials: "AL",
      text: "Bad null viewer",
      emoji: "✨",
      backgroundPresetId: "cyber",
      privacy: "Contacts",
      visibility: "private",
      allowedViewerUids: [BOB_UID, null],
      reactions: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("stories").doc("st_bad_bool").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorInitials: "AL",
      text: "Bad bool viewer",
      emoji: "✨",
      backgroundPresetId: "cyber",
      privacy: "Contacts",
      visibility: "private",
      allowedViewerUids: [BOB_UID, true],
      reactions: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Full 50-element valid string list succeeds within expression budget.
  const fiftyMembers = [ALICE_UID, ...Array.from({ length: 49 }, (_, i) => `u_${i}`)];
  await assertSucceeds(
    aliceDb.collection("conversations").doc("convo_fifty").set({
      title: "Fifty",
      conversationType: "group",
      createdBy: ALICE_UID,
      memberUids: fiftyMembers,
      createdAt: now,
      updatedAt: now,
    })
  );
  // 50th element non-string fails.
  const badFifty = [...fiftyMembers.slice(0, 49), 42];
  await assertFails(
    aliceDb.collection("conversations").doc("convo_fifty_bad").set({
      title: "Fifty Bad",
      conversationType: "group",
      createdBy: ALICE_UID,
      memberUids: badFifty,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Conversations enforce per-UID pinnedBy, archivedBy, mutedBy, lastReadAtMsBy, typingBy, title, and lastSenderId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  // Direct chat created by Alice with Bob.
  await assertSucceeds(
    aliceDb.collection("conversations").doc("convo_dm").set({
      title: "Bob",
      conversationType: "direct",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      lastMessage: "Hi",
      lastSenderId: ALICE_UID,
      pinnedBy: [],
      archivedBy: [],
      mutedBy: [],
      lastReadAtMsBy: { [ALICE_UID]: 1000 },
      unreadCountBy: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      typingBy: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot pin/archive/mute on Bob's behalf.
  await assertFails(
    aliceDb.collection("conversations").doc("convo_dm").update({ pinnedBy: [BOB_UID] })
  );
  await assertFails(
    aliceDb.collection("conversations").doc("convo_dm").update({ archivedBy: [BOB_UID] })
  );
  await assertFails(
    aliceDb.collection("conversations").doc("convo_dm").update({ mutedBy: [BOB_UID] })
  );

  // Bob CAN pin/mute himself, then Alice CANNOT remove Bob.
  await assertSucceeds(
    bobDb.collection("conversations").doc("convo_dm").update({ pinnedBy: [BOB_UID] })
  );
  await assertFails(
    aliceDb.collection("conversations").doc("convo_dm").update({ pinnedBy: [] })
  );

  // Alice cannot mutate Bob's lastReadAtMsBy or typingBy.
  await assertFails(
    aliceDb.collection("conversations").doc("convo_dm").update({
      [`lastReadAtMsBy.${BOB_UID}`]: Date.now(),
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc("convo_dm").update({
      [`typingBy.${BOB_UID}`]: Date.now(),
    })
  );

  // Cannot rename a direct conversation.
  await assertFails(
    aliceDb.collection("conversations").doc("convo_dm").update({ title: "Spoofed" })
  );

  // Bob cannot spoof lastSenderId as Alice.
  await assertFails(
    bobDb.collection("conversations").doc("convo_dm").update({
      lastMessage: "Spoofed",
      lastSenderId: ALICE_UID,
      updatedAt: serverTimestamp(),
    })
  );

  // Legitimate sendMessage-style update by Bob succeeds.
  await assertSucceeds(
    bobDb.collection("conversations").doc("convo_dm").update({
      lastMessage: "Hey back!",
      lastSenderId: BOB_UID,
      [`lastReadAtMsBy.${BOB_UID}`]: Date.now(),
      [`unreadCountBy.${BOB_UID}`]: 0,
      [`unreadCountBy.${ALICE_UID}`]: 1,
      updatedAt: serverTimestamp(),
    })
  );

  // Group chat: creator Alice can rename, non-creator Bob cannot.
  await assertSucceeds(
    aliceDb.collection("conversations").doc("convo_grp").set({
      title: "Team",
      conversationType: "group",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc("convo_grp").update({ title: "Hijacked" })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc("convo_grp").update({ title: "Core Team" })
  );
});

test("Atomic /usernames reservation enforces uniqueness and ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Seed Alice & Bob accounts.
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      username: "@alice_tmp",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      username: "@bob_tmp",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Direct username change without reservation fails.
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "@nova_star",
      updatedAt: serverTimestamp(),
    })
  );

  // Atomic batch reserving /usernames/nova_star + updating users/{alice} succeeds.
  const aliceBatch = aliceDb.batch();
  aliceBatch.set(aliceDb.collection("usernames").doc("nova_star"), {
    userId: ALICE_UID,
    updatedAt: serverTimestamp(),
  });
  aliceBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    username: "@nova_star",
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(aliceBatch.commit());

  // Bob cannot hijack or overwrite nova_star, cannot list all usernames, cannot delete Alice's handle.
  await assertFails(
    bobDb.collection("usernames").doc("nova_star").set({
      userId: BOB_UID,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      username: "@nova_star",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(bobDb.collection("usernames").get());
  await assertFails(bobDb.collection("usernames").doc("nova_star").delete());

  // Alice can delete her own handle reservation.
  await assertSucceeds(aliceDb.collection("usernames").doc("nova_star").delete());
});

