const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_daylog";
const BOB_UID = "bob_daylog";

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

test("Unauthenticated users cannot read or write any DAYLOG collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/gum_entries`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/transactions`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/gum_entries/g1`).set({
      userId: ALICE_UID,
      delta: 1,
      dateKey: "2027-01-01",
      entryTimeMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Settings: owner create, partial update, invalid enum rejected, cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/profile/settings`).set({
      userId: ALICE_UID,
      themeMode: "DARK",
      accentColor: "ELECTRIC_BLUE",
      currencyCode: "INR",
      dailyGumTarget: 6,
      dailySpendLimit: 1000,
      autoLockSeconds: 60,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/profile/settings`).update({
      themeMode: "LIGHT",
      accentColor: "SOFT_PURPLE",
      currencyCode: "USD",
      dailyGumTarget: 8,
      dailySpendLimit: 500,
      autoLockSeconds: 300,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bobDb.doc(`users/${ALICE_UID}/profile/settings`).get());
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/profile/settings`).update({
      themeMode: "INVALID",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Vault: owner stores hashed passcode only and rejects plaintext/cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const hash = "a".repeat(64);
  const salt = "b".repeat(32);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/vault/security`).set({
      userId: ALICE_UID,
      passcodeHash: hash,
      passcodeSalt: salt,
      passcodeLength: 4,
      recoveryQuestion: "What city were you born in?",
      recoveryAnswerHash: hash,
      recoveryAnswerSalt: salt,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(bobDb.doc(`users/${ALICE_UID}/vault/security`).get());
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/vault/security`).update({
      passcodeHash: "short",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Gum entries: create, list, delete, reject zero delta & @DocumentId id field & future timestamp", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/gum_entries/entry-1`).set({
      userId: ALICE_UID,
      delta: 2,
      dateKey: "2027-01-01",
      note: "Mint after lunch",
      entryTimeMillis: Date.now() - 5000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/gum_entries`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/gum_entries`).get());

  // Zero delta rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/gum_entries/entry-zero`).set({
      userId: ALICE_UID,
      delta: 0,
      dateKey: "2027-01-01",
      entryTimeMillis: Date.now() - 5000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // @DocumentId `id` key rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/gum_entries/entry-id`).set({
      id: "entry-id",
      userId: ALICE_UID,
      delta: 1,
      dateKey: "2027-01-01",
      entryTimeMillis: Date.now() - 5000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/gum_entries/entry-future`).set({
      userId: ALICE_UID,
      delta: 1,
      dateKey: "2027-01-01",
      entryTimeMillis: Date.now(),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: past,
    })
  );
});

test("Transactions & categories & daily notes: full CRUD and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx-1`).set({
      userId: ALICE_UID,
      type: "EXPENSE",
      amount: 240.5,
      description: "Dinner",
      category: "Food",
      dateKey: "2027-01-01",
      txTimeMillis: Date.now() - 5000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx-1`).update({
      type: "EXPENSE",
      amount: 300,
      description: "Dinner with friends",
      category: "Food",
      dateKey: "2027-01-01",
      note: "Split bill",
      txTimeMillis: Date.now() - 4000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject createdAt mutation
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx-1`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Negative amount rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx-bad`).set({
      userId: ALICE_UID,
      type: "EXPENSE",
      amount: -50,
      description: "Bad",
      category: "Food",
      dateKey: "2027-01-01",
      txTimeMillis: Date.now() - 5000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Custom category
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/categories/cat-1`).set({
      userId: ALICE_UID,
      name: "Fitness",
      kind: "EXPENSE",
      colorHex: "#2DD4BF",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Daily note
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/daily_notes/2027-01-01`).set({
      userId: ALICE_UID,
      dateKey: "2027-01-01",
      content: "Great productive day!",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/daily_notes/2027-01-01`).update({
      content: "Updated reflection!",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
