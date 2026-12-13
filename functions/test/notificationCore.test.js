"use strict";

const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  DEFAULT_HEADER_TITLE,
  NOTIFICATION_CHANNEL_ID,
  chunkArray,
  formatPreviewBody,
  buildMulticastMessage,
  summarizeDeliveryResults,
} = require("../notificationCore");

test("chunkArray splits large token arrays into 500-sized FCM batches", () => {
  const tokens = Array.from({ length: 1205 }, (_, idx) => `tok_${idx}`);
  const chunks = chunkArray(tokens, 500);
  assert.equal(chunks.length, 3);
  assert.equal(chunks[0].length, 500);
  assert.equal(chunks[1].length, 500);
  assert.equal(chunks[2].length, 205);
});

test("buildMulticastMessage includes Odia header, post metadata, channel, and deep-link data", () => {
  const msg = buildMulticastMessage(["tok_a", "tok_b"], "post_42", {
    postId: "post_42",
    postTitle: "Sharadotsav Open Mic",
    previewText: "Submit your poetry before Friday evening.",
    announcementType: "Open Mic",
    authorName: "Editorial Desk",
    publishedAtMillis: 1700000000000,
  });

  assert.deepEqual(msg.tokens, ["tok_a", "tok_b"]);
  assert.equal(msg.notification.title, DEFAULT_HEADER_TITLE);
  assert.match(msg.notification.body, /Sharadotsav Open Mic/);
  assert.equal(msg.data.postId, "post_42");
  assert.equal(msg.data.notificationId, "post_42");
  assert.equal(msg.data.announcementType, "Open Mic");
  assert.equal(msg.android.notification.channelId, NOTIFICATION_CHANNEL_ID);
  assert.equal(msg.android.notification.icon, "ic_notification_patrika");
});

test("formatPreviewBody truncates overly long preview strings cleanly", () => {
  const longPreview = "Odia poetry ".repeat(30);
  const formatted = formatPreviewBody("Title", longPreview, 100);
  assert.ok(formatted.length <= 100);
  assert.ok(formatted.endsWith("…"));
});

test("summarizeDeliveryResults identifies partial delivery and expired tokens for cleanup", () => {
  const tokenRefs = [
    { token: "t1", docPath: "users/u1/devices/d1" },
    { token: "t2", docPath: "users/u2/devices/d2" },
    { token: "t3", docPath: "users/u3/devices/d3" },
  ];
  const batchResponses = [
    {
      responses: [
        { success: true },
        { success: false, error: { code: "messaging/registration-token-not-registered" } },
        { success: false, error: { code: "messaging/internal-error" } },
      ],
    },
  ];

  const summary = summarizeDeliveryResults(batchResponses, tokenRefs);
  assert.equal(summary.deliveryStatus, "partial");
  assert.equal(summary.deliveredCount, 1);
  assert.equal(summary.failedCount, 2);
  assert.deepEqual(summary.staleDevicePaths, ["users/u2/devices/d2"]);
});
