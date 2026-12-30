const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_01";
const BOB_UID = "bob_viewer_02";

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

function sampleWeek() {
  return {
    weekId: "week-1",
    name: "TUẦN 1",
    workers: [
      {
        workerId: "w-1",
        name: "Nguyễn Văn A",
        role: "thợ",
        wage: 600000,
        days: {
          cn: { base: 0, ot: 0 },
          t2: { base: 1, ot: 2 },
          t3: { base: 1, ot: 0 },
          t4: { base: 1, ot: 0 },
          t5: { base: 1, ot: 0 },
          t6: { base: 1, ot: 0 },
          t7: { base: 0.5, ot: 0 },
        },
      },
    ],
  };
}

test("Unauthenticated user: cannot read or write settings, projects, or shared_boards", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(unauthDb.collection("shared_boards").doc("BCC-ABC123").get());
  await assertFails(
    unauthDb.collection("shared_boards").doc("BCC-ABC123").set({
      ownerId: ALICE_UID,
      ownerName: "Trần Phạm Thành",
      scopeType: "project",
      scopeTitle: "Công trình Tân Phú",
      hoursPerDay: 8,
      otMultiplier: 1,
      projects: [],
      readOnly: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("UserSettings: owner can create and update settings; cross-user and shadow fields denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      hoursPerDay: 8,
      otMultiplier: 1,
      viewMode: "table",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      hoursPerDay: 8.5,
      otMultiplier: 1.5,
      viewMode: "cards",
      allProjectsShareCode: "BCC-ALL999",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      hoursPerDay: 10,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Projects: owner CRUD and subcollection list succeed; cross-user & invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Empty subcollection list succeeds for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Create valid project (mirrors Kotlin ProjectRepository payload without `id` key)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj-1")
      .set({
        userId: ALICE_UID,
        name: "Công trình Tân Phú",
        note: "Nhà phố 3 tầng",
        shareCode: "BCC-TP0001",
        activeWeekId: "week-1",
        weeks: [sampleWeek()],
        createdAt: created,
        updatedAt: created,
      })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj-1")
      .update({
        name: "Công trình Tân Phú - Giai đoạn 2",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject extra @DocumentId 'id' field on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj-2")
      .set({
        id: "proj-2",
        userId: ALICE_UID,
        name: "Test",
        note: "",
        activeWeekId: "week-1",
        weeks: [],
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj-future")
      .set({
        userId: ALICE_UID,
        name: "Future",
        note: "",
        activeWeekId: "week-1",
        weeks: [],
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  // Cross-user access denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj-1")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj-1")
      .delete()
  );
});

test("SharedBoard (Zalo Read-Only): owner publishes & updates; viewer can ONLY get by code and NEVER edit/delete/list", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const projectSnapshot = {
    projectId: "proj-1",
    name: "Công trình Tân Phú",
    note: "Nhà phố 3 tầng",
    activeWeekId: "week-1",
    weeks: [sampleWeek()],
  };

  // Owner creates always-saved read-only shared board
  await assertSucceeds(
    aliceDb.collection("shared_boards").doc("BCC-TP0001").set({
      ownerId: ALICE_UID,
      ownerName: "Trần Phạm Thành",
      scopeType: "project",
      scopeTitle: "Công trình Tân Phú",
      hoursPerDay: 8,
      otMultiplier: 1,
      projects: [projectSnapshot],
      readOnly: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner updates saved snapshot automatically when editing timesheet
  await assertSucceeds(
    aliceDb.collection("shared_boards").doc("BCC-TP0001").update({
      scopeTitle: "Công trình Tân Phú (Đã cập nhật)",
      projects: [projectSnapshot],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner filtered list succeeds; unfiltered list fails
  await assertSucceeds(
    aliceDb.collection("shared_boards").where("ownerId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("shared_boards").get());

  // Viewer (Bob from Zalo) CAN read exact share code (READ-ONLY)
  await assertSucceeds(
    bobDb.collection("shared_boards").doc("BCC-TP0001").get()
  );

  // Viewer CANNOT list/scrape other people's shared boards
  await assertFails(bobDb.collection("shared_boards").get());
  await assertFails(
    bobDb.collection("shared_boards").where("ownerId", "==", ALICE_UID).get()
  );

  // Viewer CANNOT edit, overwrite, or delete the shared board!
  await assertFails(
    bobDb.collection("shared_boards").doc("BCC-TP0001").update({
      scopeTitle: "Bị chỉnh sửa trái phép",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("shared_boards").doc("BCC-TP0001").delete()
  );

  // Even owner cannot set readOnly = false
  await assertFails(
    aliceDb.collection("shared_boards").doc("BCC-TP0001").update({
      readOnly: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
