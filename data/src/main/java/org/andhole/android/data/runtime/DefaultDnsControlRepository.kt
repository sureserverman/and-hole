package org.andhole.android.data.runtime

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import org.andhole.android.data.db.AppDatabase
import org.andhole.android.data.db.DatabaseProvider
import org.andhole.android.data.lists.AdlistRefreshEngine
import org.andhole.android.data.prefs.AppPreferences

class DefaultDnsControlRepository(
    private val context: Context,
    private val db: AppDatabase = DatabaseProvider.get(context.applicationContext),
    private val prefs: AppPreferences = AppPreferences(context.applicationContext),
    private val runtimeSnapshotFlow: Flow<DebugRuntimeSnapshot> = DebugRuntimeStatus.snapshot,
    private val startCommand: (Context) -> Unit,
    private val stopCommand: (Context) -> Unit,
    private val refreshAction: suspend (Context, AppDatabase) -> Unit = { appContext, appDb ->
        AdlistRefreshEngine.refreshAll(appContext, appDb)
    },
) : DnsControlRepository {

    override val snapshot: Flow<DnsControlSnapshot> =
        combine(
            runtimeSnapshotFlow,
            prefs.dnsListenPort,
            prefs.dnsBindAllInterfaces,
            prefs.autoStartEnabled,
            db.adlistSourceDao().observeCount(),
            db.customRuleDao().observeCount(),
            db.localDnsRecordDao().observeCount(),
            db.queryLogDao().observeRecentBlockedDomains(5),
            prefs.pauseUntilEpochMs,
        ) { values: Array<Any?> ->
            val runtime = values[0] as DebugRuntimeSnapshot
            val listenerPort = values[1] as Int
            val bindAllInterfaces = values[2] as Boolean
            val autoStart = values[3] as Boolean
            val adlistCount = values[4] as Int
            val customRuleCount = values[5] as Int
            val localDnsCount = values[6] as Int
            @Suppress("UNCHECKED_CAST")
            val recentBlockedDomains = values[7] as List<String>
            val pauseUntilMs = values[8] as Long
            DnsControlSnapshot(
                listenerState = runtime.dnsForegroundServiceState,
                listenerPort = listenerPort,
                bindAllInterfaces = bindAllInterfaces,
                autoStart = autoStart,
                dnsServiceDetail = runtime.dnsServiceDetail,
                adlistCount = adlistCount,
                customRuleCount = customRuleCount,
                localDnsCount = localDnsCount,
                recentBlockedDomains = recentBlockedDomains,
                pauseUntilEpochMs = pauseUntilMs,
            )
        }

    override suspend fun startListener() {
        withContext(Dispatchers.Main.immediate) {
            startCommand(context.applicationContext)
        }
    }

    override suspend fun stopListener() {
        withContext(Dispatchers.Main.immediate) {
            stopCommand(context.applicationContext)
        }
    }

    override suspend fun refreshAdlists() {
        withContext(Dispatchers.IO) {
            refreshAction(context.applicationContext, db)
        }
    }

    override suspend fun pauseBlocking(durationMs: Long) {
        val expiry = if (durationMs == Long.MAX_VALUE) {
            Long.MAX_VALUE
        } else {
            (System.currentTimeMillis() + durationMs).coerceAtLeast(0L)
        }
        prefs.setPauseUntilEpochMs(expiry)
    }

    override suspend fun resumeBlocking() {
        prefs.setPauseUntilEpochMs(0L)
    }
}
