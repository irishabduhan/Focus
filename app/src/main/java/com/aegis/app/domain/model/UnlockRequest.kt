package com.aegis.app.domain.model

/**
 * State machine for temporary unlock requests.
 */
enum class UnlockRequestStatus {
    PENDING,
    ONE_APPROVAL_RECEIVED,
    APPROVED,
    REJECTED,
    EXPIRED,
    CANCELLED
}

/**
 * Decision submitted by an individual approver.
 */
enum class ApproverDecision {
    APPROVE,
    REJECT
}

/**
 * Individual approver decision record.
 */
data class ApprovalRecord(
    val approverUid: String = "",
    val approverPublicUserId: String = "",
    val decision: ApproverDecision = ApproverDecision.APPROVE,
    val decidedAt: Long = System.currentTimeMillis()
)

/**
 * Temporary 30-minute unlock request.
 */
data class UnlockRequest(
    val requestId: String = "",
    val ownerUid: String = "",
    val ownerPublicUserId: String = "",
    val ownerDisplayName: String = "",
    val appPackageNames: List<String> = emptyList(),
    val appDisplayNames: List<String> = emptyList(),
    val requestedDurationSeconds: Long = 1800L, // exactly 30 minutes
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = System.currentTimeMillis() + (30 * 60 * 1000L), // 30 min expiration to decide
    val status: UnlockRequestStatus = UnlockRequestStatus.PENDING,
    val approverUids: List<String> = emptyList(),
    val policyVersion: Int = 1,
    val approvals: Map<String, ApprovalRecord> = emptyMap(), // Keyed by approverUid
    val rejectionReason: String? = null,
    val authorizationId: String? = null,
    val activatedAt: Long? = null,
    val authorizationExpiresAt: Long? = null
) {
    /**
     * Checks if this request has expired prior to approval.
     */
    fun hasExpired(now: Long = System.currentTimeMillis()): Boolean {
        return (status == UnlockRequestStatus.PENDING || status == UnlockRequestStatus.ONE_APPROVAL_RECEIVED) &&
                now >= expiresAt
    }

    /**
     * Checks if the user is authorized to approve this request.
     */
    fun canApproverAct(uid: String): Boolean {
        return approverUids.contains(uid) &&
                !approvals.containsKey(uid) &&
                (status == UnlockRequestStatus.PENDING || status == UnlockRequestStatus.ONE_APPROVAL_RECEIVED)
    }
}
