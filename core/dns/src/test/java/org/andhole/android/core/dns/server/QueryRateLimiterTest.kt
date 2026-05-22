package org.andhole.android.core.dns.server

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QueryRateLimiterTest {

    @Test
    fun disabled_whenMaxIsZero_alwaysAdmits() {
        val rl = QueryRateLimiter(maxPerWindow = 0, windowMs = 60_000L)
        repeat(10_000) { assertTrue(rl.tryAdmit(nowMs = 1L + it)) }
    }

    @Test
    fun admitsFirstNAndRefusesAfter() {
        val rl = QueryRateLimiter(maxPerWindow = 100, windowMs = 60_000L)
        repeat(100) { assertTrue("query ${it + 1} should admit", rl.tryAdmit(nowMs = 1_000L + it)) }
        assertFalse("query 101 should refuse", rl.tryAdmit(nowMs = 1_100L))
        assertFalse(rl.tryAdmit(nowMs = 1_200L))
    }

    @Test
    fun windowRolls_andCounterResets() {
        val rl = QueryRateLimiter(maxPerWindow = 5, windowMs = 1_000L)
        repeat(5) { assertTrue(rl.tryAdmit(nowMs = 10L)) }
        assertFalse(rl.tryAdmit(nowMs = 50L))
        // Roll past the window boundary.
        assertTrue(rl.tryAdmit(nowMs = 10L + 1_001L))
        // Next 4 are still in the new window.
        repeat(4) { assertTrue(rl.tryAdmit(nowMs = 10L + 1_001L + it)) }
        assertFalse(rl.tryAdmit(nowMs = 10L + 1_001L + 5))
    }
}
