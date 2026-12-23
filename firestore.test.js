const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_01";
const BOB_UID = "bob_uid_02";
const CAROL_UID = "carol_uid_03";
const ROOM_CODE = "LTR84K";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function makePlayerEntry(callsign, team = "COBALT") {
  return {
    callsign,
    team,
    blaster: "PULSE",
    health: 100,
    tags: 0,
    hits: 0,
    shots: 0,
    deaths: 0,
    streak: 0,
  };
}

function makeRoomPayload(hostUid, hostCallsign, ts) {
  return {
    hostUid,
    hostCallsign,
    mode: "FREE_FOR_ALL",
    detectionMode: "DUAL",
    durationSec: 180,
    status: "WAITING",
    memberUids: [hostUid],
    players: {
      [hostUid]: makePlayerEntry(hostCallsign, "COBALT"),
    },
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users are denied everywhere", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("rooms").doc(ROOM_CODE).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("rooms").doc(ROOM_CODE).set(
      makeRoomPayload(ALICE_UID, "NOVA", new Date(Date.now() - 1000))
    )
  );
});

test("User profile and match history enforce strict owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      callsign: "NOVA_01",
      team: "COBALT",
      blaster: "PULSE",
      targetPreset: "CRIMSON",
      soundEnabled: true,
      hapticsEnabled: true,
      torchFlashEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or write Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ callsign: "HACKED" }));

  // Alice can write & list her own match logs
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("m1").set({
      userId: ALICE_UID,
      modeLabel: "FREE-FOR-ALL",
      roomCode: ROOM_CODE,
      tags: 5,
      hits: 14,
      shotsFired: 20,
      accuracyPercent: 70,
      damageDealt: 350,
      deaths: 1,
      bestStreak: 3,
      rivalCount: 2,
      won: true,
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("matches").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("matches").get());
});

test("Online room creation, join, own-stat update, host start/end, and terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts1 = new Date(Date.now() - 5000);
  const ts2 = new Date(Date.now() - 3000);
  const ts3 = new Date(Date.now() - 1000);

  // Alice hosts room
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_CODE).set(makeRoomPayload(ALICE_UID, "NOVA_01", ts1))
  );

  // Unfiltered rooms list fails; filtered memberUids list succeeds
  await assertFails(aliceDb.collection("rooms").get());
  await assertSucceeds(
    aliceDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Bob joins room (adds only himself)
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_CODE).update({
      memberUids: [ALICE_UID, BOB_UID],
      [`players.${BOB_UID}`]: makePlayerEntry("VIPER_02", "HYPER_CYAN"),
      updatedAt: ts2,
    })
  );

  // Bob cannot tamper with Alice's player entry
  await assertFails(
    bobDb.collection("rooms").doc(ROOM_CODE).update({
      [`players.${ALICE_UID}.health`]: 0,
      updatedAt: ts3,
    })
  );

  // Bob cannot start match (only host can)
  await assertFails(
    bobDb.collection("rooms").doc(ROOM_CODE).update({
      status: "ACTIVE",
      matchStartedAt: ts3,
      updatedAt: ts3,
    })
  );

  // Host starts match
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_CODE).update({
      status: "ACTIVE",
      matchStartedAt: ts3,
      updatedAt: ts3,
    })
  );

  // Bob updates only his own live combat state
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_CODE).update({
      [`players.${BOB_UID}.health`]: 75,
      [`players.${BOB_UID}.shots`]: 3,
      updatedAt: ts3,
    })
  );

  // Host ends match -> terminal lock prevents further edits
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_CODE).update({
      status: "ENDED",
      updatedAt: ts3,
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc(ROOM_CODE).update({
      [`players.${BOB_UID}.tags`]: 99,
      updatedAt: ts3,
    })
  );
});

test("Combat events allow only room members to hit rivals and restrict reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_CODE).set(makeRoomPayload(ALICE_UID, "NOVA_01", ts))
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_CODE).update({
      memberUids: [ALICE_UID, BOB_UID],
      [`players.${BOB_UID}`]: makePlayerEntry("VIPER_02", "HYPER_CYAN"),
      updatedAt: ts,
    })
  );

  // Alice sends valid HIT event to Bob
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_CODE).collection("events").doc("ev_1").set({
      roomCode: ROOM_CODE,
      kind: "HIT",
      shooterUid: ALICE_UID,
      shooterCallsign: "NOVA_01",
      targetUid: BOB_UID,
      damage: 25,
      crit: false,
      createdAt: ts,
    })
  );

  // Bob's filtered listener query succeeds
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_CODE).collection("events").where("targetUid", "==", BOB_UID).get()
  );

  // Carol (not in room) cannot send events or read Bob's events
  await assertFails(
    carolDb.collection("rooms").doc(ROOM_CODE).collection("events").doc("ev_bad").set({
      roomCode: ROOM_CODE,
      kind: "HIT",
      shooterUid: CAROL_UID,
      shooterCallsign: "INTRUDER",
      targetUid: BOB_UID,
      damage: 100,
      crit: true,
      createdAt: ts,
    })
  );
  await assertFails(
    carolDb.collection("rooms").doc(ROOM_CODE).collection("events").where("targetUid", "==", BOB_UID).get()
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("rooms").doc(ROOM_CODE).collection("events").doc("ev_future").set({
      roomCode: ROOM_CODE,
      kind: "HIT",
      shooterUid: ALICE_UID,
      shooterCallsign: "NOVA_01",
      targetUid: BOB_UID,
      damage: 25,
      crit: false,
      createdAt: new Date(Date.now() + 60000),
    })
  );
});
