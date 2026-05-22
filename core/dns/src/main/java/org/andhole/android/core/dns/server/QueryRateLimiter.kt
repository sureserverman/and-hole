package org.andhole.android.core.dns.server

import java.util.concurrent.atomic.AtomicLong

/**
 * Pi-hole-aligned rate cap on inbound DNS queries. Pi-hole defaults to 1000 queries / 60 s per
 * client; we have only one client (the device itself), so the cap is global. Implemented as a
 * sliding-window counter with one-second granularity to avoid per-second token bucketing overhead.
 *
 * Disabled when [maxPerWindow] is zero or [windowMs] is zero.
 */
class QueryRateLimiter(
    private val maxPerWindow: Int,
    private val windowMs: Long,
) {
    private val windowStart = AtomicLong(0L)
    private val counter = AtomicLong(0L)

    /**
     * Returns `true` if the query should be admitted, `false` if it exceeds the cap and should be
     * dropped (or answered with a rate-limit response). Atomic-by-side-effect: a permitted call
     * increments the counter; a denied call does not.
     */
    fun tryAdmit(nowMs: Long): Boolean {
        if (maxPerWindow <= 0 || windowMs <= 0L) return true
        val start = windowStart.get()
        if (start == 0L || nowMs - start >= windowMs) {
            // Roll the window. Use CAS so two threads at the boundary don't both miss.
            if (windowStart.compareAndSet(start, nowMs)) {
                counter.set(1L)
                return true
            }
        }
        val next = counter.incrementAndGet()
        return next <= maxPerWindow
    }
}
