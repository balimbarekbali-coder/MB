const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_gold_1";
const BOB_UID = "bob_silver_2";
const CHARLIE_UID = "charlie_3";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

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

test("Unauthenticated requests are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("matchmaking_queue").where("status", "==", "waiting").get());
  await assertFails(unauthDb.collection("matches").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("tournaments").where("status", "in", ["open", "in_progress"]).get());

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      rating: 1200,
      coins: 500,
      gems: 25,
      wins: 0,
      losses: 0,
      draws: 0,
      unlockedThemes: ["classic_navy"],
      equippedTheme: "classic_navy",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Users collection: owner create, shop purchase, equip, match reward, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Create valid initial profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "King Alice",
      rating: 1200,
      coins: 500,
      gems: 25,
      wins: 0,
      losses: 0,
      draws: 0,
      unlockedThemes: ["classic_navy"],
      equippedTheme: "classic_navy",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject inflated initial coins
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Cheater Bob",
      rating: 1200,
      coins: 99999,
      gems: 25,
      wins: 0,
      losses: 0,
      draws: 0,
      unlockedThemes: ["classic_navy"],
      equippedTheme: "classic_navy",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: new Date(Date.now() - 1000) })
  );

  // Owner purchases emerald_forest theme for 250 coins
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 250,
      gems: 25,
      unlockedThemes: ["classic_navy", "emerald_forest"],
      equippedTheme: "emerald_forest",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject equip of unpurchased theme
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      equippedTheme: "imperial_gold",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid match reward (+100 coins, +2 gems, +16 rating, +1 win)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 350,
      gems: 27,
      rating: 1216,
      wins: 1,
      losses: 0,
      draws: 0,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Reject unbounded coin cheat (+10000 coins in one match)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 10350,
      gems: 27,
      rating: 1216,
      wins: 2,
      losses: 0,
      draws: 0,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Matchmaking queue + atomic match creation with existsAfter", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("matchmaking_queue").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      rating: 1200,
      timeControl: "RAPID_10_5",
      status: "waiting",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Aligned waiting query succeeds; unfiltered query fails
  await assertSucceeds(bobDb.collection("matchmaking_queue").where("status", "==", "waiting").get());
  await assertFails(bobDb.collection("matchmaking_queue").get());

  // Updating ticket to matched WITHOUT creating the match doc fails
  await assertFails(
    bobDb.collection("matchmaking_queue").doc(ALICE_UID).update({
      status: "matched",
      matchedMatchId: "match_missing",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Atomic batch creating match and updating ticket succeeds
  const batch = bobDb.batch();
  const matchRef = bobDb.collection("matches").doc("match_online_1");
  const ticketRef = bobDb.collection("matchmaking_queue").doc(ALICE_UID);
  const now = new Date(Date.now() - 1000);

  batch.set(matchRef, {
    hostUid: BOB_UID,
    goldUid: ALICE_UID,
    silverUid: BOB_UID,
    goldName: "Alice",
    silverName: "Bob",
    memberUids: [ALICE_UID, BOB_UID],
    mode: "online",
    timeControl: "RAPID_10_5",
    fen: START_FEN,
    movesAlg: [],
    turn: "ROYAL_GOLD",
    status: "active",
    outcome: "none",
    goldRemainingMillis: 600000,
    silverRemainingMillis: 600000,
    createdAt: now,
    updatedAt: now,
  });
  batch.update(ticketRef, {
    status: "matched",
    matchedMatchId: "match_online_1",
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  // Re-entering matchmaking by overwriting an already-matched ticket is denied,
  // whereas deleting the stale matched ticket and creating a fresh waiting ticket succeeds.
  const later = new Date(Date.now() - 200);
  const freshTicket = {
    userId: ALICE_UID,
    displayName: "Alice",
    rating: 1200,
    timeControl: "BLITZ_5_0",
    status: "waiting",
    createdAt: later,
    updatedAt: later,
  };
  await assertFails(aliceDb.collection("matchmaking_queue").doc(ALICE_UID).set(freshTicket));
  await assertSucceeds(aliceDb.collection("matchmaking_queue").doc(ALICE_UID).delete());
  await assertSucceeds(aliceDb.collection("matchmaking_queue").doc(ALICE_UID).set(freshTicket));
});

test("Friends room lifecycle: create waiting room, query by roomCode, join, play move, terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("matches").doc("friend_room_1").set({
      hostUid: ALICE_UID,
      goldUid: ALICE_UID,
      silverUid: "",
      goldName: "Alice",
      silverName: "",
      memberUids: [ALICE_UID],
      mode: "friends",
      roomCode: "LION99",
      timeControl: "RAPID_10_5",
      fen: START_FEN,
      movesAlg: [],
      turn: "ROYAL_GOLD",
      status: "waiting",
      outcome: "none",
      goldRemainingMillis: 600000,
      silverRemainingMillis: 600000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Aligned friends roomCode query succeeds
  await assertSucceeds(
    bobDb
      .collection("matches")
      .where("mode", "==", "friends")
      .where("status", "==", "waiting")
      .where("roomCode", "==", "LION99")
      .get()
  );
  // Unfiltered matches query fails
  await assertFails(bobDb.collection("matches").get());

  // Bob joins friend room
  await assertSucceeds(
    bobDb.collection("matches").doc("friend_room_1").update({
      silverUid: BOB_UID,
      silverName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      status: "active",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Outsider Charlie cannot read or write active match
  await assertFails(charlieDb.collection("matches").doc("friend_room_1").get());
  await assertFails(
    charlieDb.collection("matches").doc("friend_room_1").update({
      turn: "ROYAL_SILVER",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice plays e2e4 and finishes game via resign test
  await assertSucceeds(
    aliceDb.collection("matches").doc("friend_room_1").update({
      fen: "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
      lastMoveAlg: "e2e4",
      movesAlg: ["e2e4"],
      turn: "ROYAL_SILVER",
      goldRemainingMillis: 598000,
      silverRemainingMillis: 600000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob finishes match
  await assertSucceeds(
    bobDb.collection("matches").doc("friend_room_1").update({
      status: "finished",
      outcome: "resign_silver",
      winnerUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state lock: no more updates allowed after status == 'finished'
  await assertFails(
    aliceDb.collection("matches").doc("friend_room_1").update({
      outcome: "draw",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Tournaments: create open tournament, join, start/complete, reject non-participant updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("tournaments").doc("tourney_1").set({
      title: "Royal Crown Cup",
      creatorUid: ALICE_UID,
      creatorName: "Alice",
      timeControl: "BLITZ_5_0",
      maxPlayers: 4,
      entryFeeCoins: 50,
      prizeCoins: 200,
      participantUids: [ALICE_UID],
      participantNames: ["Alice"],
      participantPoints: [0],
      status: "open",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Aligned list query succeeds
  await assertSucceeds(
    bobDb.collection("tournaments").where("status", "in", ["open", "in_progress"]).get()
  );
  // Unfiltered query fails
  await assertFails(bobDb.collection("tournaments").get());

  // Bob joins tournament
  await assertSucceeds(
    bobDb.collection("tournaments").doc("tourney_1").update({
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: ["Alice", "Bob"],
      participantPoints: [0, 0],
      status: "in_progress",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Non-participant Charlie cannot tamper with scores
  await assertFails(
    charlieDb.collection("tournaments").doc("tourney_1").update({
      participantPoints: [0, 0],
      championUid: CHARLIE_UID,
      championName: "Charlie",
      status: "completed",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice completes tournament with champion
  await assertSucceeds(
    aliceDb.collection("tournaments").doc("tourney_1").update({
      participantPoints: [3, 0],
      status: "completed",
      championUid: ALICE_UID,
      championName: "Alice",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
