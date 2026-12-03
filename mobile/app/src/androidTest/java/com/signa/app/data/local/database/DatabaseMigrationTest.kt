package com.signa.app.data.local.database

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    @get:Rule val helper = MigrationTestHelper(instrumentation, SignaDatabase::class.java, emptyList(), FrameworkSQLiteOpenHelperFactory())

    @After fun cleanup() { instrumentation.targetContext.deleteDatabase(DATABASE) }

    @Test fun migrationPreservesCachedContentAndAddsNullableCoordinates() {
        helper.createDatabase(DATABASE, 1).apply {
            execSQL("INSERT INTO traffic_signs (id, code, name, meaning, locationName, speedLimitKmh) VALUES ('legacy', 'P.127_50', 'Saved sign', 'Saved meaning', 'Saved location', 50)")
            close()
        }
        helper.runMigrationsAndValidate(DATABASE, 2, true, MIGRATION_1_2).use { migrated ->
            migrated.query("SELECT name, latitude, longitude FROM traffic_signs WHERE id = 'legacy'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Saved sign", cursor.getString(0))
                assertTrue(cursor.isNull(1))
                assertTrue(cursor.isNull(2))
            }
        }
    }
    @Test fun migrationDropsFakeOnlyTablesAndKeepsBackendSession() {
        helper.createDatabase(DATABASE, 2).apply {
            execSQL("INSERT INTO current_session (slot, userId, tokenHash, source, encryptedPayload) VALUES (0, 'u', 'hash', 'REMOTE', 'payload')")
            close()
        }
        helper.runMigrationsAndValidate(DATABASE, 3, true, MIGRATION_2_3).use { migrated ->
            migrated.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name IN ('traffic_signs', 'fake_accounts', 'password_resets')").use { cursor ->
                assertEquals(0, cursor.count)
            }
            migrated.query("SELECT userId FROM current_session").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("u", cursor.getString(0))
            }
        }
    }

    @Test fun migrationRemovesLegacyFakeSession() {
        helper.createDatabase(DATABASE, 2).apply {
            execSQL("INSERT INTO current_session (slot, userId, tokenHash, source, encryptedPayload) VALUES (0, 'u', 'hash', 'FAKE', 'payload')")
            close()
        }
        helper.runMigrationsAndValidate(DATABASE, 3, true, MIGRATION_2_3).use { migrated ->
            migrated.query("SELECT COUNT(*) FROM current_session").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    private companion object { const val DATABASE = "map-migration-test.db" }
}
