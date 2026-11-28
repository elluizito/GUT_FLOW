const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: "127.0.0.1",
      port: 8085,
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

test("Unauthenticated user: cannot read user profile", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
});

test("Authenticated user: can create and read their own profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      xp: 0,
      level: 1,
      currentStreak: 1,
      planTier: "free",
      isPro: false,
      subscriptionStatus: "inactive",
      subscriptionProductId: "",
      streakShields: 0,
      customFocusMinutes: 25,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
});

test("User profile: rejects invalid planTier enum value", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      planTier: "hacked_vip_tier",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Authenticated user: cannot read or write another user profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      email: "bob@example.com",
      createdAt: new Date(),
      updatedAt: new Date(),
    })
  );
});

test("Authenticated user: cannot enumerate all users (list forbidden)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").get());
});

test("Tasks: Alice can create and list her own tasks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Corrigir bug crítico",
      category: "Trabalho",
      gravity: 5,
      urgency: 5,
      trend: 4,
      gutScore: 100,
      isCompleted: false,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );
});

test("Tasks: Bob cannot read or modify Alice's tasks", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Segredo de Alice",
      gravity: 3,
      urgency: 3,
      trend: 3,
      gutScore: 27,
      isCompleted: false,
      createdAt: new Date(),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );
});

test("BillingRecords: Alice can create valid record, cannot delete it, and Bob cannot read it", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();
  const recRef = aliceDb.collection("users").doc(ALICE_UID).collection("billingRecords").doc("order_1");

  await assertSucceeds(
    recRef.set({
      userId: ALICE_UID,
      productId: "gutflow_pro_annual",
      orderId: "GPA.1234-5678-9012",
      purchaseType: "subs",
      status: "acknowledged",
      acknowledged: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject invalid SKU
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("billingRecords").doc("order_bad").set({
      userId: ALICE_UID,
      productId: "unknown_sku",
      purchaseType: "subs",
      status: "purchased",
      acknowledged: false,
      createdAt: now,
    })
  );

  // Cannot delete audit trail
  await assertFails(recRef.delete());

  // Cross-user read denied
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("billingRecords").doc("order_1").get()
  );
});
