package org.andhole.android.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.andhole.android.data.db.AppDatabase
import org.andhole.android.data.db.entity.QueryLogEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Aggregation queries on QueryLogDao for the Stage 3 dashboard. Seeds a deterministic 24-hour
 * dataset and asserts decision counts, qtype breakdown, and 10-minute time buckets.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class QueryLogAggregationTest {

    private lateinit var db: AppDatabase
    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun insert(timestamp: Long, decision: String, qname: String, qtype: Int = 1) {
        db.queryLogDao().insert(
            QueryLogEntity(
                timestamp = timestamp,
                qname = qname,
                qtype = qtype,
                decision = decision,
                matchedRuleId = null,
                matchedSourceId = null,
                responseCode = 0,
                latencyMs = 1,
                answeredFromCache = false,
            ),
        )
    }

    @Test
    fun decisionCounts_groupByDecision() = runBlocking {
        val now = 1_000_000_000L
        insert(now, "blocked", "a.example.")
        insert(now, "blocked", "b.example.")
        insert(now, "allowed", "c.example.")
        insert(now, "pass", "d.example.")
        val counts = db.queryLogDao().decisionCounts(now - 1).associate { it.decision to it.hits }
        assertEquals(mapOf("blocked" to 2, "allowed" to 1, "pass" to 1), counts)
    }

    @Test
    fun qtypeCounts_orderedDesc() = runBlocking {
        val now = 1_000_000_000L
        insert(now, "pass", "a.example.", qtype = 1)
        insert(now, "pass", "b.example.", qtype = 1)
        insert(now, "pass", "c.example.", qtype = 28)
        val rows = db.queryLogDao().qtypeCounts(now - 1)
        assertEquals(listOf(1 to 2, 28 to 1), rows.map { it.qtype to it.hits })
    }

    @Test
    fun timeBucketed_groupsRowsIntoFixedWindows() = runBlocking {
        val bucketMs = 10 * 60_000L // 10 min
        val anchor = 1_700_000_000_000L
        // Bucket 0 (anchor + 0..600k): 3 queries, 2 blocked.
        insert(anchor + 1, "blocked", "a.example.")
        insert(anchor + 2 * 60_000L, "blocked", "b.example.")
        insert(anchor + 5 * 60_000L, "pass", "c.example.")
        // Bucket 1 (anchor + 10m..20m): 1 query, 0 blocked.
        insert(anchor + 11 * 60_000L, "allowed", "d.example.")
        // Bucket 3 (skip bucket 2): 1 query, 1 blocked.
        insert(anchor + 30 * 60_000L, "blocked", "e.example.")

        val rows = db.queryLogDao().timeBucketed(sinceEpochMs = anchor, bucketMs = bucketMs)
        assertEquals(3, rows.size)
        // Bucket 0
        assertEquals(anchor / bucketMs * bucketMs, rows[0].bucket)
        assertEquals(3, rows[0].total)
        assertEquals(2, rows[0].blocked)
        // Bucket 1
        assertEquals(1, rows[1].total)
        assertEquals(0, rows[1].blocked)
        // Bucket 3
        assertEquals(1, rows[2].total)
        assertEquals(1, rows[2].blocked)
    }

    @Test
    fun topBlockedDomains_existingQuery_returnsTopN() = runBlocking {
        val now = 1_000_000_000L
        repeat(3) { insert(now + it, "blocked", "a.example.") }
        repeat(2) { insert(now + 10 + it, "blocked", "b.example.") }
        insert(now + 100, "blocked", "c.example.")
        val rows = db.queryLogDao().topBlockedDomains(sinceEpochMs = now - 1, limit = 2)
        assertEquals(listOf("a.example." to 3, "b.example." to 2), rows.map { it.qname to it.hits })
    }

    @Test
    fun aggregations_runUnderTimeBudget_on50kRows() = runBlocking {
        // 50k rows across 24h. ~600 buckets at 10-min width. ~100 distinct qnames.
        val anchor = 1_700_000_000_000L
        val span = 24 * 60 * 60_000L
        val rand = java.util.Random(42)
        val rows = 50_000
        repeat(rows) { i ->
            val ts = anchor + (rand.nextLong().mod(span))
            val decision = if (i % 3 == 0) "blocked" else "pass"
            val qname = "q${i % 100}.example."
            insert(ts, decision, qname, qtype = if (i % 7 == 0) 28 else 1)
        }
        val sinceMs = anchor - 1
        // Each query must complete under 200 ms (loose bound for CI noise).
        val budgets = listOf(
            "decisionCounts" to { runBlocking { db.queryLogDao().decisionCounts(sinceMs); Unit } },
            "qtypeCounts" to { runBlocking { db.queryLogDao().qtypeCounts(sinceMs); Unit } },
            "topBlocked" to { runBlocking { db.queryLogDao().topBlockedDomains(sinceMs, 10); Unit } },
            "topAllowed" to { runBlocking { db.queryLogDao().topAllowedDomains(sinceMs, 10); Unit } },
            "timeBucketed" to { runBlocking { db.queryLogDao().timeBucketed(sinceMs, 600_000L); Unit } },
        )
        for ((name, block) in budgets) {
            val started = System.nanoTime()
            block()
            val elapsedMs = (System.nanoTime() - started) / 1_000_000L
            assertTrue("$name took ${elapsedMs}ms (budget 200ms)", elapsedMs < 200)
        }
    }
}
