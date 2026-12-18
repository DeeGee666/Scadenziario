package com.example

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppDatabaseMigrationTest {

    private val testDbName = "migration-test-scadenze"

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    fun `migrate 1 to 2 preserves existing entries and applies default columns`() {
        helper.createDatabase(testDbName, 1).apply {
            execSQL(
                """
                INSERT INTO scadenze (id, nome, categoria, data_iso)
                VALUES (1, 'Passaporto di Marco', 'Documenti', '2027-05-14')
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO scadenze (id, nome, categoria, data_iso)
                VALUES (2, 'Revisione Panda', 'Auto', '2026-12-20')
                """.trimIndent(),
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(
            testDbName,
            2,
            true,
            AppDatabase.MIGRATION_1_2,
        )

        migratedDb.query("SELECT id, nome, categoria, data_iso, note, ricorrenza, promemoria FROM scadenze ORDER BY id ASC")
            .use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1L, cursor.getLong(0))
                assertEquals("Passaporto di Marco", cursor.getString(1))
                assertEquals("Documenti", cursor.getString(2))
                assertEquals("2027-05-14", cursor.getString(3))
                assertEquals("", cursor.getString(4))
                assertEquals("MAI", cursor.getString(5))
                assertEquals("7", cursor.getString(6))

                assertTrue(cursor.moveToNext())
                assertEquals(2L, cursor.getLong(0))
                assertEquals("Revisione Panda", cursor.getString(1))
                assertEquals("Auto", cursor.getString(2))
                assertEquals("2026-12-20", cursor.getString(3))
                assertEquals("", cursor.getString(4))
                assertEquals("MAI", cursor.getString(5))
                assertEquals("7", cursor.getString(6))
            }
        migratedDb.close()
    }

    @Test
    fun `migrate 2 to 3 preserves existing entries and sets nullable calendar columns to null`() {
        val dbV2Name = "migration-test-scadenze-v2-v3"
        helper.createDatabase(dbV2Name, 2).apply {
            execSQL(
                """
                INSERT INTO scadenze (id, nome, categoria, data_iso, note, ricorrenza, promemoria)
                VALUES (1, 'Passaporto di Marco', 'Documenti', '2027-05-14', 'Portare foto', 'ANNUALE', '30,7,1')
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO scadenze (id, nome, categoria, data_iso, note, ricorrenza, promemoria)
                VALUES (2, 'Revisione Panda', 'Auto', '2026-12-20', '', 'BIENNALE', '7')
                """.trimIndent(),
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(
            dbV2Name,
            3,
            true,
            AppDatabase.MIGRATION_2_3,
        )

        migratedDb.query(
            "SELECT id, nome, categoria, data_iso, note, ricorrenza, promemoria, calendar_event_id, calendar_id FROM scadenze ORDER BY id ASC",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1L, cursor.getLong(0))
            assertEquals("Passaporto di Marco", cursor.getString(1))
            assertEquals("Documenti", cursor.getString(2))
            assertEquals("2027-05-14", cursor.getString(3))
            assertEquals("Portare foto", cursor.getString(4))
            assertEquals("ANNUALE", cursor.getString(5))
            assertEquals("30,7,1", cursor.getString(6))
            assertTrue(cursor.isNull(7))
            assertTrue(cursor.isNull(8))

            assertTrue(cursor.moveToNext())
            assertEquals(2L, cursor.getLong(0))
            assertEquals("Revisione Panda", cursor.getString(1))
            assertEquals("Auto", cursor.getString(2))
            assertEquals("2026-12-20", cursor.getString(3))
            assertEquals("", cursor.getString(4))
            assertEquals("BIENNALE", cursor.getString(5))
            assertEquals("7", cursor.getString(6))
            assertTrue(cursor.isNull(7))
            assertTrue(cursor.isNull(8))
        }
        migratedDb.close()
    }
}
