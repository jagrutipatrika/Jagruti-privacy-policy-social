const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("path");
const crypto = require("node:crypto");

const rulesPkgDir = path.dirname(path.dirname(require.resolve("@firebase/rules-unit-testing")));
const compatFirebase = require(require.resolve("firebase/compat/app", {
  paths: [rulesPkgDir, "/usr/local/lib/node_modules"],
}));
require(require.resolve("firebase/compat/firestore", {
  paths: [rulesPkgDir, "/usr/local/lib/node_modules"],
}));
const serverTimestamp = () => compatFirebase.firestore.FieldValue.serverTimestamp();

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_poet_123";
const BOB_UID = "bob_writer_456";
const ADMIN_EMAIL = "jagruti.emagazine@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowDate() {
  return new Date();
}

async function seedAcceptedConsent(uid, versions = {}) {
  const termsVersion = versions.termsVersion || "1.0.0";
  const guidelinesVersion = versions.guidelinesVersion || "1.0.0";
  const privacyVersion = versions.privacyVersion || "1.0.0";
  const recordId = `seed_consent_${uid}_${Date.now()}`;
  const ts = versions.timestamp || nowDate();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(uid).collection("consentRecords").doc(recordId).set({
      recordId,
      userId: uid,
      consentScreenVersion: "consent_v1",
      termsVersion,
      termsAccepted: true,
      termsAcceptedAt: ts,
      guidelinesVersion,
      guidelinesAccepted: true,
      guidelinesAcceptedAt: ts,
      privacyVersion,
      privacyAcknowledged: true,
      privacyAcknowledgedAt: ts,
      context: "initial_consent",
      recordedAt: ts,
    });
    await db.collection("users").doc(uid).collection("consentStatus").doc("current").set({
      userId: uid,
      latestRecordId: recordId,
      consentScreenVersion: "consent_v1",
      termsVersion,
      termsAccepted: true,
      termsAcceptedAt: ts,
      guidelinesVersion,
      guidelinesAccepted: true,
      guidelinesAcceptedAt: ts,
      privacyVersion,
      privacyAcknowledged: true,
      privacyAcknowledgedAt: ts,
      context: "initial_consent",
      updatedAt: ts,
    });
  });
}

function validAuthorPayload(uid, overrides = {}) {
  return {
    authorId: uid,
    displayName: "Sarala Devi",
    odiaName: "ସରଳା ଦେବୀ",
    handle: "sarala_writes",
    role: "Poet",
    bio: "Writing Odia verses by the Mahanadi.",
    location: "Cuttack, Odisha",
    followerCount: 0,
    followingCount: 0,
    postsCount: 0,
    isPublic: true,
    createdAt: nowDate(),
    updatedAt: nowDate(),
    ...overrides,
  };
}

function validPostPayload(uid, overrides = {}) {
  return {
    authorId: uid,
    authorName: "Sarala Devi",
    authorHandle: "sarala_writes",
    authorRole: "Poet",
    postType: "POETRY",
    category: "Poetry",
    language: "Odia",
    title: "ମହାନଦୀ ସନ୍ଧ୍ୟା",
    body: "ନୀଳ ନଦୀ ତୀରେ ସନ୍ଧ୍ୟା ଦୀପ ଜଳେ,\nଶବ୍ଦର ସ୍ରୋତରେ କବିତା ଝରେ।",
    tags: ["odia", "poetry"],
    readingMinutes: 2,
    appreciationCount: 0,
    commentCount: 0,
    status: "published",
    createdAt: nowDate(),
    updatedAt: nowDate(),
    ...overrides,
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

// --- NEGATIVE SECURITY TESTS ---

test("Unauthenticated caller cannot list posts or authors", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("posts").where("status", "==", "published").get());
  await assertFails(unauthDb.collection("authors").where("isPublic", "==", true).get());
});

test("User cannot create author profile for another UID or inject ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("authors").doc(BOB_UID).set(validAuthorPayload(BOB_UID)));
  await assertFails(
    aliceDb.collection("authors").doc(ALICE_UID).set(validAuthorPayload(ALICE_UID, { isVerified: true }))
  );
});

test("Private PII doc is strictly isolated to owner", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("private").doc("info").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      createdAt: nowDate(),
      updatedAt: nowDate(),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("private").doc("info").get());

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("info").get());
});

test("Query alignment: unfiltered list on posts or reports fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("posts").get());
  await assertFails(aliceDb.collection("reports").get());
});

test("Post creation rejects spoofed authorId, non-zero counts, or unsupported postType", async () => {
  await seedAcceptedConsent(ALICE_UID);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("posts").doc("p1").set(validPostPayload(BOB_UID)));
  await assertFails(aliceDb.collection("posts").doc("p2").set(validPostPayload(ALICE_UID, { appreciationCount: 99 })));
  await assertFails(aliceDb.collection("posts").doc("p3").set(validPostPayload(ALICE_UID, { postType: "REEL_VIDEO" })));
});

test("Cross-user post edit or deletion is rejected", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("posts").doc("alice_poem").set(validPostPayload(ALICE_UID));
  });
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("posts").doc("alice_poem").update({ title: "Hacked", updatedAt: nowDate() }));
  await assertFails(bobDb.collection("posts").doc("alice_poem").delete());
});

test("Email spoofing test: unverified admin email cannot moderate reports", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("posts").doc("p1").set(validPostPayload(ALICE_UID));
    await ctx.firestore().collection("reports").doc("r1").set({
      reporterId: BOB_UID,
      postId: "p1",
      postTitle: "Test",
      reason: "Plagiarism",
      details: "Copied verse",
      status: "pending",
      createdAt: nowDate(),
      updatedAt: nowDate(),
    });
  });

  const spoofedAdminDb = testEnv.authenticatedContext("spoof_1", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofedAdminDb.collection("reports").doc("r1").update({
    status: "reviewed",
    updatedAt: nowDate(),
  }));
});

// --- POSITIVE FUNCTIONAL & ATOMICITY TESTS ---

test("Author can create profile, publish post, and query published feed", async () => {
  await seedAcceptedConsent(ALICE_UID);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("authors").doc(ALICE_UID).set(validAuthorPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("posts").doc("post_1").set(validPostPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("posts").where("status", "==", "published").get());
  await assertSucceeds(aliceDb.collection("authors").where("isPublic", "==", true).get());
});

test("Atomic appreciation batch succeeds while standalone count inflation fails", async () => {
  await seedAcceptedConsent(BOB_UID);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("posts").doc("post_1").set(validPostPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  // Standalone inflation must fail (existsAfter check)
  await assertFails(bobDb.collection("posts").doc("post_1").update({ appreciationCount: 1 }));

  // Atomic batch creating appreciation + incrementing count succeeds
  const batch = bobDb.batch();
  batch.set(
    bobDb.collection("posts").doc("post_1").collection("appreciations").doc(BOB_UID),
    { userId: BOB_UID, createdAt: nowDate() }
  );
  batch.update(bobDb.collection("posts").doc("post_1"), { appreciationCount: 1 });
  await assertSucceeds(batch.commit());
});

test("Verified admin can review report and moderate post status", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("posts").doc("p1").set(validPostPayload(ALICE_UID));
    await ctx.firestore().collection("reports").doc("r1").set({
      reporterId: BOB_UID,
      postId: "p1",
      postTitle: "Test",
      reason: "Plagiarism",
      details: "Copied verse",
      status: "pending",
      createdAt: nowDate(),
      updatedAt: nowDate(),
    });
  });

  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(adminDb.collection("reports").doc("r1").update({
    status: "reviewed",
    updatedAt: nowDate(),
  }));
  await assertSucceeds(adminDb.collection("posts").doc("p1").update({
    status: "flagged",
    updatedAt: nowDate(),
  }));
  await assertSucceeds(adminDb.collection("posts").get());
});

test("Only primary verified admin can grant/revoke /admins and promoted admin can moderate", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("authors").doc(BOB_UID).set(validAuthorPayload(BOB_UID));
    await ctx.firestore().collection("posts").doc("p1").set(validPostPayload(ALICE_UID));
  });

  // Non-admin Alice cannot self-promote or list /admins
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("admins").doc(ALICE_UID).set({
    adminId: ALICE_UID,
    displayName: "Alice",
    grantedBy: ALICE_UID,
    createdAt: nowDate(),
  }));
  await assertFails(aliceDb.collection("admins").get());

  // Primary admin promotes Bob
  const primaryAdminDb = testEnv.authenticatedContext("primary_admin", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(primaryAdminDb.collection("admins").doc(BOB_UID).set({
    adminId: BOB_UID,
    displayName: "Bob Moderator",
    grantedBy: "primary_admin",
    createdAt: nowDate(),
  }));

  // Promoted Bob can moderate posts
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(bobDb.collection("posts").doc("p1").update({
    status: "flagged",
    updatedAt: nowDate(),
  }));
});

