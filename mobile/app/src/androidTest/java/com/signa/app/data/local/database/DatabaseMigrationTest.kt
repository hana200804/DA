package com.signa.app.data.local.database

import android.database.sqlite.SQLiteDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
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

    @Test fun migrationMergesLegacyQueueAndKeepsSession() {
        val directory = File(instrumentation.targetContext.cacheDir, "legacy-db").apply { deleteRecursively(); mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(File(directory, "submission.db"), null).use { legacy ->
            legacy.execSQL(
                "CREATE TABLE submission_queue (orderId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, clientId TEXT NOT NULL, " +
                    "owner TEXT NOT NULL, signTypeCode TEXT NOT NULL, capturedAt TEXT NOT NULL, metadataJson TEXT NOT NULL, " +
                    "jpeg BLOB NOT NULL, state TEXT NOT NULL, error TEXT)"
            )
            legacy.execSQL(
                "INSERT INTO submission_queue (clientId, owner, signTypeCode, capturedAt, metadataJson, jpeg, state) " +
                    "VALUES ('c1', 'REMOTE:u', 'P.127_50', '2026-01-01T00:00:00Z', '{}', X'0102', 'QUEUED')"
            )
        }
        helper.createDatabase(DATABASE, 3).apply {
            execSQL("INSERT INTO current_session (slot, userId, tokenHash, source, encryptedPayload) VALUES (0, 'u', 'hash', 'REMOTE', 'payload')")
            close()
        }
        helper.runMigrationsAndValidate(DATABASE, 4, true, Migration3To4(directory)).use { migrated ->
            migrated.query("SELECT clientId, owner, jpeg, state FROM submission_queue").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("c1", cursor.getString(0))
                assertEquals("REMOTE:u", cursor.getString(1))
                assertArrayEquals(byteArrayOf(1, 2), cursor.getBlob(2))
                assertEquals("QUEUED", cursor.getString(3))
            }
            migrated.query("SELECT COUNT(*) FROM current_session").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
        }
        directory.deleteRecursively()
    }

    @Test fun migrationWithoutLegacyFilesCreatesEmptyTables() {
        helper.createDatabase(DATABASE, 3).close()
        helper.runMigrationsAndValidate(DATABASE, 4, true, Migration3To4(null)).use { migrated ->
            migrated.query("SELECT COUNT(*) FROM submission_queue").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    private companion object { const val DATABASE = "map-migration-test.db" }
}
