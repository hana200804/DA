package com.signa.app.data.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.signa.app.data.repository.SubmissionRepositoryImpl
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** Gửi hàng đợi đề xuất khi có mạng; lỗi tạm thời thì để WorkManager thử lại. */
class SubmissionSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun submissionRepository(): SubmissionRepositoryImpl
    }

    override suspend fun doWork(): Result {
        val repository = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java)
            .submissionRepository()
        return if (repository.sync()) Result.success() else Result.retry()
    }
}
