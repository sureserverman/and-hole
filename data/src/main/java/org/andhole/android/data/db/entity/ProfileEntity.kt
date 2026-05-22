package org.andhole.android.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Named bundle of {adlists, rules, local DNS records, upstream resolvers}. Single-device analog
 * of Pi-hole's Group Management — exactly one profile is active at a time (tracked via
 * `AppPreferences.activeProfileId`).
 *
 * The "Default" profile is inserted by MIGRATION_6_7 with id=1; foreign keys on existing user-data
 * tables are set to that id by the same migration so behavior is unchanged on upgrade.
 */
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
)