test("Author can save, replace, and remove own photoUrl while local paths, cross-user, and oversized URLs are rejected", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("authors").doc(ALICE_UID).set(validAuthorPayload(ALICE_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Save initial Firebase Storage HTTPS download URL
  await assertSucceeds(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      photoUrl: "https://firebasestorage.googleapis.com/v0/b/test/o/avatar_1.jpg?alt=media&token=abc",
      updatedAt: nowDate(),
    })
  );
  // Replace with new Firebase Storage HTTPS URL
  await assertSucceeds(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      photoUrl: "https://firebasestorage.googleapis.com/v0/b/test/o/avatar_2.jpg?alt=media&token=def",
      updatedAt: nowDate(),
    })
  );
  // Remove profile photo (empty string)
  await assertSucceeds(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      photoUrl: "",
      updatedAt: nowDate(),
    })
  );
  // Reject local file:// or content:// URIs
  await assertFails(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      photoUrl: "content://media/picker/0/com.android.providers.media.photopicker/media/123",
      updatedAt: nowDate(),
    })
  );
  await assertFails(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      photoUrl: "file:///data/user/0/app/cache/avatar.jpg",
      updatedAt: nowDate(),
    })
  );
  // Reject cross-user modification
  await assertFails(
    bobDb.collection("authors").doc(ALICE_UID).update({
      photoUrl: "https://evil.example/avatar.jpg",
      updatedAt: nowDate(),
    })
  );
  // Reject oversized URL (>2048 chars)
  await assertFails(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      photoUrl: "https://firebasestorage.googleapis.com/" + "x".repeat(2100),
      updatedAt: nowDate(),
    })
  );
});

function convIdFor(u1, u2) {
  return u1 < u2 ? `${u1}_${u2}` : `${u2}_${u1}`;
}

function sortedPair(u1, u2) {
  return u1 < u2 ? [u1, u2] : [u2, u1];
}

test("Private 1-to-1 text-only messaging enforces membership, anti-impersonation, no attachments, and read status", async () => {
  const CHARLIE_UID = "charlie_789";
  await seedAcceptedConsent(ALICE_UID);
  await seedAcceptedConsent(BOB_UID);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("authors").doc(ALICE_UID).set(validAuthorPayload(ALICE_UID));
    await ctx.firestore().collection("authors").doc(BOB_UID).set(validAuthorPayload(BOB_UID, { displayName: "Bob Poet", handle: "bob_poet" }));
    await ctx.firestore().collection("authors").doc(CHARLIE_UID).set(validAuthorPayload(CHARLIE_UID, { displayName: "Charlie", handle: "charlie" }));
  });

  const cid = convIdFor(ALICE_UID, BOB_UID);
  const pair = sortedPair(ALICE_UID, BOB_UID);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const initialConv = {
    participantIds: pair,
    participantNames: { [ALICE_UID]: "Sarala Devi", [BOB_UID]: "Bob Poet" },
    participantHandles: { [ALICE_UID]: "sarala_writes", [BOB_UID]: "bob_poet" },
    participantPhotos: { [ALICE_UID]: "", [BOB_UID]: "" },
    unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
    lastReadAt: { [ALICE_UID]: nowDate(), [BOB_UID]: nowDate() },
    lastMessageText: "",
    lastMessageSenderId: "",
    lastMessageAt: nowDate(),
    createdAt: nowDate(),
    updatedAt: nowDate(),
  };

  await assertSucceeds(aliceDb.collection("conversations").doc(cid).set(initialConv));

  // Charlie cannot read, list, or write into Alice-Bob conversation
  await assertFails(charlieDb.collection("conversations").doc(cid).get());
  await assertFails(charlieDb.collection("conversations").get());
  await assertFails(
    charlieDb.collection("conversations").doc(cid).collection("messages").doc("m_charlie").set({
      conversationId: cid,
      memberUids: pair,
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      senderPhotoUrl: "",
      recipientId: ALICE_UID,
      text: "Intruding",
      isRead: false,
      createdAt: nowDate(),
    })
  );

  // Alice cannot impersonate Bob
  await assertFails(
    aliceDb.collection("conversations").doc(cid).collection("messages").doc("m_spoof").set({
      conversationId: cid,
      memberUids: pair,
      senderId: BOB_UID,
      senderName: "Bob Poet",
      senderPhotoUrl: "",
      recipientId: ALICE_UID,
      text: "Impersonation attempt",
      isRead: false,
      createdAt: nowDate(),
    })
  );

  // Alice cannot attach video/image/file fields
  await assertFails(
    aliceDb.collection("conversations").doc(cid).collection("messages").doc("m_media").set({
      conversationId: cid,
      memberUids: pair,
      senderId: ALICE_UID,
      senderName: "Sarala Devi",
      senderPhotoUrl: "",
      recipientId: BOB_UID,
      text: "Look at this",
      videoUrl: "https://example.com/reel.mp4",
      isRead: false,
      createdAt: nowDate(),
    })
  );

  // Alice sends valid text-only message and updates conversation unread count for Bob
  const batch = aliceDb.batch();
  batch.set(
    aliceDb.collection("conversations").doc(cid).collection("messages").doc("m1"),
    {
      conversationId: cid,
      memberUids: pair,
      senderId: ALICE_UID,
      senderName: "Sarala Devi",
      senderPhotoUrl: "",
      recipientId: BOB_UID,
      text: "ନମସ୍କାର ବନ୍ଧୁ, ଆପଣଙ୍କ କବିତା ଖୁବ୍ ସୁନ୍ଦର।",
      isRead: false,
      createdAt: nowDate(),
    }
  );
  batch.update(aliceDb.collection("conversations").doc(cid), {
    lastMessageText: "ନମସ୍କାର ବନ୍ଧୁ, ଆପଣଙ୍କ କବିତା ଖୁବ୍ ସୁନ୍ଦର।",
    lastMessageSenderId: ALICE_UID,
    lastMessageAt: nowDate(),
    [`unreadCounts.${ALICE_UID}`]: 0,
    [`unreadCounts.${BOB_UID}`]: 1,
    [`lastReadAt.${ALICE_UID}`]: nowDate(),
    updatedAt: nowDate(),
  });
  await assertSucceeds(batch.commit());

  // Bob lists conversations & messages with matching filters
  await assertSucceeds(bobDb.collection("conversations").where("participantIds", "array-contains", BOB_UID).get());
  await assertSucceeds(
    bobDb.collection("conversations").doc(cid).collection("messages").where("memberUids", "array-contains", BOB_UID).get()
  );

  // Alice cannot mark her own message read, Bob CAN mark it read and reset only his unread count
  await assertFails(
    aliceDb.collection("conversations").doc(cid).collection("messages").doc("m1").update({
      isRead: true,
      readAt: nowDate(),
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(cid).collection("messages").doc("m1").update({
      isRead: true,
      readAt: nowDate(),
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(cid).update({
      [`unreadCounts.${BOB_UID}`]: 0,
      [`lastReadAt.${BOB_UID}`]: nowDate(),
      updatedAt: nowDate(),
    })
  );
});

test("Blocking stops messaging and user reports are restricted to reporter and admins", async () => {
  await seedAcceptedConsent(ALICE_UID);
  await seedAcceptedConsent(BOB_UID);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("authors").doc(ALICE_UID).set(validAuthorPayload(ALICE_UID));
    await ctx.firestore().collection("authors").doc(BOB_UID).set(validAuthorPayload(BOB_UID, { displayName: "Bob Poet", handle: "bob_poet" }));
  });

  const cid = convIdFor(ALICE_UID, BOB_UID);
  const pair = sortedPair(ALICE_UID, BOB_UID);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("conversations").doc(cid).set({
    participantIds: pair,
    participantNames: { [ALICE_UID]: "Sarala Devi", [BOB_UID]: "Bob Poet" },
    participantHandles: { [ALICE_UID]: "sarala_writes", [BOB_UID]: "bob_poet" },
    participantPhotos: { [ALICE_UID]: "", [BOB_UID]: "" },
    unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
    lastReadAt: { [ALICE_UID]: nowDate(), [BOB_UID]: nowDate() },
    lastMessageText: "",
    lastMessageSenderId: "",
    lastMessageAt: nowDate(),
    createdAt: nowDate(),
    updatedAt: nowDate(),
  }));

  // Bob blocks Alice
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("blocked").doc(ALICE_UID).set({
      blockedAuthorId: ALICE_UID,
      blockedName: "Sarala Devi",
      createdAt: nowDate(),
    })
  );

  // Alice cannot list Bob's blocked collection
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("blocked").get());

  // Alice can no longer send messages to Bob
  await assertFails(
    aliceDb.collection("conversations").doc(cid).collection("messages").doc("m_blocked").set({
      conversationId: cid,
      memberUids: pair,
      senderId: ALICE_UID,
      senderName: "Sarala Devi",
      senderPhotoUrl: "",
      recipientId: BOB_UID,
      text: "Hello?",
      isRead: false,
      createdAt: nowDate(),
    })
  );

  // Alice submits a user report; Bob cannot read it, Admin can update it
  await assertSucceeds(
    aliceDb.collection("userReports").doc("ur1").set({
      reporterId: ALICE_UID,
      reportedUserId: BOB_UID,
      reportedUserName: "Bob Poet",
      conversationId: cid,
      reason: "Harassment or Hate Speech",
      details: "Abusive private messages",
      status: "pending",
      createdAt: nowDate(),
      updatedAt: nowDate(),
    })
  );
  await assertFails(bobDb.collection("userReports").doc("ur1").get());

  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    adminDb.collection("userReports").doc("ur1").update({
      status: "reviewed",
      updatedAt: nowDate(),
    })
  );
});

