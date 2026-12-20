const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_EMAIL = "niitschneider@gmail.com";
const ADMIN_UID = "admin_uid_001";
const ALICE_UID = "alice_seller_123";
const BOB_UID = "bob_buyer_456";
const CHARLIE_UID = "charlie_intruder_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const VALID_SHA256 =
  "a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90";

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function validUserPayload(uid, email = "user@example.com") {
  const ts = pastDate(10000);
  return {
    userId: uid,
    displayName: "Aarav Sharma",
    email,
    city: "Bengaluru",
    state: "Karnataka",
    role: "USER",
    aadhaarStatus: "UNVERIFIED",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAdPayload(sellerId, status = "PENDING_APPROVAL") {
  const ts = pastDate(8000);
  return {
    sellerId,
    sellerName: "Aarav Sharma",
    sellerVerified: true,
    title: "iPhone 14 128GB Blue Mint Condition",
    description:
      "Purchased 8 months ago in Bengaluru, includes original box, cable, and bill.",
    category: "MOBILES",
    condition: "LIKE_NEW",
    priceInr: 42500,
    negotiable: true,
    city: "Bengaluru",
    locality: "Indiranagar",
    state: "Karnataka",
    latitude: 12.9784,
    longitude: 77.6408,
    status,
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

// --- 1. UNAUTHENTICATED ACCESS DENIAL ---

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("ads").where("status", "==", "PUBLISHED").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("chats").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID))
  );
});

// --- 2. USER PROFILE, PII ISOLATION & AADHAAR KYC WORKFLOW ---

test("User profile creation, PII isolation, and anti-privilege escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "alice@example.com"))
  );

  // Reject self-verified Aadhaar on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validUserPayload(BOB_UID, "bob@example.com"),
      aadhaarStatus: "VERIFIED",
    })
  );

  // Reject self-assigned ADMIN role on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validUserPayload(BOB_UID, "bob@example.com"),
      role: "ADMIN",
    })
  );

  // Reject shadow/ghost field on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validUserPayload(BOB_UID, "bob@example.com"),
      id: BOB_UID,
    })
  );

  // PII Isolation: Bob cannot read Alice's user doc or list users
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Reject invalid Aadhaar verification method
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      aadhaarStatus: "PENDING",
      aadhaarLast4: "4829",
      aadhaarHash: VALID_SHA256,
      aadhaarFullName: "Aarav Sharma",
      aadhaarAddress: "12 MG Road, Indiranagar, Bengaluru 560038",
      aadhaarMethod: "INVALID_CHANNEL",
      aadhaarCity: "Bengaluru",
      aadhaarState: "Karnataka",
      updatedAt: pastDate(1000),
    })
  );

  // Alice can submit masked Aadhaar KYC with address and method (transitions UNVERIFIED -> PENDING)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      aadhaarStatus: "PENDING",
      aadhaarLast4: "4829",
      aadhaarHash: VALID_SHA256,
      aadhaarFullName: "Aarav Sharma",
      aadhaarAddress: "12 MG Road, Indiranagar, Bengaluru 560038",
      aadhaarMethod: "DIGILOCKER",
      aadhaarCity: "Bengaluru",
      aadhaarState: "Karnataka",
      updatedAt: pastDate(1000),
    })
  );

  // Alice CANNOT self-approve her own Aadhaar KYC to VERIFIED
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      aadhaarStatus: "VERIFIED",
      updatedAt: pastDate(500),
    })
  );

  // Spoofed admin email WITHOUT email_verified=true MUST FAIL
  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  await assertFails(
    spoofedAdminDb.collection("users").doc(ALICE_UID).update({
      aadhaarStatus: "VERIFIED",
      aadhaarVerifiedBy: "spoof_uid",
      updatedAt: pastDate(500),
    })
  );

  // Verified Bootstrapped Admin can view full Users DB and approve Alice's KYC
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("users").where("aadhaarStatus", "==", "PENDING").get()
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      aadhaarStatus: "VERIFIED",
      aadhaarVerifiedBy: ADMIN_UID,
      updatedAt: pastDate(500),
    })
  );
});

// --- 3. BACKEND AADHAAR GATE & AD APPROVAL / PUBLISH WORKFLOW ---

