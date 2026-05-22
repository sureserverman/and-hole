package org.andhole.android.data.runtime

import kotlinx.coroutines.flow.Flow

interface DnsControlRepository {
    val snapshot: Flow<DnsControlSnapshot>

    suspend fun startListener()

    suspend fun stopListener()

    suspend fun refreshAdlists()

    /**
     * Pause blocking for [durationMs] starting now. Pass [Long.MAX_VALUE] for "indefinitely".
     * Queries that would otherwise be blocked are forwarded as-if no rule matched until expiry;
     * static local records and the matcher's Allow rules continue to fire.
     */
    suspend fun pauseBlocking(durationMs: Long)

    /** Resume blocking immediately, regardless of any prior pause-expiry. */
    suspend fun resumeBlocking()
}