test("Author followers and following subcollections allow authenticated reads and prevent spoofing", async () => {
  await seedAcceptedConsent(ALICE_UID);
  await seedAcceptedConsent(BOB_UID);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("authors").doc(ALICE_UID).set(validAuthorPayload(ALICE_UID));
    await ctx.firestore().collection("authors").doc(BOB_UID).set(validAuthorPayload(BOB_UID, { displayName: "Bob Poet", handle: "bob_poet" }));
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Unauthenticated caller cannot list author followers or following
  await assertFails(unauthDb.collection("authors").doc(ALICE_UID).collection("followers").get());
  await assertFails(unauthDb.collection("authors").doc(BOB_UID).collection("following").get());

  // Bob cannot spoof Alice following him or make Alice follow herself
  await assertFails(
    bobDb.collection("authors").doc(BOB_UID).collection("followers").doc(ALICE_UID).set({
      followerId: ALICE_UID,
      followerName: "Sarala Devi",
      followerRole: "Poet",
      createdAt: nowDate(),
    })
  );
  await assertFails(
    aliceDb.collection("authors").doc(ALICE_UID).collection("followers").doc(ALICE_UID).set({
      followerId: ALICE_UID,
      followerName: "Sarala Devi",
      followerRole: "Poet",
      createdAt: nowDate(),
    })
  );

  // Bob validly follows Alice across private and public follow edges
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("following").doc(ALICE_UID).set({
      targetAuthorId: ALICE_UID,
      targetName: "Sarala Devi",
      targetRole: "Poet",
      createdAt: nowDate(),
    })
  );
  await assertSucceeds(
    bobDb.collection("authors").doc(BOB_UID).collection("following").doc(ALICE_UID).set({
      targetAuthorId: ALICE_UID,
      targetName: "Sarala Devi",
      targetRole: "Poet",
      createdAt: nowDate(),
    })
  );
  await assertSucceeds(
    bobDb.collection("authors").doc(ALICE_UID).collection("followers").doc(BOB_UID).set({
      followerId: BOB_UID,
      followerName: "Bob Poet",
      followerRole: "Poet",
      createdAt: nowDate(),
    })
  );

  // Authenticated members can read Alice's followers and Bob's following lists
  await assertSucceeds(aliceDb.collection("authors").doc(ALICE_UID).collection("followers").get());
  await assertSucceeds(aliceDb.collection("authors").doc(BOB_UID).collection("following").get());

  // Alice cannot delete Bob's following entry
  await assertFails(aliceDb.collection("authors").doc(BOB_UID).collection("following").doc(ALICE_UID).delete());
});

test("Verified Author badge can only be granted or removed by authorized Admins", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("authors").doc(ALICE_UID).set(validAuthorPayload(ALICE_UID));
    await ctx.firestore().collection("authors").doc(BOB_UID).set(
      validAuthorPayload(BOB_UID, { displayName: "Bob Moderator", handle: "bob_mod" })
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_admin", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const primaryAdminDb = testEnv.authenticatedContext("primary_admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Ordinary author (even self) cannot self-verify or forge verification fields
  await assertFails(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      isVerified: true,
      verifiedAt: nowDate(),
      verifiedBy: ALICE_UID,
      updatedAt: nowDate(),
    })
  );
  await assertFails(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: nowDate(),
    })
  );

  // Unverified-email admin spoof cannot verify authors
  await assertFails(
    spoofedAdminDb.collection("authors").doc(ALICE_UID).update({
      isVerified: true,
      verifiedAt: nowDate(),
      verifiedBy: "spoof_admin",
      updatedAt: nowDate(),
    })
  );

  // Admin cannot verify while altering other profile fields or spoofing verifiedBy
  await assertFails(
    primaryAdminDb.collection("authors").doc(ALICE_UID).update({
      isVerified: true,
      verifiedAt: nowDate(),
      verifiedBy: "someone_else",
      updatedAt: nowDate(),
    })
  );
  await assertFails(
    primaryAdminDb.collection("authors").doc(ALICE_UID).update({
      isVerified: true,
      verifiedAt: nowDate(),
      verifiedBy: "primary_admin_uid",
      bio: "Admin altered bio",
      updatedAt: nowDate(),
    })
  );

  // Primary verified Admin grants verification cleanly
  await assertSucceeds(
    primaryAdminDb.collection("authors").doc(ALICE_UID).update({
      isVerified: true,
      verifiedAt: nowDate(),
      verifiedBy: "primary_admin_uid",
      updatedAt: nowDate(),
    })
  );

  // Verified author can still update own profile bio/photo without losing or forging verification
  await assertSucceeds(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      bio: "Updated poetry bio while verified.",
      updatedAt: nowDate(),
    })
  );
  // Verified author cannot remove or overwrite verifiedBy themselves
  await assertFails(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      isVerified: false,
      verifiedAt: null,
      verifiedBy: null,
      updatedAt: nowDate(),
    })
  );

  // Delegated Admin in /admins can also remove or grant verification
  await assertSucceeds(
    primaryAdminDb.collection("admins").doc(BOB_UID).set({
      adminId: BOB_UID,
      displayName: "Bob Moderator",
      grantedBy: "primary_admin_uid",
      createdAt: nowDate(),
    })
  );
  await assertSucceeds(
    bobDb.collection("authors").doc(ALICE_UID).update({
      isVerified: false,
      verifiedAt: null,
      verifiedBy: null,
      updatedAt: nowDate(),
    })
  );
  await assertSucceeds(
    bobDb.collection("authors").doc(ALICE_UID).update({
      isVerified: true,
      verifiedAt: nowDate(),
      verifiedBy: BOB_UID,
      updatedAt: nowDate(),
    })
  );
});

function validAdminNotificationPayload(postId, adminUid, overrides = {}) {
  return {
    postId,
    authorId: adminUid,
    authorName: "Editorial Desk",
    announcementType: "Literary Event",
    postType: "TEXT",
    headerTitle: "ଜାଗୃତି ପତ୍ରିକା – ନୂତନ ସୂଚନା",
    postTitle: "Annual Odia Open Mic Night",
    previewText: "Join our weekend literary gathering in Cuttack and online.",
    deliveryStatus: "pending",
    targetedAuthorsCount: 0,
    targetedTokensCount: 0,
    deliveredCount: 0,
    failedCount: 0,
    publishedAt: nowDate(),
    updatedAt: nowDate(),
    ...overrides,
  };
}

