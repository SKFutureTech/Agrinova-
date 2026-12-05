const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_farmer_1";
const BOB_UID = "bob_farmer_2";
const CHARLIE_UID = "charlie_farmer_3";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, farmerId, name) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    farmerId,
    displayName: name,
    username: name.toLowerCase().replace(/[^a-z0-9]/g, ""),
    village: "Anand",
    district: "Anand",
    state: "Gujarat",
    country: "India",
    farmingInterests: "Organic farming",
    cropsCultivated: "Cotton, Wheat",
    experienceYears: "10",
    bio: "Progressive farmer",
    followersCount: 0,
    followingCount: 0,
    postsCount: 0,
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated requests are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("farmer_profiles").get());
  await assertFails(unauth.collection("community_posts").get());
  await assertFails(unauth.collection("follows").where("followerUid", "==", ALICE_UID).get());
  await assertFails(unauth.collection("conversations").where("participantUids", "array-contains", ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("private_profile").get());
});

test("Farmer profile: create, owner update, cross-user tamper denial, and ghost field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("farmer_profiles").doc(ALICE_UID).set(validProfile(ALICE_UID, "AGRI-100001", "Ramesh"))
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("farmer_profiles").doc(ALICE_UID).set({
      ...validProfile(ALICE_UID, "AGRI-100001", "Ramesh"),
      isAdmin: true,
    })
  );

  // Reject modifying someone else's bio
  await assertFails(
    bobDb.collection("farmer_profiles").doc(ALICE_UID).update({
      bio: "Hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner partial update allowed
  await assertSucceeds(
    aliceDb.collection("farmer_profiles").doc(ALICE_UID).update({
      bio: "Organic cotton grower",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Follow request: pending create, self-approve denial, target accept, decline, unfollow, and security", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("farmer_profiles").doc(ALICE_UID).set(validProfile(ALICE_UID, "KJR-100001", "Alice"))
  );
  await assertSucceeds(
    bobDb.collection("farmer_profiles").doc(BOB_UID).set(validProfile(BOB_UID, "KJR-100002", "Bob"))
  );

  const followDocId = `${ALICE_UID}_${BOB_UID}`;

  // Reading non-existent follow doc as Alice succeeds; as unrelated Charlie fails!
  await assertSucceeds(aliceDb.collection("follows").doc(followDocId).get());
  await assertFails(charlieDb.collection("follows").doc(followDocId).get());

  // Cannot inflate Bob's followersCount without accepted follow
  await assertFails(
    aliceDb.collection("farmer_profiles").doc(BOB_UID).update({
      followersCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Follower CANNOT create an already ACCEPTED follow (must start PENDING)
  await assertFails(
    aliceDb.collection("follows").doc(followDocId).set({
      followerUid: ALICE_UID,
      targetUid: BOB_UID,
      followerName: "Alice",
      followerFarmerId: "KJR-100001",
      targetName: "Bob",
      targetFarmerId: "KJR-100002",
      status: "ACCEPTED",
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Alice sends PENDING follow request + FOLLOW_REQUEST notification
  await assertSucceeds(
    aliceDb.runTransaction(async (tx) => {
      const followRef = aliceDb.collection("follows").doc(followDocId);
      const bobRef = aliceDb.collection("farmer_profiles").doc(BOB_UID);
      const notifRef = aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("notif_req_1");

      const followSnap = await tx.get(followRef);
      const bobSnap = await tx.get(bobRef);
      if (followSnap.exists || !bobSnap.exists) return;

      const now = new Date(Date.now() - 400);
      tx.set(followRef, {
        followerUid: ALICE_UID,
        targetUid: BOB_UID,
        followerName: "Alice",
        followerFarmerId: "KJR-100001",
        targetName: "Bob",
        targetFarmerId: "KJR-100002",
        status: "PENDING",
        createdAt: now,
      });
      tx.set(notifRef, {
        type: "FOLLOW_REQUEST",
        fromUid: ALICE_UID,
        fromFarmerId: "KJR-100001",
        fromName: "Alice",
        message: "Alice (KJR-100001) sent you a follow request",
        read: false,
        createdAt: now,
      });
    })
  );

  // Requester Alice CANNOT self-accept, nor can unrelated Charlie!
  await assertFails(aliceDb.collection("follows").doc(followDocId).update({ status: "ACCEPTED" }));
  await assertFails(charlieDb.collection("follows").doc(followDocId).update({ status: "ACCEPTED" }));

  // Filtered follow query succeeds; unfiltered fails
  await assertSucceeds(aliceDb.collection("follows").where("followerUid", "==", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("follows").where("targetUid", "==", BOB_UID).get());
  await assertFails(aliceDb.collection("follows").get());

  // Target Bob atomically ACCEPTS Alice's follow request
  await assertSucceeds(
    bobDb.runTransaction(async (tx) => {
      const followRef = bobDb.collection("follows").doc(followDocId);
      const bobRef = bobDb.collection("farmer_profiles").doc(BOB_UID);
      const aliceRef = bobDb.collection("farmer_profiles").doc(ALICE_UID);
      const notifRef = bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_acc_1");

      const followSnap = await tx.get(followRef);
      const bobSnap = await tx.get(bobRef);
      const aliceSnap = await tx.get(aliceRef);
      if (!followSnap.exists) return;

      const now = new Date(Date.now() - 350);
      tx.update(followRef, { status: "ACCEPTED" });
      tx.update(bobRef, {
        followersCount: (bobSnap.data().followersCount || 0) + 1,
        updatedAt: now,
      });
      tx.update(aliceRef, {
        followingCount: (aliceSnap.data().followingCount || 0) + 1,
        updatedAt: now,
      });
      tx.set(notifRef, {
        type: "FOLLOW_ACCEPTED",
        fromUid: BOB_UID,
        fromFarmerId: "KJR-100002",
        fromName: "Bob",
        message: "Bob (KJR-100002) accepted your follow request",
        read: false,
        createdAt: now,
      });
    })
  );

  // Charlie cannot delete Alice->Bob follow doc
  await assertFails(charlieDb.collection("follows").doc(followDocId).delete());

  // Atomic transaction unfollow succeeds cleanly
  await assertSucceeds(
    aliceDb.runTransaction(async (tx) => {
      const followRef = aliceDb.collection("follows").doc(followDocId);
      const bobRef = aliceDb.collection("farmer_profiles").doc(BOB_UID);
      const aliceRef = aliceDb.collection("farmer_profiles").doc(ALICE_UID);

      const followSnap = await tx.get(followRef);
      const bobSnap = await tx.get(bobRef);
      const aliceSnap = await tx.get(aliceRef);
      if (!followSnap.exists) return;

      const now = new Date(Date.now() - 300);
      tx.delete(followRef);
      tx.update(bobRef, {
        followersCount: Math.max(0, (bobSnap.data().followersCount || 1) - 1),
        updatedAt: now,
      });
      tx.update(aliceRef, {
        followingCount: Math.max(0, (aliceSnap.data().followingCount || 1) - 1),
        updatedAt: now,
      });
    })
  );

  // Target Bob can also decline a new PENDING follow request cleanly
  await assertSucceeds(
    aliceDb.collection("follows").doc(followDocId).set({
      followerUid: ALICE_UID,
      targetUid: BOB_UID,
      followerName: "Alice",
      followerFarmerId: "KJR-100001",
      targetName: "Bob",
      targetFarmerId: "KJR-100002",
      status: "PENDING",
      createdAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(bobDb.collection("follows").doc(followDocId).delete());
});

test("Community posts, likes, comments, and private_profile PII isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("community_posts").doc("post_1").set({
      authorUid: ALICE_UID,
      farmerId: "AGRI-100001",
      authorName: "Alice",
      district: "Anand",
      state: "Gujarat",
      category: "CROP_UPDATE",
      content: "Wheat sowing completed today!",
      mediaData: "dGVzdF9waG90b19iYXNlNjQ=",
      likesCount: 0,
      commentsCount: 0,
      reportCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Oversized mediaData (>250000 chars) rejected
  await assertFails(
    aliceDb.collection("community_posts").doc("post_oversized").set({
      authorUid: ALICE_UID,
      farmerId: "AGRI-100001",
      authorName: "Alice",
      district: "Anand",
      state: "Gujarat",
      category: "CROP_UPDATE",
      content: "Huge image",
      mediaData: "a".repeat(250005),
      likesCount: 0,
      commentsCount: 0,
      reportCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot edit or delete Alice's post
  await assertFails(
    bobDb.collection("community_posts").doc("post_1").update({
      content: "Tampered",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("community_posts").doc("post_1").delete());

  // Bob can atomically like Alice's post via batch
  const likeBatch = bobDb.batch();
  likeBatch.set(bobDb.collection("community_posts").doc("post_1").collection("likes").doc(BOB_UID), {
    userId: BOB_UID,
    createdAt: new Date(Date.now() - 500),
  });
  likeBatch.update(bobDb.collection("community_posts").doc("post_1"), {
    likesCount: 1,
    updatedAt: new Date(Date.now() - 500),
  });
  await assertSucceeds(likeBatch.commit());

  // Bob can comment on Alice's post
  await assertSucceeds(
    bobDb.collection("community_posts").doc("post_1").collection("comments").doc("c_1").set({
      authorUid: BOB_UID,
      farmerId: "AGRI-100002",
      authorName: "Bob",
      commentText: "Great crop!",
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Private PII profile strictly isolated to owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private_profile").doc("main").set({
      userId: ALICE_UID,
      farmerId: "AGRI-100001",
      name: "Alice",
      mobile: "9999999999",
      bloodGroup: "O+",
      bigha: 4.5,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("private_profile").doc("main").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("private_profile").get());
});

test("Private 1-to-1 chat: blocked without accepted follow, unlocked after approval, locked on unfollow, read receipts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("farmer_profiles").doc(ALICE_UID).set(validProfile(ALICE_UID, "KJR-100001", "Alice"))
  );
  await assertSucceeds(
    bobDb.collection("farmer_profiles").doc(BOB_UID).set(validProfile(BOB_UID, "KJR-100002", "Bob"))
  );

  const convId = `${ALICE_UID}_${BOB_UID}`; // alice_farmer_1 < bob_farmer_2
  const followDocId = `${ALICE_UID}_${BOB_UID}`;
  const convRefAlice = aliceDb.collection("conversations").doc(convId);
  const now = new Date(Date.now() - 1000);

  const validConvPayload = {
    user1Uid: ALICE_UID,
    user2Uid: BOB_UID,
    participantUids: [ALICE_UID, BOB_UID],
    user1Name: "Alice",
    user1FarmerId: "KJR-100001",
    user2Name: "Bob",
    user2FarmerId: "KJR-100002",
    lastMessageText: "",
    lastMessageSenderUid: "",
    lastMessageAt: now,
    user1UnreadCount: 0,
    user2UnreadCount: 0,
    createdAt: now,
    updatedAt: now,
  };

  // Security Gate 1: Cannot create conversation when NOT following at all!
  await assertFails(convRefAlice.set(validConvPayload));

  // Security Gate 2: Send PENDING follow request — still CANNOT chat before acceptance!
  await assertSucceeds(
    aliceDb.collection("follows").doc(followDocId).set({
      followerUid: ALICE_UID,
      targetUid: BOB_UID,
      followerName: "Alice",
      followerFarmerId: "KJR-100001",
      targetName: "Bob",
      targetFarmerId: "KJR-100002",
      status: "PENDING",
      createdAt: now,
    })
  );
  await assertFails(convRefAlice.set(validConvPayload));
  await assertFails(bobDb.collection("conversations").doc(convId).set(validConvPayload));

  // Security Gate 3: Bob ACCEPTS Alice's follow request -> conversation creation NOW succeeds!
  await assertSucceeds(bobDb.collection("follows").doc(followDocId).update({ status: "ACCEPTED" }));

  // Wrongly ordered ID still fails
  await assertFails(
    aliceDb.collection("conversations").doc(`${BOB_UID}_${ALICE_UID}`).set({
      user1Uid: BOB_UID,
      user2Uid: ALICE_UID,
      participantUids: [BOB_UID, ALICE_UID],
      user1Name: "Bob",
      user1FarmerId: "KJR-100002",
      user2Name: "Alice",
      user2FarmerId: "KJR-100001",
      lastMessageText: "",
      lastMessageSenderUid: "",
      lastMessageAt: now,
      user1UnreadCount: 0,
      user2UnreadCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice creates deterministic conversation
  await assertSucceeds(convRefAlice.set(validConvPayload));

  // Alice sends a private message to Bob atomically (creates message + updates conv + increments Bob's unread count)
  const msg1Time = new Date(Date.now() - 600);
  await assertSucceeds(
    aliceDb.runTransaction(async (tx) => {
      const cSnap = await tx.get(convRefAlice);
      const msgRef = convRefAlice.collection("messages").doc("msg_1");
      const bobUnread = (cSnap.data().user2UnreadCount || 0) + 1;
      tx.set(msgRef, {
        conversationId: convId,
        participantUids: [ALICE_UID, BOB_UID],
        senderUid: ALICE_UID,
        receiverUid: BOB_UID,
        senderName: "Alice",
        senderFarmerId: "AGRI-100001",
        text: "Namaste Bob! Spraying schedule check?",
        status: "SENT",
        createdAt: msg1Time,
      });
      tx.update(convRefAlice, {
        lastMessageText: "Namaste Bob! Spraying schedule check?",
        lastMessageSenderUid: ALICE_UID,
        lastMessageAt: msg1Time,
        user1UnreadCount: 0,
        user2UnreadCount: bobUnread,
        updatedAt: msg1Time,
      });
    })
  );

  // Sender spoofing by Alice or Charlie fails
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("spoof").set({
      conversationId: convId,
      participantUids: [ALICE_UID, BOB_UID],
      senderUid: BOB_UID,
      receiverUid: ALICE_UID,
      senderName: "Bob",
      senderFarmerId: "AGRI-100002",
      text: "Spoofed!",
      status: "SENT",
      createdAt: msg1Time,
    })
  );

  // Unrelated Charlie cannot list Alice_Bob conversations or messages, nor write into it
  await assertFails(charlieDb.collection("conversations").where("participantUids", "array-contains", ALICE_UID).get());
  await assertFails(charlieDb.collection("conversations").doc(convId).get());
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages")
      .where("participantUids", "array-contains", CHARLIE_UID).get()
  );

  // Bob lists his conversations and messages cleanly
  await assertSucceeds(
    bobDb.collection("conversations").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages")
      .where("participantUids", "array-contains", BOB_UID).get()
  );

  // Sender Alice cannot mark her own outgoing message as READ; only receiver Bob can!
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      status: "READ",
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      status: "READ",
    })
  );

  // Receiver Bob resets his own unread count to 0
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      user2UnreadCount: 0,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Bob CANNOT arbitrarily reset Alice's unread count or inflate Bob's
  await assertFails(
    bobDb.collection("conversations").doc(convId).update({
      user1UnreadCount: 5,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Security Gate 4: After removing/unfollowing, sending new messages is IMMEDIATELY blocked again!
  await assertSucceeds(bobDb.collection("follows").doc(followDocId).delete());
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_after_unfollow").set({
      conversationId: convId,
      participantUids: [ALICE_UID, BOB_UID],
      senderUid: ALICE_UID,
      receiverUid: BOB_UID,
      senderName: "Alice",
      senderFarmerId: "KJR-100001",
      text: "Blocked message",
      status: "SENT",
      createdAt: new Date(Date.now() - 50),
    })
  );
});

test("Krishi Officer direct consultation: farmer can message registered OFFICER without follow while Charlie cannot snoop", async () => {
  const farmerDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const officerDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const snooperDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    farmerDb.collection("farmer_profiles").doc(ALICE_UID).set({
      ...validProfile(ALICE_UID, "KJR-100001", "Alice Farmer"),
      role: "FARMER",
    })
  );
  await assertSucceeds(
    officerDb.collection("farmer_profiles").doc(BOB_UID).set({
      ...validProfile(BOB_UID, "KJR-200002", "Prof. Patel"),
      role: "OFFICER",
      officerSpecialty: "KVK Agronomy & Pest Specialist",
    })
  );

  // Invalid role enum rejected
  await assertFails(
    snooperDb.collection("farmer_profiles").doc(CHARLIE_UID).set({
      ...validProfile(CHARLIE_UID, "KJR-300003", "Charlie"),
      role: "SUPERADMIN",
    })
  );

  const convId = `${ALICE_UID}_${BOB_UID}`;
  const convRef = farmerDb.collection("conversations").doc(convId);

  // Farmer can start conversation directly with registered Krishi Officer WITHOUT prior follow
  await assertSucceeds(
    convRef.set({
      user1Uid: ALICE_UID,
      user2Uid: BOB_UID,
      participantUids: [ALICE_UID, BOB_UID],
      user1Name: "Alice Farmer",
      user1FarmerId: "KJR-100001",
      user2Name: "Prof. Patel",
      user2FarmerId: "KJR-200002",
      lastMessageText: "",
      lastMessageSenderUid: "",
      lastMessageAt: now,
      user1UnreadCount: 0,
      user2UnreadCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    convRef.collection("messages").doc("q1").set({
      conversationId: convId,
      participantUids: [ALICE_UID, BOB_UID],
      senderUid: ALICE_UID,
      receiverUid: BOB_UID,
      senderName: "Alice Farmer",
      senderFarmerId: "KJR-100001",
      text: "Sir, kapas na pan pila thai gaya chhe. Upay batavo.",
      status: "SENT",
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Officer can reply back directly
  await assertSucceeds(
    officerDb.collection("conversations").doc(convId).collection("messages").doc("a1").set({
      conversationId: convId,
      participantUids: [ALICE_UID, BOB_UID],
      senderUid: BOB_UID,
      receiverUid: ALICE_UID,
      senderName: "Prof. Patel",
      senderFarmerId: "KJR-200002",
      text: "Leaf underside check karo, whitefly mate Neem oil + NPK spray upyogi chhe.",
      status: "SENT",
      createdAt: new Date(Date.now() - 300),
    })
  );

  // Third party Charlie cannot read Farmer <-> Officer consultation
  await assertFails(snooperDb.collection("conversations").doc(convId).get());
  await assertFails(
    snooperDb.collection("conversations").doc(convId).collection("messages")
      .where("participantUids", "array-contains", CHARLIE_UID).get()
  );
});


