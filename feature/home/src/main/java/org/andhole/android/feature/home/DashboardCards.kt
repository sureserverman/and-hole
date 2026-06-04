package org.andhole.android.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import org.andhole.android.core.designsystem.components.AhCard
import org.andhole.android.core.designsystem.components.HBar
import org.andhole.android.core.designsystem.components.MiniBarChart
import org.andhole.android.core.designsystem.theme.AhTheme

@Composable
fun DashboardTilesRow(state: HomeDashboardState, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_dashboard_tiles"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StatTile(
            title = stringResource(R.string.home_tile_queries_24h),
            value = state.totalLast24h.toString(),
            sub = stringResource(R.string.home_tile_queries_24h_sub),
            modifier = Modifier
                .weight(1f)
                .testTag("home_tile_total"),
        )
        StatTile(
            title = stringResource(R.string.home_tile_blocked),
            value = state.blockedLast24h.toString(),
            sub = stringResource(R.string.home_tile_blocked_sub),
            valueColor = AhTheme.colors.blocked,
            modifier = Modifier
                .weight(1f)
                .testTag("home_tile_blocked"),
        )
        StatTile(
            title = stringResource(R.string.home_tile_percent_blocked),
            value = "${state.percentBlocked}%",
            sub = stringResource(R.string.home_tile_percent_blocked_sub),
            modifier = Modifier
                .weight(1f)
                .testTag("home_tile_percent"),
        )
    }
}

@Composable
fun QueriesOverTimeChartCard(state: HomeDashboardState, modifier: Modifier = Modifier) {
    val totals = state.chartBuckets.map { it.total }
    val blockedSum = state.chartBuckets.sumOf { it.blocked }
    AhCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_queries_chart"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.home_chart_queries_over_24h),
                    style = AhTheme.text.body.copy(fontWeight = FontWeight.SemiBold),
                    color = AhTheme.colors.text,
                )
                Text(
                    text = stringResource(R.string.home_chart_blocked_total, blockedSum),
                    style = AhTheme.text.monoCaption,
                    color = AhTheme.colors.textMute,
                    modifier = Modifier.testTag("home_queries_chart_blocked_total"),
                )
            }
            if (totals.isEmpty()) {
                Text(
                    text = stringResource(R.string.home_chart_no_queries),
                    style = AhTheme.text.monoCaption,
                    color = AhTheme.colors.textDim,
                )
            } else {
                // Per-bucket semantics let the instrumented test assert seeded values without
                // pixel inspection: each entry carries "bucket-i:total=t,blocked=b".
                val bucketSemantics = state.chartBuckets.mapIndexed { i, b ->
                    "bucket-$i:total=${b.total},blocked=${b.blocked}"
                }.joinToString(separator = " ")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = bucketSemantics },
                ) {
                    MiniBarChart(values = totals)
                }
            }
        }
    }
}

@Composable
fun TopBlockedCard(state: HomeDashboardState, modifier: Modifier = Modifier) {
    TopDomainCard(
        title = stringResource(R.string.home_top_blocked),
        items = state.topBlocked,
        modifier = modifier.testTag("home_top_blocked_card"),
        emphasis = AhTheme.colors.blocked,
    )
}

@Composable
fun TopAllowedCard(state: HomeDashboardState, modifier: Modifier = Modifier) {
    TopDomainCard(
        title = stringResource(R.string.home_top_allowed),
        items = state.topAllowed,
        modifier = modifier.testTag("home_top_allowed_card"),
        emphasis = AhTheme.colors.accent,
    )
}

