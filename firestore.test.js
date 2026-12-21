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
const CHARLIE_UID = "charlie_uid_003";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function futureTime(offsetMs = 60000) {
  return new Date(Date.now() + offsetMs);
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

// ==================== UNAUTHENTICATED DENIAL ====================

test("Unauthenticated user cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = pastTime();

  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("personalTrackers").get()
  );
  await assertFails(
    db
      .collection("users")
      .doc(ALICE_UID)
      .collection("personalTrackers")
      .doc("t1")
      .set({
        targetAmount: 25,
        itemName: "sayfa kitap",
        active: true,
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertFails(db.collection("groupTrackers").doc("K7M4P2").get());
  await assertFails(db.collection("groupTrackers").get());
});

// ==================== PERSONAL TRACKERS & COMPLETIONS ====================

test("Personal trackers: owner create, list, partial update, delete succeed; cross-user & bad payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTime(5000);

  // Valid Kotlin-mirrored create payload (no 'id' key)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personalTrackers")
      .doc("tracker_1")
      .set({
        targetAmount: 25,
        itemName: "sayfa kitap",
        active: true,
        enabled: true,
        startDateIso: "2026-12-19",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Owner list query succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personalTrackers")
      .get()
  );

  // Partial update preserving createdAt succeeds (edit + toggle enabled)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personalTrackers")
      .doc("tracker_1")
      .update({
        targetAmount: 30,
        itemName: "sayfa roman",
        active: false,
        enabled: false,
        updatedAt: pastTime(1000),
      })
  );

  // Reject ghost field ("id") on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personalTrackers")
      .doc("tracker_bad")
      .set({
        id: "tracker_bad",
        targetAmount: 10,
        itemName: "sayfa",
        active: true,
        enabled: true,
        startDateIso: "2026-12-19",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personalTrackers")
      .doc("tracker_future")
      .set({
        targetAmount: 10,
        itemName: "sayfa",
        active: true,
        enabled: true,
        startDateIso: "2026-12-19",
        createdAt: futureTime(),
        updatedAt: futureTime(),
      })
  );

  // Reject createdAt mutation on update
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personalTrackers")
      .doc("tracker_1")
      .update({
        createdAt: pastTime(500),
        updatedAt: pastTime(500),
      })
  );

  // Cross-user isolation
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personalTrackers")
      .doc("tracker_1")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personalTrackers")
      .get()
  );

  // Valid completion referencing existing tracker succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personalCompletions")
      .doc("tracker_1_2026-12-18")
      .set({
        trackerId: "tracker_1",
        dateIso: "2026-12-18",
        createdAt: pastTime(1000),
      })
  );

  // Orphaned completion referencing nonexistent tracker fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personalCompletions")
      .doc("missing_2026-12-18")
      .set({
        trackerId: "does_not_exist",
        dateIso: "2026-12-18",
        createdAt: pastTime(1000),
      })
  );

  // Owner can undo completion and delete personal tracker
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personalCompletions")
      .doc("tracker_1_2026-12-18")
      .delete()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personalTrackers")
      .doc("tracker_1")
      .delete()
  );

  // User preferences create & pausedGroupIds toggle succeed
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set({
        userId: ALICE_UID,
        displayName: "Ayşe",
        pausedGroupIds: [],
        createdAt: created,
        updatedAt: created,
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({
        pausedGroupIds: ["K7M4P2"],
        updatedAt: pastTime(500),
      })
  );
});

// ==================== SHARED GROUP TRACKERS (TOPLU TAKIP) ====================

