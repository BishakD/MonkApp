package com.brainguard.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class Converters {
    @TypeConverter
    fun fromRuleType(value: RuleType): String = value.name

    @TypeConverter
    fun toRuleType(value: String): RuleType = RuleType.valueOf(value)

    @TypeConverter
    fun fromRuleScope(value: RuleScope): String = value.name

    @TypeConverter
    fun toRuleScope(value: String): RuleScope = RuleScope.valueOf(value)

    @TypeConverter
    fun fromAppBucket(value: AppBucket): String = value.name

    @TypeConverter
    fun toAppBucket(value: String): AppBucket = AppBucket.valueOf(value)
}

@Database(
    entities = [
        DailyStatEntity::class,
        PlatformCountEntity::class,
        BlockRuleEntity::class,
        BlockedAppEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class BrainGuardDatabase : RoomDatabase() {
    abstract fun dao(): BrainGuardDao

    companion object {
        @Volatile
        private var INSTANCE: BrainGuardDatabase? = null

        /**
         * Lossless v1 -> v2 migration:
         * - Preserves daily_stats and platform_counts (streaks intact!)
         * - Removes obsolete "Focus hours (weekdays)" and "Bedtime wind-down" rule presets
         * - Replaces old alwaysBlock blocked_apps with bucketed_blocked_apps (clean slate, no forever trap)
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bucketed_blocked_apps` (
                        `packageName` TEXT NOT NULL,
                        `bucket` TEXT NOT NULL,
                        `appLabel` TEXT NOT NULL,
                        PRIMARY KEY(`packageName`, `bucket`)
                    )
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE IF EXISTS `blocked_apps`")
                db.execSQL(
                    "DELETE FROM `block_rules` WHERE `label` IN ('Focus hours (weekdays)', 'Bedtime wind-down')"
                )
            }
        }

        fun getInstance(context: Context): BrainGuardDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BrainGuardDatabase::class.java,
                    "brainguard.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
