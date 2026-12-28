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
const LEGACY_EMAIL_PLACEHOLDER = "nonadmin-verified@example.com";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("cached_tests").where("published", "==", true).get());
  await assertFails(unauth.collection("broadcast_alerts").where("boardFilter", "==", "ALL").get());
});

test("User profile: owner CRUD allowed, cross-user denied, shadow field rejected", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aarav",
      board: "CBSE",
      classLevel: "Class 12",
      medium: "en",
      preferredLang: "en",
      streakDays: 3,
      testsCompleted: 1,
      totalXp: 120,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      preferredLang: "hi",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cached tests: creator publishes, public reads published only, non-admin cannot verify/pin", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const admin = testEnv
    .authenticatedContext("admin_1", { admin: true })
    .firestore();
  const verifiedEmailNonAdmin = testEnv
    .authenticatedContext("spoof_1", {
      email: LEGACY_EMAIL_PLACEHOLDER,
      email_verified: true,
    })
    .firestore();
  const falseClaimAdmin = testEnv
    .authenticatedContext("spoof_2", { admin: false })
    .firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("cached_tests").doc("dQw4w9WgXcQ").set({
      creatorId: ALICE_UID,
      creatorName: "Aarav",
      youtubeVideoId: "dQw4w9WgXcQ",
      sourceUrls: ["https://youtu.be/dQw4w9WgXcQ"],
      title: "Physics Electrostatics Marathon",
      board: "CBSE",
      classLevel: "Class 12",
      subject: "Physics",
      medium: "en",
      rawCount: 120,
      uniqueCount: 100,
      duplicatesMergedCount: 20,
      objCount: 80,
      subjCount: 20,
      published: false,
      verified: false,
      pinned: false,
      playsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unpublished test hidden from Bob
  await assertFails(bob.collection("cached_tests").doc("dQw4w9WgXcQ").get());

  // Creator cannot self-verify
  await assertFails(
    alice.collection("cached_tests").doc("dQw4w9WgXcQ").update({
      verified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified email without admin custom claim cannot verify
  await assertFails(
    verifiedEmailNonAdmin.collection("cached_tests").doc("dQw4w9WgXcQ").update({
      verified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Explicit admin: false claim cannot verify
  await assertFails(
    falseClaimAdmin.collection("cached_tests").doc("dQw4w9WgXcQ").update({
      verified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Creator publishes test
  await assertSucceeds(
    alice.collection("cached_tests").doc("dQw4w9WgXcQ").update({
      published: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob can read published test and increment playsCount by 1
  await assertSucceeds(bob.collection("cached_tests").where("published", "==", true).get());
  await assertSucceeds(
    bob.collection("cached_tests").doc("dQw4w9WgXcQ").update({
      playsCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Real admin with custom claim { admin: true } can verify and pin
  await assertSucceeds(
    admin.collection("cached_tests").doc("dQw4w9WgXcQ").update({
      verified: true,
      pinned: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cached tests: new optional exam metadata fields validated", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const base = {
    creatorId: ALICE_UID,
    creatorName: "Aarav",
    youtubeVideoId: "bsebVideo01",
    sourceUrls: ["https://youtu.be/bsebVideo01"],
    title: "BSEB Class 12 Physics Objective Set",
    board: "BSEB",
    classLevel: "Class 12",
    subject: "Physics",
    medium: "hi",
    rawCount: 70,
    uniqueCount: 70,
    duplicatesMergedCount: 0,
    objCount: 70,
    subjCount: 0,
    published: true,
    verified: false,
    pinned: false,
    playsCount: 0,
    examPattern: "BSEB_12",
    negativeMarking: 0,
    positiveMarks: 1,
    durationMinutes: 180,
    sourceType: "youtube",
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(alice.collection("cached_tests").doc("bseb_test_1").set(base));

  // Optional chapter and examYear update allowed for creator
  await assertSucceeds(
    alice.collection("cached_tests").doc("bseb_test_1").update({
      chapter: "Electrostatics",
      examYear: 2026,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid sourceType rejected
  await assertFails(
    alice.collection("cached_tests").doc("bseb_bad_source").set({
      ...base,
      sourceType: "instagram",
    })
  );

  // Out-of-range negativeMarking rejected
  await assertFails(
    alice.collection("cached_tests").doc("bseb_bad_neg").set({
      ...base,
      negativeMarking: 6,
    })
  );

  // Non-integer durationMinutes rejected
  await assertFails(
    alice.collection("cached_tests").doc("bseb_bad_dur").set({
      ...base,
      durationMinutes: 90.5,
    })
  );
});

test("Squads & Jagao nudges enforce membership and max size", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("squads").doc("sq_1").set({
      name: "Topper Gang",
      inviteCode: "AB12CD",
      maxMembers: 5,
      board: "CBSE",
      streakDays: 1,
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID],
      avgFirstAttemptScore: 0,
      completionRatio: 0,
      weeklyPoints: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("squad_codes").doc("AB12CD").set({
      squadId: "sq_1",
      squadName: "Topper Gang",
      board: "CBSE",
      maxMembers: 5,
      createdBy: ALICE_UID,
      createdAt: now,
    })
  );

  // Bob joins squad
  await assertSucceeds(
    bob.collection("squads").doc("sq_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob sends Jagao nudge inside squad
  await assertSucceeds(
    bob.collection("squads").doc("sq_1").collection("nudges").doc("n_1").set({
      fromUserId: BOB_UID,
      fromUserName: "Rohan",
      toUserId: ALICE_UID,
      message: "Uth bhai marathon start!",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Query aligned with rules
  await assertSucceeds(
    alice.collection("squads").where("memberUids", "array-contains", ALICE_UID).get()
  );
});

test("Attempts are immutable and Broadcast Alerts are admin-only", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const verifiedEmailNonAdmin = testEnv
    .authenticatedContext("nonadmin_1", {
      email: LEGACY_EMAIL_PLACEHOLDER,
      email_verified: true,
    })
    .firestore();
  const admin = testEnv
    .authenticatedContext("admin_1", { admin: true })
    .firestore();
  const now = new Date(Date.now() - 2000);

  // Backward-compatible legacy attempt without new optional fields
  await assertSucceeds(
    alice.collection("test_attempts").doc("att_1").set({
      userId: ALICE_UID,
      userName: "Aarav",
      testId: "dQw4w9WgXcQ",
      testTitle: "Physics Marathon",
      board: "CBSE",
      attemptNumber: 1,
      answers: { q1: "A" },
      score: 10,
      maxScore: 10,
      accuracy: 100,
      timeSeconds: 120,
      wrongQuestionIds: [],
      weekKey: "2026-W52",
      submittedAt: now,
    })
  );

  // Attempt with new optional exam scoring fields
  await assertSucceeds(
    alice.collection("test_attempts").doc("att_2").set({
      userId: ALICE_UID,
      userName: "Aarav",
      testId: "jee_test_1",
      testTitle: "JEE Main Mock 1",
      board: "CBSE",
      attemptNumber: 1,
      answers: { q1: "A", q2: "B" },
      score: 20,
      maxScore: 40,
      accuracy: 62.5,
      timeSeconds: 600,
      wrongQuestionIds: ["q2", "q3", "q4"],
      examPattern: "JEE_MAIN",
      negativeMarks: 3,
      netScore: 17,
      correctCount: 5,
      wrongCount: 3,
      skippedCount: 2,
      markedForReviewIds: ["q5"],
      weekKey: "2026-W52",
      submittedAt: now,
    })
  );

  // Invalid negativeMarks rejected
  await assertFails(
    alice.collection("test_attempts").doc("att_bad").set({
      userId: ALICE_UID,
      userName: "Aarav",
      testId: "jee_test_1",
      testTitle: "JEE Main Mock 1",
      board: "CBSE",
      attemptNumber: 2,
      answers: {},
      score: 0,
      maxScore: 40,
      accuracy: 0,
      timeSeconds: 60,
      wrongQuestionIds: [],
      examPattern: "JEE_MAIN",
      negativeMarks: -1,
      weekKey: "2026-W52",
      submittedAt: now,
    })
  );

  await assertFails(
    alice.collection("test_attempts").doc("att_1").update({ score: 999 })
  );

  await assertFails(
    alice.collection("broadcast_alerts").doc("b_1").set({
      title: "Fake Alert",
      body: "No",
      boardFilter: "ALL",
      createdBy: ALICE_UID,
      createdAt: now,
    })
  );

  // Verified email without admin custom claim cannot create broadcast alert
  await assertFails(
    verifiedEmailNonAdmin.collection("broadcast_alerts").doc("b_2").set({
      title: "Unauthorized Alert",
      body: "Should be denied without admin claim.",
      boardFilter: "ALL",
      createdBy: "nonadmin_1",
      createdAt: now,
    })
  );

  await assertSucceeds(
    admin.collection("broadcast_alerts").doc("b_1").set({
      title: "Board Date Sheet Out",
      body: "CBSE released Class 12 schedule.",
      boardFilter: "CBSE",
      createdBy: "admin_1",
      createdAt: now,
    })
  );
});

test("Devices subcollection: strictly owner-only with schema validation", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const admin = testEnv.authenticatedContext("admin_1", { admin: true }).firestore();
  const now = new Date(Date.now() - 2000);
  const validToken = "fcm_token_android_valid_0123456789abcdef";

  const aliceDeviceRef = alice
    .collection("users")
    .doc(ALICE_UID)
    .collection("devices")
    .doc("dev_android_1");

  // Owner create, read, update
  await assertSucceeds(
    aliceDeviceRef.set({
      fcmToken: validToken,
      platform: "android",
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDeviceRef.get());
  await assertSucceeds(
    aliceDeviceRef.update({
      fcmToken: validToken + "_rotated",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unauthenticated, other signed-in user, and even client-side admin denied
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("devices").doc("dev_android_1").get()
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("devices").doc("dev_android_1").get()
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("devices").doc("dev_android_2").set({
      fcmToken: validToken,
      platform: "android",
      updatedAt: now,
    })
  );
  await assertFails(
    admin.collection("users").doc(ALICE_UID).collection("devices").doc("dev_android_1").get()
  );

  // Invalid platform denied
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("devices").doc("dev_ios_1").set({
      fcmToken: validToken,
      platform: "ios",
      updatedAt: now,
    })
  );

  // Oversized token (>500 chars) and short token (<10 chars) denied
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("devices").doc("dev_big").set({
      fcmToken: "a".repeat(501),
      platform: "android",
      updatedAt: now,
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("devices").doc("dev_short").set({
      fcmToken: "short",
      platform: "android",
      updatedAt: now,
    })
  );

  // Extra field denied
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("devices").doc("dev_extra").set({
      fcmToken: validToken,
      platform: "android",
      updatedAt: now,
      extra: "nope",
    })
  );

  // Owner delete allowed
  await assertSucceeds(aliceDeviceRef.delete());
});