test("Group trackers: create, filtered list, invite join, daily shared Okudum, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = pastTime(5000);
  const code = "K7M4P2";

  // 1. Alice creates a shared reading group
  await assertSucceeds(
    aliceDb
      .collection("groupTrackers")
      .doc(code)
      .set({
        ownerId: ALICE_UID,
        inviteCode: code,
        itemName: "cüz",
        totalParts: 30,
        participantCount: 5,
        dailyQuota: 1,
        startDateIso: "2026-12-18",
        memberUids: [ALICE_UID],
        memberNames: { [ALICE_UID]: "Ayşe" },
        memberPositions: { [ALICE_UID]: 1 },
        createdAt: created,
        updatedAt: created,
      })
  );

  // 2. Filtered Kotlin query succeeds; unfiltered list fails
  await assertSucceeds(
    aliceDb
      .collection("groupTrackers")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(aliceDb.collection("groupTrackers").get());
  await assertFails(bobDb.collection("groupTrackers").get());

  // 3. Bob looks up group by invite code and joins strictly as himself
  await assertSucceeds(bobDb.collection("groupTrackers").doc(code).get());
  await assertSucceeds(
    bobDb
      .collection("groupTrackers")
      .doc(code)
      .update({
        memberUids: [ALICE_UID, BOB_UID],
        memberNames: { [ALICE_UID]: "Ayşe", [BOB_UID]: "Mehmet" },
        memberPositions: { [ALICE_UID]: 1, [BOB_UID]: 2 },
        updatedAt: pastTime(2000),
      })
  );

  // 4. Charlie (non-member) cannot hijack Alice's member entry or read daily completions
  await assertFails(
    charlieDb
      .collection("groupTrackers")
      .doc(code)
      .update({
        memberUids: [CHARLIE_UID],
        memberNames: { [CHARLIE_UID]: "Hacker" },
        memberPositions: { [CHARLIE_UID]: 1 },
        updatedAt: pastTime(1000),
      })
  );
  await assertFails(
    charlieDb
      .collection("groupTrackers")
      .doc(code)
      .collection("days")
      .doc("2026-12-18")
      .get()
  );

  // 5. Alice presses Okudum: creates daily status doc + personal groupLog
  await assertSucceeds(
    aliceDb
      .collection("groupTrackers")
      .doc(code)
      .collection("days")
      .doc("2026-12-18")
      .set({
        dateIso: "2026-12-18",
        completedUids: [ALICE_UID],
        completedNames: { [ALICE_UID]: "Ayşe" },
        createdAt: pastTime(1500),
        updatedAt: pastTime(1500),
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("groupLogs")
      .doc(`${code}_2026-12-18`)
      .set({
        groupId: code,
        dateIso: "2026-12-18",
        rangeText: "1",
        createdAt: pastTime(1500),
      })
  );

  // 6. Bob presses Okudum: updates daily status doc adding strictly himself
  await assertSucceeds(
    bobDb
      .collection("groupTrackers")
      .doc(code)
      .collection("days")
      .doc("2026-12-18")
      .update({
        completedUids: [ALICE_UID, BOB_UID],
        completedNames: { [ALICE_UID]: "Ayşe", [BOB_UID]: "Mehmet" },
        updatedAt: pastTime(1000),
      })
  );

  // 7. Bob cannot remove Alice's completion, only his own
  await assertFails(
    bobDb
      .collection("groupTrackers")
      .doc(code)
      .collection("days")
      .doc("2026-12-18")
      .update({
        completedUids: [BOB_UID],
        completedNames: { [BOB_UID]: "Mehmet" },
        updatedAt: pastTime(500),
      })
  );

  // Bob can undo his own completion
  await assertSucceeds(
    bobDb
      .collection("groupTrackers")
      .doc(code)
      .collection("days")
      .doc("2026-12-18")
      .update({
        completedUids: [ALICE_UID],
        completedNames: { [ALICE_UID]: "Ayşe" },
        updatedAt: pastTime(500),
      })
  );

  // Group members can list daily statuses for multi-day calendar rings; non-members are denied
  await assertSucceeds(
    aliceDb.collection("groupTrackers").doc(code).collection("days").get()
  );
  await assertFails(
    charlieDb.collection("groupTrackers").doc(code).collection("days").get()
  );

  // Non-owner Bob cannot delete group, but can leave it
  await assertFails(bobDb.collection("groupTrackers").doc(code).delete());
  await assertSucceeds(
    bobDb
      .collection("groupTrackers")
      .doc(code)
      .update({
        memberUids: [ALICE_UID],
        memberNames: { [ALICE_UID]: "Ayşe" },
        memberPositions: { [ALICE_UID]: 1 },
        updatedAt: pastTime(200),
      })
  );
});

test("Group real-time mirror sync (memberLastCompletedIso) and full parameter/position edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTime(5000);
  const code = "SYNC42";

  // 1. Legacy group (without timeZoneId or memberLastCompletedIso) created by Alice
  await assertSucceeds(
    aliceDb
      .collection("groupTrackers")
      .doc(code)
      .set({
        ownerId: ALICE_UID,
        inviteCode: code,
        itemName: "parça",
        totalParts: 100,
        participantCount: 10,
        dailyQuota: 10,
        startDateIso: "2026-12-19",
        memberUids: [ALICE_UID],
        memberNames: { [ALICE_UID]: "Ayşe" },
        memberPositions: { [ALICE_UID]: 3 },
        createdAt: created,
        updatedAt: created,
      })
  );

  // Bob joins with slot 2
  await assertSucceeds(
    bobDb
      .collection("groupTrackers")
      .doc(code)
      .update({
        memberUids: [ALICE_UID, BOB_UID],
        memberNames: { [ALICE_UID]: "Ayşe", [BOB_UID]: "Mehmet" },
        memberPositions: { [ALICE_UID]: 3, [BOB_UID]: 2 },
        updatedAt: pastTime(3000),
      })
  );

  // 2. Alice mirrors her daily completion onto legacy group doc (creates memberLastCompletedIso map)
  await assertSucceeds(
    aliceDb
      .collection("groupTrackers")
      .doc(code)
      .update({
        [`memberLastCompletedIso.${ALICE_UID}`]: "2026-12-19",
        [`memberNames.${ALICE_UID}`]: "Ayşe",
        updatedAt: pastTime(2000),
      })
  );

  // 3. Bob mirrors his daily completion onto group doc without disturbing Alice's entry
  await assertSucceeds(
    bobDb
      .collection("groupTrackers")
      .doc(code)
      .update({
        [`memberLastCompletedIso.${BOB_UID}`]: "2026-12-19",
        [`memberNames.${BOB_UID}`]: "Mehmet",
        updatedAt: pastTime(1500),
      })
  );

  // 4. Bob cannot tamper with Alice's memberLastCompletedIso or memberPositions
  await assertFails(
    bobDb
      .collection("groupTrackers")
      .doc(code)
      .update({
        [`memberLastCompletedIso.${ALICE_UID}`]: "",
        updatedAt: pastTime(1000),
      })
  );
  await assertFails(
    bobDb
      .collection("groupTrackers")
      .doc(code)
      .update({
        [`memberPositions.${ALICE_UID}`]: 1,
        updatedAt: pastTime(1000),
      })
  );

  // 5. Bob can undo his own completion mirror and update his own slot position
  await assertSucceeds(
    bobDb
      .collection("groupTrackers")
      .doc(code)
      .update({
        [`memberLastCompletedIso.${BOB_UID}`]: "",
        updatedAt: pastTime(900),
      })
  );
  await assertSucceeds(
    bobDb
      .collection("groupTrackers")
      .doc(code)
      .update({
        [`memberPositions.${BOB_UID}`]: 4,
        updatedAt: pastTime(800),
      })
  );

  // 6. Non-owner Bob cannot change shared group settings (totalParts/dailyQuota/itemName)
  await assertFails(
    bobDb
      .collection("groupTrackers")
      .doc(code)
      .update({
        totalParts: 200,
        updatedAt: pastTime(700),
      })
  );

  // 7. Owner Alice can edit all group parameters + her own position + backfill timeZoneId
  await assertSucceeds(
    aliceDb
      .collection("groupTrackers")
      .doc(code)
      .update({
        itemName: "sayfa",
        totalParts: 200,
        participantCount: 10,
        dailyQuota: 20,
        [`memberPositions.${ALICE_UID}`]: 5,
        timeZoneId: "Europe/Istanbul",
        updatedAt: pastTime(600),
      })
  );

  // 8. Owner Alice can create a brand-new group with timeZoneId and empty memberLastCompletedIso
  await assertSucceeds(
    aliceDb
      .collection("groupTrackers")
      .doc("NEW999")
      .set({
        ownerId: ALICE_UID,
        inviteCode: "NEW999",
        itemName: "cüz",
        totalParts: 30,
        participantCount: 5,
        dailyQuota: 1,
        startDateIso: "2026-12-19",
        timeZoneId: "Europe/Istanbul",
        memberUids: [ALICE_UID],
        memberNames: { [ALICE_UID]: "Ayşe" },
        memberPositions: { [ALICE_UID]: 1 },
        memberLastCompletedIso: {},
        createdAt: pastTime(500),
        updatedAt: pastTime(500),
      })
  );
});
