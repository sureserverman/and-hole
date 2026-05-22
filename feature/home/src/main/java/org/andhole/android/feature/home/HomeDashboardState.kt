package org.andhole.android.feature.home

data class HomeDashboardState(
    val totalLast24h: Int = 0,
    val blockedLast24h: Int = 0,
    val percentBlocked: Int = 0,
    val topBlocked: List<DomainHit> = emptyList(),
    val topAllowed: List<DomainHit> = emptyList(),
    val qtypeBreakdown: List<QtypeShare> = emptyList(),
    val chartBuckets: List<ChartBucket> = emptyList(),
    val topApps: List<AppHit> = emptyList(),
    val suggestedRules: List<DomainHit> = emptyList(),
) {
    data class DomainHit(val qname: String, val hits: Int)
    data class QtypeShare(val qtype: Int, val label: String, val hits: Int)
    data class ChartBucket(val total: Int, val blocked: Int)
    data class AppHit(val packageName: String, val hits: Int, val blocked: Int)
}
