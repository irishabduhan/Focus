package com.aegis.app.data.repository

import android.os.SystemClock
import com.aegis.app.domain.model.*
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Repository responsible for the 30-minute unlock request lifecycle,
 * dual-approver decision processing, and temporary authorization synchronization.
 */
class UnlockRequestRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val scheduleRepository: ScheduleRepository
) {
    /**
     * Observes pending or active requests created by the owner.
     */
    fun getOwnerRequestsFlow(ownerUid: String): Flow<List<UnlockRequest>> = callbackFlow {
        val listener = firestore.collection("unlockRequests")
            .whereEqualTo("ownerUid", ownerUid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(10)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val requests = snapshot?.documents?.mapNotNull { doc ->
                    docToUnlockRequest(doc)
                } ?: emptyList()
                trySend(requests)
            }
        awaitClose { listener.remove() }
    }

    /**
     * Observes requests where the current user is one of the designated approvers.
     */
    fun getApproverPendingRequestsFlow(approverUid: String): Flow<List<UnlockRequest>> = callbackFlow {
        val listener = firestore.collection("unlockRequests")
            .whereArrayContains("approverUids", approverUid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(20)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val requests = snapshot?.documents?.mapNotNull { doc ->
                    docToUnlockRequest(doc)
                } ?: emptyList()
                trySend(requests)
            }
        awaitClose { listener.remove() }
    }

    /**
     * Submits a 30-minute unlock request.
     * Requires:
     * - Exactly 2 distinct registered approvers.
     * - At least 1 selected restricted application.
     */
    suspend fun createUnlockRequest(
        owner: UserProfile,
        selectedPackages: List<String>,
        selectedDisplayNames: List<String>,
        approverUids: List<String>
    ): Result<UnlockRequest> {
        if (approverUids.size != 2 || approverUids[0] == approverUids[1]) {
            return Result.failure(IllegalStateException("Must have exactly 2 distinct registered approvers"))
        }
        if (selectedPackages.isEmpty()) {
            return Result.failure(IllegalArgumentException("At least one restricted app must be selected"))
        }

        return try {
            val requestId = "req_${UUID.randomUUID()}"
            val now = System.currentTimeMillis()
            val expiresAt = now + (30 * 60 * 1000L) // 30-minute approval window

            val request = UnlockRequest(
                requestId = requestId,
                ownerUid = owner.uid,
                ownerPublicUserId = owner.publicUserId,
                ownerDisplayName = owner.displayName,
                appPackageNames = selectedPackages,
                appDisplayNames = selectedDisplayNames,
                requestedDurationSeconds = 1800L,
                createdAt = now,
                expiresAt = expiresAt,
                status = UnlockRequestStatus.PENDING,
                approverUids = approverUids,
                policyVersion = 1
            )

            val docRef = firestore.collection("unlockRequests").document(requestId)
            val data = hashMapOf(
                "requestId" to requestId,
                "ownerUid" to owner.uid,
                "ownerPublicUserId" to owner.publicUserId,
                "ownerDisplayName" to owner.displayName,
                "appPackageNames" to selectedPackages,
                "appDisplayNames" to selectedDisplayNames,
                "requestedDurationSeconds" to 1800L,
                "createdAt" to now,
                "expiresAt" to expiresAt,
                "status" to UnlockRequestStatus.PENDING.name,
                "approverUids" to approverUids,
                "policyVersion" to 1,
                "approvals" to emptyMap<String, Any>()
            )

            docRef.set(data).await()
            Result.success(request)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Submits an approver's decision (APPROVE or REJECT).
     * Atomic transaction:
     * - Verifies caller is in approverUids
     * - Verifies request is not expired
     * - Verifies approver hasn't decided yet
     * - If REJECT: status -> REJECTED
     * - If APPROVE:
     *     - If other approver already approved: status -> APPROVED, creates authorizationId
     *     - Else: status -> ONE_APPROVAL_RECEIVED
     */
    suspend fun submitDecision(
        requestId: String,
        approver: UserProfile,
        decision: ApproverDecision,
        rejectionReason: String? = null
    ): Result<UnlockRequestStatus> {
        val reqRef = firestore.collection("unlockRequests").document(requestId)

        return try {
            val finalStatus = firestore.runTransaction { tx ->
                val snapshot = tx.get(reqRef)
                if (!snapshot.exists()) {
                    throw IllegalArgumentException("Request not found")
                }

                val currentStatusStr = snapshot.getString("status") ?: UnlockRequestStatus.PENDING.name
                val currentStatus = runCatching { UnlockRequestStatus.valueOf(currentStatusStr) }.getOrDefault(UnlockRequestStatus.PENDING)
                val expiresAt = snapshot.getLong("expiresAt") ?: 0L
                val now = System.currentTimeMillis()

                if (now >= expiresAt) {
                    tx.update(reqRef, "status", UnlockRequestStatus.EXPIRED.name)
                    throw IllegalStateException("This request has expired")
                }

                if (currentStatus != UnlockRequestStatus.PENDING && currentStatus != UnlockRequestStatus.ONE_APPROVAL_RECEIVED) {
                    throw IllegalStateException("Request is already in state: $currentStatus")
                }

                val approverUids = (snapshot.get("approverUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                if (!approverUids.contains(approver.uid)) {
                    throw SecurityException("You are not authorized to decide on this request")
                }

                val approvalsMap = (snapshot.get("approvals") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()
                if (approvalsMap.containsKey(approver.uid)) {
                    // Idempotent: Approver already submitted
                    return@runTransaction currentStatus
                }

                // Record this decision
                val decisionRecord = hashMapOf(
                    "approverUid" to approver.uid,
                    "approverPublicUserId" to approver.publicUserId,
                    "decision" to decision.name,
                    "decidedAt" to now
                )
                approvalsMap[approver.uid] = decisionRecord

                if (decision == ApproverDecision.REJECT) {
                    tx.update(
                        reqRef,
                        mapOf(
                            "status" to UnlockRequestStatus.REJECTED.name,
                            "rejectionReason" to (rejectionReason ?: "Rejected by approver"),
                            "approvals" to approvalsMap
                        )
                    )
                    UnlockRequestStatus.REJECTED
                } else {
                    // Check if other approver also approved
                    val otherApproverUid = approverUids.find { it != approver.uid }
                    val otherDecision = approvalsMap[otherApproverUid] as? Map<*, *>
                    val otherApproved = otherDecision?.get("decision") == ApproverDecision.APPROVE.name

                    if (otherApproved) {
                        // BOTH distinct approvers have approved!
                        val authId = "auth_${UUID.randomUUID()}"
                        val activatedAt = now
                        val authExpiresAt = activatedAt + (1800 * 1000L) // exactly 30 minutes

                        tx.update(
                            reqRef,
                            mapOf(
                                "status" to UnlockRequestStatus.APPROVED.name,
                                "authorizationId" to authId,
                                "activatedAt" to activatedAt,
                                "authorizationExpiresAt" to authExpiresAt,
                                "approvals" to approvalsMap
                            )
                        )
                        UnlockRequestStatus.APPROVED
                    } else {
                        // One approval recorded
                        tx.update(
                            reqRef,
                            mapOf(
                                "status" to UnlockRequestStatus.ONE_APPROVAL_RECEIVED.name,
                                "approvals" to approvalsMap
                            )
                        )
                        UnlockRequestStatus.ONE_APPROVAL_RECEIVED
                    }
                }
            }.await()

            Result.success(finalStatus)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Synchronizes approved authorizations to local persistence on the owner device.
     */
    suspend fun syncApprovedAuthorizationToLocal(request: UnlockRequest) {
        if (request.status == UnlockRequestStatus.APPROVED && request.authorizationId != null) {
            val now = System.currentTimeMillis()
            val expiresAt = request.authorizationExpiresAt ?: (now + 1800_000L)

            // Only apply if still unexpired
            if (now < expiresAt) {
                val tempAuth = TemporaryAuthorization(
                    authorizationId = request.authorizationId,
                    requestId = request.requestId,
                    ownerUid = request.ownerUid,
                    allowedPackages = request.appPackageNames.toSet(),
                    activatedAtMillis = request.activatedAt ?: now,
                    expiresAtMillis = expiresAt,
                    activationElapsedRealtime = SystemClock.elapsedRealtime(),
                    durationSeconds = request.requestedDurationSeconds
                )
                scheduleRepository.saveTemporaryAuthorization(tempAuth)
            }
        }
    }

    private fun docToUnlockRequest(doc: com.google.firebase.firestore.DocumentSnapshot): UnlockRequest {
        val approvalsRaw = (doc.get("approvals") as? Map<*, *>) ?: emptyMap<Any?, Any?>()
        val approvals = approvalsRaw.mapNotNull { (key, value) ->
            val k = key as? String ?: return@mapNotNull null
            val map = value as? Map<*, *> ?: return@mapNotNull null
            val record = ApprovalRecord(
                approverUid = map["approverUid"] as? String ?: "",
                approverPublicUserId = map["approverPublicUserId"] as? String ?: "",
                decision = runCatching { ApproverDecision.valueOf(map["decision"] as? String ?: "APPROVE") }.getOrDefault(ApproverDecision.APPROVE),
                decidedAt = (map["decidedAt"] as? Number)?.toLong() ?: 0L
            )
            k to record
        }.toMap()

        return UnlockRequest(
            requestId = doc.getString("requestId") ?: doc.id,
            ownerUid = doc.getString("ownerUid") ?: "",
            ownerPublicUserId = doc.getString("ownerPublicUserId") ?: "",
            ownerDisplayName = doc.getString("ownerDisplayName") ?: "",
            appPackageNames = (doc.get("appPackageNames") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
            appDisplayNames = (doc.get("appDisplayNames") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
            requestedDurationSeconds = doc.getLong("requestedDurationSeconds") ?: 1800L,
            createdAt = doc.getLong("createdAt") ?: 0L,
            expiresAt = doc.getLong("expiresAt") ?: 0L,
            status = runCatching { UnlockRequestStatus.valueOf(doc.getString("status") ?: "PENDING") }.getOrDefault(UnlockRequestStatus.PENDING),
            approverUids = (doc.get("approverUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
            policyVersion = doc.getLong("policyVersion")?.toInt() ?: 1,
            approvals = approvals,
            rejectionReason = doc.getString("rejectionReason"),
            authorizationId = doc.getString("authorizationId"),
            activatedAt = doc.getLong("activatedAt"),
            authorizationExpiresAt = doc.getLong("authorizationExpiresAt")
        )
    }
}
