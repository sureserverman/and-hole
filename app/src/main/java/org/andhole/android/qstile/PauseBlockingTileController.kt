package org.andhole.android.qstile

/**
 * Pure state machine for the pause-blocking QS tile, decoupled from `TileService` so the JVM unit
 * test can exercise it without a `Context`. The tile only has two intents: "pause for the default
 * window" when blocking is active, and "resume" when paused.
 */
class PauseBlockingTileController(
    private val nowMs: () -> Long,
    private val pauseFor: (durationMs: Long) -> Unit,
    private val resume: () -> Unit,
    private val pauseWindowMs: Long = DEFAULT_PAUSE_WINDOW_MS,
) {

    data class Visual(
        val label: String,
        val active: Boolean,
    )

    fun visualFor(pauseUntilEpochMs: Long): Visual {
        val paused = pauseUntilEpochMs > 0L && nowMs() < pauseUntilEpochMs
        return if (paused) {
            val remainingMs = pauseUntilEpochMs - nowMs()
            Visual(label = "Paused ${formatCountdown(remainingMs)}", active = true)
        } else {
            Visual(label = "Blocking on", active = false)
        }
    }

    fun onClick(pauseUntilEpochMs: Long) {
        val paused = pauseUntilEpochMs > 0L && nowMs() < pauseUntilEpochMs
        if (paused) {
            resume()
        } else {
            pauseFor(pauseWindowMs)
        }
    }

    companion object {
        const val DEFAULT_PAUSE_WINDOW_MS: Long = 5 * 60_000L

        fun formatCountdown(remainingMs: Long): String {
            val totalSeconds = (remainingMs / 1000L).coerceAtLeast(0L)
            val minutes = totalSeconds / 60
            val seconds = totalSeconds % 60
            return "%d:%02d".format(minutes, seconds)
        }
    }
}