test("Admin can publish announcement & broadcast once; drafts and ordinary users cannot trigger notifications", async () => {
  await seedAcceptedConsent("primary_admin_uid");
  await seedAcceptedConsent(ALICE_UID);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("authors").doc(ALICE_UID).set(validAuthorPayload(ALICE_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const primaryAdminDb = testEnv.authenticatedContext("primary_admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Ordinary author cannot create adminNotification or mark post as isAdminAnnouncement/notifyAllAuthors
  await assertFails(
    aliceDb.collection("posts").doc("spoof_ann").set(
      validPostPayload(ALICE_UID, {
        isAdminAnnouncement: true,
        notifyAllAuthors: true,
      })
    )
  );
  const badBatch = aliceDb.batch();
  badBatch.set(aliceDb.collection("posts").doc("alice_ann"), validPostPayload(ALICE_UID));
  badBatch.set(
    aliceDb.collection("adminNotifications").doc("alice_ann"),
    validAdminNotificationPayload("alice_ann", ALICE_UID)
  );
  await assertFails(badBatch.commit());

  // Draft post by Admin NEVER permits creating an adminNotification
  const draftBatch = primaryAdminDb.batch();
  draftBatch.set(
    primaryAdminDb.collection("posts").doc("draft_ann"),
    validPostPayload("primary_admin_uid", {
      status: "draft",
      announcementType: "Open Mic",
      isAdminAnnouncement: true,
      notifyAllAuthors: false,
      notificationTriggered: false,
    })
  );
  draftBatch.set(
    primaryAdminDb.collection("adminNotifications").doc("draft_ann"),
    validAdminNotificationPayload("draft_ann", "primary_admin_uid")
  );
  await assertFails(draftBatch.commit());

  // Admin saving draft WITHOUT notification succeeds
  await assertSucceeds(
    primaryAdminDb.collection("posts").doc("draft_only").set(
      validPostPayload("primary_admin_uid", {
        status: "draft",
        announcementType: "Open Mic",
        isAdminAnnouncement: true,
        notifyAllAuthors: false,
        notificationTriggered: false,
      })
    )
  );

  // Publishing draft cleanly creates single adminNotification in same batch
  const publishDraftBatch = primaryAdminDb.batch();
  publishDraftBatch.update(primaryAdminDb.collection("posts").doc("draft_only"), {
    title: "Updated Open Mic Invite",
    body: "Revised schedule for poets and storytellers.",
    category: "Culture & Heritage",
    language: "Odia",
    tags: ["openmic", "notice"],
    readingMinutes: 1,
    status: "published",
    announcementType: "Open Mic",
    isAdminAnnouncement: true,
    notifyAllAuthors: true,
    notificationTriggered: true,
    updatedAt: nowDate(),
  });
  publishDraftBatch.set(
    primaryAdminDb.collection("adminNotifications").doc("draft_only"),
    validAdminNotificationPayload("draft_only", "primary_admin_uid")
  );
  await assertSucceeds(publishDraftBatch.commit());

  // Re-triggering/duplicating adminNotification on an already published post fails (doc already exists)
  await assertFails(
    primaryAdminDb.collection("adminNotifications").doc("draft_only").set(
      validAdminNotificationPayload("draft_only", "primary_admin_uid")
    )
  );

  // Editing published announcement body/title succeeds without creating duplicate notifications
  await assertSucceeds(
    primaryAdminDb.collection("posts").doc("draft_only").update({
      title: "Edited Open Mic Invite",
      body: "Updated venue timing at 6:00 PM.",
      category: "Culture & Heritage",
      language: "Odia",
      tags: ["openmic"],
      readingMinutes: 1,
      status: "published",
      updatedAt: nowDate(),
    })
  );

  // Signed-in authors can read/list adminNotifications
  await assertSucceeds(aliceDb.collection("adminNotifications").get());
});

test("Notification read states, preferences, and multi-device FCM tokens are isolated per user", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("posts").doc("ann_1").set(
      validPostPayload("primary_admin_uid", {
        isAdminAnnouncement: true,
        notifyAllAuthors: true,
        notificationTriggered: true,
      })
    );
    await ctx.firestore().collection("adminNotifications").doc("ann_1").set(
      validAdminNotificationPayload("ann_1", "primary_admin_uid")
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Alice marks ann_1 as read
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notificationStates").doc("ann_1").set({
      notificationId: "ann_1",
      userId: ALICE_UID,
      isRead: true,
      readAt: nowDate(),
    })
  );
  // Bob cannot read or write Alice's notificationStates
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notificationStates").doc("ann_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notificationStates").doc("ann_1").set({
      notificationId: "ann_1",
      userId: BOB_UID,
      isRead: false,
    })
  );

  // Alice manages notification preferences (disable push while keeping in-app)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("notifications").set({
      userId: ALICE_UID,
      pushEnabled: false,
      announcementsEnabled: true,
      updatedAt: nowDate(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("notifications").update({
      allReadBeforeAt: nowDate(),
      updatedAt: nowDate(),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("preferences").doc("notifications").get()
  );

  // Alice registers two Android devices
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_phone_1").set({
      deviceId: "dev_phone_1",
      userId: ALICE_UID,
      fcmToken: "fcm_token_phone_1_abcdefghij",
      pushEnabled: true,
      platform: "android",
      deviceLabel: "Pixel 8",
      createdAt: nowDate(),
      updatedAt: nowDate(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_tablet_2").set({
      deviceId: "dev_tablet_2",
      userId: ALICE_UID,
      fcmToken: "fcm_token_tablet_2_abcdefghij",
      pushEnabled: true,
      platform: "android",
      deviceLabel: "Galaxy Tab",
      createdAt: nowDate(),
      updatedAt: nowDate(),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_tablet_2").delete()
  );
});

test("Username reservation enforces uniqueness, format, reserved words, and owner-only changes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Unauthenticated caller may check single valid username availability (get), never list all usernames
  await assertSucceeds(unauthDb.collection("usernames").doc("sarala_poet").get());
  await assertFails(unauthDb.collection("usernames").get());
  await assertFails(aliceDb.collection("usernames").get());

  // Unauthenticated caller cannot reserve a username
  await assertFails(
    unauthDb.collection("usernames").doc("sarala_poet").set({
      uid: ALICE_UID,
      username: "Sarala_Poet",
      usernameLowercase: "sarala_poet",
      createdAt: nowDate(),
      updatedAt: nowDate(),
    })
  );

  // Reserved usernames are blocked
  await assertFails(
    aliceDb.collection("usernames").doc("admin").set({
      uid: ALICE_UID,
      username: "admin",
      usernameLowercase: "admin",
      createdAt: nowDate(),
      updatedAt: nowDate(),
    })
  );
  await assertFails(
    aliceDb.collection("usernames").doc("administrator").set({
      uid: ALICE_UID,
      username: "administrator",
      usernameLowercase: "administrator",
      createdAt: nowDate(),
      updatedAt: nowDate(),
    })
  );

  // Alice atomically claims Sarala_Poet + creates author + private info
  const aliceBatch = aliceDb.batch();
  aliceBatch.set(aliceDb.collection("usernames").doc("sarala_poet"), {
    uid: ALICE_UID,
    username: "Sarala_Poet",
    usernameLowercase: "sarala_poet",
    createdAt: nowDate(),
    updatedAt: nowDate(),
  });
  aliceBatch.set(
    aliceDb.collection("authors").doc(ALICE_UID),
    validAuthorPayload(ALICE_UID, {
      handle: "Sarala_Poet",
      usernameLowercase: "sarala_poet",
      accountStatus: "active",
      usernameConfirmed: true,
      authProviders: ["password"],
    })
  );
  aliceBatch.set(aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("info"), {
    userId: ALICE_UID,
    email: "sarala@example.com",
    emailVerified: false,
    authProviders: ["password"],
    createdAt: nowDate(),
    updatedAt: nowDate(),
  });
  await assertSucceeds(aliceBatch.commit());

  // Case-insensitive duplicate claim by Bob fails (same sarala_poet doc ID)
  await assertFails(
    bobDb.collection("usernames").doc("sarala_poet").set({
      uid: BOB_UID,
      username: "SARALA_POET",
      usernameLowercase: "sarala_poet",
      createdAt: nowDate(),
      updatedAt: nowDate(),
    })
  );

  // Bob cannot claim Alice's username on his author document even without touching /usernames
  await assertFails(
    bobDb.collection("authors").doc(BOB_UID).set(
      validAuthorPayload(BOB_UID, {
        handle: "Sarala_Poet",
        usernameLowercase: "sarala_poet",
      })
    )
  );

  // Bob cannot delete Alice's username reservation
  await assertFails(bobDb.collection("usernames").doc("sarala_poet").delete());

  // Passwords and email PII are strictly forbidden on public author documents and private user docs
  await assertFails(
    bobDb.collection("authors").doc(BOB_UID).set(
      validAuthorPayload(BOB_UID, {
        email: "bob@example.com",
      })
    )
  );
  await assertFails(
    bobDb.collection("authors").doc(BOB_UID).set(
      validAuthorPayload(BOB_UID, {
        password: "plaintext-forbidden",
      })
    )
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("info").update({
      passwordHash: "forbidden",
    })
  );

  // Unauthenticated access to private info, authors, or conversations is denied
  await assertFails(unauthDb.collection("authors").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("private").doc("info").get());
  await assertFails(unauthDb.collection("conversations").doc(`${ALICE_UID}_${BOB_UID}`).get());
});

