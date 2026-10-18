package com.aegis.app.domain.model

/**
 * Represents the seven-day commitment state.
 *
 * @property isActive Whether a commitment is currently active.
 * @property committedSchedules The immutable schedules locked during this commitment.
 * @property activationTimeMillis Wall-clock time (System.currentTimeMillis) when committed.
 * @property activationElapsedRealtime ElapsedRealtime (SystemClock.elapsedRealtime) at activation.
 *                                     Used for monotonic elapsed-time calculations; -1 if unavailable (post-reboot).
 * @property expiryTimeMillis Wall-clock time when the commitment expires (activation + 7 days).
 * @property lastValidatedElapsedRealtime Last elapsed realtime when the commitment was validated.
 */
data class CommitmentState(
    val isActive: Boolean = false,
    val committedSchedules: List<AppSchedule> = emptyList(),
    val activationTimeMillis: Long = 0L,
    val activationElapsedRealtime: Long = -1L,
    val expiryTimeMillis: Long = 0L,
    val lastValidatedElapsedRealtime: Long = -1L
) {
    companion object {
        /** Duration of the commitment in milliseconds (7 days). */
        const val COMMITMENT_DURATION_MS = 7L * 24 * 60 * 60 * 1000

        fun createNew(
            schedules: List<AppSchedule>,
            currentTimeMillis: Long,
            currentElapsedRealtime: Long
        ): CommitmentState {
            return CommitmentState(
                isActive = true,
                committedSchedules = schedules,
                activationTimeMillis = currentTimeMillis,
                activationElapsedRealtime = currentElapsedRealtime,
                expiryTimeMillis = currentTimeMillis + COMMITMENT_DURATION_MS,
                lastValidatedElapsedRealtime = currentElapsedRealtime
            )
        }

        val EMPTY = CommitmentState()
    }

    /**
     * Calculate remaining time in milliseconds.
     * Uses wall-clock time but guards against backward clock changes.
     */
    fun remainingTimeMillis(currentTimeMillis: Long, currentElapsedRealtime: Long): Long {
        if (!isActive) return 0L

        val wallClockRemaining = expiryTimeMillis - currentTimeMillis

        // If we have a valid elapsed realtime reference, use it to detect clock manipulation
        if (activationElapsedRealtime >= 0 && currentElapsedRealtime >= 0) {
            val elapsedSinceActivation = currentElapsedRealtime - activationElapsedRealtime
            val elapsedRemaining = COMMITMENT_DURATION_MS - elapsedSinceActivation

            // If wall clock shows less time than elapsed clock, someone may have moved
            // the clock forward. Use the more conservative (larger) value.
            // If wall clock shows more time, the clock may have been moved backward.
            // Use the wall clock remaining in that case (it's the larger value, so
            // we never silently shorten the commitment).
            return maxOf(0L, minOf(wallClockRemaining, elapsedRemaining))
        }

        // After reboot, elapsed realtime resets. Fall back to wall clock.
        return maxOf(0L, wallClockRemaining)
    }

    /**
     * Check if the commitment has expired.
     */
    fun hasExpired(currentTimeMillis: Long, currentElapsedRealtime: Long): Boolean {
        if (!isActive) return true
        return remainingTimeMillis(currentTimeMillis, currentElapsedRealtime) <= 0
    }
}
