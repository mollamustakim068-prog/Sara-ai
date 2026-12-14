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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write profiles or entitlements", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("entitlements").doc("license").get()
  );
});

test("Authenticated user can create profile, lock name once, and cannot unlock or rename afterward", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      displayName: "Alice",
      voicePersona: "SARA",
      assistantName: "Sarajivkon",
      nameLocked: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Lock name once
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      assistantName: "Aura",
      nameLocked: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Subsequent rename attempt must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      assistantName: "ChangedAgain",
      nameLocked: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user access to profiles and entitlements is denied", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("entitlements").doc("license").set({
      userId: ALICE_UID,
      planTier: "PRO_PROMO",
      promoCodeHash: "a".repeat(64),
      trialStartAt: now,
      dailyDate: "2026-12-14",
      dailyUsedSeconds: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can meter daily trial seconds and upgrade once with valid promo hash", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const licenseRef = aliceDb.collection("users").doc(ALICE_UID).collection("entitlements").doc("license");

  await assertSucceeds(
    licenseRef.set({
      userId: ALICE_UID,
      planTier: "FREE_TRIAL",
      promoCodeHash: "",
      trialStartAt: now,
      dailyDate: "2026-12-14",
      dailyUsedSeconds: 120,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    licenseRef.update({
      dailyUsedSeconds: 240,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid promo upgrade without 64-char SHA-256 hash
  await assertFails(
    licenseRef.update({
      planTier: "PRO_PROMO",
      promoCodeHash: "short",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid promo upgrade succeeds
  await assertSucceeds(
    licenseRef.update({
      planTier: "PRO_PROMO",
      promoCodeHash: "b".repeat(64),
      updatedAt: new Date(Date.now() - 300),
    })
  );
});
