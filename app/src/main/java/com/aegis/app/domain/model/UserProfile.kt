package com.aegis.app.domain.model

import java.util.Locale

/**
 * Domain model representing an Aegis user profile.
 */
data class UserProfile(
    val uid: String = "",
    val publicUserId: String = "",
    val normalizedUserId: String = "",
    val displayName: String = "",
    val email: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val accountStatus: String = "ACTIVE",
    val fcmToken: String? = null,
    val approverUids: List<String> = emptyList() // The 2 trusted approvers (if configured)
) {
    companion object {
        private val USER_ID_REGEX = Regex("^[a-z0-9_]{4,20}$")

        fun normalizeUserId(raw: String): String = raw.trim().lowercase(Locale.ROOT)

        fun validateUserId(raw: String): UserIdValidationResult {
            val normalized = normalizeUserId(raw)
            return when {
                normalized.length < 4 -> UserIdValidationResult.Invalid("UserID must be at least 4 characters")
                normalized.length > 20 -> UserIdValidationResult.Invalid("UserID cannot exceed 20 characters")
                !USER_ID_REGEX.matches(normalized) -> UserIdValidationResult.Invalid("Only lowercase letters, numbers, and underscores allowed")
                else -> UserIdValidationResult.Valid(normalized)
            }
        }
    }
}

sealed class UserIdValidationResult {
    data class Valid(val normalized: String) : UserIdValidationResult()
    data class Invalid(val error: String) : UserIdValidationResult()
}
