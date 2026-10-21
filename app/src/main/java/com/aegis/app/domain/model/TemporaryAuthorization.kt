package com.aegis.app.domain.model

import android.os.SystemClock

/**
 * Temporary unlock authorization granted upon successful dual approval.
 * Limited to exactly 1800 seconds (30 minutes).
 */
data class TemporaryAuthorization(
    val authorizationId: String = "",
    val requestId: String = "",
    val ownerUid: String = "",
    val allowedPackages: Set<String> = emptySet(),
    val activatedAtMillis: Long = 0L,
    val expiresAtMillis: Long = 0L,
    val activationElapsedRealtime: Long = -1L,
    val durationSeconds: Long = 1800L
) {
    /**
     * Checks if this authorization is valid for a given package and time.
     * Uses wall-clock and monotonic clock (if available) to prevent tampering.
     */
    fun isAppAuthorized(
        packageName: String,
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Boolean {
        if (!allowedPackages.contains(packageName)) return false
        if (currentTimeMillis >= expiresAtMillis) return false

        // Monotonic check if activated within current boot cycle
        if (activationElapsedRealtime > 0 && currentElapsedRealtime >= activationElapsedRealtime) {
            val elapsedMs = currentElapsedRealtime - activationElapsedRealtime
            if (elapsedMs >= durationSeconds * 1000L) {
                return false
            }
        }
        return true
    }

    /**
     * Remaining seconds of unlock.
     */
    fun remainingSeconds(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Long {
        if (currentTimeMillis >= expiresAtMillis) return 0L

        val wallClockRemaining = (expiresAtMillis - currentTimeMillis) / 1000L
        if (activationElapsedRealtime > 0 && currentElapsedRealtime >= activationElapsedRealtime) {
            val monotonicRemaining = (durationSeconds * 1000L - (currentElapsedRealtime - activationElapsedRealtime)) / 1000L
            return minOf(wallClockRemaining, monotonicRemaining).coerceAtLeast(0L)
        }
        return wallClockRemaining.coerceAtLeast(0L)
    }

    companion object {
        val EMPTY = TemporaryAuthorization()
    }
}
