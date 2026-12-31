const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid";
const BOB = "bob_uid";
const CHARLIE = "charlie_uid";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowMinus(ms = 1000) {
  return new Date(Date.now() - ms);
}

function validProfile(uid, username = "alice") {
  const ts = nowMinus(5000);
  return {
    userId: uid,
    username,
    displayName: "Alice M.",
    bio: "Hello Turaburane",
    website: "",
    avatarData: "",
    postsCount: 0,
    followersCount: 0,
    followingCount: 0,
    visibility: "public",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPost(authorId, mediaType = "photo") {
  const ts = nowMinus(5000);
  return {
    authorId,
    authorUsername: "alice",
    authorAvatar: "",
    mediaData: "res:img_explore_kigali",
    mediaType,
    caption: "Golden hour over the hills",
    location: "Kigali",
    category: "Travel",
    audioTrack: mediaType === "reel" ? "Original audio" : "",
    filterName: "Original",
    likesCount: 0,
    commentsCount: 0,
    visibility: "public",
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("posts").where("visibility", "==", "public").get());
  await assertFails(db.collection("userProfiles").where("visibility", "==", "public").get());
  await assertFails(db.collection("users").doc(ALICE).get());
  await assertFails(db.collection("posts").doc("p1").set(validPost(ALICE)));
});

test("Private PII /users/{uid} is strictly owner-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = nowMinus(5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE).set({
    userId: ALICE,
    email: "alice@example.com",
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).get());
  await assertFails(bobDb.collection("users").doc(ALICE).get());
  await assertFails(bobDb.collection("users").doc(ALICE).update({ email: "hack@example.com", updatedAt: nowMinus(1000) }));
});

test("Public profiles support creation, filtered listing, owner edit, and reject spoofing/shadow fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();

  await assertSucceeds(aliceDb.collection("userProfiles").doc(ALICE).set(validProfile(ALICE)));
  await assertSucceeds(bobDb.collection("userProfiles").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("userProfiles").get());

  await assertSucceeds(aliceDb.collection("userProfiles").doc(ALICE).update({
    bio: "Updated bio!",
    updatedAt: nowMinus(1000),
  }));

  await assertFails(bobDb.collection("userProfiles").doc(ALICE).update({
    bio: "Hijacked",
    updatedAt: nowMinus(1000),
  }));

  await assertFails(aliceDb.collection("userProfiles").doc(ALICE).update({
    isAdmin: true,
    updatedAt: nowMinus(1000),
  }));

  await assertFails(aliceDb.collection("userProfiles").doc(CHARLIE).set({
    ...validProfile(CHARLIE, "charlie"),
    id: CHARLIE,
  }));
});

test("Atomic follow and unfollow batches update edges and counters", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  await assertSucceeds(aliceDb.collection("userProfiles").doc(ALICE).set(validProfile(ALICE, "alice")));
  await assertSucceeds(bobDb.collection("userProfiles").doc(BOB).set(validProfile(BOB, "bob")));

  const ts = nowMinus(1000);
  const followBatch = aliceDb.batch();
  followBatch.set(aliceDb.collection("userProfiles").doc(BOB).collection("followers").doc(ALICE), {
    followerId: ALICE,
    targetUserId: BOB,
    visibility: "public",
    createdAt: ts,
  });
  followBatch.set(aliceDb.collection("userProfiles").doc(ALICE).collection("following").doc(BOB), {
    followerId: ALICE,
    targetUserId: BOB,
    visibility: "public",
    createdAt: ts,
  });
  followBatch.update(aliceDb.collection("userProfiles").doc(BOB), {
    followersCount: 1,
    updatedAt: ts,
  });
  followBatch.update(aliceDb.collection("userProfiles").doc(ALICE), {
    followingCount: 1,
    updatedAt: ts,
  });
  await assertSucceeds(followBatch.commit());

  // Non-atomic direct counter tamper must fail
  await assertFails(aliceDb.collection("userProfiles").doc(BOB).update({
    followersCount: 99,
    updatedAt: nowMinus(500),
  }));

  const unfollowTs = nowMinus(200);
  const unfollowBatch = aliceDb.batch();
  unfollowBatch.delete(aliceDb.collection("userProfiles").doc(BOB).collection("followers").doc(ALICE));
  unfollowBatch.delete(aliceDb.collection("userProfiles").doc(ALICE).collection("following").doc(BOB));
  unfollowBatch.update(aliceDb.collection("userProfiles").doc(BOB), {
    followersCount: 0,
    updatedAt: unfollowTs,
  });
  unfollowBatch.update(aliceDb.collection("userProfiles").doc(ALICE), {
    followingCount: 0,
    updatedAt: unfollowTs,
  });
  await assertSucceeds(unfollowBatch.commit());
});

