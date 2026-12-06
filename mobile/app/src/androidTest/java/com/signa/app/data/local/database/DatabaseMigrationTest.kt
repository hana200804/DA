package com.signa.app.data.local.database

import android.database.sqlite.SQLiteDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.signa.app.di.buildSignaDatabase
import java.io.File
import java.util.UUID
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    @get:Rule val helper = MigrationTestHelper(instrumentation, SignaDatabase::class.java, emptyList(), FrameworkSQLiteOpenHelperFactory())

    private val context = instrumentation.targetContext
    private val fixtureDir = File(context.cacheDir, "queue-migration-${UUID.randomUUID()}").apply { mkdirs() }
    private val target = fixtureDir.resolve(SignaDatabase.NAME).path
    private val source = fixtureDir.resolve("signa-photo-queue.db")

    @After fun cleanup() {
        context.deleteDatabase(DATABASE)
        fixtureDir.deleteRecursively()
    }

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

    @Test fun upgradingFromMainPreservesBothQueuesAndKeepsSession() {
        writeQueue(source, "photo_queue", "00000000-0000-0000-0000-000000000001", "REMOTE:u", "QUEUED", null)
        writeQueue(source, "photo_queue", "00000000-0000-0000-0000-000000000002", "REMOTE:v", "FAILED", "error")
        val interim = fixtureDir.resolve("submission.db")
        writeQueue(interim, "submission_queue", "00000000-0000-0000-0000-000000000001", "REMOTE:u", "QUEUED", null)
        writeQueue(interim, "submission_queue", "00000000-0000-0000-0000-000000000003", "REMOTE:v", "RECEIVED", null)
        helper.createDatabase(target, 2).use {
            it.execSQL("INSERT INTO current_session (slot, userId, tokenHash, source, encryptedPayload) VALUES (0, ?, ?, ?, ?)",
                arrayOf("u", "hash", "REMOTE", "payload"))
        }

        repeat(2) {
            buildSignaDatabase(context, target).use { room ->
                val db = room.openHelper.writableDatabase
                db.query(
                    "SELECT clientId, owner, signTypeCode, capturedAt, metadataJson, jpeg, state, error " +
                        "FROM submission_queue ORDER BY orderId"
                ).use { rows ->
                    assertEquals(3, rows.count)
                    for (number in 1..3) {
                        assertTrue(rows.moveToNext())
                        assertEquals("00000000-0000-0000-0000-00000000000$number", rows.getString(0))
                        assertEquals(if (number == 1) "REMOTE:u" else "REMOTE:v", rows.getString(1))
                        assertEquals("P.127_50", rows.getString(2))
                        assertEquals("2026-01-01T00:00:00Z", rows.getString(3))
                        assertEquals("{\"lat\":21}", rows.getString(4))
                        assertArrayEquals(byteArrayOf(1, 2), rows.getBlob(5))
                        assertEquals(listOf("QUEUED", "FAILED", "RECEIVED")[number - 1], rows.getString(6))
                        assertEquals(if (number == 2) "error" else null, rows.getString(7))
                    }
                }
                db.query("SELECT userId FROM current_session").use { rows ->
                    assertTrue(rows.moveToFirst())
                    assertEquals("u", rows.getString(0))
                }
                assertFalse(source.exists())
                assertFalse(interim.exists())
            }
        }
    }

    @Test fun failedCopyRollsBackAndKeepsSourceForNextOpen() {
        writeQueue(source, "photo_queue", "first", "REMOTE:u", "QUEUED", null)
        writeQueue(source, "photo_queue", "second", "REMOTE:u", "QUEUED", null)
        helper.createDatabase(target, 4).use {
            it.execSQL(
                "CREATE TRIGGER reject_second BEFORE INSERT ON submission_queue " +
                    "WHEN NEW.clientId = 'second' BEGIN SELECT RAISE(ABORT, 'test copy failure'); END"
            )
        }

        buildSignaDatabase(context, target).use { room ->
            val db = room.openHelper.writableDatabase
            db.query("SELECT clientId FROM submission_queue").use { assertEquals(0, it.count) }
            db.query("SELECT name FROM imported_queue").use { assertEquals(0, it.count) }
            assertTrue(source.exists())
            SQLiteDatabase.openDatabase(source.path, null, SQLiteDatabase.OPEN_READONLY).use { legacy ->
                legacy.rawQuery("SELECT clientId FROM photo_queue", null).use { assertEquals(2, it.count) }
            }
            db.execSQL("DROP TRIGGER reject_second")
        }

        buildSignaDatabase(context, target).use { room ->
            room.openHelper.writableDatabase.query("SELECT clientId FROM submission_queue ORDER BY orderId").use {
                assertEquals(2, it.count)
                assertTrue(it.moveToNext())
                assertEquals("first", it.getString(0))
                assertTrue(it.moveToNext())
                assertEquals("second", it.getString(0))
            }
            assertFalse(source.exists())
        }
    }

    @Test fun migrationWithoutLegacyFilesCreatesEmptyTables() {
        helper.createDatabase(target, 3).close()
        buildSignaDatabase(context, target).use { room ->
            room.openHelper.writableDatabase.query("SELECT clientId FROM submission_queue").use {
                assertEquals(0, it.count)
            }
        }
    }

    private fun writeQueue(file: File, table: String, id: String, owner: String, state: String, error: String?) {
        SQLiteDatabase.openOrCreateDatabase(file, null).use { legacy ->
            legacy.execSQL(
                "CREATE TABLE IF NOT EXISTS $table (orderId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "clientId TEXT NOT NULL, owner TEXT NOT NULL, signTypeCode TEXT NOT NULL, capturedAt TEXT NOT NULL, " +
                    "metadataJson TEXT NOT NULL, jpeg BLOB NOT NULL, state TEXT NOT NULL, error TEXT)"
            )
            legacy.execSQL(
                "INSERT INTO $table (clientId, owner, signTypeCode, capturedAt, metadataJson, jpeg, state, error) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf(id, owner, "P.127_50", "2026-01-01T00:00:00Z", "{\"lat\":21}", byteArrayOf(1, 2), state, error)
            )
        }
    }

    private companion object { const val DATABASE = "map-migration-test.db" }
}
