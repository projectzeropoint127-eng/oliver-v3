const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function validProfilePayload(uid, ts) {
  return {
    userId: uid,
    displayName: "Alex",
    preferredLanguage: "en",
    aiModelTier: "GENERAL",
    characterOutfit: "STUDIO_CASUAL",
    environmentPreset: "ADAPTIVE_STUDIO",
    performanceQuality: "BALANCED",
    voiceEnabled: true,
    voicePitch: 1.0,
    voiceSpeed: 1.0,
    memoryPersistenceEnabled: true,
    cameraPerceptionEnabled: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user cannot read or write profiles, memories, or conversations", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, past)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get());
});

test("Owner can create and partially update profile; rejects ghost fields and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      environmentPreset: "MIDNIGHT_OBSERVATORY",
      voicePitch: 1.15,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      aiModelTier: "INVALID_TIER",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user access to profile, memories, and conversations is denied", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, created));
    await db.collection("users").doc(BOB_UID).collection("memories").doc("mem_1").set({
      userId: BOB_UID,
      category: "PREFERENCE",
      title: "Tea preference",
      content: "Prefers green tea in the morning.",
      importance: 3,
      source: "USER_ADDED",
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("memories").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("memories").doc("mem_2").set({
      userId: ALICE_UID,
      category: "FACT",
      title: "Hijack",
      content: "Spoofed write",
      importance: 1,
      source: "USER_ADDED",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Owner can manage memories, conversation sessions, and messages with strict schema validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Empty collection list succeeds on /users/{uid}/memories
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("memories").get());

  // Create memory without @DocumentId 'id' field
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      category: "PROJECT",
      title: "Oliver Android App",
      content: "Building Phase 1 with Jetpack Compose and Gemini.",
      importance: 5,
      source: "CONVERSATION",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject memory with extra @DocumentId 'id' field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_bad").set({
      id: "mem_bad",
      userId: ALICE_UID,
      category: "FACT",
      title: "Bad",
      content: "Should fail",
      importance: 2,
      source: "USER_ADDED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create conversation session & message
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("sess_1").set({
      userId: ALICE_UID,
      title: "Studio Session",
      summary: "Initial greeting and setup.",
      lastEmotion: "HAPPY",
      messageCount: 1,
      modelUsed: "gemini-4-hydrogen",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("sess_1")
      .collection("messages").doc("msg_1").set({
        userId: ALICE_UID,
        role: "USER",
        text: "Hey Oliver, how are you doing today?",
        modelId: "gemini-4-hydrogen",
        emotion: "NEUTRAL",
        hasAttachment: false,
        summarized: false,
        createdAt: created,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("sess_1")
      .collection("messages").doc("msg_1").update({
        summarized: true,
      })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_future").set({
      userId: ALICE_UID,
      category: "FACT",
      title: "Future",
      content: "Timestamp tampering",
      importance: 1,
      source: "USER_ADDED",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