@Composable
private fun TopDomainCard(
    title: String,
    items: List<HomeDashboardState.DomainHit>,
    emphasis: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val peak = items.maxOfOrNull { it.hits } ?: 1
    AhCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = title,
                style = AhTheme.text.body.copy(fontWeight = FontWeight.SemiBold),
                color = AhTheme.colors.text,
            )
            if (items.isEmpty()) {
                Text(
                    text = stringResource(R.string.home_nothing_yet),
                    style = AhTheme.text.monoCaption,
                    color = AhTheme.colors.textDim,
                )
            } else {
                items.forEach { hit ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = hit.qname,
                                style = AhTheme.text.monoData,
                                color = AhTheme.colors.text,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = hit.hits.toString(),
                                style = AhTheme.text.monoCaption,
                                color = AhTheme.colors.textMute,
                            )
                        }
                        HBar(
                            fraction = hit.hits.toFloat() / peak.coerceAtLeast(1),
                            fillColor = emphasis,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TopAppsCard(state: HomeDashboardState, modifier: Modifier = Modifier) {
    val peak = state.topApps.maxOfOrNull { it.hits } ?: 1
    AhCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_top_apps_card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.home_top_apps),
                style = AhTheme.text.body.copy(fontWeight = FontWeight.SemiBold),
                color = AhTheme.colors.text,
            )
            if (state.topApps.isEmpty()) {
                Text(
                    text = stringResource(R.string.home_top_apps_empty),
                    style = AhTheme.text.monoCaption,
                    color = AhTheme.colors.textDim,
                )
            } else {
                state.topApps.forEach { app ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = app.packageName,
                                style = AhTheme.text.monoData,
                                color = AhTheme.colors.text,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = stringResource(R.string.home_app_hits_blocked, app.hits, app.blocked),
                                style = AhTheme.text.monoCaption,
                                color = AhTheme.colors.textMute,
                            )
                        }
                        HBar(
                            fraction = app.hits.toFloat() / peak.coerceAtLeast(1),
                            fillColor = AhTheme.colors.accent,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SuggestedRulesCard(
    state: HomeDashboardState,
    onDeny: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AhCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_suggested_rules_card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.home_suggested_rules),
                style = AhTheme.text.body.copy(fontWeight = FontWeight.SemiBold),
                color = AhTheme.colors.text,
            )
            if (state.suggestedRules.isEmpty()) {
                Text(
                    text = stringResource(R.string.home_suggested_rules_empty),
                    style = AhTheme.text.monoCaption,
                    color = AhTheme.colors.textDim,
                )
            } else {
                state.suggestedRules.forEach { hit ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_suggested_row_${hit.qname}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = hit.qname,
                                style = AhTheme.text.monoData,
                                color = AhTheme.colors.text,
                                maxLines = 1,
                            )
                            Text(
                                text = stringResource(R.string.home_hits_in_24h, hit.hits),
                                style = AhTheme.text.monoCaption,
                                color = AhTheme.colors.textMute,
                            )
                        }
                        androidx.compose.material3.OutlinedButton(
                            onClick = { onDeny(hit.qname) },
                            modifier = Modifier.testTag("home_suggested_deny_${hit.qname}"),
                        ) {
                            Text(text = stringResource(R.string.home_block), style = AhTheme.text.pill)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QtypeBreakdownCard(state: HomeDashboardState, modifier: Modifier = Modifier) {
    val total = state.qtypeBreakdown.sumOf { it.hits }.coerceAtLeast(1)
    AhCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_qtype_card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.home_query_types),
                style = AhTheme.text.body.copy(fontWeight = FontWeight.SemiBold),
                color = AhTheme.colors.text,
            )
            if (state.qtypeBreakdown.isEmpty()) {
                Text(
                    text = stringResource(R.string.home_no_queries_yet),
                    style = AhTheme.text.monoCaption,
                    color = AhTheme.colors.textDim,
                )
            } else {
                state.qtypeBreakdown.forEach { share ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = share.label,
                            style = AhTheme.text.monoData,
                            color = AhTheme.colors.text,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(R.string.home_qtype_hits_percent, share.hits, share.hits * 100 / total),
                            style = AhTheme.text.monoCaption,
                            color = AhTheme.colors.textMute,
                        )
                    }
                }
            }
        }
    }
}
