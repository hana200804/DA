package com.signa.app.data.local.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.signa.app.data.local.database.entity.SubmissionEntity
import com.signa.app.data.local.database.entity.SubmissionQueueItem
import kotlinx.coroutines.flow.Flow

internal const val SUBMISSION_QUEUE_LIMIT = 500

@Dao
abstract class SubmissionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insert(photo: SubmissionEntity)

    @Query("DELETE FROM submission_queue WHERE orderId IN (SELECT orderId FROM submission_queue ORDER BY orderId DESC LIMIT -1 OFFSET :limit)")
    abstract suspend fun trim(limit: Int)

    @Transaction
    open suspend fun enqueue(photo: SubmissionEntity) {
        insert(photo)
        trim(SUBMISSION_QUEUE_LIMIT)
    }

    @Query("SELECT * FROM submission_queue WHERE owner = :owner AND state = 'QUEUED' ORDER BY orderId LIMIT 1")
    abstract suspend fun next(owner: String): SubmissionEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM submission_queue WHERE owner = :owner AND state = 'QUEUED')")
    abstract suspend fun hasPending(owner: String): Boolean

    @Query("SELECT clientId, signTypeCode, capturedAt, state, error FROM submission_queue WHERE owner = :owner ORDER BY orderId DESC")
    abstract fun observe(owner: String): Flow<List<SubmissionQueueItem>>

    @Query("DELETE FROM submission_queue WHERE orderId = :orderId")
    abstract suspend fun remove(orderId: Long)

    @Query("UPDATE submission_queue SET state = 'FAILED', error = :message, jpeg = X'', metadataJson = '' WHERE orderId = :orderId")
    abstract suspend fun fail(orderId: Long, message: String)
}
