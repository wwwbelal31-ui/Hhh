const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user: cannot read or write user settings, shortcuts, or logs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      wakeWord: "يا ذكي",
      autoAnnounceCaller: true,
      speakResponses: true,
      offlineOnlyMode: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("shortcuts").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("command_logs").get()
  );
});

test("Authenticated owner: valid UserSettings create & partial update succeed; ghost/tampered writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const userDoc = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    userDoc.set({
      userId: ALICE_UID,
      displayName: "Alice",
      wakeWord: "يا ذكي",
      autoAnnounceCaller: true,
      speakResponses: true,
      offlineOnlyMode: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(userDoc.get());

  await assertSucceeds(
    userDoc.update({
      wakeWord: "يا مساعد",
      offlineOnlyMode: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field (shadow update)
  await assertFails(
    userDoc.update({
      wakeWord: "يا ذكي",
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    userDoc.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    userDoc.update({
      wakeWord: "يا ذكي",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject empty wakeWord
  await assertFails(
    userDoc.update({
      wakeWord: "",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner: valid CustomShortcut create, list, update, delete succeed; @DocumentId id key rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const shortcutsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("shortcuts");

  await assertSucceeds(
    shortcutsCol.doc("shortcut_1").set({
      userId: ALICE_UID,
      triggerPhrase: "افتح شغلي",
      normalizedTrigger: "افتح شغلي",
      targetPackage: "com.whatsapp",
      targetAppName: "WhatsApp",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(shortcutsCol.get());

  await assertSucceeds(
    shortcutsCol.doc("shortcut_1").update({
      triggerPhrase: "افتح واتساب",
      normalizedTrigger: "افتح واتساب",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject storing @DocumentId `id` field inside document body
  await assertFails(
    shortcutsCol.doc("shortcut_2").set({
      id: "shortcut_2",
      userId: ALICE_UID,
      triggerPhrase: "افتح يوتيوب",
      normalizedTrigger: "افتح يوتيوب",
      targetPackage: "com.google.android.youtube",
      targetAppName: "YouTube",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(shortcutsCol.doc("shortcut_1").delete());
});

test("Authenticated owner: valid CommandLog create, list, delete succeed; update is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const logsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("command_logs");

  await assertSucceeds(
    logsCol.doc("log_1").set({
      userId: ALICE_UID,
      userQuery: "يا ذكي شغل الكشاف",
      assistantReply: "تم تشغيل الكشاف.",
      offlineLocal: true,
      actionCategory: "الجهاز",
      createdAt: created,
    })
  );

  await assertSucceeds(logsCol.orderBy("createdAt", "desc").limit(40).get());

  await assertFails(
    logsCol.doc("log_1").update({
      assistantReply: "tampered",
    })
  );

  await assertSucceeds(logsCol.doc("log_1").delete());
});

test("Cross-user isolation: Bob cannot access or modify Alice's settings, shortcuts, or logs", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const past = new Date(Date.now() - 10000);
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      wakeWord: "يا ذكي",
      autoAnnounceCaller: true,
      speakResponses: true,
      offlineOnlyMode: false,
      createdAt: past,
      updatedAt: past,
    });
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("shortcuts")
      .doc("sc_1")
      .set({
        userId: ALICE_UID,
        triggerPhrase: "افتح شغلي",
        normalizedTrigger: "افتح شغلي",
        targetPackage: "com.whatsapp",
        targetAppName: "WhatsApp",
        createdAt: past,
        updatedAt: past,
      });
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("command_logs")
      .doc("lg_1")
      .set({
        userId: ALICE_UID,
        userQuery: "من المتصل",
        assistantReply: "لا توجد مكالمات.",
        offlineLocal: true,
        actionCategory: "مكالمات",
        createdAt: past,
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      wakeWord: "hijack",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("shortcuts").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("shortcuts")
      .doc("sc_1")
      .delete()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("command_logs").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("command_logs")
      .doc("lg_2")
      .set({
        userId: ALICE_UID,
        userQuery: "spoof",
        assistantReply: "spoof",
        offlineLocal: true,
        actionCategory: "محلي",
        createdAt: new Date(Date.now() - 1000),
      })
  );
});