test("Only Aadhaar-verified user can create ads; only admin can publish; seller cannot bypass moderation", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      ...validUserPayload(ALICE_UID, "alice@example.com"),
      aadhaarStatus: "VERIFIED",
      aadhaarLast4: "4829",
      aadhaarHash: VALID_SHA256,
    });
    await db.collection("users").doc(BOB_UID).set({
      ...validUserPayload(BOB_UID, "bob@example.com"),
      aadhaarStatus: "UNVERIFIED",
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Unverified Bob is BLOCKED from posting ads
  await assertFails(
    bobDb.collection("ads").doc("ad_bob_1").set(validAdPayload(BOB_UID, "PENDING_APPROVAL"))
  );

  // Verified Alice CANNOT self-publish directly as PUBLISHED
  await assertFails(
    aliceDb.collection("ads").doc("ad_alice_bypass").set(validAdPayload(ALICE_UID, "PUBLISHED"))
  );

  // Verified Alice CANNOT submit tampered future timestamp
  await assertFails(
    aliceDb.collection("ads").doc("ad_alice_future").set({
      ...validAdPayload(ALICE_UID, "PENDING_APPROVAL"),
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Verified Alice CAN create ad in PENDING_APPROVAL
  await assertSucceeds(
    aliceDb.collection("ads").doc("ad_alice_1").set(validAdPayload(ALICE_UID, "PENDING_APPROVAL"))
  );

  // Bob CANNOT view Alice's PENDING_APPROVAL ad
  await assertFails(bobDb.collection("ads").doc("ad_alice_1").get());

  // Unfiltered list query by regular user MUST FAIL
  await assertFails(bobDb.collection("ads").get());

  // Scoped Kotlin queries succeed: Alice's own ads, Published ads, Admin pending queue
  await assertSucceeds(aliceDb.collection("ads").where("sellerId", "==", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("ads").where("status", "==", "PUBLISHED").get());
  await assertSucceeds(adminDb.collection("ads").where("status", "==", "PENDING_APPROVAL").get());

  // Alice CANNOT approve her own ad
  await assertFails(
    aliceDb.collection("ads").doc("ad_alice_1").update({
      status: "PUBLISHED",
      updatedAt: pastDate(500),
    })
  );

  // Admin approves & publishes ad
  await assertSucceeds(
    adminDb.collection("ads").doc("ad_alice_1").update({
      status: "PUBLISHED",
      reviewedBy: ADMIN_UID,
      updatedAt: pastDate(500),
    })
  );

  // Now Bob CAN read the published ad
  await assertSucceeds(bobDb.collection("ads").doc("ad_alice_1").get());

  // Alice can mark her published ad as SOLD
  await assertSucceeds(
    aliceDb.collection("ads").doc("ad_alice_1").update({
      status: "SOLD",
      updatedAt: pastDate(200),
    })
  );

  // Terminal state lock: Alice CANNOT edit a SOLD ad
  await assertFails(
    aliceDb.collection("ads").doc("ad_alice_1").update({
      title: "Edited After Sold",
      status: "PENDING_APPROVAL",
      updatedAt: pastDate(100),
    })
  );
});

// --- 4. REAL-TIME BUYER-SELLER CHAT & PARTICIPANT ISOLATION ---

test("Chat creation, messaging, participant isolation, and message immutability", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("ads").doc("ad_pub_1").set(validAdPayload(ALICE_UID, "PUBLISHED"));
    await db.collection("ads").doc("ad_pend_1").set(validAdPayload(ALICE_UID, "PENDING_APPROVAL"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const chatId = `ad_pub_1_${BOB_UID}`;
  const ts = pastDate(5000);

  // Cannot start chat on an unapproved/pending ad
  await assertFails(
    bobDb.collection("chats").doc(`ad_pend_1_${BOB_UID}`).set({
      adId: "ad_pend_1",
      adTitle: "Pending Item",
      adPriceInr: 42500,
      adCity: "Bengaluru",
      buyerId: BOB_UID,
      buyerName: "Bob Verma",
      sellerId: ALICE_UID,
      sellerName: "Aarav Sharma",
      participantIds: [BOB_UID, ALICE_UID],
      lastMessage: "Hi",
      lastSenderId: BOB_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob initiates chat on PUBLISHED ad
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).set({
      adId: "ad_pub_1",
      adTitle: "iPhone 14 128GB Blue Mint Condition",
      adPriceInr: 42500,
      adCity: "Bengaluru",
      buyerId: BOB_UID,
      buyerName: "Bob Verma",
      sellerId: ALICE_UID,
      sellerName: "Aarav Sharma",
      participantIds: [BOB_UID, ALICE_UID],
      lastMessage: "Is this still available?",
      lastSenderId: BOB_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob sends a message with an offer
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").set({
      chatId,
      senderId: BOB_UID,
      senderName: "Bob Verma",
      text: "Would you accept Rs 40,000 today?",
      offerAmountInr: 40000,
      participantIds: [BOB_UID, ALICE_UID],
      createdAt: pastDate(2000),
    })
  );

  // Alice replies & updates thread preview
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_2").set({
      chatId,
      senderId: ALICE_UID,
      senderName: "Aarav Sharma",
      text: "Yes, let us meet at Indiranagar metro station.",
      participantIds: [BOB_UID, ALICE_UID],
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).update({
      lastMessage: "Yes, let us meet at Indiranagar metro station.",
      lastSenderId: ALICE_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Scoped Kotlin chat & message queries succeed for participants
  await assertSucceeds(
    bobDb.collection("chats").where("participantIds", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .where("participantIds", "array-contains", ALICE_UID)
      .get()
  );

  // Intruder Charlie CANNOT read chat, list chats, or inject messages
  await assertFails(charlieDb.collection("chats").doc(chatId).get());
  await assertFails(charlieDb.collection("chats").get());
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").doc("msg_hack").set({
      chatId,
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      text: "Hijack",
      participantIds: [BOB_UID, ALICE_UID],
      createdAt: pastDate(500),
    })
  );

  // Messages are immutable (cannot update or delete)
  await assertFails(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").update({
      text: "Tampered",
    })
  );
  await assertFails(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").delete()
  );
});

// --- 5. USER FAVORITES SUBCOLLECTION ---

test("Per-user favorites subcollection isolation", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("ads").doc("ad_fav_1").set(validAdPayload(ALICE_UID, "PUBLISHED"));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Bob bookmarks ad
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("favorites").doc("ad_fav_1").set({
      adId: "ad_fav_1",
      createdAt: pastDate(1000),
    })
  );

  // Bob can list his own favorites (unfiltered subcollection under users/{uid})
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).collection("favorites").get());

  // Charlie cannot read or write Bob's favorites
  await assertFails(charlieDb.collection("users").doc(BOB_UID).collection("favorites").get());
  await assertFails(
    charlieDb.collection("users").doc(BOB_UID).collection("favorites").doc("ad_fav_1").delete()
  );
});

