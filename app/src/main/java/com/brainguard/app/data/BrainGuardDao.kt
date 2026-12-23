package com.brainguard.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BrainGuardDao {
    // Daily stats
    @Query("SELECT * FROM daily_stats WHERE epochDay = :epochDay")
    fun observeDay(epochDay: Long): Flow<DailyStatEntity?>

    @Query("SELECT * FROM daily_stats WHERE epochDay = :epochDay")
    suspend fun getDay(epochDay: Long): DailyStatEntity?

    @Query("SELECT * FROM daily_stats WHERE epochDay BETWEEN :fromDay AND :toDay ORDER BY epochDay ASC")
    fun observeDaysInRange(fromDay: Long, toDay: Long): Flow<List<DailyStatEntity>>

    @Query("SELECT * FROM daily_stats ORDER BY epochDay ASC")
    fun observeAllDays(): Flow<List<DailyStatEntity>>

    @Query("SELECT * FROM daily_stats ORDER BY epochDay ASC")
    suspend fun getAllDays(): List<DailyStatEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDay(entity: DailyStatEntity)

    // Platform counts
    @Query("SELECT * FROM platform_counts WHERE epochDay = :epochDay ORDER BY count DESC")
    fun observePlatformCountsForDay(epochDay: Long): Flow<List<PlatformCountEntity>>

    @Query("SELECT * FROM platform_counts WHERE epochDay BETWEEN :fromDay AND :toDay")
    fun observePlatformCountsInRange(fromDay: Long, toDay: Long): Flow<List<PlatformCountEntity>>

    @Query("SELECT * FROM platform_counts WHERE epochDay = :epochDay AND platformKey = :platformKey")
    suspend fun getPlatformCount(epochDay: Long, platformKey: String): PlatformCountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlatformCount(entity: PlatformCountEntity)

    // Block rules
    @Query("SELECT * FROM block_rules ORDER BY id ASC")
    fun observeRules(): Flow<List<BlockRuleEntity>>

    @Query("SELECT * FROM block_rules ORDER BY id ASC")
    suspend fun getRules(): List<BlockRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: BlockRuleEntity): Long

    @Update
    suspend fun updateRule(rule: BlockRuleEntity)

    @Delete
    suspend fun deleteRule(rule: BlockRuleEntity)

    @Query("SELECT COUNT(*) FROM block_rules")
    suspend fun ruleCount(): Int

    // Bucketed app lists (Strict Mode vs Sleep Window)
    @Query("SELECT * FROM bucketed_blocked_apps ORDER BY appLabel ASC")
    fun observeBlockedApps(): Flow<List<BlockedAppEntity>>

    @Query("SELECT * FROM bucketed_blocked_apps WHERE bucket = :bucket ORDER BY appLabel ASC")
    fun observeAppsForBucket(bucket: AppBucket): Flow<List<BlockedAppEntity>>

    @Query("SELECT * FROM bucketed_blocked_apps ORDER BY appLabel ASC")
    suspend fun getBlockedApps(): List<BlockedAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlockedApp(app: BlockedAppEntity)

    @Delete
    suspend fun deleteBlockedApp(app: BlockedAppEntity)

    @Query("DELETE FROM bucketed_blocked_apps WHERE bucket = :bucket AND packageName = :packageName")
    suspend fun deleteAppFromBucket(bucket: AppBucket, packageName: String)

    @Query("DELETE FROM daily_stats")
    suspend fun clearAllStats()

    @Query("DELETE FROM platform_counts")
    suspend fun clearAllPlatformCounts()
}