test("Mandatory consent gate blocks unconsented community writes and unblocks after atomic consent batch", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("authors").doc(ALICE_UID).set(validAuthorPayload(ALICE_UID));
    await ctx.firestore().collection("authors").doc(BOB_UID).set(
      validAuthorPayload(BOB_UID, { displayName: "Bob Poet", handle: "bob_poet" })
    );
    await ctx.firestore().collection("posts").doc("existing_post").set(validPostPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const cid = convIdFor(ALICE_UID, BOB_UID);
  const pair = sortedPair(ALICE_UID, BOB_UID);

  // Without consent, all community writes are blocked by Firestore Security Rules
  await assertFails(aliceDb.collection("posts").doc("blocked_p1").set(validPostPayload(ALICE_UID)));
  await assertFails(
    aliceDb.collection("posts").doc("existing_post").collection("comments").doc("c1").set({
      postId: "existing_post",
      authorId: ALICE_UID,
      authorName: "Sarala Devi",
      authorRole: "Poet",
      body: "Nice poem",
      createdAt: nowDate(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("existing_post").set({
      postId: "existing_post",
      title: "ମହାନଦୀ ସନ୍ଧ୍ୟା",
      authorName: "Bob Poet",
      postType: "POETRY",
      createdAt: nowDate(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("following").doc(BOB_UID).set({
      targetAuthorId: BOB_UID,
      targetName: "Bob Poet",
      targetRole: "Poet",
      createdAt: nowDate(),
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc(cid).set({
      participantIds: pair,
      participantNames: { [ALICE_UID]: "Sarala Devi", [BOB_UID]: "Bob Poet" },
      participantHandles: { [ALICE_UID]: "sarala_writes", [BOB_UID]: "bob_poet" },
      participantPhotos: { [ALICE_UID]: "", [BOB_UID]: "" },
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      lastReadAt: { [ALICE_UID]: nowDate(), [BOB_UID]: nowDate() },
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageAt: nowDate(),
      createdAt: nowDate(),
      updatedAt: nowDate(),
    })
  );
  await assertFails(
    aliceDb.collection("reports").doc("rep_unconsented").set({
      reporterId: ALICE_UID,
      postId: "existing_post",
      postTitle: "Test",
      reason: "Spam",
      details: "Test",
      status: "pending",
      createdAt: nowDate(),
      updatedAt: nowDate(),
    })
  );

  // Reading legal documents and editing own profile remain allowed
  await assertSucceeds(aliceDb.collection("legalDocuments").get());

  // Submitting atomic consent batch with serverTimestamp succeeds
  const consentBatch = aliceDb.batch();
  consentBatch.set(aliceDb.collection("users").doc(ALICE_UID).collection("consentRecords").doc("rec_1"), {
    recordId: "rec_1",
    userId: ALICE_UID,
    consentScreenVersion: "consent_v1",
    termsVersion: "1.0.0",
    termsAccepted: true,
    termsAcceptedAt: serverTimestamp(),
    guidelinesVersion: "1.0.0",
    guidelinesAccepted: true,
    guidelinesAcceptedAt: serverTimestamp(),
    privacyVersion: "1.0.0",
    privacyAcknowledged: true,
    privacyAcknowledgedAt: serverTimestamp(),
    context: "initial_consent",
    recordedAt: serverTimestamp(),
  });
  consentBatch.set(aliceDb.collection("users").doc(ALICE_UID).collection("consentStatus").doc("current"), {
    userId: ALICE_UID,
    latestRecordId: "rec_1",
    consentScreenVersion: "consent_v1",
    termsVersion: "1.0.0",
    termsAccepted: true,
    termsAcceptedAt: serverTimestamp(),
    guidelinesVersion: "1.0.0",
    guidelinesAccepted: true,
    guidelinesAcceptedAt: serverTimestamp(),
    privacyVersion: "1.0.0",
    privacyAcknowledged: true,
    privacyAcknowledgedAt: serverTimestamp(),
    context: "initial_consent",
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(consentBatch.commit());

  // Previously blocked writes now succeed
  await assertSucceeds(aliceDb.collection("posts").doc("allowed_p1").set(validPostPayload(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("existing_post").set({
      postId: "existing_post",
      title: "ମହାନଦୀ ସନ୍ଧ୍ୟା",
      authorName: "Bob Poet",
      postType: "POETRY",
      createdAt: nowDate(),
    })
  );
});

test("Consent records prohibit forged timestamps, cross-user writes, edits, and deletions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Client-supplied Date instead of serverTimestamp() fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("consentRecords").doc("rec_bad_ts").set({
      recordId: "rec_bad_ts",
      userId: ALICE_UID,
      consentScreenVersion: "consent_v1",
      termsVersion: "1.0.0",
      termsAccepted: true,
      termsAcceptedAt: nowDate(),
      guidelinesVersion: "1.0.0",
      guidelinesAccepted: true,
      guidelinesAcceptedAt: nowDate(),
      privacyVersion: "1.0.0",
      privacyAcknowledged: true,
      privacyAcknowledgedAt: nowDate(),
      context: "initial_consent",
      recordedAt: nowDate(),
    })
  );

  // Standalone consentStatus without matching consentRecord in same batch fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("consentStatus").doc("current").set({
      userId: ALICE_UID,
      latestRecordId: "nonexistent_rec",
      consentScreenVersion: "consent_v1",
      termsVersion: "1.0.0",
      termsAccepted: true,
      termsAcceptedAt: serverTimestamp(),
      guidelinesVersion: "1.0.0",
      guidelinesAccepted: true,
      guidelinesAcceptedAt: serverTimestamp(),
      privacyVersion: "1.0.0",
      privacyAcknowledged: true,
      privacyAcknowledgedAt: serverTimestamp(),
      context: "initial_consent",
      updatedAt: serverTimestamp(),
    })
  );

  // Valid atomic consent commit
  const validBatch = aliceDb.batch();
  validBatch.set(aliceDb.collection("users").doc(ALICE_UID).collection("consentRecords").doc("rec_valid"), {
    recordId: "rec_valid",
    userId: ALICE_UID,
    consentScreenVersion: "consent_v1",
    termsVersion: "1.0.0",
    termsAccepted: true,
    termsAcceptedAt: serverTimestamp(),
    guidelinesVersion: "1.0.0",
    guidelinesAccepted: true,
    guidelinesAcceptedAt: serverTimestamp(),
    privacyVersion: "1.0.0",
    privacyAcknowledged: true,
    privacyAcknowledgedAt: serverTimestamp(),
    context: "initial_consent",
    recordedAt: serverTimestamp(),
  });
  validBatch.set(aliceDb.collection("users").doc(ALICE_UID).collection("consentStatus").doc("current"), {
    userId: ALICE_UID,
    latestRecordId: "rec_valid",
    consentScreenVersion: "consent_v1",
    termsVersion: "1.0.0",
    termsAccepted: true,
    termsAcceptedAt: serverTimestamp(),
    guidelinesVersion: "1.0.0",
    guidelinesAccepted: true,
    guidelinesAcceptedAt: serverTimestamp(),
    privacyVersion: "1.0.0",
    privacyAcknowledged: true,
    privacyAcknowledgedAt: serverTimestamp(),
    context: "initial_consent",
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(validBatch.commit());

  // Cross-user read/write blocked; owner and Admin read allowed; update/delete strictly forbidden
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("consentRecords").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("consentRecords").get());
  await assertSucceeds(adminDb.collection("users").doc(ALICE_UID).collection("consentRecords").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("consentRecords").doc("rec_valid").update({
      termsVersion: "9.9.9",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("consentRecords").doc("rec_valid").delete()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("consentStatus").doc("current").delete()
  );
});

test("Admin legal document updates enforce immutable revisions and selective re-acceptance rules", async () => {
  await seedAcceptedConsent(ALICE_UID);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const longTermsText = "JAGRUTI PATRIKA TERMS & CONDITIONS v1.1.0 — Expanded section on copyright moderation and community review.";

  // Non-admin cannot publish legal documents or revisions
  const badAdminBatch = aliceDb.batch();
  badAdminBatch.set(aliceDb.collection("legalDocuments").doc("terms").collection("revisions").doc("rev_alice"), {
    revisionId: "rev_alice",
    docType: "terms",
    title: "Terms & Conditions",
    version: "1.1.0",
    effectiveDate: "2026-12-01",
    lastUpdatedDate: "2026-12-01",
    content: longTermsText,
    summaryOfChanges: "Attempted spoof",
    requiresReacceptance: true,
    publishedBy: ALICE_UID,
    publishedAt: serverTimestamp(),
  });
  badAdminBatch.set(aliceDb.collection("legalDocuments").doc("terms"), {
    docType: "terms",
    title: "Terms & Conditions",
    version: "1.1.0",
    effectiveDate: "2026-12-01",
    lastUpdatedDate: "2026-12-01",
    content: longTermsText,
    summaryOfChanges: "Attempted spoof",
    requiresReacceptance: true,
    latestRevisionId: "rev_alice",
    publishedBy: ALICE_UID,
    publishedAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertFails(badAdminBatch.commit());

  // Admin publishes Privacy v1.0.1 with requiresReacceptance = false (minor edit)
  const minorPrivacyBatch = adminDb.batch();
  minorPrivacyBatch.set(adminDb.collection("legalDocuments").doc("privacy").collection("revisions").doc("rev_priv_101"), {
    revisionId: "rev_priv_101",
    docType: "privacy",
    title: "Privacy Policy",
    version: "1.0.1",
    effectiveDate: "2026-11-25",
    lastUpdatedDate: "2026-11-25",
    content: longTermsText,
    summaryOfChanges: "Formatting and contact clarification only.",
    requiresReacceptance: false,
    publishedBy: "admin_uid",
    publishedAt: serverTimestamp(),
  });
  minorPrivacyBatch.set(adminDb.collection("legalDocuments").doc("privacy"), {
    docType: "privacy",
    title: "Privacy Policy",
    version: "1.0.1",
    effectiveDate: "2026-11-25",
    lastUpdatedDate: "2026-11-25",
    content: longTermsText,
    summaryOfChanges: "Formatting and contact clarification only.",
    requiresReacceptance: false,
    latestRevisionId: "rev_priv_101",
    publishedBy: "admin_uid",
    publishedAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(minorPrivacyBatch.commit());

  // Alice still retains access because Privacy v1.0.1 does not require reacceptance
  await assertSucceeds(aliceDb.collection("posts").doc("post_after_minor_priv").set(validPostPayload(ALICE_UID)));

  // Admin publishes Terms v1.1.0 with requiresReacceptance = true (material update)
  const majorTermsBatch = adminDb.batch();
  majorTermsBatch.set(adminDb.collection("legalDocuments").doc("terms").collection("revisions").doc("rev_terms_110"), {
    revisionId: "rev_terms_110",
    docType: "terms",
    title: "Terms & Conditions",
    version: "1.1.0",
    effectiveDate: "2026-12-01",
    lastUpdatedDate: "2026-12-01",
    content: longTermsText,
    summaryOfChanges: "Updated dispute and moderation terms.",
    requiresReacceptance: true,
    publishedBy: "admin_uid",
    publishedAt: serverTimestamp(),
  });
  majorTermsBatch.set(adminDb.collection("legalDocuments").doc("terms"), {
    docType: "terms",
    title: "Terms & Conditions",
    version: "1.1.0",
    effectiveDate: "2026-12-01",
    lastUpdatedDate: "2026-12-01",
    content: longTermsText,
    summaryOfChanges: "Updated dispute and moderation terms.",
    requiresReacceptance: true,
    latestRevisionId: "rev_terms_110",
    publishedBy: "admin_uid",
    publishedAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(majorTermsBatch.commit());

  // Revision archive cannot be edited or deleted even by Admin
  await assertFails(
    adminDb.collection("legalDocuments").doc("terms").collection("revisions").doc("rev_terms_110").update({
      version: "1.1.1",
    })
  );
  await assertFails(
    adminDb.collection("legalDocuments").doc("terms").collection("revisions").doc("rev_terms_110").delete()
  );

  // Alice is now blocked from creating new posts until accepting Terms v1.1.0
  await assertFails(aliceDb.collection("posts").doc("post_while_outdated").set(validPostPayload(ALICE_UID)));

  // Read Alice's existing status timestamps so unchanged docs preserve original timestamps
  const aliceStatusSnap = await aliceDb.collection("users").doc(ALICE_UID).collection("consentStatus").doc("current").get();
  const prevStatus = aliceStatusSnap.data();

  const reconsentBatch = aliceDb.batch();
  reconsentBatch.set(aliceDb.collection("users").doc(ALICE_UID).collection("consentRecords").doc("rec_2"), {
    recordId: "rec_2",
    userId: ALICE_UID,
    consentScreenVersion: "consent_v1",
    termsVersion: "1.1.0",
    termsAccepted: true,
    termsAcceptedAt: serverTimestamp(),
    guidelinesVersion: prevStatus.guidelinesVersion,
    guidelinesAccepted: true,
    guidelinesAcceptedAt: prevStatus.guidelinesAcceptedAt,
    privacyVersion: prevStatus.privacyVersion,
    privacyAcknowledged: true,
    privacyAcknowledgedAt: prevStatus.privacyAcknowledgedAt,
    context: "reconsent_update",
    recordedAt: serverTimestamp(),
  });
  reconsentBatch.set(aliceDb.collection("users").doc(ALICE_UID).collection("consentStatus").doc("current"), {
    userId: ALICE_UID,
    latestRecordId: "rec_2",
    consentScreenVersion: "consent_v1",
    termsVersion: "1.1.0",
    termsAccepted: true,
    termsAcceptedAt: serverTimestamp(),
    guidelinesVersion: prevStatus.guidelinesVersion,
    guidelinesAccepted: true,
    guidelinesAcceptedAt: prevStatus.guidelinesAcceptedAt,
    privacyVersion: prevStatus.privacyVersion,
    privacyAcknowledged: true,
    privacyAcknowledgedAt: prevStatus.privacyAcknowledgedAt,
    context: "reconsent_update",
    updatedAt: serverTimestamp(),
  });
  await assertSucceeds(reconsentBatch.commit());

  // Alice can publish again after re-accepting Terms v1.1.0
  await assertSucceeds(aliceDb.collection("posts").doc("post_after_reconsent").set(validPostPayload(ALICE_UID)));
});

function buildReportDedupeKey(reporterId, contentType, contentId) {
  const raw = `${reporterId.trim()}|${contentType.trim().toUpperCase()}|${contentId.trim()}`;
  const hex = crypto.createHash("sha256").update(raw, "utf8").digest("hex").slice(0, 32);
  return `rep_${hex}`;
}

test("Safety reports support all content types, enforce deduplication & confidentiality, and prevent tampering", async () => {
  await seedAcceptedConsent(ALICE_UID);
  await seedAcceptedConsent(BOB_UID);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("authors").doc(ALICE_UID).set(validAuthorPayload(ALICE_UID));
    await ctx.firestore().collection("authors").doc(BOB_UID).set(
      validAuthorPayload(BOB_UID, { displayName: "Bob Poet", handle: "bob_poet" })
    );
    await ctx.firestore().collection("posts").doc("bob_poem_1").set(validPostPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext("primary_admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const cases = [
    { id: "rep_user", type: "USER_PROFILE", contentId: BOB_UID },
    { id: "rep_uname", type: "USERNAME_PROFILE", contentId: BOB_UID },
    { id: "rep_poem", type: "POETRY", contentId: "bob_poem_1" },
    { id: "rep_comment", type: "COMMENT", contentId: "cmt_1" },
    { id: "rep_dm", type: "DIRECT_MESSAGE", contentId: "msg_1" },
  ];

  for (const c of cases) {
    const dedupeKey = buildReportDedupeKey(ALICE_UID, c.type, c.contentId);
    const batch = aliceDb.batch();
    batch.set(aliceDb.collection("safetyReportDedupe").doc(dedupeKey), {
      dedupeKey,
      reportId: c.id,
      reporterId: ALICE_UID,
      contentType: c.type,
      contentId: c.contentId,
      createdAt: serverTimestamp(),
    });
    batch.set(aliceDb.collection("safetyReports").doc(c.id), {
      reportId: c.id,
      reporterId: ALICE_UID,
      reportedUserId: BOB_UID,
      reportedUserName: "Bob Poet",
      reportedUserHandle: "bob_poet",
      contentId: c.contentId,
      contentType: c.type,
      postId: c.type === "POETRY" || c.type === "COMMENT" ? "bob_poem_1" : "",
      conversationId: c.type === "DIRECT_MESSAGE" ? convIdFor(ALICE_UID, BOB_UID) : "",
      contentPreview: "Reported snippet preview",
      reason: "Harassment or bullying",
      description: "Details for editorial safety team.",
      priority: "normal",
      status: "pending",
      dedupeKey,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    await assertSucceeds(batch.commit());
  }

  // Duplicate report on same target by Alice MUST fail
  const dupKey = buildReportDedupeKey(ALICE_UID, "POETRY", "bob_poem_1");
  const dupBatch = aliceDb.batch();
  dupBatch.set(aliceDb.collection("safetyReportDedupe").doc(dupKey), {
    dedupeKey: dupKey,
    reportId: "rep_poem_dup",
    reporterId: ALICE_UID,
    contentType: "POETRY",
    contentId: "bob_poem_1",
    createdAt: serverTimestamp(),
  });
  dupBatch.set(aliceDb.collection("safetyReports").doc("rep_poem_dup"), {
    reportId: "rep_poem_dup",
    reporterId: ALICE_UID,
    reportedUserId: BOB_UID,
    reportedUserName: "Bob Poet",
    contentId: "bob_poem_1",
    contentType: "POETRY",
    reason: "Spam or unwanted promotion",
    description: "Duplicate attempt",
    priority: "normal",
    status: "pending",
    dedupeKey: dupKey,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertFails(dupBatch.commit());

  // Self-report MUST fail
  const selfKey = buildReportDedupeKey(ALICE_UID, "USER_PROFILE", ALICE_UID);
  const selfBatch = aliceDb.batch();
  selfBatch.set(aliceDb.collection("safetyReportDedupe").doc(selfKey), {
    dedupeKey: selfKey,
    reportId: "rep_self",
    reporterId: ALICE_UID,
    contentType: "USER_PROFILE",
    contentId: ALICE_UID,
    createdAt: serverTimestamp(),
  });
  selfBatch.set(aliceDb.collection("safetyReports").doc("rep_self"), {
    reportId: "rep_self",
    reporterId: ALICE_UID,
    reportedUserId: ALICE_UID,
    reportedUserName: "Sarala Devi",
    contentId: ALICE_UID,
    contentType: "USER_PROFILE",
    reason: "Other",
    description: "Self",
    priority: "normal",
    status: "pending",
    dedupeKey: selfKey,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  await assertFails(selfBatch.commit());

  // Reported user (Bob) cannot read Alice's report or safetyReportDedupe; reporter cannot edit/delete submitted report
  await assertFails(bobDb.collection("safetyReports").doc("rep_poem").get());
  await assertFails(bobDb.collection("safetyReportDedupe").doc(dupKey).get());
  await assertFails(aliceDb.collection("safetyReports").doc("rep_poem").update({ status: "resolved" }));
  await assertFails(aliceDb.collection("safetyReports").doc("rep_poem").delete());

  // Admin can inspect and resolve report & log immutably
  await assertSucceeds(adminDb.collection("safetyReports").doc("rep_poem").get());
  const reviewBatch = adminDb.batch();
  reviewBatch.update(adminDb.collection("safetyReports").doc("rep_poem"), {
    status: "under_review",
    priority: "high",
    resolutionReason: "Assigned for editorial review",
    moderatedBy: "primary_admin_uid",
    moderatedAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  reviewBatch.set(adminDb.collection("moderationAuditLogs").doc("aud_1"), {
    logId: "aud_1",
    adminUid: "primary_admin_uid",
    actionType: "report_under_review",
    targetType: "safety_report",
    targetId: "rep_poem",
    affectedUserId: BOB_UID,
    reason: "Assigned for editorial review",
    previousValue: "pending/normal",
    newValue: "under_review/high",
    createdAt: serverTimestamp(),
  });
  await assertSucceeds(reviewBatch.commit());

  // Audit logs are strictly immutable and admin-only
  await assertFails(bobDb.collection("moderationAuditLogs").doc("aud_1").get());
  await assertFails(adminDb.collection("moderationAuditLogs").doc("aud_1").update({ reason: "tamper" }));
  await assertFails(adminDb.collection("moderationAuditLogs").doc("aud_1").delete());
});

test("Blocking stops DMs, follows, and comments while preserving prior message history", async () => {
  await seedAcceptedConsent(ALICE_UID);
  await seedAcceptedConsent(BOB_UID);
  const cid = convIdFor(ALICE_UID, BOB_UID);
  const pair = sortedPair(ALICE_UID, BOB_UID);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("authors").doc(ALICE_UID).set(validAuthorPayload(ALICE_UID));
    await db.collection("authors").doc(BOB_UID).set(
      validAuthorPayload(BOB_UID, { displayName: "Bob Poet", handle: "bob_poet" })
    );
    await db.collection("posts").doc("alice_poem_1").set(validPostPayload(ALICE_UID));
    await db.collection("conversations").doc(cid).set({
      participantIds: pair,
      participantNames: { [ALICE_UID]: "Sarala Devi", [BOB_UID]: "Bob Poet" },
      participantHandles: { [ALICE_UID]: "sarala_writes", [BOB_UID]: "bob_poet" },
      participantPhotos: { [ALICE_UID]: "", [BOB_UID]: "" },
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      lastReadAt: { [ALICE_UID]: nowDate(), [BOB_UID]: nowDate() },
      lastMessageText: "Namaskar",
      lastMessageSenderId: BOB_UID,
      lastMessageAt: nowDate(),
      createdAt: nowDate(),
      updatedAt: nowDate(),
    });
    await db.collection("conversations").doc(cid).collection("messages").doc("msg_hist_1").set({
      conversationId: cid,
      memberUids: pair,
      senderId: BOB_UID,
      senderName: "Bob Poet",
      senderPhotoUrl: "",
      recipientId: ALICE_UID,
      text: "Historical message before block",
      isRead: true,
      createdAt: nowDate(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Alice blocks Bob silently
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(BOB_UID).set({
      blockedAuthorId: BOB_UID,
      blockedName: "Bob Poet",
      createdAt: serverTimestamp(),
    })
  );

  // Blocked pair CANNOT follow each other, comment on each other's works, or send new DMs
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("following").doc(ALICE_UID).set({
      targetAuthorId: ALICE_UID,
      targetName: "Sarala Devi",
      targetRole: "Poet",
      createdAt: serverTimestamp(),
    })
  );
  await assertFails(
    bobDb.collection("posts").doc("alice_poem_1").collection("comments").doc("c_blocked").set({
      postId: "alice_poem_1",
      authorId: BOB_UID,
      authorName: "Bob Poet",
      authorRole: "Poet",
      body: "Blocked comment attempt",
      createdAt: serverTimestamp(),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(cid).collection("messages").doc("msg_blocked").set({
      conversationId: cid,
      memberUids: pair,
      senderId: BOB_UID,
      senderName: "Bob Poet",
      senderPhotoUrl: "",
      recipientId: ALICE_UID,
      text: "Blocked DM attempt",
      isRead: false,
      createdAt: serverTimestamp(),
    })
  );

  // Historical DM thread remains readable
  await assertSucceeds(
    aliceDb.collection("conversations").doc(cid).collection("messages").doc("msg_hist_1").get()
  );

  // Unblocking restores Bob's ability to follow/comment cleanly
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(BOB_UID).delete());
  await assertSucceeds(
    bobDb.collection("posts").doc("alice_poem_1").collection("comments").doc("c_after_unblock").set({
      postId: "alice_poem_1",
      authorId: BOB_UID,
      authorName: "Bob Poet",
      authorRole: "Poet",
      body: "Respectful comment after unblock",
      createdAt: serverTimestamp(),
    })
  );
});

test("Content moderation statuses, copyright complaints, account sanctions, appeals, and PII-free notices are strictly enforced", async () => {
  await seedAcceptedConsent(ALICE_UID);
  await seedAcceptedConsent(BOB_UID);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("authors").doc(ALICE_UID).set(validAuthorPayload(ALICE_UID));
    await db.collection("authors").doc(BOB_UID).set(
      validAuthorPayload(BOB_UID, { displayName: "Bob Poet", handle: "bob_poet" })
    );
    await db.collection("posts").doc("p_mod").set(validPostPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext("primary_admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Ordinary author CANNOT change post moderation status to under_review/removed/rejected
  await assertFails(
    bobDb.collection("posts").doc("p_mod").update({
      status: "removed",
      moderatedBy: BOB_UID,
      updatedAt: serverTimestamp(),
    })
  );

  // Admin moves post under_review, and author can no longer edit or spoof-restore it
  await assertSucceeds(
    adminDb.collection("posts").doc("p_mod").update({
      status: "under_review",
      moderatedBy: "primary_admin_uid",
      moderatedAt: serverTimestamp(),
      moderationReason: "Copyright complaint verification",
      lastReportId: "cc_1",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    bobDb.collection("posts").doc("p_mod").update({
      title: "Sneaky title change",
      body: "Edited while under review",
      category: "Culture & Heritage",
      language: "Odia",
      tags: ["poetry"],
      readingMinutes: 1,
      status: "published",
      updatedAt: serverTimestamp(),
    })
  );

  // Copyright complaint requires goodFaithDeclared == true and hides complainant email from Bob
  await assertFails(
    aliceDb.collection("copyrightComplaints").doc("cc_bad").set({
      complaintId: "cc_bad",
      reporterId: ALICE_UID,
      reportedUserId: BOB_UID,
      reportedAuthorName: "Bob Poet",
      complainantName: "Sarala Devi",
      contactEmail: "sarala@example.com",
      originalWorkDescription: "Published in Odia literary journal in 2022.",
      infringingTargetId: "p_mod",
      infringingTargetUrlOrTitle: "Copied Poem Title",
      infringementExplanation: "Entire four stanzas match verbatim.",
      goodFaithDeclared: false,
      status: "pending",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("copyrightComplaints").doc("cc_1").set({
      complaintId: "cc_1",
      reporterId: ALICE_UID,
      reportedUserId: BOB_UID,
      reportedAuthorName: "Bob Poet",
      complainantName: "Sarala Devi",
      contactEmail: "sarala@example.com",
      originalWorkDescription: "Published in Odia literary journal in 2022.",
      infringingTargetId: "p_mod",
      infringingTargetUrlOrTitle: "Copied Poem Title",
      infringementExplanation: "Entire four stanzas match verbatim.",
      goodFaithDeclared: true,
      status: "pending",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(bobDb.collection("copyrightComplaints").doc("cc_1").get());
  await assertSucceeds(
    adminDb.collection("copyrightComplaints").doc("cc_1").update({
      status: "upheld_removed",
      adminNotes: "Confirmed original publication predates upload.",
      reviewedBy: "primary_admin_uid",
      reviewedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Non-admin CANNOT tamper with safetyState or moderationActions; safetyNotifications MUST NEVER include reporterId/blockerId
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("safetyState").doc("current").set({
      userId: BOB_UID,
      accountStatus: "active",
      isTerminated: false,
      warningCount: 0,
      updatedBy: BOB_UID,
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(
    adminDb.collection("users").doc(BOB_UID).collection("safetyNotifications").doc("sn_pii_leak").set({
      notificationId: "sn_pii_leak",
      userId: BOB_UID,
      category: "copyright_takedown",
      title: "Work Removed",
      message: "Removed after copyright review.",
      reporterId: ALICE_UID,
      isRead: false,
      createdAt: serverTimestamp(),
    })
  );

  // Admin issues temporary suspension on Bob -> Bob is blocked from creating new posts/DMs, yet CAN submit an Appeal
  const futureDate = new Date(Date.now() + 7 * 86_400_000);
  const suspendBatch = adminDb.batch();
  suspendBatch.set(adminDb.collection("users").doc(BOB_UID).collection("safetyState").doc("current"), {
    userId: BOB_UID,
    accountStatus: "suspended",
    publishingRestrictedUntil: futureDate,
    messagingRestrictedUntil: futureDate,
    suspendedUntil: futureDate,
    isTerminated: false,
    warningCount: 1,
    activeReason: "Confirmed copyright infringement",
    lastActionId: "act_1",
    updatedBy: "primary_admin_uid",
    updatedAt: serverTimestamp(),
  });
  suspendBatch.set(adminDb.collection("moderationActions").doc("act_1"), {
    actionId: "act_1",
    userId: BOB_UID,
    actionType: "temporary_suspension",
    reason: "Confirmed copyright infringement",
    relatedComplaintId: "cc_1",
    adminUid: "primary_admin_uid",
    startedAt: serverTimestamp(),
    expiresAt: futureDate,
    appealStatus: "none",
    isActive: true,
    createdAt: serverTimestamp(),
  });
  suspendBatch.set(adminDb.collection("users").doc(BOB_UID).collection("safetyNotifications").doc("sn_1"), {
    notificationId: "sn_1",
    userId: BOB_UID,
    category: "suspension",
    title: "Account Temporarily Suspended",
    message: "Your account is temporarily suspended for 7 days. You may submit an appeal.",
    actionId: "act_1",
    isRead: false,
    createdAt: serverTimestamp(),
  });
  await assertSucceeds(suspendBatch.commit());

  await assertFails(bobDb.collection("posts").doc("bob_while_suspended").set(validPostPayload(BOB_UID)));

  // Even while suspended, Bob CAN submit an appeal
  const appealBatch = bobDb.batch();
  appealBatch.set(bobDb.collection("moderationAppeals").doc("app_1"), {
    appealId: "app_1",
    userId: BOB_UID,
    appellantName: "Bob Poet",
    appealType: "copyright_counter_notice",
    actionId: "act_1",
    postId: "p_mod",
    complaintId: "cc_1",
    explanation: "I am the co-author and hold written publication permission from 2022.",
    goodFaithStatement: true,
    evidenceReference: "https://jagrutipatrika.in/proof",
    status: "pending",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  appealBatch.update(bobDb.collection("moderationActions").doc("act_1"), {
    appealStatus: "pending",
  });
  await assertSucceeds(appealBatch.commit());

  // Bob can mark his own safetyNotification read, and Admin can approve appeal
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("safetyNotifications").doc("sn_1").update({
      isRead: true,
      readAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    adminDb.collection("moderationAppeals").doc("app_1").update({
      status: "approved",
      decisionReason: "Verified co-author attribution document.",
      decidedBy: "primary_admin_uid",
      decidedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
});

test("Text-only post policy blocks image attachments and PHOTO posts for users and admins while preserving legacy posts and profile photos", async () => {
  await seedAcceptedConsent(ALICE_UID);
  const adminUid = "primary_admin_uid";
  await seedAcceptedConsent(adminUid);

  // Seed legacy PHOTO post with imageBase64 prior to policy update
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("authors").doc(ALICE_UID).set(validAuthorPayload(ALICE_UID));
    await db.collection("posts").doc("legacy_photo_post").set({
      ...validPostPayload(ALICE_UID, {
        postType: "PHOTO",
        category: "Photo Essay",
        title: "Legacy Konark Dawn",
        body: "Archived photo chronicle from 2025.",
        imageBase64: "legacyBase64Payload==",
      }),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // 1. New posts with imageBase64 or postType PHOTO are rejected for both ordinary users and admins
  await assertFails(
    aliceDb.collection("posts").doc("img_post").set(
      validPostPayload(ALICE_UID, { imageBase64: "abc123" })
    )
  );
  await assertFails(
    aliceDb.collection("posts").doc("photo_type_post").set(
      validPostPayload(ALICE_UID, { postType: "PHOTO" })
    )
  );
  await assertFails(
    adminDb.collection("posts").doc("admin_img_post").set(
      validPostPayload(adminUid, { imageBase64: "abc123" })
    )
  );
  await assertFails(
    adminDb.collection("posts").doc("admin_photo_post").set(
      validPostPayload(adminUid, { postType: "PHOTO" })
    )
  );

  // 2. Whitespace-only body or untitled Poetry/Story/Article is rejected
  await assertFails(
    aliceDb.collection("posts").doc("blank_body").set(
      validPostPayload(ALICE_UID, { body: "   \n  " })
    )
  );
  await assertFails(
    aliceDb.collection("posts").doc("untitled_poem").set(
      validPostPayload(ALICE_UID, { postType: "POETRY", title: "   " })
    )
  );

  // 3. Text-only Poetry, Story, Article, and Text posts succeed
  await assertSucceeds(
    aliceDb.collection("posts").doc("poem_1").set(
      validPostPayload(ALICE_UID, { postType: "POETRY" })
    )
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("story_1").set(
      validPostPayload(ALICE_UID, { postType: "STORY", category: "Short Story", title: "Chilika Tale" })
    )
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("article_1").set(
      validPostPayload(ALICE_UID, { postType: "ARTICLE", category: "Essay & Thought", title: "Odia Prose" })
    )
  );

  // 4. Legacy PHOTO post remains readable, and text-only edits preserve existing imageBase64 while blocking imageBase64 injection
  const legacySnap = await assertSucceeds(bobDb.collection("posts").doc("legacy_photo_post").get());
  assert.equal(legacySnap.data().imageBase64, "legacyBase64Payload==");
  await assertSucceeds(
    aliceDb.collection("posts").doc("legacy_photo_post").update({
      title: "Legacy Konark Dawn (Updated)",
      body: "Updated archival caption.",
      category: "Culture & Heritage",
      language: "Odia",
      tags: ["legacy"],
      readingMinutes: 1,
      status: "published",
      updatedAt: nowDate(),
    })
  );
  await assertFails(
    aliceDb.collection("posts").doc("legacy_photo_post").update({
      title: "Inject Image",
      body: "Trying to replace image",
      category: "Culture & Heritage",
      language: "Odia",
      tags: ["legacy"],
      readingMinutes: 1,
      status: "published",
      imageBase64: "newInjectedImage==",
      updatedAt: nowDate(),
    })
  );

  // 5. Profile photographs on /authors/{uid} continue working independently
  await assertSucceeds(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      photoUrl: "https://firebasestorage.googleapis.com/v0/b/test/o/avatar.jpg?alt=media",
      updatedAt: nowDate(),
    })
  );
});

test("Profile picture & default avatar fields enforce ownership, storage path format, valid enum values, and field preservation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // 1. Create author with bundled Male default avatar and no custom/Google photo
  await assertSucceeds(
    aliceDb.collection("authors").doc(ALICE_UID).set(
      validAuthorPayload(ALICE_UID, {
        uid: ALICE_UID,
        photoUrl: "",
        profilePictureUrl: "",
        profilePictureStoragePath: "",
        googlePhotoUrl: "",
        defaultAvatarType: "male",
      })
    )
  );

  // 2. Owner can switch defaultAvatarType to female, then set custom Storage URL + valid UID-scoped storage path
  await assertSucceeds(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      uid: ALICE_UID,
      defaultAvatarType: "female",
      updatedAt: nowDate(),
    })
  );
  const aliceStoragePath = `profile_pictures/${ALICE_UID}/avatar_1700000001.jpg`;
  const aliceStorageUrl = `https://firebasestorage.googleapis.com/v0/b/test/o/profile_pictures%2F${ALICE_UID}%2Favatar_1700000001.jpg?alt=media`;
  await assertSucceeds(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      uid: ALICE_UID,
      profilePictureUrl: aliceStorageUrl,
      profilePictureStoragePath: aliceStoragePath,
      photoUrl: aliceStorageUrl,
      updatedAt: nowDate(),
    })
  );

  // Verify bio & counts remained intact
  const aliceDoc = await aliceDb.collection("authors").doc(ALICE_UID).get();
  assert.equal(aliceDoc.data().bio, "Writing Odia verses by the Mahanadi.");
  assert.equal(aliceDoc.data().defaultAvatarType, "female");
  assert.equal(aliceDoc.data().profilePictureStoragePath, aliceStoragePath);

  // 3. Cross-user attempt by Bob to modify Alice's avatar or defaultAvatarType is rejected
  await assertFails(
    bobDb.collection("authors").doc(ALICE_UID).update({
      profilePictureUrl: "https://evil.example/hijack.jpg",
      updatedAt: nowDate(),
    })
  );
  await assertFails(
    bobDb.collection("authors").doc(ALICE_UID).update({
      defaultAvatarType: "male",
      updatedAt: nowDate(),
    })
  );

  // 4. Invalid defaultAvatarType, mismatched Storage path UID, non-HTTP URL, and admin field injection fail
  await assertFails(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      defaultAvatarType: "robot_avatar",
      updatedAt: nowDate(),
    })
  );
  await assertFails(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      profilePictureStoragePath: `profile_pictures/${BOB_UID}/hijack.jpg`,
      updatedAt: nowDate(),
    })
  );
  await assertFails(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      profilePictureUrl: "content://media/picker/0/123",
      updatedAt: nowDate(),
    })
  );
  await assertFails(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      defaultAvatarType: "male",
      isVerified: true,
      updatedAt: nowDate(),
    })
  );
  await assertFails(
    aliceDb.collection("authors").doc(ALICE_UID).update({
      defaultAvatarType: "male",
      accountStatus: "suspended",
      updatedAt: nowDate(),
    })
  );
});

