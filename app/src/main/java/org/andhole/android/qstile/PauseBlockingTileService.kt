package org.andhole.android.qstile

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.andhole.android.data.prefs.AppPreferences

/**
 * Pi-hole-style "Disable for N" surfaced as a Quick-Settings tile. Tap → pause for the controller's
 * default window (5 m); tap again while paused → resume. The actual state lives in [AppPreferences];
 * the foreground service picks up changes through its existing prefs flow.
 *
 * Decoupled from the state machine in [PauseBlockingTileController] so the JVM unit test can drive
 * transitions without a Context.
 */
@RequiresApi(Build.VERSION_CODES.N)
class PauseBlockingTileService : TileService() {

    private var scope: CoroutineScope? = null

    override fun onStartListening() {
        super.onStartListening()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        refreshTile()
    }

    override fun onStopListening() {
        scope?.coroutineContext?.get(Job)?.cancel()
        scope = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val s = scope ?: return
        s.launch {
            val prefs = AppPreferences(applicationContext)
            val controller = PauseBlockingTileController(
                nowMs = { System.currentTimeMillis() },
                pauseFor = { ms ->
                    s.launch {
                        prefs.setPauseUntilEpochMs(System.currentTimeMillis() + ms)
                    }
                },
                resume = {
                    s.launch { prefs.setPauseUntilEpochMs(0L) }
                },
            )
            val pauseUntil = prefs.pauseUntilEpochMs.first()
            controller.onClick(pauseUntil)
            // The flow write above is async; refresh after a short tick so the user sees the
            // updated label without waiting for the next tile listen cycle.
            refreshTile()
        }
    }

    private fun refreshTile() {
        val s = scope ?: return
        s.launch {
            val prefs = AppPreferences(applicationContext)
            val pauseUntil = prefs.pauseUntilEpochMs.first()
            val controller = PauseBlockingTileController(
                nowMs = { System.currentTimeMillis() },
                pauseFor = {},
                resume = {},
            )
            val visual = controller.visualFor(pauseUntil)
            val tile = qsTile ?: return@launch
            tile.label = visual.label
            tile.state = if (visual.active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.updateTile()
        }
    }
}
