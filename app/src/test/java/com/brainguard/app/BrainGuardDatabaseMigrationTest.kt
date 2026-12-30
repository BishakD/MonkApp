package com.brainguard.app

import androidx.sqlite.db.SupportSQLiteDatabase
import com.brainguard.app.data.BrainGuardDatabase
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy
import java.sql.Connection
import java.sql.DriverManager

/**
 * JVM-runnable migration test executing BrainGuardDatabase.MIGRATION_1_2 against real SQLite
 * and cross-checking the resulting schema against Room's exported 2.json schema file.
 */
class BrainGuardDatabaseMigrationTest {

    private fun withInMemoryDb(block: (Connection, SupportSQLiteDatabase) -> Unit) {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            val supportDb = Proxy.newProxyInstance(
                SupportSQLiteDatabase::class.java.classLoader,
                arrayOf(SupportSQLiteDatabase::class.java)
            ) { _, method, args ->
                when (method.name) {
                    "execSQL" -> {
                        val sql = args?.getOrNull(0) as? String
                            ?: error("execSQL requires SQL string")
                        if (args.size == 1) {
                            conn.createStatement().use { it.execute(sql) }
                        } else {
                            val bindArgs = args[1] as? Array<*> ?: emptyArray<Any?>()
                            conn.prepareStatement(sql).use { stmt ->
                                bindArgs.forEachIndexed { idx, value ->
                                    stmt.setObject(idx + 1, value)
                                }
                                stmt.execute()
                            }
                        }
                        null
                    }
                    else -> throw UnsupportedOperationException("Unexpected call: ${method.name}")
                }
            } as SupportSQLiteDatabase
            block(conn, supportDb)
        }
    }

    private fun createV1SchemaAndSeed(conn: Connection) {
        conn.createStatement().use { st ->
            st.execute(
                """
                CREATE TABLE `daily_stats` (
                    `epochDay` INTEGER NOT NULL,
                    `totalReels` INTEGER NOT NULL,
                    `dailyLimitSnapshot` INTEGER NOT NULL,
                    `usedFreeze` INTEGER NOT NULL,
                    PRIMARY KEY(`epochDay`)
                )
                """.trimIndent()
            )
            st.execute(
                """
                CREATE TABLE `platform_counts` (
                    `epochDay` INTEGER NOT NULL,
                    `platformKey` TEXT NOT NULL,
                    `count` INTEGER NOT NULL,
                    PRIMARY KEY(`epochDay`, `platformKey`)
                )
                """.trimIndent()
            )
            st.execute(
                """
                CREATE TABLE `block_rules` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `label` TEXT NOT NULL,
                    `type` TEXT NOT NULL,
                    `scope` TEXT NOT NULL,
                    `enabled` INTEGER NOT NULL,
                    `startMinute` INTEGER NOT NULL,
                    `endMinute` INTEGER NOT NULL,
                    `daysMask` INTEGER NOT NULL,
                    `reelLimit` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            st.execute(
                """
                CREATE TABLE `blocked_apps` (
                    `packageName` TEXT NOT NULL,
                    `appLabel` TEXT NOT NULL,
                    `alwaysBlock` INTEGER NOT NULL,
                    PRIMARY KEY(`packageName`)
                )
                """.trimIndent()
            )

            // Seed user streaks & platform history that must remain untouched
            st.execute("INSERT INTO `daily_stats` VALUES (20001, 7, 10, 0)")
            st.execute("INSERT INTO `daily_stats` VALUES (20002, 12, 10, 1)")
            st.execute("INSERT INTO `platform_counts` VALUES (20001, 'instagram', 4)")
            st.execute("INSERT INTO `platform_counts` VALUES (20001, 'youtube', 3)")

            // Seed obsolete presets (must be deleted) + active rules (must stay)
            st.execute("INSERT INTO `block_rules` VALUES (1, 'Focus hours (weekdays)', 'SCHEDULE', 'FULL_APPS', 1, 540, 1020, 31, 10)")
            st.execute("INSERT INTO `block_rules` VALUES (2, 'Bedtime wind-down', 'SCHEDULE', 'REELS_ONLY', 1, 1380, 390, 127, 10)")
            st.execute("INSERT INTO `block_rules` VALUES (3, 'Daily reel limit', 'REEL_CAP', 'REELS_ONLY', 1, 0, 390, 127, 10)")
            st.execute("INSERT INTO `block_rules` VALUES (4, 'Study block', 'SCHEDULE', 'FULL_APPS', 1, 600, 720, 31, 10)")

            // Seed legacy alwaysBlock apps table (must be dropped)
            st.execute("INSERT INTO `blocked_apps` VALUES ('com.instagram.android', 'Instagram', 1)")
        }
    }

    @Test
    fun migration1To2_preservesStreaksAndReplacesLegacyTables() {
        assertEquals(1, BrainGuardDatabase.MIGRATION_1_2.startVersion)
        assertEquals(2, BrainGuardDatabase.MIGRATION_1_2.endVersion)

        withInMemoryDb { conn, supportDb ->
            createV1SchemaAndSeed(conn)

            BrainGuardDatabase.MIGRATION_1_2.migrate(supportDb)
            // Also verify idempotency on repeat invocation
            BrainGuardDatabase.MIGRATION_1_2.migrate(supportDb)

            conn.createStatement().use { st ->
                // 1. Legacy blocked_apps table removed
                st.executeQuery(
                    "SELECT name FROM sqlite_master WHERE type='table' AND name='blocked_apps'"
                ).use { rs ->
                    assertFalse("blocked_apps must be dropped by MIGRATION_1_2", rs.next())
                }

                // 2. daily_stats preserved verbatim
                val dailyRows = mutableListOf<String>()
                st.executeQuery(
                    "SELECT epochDay, totalReels, dailyLimitSnapshot, usedFreeze FROM daily_stats ORDER BY epochDay"
                ).use { rs ->
                    while (rs.next()) {
                        dailyRows += "${rs.getLong(1)}:${rs.getInt(2)}:${rs.getInt(3)}:${rs.getInt(4)}"
                    }
                }
                assertEquals(listOf("20001:7:10:0", "20002:12:10:1"), dailyRows)

                // 3. platform_counts preserved verbatim
                val platformRows = mutableListOf<String>()
                st.executeQuery(
                    "SELECT epochDay, platformKey, count FROM platform_counts ORDER BY epochDay, platformKey"
                ).use { rs ->
                    while (rs.next()) {
                        platformRows += "${rs.getLong(1)}:${rs.getString(2)}:${rs.getInt(3)}"
                    }
                }
                assertEquals(listOf("20001:instagram:4", "20001:youtube:3"), platformRows)

                // 4. Obsolete presets removed, other rules intact
                val ruleLabels = mutableListOf<String>()
                st.executeQuery("SELECT label FROM block_rules ORDER BY id").use { rs ->
                    while (rs.next()) ruleLabels += rs.getString(1)
                }
                assertEquals(listOf("Daily reel limit", "Study block"), ruleLabels)

                // 5. bucketed_blocked_apps columns & composite PK match Entity definition
                val columns = linkedMapOf<String, Triple<String, Int, Int>>()
                st.executeQuery("PRAGMA table_info(`bucketed_blocked_apps`)").use { rs ->
                    while (rs.next()) {
                        columns[rs.getString("name")] = Triple(
                            rs.getString("type"),
                            rs.getInt("notnull"),
                            rs.getInt("pk")
                        )
                    }
                }
                assertEquals(
                    mapOf(
                        "packageName" to Triple("TEXT", 1, 1),
                        "bucket" to Triple("TEXT", 1, 2),
                        "appLabel" to Triple("TEXT", 1, 0)
                    ),
                    columns
                )

                // Same package can belong to both STRICT_MODE and SLEEP_WINDOW independently
                st.execute("INSERT INTO `bucketed_blocked_apps` VALUES ('com.instagram.android', 'STRICT_MODE', 'Instagram')")
                st.execute("INSERT INTO `bucketed_blocked_apps` VALUES ('com.instagram.android', 'SLEEP_WINDOW', 'Instagram')")
                st.executeQuery("SELECT COUNT(*) FROM `bucketed_blocked_apps`").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(2, rs.getInt(1))
                }
            }
        }
    }

    @Test
    fun exportedSchemaV2_matchesMigratedTableDefinitions() {
        val schemaFile = listOf(
            File("schemas/com.brainguard.app.data.BrainGuardDatabase/2.json"),
            File("app/schemas/com.brainguard.app.data.BrainGuardDatabase/2.json")
        ).firstOrNull { it.exists() }
        assertTrue(
            "Expected exported Room schema at app/schemas/com.brainguard.app.data.BrainGuardDatabase/2.json",
            schemaFile != null
        )

        val root = JsonParser.parseString(schemaFile!!.readText()).asJsonObject
        val dbObj = root.getAsJsonObject("database")
        assertEquals(2, dbObj.get("version").asInt)

        val entitiesByTable = dbObj.getAsJsonArray("entities").associate { el ->
            val obj = el.asJsonObject
            obj.get("tableName").asString to obj
        }
        assertEquals(
            setOf("daily_stats", "platform_counts", "block_rules", "bucketed_blocked_apps"),
            entitiesByTable.keys
        )

        withInMemoryDb { conn, supportDb ->
            createV1SchemaAndSeed(conn)
            BrainGuardDatabase.MIGRATION_1_2.migrate(supportDb)

            for ((tableName, entityObj) in entitiesByTable) {
                val expectedCols = entityObj.getAsJsonArray("fields").associate { fieldEl ->
                    val f = fieldEl.asJsonObject
                    f.get("columnName").asString to Pair(
                        f.get("affinity").asString,
                        if (f.get("notNull").asBoolean) 1 else 0
                    )
                }
                val expectedPk = entityObj.getAsJsonObject("primaryKey")
                    .getAsJsonArray("columnNames")
                    .map { it.asString }

                val actualCols = mutableMapOf<String, Pair<String, Int>>()
                val actualPk = mutableListOf<Pair<Int, String>>()
                conn.createStatement().use { st ->
                    st.executeQuery("PRAGMA table_info(`$tableName`)").use { rs ->
                        while (rs.next()) {
                            actualCols[rs.getString("name")] =
                                rs.getString("type") to rs.getInt("notnull")
                            val pkPos = rs.getInt("pk")
                            if (pkPos > 0) actualPk += pkPos to rs.getString("name")
                        }
                    }
                }
                assertEquals("Columns mismatch for table $tableName", expectedCols, actualCols)
                assertEquals(
                    "Primary key mismatch for table $tableName",
                    expectedPk,
                    actualPk.sortedBy { it.first }.map { it.second }
                )
            }
        }
    }

    private fun createV2SchemaAndSeed(conn: Connection) {
        conn.createStatement().use { st ->
            st.execute(
                """
                CREATE TABLE `daily_stats` (
                    `epochDay` INTEGER NOT NULL,
                    `totalReels` INTEGER NOT NULL,
                    `dailyLimitSnapshot` INTEGER NOT NULL,
                    `usedFreeze` INTEGER NOT NULL,
                    PRIMARY KEY(`epochDay`)
                )
                """.trimIndent()
            )
            st.execute(
                """
                CREATE TABLE `platform_counts` (
                    `epochDay` INTEGER NOT NULL,
                    `platformKey` TEXT NOT NULL,
                    `count` INTEGER NOT NULL,
                    PRIMARY KEY(`epochDay`, `platformKey`)
                )
                """.trimIndent()
            )
            st.execute(
                """
                CREATE TABLE `block_rules` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `label` TEXT NOT NULL,
                    `type` TEXT NOT NULL,
                    `scope` TEXT NOT NULL,
                    `enabled` INTEGER NOT NULL,
                    `startMinute` INTEGER NOT NULL,
                    `endMinute` INTEGER NOT NULL,
                    `daysMask` INTEGER NOT NULL,
                    `reelLimit` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            st.execute(
                """
                CREATE TABLE `bucketed_blocked_apps` (
                    `packageName` TEXT NOT NULL,
                    `bucket` TEXT NOT NULL,
                    `appLabel` TEXT NOT NULL,
                    PRIMARY KEY(`packageName`, `bucket`)
                )
                """.trimIndent()
            )

            st.execute("INSERT INTO `daily_stats` VALUES (20001, 7, 10, 0)")
            st.execute("INSERT INTO `daily_stats` VALUES (20002, 12, 10, 1)")
            st.execute("INSERT INTO `platform_counts` VALUES (20001, 'instagram', 4)")
            st.execute("INSERT INTO `platform_counts` VALUES (20001, 'youtube', 3)")
            st.execute("INSERT INTO `block_rules` VALUES (1, 'Daily reel limit', 'REEL_CAP', 'REELS_ONLY', 1, 0, 390, 127, 10)")
            st.execute("INSERT INTO `block_rules` VALUES (2, 'Study block', 'SCHEDULE', 'FULL_APPS', 1, 600, 720, 31, 10)")
            st.execute("INSERT INTO `bucketed_blocked_apps` VALUES ('com.instagram.android', 'STRICT_MODE', 'Instagram')")
            st.execute("INSERT INTO `bucketed_blocked_apps` VALUES ('com.instagram.android', 'SLEEP_WINDOW', 'Instagram')")
            st.execute("INSERT INTO `bucketed_blocked_apps` VALUES ('com.google.android.youtube', 'STRICT_MODE', 'YouTube')")
        }
    }

    @Test
    fun migration2To3_preservesAllRowsAndCreatesCompositeIndex() {
        assertEquals(2, BrainGuardDatabase.MIGRATION_2_3.startVersion)
        assertEquals(3, BrainGuardDatabase.MIGRATION_2_3.endVersion)

        withInMemoryDb { conn, supportDb ->
            createV2SchemaAndSeed(conn)

            BrainGuardDatabase.MIGRATION_2_3.migrate(supportDb)
            // Also verify idempotency on repeat invocation
            BrainGuardDatabase.MIGRATION_2_3.migrate(supportDb)

            conn.createStatement().use { st ->
                // 1. daily_stats preserved verbatim
                val dailyRows = mutableListOf<String>()
                st.executeQuery(
                    "SELECT epochDay, totalReels, dailyLimitSnapshot, usedFreeze FROM daily_stats ORDER BY epochDay"
                ).use { rs ->
                    while (rs.next()) {
                        dailyRows += "${rs.getLong(1)}:${rs.getInt(2)}:${rs.getInt(3)}:${rs.getInt(4)}"
                    }
                }
                assertEquals(listOf("20001:7:10:0", "20002:12:10:1"), dailyRows)

                // 2. platform_counts preserved verbatim
                val platformRows = mutableListOf<String>()
                st.executeQuery(
                    "SELECT epochDay, platformKey, count FROM platform_counts ORDER BY epochDay, platformKey"
                ).use { rs ->
                    while (rs.next()) {
                        platformRows += "${rs.getLong(1)}:${rs.getString(2)}:${rs.getInt(3)}"
                    }
                }
                assertEquals(listOf("20001:instagram:4", "20001:youtube:3"), platformRows)

                // 3. block_rules preserved verbatim
                val ruleRows = mutableListOf<String>()
                st.executeQuery(
                    "SELECT id, label, type, scope, enabled, startMinute, endMinute, daysMask, reelLimit FROM block_rules ORDER BY id"
                ).use { rs ->
                    while (rs.next()) {
                        ruleRows += "${rs.getLong(1)}:${rs.getString(2)}:${rs.getString(3)}:${rs.getString(4)}:${rs.getInt(5)}:${rs.getInt(6)}:${rs.getInt(7)}:${rs.getInt(8)}:${rs.getInt(9)}"
                    }
                }
                assertEquals(
                    listOf(
                        "1:Daily reel limit:REEL_CAP:REELS_ONLY:1:0:390:127:10",
                        "2:Study block:SCHEDULE:FULL_APPS:1:600:720:31:10"
                    ),
                    ruleRows
                )

                // 4. bucketed_blocked_apps preserved verbatim
                val appRows = mutableListOf<String>()
                st.executeQuery(
                    "SELECT packageName, bucket, appLabel FROM bucketed_blocked_apps ORDER BY bucket, appLabel"
                ).use { rs ->
                    while (rs.next()) {
                        appRows += "${rs.getString(1)}:${rs.getString(2)}:${rs.getString(3)}"
                    }
                }
                assertEquals(
                    listOf(
                        "com.instagram.android:SLEEP_WINDOW:Instagram",
                        "com.instagram.android:STRICT_MODE:Instagram",
                        "com.google.android.youtube:STRICT_MODE:YouTube"
                    ),
                    appRows
                )

                // 5. Composite index exists on (bucket, appLabel) and is non-unique
                var foundIndex = false
                var indexUnique = -1
                st.executeQuery("PRAGMA index_list(`bucketed_blocked_apps`)").use { rs ->
                    while (rs.next()) {
                        if (rs.getString("name") == "index_bucketed_blocked_apps_bucket_appLabel") {
                            foundIndex = true
                            indexUnique = rs.getInt("unique")
                        }
                    }
                }
                assertTrue("Expected index_bucketed_blocked_apps_bucket_appLabel to exist", foundIndex)
                assertEquals(0, indexUnique)

                val indexColumns = mutableListOf<Pair<Int, String>>()
                st.executeQuery("PRAGMA index_info(`index_bucketed_blocked_apps_bucket_appLabel`)").use { rs ->
                    while (rs.next()) {
                        indexColumns += rs.getInt("seqno") to rs.getString("name")
                    }
                }
                assertEquals(
                    listOf("bucket", "appLabel"),
                    indexColumns.sortedBy { it.first }.map { it.second }
                )
            }
        }
    }

    @Test
    fun exportedSchemaV3_matchesMigratedTablesAndIndices() {
        val schemaFile = listOf(
            File("schemas/com.brainguard.app.data.BrainGuardDatabase/3.json"),
            File("app/schemas/com.brainguard.app.data.BrainGuardDatabase/3.json")
        ).firstOrNull { it.exists() }
        assertTrue(
            "Expected exported Room schema at app/schemas/com.brainguard.app.data.BrainGuardDatabase/3.json",
            schemaFile != null
        )

        val root = JsonParser.parseString(schemaFile!!.readText()).asJsonObject
        val dbObj = root.getAsJsonObject("database")
        assertEquals(3, dbObj.get("version").asInt)

        val entitiesByTable = dbObj.getAsJsonArray("entities").associate { el ->
            val obj = el.asJsonObject
            obj.get("tableName").asString to obj
        }

        withInMemoryDb { conn, supportDb ->
            createV2SchemaAndSeed(conn)
            BrainGuardDatabase.MIGRATION_2_3.migrate(supportDb)

            for ((tableName, entityObj) in entitiesByTable) {
                val expectedIndices = entityObj.getAsJsonArray("indices").associate { idxEl ->
                    val idx = idxEl.asJsonObject
                    val name = idx.get("name").asString
                    val unique = idx.get("unique").asBoolean
                    val cols = idx.getAsJsonArray("columnNames").map { it.asString }
                    name to (unique to cols)
                }

                val actualIndices = mutableMapOf<String, Pair<Boolean, List<String>>>()
                conn.createStatement().use { st ->
                    val found = mutableListOf<Pair<String, Boolean>>()
                    st.executeQuery("PRAGMA index_list(`$tableName`)").use { rs ->
                        while (rs.next()) {
                            if (rs.getString("origin") == "c") {
                                found += rs.getString("name") to (rs.getInt("unique") == 1)
                            }
                        }
                    }
                    for ((idxName, isUnique) in found) {
                        val cols = mutableListOf<Pair<Int, String>>()
                        st.executeQuery("PRAGMA index_info(`$idxName`)").use { rs ->
                            while (rs.next()) {
                                cols += rs.getInt("seqno") to rs.getString("name")
                            }
                        }
                        actualIndices[idxName] = isUnique to cols.sortedBy { it.first }.map { it.second }
                    }
                }
                assertEquals("Indices mismatch for table $tableName", expectedIndices, actualIndices)
            }
        }
    }
}
