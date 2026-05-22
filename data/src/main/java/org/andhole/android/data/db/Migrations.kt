package org.andhole.android.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migrations {
    val MIGRATION_3_4: Migration =
        object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_query_log_timestamp ON query_log(timestamp)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_query_log_decision ON query_log(decision)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_query_log_qname_timestamp ON query_log(qname, timestamp)",
                )
            }
        }

    val MIGRATION_6_7: Migration =
        object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Profiles table + a default profile with id 1.
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS profiles (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO profiles(id, name, createdAt)
                    VALUES (1, 'Default', strftime('%s','now') * 1000)
                    """.trimIndent(),
                )
                // profileId FK on the four user-data tables. NULL = global (legacy behavior).
                db.execSQL("ALTER TABLE adlist_sources ADD COLUMN profileId INTEGER")
                db.execSQL("ALTER TABLE custom_rules ADD COLUMN profileId INTEGER")
                db.execSQL("ALTER TABLE local_dns_records ADD COLUMN profileId INTEGER")
                db.execSQL("ALTER TABLE upstream_resolvers ADD COLUMN profileId INTEGER")
                // Per-app attribution columns on the query log.
                db.execSQL("ALTER TABLE query_log ADD COLUMN originUid INTEGER")
                db.execSQL("ALTER TABLE query_log ADD COLUMN originPackage TEXT")
            }
        }

    val MIGRATION_5_6: Migration =
        object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Stage 6 transport variety: per-resolver kind + DoH path.
                db.execSQL(
                    "ALTER TABLE upstream_resolvers ADD COLUMN kind TEXT NOT NULL DEFAULT 'DOT'",
                )
                db.execSQL(
                    "ALTER TABLE upstream_resolvers ADD COLUMN dohPath TEXT NOT NULL DEFAULT '/dns-query'",
                )
            }
        }

    val MIGRATION_4_5: Migration =
        object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS upstream_resolvers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        label TEXT NOT NULL,
                        host TEXT NOT NULL,
                        port INTEGER NOT NULL,
                        tlsServerName TEXT,
                        enabled INTEGER NOT NULL,
                        sortOrder INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO upstream_resolvers(label, host, port, tlsServerName, enabled, sortOrder)
                    VALUES
                    ('Cloudflare DoT', '1.1.1.1', 853, 'cloudflare-dns.com', 1, 0),
                    ('Quad9 DoT', '9.9.9.9', 853, 'dns.quad9.net', 1, 1)
                    """.trimIndent(),
                )
            }
        }
}
