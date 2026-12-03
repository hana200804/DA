package com.signa.app.data.local.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "submission_queue", indices = [Index(value = ["clientId"], unique = true), Index("owner")])
data class SubmissionEntity(
    @PrimaryKey(autoGenerate = true) val orderId: Long = 0,
    val clientId: String,
    val owner: String,
    val signTypeCode: String,
    val capturedAt: String,
    val metadataJson: String,
    val jpeg: ByteArray,
    val state: String = "QUEUED",
    val error: String? = null
)

/** Trạng thái một đề xuất trong hàng đợi, không kèm ảnh để danh sách nhẹ. */
data class SubmissionQueueItem(
    val clientId: String,
    val signTypeCode: String,
    val capturedAt: String,
    val state: String,
    val error: String?
)
