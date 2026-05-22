package org.andhole.android.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.andhole.android.data.db.AppDatabase
import org.andhole.android.data.rules.CustomRuleUpsert

/**
 * Aggregates query-log stats over the last 24 hours for the Home dashboard. Refreshes on each
 * QueryLogDao count emit (which fires when a row is inserted), debounced so a burst of
 * inserts during list refresh doesn't run 5 aggregations per second.
 */
@OptIn(FlowPreview::class)
class HomeDashboardViewModel(
    private val db: AppDatabase,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeDashboardState())
    val state: StateFlow<HomeDashboardState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            db.queryLogDao().observeCount()
                .debounce(750L)
                .collect { _ ->
                    refresh()
                }
        }
    }

    private suspend fun refresh() {
        val nowMs = System.currentTimeMillis()
        val sinceMs = nowMs - LAST_24H_MS
        val dao = db.queryLogDao()
        val computed = withContext(Dispatchers.IO) {
            val decisionCounts = dao.decisionCounts(sinceMs).associate { it.decision to it.hits }
            val total = decisionCounts.values.sum()
            val blocked = decisionCounts["blocked"] ?: 0
            val percentBlocked = if (total == 0) 0 else (blocked * 100 / total)
            val topBlocked = dao.topBlockedDomains(sinceMs, TOP_N).map {
                HomeDashboardState.DomainHit(it.qname, it.hits)
            }
            val topAllowed = dao.topAllowedDomains(sinceMs, TOP_N).map {
                HomeDashboardState.DomainHit(it.qname, it.hits)
            }
            val qtypeRows = dao.qtypeCounts(sinceMs).take(QTYPE_TOP_N).map {
                HomeDashboardState.QtypeShare(it.qtype, qtypeLabel(it.qtype), it.hits)
            }
            val buckets = bucketSeries(dao.timeBucketed(sinceMs, BUCKET_MS), sinceMs, nowMs)
            val topApps = dao.topApps(sinceMs, TOP_N).map {
                HomeDashboardState.AppHit(it.originPackage, it.hits, it.blocked)
            }
            val suggestedRules = dao.frequentUnknowns(sinceMs, SUGGESTED_MIN_HITS, TOP_N).map {
                HomeDashboardState.DomainHit(it.qname, it.hits)
            }
            HomeDashboardState(
                totalLast24h = total,
                blockedLast24h = blocked,
                percentBlocked = percentBlocked,
                topBlocked = topBlocked,
                topAllowed = topAllowed,
                qtypeBreakdown = qtypeRows,
                chartBuckets = buckets,
                topApps = topApps,
                suggestedRules = suggestedRules,
            )
        }
        _state.value = computed
    }

    private fun bucketSeries(
        rows: List<org.andhole.android.data.db.dao.TimeBucketStat>,
        sinceMs: Long,
        nowMs: Long,
    ): List<HomeDashboardState.ChartBucket> {
        val byBucket = rows.associateBy { it.bucket }
        val firstBucket = (sinceMs / BUCKET_MS) * BUCKET_MS
        val lastBucket = (nowMs / BUCKET_MS) * BUCKET_MS
        val result = mutableListOf<HomeDashboardState.ChartBucket>()
        var b = firstBucket
        while (b <= lastBucket) {
            val row = byBucket[b]
            result += HomeDashboardState.ChartBucket(
                total = row?.total ?: 0,
                blocked = row?.blocked ?: 0,
            )
            b += BUCKET_MS
        }
        return result
    }

    private fun qtypeLabel(qtype: Int): String = when (qtype) {
        1 -> "A"
        28 -> "AAAA"
        5 -> "CNAME"
        16 -> "TXT"
        65 -> "HTTPS"
        12 -> "PTR"
        15 -> "MX"
        else -> "type $qtype"
    }

    /**
     * One-tap deny for a suggested unknown. Adds an `exact_deny` custom rule attributed to the
     * dashboard so the user can find it later in Rules.
     */
    fun denySuggestion(qname: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                CustomRuleUpsert.upsertExactKind(
                    db.customRuleDao(),
                    kind = "exact_deny",
                    rawValue = qname,
                    comment = "from suggested rules",
                )
            }
            // Trigger a refresh so the card updates without waiting for the next debounce.
            refresh()
        }
    }

    private companion object {
        const val LAST_24H_MS: Long = 24 * 60 * 60_000L
        const val BUCKET_MS: Long = 30 * 60_000L // 30-min buckets → 48 bars across 24h
        const val TOP_N = 5
        const val QTYPE_TOP_N = 6
        const val SUGGESTED_MIN_HITS = 20
    }
}

class HomeDashboardViewModelFactory(
    private val db: AppDatabase,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(HomeDashboardViewModel::class.java)) {
            return HomeDashboardViewModel(db) as T
        }
        error("Unknown ViewModel class")
    }
}

