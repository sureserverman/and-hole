package org.andhole.android.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "upstream_resolvers")
data class UpstreamResolverEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val host: String,
    val port: Int,
    val tlsServerName: String?,
    val enabled: Boolean,
    val sortOrder: Int,
    /** Transport kind: "DOT" (default), "DOH", or "UDP". v6 schema bump. */
    val kind: String = "DOT",
    /** For DOH only: path under host (default "/dns-query"). Ignored for DOT/UDP. */
    val dohPath: String = "/dns-query",
    /** Profile this resolver belongs to. NULL = global. v7 schema. */
    val profileId: Long? = null,
)
