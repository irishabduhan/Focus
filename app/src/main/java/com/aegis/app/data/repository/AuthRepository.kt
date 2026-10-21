package com.aegis.app.data.repository

import com.aegis.app.domain.model.UserIdValidationResult
import com.aegis.app.domain.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Repository responsible for Firebase Authentication, globally unique UserID reservation,
 * and user profile synchronization.
 */
class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    val currentUser: FirebaseUser?
        get() = auth.currentUser

    val currentUid: String?
        get() = auth.currentUser?.uid

    /**
     * Observes Firebase Auth state changes.
     */
    fun getAuthState(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    /**
     * Checks availability of a chosen UserID.
     */
    suspend fun checkUserIdAvailability(rawUserId: String): UserIdAvailability {
        val validation = UserProfile.validateUserId(rawUserId)
        if (validation is UserIdValidationResult.Invalid) {
            return UserIdAvailability.Invalid(validation.error)
        }
        val normalized = (validation as UserIdValidationResult.Valid).normalized

        return try {
            val doc = firestore.collection("userIds").document(normalized).get().await()
            if (doc.exists()) {
                UserIdAvailability.Taken
            } else {
                UserIdAvailability.Available(normalized)
            }
        } catch (e: Exception) {
            UserIdAvailability.Error(e.message ?: "Failed to verify UserID availability")
        }
    }

    /**
     * Registers a new user with email and password, reserving the chosen UserID atomically.
     * Uses Firestore transaction to ensure two concurrent attempts cannot both claim the same UserID.
     */
    suspend fun register(
        email: String,
        password: String,
        rawUserId: String,
        displayName: String
    ): Result<UserProfile> {
        val validation = UserProfile.validateUserId(rawUserId)
        if (validation is UserIdValidationResult.Invalid) {
            return Result.failure(IllegalArgumentException(validation.error))
        }
        val normalized = (validation as UserIdValidationResult.Valid).normalized

        return try {
            // Step 1: Create Firebase Auth user
            val authResult = auth.createUserWithEmailAndPassword(email.trim(), password).await()
            val user = authResult.user ?: throw IllegalStateException("Authentication failed to create user")
            val uid = user.uid

            // Step 2: Atomic reservation of UserID in Firestore transaction
            val userDocRef = firestore.collection("users").document(uid)
            val userIdDocRef = firestore.collection("userIds").document(normalized)

            firestore.runTransaction { transaction ->
                val existingReservation = transaction.get(userIdDocRef)
                if (existingReservation.exists()) {
                    throw IllegalStateException("UserID '$normalized' was taken by another user during registration")
                }

                val now = System.currentTimeMillis()
                // Reserve UserID
                val reservationData = hashMapOf(
                    "uid" to uid,
                    "normalizedUserId" to normalized,
                    "createdAt" to now
                )
                transaction.set(userIdDocRef, reservationData)

                // Create User Profile
                val profileData = hashMapOf(
                    "uid" to uid,
                    "publicUserId" to rawUserId.trim(),
                    "normalizedUserId" to normalized,
                    "displayName" to displayName.trim(),
                    "email" to email.trim(),
                    "createdAt" to now,
                    "accountStatus" to "ACTIVE"
                )
                transaction.set(userDocRef, profileData)
            }.await()

            val profile = UserProfile(
                uid = uid,
                publicUserId = rawUserId.trim(),
                normalizedUserId = normalized,
                displayName = displayName.trim(),
                email = email.trim()
            )
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Signs in with email and password.
     */
    suspend fun signIn(email: String, password: String): Result<UserProfile> {
        return try {
            val authResult = auth.signInWithEmailAndPassword(email.trim(), password).await()
            val uid = authResult.user?.uid ?: throw IllegalStateException("Sign in failed")
            val profile = getUserProfile(uid) ?: throw IllegalStateException("User profile not found")
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Signs out current user.
     */
    fun signOut() {
        auth.signOut()
    }

    /**
     * Sends password reset email.
     */
    suspend fun sendPasswordReset(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email.trim()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Retrieves UserProfile by UID.
     */
    suspend fun getUserProfile(uid: String): UserProfile? {
        return try {
            val doc = firestore.collection("users").document(uid).get().await()
            if (!doc.exists()) return null
            UserProfile(
                uid = doc.getString("uid") ?: uid,
                publicUserId = doc.getString("publicUserId") ?: "",
                normalizedUserId = doc.getString("normalizedUserId") ?: "",
                displayName = doc.getString("displayName") ?: "",
                email = doc.getString("email") ?: "",
                createdAt = doc.getLong("createdAt") ?: 0L,
                accountStatus = doc.getString("accountStatus") ?: "ACTIVE",
                fcmToken = doc.getString("fcmToken"),
                approverUids = (doc.get("approverUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            )
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Searches for a registered user by exact normalized public UserID.
     * Only returns non-sensitive public info (uid, publicUserId, displayName).
     */
    suspend fun searchUserByPublicId(rawUserId: String): UserProfile? {
        val normalized = UserProfile.normalizeUserId(rawUserId)
        return try {
            val reservationDoc = firestore.collection("userIds").document(normalized).get().await()
            if (!reservationDoc.exists()) return null
            val targetUid = reservationDoc.getString("uid") ?: return null
            val userDoc = firestore.collection("users").document(targetUid).get().await()
            if (!userDoc.exists()) return null
            UserProfile(
                uid = targetUid,
                publicUserId = userDoc.getString("publicUserId") ?: "",
                normalizedUserId = normalized,
                displayName = userDoc.getString("displayName") ?: ""
            )
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Updates FCM token for push notifications under authenticated account.
     */
    suspend fun updateFcmToken(token: String) {
        val uid = currentUid ?: return
        try {
            firestore.collection("users").document(uid).set(
                mapOf("fcmToken" to token, "fcmTokenUpdatedAt" to System.currentTimeMillis()),
                SetOptions.merge()
            ).await()
        } catch (e: Exception) {
            // Silently ignore or log token sync failures
        }
    }
}

sealed class UserIdAvailability {
    data class Available(val normalized: String) : UserIdAvailability()
    data object Taken : UserIdAvailability()
    data class Invalid(val reason: String) : UserIdAvailability()
    data class Error(val message: String) : UserIdAvailability()
}
