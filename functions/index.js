const functions = require("firebase-functions");
const admin = require("firebase-admin");
admin.initializeApp();

const db = admin.firestore();

/**
 * Cloud Function triggered on new unlock request creation.
 * Dispatches high-priority FCM notifications to both registered approvers.
 */
exports.onUnlockRequestCreated = functions.firestore
  .document("unlockRequests/{requestId}")
  .onCreate(async (snap, context) => {
    const data = snap.data();
    const approverUids = data.approverUids || [];
    const ownerName = data.ownerDisplayName || "Protected User";
    const appNames = (data.appDisplayNames || []).join(", ");
    const requestId = context.params.requestId;

    if (approverUids.length === 0) return null;

    // Fetch approver FCM tokens
    const tokens = [];
    for (const uid of approverUids) {
      const userDoc = await db.collection("users").document(uid).get();
      if (userDoc.exists && userDoc.data().fcmToken) {
        tokens.push(userDoc.data().fcmToken);
      }
    }

    if (tokens.length === 0) return null;

    const payload = {
      notification: {
        title: "Ekagra: Urgent Unlock Request",
        body: `${ownerName} requested 30-minute access to: ${appNames}. Tap to review.`
      },
      data: {
        requestId: requestId,
        ownerUid: data.ownerUid,
        route: "approver_dashboard"
      }
    };

    const response = await admin.messaging().sendEachForMulticast({
      tokens: tokens,
      notification: payload.notification,
      data: payload.data
    });

    console.log(`Sent notifications for request ${requestId}. Success: ${response.successCount}`);
    return null;
  });

/**
 * Cloud Function for scheduled expiration cleanup (runs every 5 minutes).
 */
exports.cleanupExpiredRequests = functions.pubsub
  .schedule("every 5 minutes")
  .onRun(async (context) => {
    const now = Date.now();
    const snapshot = await db.collection("unlockRequests")
      .where("status", "in", ["PENDING", "ONE_APPROVAL_RECEIVED"])
      .where("expiresAt", "<=", now)
      .get();

    const batch = db.batch();
    snapshot.docs.forEach((doc) => {
      batch.update(doc.ref, { status: "EXPIRED" });
    });

    await batch.commit();
    console.log(`Cleaned up ${snapshot.size} expired requests`);
    return null;
  });
