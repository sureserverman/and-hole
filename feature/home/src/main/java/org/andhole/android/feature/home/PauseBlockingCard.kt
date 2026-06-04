package org.andhole.android.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.andhole.android.core.designsystem.components.AhCard
import org.andhole.android.core.designsystem.components.Pill
import org.andhole.android.core.designsystem.components.PillVariant
import org.andhole.android.core.designsystem.theme.AhTheme

private val PRESETS = listOf(
    "10s" to 10_000L,
    "30s" to 30_000L,
    "5m" to 5 * 60_000L,
    "30m" to 30 * 60_000L,
)

private const val INDEFINITE = Long.MAX_VALUE

/**
 * Pi-hole "Disable for N" parity — pause the engine for a preset duration. When paused, blocking
 * decisions short-circuit to Pass at the DnsServerController without restarting the listener.
 */
@Composable
fun PauseBlockingCard(
    pauseUntilEpochMs: Long,
    onPauseFor: (Long) -> Unit,
    onResume: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val paused = pauseUntilEpochMs > 0L && now < pauseUntilEpochMs
    LaunchedEffect(paused, pauseUntilEpochMs) {
        while (paused) {
            now = System.currentTimeMillis()
            delay(500L)
        }
    }

    AhCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_pause_card"),
        accent = paused,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.home_pause_blocking),
                    style = AhTheme.text.body.copy(fontWeight = FontWeight.SemiBold),
                    color = AhTheme.colors.text,
                )
                Pill(
                    text = if (paused) stringResource(R.string.home_pause_paused) else stringResource(R.string.home_pause_active),
                    variant = if (paused) PillVariant.Solid else PillVariant.Mute,
                )
            }

            if (paused) {
                Text(
                    text = if (pauseUntilEpochMs == INDEFINITE) {
                        stringResource(R.string.home_pause_indefinite_detail)
                    } else {
                        stringResource(R.string.home_pause_resumes_in, formatCountdown(pauseUntilEpochMs - now))
                    },
                    style = AhTheme.text.monoCaption,
                    color = AhTheme.colors.textMute,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PausePill(
                        label = stringResource(R.string.home_pause_resume_now),
                        primary = true,
                        onClick = onResume,
                        modifier = Modifier.testTag("home_pause_resume"),
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.home_pause_description),
                    style = AhTheme.text.monoCaption,
                    color = AhTheme.colors.textMute,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    PRESETS.forEach { (label, ms) ->
                        PausePill(
                            label = label,
                            onClick = { onPauseFor(ms) },
                            modifier = Modifier.testTag("home_pause_$label"),
                        )
                    }
                    PausePill(
                        label = "∞",
                        onClick = { onPauseFor(INDEFINITE) },
                        modifier = Modifier.testTag("home_pause_indefinite"),
                    )
                }
            }
        }
    }
}

@Composable
private fun PausePill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val c = AhTheme.colors
    val bg = if (primary) c.accent else Color.Transparent
    val fg = if (primary) c.accentInk else c.accent
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, c.accent, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(text = label, style = AhTheme.text.pill, color = fg)
    }
}

private fun formatCountdown(remainingMs: Long): String {
    val totalSeconds = (remainingMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