test("Posts: create, filtered list, atomic like/unlike, comments, delete ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();

  await assertSucceeds(aliceDb.collection("posts").doc("post_1").set(validPost(ALICE)));
  await assertSucceeds(bobDb.collection("posts").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("posts").get());

  // Atomic like by Bob
  const likeTs = nowMinus(1000);
  const likeBatch = bobDb.batch();
  likeBatch.set(bobDb.collection("posts").doc("post_1").collection("likes").doc(BOB), {
    postId: "post_1",
    userId: BOB,
    visibility: "public",
    createdAt: likeTs,
  });
  likeBatch.update(bobDb.collection("posts").doc("post_1"), {
    likesCount: 1,
    updatedAt: likeTs,
  });
  await assertSucceeds(likeBatch.commit());

  // Unpaired like increment fails
  await assertFails(bobDb.collection("posts").doc("post_1").update({
    likesCount: 5,
    updatedAt: nowMinus(500),
  }));

  // Comment by Bob
  const commentBatch = bobDb.batch();
  commentBatch.set(bobDb.collection("posts").doc("post_1").collection("comments").doc("c1"), {
    postId: "post_1",
    authorId: BOB,
    authorUsername: "bob",
    authorAvatar: "",
    text: "Incredible view!",
    visibility: "public",
    createdAt: likeTs,
  });
  commentBatch.update(bobDb.collection("posts").doc("post_1"), {
    commentsCount: 1,
    updatedAt: likeTs,
  });
  await assertSucceeds(commentBatch.commit());
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").collection("comments").where("visibility", "==", "public").get()
  );

  // Bob cannot delete Alice's post; Alice can
  await assertFails(bobDb.collection("posts").doc("post_1").delete());
  await assertSucceeds(aliceDb.collection("posts").doc("post_1").delete());
});

test("Stories and Saved posts enforce ownership and visibility", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = nowMinus(1000);

  await assertSucceeds(aliceDb.collection("stories").doc("s1").set({
    authorId: ALICE,
    authorUsername: "alice",
    authorAvatar: "",
    mediaData: "res:img_story_coffee",
    caption: "Morning brew",
    filterName: "Warm",
    visibility: "public",
    expiresAtEpochMs: Date.now() + 86400000,
    createdAt: ts,
  }));
  await assertSucceeds(bobDb.collection("stories").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("stories").doc("s1").delete());

  await assertSucceeds(aliceDb.collection("userProfiles").doc(ALICE).collection("savedPosts").doc("p1").set({
    userId: ALICE,
    postId: "p1",
    createdAt: ts,
  }));
  await assertSucceeds(aliceDb.collection("userProfiles").doc(ALICE).collection("savedPosts").get());
  await assertFails(bobDb.collection("userProfiles").doc(ALICE).collection("savedPosts").get());
});

test("Conversations and messages strictly isolate participants", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE).firestore();
  const ts = nowMinus(2000);
  const convId = `${ALICE}_${BOB}`;

  await assertSucceeds(aliceDb.collection("conversations").doc(convId).set({
    participantIds: [ALICE, BOB],
    userAId: ALICE,
    userAName: "alice",
    userAAvatar: "",
    userBId: BOB,
    userBName: "bob",
    userBAvatar: "",
    lastMessageText: "Hey Bob!",
    lastMessageSenderId: ALICE,
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertSucceeds(aliceDb.collection("conversations").doc(convId).collection("messages").doc("m1").set({
    conversationId: convId,
    participantIds: [ALICE, BOB],
    senderId: ALICE,
    text: "Hey Bob!",
    sharedPostId: "",
    createdAt: ts,
  }));

  await assertSucceeds(bobDb.collection("conversations").where("participantIds", "array-contains", BOB).get());
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").where("participantIds", "array-contains", BOB).get()
  );

  // Charlie cannot read or list
  await assertFails(charlieDb.collection("conversations").doc(convId).get());
  await assertFails(charlieDb.collection("conversations").doc(convId).collection("messages").where("participantIds", "array-contains", ALICE).get());
});

test("Future timestamp tampering is rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const future = new Date(Date.now() + 120000);
  await assertFails(aliceDb.collection("posts").doc("future_post").set({
    ...validPost(ALICE),
    createdAt: future,
    updatedAt: future,
  }));
});