// --- 6. SAFETY REPORTS, BLOCKED USERS & ADMIN WARNINGS ---

test("Ad reports, abusive language alerts, blocked users isolation, and admin warnings", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Bob can report Alice's ad
  await assertSucceeds(
    bobDb.collection("reports").doc("rep_ad_1").set({
      type: "AD_REPORT",
      severity: "NORMAL",
      reporterId: BOB_UID,
      reporterName: "Bob Verma",
      targetUserId: ALICE_UID,
      targetUserName: "Aarav Sharma",
      adId: "ad_pub_1",
      adTitle: "Suspicious Listing",
      reason: "SCAM_FRAUD",
      details: "Seller asked for advance UPI payment before meeting.",
      status: "OPEN",
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // Automatic abusive language alert can be created with high severity
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_abuse_1").set({
      type: "ABUSE_ALERT",
      severity: "HIGH",
      reporterId: ALICE_UID,
      reporterName: "Aarav Sharma",
      targetUserId: ALICE_UID,
      targetUserName: "Aarav Sharma",
      chatId: "ad_pub_1_bob_buyer_456",
      reason: "ABUSIVE_LANGUAGE",
      details: "Automated filter flagged abusive language in chat.",
      flaggedExcerpt: "You idiot scammer",
      status: "OPEN",
      createdAt: pastDate(1500),
      updatedAt: pastDate(1500),
    })
  );

  // Regular user cannot list all reports or resolve reports
  await assertFails(bobDb.collection("reports").get());
  await assertFails(
    bobDb.collection("reports").doc("rep_ad_1").update({
      status: "RESOLVED",
      updatedAt: pastDate(500),
    })
  );

  // Verified Admin can list all reports and update status
  await assertSucceeds(adminDb.collection("reports").get());
  await assertSucceeds(
    adminDb.collection("reports").doc("rep_abuse_1").update({
      status: "WARNED",
      reviewedBy: ADMIN_UID,
      adminActionNote: "Issued official warning for abusive language.",
      updatedAt: pastDate(500),
    })
  );

  // Regular user CANNOT issue warnings to another user
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("warnings").doc("warn_fake").set({
      targetUserId: ALICE_UID,
      issuedBy: BOB_UID,
      severity: "CAUTION",
      title: "Fake Warning",
      message: "Unauthorized warning attempt.",
      acknowledged: false,
      createdAt: pastDate(1000),
    })
  );

  // Verified Admin CAN send official warning to Alice; Alice can read and acknowledge it
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).collection("warnings").doc("warn_1").set({
      targetUserId: ALICE_UID,
      issuedBy: ADMIN_UID,
      severity: "CAUTION",
      title: "Abusive Language Warning",
      message: "Please keep chats respectful. Repeated abuse will lead to account suspension.",
      relatedReportId: "rep_abuse_1",
      acknowledged: false,
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("warnings").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("warnings").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("warnings").doc("warn_1").update({
      acknowledged: true,
    })
  );
  // Alice cannot delete warnings
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("warnings").doc("warn_1").delete()
  );

  // User blocklist isolation: Bob blocks Alice, cannot block himself, Alice cannot touch Bob's blocklist
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("blockedUsers").doc(BOB_UID).set({
      blockedUserId: BOB_UID,
      blockedUserName: "Self",
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("blockedUsers").doc(ALICE_UID).set({
      blockedUserId: ALICE_UID,
      blockedUserName: "Aarav Sharma",
      reason: "Rude behavior",
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).collection("blockedUsers").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("blockedUsers").get());
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("blockedUsers").doc(ALICE_UID).delete()
  );
});

