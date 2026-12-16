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
const ADMIN_UID = "admin_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("published_movies").where("moderationStatus", "==", "APPROVED").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("p1").set({
      userId: ALICE_UID,
      title: "Hack",
    })
  );
});

test("User account creation enforces FREE tier, initial credits, and blocks cross-user PII reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const t = pastTime();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Director",
      email: "alice@example.com",
      preferredLanguage: "English",
      lowBandwidthMode: false,
      autoSaveEnabled: true,
      subscriptionTier: "FREE",
      creditsBalance: 100,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Reject self-upgraded tier or inflated credits
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      preferredLanguage: "English",
      lowBandwidthMode: false,
      autoSaveEnabled: true,
      subscriptionTier: "STUDIO",
      creditsBalance: 9999,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Bob cannot read Alice's private user document (PII)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Alice can update allowed preferences and decrement credits
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "Kiswahili",
      lowBandwidthMode: true,
      creditsBalance: 85,
      updatedAt: pastTime(1000),
    })
  );

  // Alice cannot inflate her own credits or upgrade tier
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      creditsBalance: 500,
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionTier: "PRO",
      updatedAt: pastTime(1000),
    })
  );
});

test("MovieProject create, partial update, cross-user isolation, and ghost-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t = pastTime();

  const projectPayload = {
    userId: ALICE_UID,
    title: "Solaris Dawn",
    prompt: "Sci-fi short about solar explorers",
    format: "SHORT_FILM",
    genre: "Sci-Fi",
    targetDurationMinutes: 5,
    language: "English",
    aspectRatio: "LANDSCAPE_16_9",
    resolution: "1080p",
    generationStatus: "READY",
    directorNotes: "Wide anamorphic lens",
    screenplaySummary: "Act 1-3 summary",
    musicStyle: "Ambient synth",
    colorPalette: "Amber & Teal",
    creditsText: "Directed by Alice",
    visibility: "PRIVATE",
    licenseType: "ALL_RIGHTS_RESERVED",
    consentConfirmed: true,
    bgMusicVolume: 0.6,
    sfxVolume: 0.7,
    voiceoverVolume: 0.9,
    scenes: [
      {
        sceneId: "sc_1",
        orderIndex: 0,
        title: "Opening Horizon",
        visualPrompt: "Sunrise over orbital station",
        cameraFraming: "Wide Establishing",
        lightingStyle: "Golden Hour",
        dialogue: "We are entering orbit.",
        voiceover: "Year 2140.",
        speakerName: "Commander Aya",
        musicCue: "Soft pad",
        sfxCue: "Thruster hum",
        subtitleText: "We are entering orbit.",
        overlayText: "CHAPTER I",
        transition: "CROSSFADE",
        durationSeconds: 8,
        localImagePath: "",
      },
    ],
    castCharacterIds: [],
    createdAt: t,
    updatedAt: t,
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set(projectPayload)
  );

  // Reject ghost `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_2").set({
      ...projectPayload,
      id: "proj_2",
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      title: "Solaris Dawn: Director's Cut",
      resolution: "720p",
      updatedAt: pastTime(1000),
    })
  );

  // Immutable createdAt cannot be modified
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      createdAt: pastTime(500),
      updatedAt: pastTime(500),
    })
  );

  // Bob cannot list or read Alice's projects
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").get()
  );
});

test("AiCharacter requires originalLikenessConfirmed == true", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const t = pastTime();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("characters").doc("char_1").set({
      userId: ALICE_UID,
      name: "Captain Zuri",
      role: "Lead Explorer",
      ageGroup: "Adult (30s)",
      facialAppearance: "Warm brown eyes, braided hair",
      clothingStyle: "Amber flight suit",
      personality: "Calm and decisive",
      voiceStyle: "Warm Alto",
      voiceGender: "FEMALE",
      language: "Kiswahili",
      pitch: 1.0,
      speechRate: 1.0,
      description: "Original fictional protagonist",
      localPortraitPath: "",
      originalLikenessConfirmed: true,
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("characters").doc("char_2").set({
      userId: ALICE_UID,
      name: "Unverified Clone",
      ageGroup: "Adult",
      voiceStyle: "Deep",
      voiceGender: "MALE",
      language: "English",
      originalLikenessConfirmed: false,
      createdAt: t,
      updatedAt: t,
    })
  );
});

test("PublishedMovies query alignment, rating/comment creation, and moderation rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t = pastTime();

  await assertSucceeds(
    aliceDb.collection("published_movies").doc("mov_1").set({
      authorId: ALICE_UID,
      authorName: "Alice Director",
      sourceProjectId: "proj_1",
      title: "Solaris Dawn",
      logline: "An orbital rescue story.",
      format: "SHORT_FILM",
      genre: "Sci-Fi",
      language: "English",
      durationMinutes: 5,
      aspectRatio: "LANDSCAPE_16_9",
      resolution: "1080p",
      licenseType: "CC_BY",
      marketplaceTemplate: true,
      templatePriceUsd: 19.99,
      consentConfirmed: true,
      moderationStatus: "APPROVED",
      ratingSum: 0,
      ratingCount: 0,
      commentCount: 0,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Aligned query succeeds; unfiltered query fails for regular user
  await assertSucceeds(
    bobDb.collection("published_movies").where("moderationStatus", "==", "APPROVED").get()
  );
  await assertFails(bobDb.collection("published_movies").get());

  // Bob can post a comment and increment rating/comment counts
  await assertSucceeds(
    bobDb.collection("published_movies").doc("mov_1").collection("comments").doc("c_1").set({
      movieId: "mov_1",
      authorId: BOB_UID,
      authorName: "Bob Viewer",
      text: "Great cinematography!",
      rating: 5,
      createdAt: pastTime(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("published_movies").doc("mov_1").update({
      ratingSum: 5,
      ratingCount: 1,
      commentCount: 1,
      updatedAt: pastTime(1000),
    })
  );

  // Bob cannot moderate Alice's movie status
  await assertFails(
    bobDb.collection("published_movies").doc("mov_1").update({
      moderationStatus: "REMOVED",
      updatedAt: pastTime(1000),
    })
  );
});

test("Admin email spoofing blocked when email_verified is false; verified admin succeeds", async () => {
  const spoofedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "zephaniah0863@gmail.com",
    email_verified: false,
  }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "zephaniah0863@gmail.com",
    email_verified: true,
  }).firestore();
  const t = pastTime();

  await assertFails(
    spoofedAdminDb.collection("admin_records").doc("rec_1").set({
      targetUserId: ALICE_UID,
      recordType: "CREDIT_ADJUSTMENT",
      summary: "Spoofed grant",
      amountUsd: 0,
      creditsDelta: 500,
      status: "COMPLETED",
      createdAt: t,
    })
  );

  await assertSucceeds(
    realAdminDb.collection("admin_records").doc("rec_1").set({
      targetUserId: ALICE_UID,
      recordType: "CREDIT_ADJUSTMENT",
      summary: "Studio bonus credits",
      amountUsd: 0,
      creditsDelta: 500,
      status: "COMPLETED",
      createdAt: t,
    })
  );
});