test("Video posts, carousel posts, and Edit Post metadata succeed for owner only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = nowMinus(2000);

  await assertSucceeds(aliceDb.collection("posts").doc("vid_1").set({
    ...validPost(ALICE, "video"),
    videoData: "data:video/mp4;base64,AAAAIGZ0eXBpc29t",
    videoDurationMs: 4200,
    localVideoUri: "",
    extraMedia: [],
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertSucceeds(aliceDb.collection("posts").doc("car_1").set({
    ...validPost(ALICE, "carousel"),
    extraMedia: ["res:img_story_coffee", "res:img_reel_sunset"],
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertSucceeds(aliceDb.collection("posts").doc("vid_1").update({
    caption: "Edited caption!",
    location: "Kigali Heights",
    category: "Photography",
    filterName: "Golden",
    updatedAt: nowMinus(500),
  }));

  await assertFails(bobDb.collection("posts").doc("vid_1").update({
    caption: "Hijacked caption",
    updatedAt: nowMinus(500),
  }));
});

test("Notes and Story Highlights enforce ownership and public filtered read", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = nowMinus(2000);

  await assertSucceeds(aliceDb.collection("notes").doc(ALICE).set({
    userId: ALICE,
    username: "alice",
    avatarData: "",
    text: "Coffee run anyone?",
    visibility: "public",
    expiresAtEpochMs: Date.now() + 86400000,
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertSucceeds(bobDb.collection("notes").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("notes").doc(ALICE).update({
    text: "Spoofed note",
    updatedAt: nowMinus(500),
  }));

  await assertSucceeds(aliceDb.collection("userProfiles").doc(ALICE).collection("highlights").doc("h1").set({
    userId: ALICE,
    title: "Kigali Trip",
    coverMediaData: "res:img_explore_kigali",
    storyMediaData: "res:img_explore_kigali",
    storyCaption: "Best rooftop view!",
    visibility: "public",
    createdAt: ts,
  }));
  await assertSucceeds(
    bobDb.collection("userProfiles").doc(ALICE).collection("highlights").where("visibility", "==", "public").get()
  );
  await assertFails(
    bobDb.collection("userProfiles").doc(ALICE).collection("highlights").doc("h1").delete()
  );
});

test("Non-existent doc .get() checks succeed for hydration while private DMs remain isolated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE).firestore();
  const ts = nowMinus(2000);

  // Non-existent doc gets required before set() vs update()
  await assertSucceeds(aliceDb.collection("userProfiles").doc(ALICE).get());
  await assertSucceeds(aliceDb.collection("notes").doc(ALICE).get());
  await assertSucceeds(aliceDb.collection("conversations").doc(`${ALICE}_${BOB}`).get());
  await assertSucceeds(aliceDb.collection("conversations").doc(`${BOB}_${ALICE}`).get());
  await assertSucceeds(aliceDb.collection("posts").doc("missing_post").get());
  await assertSucceeds(aliceDb.collection("stories").doc("missing_story").get());
  await assertSucceeds(aliceDb.collection("posts").doc("missing_post").collection("likes").doc(ALICE).get());

  // Stranger cannot probe or read unrelated conversation IDs
  await assertFails(charlieDb.collection("conversations").doc(`${ALICE}_${BOB}`).get());

  // Full post, reel, story, note, and profile update flow succeeds after non-existent .get()
  await assertSucceeds(aliceDb.collection("userProfiles").doc(ALICE).set(validProfile(ALICE, "alice")));
  await assertSucceeds(aliceDb.collection("userProfiles").doc(ALICE).update({
    displayName: "Alice Updated",
    updatedAt: nowMinus(500),
  }));
  await assertSucceeds(aliceDb.collection("posts").doc("p_new").set(validPost(ALICE, "photo")));
  await assertSucceeds(aliceDb.collection("posts").doc("r_new").set(validPost(ALICE, "reel")));
  await assertSucceeds(aliceDb.collection("stories").doc("s_new").set({
    authorId: ALICE,
    authorUsername: "alice",
    authorAvatar: "",
    mediaData: "res:img_story_coffee",
    caption: "Fresh story",
    filterName: "Original",
    visibility: "public",
    expiresAtEpochMs: Date.now() + 86400000,
    createdAt: ts,
  }));
  await assertSucceeds(aliceDb.collection("notes").doc(ALICE).set({
    userId: ALICE,
    username: "alice",
    avatarData: "",
    text: "Working on Turaburane!",
    visibility: "public",
    expiresAtEpochMs: Date.now() + 86400000,
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertSucceeds(bobDb.collection("notes").doc(ALICE).get());
});

test("Notifications support like, comment, follow, share, and message from actors and reject spoofing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE).firestore();
  const ts = nowMinus(1000);

  const notifBase = (type, message, postId = "") => ({
    recipientId: ALICE,
    actorId: BOB,
    actorUsername: "bob",
    actorAvatar: "",
    type,
    postId,
    message,
    seen: false,
    createdAt: ts,
  });

  await assertSucceeds(
    bobDb.collection("userProfiles").doc(ALICE).collection("notifications").doc("n_share")
      .set(notifBase("share", "shared your post.", "post_1"))
  );
  await assertSucceeds(
    bobDb.collection("userProfiles").doc(ALICE).collection("notifications").doc("n_msg")
      .set(notifBase("message", "sent you a message: Hey!"))
  );
  await assertFails(
    bobDb.collection("userProfiles").doc(ALICE).collection("notifications").doc("n_invalid")
      .set(notifBase("unknown_type", "bad"))
  );
  await assertFails(
    bobDb.collection("userProfiles").doc(ALICE).collection("notifications").doc("n_seen")
      .set({ ...notifBase("share", "spoof"), seen: true })
  );
  await assertFails(
    charlieDb.collection("userProfiles").doc(ALICE).collection("notifications").doc("n_share").get()
  );
  await assertSucceeds(
    aliceDb.collection("userProfiles").doc(ALICE).collection("notifications").doc("n_share")
      .update({ seen: true })
  );
});

test("Username lookup allows unauthenticated exact get only, blocks list, and enforces ownership", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = nowMinus(1000);

  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice.k").set({
      userId: ALICE,
      username: "alice.k",
      email: "alice@example.com",
      updatedAt: ts,
    })
  );

  // Exact get works signed out; list is strictly blocked
  const snap = await assertSucceeds(unauthDb.collection("usernames").doc("alice.k").get());
  if (!snap.exists || snap.get("email") !== "alice@example.com") {
    throw new Error("Expected unauthenticated exact get to return email");
  }
  await assertFails(unauthDb.collection("usernames").get());
  await assertFails(bobDb.collection("usernames").get());

  // Other user cannot overwrite or delete Alice's handle
  await assertFails(
    bobDb.collection("usernames").doc("alice.k").set({
      userId: BOB,
      username: "alice.k",
      email: "bob@example.com",
      updatedAt: nowMinus(500),
    })
  );
  await assertFails(bobDb.collection("usernames").doc("alice.k").delete());
  await assertSucceeds(aliceDb.collection("usernames").doc("alice.k").update({
    userId: ALICE,
    username: "alice.k",
    email: "alice.new@example.com",
    updatedAt: nowMinus(500),
  }));
});

test("WebRTC calls allow participant SDP offer/answer and ICE candidate exchange only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE).firestore();
  const ts = nowMinus(1000);

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callId: "call_1",
      callerId: ALICE,
      callerName: "alice",
      callerAvatar: "",
      calleeId: BOB,
      calleeName: "bob",
      calleeAvatar: "",
      participantIds: [ALICE, BOB],
      type: "video",
      status: "ringing",
      answeredAtEpochMs: 0,
      endedAtEpochMs: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      offerSdp: "v=0\r\no=- 1 2 IN IP4 127.0.0.1\r\n",
      offerType: "offer",
      updatedAt: nowMinus(500),
    })
  );

  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "accepted",
      answerSdp: "v=0\r\no=- 3 4 IN IP4 127.0.0.1\r\n",
      answerType: "answer",
      answeredAtEpochMs: Date.now() - 500,
      updatedAt: nowMinus(300),
    })
  );

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").collection("offerCandidates").doc("c1").set({
      participantIds: [ALICE, BOB],
      senderId: ALICE,
      candidate: "candidate:1 1 UDP 2122252543 192.168.1.5 54321 typ host",
      sdpMid: "0",
      sdpMLineIndex: 0,
      createdAt: nowMinus(200),
    })
  );

  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").collection("offerCandidates")
      .where("participantIds", "array-contains", BOB).get()
  );

  await assertFails(
    charlieDb.collection("calls").doc("call_1").collection("offerCandidates")
      .where("participantIds", "array-contains", ALICE).get()
  );
  await assertFails(
    charlieDb.collection("calls").doc("call_1").update({
      offerSdp: "spoof",
      updatedAt: nowMinus(100),
    })
  );
});