// --- 7. MANDATORY CONTACT NUMBER & PHONE VISIBILITY PRIVACY ---

test("Profile update requires valid contact number and validates phoneVisibility + ad sellerPhone sync", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      ...validUserPayload(ALICE_UID, "alice@example.com"),
      phoneVisibility: "NONE",
      aadhaarStatus: "VERIFIED",
    });
    await db.collection("ads").doc("ad_phone_1").set({
      ...validAdPayload(ALICE_UID, "PUBLISHED"),
      sellerPhone: "+91 9876543210",
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  // Updating profile WITHOUT phone or with short/invalid phone MUST FAIL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Aarav Updated",
      phone: "12345",
      phoneVisibility: "NONE",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Aarav Updated",
      updatedAt: pastDate(500),
    })
  );

  // Invalid phoneVisibility value MUST FAIL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Aarav Updated",
      phone: "+91 9876543210",
      phoneVisibility: "PUBLIC_INVALID",
      updatedAt: pastDate(500),
    })
  );

  // Valid mandatory phone + NONE / EVERYONE visibility SUCCEEDS
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Aarav Sharma",
      phone: "+91 9876543210",
      phoneVisibility: "EVERYONE",
      city: "Bengaluru",
      state: "Karnataka",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Aarav Sharma",
      phone: "+91 9876543210",
      phoneVisibility: "NONE",
      city: "Bengaluru",
      state: "Karnataka",
      updatedAt: pastDate(400),
    })
  );

  // Seller can sync sellerPhone (hide with "") on own published ad without altering status
  await assertSucceeds(
    aliceDb.collection("ads").doc("ad_phone_1").update({
      sellerPhone: "",
      updatedAt: pastDate(300),
    })
  );
  // Another user CANNOT alter Alice's sellerPhone on her ad
  await assertFails(
    bobDb.collection("ads").doc("ad_phone_1").update({
      sellerPhone: "+91 9999999999",
      updatedAt: pastDate(200),
    })
  );
});
