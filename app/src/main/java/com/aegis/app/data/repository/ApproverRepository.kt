package com.aegis.app.data.repository

import com.aegis.app.domain.model.*
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.UUID

/**
 * Repository responsible for managing trusted approver connections,
 * single-use secure invitations, and approver slots.
 */
class ApproverRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    /**
     * Hashes an invitation code using SHA-256 before storage or comparison.
     */
    private fun hashSecret(secret: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(secret.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Observes the 2 approver slots for a given owner.
     */
    fun getApproversFlow(ownerUid: String): Flow<List<TrustedApprover>> = callbackFlow {
        val listener = firestore.collection("users")
            .document(ownerUid)
            .collection("trustedApprovers")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    val slotName = doc.getString("slot") ?: doc.id
                    val slot = ApproverSlot.fromString(slotName)
                    TrustedApprover(
                        slot = slot,
                        approverUid = doc.getString("approverUid"),
                        approverPublicUserId = doc.getString("approverPublicUserId"),
                        approverDisplayName = doc.getString("approverDisplayName"),
                        status = runCatching { ApproverStatus.valueOf(doc.getString("status") ?: "UNCONFIGURED") }.getOrDefault(ApproverStatus.UNCONFIGURED),
                        invitationCode = doc.getString("invitationCode"),
                        invitationExpiresAt = doc.getLong("invitationExpiresAt"),
                        connectedAt = doc.getLong("connectedAt")
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    /**
     * Directly assigns an approver found via public UserID search.
     * Enforces:
     * - Cannot assign self
     * - Cannot assign the same person to both slots
     * - Slots must be valid
     */
    suspend fun assignApprover(
        ownerUid: String,
        slot: ApproverSlot,
        approver: UserProfile
    ): Result<Unit> {
        if (ownerUid == approver.uid) {
            return Result.failure(IllegalArgumentException("You cannot set yourself as a trusted approver"))
        }

        return try {
            val approversRef = firestore.collection("users").document(ownerUid).collection("trustedApprovers")
            val currentApprovers = approversRef.get().await()

            for (doc in currentApprovers.documents) {
                if (doc.id != slot.name && doc.getString("approverUid") == approver.uid) {
                    return Result.failure(IllegalArgumentException("This user is already assigned to the other approver slot"))
                }
            }

            val data = hashMapOf(
                "slot" to slot.name,
                "approverUid" to approver.uid,
                "approverPublicUserId" to approver.publicUserId,
                "approverDisplayName" to approver.displayName,
                "status" to ApproverStatus.CONNECTED.name,
                "connectedAt" to System.currentTimeMillis()
            )

            firestore.runTransaction { tx ->
                tx.set(approversRef.document(slot.name), data)

                // Update root owner user doc approverUids array
                val ownerDocRef = firestore.collection("users").document(ownerUid)
                val ownerDoc = tx.get(ownerDocRef)
                val existingList = (ownerDoc.get("approverUids") as? List<*>)?.filterIsInstance<String>()?.toMutableList() ?: mutableListOf()
                if (!existingList.contains(approver.uid)) {
                    existingList.add(approver.uid)
                }
                tx.update(ownerDocRef, "approverUids", existingList)

                // Also record the reciprocal relationship on the approver's side
                val approverOwnerRef = firestore.collection("users")
                    .document(approver.uid)
                    .collection("approvingFor")
                    .document(ownerUid)
                tx.set(approverOwnerRef, mapOf("ownerUid" to ownerUid, "slot" to slot.name, "connectedAt" to System.currentTimeMillis()))
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Generates a single-use unpredictable invitation code (valid for 24 hours).
     */
    suspend fun createInvitation(
        owner: UserProfile,
        slot: ApproverSlot
    ): Result<String> {
        return try {
            val rawCode = UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
            val secretHash = hashSecret(rawCode)
            val invitationId = "inv_${UUID.randomUUID()}"
            val expiresAt = System.currentTimeMillis() + (24 * 60 * 60 * 1000L)

            val invitationData = hashMapOf(
                "invitationId" to invitationId,
                "ownerUid" to owner.uid,
                "ownerDisplayName" to owner.displayName,
                "ownerPublicUserId" to owner.publicUserId,
                "slot" to slot.name,
                "secretHash" to secretHash,
                "createdAt" to System.currentTimeMillis(),
                "expiresAt" to expiresAt,
                "isUsed" to false
            )

            val slotDocRef = firestore.collection("users")
                .document(owner.uid)
                .collection("trustedApprovers")
                .document(slot.name)

            val slotData = hashMapOf(
                "slot" to slot.name,
                "status" to ApproverStatus.INVITED.name,
                "invitationCode" to rawCode,
                "invitationExpiresAt" to expiresAt
            )

            val invDocRef = firestore.collection("invitations").document(secretHash)

            firestore.runTransaction { tx ->
                tx.set(invDocRef, invitationData)
                tx.set(slotDocRef, slotData, SetOptions.merge())
            }.await()

            Result.success(rawCode)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Looks up an invitation by code without accepting it yet.
     */
    suspend fun inspectInvitation(rawCode: String): Result<ApproverInvitation> {
        return try {
            val secretHash = hashSecret(rawCode.trim().uppercase())
            val doc = firestore.collection("invitations").document(secretHash).get().await()
            if (!doc.exists()) {
                return Result.failure(IllegalArgumentException("Invalid invitation code"))
            }
            val inv = doc.toObject(ApproverInvitation::class.java)
                ?: return Result.failure(IllegalArgumentException("Failed to decode invitation"))

            if (inv.isUsed) {
                return Result.failure(IllegalStateException("This invitation code has already been used"))
            }
            if (System.currentTimeMillis() >= inv.expiresAt) {
                return Result.failure(IllegalStateException("This invitation code has expired"))
            }
            Result.success(inv)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Accepts an invitation code as the authenticated recipient.
     */
    suspend fun acceptInvitation(
        rawCode: String,
        recipient: UserProfile
    ): Result<Unit> {
        val secretHash = hashSecret(rawCode.trim().uppercase())
        val invDocRef = firestore.collection("invitations").document(secretHash)

        return try {
            firestore.runTransaction { tx ->
                val invDoc = tx.get(invDocRef)
                if (!invDoc.exists()) {
                    throw IllegalArgumentException("Invalid invitation code")
                }
                val ownerUid = invDoc.getString("ownerUid") ?: throw IllegalStateException("Corrupt invitation")
                val isUsed = invDoc.getBoolean("isUsed") ?: false
                val expiresAt = invDoc.getLong("expiresAt") ?: 0L
                val slot = invDoc.getString("slot") ?: ApproverSlot.APPROVER_1.name

                if (isUsed) {
                    throw IllegalStateException("This invitation has already been accepted")
                }
                if (System.currentTimeMillis() >= expiresAt) {
                    throw IllegalStateException("This invitation has expired")
                }
                if (ownerUid == recipient.uid) {
                    throw IllegalArgumentException("You cannot accept an invitation for your own account")
                }

                // Check other slot
                val otherSlot = if (slot == ApproverSlot.APPROVER_1.name) ApproverSlot.APPROVER_2.name else ApproverSlot.APPROVER_1.name
                val otherSlotRef = firestore.collection("users").document(ownerUid).collection("trustedApprovers").document(otherSlot)
                val otherSlotDoc = tx.get(otherSlotRef)
                if (otherSlotDoc.exists() && otherSlotDoc.getString("approverUid") == recipient.uid) {
                    throw IllegalStateException("You are already the other approver for this owner")
                }

                // Mark invitation used
                tx.update(invDocRef, mapOf("isUsed" to true, "usedByUid" to recipient.uid, "usedAt" to System.currentTimeMillis()))

                // Update owner's slot
                val targetSlotRef = firestore.collection("users").document(ownerUid).collection("trustedApprovers").document(slot)
                tx.set(targetSlotRef, mapOf(
                    "slot" to slot,
                    "approverUid" to recipient.uid,
                    "approverPublicUserId" to recipient.publicUserId,
                    "approverDisplayName" to recipient.displayName,
                    "status" to ApproverStatus.CONNECTED.name,
                    "connectedAt" to System.currentTimeMillis()
                ))

                // Update owner's approver list
                val ownerDocRef = firestore.collection("users").document(ownerUid)
                val ownerDoc = tx.get(ownerDocRef)
                val list = (ownerDoc.get("approverUids") as? List<*>)?.filterIsInstance<String>()?.toMutableList() ?: mutableListOf()
                if (!list.contains(recipient.uid)) {
                    list.add(recipient.uid)
                }
                tx.update(ownerDocRef, "approverUids", list)

                // Add to recipient's approvingFor collection
                val approvingForRef = firestore.collection("users").document(recipient.uid).collection("approvingFor").document(ownerUid)
                tx.set(approvingForRef, mapOf("ownerUid" to ownerUid, "slot" to slot, "connectedAt" to System.currentTimeMillis()))
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Revokes a trusted approver slot.
     */
    suspend fun revokeApprover(ownerUid: String, slot: ApproverSlot): Result<Unit> {
        val slotRef = firestore.collection("users").document(ownerUid).collection("trustedApprovers").document(slot.name)
        return try {
            firestore.runTransaction { tx ->
                val slotDoc = tx.get(slotRef)
                val existingUid = slotDoc.getString("approverUid")
                tx.delete(slotRef)

                if (existingUid != null) {
                    val ownerDocRef = firestore.collection("users").document(ownerUid)
                    val ownerDoc = tx.get(ownerDocRef)
                    val list = (ownerDoc.get("approverUids") as? List<*>)?.filterIsInstance<String>()?.toMutableList() ?: mutableListOf()
                    list.remove(existingUid)
                    tx.update(ownerDocRef, "approverUids", list)

                    val recipRef = firestore.collection("users").document(existingUid).collection("approvingFor").document(ownerUid)
                    tx.delete(recipRef)
                }
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
