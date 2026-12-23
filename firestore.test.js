const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const ADMIN_UID = "admin_uid_003";
const ADMIN_EMAIL = "mr.shipon6245@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function makeBotPayload(ownerId, overrides = {}) {
  const ts = nowPast(5000);
  return {
    ownerId,
    name: "Support Helper",
    username: "support_helper_bot",
    description: "Handles customer commands",
    maskedToken: "712345••••AbCd",
    encryptedToken: "ZW5jcnlwdGVkX3Rva2VuX2RhdGE=",
    tokenIv: "aXZfMTJfYnl0ZXM=",
    status: "stopped",
    executionMode: "polling",
    userRegistrationEnabled: true,
    referralEnabled: false,
    userCount: 0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write bots or users", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("bots").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("bots").doc("bot_1").set(makeBotPayload(ALICE_UID)));
});

test("User profile lifecycle and PII isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID, { email: "bob@gmail.com", email_verified: true }).firestore();
  const ts = nowPast(5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@gmail.com",
      status: "active",
      preferredLanguage: "en",
      themeMode: "dark",
      notificationsEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot read Alice's PII or list users
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").get());

  // Alice cannot self-suspend or change email
  await assertFails(alice.collection("users").doc(ALICE_UID).update({ status: "suspended", updatedAt: nowPast(1000) }));
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).update({ preferredLanguage: "bn", updatedAt: nowPast(1000) }));
});

test("Bots: owner CRUD, filtered queries, and cross-user denial", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(alice.collection("bots").doc("bot_alice").set(makeBotPayload(ALICE_UID)));

  // Reject ghost field & future timestamp
  await assertFails(alice.collection("bots").doc("bot_bad").set(makeBotPayload(ALICE_UID, { id: "bot_bad" })));
  await assertFails(alice.collection("bots").doc("bot_future").set(makeBotPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })));

  // Filtered query succeeds, unfiltered fails for non-admin
  await assertSucceeds(alice.collection("bots").where("ownerId", "==", ALICE_UID).get());
  await assertFails(alice.collection("bots").get());

  // Partial status update succeeds; ownerId mutation fails
  await assertSucceeds(alice.collection("bots").doc("bot_alice").update({ status: "running", updatedAt: nowPast(500) }));
  await assertFails(alice.collection("bots").doc("bot_alice").update({ ownerId: BOB_UID, updatedAt: nowPast(500) }));

  // Bob denied
  await assertFails(bob.collection("bots").doc("bot_alice").get());
  await assertFails(bob.collection("bots").doc("bot_alice").update({ status: "stopped", updatedAt: nowPast(500) }));
  await assertFails(bob.collection("bots").doc("bot_alice").delete());
});

test("Bot subcollections: PHP code, commands, files, logs respect owner isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast(4000);

  await assertSucceeds(alice.collection("bots").doc("bot_1").set(makeBotPayload(ALICE_UID)));
  await assertSucceeds(
    alice.collection("bots").doc("bot_1").collection("code").doc("main_php").set({
      ownerId: ALICE_UID,
      botId: "bot_1",
      fileName: "bot.php",
      content: "<?php if ($text == \"/start\") { sendMessage($chat_id, \"Hi\"); } ?>",
      language: "php",
      lastSyntaxStatus: "valid",
      version: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("bots").doc("bot_1").collection("code").where("ownerId", "==", ALICE_UID).get()
  );
  await assertFails(
    bob.collection("bots").doc("bot_1").collection("code").where("ownerId", "==", ALICE_UID).get()
  );
  await assertFails(
    bob.collection("bots").doc("bot_1").collection("logs").doc("log_x").set({
      ownerId: BOB_UID,
      botId: "bot_1",
      level: "info",
      source: "spoof",
      message: "bad",
      createdAt: ts,
    })
  );
});

test("Super Admin controls app_settings and blocks spoofed unverified emails", async () => {
  const admin = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const spoof = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const normal = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();

  const settings = {
    appName: "Easy Bot Manager",
    welcomeHeadline: "Manage Telegram Bots Easily",
    welcomeSubtitle: "Real API control and PHP code editor",
    accentPreset: "cyan",
    announcement: "Welcome to v1.0",
    maintenanceMode: false,
    appVersion: "1.0.0",
    updatedAt: nowPast(1000),
  };

  await assertFails(spoof.collection("app_settings").doc("global").set(settings));
  await assertFails(normal.collection("app_settings").doc("global").set(settings));
  await assertSucceeds(admin.collection("app_settings").doc("global").set(settings));
  await assertSucceeds(normal.collection("app_settings").doc("global").get());
  await assertSucceeds(admin.collection("bots").get());
});
