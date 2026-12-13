"use strict";

const PRIMARY_ADMIN_EMAIL = "jagruti.emagazine@gmail.com";
const NOTIFICATION_CHANNEL_ID = "jagruti_admin_announcements";
const DEFAULT_HEADER_TITLE = "ଜାଗୃତି ପତ୍ରିକା – ନୂତନ ସୂଚନା";
const FCM_BATCH_LIMIT = 500;

const PERMANENT_TOKEN_ERRORS = new Set([
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token",
]);

function chunkArray(items, chunkSize = FCM_BATCH_LIMIT) {
  if (!Array.isArray(items) || chunkSize <= 0) return [];
  const chunks = [];
  for (let i = 0; i < items.length; i += chunkSize) {
    chunks.push(items.slice(i, i + chunkSize));
  }
  return chunks;
}

function formatPreviewBody(postTitle, previewText, maxLen = 180) {
  const safeTitle = String(postTitle || "Official Notice").trim();
  const safePreview = String(previewText || "Tap to read more in Jagruti Patrika.").trim();
  const combined = safeTitle ? `${safeTitle} — ${safePreview}` : safePreview;
  if (combined.length <= maxLen) return combined;
  return `${combined.slice(0, maxLen - 1).trimEnd()}…`;
}

function buildMulticastMessage(tokens, notificationId, payload) {
  const headerTitle = String(payload.headerTitle || DEFAULT_HEADER_TITLE).trim();
  const postTitle = String(payload.postTitle || "New Admin Update").trim();
  const previewText = String(payload.previewText || "").trim();
  const postId = String(payload.postId || notificationId).trim();
  const announcementType = String(payload.announcementType || "Announcement").trim();
  const authorName = String(payload.authorName || "Jagruti Patrika Admin").trim();
  const publishedAtMillis = String(payload.publishedAtMillis || Date.now());

  return {
    tokens,
    notification: {
      title: headerTitle,
      body: formatPreviewBody(postTitle, previewText),
    },
    data: {
      type: "admin_post_notification",
      notificationId: String(notificationId),
      postId,
      headerTitle,
      postTitle,
      previewText: previewText.slice(0, 240),
      announcementType,
      authorName,
      publishedAtMillis,
    },
    android: {
      priority: "high",
      notification: {
        channelId: NOTIFICATION_CHANNEL_ID,
        icon: "ic_notification_patrika",
        color: "#2E7D32",
        clickAction: "OPEN_JAGRUTI_POST",
        tag: `jagruti_admin_${postId}`,
      },
    },
  };
}

function summarizeDeliveryResults(batchResponses, tokenRefs) {
  let deliveredCount = 0;
  let failedCount = 0;
  const staleDevicePaths = [];
  const seenPaths = new Set();

  let offset = 0;
  for (const response of batchResponses) {
    const responses = response.responses || [];
    for (let i = 0; i < responses.length; i++) {
      const item = responses[i];
      const meta = tokenRefs[offset + i];
      if (item.success) {
        deliveredCount += 1;
      } else {
        failedCount += 1;
        const code = item.error && item.error.code;
        if (code && PERMANENT_TOKEN_ERRORS.has(code) && meta && meta.docPath && !seenPaths.has(meta.docPath)) {
          seenPaths.add(meta.docPath);
          staleDevicePaths.push(meta.docPath);
        }
      }
    }
    offset += responses.length;
  }

  let deliveryStatus = "sent";
  if (tokenRefs.length === 0) {
    deliveryStatus = "no_devices";
  } else if (deliveredCount === 0 && failedCount > 0) {
    deliveryStatus = "failed";
  } else if (deliveredCount > 0 && failedCount > 0) {
    deliveryStatus = "partial";
  }

  return {
    deliveryStatus,
    deliveredCount,
    failedCount,
    staleDevicePaths,
  };
}

module.exports = {
  PRIMARY_ADMIN_EMAIL,
  NOTIFICATION_CHANNEL_ID,
  DEFAULT_HEADER_TITLE,
  FCM_BATCH_LIMIT,
  PERMANENT_TOKEN_ERRORS,
  chunkArray,
  formatPreviewBody,
  buildMulticastMessage,
  summarizeDeliveryResults,
};
