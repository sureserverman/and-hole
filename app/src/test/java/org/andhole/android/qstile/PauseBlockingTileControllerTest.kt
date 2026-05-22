package org.andhole.android.qstile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Task 7.1: state machine for the QS tile.
 *
 * - Initial state (pauseUntil = 0) → label "Blocking on", inactive.
 * - onClick while not paused → calls pauseFor(5m) once.
 * - onClick while paused → calls resume() once.
 * - Label switches to "Paused M:SS" while paused.
 */
class PauseBlockingTileControllerTest {

    private val fixedNow = 1_000_000_000L
    private var pauseCalls = mutableListOf<Long>()
    private var resumeCalls = 0

    private fun controller() = PauseBlockingTileController(
        nowMs = { fixedNow },
        pauseFor = { pauseCalls += it },
        resume = { resumeCalls += 1 },
    )

    @Test
    fun visual_initial_isBlockingOnAndInactive() {
        val v = controller().visualFor(pauseUntilEpochMs = 0L)
        assertEquals("Blocking on", v.label)
        assertFalse(v.active)
    }

    @Test
    fun visual_paused_isCountdownAndActive() {
        // 5 minutes + 7 seconds remaining.
        val pauseUntil = fixedNow + 5 * 60_000L + 7_000L
        val v = controller().visualFor(pauseUntilEpochMs = pauseUntil)
        assertTrue(v.active)
        assertEquals("Paused 5:07", v.label)
    }

    @Test
    fun visual_expired_returnsToBlockingOn() {
        val past = fixedNow - 1_000L
        val v = controller().visualFor(pauseUntilEpochMs = past)
        assertFalse(v.active)
        assertEquals("Blocking on", v.label)
    }

    @Test
    fun onClick_whenIdle_pausesForDefaultWindow() {
        controller().onClick(pauseUntilEpochMs = 0L)
        assertEquals(listOf(5 * 60_000L), pauseCalls)
        assertEquals(0, resumeCalls)
    }

    @Test
    fun onClick_whenPaused_resumes() {
        controller().onClick(pauseUntilEpochMs = fixedNow + 60_000L)
        assertEquals(emptyList<Long>(), pauseCalls)
        assertEquals(1, resumeCalls)
    }

    @Test
    fun onClick_whenExpired_pauses() {
        controller().onClick(pauseUntilEpochMs = fixedNow - 1L)
        assertEquals(listOf(5 * 60_000L), pauseCalls)
        assertEquals(0, resumeCalls)
    }
}
