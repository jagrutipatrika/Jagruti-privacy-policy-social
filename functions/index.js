"use strict";

const admin = require("firebase-admin");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const logger = require("firebase-functions/logger");
const {
  PRIMARY_ADMIN_EMAIL,
  FCM_BATCH_LIMIT,
  chunkArray,
  buildMulticastMessage,
  summarizeDeliveryResults,
} = require("./notificationCore");

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-jagrutip-9e59ce19-50b3-4394-b909-228f510228b4";
const db = getFirestore(DATABASE_ID);

async function verifyAuthorizedAdmin(uid) {
  if (!uid) return false;
  try {
    const adminDoc = await db.collection("admins").doc(uid).get();
    if (adminDoc.exists) return true;
  } catch (err) {
    logger.warn("Admin doc check error", err);
  }
  try {
    const userRecord = await admin.auth().getUser(uid);
    return (
      userRecord.emailVerified === true &&
      String(userRecord.email || "").toLowerCase() === PRIMARY_ADMIN_EMAIL
    );
  } catch (err) {
    logger.warn("Auth lookup error verifying primary admin", err);
    return false;
  }
}

exports.broadcastAdminNotification = onDocumentCreated(
  {
    document: "adminNotifications/{notificationId}",
    database: DATABASE_ID,
    region: "us-central1",
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;

    const notificationId = event.params.notificationId;
    const notif = snap.data() || {};
    const postId = notif.postId || notificationId;
    const authorId = notif.authorId;

    // 1. Server-side verification of Admin role and published status
    const isAuthorized = await verifyAuthorizedAdmin(authorId);
    if (!isAuthorized) {
      logger.error("Unauthorized adminNotification document detected", { notificationId, authorId });
      await snap.ref.delete();
      return;
    }

    const postSnap = await db.collection("posts").doc(postId).get();
    if (!postSnap.exists || postSnap.data()?.status !== "published") {
      logger.warn("Skipping notification because linked post is missing or not published", {
        notificationId,
        postId,
        status: postSnap.data()?.status,
      });
      await snap.ref.update({
        deliveryStatus: "failed",
        lastError: "Post must remain published to broadcast.",
        updatedAt: FieldValue.serverTimestamp(),
      });
      return;
    }

    await snap.ref.update({
      deliveryStatus: "sending",
      updatedAt: FieldValue.serverTimestamp(),
    });

    try {
      // 2. Gather all registered active authors & multi-device FCM tokens
      const authorsSnap = await db.collection("authors").get();
      const authorIds = authorsSnap.docs.map((d) => d.id).filter(Boolean);

      const tokenEntries = [];
      const seenTokens = new Set();

      // Fetch preferences and devices in controlled chunks
      for (const uidBatch of chunkArray(authorIds, 25)) {
        await Promise.all(
          uidBatch.map(async (uid) => {
            const prefSnap = await db
              .collection("users")
              .doc(uid)
              .collection("preferences")
              .doc("notifications")
              .get();

            if (prefSnap.exists) {
              const pref = prefSnap.data() || {};
              if (pref.pushEnabled === false || pref.announcementsEnabled === false) {
                return;
              }
            }

            const devicesSnap = await db
              .collection("users")
              .doc(uid)
              .collection("devices")
              .get();

            devicesSnap.forEach((deviceDoc) => {
              const dev = deviceDoc.data() || {};
              if (dev.pushEnabled !== false && typeof dev.fcmToken === "string" && dev.fcmToken.length >= 10) {
                if (!seenTokens.has(dev.fcmToken)) {
                  seenTokens.add(dev.fcmToken);
                  tokenEntries.push({
                    token: dev.fcmToken,
                    docPath: deviceDoc.ref.path,
                  });
                }
              }
            });
          })
        );
      }

      if (tokenEntries.length === 0) {
        await snap.ref.update({
          deliveryStatus: "no_devices",
          targetedAuthorsCount: authorIds.length,
          targetedTokensCount: 0,
          deliveredCount: 0,
          failedCount: 0,
          updatedAt: FieldValue.serverTimestamp(),
        });
        return;
      }

      const publishedAtMillis = notif.publishedAt?.toMillis
        ? notif.publishedAt.toMillis()
        : Date.now();

      // 3. Send batched FCM multicast messages (500 tokens per batch)
      const messaging = admin.messaging();
      const batches = chunkArray(tokenEntries, FCM_BATCH_LIMIT);
      const responses = [];

      for (const batch of batches) {
        const multicast = buildMulticastMessage(
          batch.map((b) => b.token),
          notificationId,
          {
            ...notif,
            postId,
            publishedAtMillis,
          }
        );
        const batchResponse = await messaging.sendEachForMulticast(multicast);
        responses.push(batchResponse);
      }

      const summary = summarizeDeliveryResults(responses, tokenEntries);

      // 4. Clean up expired / unregistered tokens from Firestore
      if (summary.staleDevicePaths.length > 0) {
        for (const staleBatch of chunkArray(summary.staleDevicePaths, 400)) {
          const writeBatch = db.batch();
          staleBatch.forEach((path) => writeBatch.delete(db.doc(path)));
          await writeBatch.commit();
        }
      }

      await snap.ref.update({
        deliveryStatus: summary.deliveryStatus,
        targetedAuthorsCount: authorIds.length,
        targetedTokensCount: tokenEntries.length,
        deliveredCount: summary.deliveredCount,
        failedCount: summary.failedCount,
        lastError: summary.failedCount > 0 ? "Some device tokens failed or expired." : null,
        updatedAt: FieldValue.serverTimestamp(),
      });
    } catch (err) {
      logger.error("Failed broadcasting admin notification", { notificationId, error: err });
      await snap.ref.update({
        deliveryStatus: "failed",
        lastError: String(err && err.message ? err.message : err).slice(0, 280),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }
  }
);
