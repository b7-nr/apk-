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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function validDevicePayload(uid, now) {
  return {
    userId: uid,
    name: "راوتر الصالة",
    category: "NETWORK",
    brand: "TP-Link",
    model: "Archer AX55",
    serialNumber: "SN123456789",
    barcode: "6935364072711",
    location: "غرفة المعيشة",
    storeName: "جرير",
    purchaseDateEpochDay: 20400,
    warrantyMonths: 24,
    purchasePrice: 449.0,
    maintenanceIntervalDays: 180,
    lastMaintenanceEpochDay: 20400,
    summary: "راوتر رئيسي يدعم Wi-Fi 6",
    repairsCount: 0,
    notesCount: 0,
    totalRepairCost: 0.0,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write devices or settings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_1").set(validDevicePayload(ALICE_UID, past))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("profile").doc("settings").get()
  );
});

test("Owner can create, list, update, and delete device matching Kotlin schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const devRef = aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_1");

  await assertSucceeds(devRef.set(validDevicePayload(ALICE_UID, created)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("devices").get());

  // Partial metadata update preserving createdAt and userId
  await assertSucceeds(
    devRef.update({
      name: "راوتر الدور الأرضي",
      location: "المدخل",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost/extra field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_ghost").set({
      ...validDevicePayload(ALICE_UID, created),
      isAdmin: true,
    })
  );

  // Reject @DocumentId `id` field inside document body
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_with_id").set({
      ...validDevicePayload(ALICE_UID, created),
      id: "dev_with_id",
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_future").set(
      validDevicePayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // Reject immutable createdAt modification
  await assertFails(
    devRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid category enum
  await assertFails(
    devRef.update({
      category: "INVALID_CATEGORY",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(devRef.delete());
});

test("Cross-user access is strictly denied across devices, repairs, and notes", async () => {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).collection("devices").doc("bob_dev").set(validDevicePayload(BOB_UID, past));
    await db.collection("users").doc(BOB_UID).collection("devices").doc("bob_dev").collection("notes").doc("note_1").set({
      userId: BOB_UID,
      deviceId: "bob_dev",
      title: "كلمة مرور الإعدادات",
      noteType: "NETWORK",
      content: "IP: 192.168.1.1",
      quickValue: "192.168.1.1",
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("devices").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("devices").doc("bob_dev").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("devices").doc("bob_dev").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("devices").doc("bob_dev").collection("notes").get()
  );
});

test("Repairs and notes require existing parent device and validate schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 10000);
  const devRef = aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_parent");

  // Orphaned repair without parent device fails
  await assertFails(
    devRef.collection("repairs").doc("rep_orphan").set({
      userId: ALICE_UID,
      deviceId: "dev_parent",
      title: "تغيير محول كهرباء",
      entryType: "PART_CHANGE",
      eventEpochDay: 20410,
      cost: 85.0,
      technician: "مركز الصيانة",
      details: "استبدال المحول الأصلي 12V",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Create parent device first
  await assertSucceeds(devRef.set(validDevicePayload(ALICE_UID, past)));

  // Now creating repair and note succeed
  await assertSucceeds(
    devRef.collection("repairs").doc("rep_1").set({
      userId: ALICE_UID,
      deviceId: "dev_parent",
      title: "تغيير محول كهرباء",
      entryType: "PART_CHANGE",
      eventEpochDay: 20410,
      cost: 85.0,
      technician: "مركز الصيانة",
      details: "استبدال المحول الأصلي 12V",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    devRef.collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      deviceId: "dev_parent",
      title: "كود إعادة الضبط المصنعي",
      noteType: "FACTORY_RESET",
      content: "اضغط زر Reset لمدة 10 ثوانٍ ثم ادخل على الصفحة",
      quickValue: "192.168.0.1",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Update aggregate counters on parent device
  await assertSucceeds(
    devRef.update({
      repairsCount: 1,
      totalRepairCost: 85.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List subcollections
  await assertSucceeds(devRef.collection("repairs").get());
  await assertSucceeds(devRef.collection("notes").get());

  // User settings CRUD
  const settingsRef = aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("settings");
  await assertSucceeds(
    settingsRef.set({
      userId: ALICE_UID,
      warrantyAlertDays: 30,
      maintenanceAlertDays: 7,
      notificationsEnabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    settingsRef.update({
      warrantyAlertDays: 60,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("other_doc").set({
      userId: ALICE_UID,
      warrantyAlertDays: 30,
      maintenanceAlertDays: 7,
      notificationsEnabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );
});
