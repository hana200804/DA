package com.signa.app.data.local.database

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.room.RoomDatabase
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File

/** Nhập sau khi Room tạo hoặc nâng schema, kể cả khi signa.db đã ở phiên bản hiện hành. */
internal class LegacyQueueImport(private val directory: File) : RoomDatabase.Callback() {
    override fun onOpen(db: SupportSQLiteDatabase) {
        importQueue(db, "signa-photo-queue.db", "photo_queue")
        importQueue(db, "submission.db", "submission_queue")
        val catalog = directory.resolve("sign-catalog.db")
        if (catalog.exists()) SQLiteDatabase.deleteDatabase(catalog)
    }

    private fun importQueue(target: SupportSQLiteDatabase, name: String, table: String) {
        val file = directory.resolve(name)
        if (!file.exists()) return
        try {
            target.beginTransaction()
            try {
                val alreadyImported = target.query(
                    SimpleSQLiteQuery("SELECT 1 FROM imported_queue WHERE name = ?", arrayOf(name))
                ).use { it.moveToFirst() }
                if (!alreadyImported && file.exists()) {
                    copyQueue(file, table, target)
                    target.execSQL("INSERT INTO imported_queue (name) VALUES (?)", arrayOf(name))
                }
                target.setTransactionSuccessful()
            } finally {
                target.endTransaction()
            }
        } catch (failure: SQLiteException) {
            Log.w("SignaDatabase", "Không chép được hàng đợi cũ ${file.name}", failure)
            return
        }
        SQLiteDatabase.deleteDatabase(file)
    }

    private fun copyQueue(file: File, table: String, target: SupportSQLiteDatabase) {
        // Giữ cả tệp lỗi. Trình xử lý mặc định của SQLite có thể xoá DB bị hỏng.
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY) {}.use { source ->
            source.rawQuery(
                "SELECT clientId, owner, signTypeCode, capturedAt, metadataJson, jpeg, state, error " +
                    "FROM $table ORDER BY orderId", null
            ).use { row ->
                while (row.moveToNext()) {
                    val clientId = row.getString(0)
                    target.execSQL(
                        "INSERT INTO submission_queue " +
                            "(clientId, owner, signTypeCode, capturedAt, metadataJson, jpeg, state, error) " +
                            "SELECT ?, ?, ?, ?, ?, ?, ?, ? " +
                            "WHERE NOT EXISTS (SELECT 1 FROM submission_queue WHERE clientId = ?)",
                        arrayOf(
                            clientId, row.getString(1), row.getString(2), row.getString(3), row.getString(4),
                            row.getBlob(5), row.getString(6), row.getString(7), clientId
                        )
                    )
                }
            }
        }
    }
}
