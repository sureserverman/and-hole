package org.andhole.android.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import org.andhole.android.data.db.dao.AdlistSourceDao
import org.andhole.android.data.db.dao.CompiledSnapshotDao
import org.andhole.android.data.db.dao.CustomRuleDao
import org.andhole.android.data.db.dao.LocalDnsRecordDao
import org.andhole.android.data.db.dao.ProfileDao
import org.andhole.android.data.db.dao.QueryLogDao
import org.andhole.android.data.db.dao.UpstreamResolverDao
import org.andhole.android.data.db.entity.AdlistSourceEntity
import org.andhole.android.data.db.entity.CompiledSnapshotEntity
import org.andhole.android.data.db.entity.CustomRuleEntity
import org.andhole.android.data.db.entity.LocalDnsRecordEntity
import org.andhole.android.data.db.entity.ProfileEntity
import org.andhole.android.data.db.entity.QueryLogEntity
import org.andhole.android.data.db.entity.RefreshRunEntity
import org.andhole.android.data.db.entity.UpstreamResolverEntity

@Database(
    entities = [
        AdlistSourceEntity::class,
        CustomRuleEntity::class,
        QueryLogEntity::class,
        CompiledSnapshotEntity::class,
        RefreshRunEntity::class,
        LocalDnsRecordEntity::class,
        UpstreamResolverEntity::class,
        ProfileEntity::class,
    ],
    version = 7,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun adlistSourceDao(): AdlistSourceDao
    abstract fun customRuleDao(): CustomRuleDao
    abstract fun queryLogDao(): QueryLogDao
    abstract fun compiledSnapshotDao(): CompiledSnapshotDao

    abstract fun localDnsRecordDao(): LocalDnsRecordDao
    abstract fun upstreamResolverDao(): UpstreamResolverDao
    abstract fun profileDao(): ProfileDao
}
