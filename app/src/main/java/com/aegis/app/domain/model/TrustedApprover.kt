package com.aegis.app.domain.model

/**
 * Slot designation for trusted approvers.
 */
enum class ApproverSlot(val displayName: String) {
    APPROVER_1("Mother"),
    APPROVER_2("Sister");

    companion object {
        fun fromString(value: String): ApproverSlot = runCatching { valueOf(value) }.getOrDefault(APPROVER_1)
    }
}

/**
 * Status of an approver slot.
 */
enum class ApproverStatus {
    UNCONFIGURED,
    INVITED,
    CONNECTED
}

/**
 * Represents a registered trusted approver relation for an owner.
 */
data class TrustedApprover(
    val slot: ApproverSlot,
    val approverUid: String? = null,
    val approverPublicUserId: String? = null,
    val approverDisplayName: String? = null,
    val status: ApproverStatus = ApproverStatus.UNCONFIGURED,
    val invitationCode: String? = null,
    val invitationExpiresAt: Long? = null,
    val connectedAt: Long? = null
)

/**
 * Represents an invitation record stored in backend.
 */
data class ApproverInvitation(
    val invitationId: String = "",
    val ownerUid: String = "",
    val ownerDisplayName: String = "",
    val ownerPublicUserId: String = "",
    val slot: String = ApproverSlot.APPROVER_1.name,
    val secretHash: String = "", // Secure hash of code
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = System.currentTimeMillis() + 86400000L, // 24 hours
    val isUsed: Boolean = false,
    val usedByUid: String? = null
)
