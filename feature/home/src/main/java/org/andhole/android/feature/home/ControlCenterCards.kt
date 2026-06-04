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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.andhole.android.core.designsystem.components.AhCard
import org.andhole.android.core.designsystem.components.MiniBarChart
import org.andhole.android.core.designsystem.components.Pill
import org.andhole.android.core.designsystem.components.PillVariant
import org.andhole.android.core.designsystem.components.PulseDot
import org.andhole.android.core.designsystem.components.StatRow
import org.andhole.android.core.designsystem.icons.AhIcons
import org.andhole.android.core.designsystem.theme.AhTheme
import org.andhole.android.data.runtime.DnsForegroundRuntimeState

@Composable
fun ServiceStatusCard(
    state: HomeUiState,
    onStartListener: () -> Unit,
    onStopListener: () -> Unit,
    onRefreshLists: () -> Unit,
) {
    val running = state.listenerState == DnsForegroundRuntimeState.Running
    AhCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_control_status_card"),
        accent = running,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.home_control_center),
                    style = AhTheme.text.body.copy(fontWeight = FontWeight.SemiBold),
                    color = AhTheme.colors.text,
                )
                Pill(
                    text = if (running) stringResource(R.string.home_running) else stringResource(R.string.home_stopped),
                    variant = if (running) PillVariant.Solid else PillVariant.Mute,
                )
            }
            Text(
                text = if (running) stringResource(R.string.home_service_running) else stringResource(R.string.home_service_stopped),
                style = AhTheme.text.body,
                color = AhTheme.colors.textMute,
                modifier = Modifier.testTag("home_service_state"),
            )
            if (state.dnsServiceDetail.isNotBlank()) {
                Text(
                    text = state.dnsServiceDetail,
                    style = AhTheme.text.monoCaption,
                    color = AhTheme.colors.textDim,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionPill(label = stringResource(R.string.home_action_start), onClick = onStartListener, primary = !running, modifier = Modifier.testTag("home_action_start"))
                ActionPill(label = stringResource(R.string.home_action_stop), onClick = onStopListener, modifier = Modifier.testTag("home_action_stop"))
                ActionPill(
                    label = if (state.refreshing) stringResource(R.string.home_action_refreshing) else stringResource(R.string.home_action_refresh_lists),
                    onClick = onRefreshLists,
                    modifier = Modifier.testTag("home_action_refresh_lists"),
                )
            }
        }
    }
}

@Composable
private fun ActionPill(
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
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(text = label, style = AhTheme.text.pill, color = fg)
    }
}

@Composable
fun RuntimeSummaryCard(state: HomeUiState) {
    AhCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_runtime_summary_card"),
    ) {
        Column {
            Text(
                text = stringResource(R.string.home_runtime),
                style = AhTheme.text.body.copy(fontWeight = FontWeight.SemiBold),
                color = AhTheme.colors.text,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            StatRow(
                label = stringResource(R.string.home_listener),
                value = stringResource(
                    R.string.home_listener_value,
                    state.listenerPort,
                    if (state.bindAllInterfaces) stringResource(R.string.home_bind_all_ifaces) else stringResource(R.string.home_bind_loopback),
                ),
                valueMono = true,
            )
            if (state.dnsServiceDetail.isNotBlank()) {
                Text(
                    text = state.dnsServiceDetail,
                    style = AhTheme.text.monoCaption,
                    color = AhTheme.colors.textDim,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
fun DatasetSummaryCard(state: HomeUiState) {
    AhCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_counts_card"),
    ) {
        Column {
            Text(
                text = stringResource(R.string.home_today),
                style = AhTheme.text.body.copy(fontWeight = FontWeight.SemiBold),
                color = AhTheme.colors.text,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatTile(
                    title = stringResource(R.string.home_tile_adlists),
                    value = state.adlistCount.toString(),
                    sub = stringResource(R.string.home_tile_adlists_sub),
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    title = stringResource(R.string.home_tile_blocked),
                    value = state.recentBlockedDomains.size.toString(),
                    sub = stringResource(R.string.home_tile_blocked_recent_sub),
                    valueColor = AhTheme.colors.blocked,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            ) {
                StatTile(
                    title = stringResource(R.string.home_tile_rules),
                    value = state.customRuleCount.toString(),
                    sub = stringResource(R.string.home_tile_rules_sub),
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    title = stringResource(R.string.home_tile_local_dns),
                    value = state.localDnsCount.toString(),
                    sub = stringResource(R.string.home_tile_local_dns_sub),
                    modifier = Modifier.weight(1f),
                )
            }
            Box(modifier = Modifier.padding(top = 12.dp)) {
                MiniBarChart(values = sampleActivity, heightDp = 56)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.home_activity_24h), style = AhTheme.text.monoCaption, color = AhTheme.colors.textDim)
                Text(
                    stringResource(R.string.home_activity_peak, sampleActivity.max()),
                    style = AhTheme.text.monoCaption,
                    color = AhTheme.colors.textDim,
                )
            }
        }
    }
}

private val sampleActivity = listOf(
    320, 410, 280, 220, 510, 640, 520, 380,
    470, 590, 430, 350, 280, 410, 540, 360,
    310, 480, 600, 540, 410, 290, 250, 320,
)

@Composable
internal fun StatTile(
    title: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
    valueColor: Color = AhTheme.colors.text,
) {
    val c = AhTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(c.surface2)
            .border(1.dp, c.border, RoundedCornerShape(14.dp))
            .padding(14.dp),
    ) {
        Text(
            text = title,
            style = AhTheme.text.sectionLabel,
            color = c.textMute,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Text(
            text = value,
            style = AhTheme.text.statValue,
            color = valueColor,
        )
        Text(
            text = sub,
            style = AhTheme.text.monoCaption,
            color = c.textDim,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
fun RecentBlockedCard(state: HomeUiState) {
    AhCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_recent_blocked_card"),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.home_recent_blocks),
                    style = AhTheme.text.body.copy(fontWeight = FontWeight.SemiBold),
                    color = AhTheme.colors.text,
                )
                Text(
                    text = stringResource(R.string.home_recent_blocks_last, state.recentBlockedDomains.size),
                    style = AhTheme.text.monoCaption,
                    color = AhTheme.colors.textDim,
                )
            }
            if (state.recentBlockedDomains.isEmpty()) {
                Text(
                    text = stringResource(R.string.home_no_blocked_yet),
                    style = AhTheme.text.body,
                    color = AhTheme.colors.textMute,
                    modifier = Modifier.padding(top = 10.dp),
                )
            } else {
                state.recentBlockedDomains.take(8).forEach { domain ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = AhIcons.Close,
                                contentDescription = null,
                                tint = AhTheme.colors.blocked,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = domain,
                                style = AhTheme.text.streamRow.copy(fontSize = 12.sp),
                                color = AhTheme.colors.text,
                            )
                        }
                        Pill(text = stringResource(R.string.home_pill_blocked), variant = PillVariant.Blocked)
                    }
                }
            }
        }
    }
}
