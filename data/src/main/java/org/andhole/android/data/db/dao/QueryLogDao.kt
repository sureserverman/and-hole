package org.andhole.android.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import org.andhole.android.data.db.entity.QueryLogEntity

data class DomainHitStat(
    val qname: String,
    val hits: Int,
)

data class DecisionCountStat(
    val decision: String,
    val hits: Int,
)

data class QtypeCountStat(
    val qtype: Int,
    val hits: Int,
)

data class TimeBucketStat(
    val bucket: Long,
    val total: Int,
    val blocked: Int,
)

data class AppHitStat(
    val originPackage: String,
    val hits: Int,
    val blocked: Int,
)

@Dao
interface QueryLogDao {
    @Query("SELECT COUNT(*) FROM query_log")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM query_log ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<QueryLogEntity>>

    @Query(
        """
        SELECT qname
        FROM query_log
        WHERE decision = 'blocked'
        ORDER BY timestamp DESC
        LIMIT :limit
        """,
    )
    fun observeRecentBlockedDomains(limit: Int): Flow<List<String>>

    @Query("SELECT * FROM query_log ORDER BY timestamp DESC LIMIT :limit")
    suspend fun listRecent(limit: Int): List<QueryLogEntity>

    /**
     * Filtered fetch for [LogsViewModel.export]: optional substring match on qname (empty string =
     * match-all) and optional decision filter (empty string = any decision). Mirrors the UI filter
     * chip semantics so what the user sees is what they export.
     */
    @Query(
        """
        SELECT * FROM query_log
        WHERE (:needle = '' OR qname LIKE '%' || :needle || '%')
          AND (:decision = '' OR decision = :decision)
        ORDER BY timestamp DESC
        LIMIT :limit
        """,
    )
    suspend fun listFiltered(
        needle: String,
        decision: String,
        limit: Int,
    ): List<QueryLogEntity>

    @Query(
        """
        SELECT qname, COUNT(*) AS hits
        FROM query_log
        WHERE decision = 'blocked' AND timestamp >= :sinceEpochMs
        GROUP BY qname
        ORDER BY hits DESC
        LIMIT :limit
        """,
    )
    suspend fun topBlockedDomains(sinceEpochMs: Long, limit: Int): List<DomainHitStat>

    @Query(
        """
        SELECT qname, COUNT(*) AS hits
        FROM query_log
        WHERE decision = 'allowed' AND timestamp >= :sinceEpochMs
        GROUP BY qname
        ORDER BY hits DESC
        LIMIT :limit
        """,
    )
    suspend fun topAllowedDomains(sinceEpochMs: Long, limit: Int): List<DomainHitStat>

    @Query(
        """
        SELECT decision, COUNT(*) AS hits
        FROM query_log
        WHERE timestamp >= :sinceEpochMs
        GROUP BY decision
        """,
    )
    suspend fun decisionCounts(sinceEpochMs: Long): List<DecisionCountStat>

    @Query(
        """
        SELECT qtype, COUNT(*) AS hits
        FROM query_log
        WHERE timestamp >= :sinceEpochMs
        GROUP BY qtype
        ORDER BY hits DESC
        """,
    )
    suspend fun qtypeCounts(sinceEpochMs: Long): List<QtypeCountStat>

    /**
     * Buckets queries into fixed-size windows for the Home chart. [bucketMs] is the bucket width
     * (e.g. 600_000 for 10-min slots); [sinceEpochMs] anchors the start of the window. Returns
     * one row per non-empty bucket so the renderer can pad zero-rows on its side.
     */
    @Query(
        """
        SELECT (timestamp / :bucketMs) * :bucketMs AS bucket,
               COUNT(*) AS total,
               SUM(CASE WHEN decision = 'blocked' THEN 1 ELSE 0 END) AS blocked
        FROM query_log
        WHERE timestamp >= :sinceEpochMs
        GROUP BY bucket
        ORDER BY bucket ASC
        """,
    )
    suspend fun timeBucketed(sinceEpochMs: Long, bucketMs: Long): List<TimeBucketStat>

    /**
     * Per-app hit counts for the dashboard's Top Apps card. Filters out rows where the resolver
     * couldn't attribute the query (originPackage NULL or empty). Coverage is documented as a
     * known limitation — many queries route through netd and end up labeled `"system"`.
     */
    @Query(
        """
        SELECT originPackage, COUNT(*) AS hits,
               SUM(CASE WHEN decision = 'blocked' THEN 1 ELSE 0 END) AS blocked
        FROM query_log
        WHERE timestamp >= :sinceEpochMs
          AND originPackage IS NOT NULL AND originPackage != ''
        GROUP BY originPackage
        ORDER BY hits DESC
        LIMIT :limit
        """,
    )
    suspend fun topApps(sinceEpochMs: Long, limit: Int): List<AppHitStat>

    /**
     * Suggested-rules audit: domains that the user has been resolving frequently but is not yet
     * blocking. Returns qnames where decision='pass' (forwarded) at least [minHits] times in the
     * window, excluding hidden/masked names. The user can one-tap-block from the home dashboard.
     */
    @Query(
        """
        SELECT qname, COUNT(*) AS hits
        FROM query_log
        WHERE decision = 'pass'
          AND timestamp >= :sinceEpochMs
          AND qname != '***'
        GROUP BY qname
        HAVING COUNT(*) >= :minHits
        ORDER BY hits DESC
        LIMIT :limit
        """,
    )
    suspend fun frequentUnknowns(sinceEpochMs: Long, minHits: Int, limit: Int): List<DomainHitStat>

    @Query(
        """
        SELECT *
        FROM query_log
        WHERE decision = 'blocked'
          AND (matchedRuleId IS NOT NULL OR matchedSourceId IS NOT NULL)
        ORDER BY timestamp DESC
        LIMIT :limit
        """,
    )
    suspend fun latestBlockingAttributionRows(limit: Int): List<QueryLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: QueryLogEntity): Long

    @Query("DELETE FROM query_log")
    suspend fun deleteAll(): Int

    @Query("DELETE FROM query_log WHERE timestamp < :cutoffMs")
    suspend fun deleteOlderThan(cutoffMs: Long): Int

    @Query(
        """
        DELETE FROM query_log
        WHERE id NOT IN (
            SELECT id FROM query_log
            ORDER BY timestamp DESC
            LIMIT :keep
        )
        """,
    )
    suspend fun deleteAllExceptNewest(keep: Int): Int
}
