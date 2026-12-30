package com.brainguard.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "daily_stats")
data class DailyStatEntity(
    @PrimaryKey val epochDay: Long,
    val totalReels: Int = 0,
    val dailyLimitSnapshot: Int = 10,
    val usedFreeze: Boolean = false
)

@Entity(tableName = "platform_counts", primaryKeys = ["epochDay", "platformKey"])
data class PlatformCountEntity(
    val epochDay: Long,
    val platformKey: String,
    val count: Int = 0
)

@Entity(tableName = "block_rules")
data class BlockRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val type: RuleType,
    val scope: RuleScope = RuleScope.REELS_ONLY,
    val enabled: Boolean = true,
    // Minutes from midnight (0..1439) for SCHEDULE rules; supports overnight wrap (start > end)
    val startMinute: Int = 0,
    val endMinute: Int = 390,
    // Bitmask for ISO days: Monday = bit 0 .. Sunday = bit 6 (127 = every day, 31 = weekdays)
    val daysMask: Int = 127,
    // Threshold for REEL_CAP rules
    val reelLimit: Int = 10
)

/**
 * Bucketed app selection — replaces the old "alwaysBlock" table.
 * Each app belongs to either STRICT_MODE or SLEEP_WINDOW (or both independently).
 */
@Entity(
    tableName = "bucketed_blocked_apps",
    primaryKeys = ["packageName", "bucket"],
    indices = [Index(value = ["bucket", "appLabel"])]
)
data class BlockedAppEntity(
    val packageName: String,
    val bucket: AppBucket,
    val appLabel: String
)
