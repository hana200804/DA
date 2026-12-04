package com.signa.app.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.signa.app.data.local.database.dao.SubmissionDao
import com.signa.app.data.local.database.entity.SubmissionEntity
import com.signa.app.data.local.session.SessionManager
import com.signa.app.data.mapper.toDomain
import com.signa.app.data.mapper.toDto
import com.signa.app.data.remote.signa.api.SubmissionApi
import com.signa.app.data.remote.signa.api.SubmissionOwner
import com.signa.app.data.remote.signa.api.upload
import com.signa.app.data.remote.signa.error.ApiException
import com.signa.app.data.remote.signa.error.apiCall
import com.signa.app.data.worker.SubmissionSyncWorker
import com.signa.app.di.ApplicationScope
import com.signa.app.domain.model.auth.Session
import com.signa.app.domain.model.recognition.SignSighting
import com.signa.app.domain.model.submission.MAX_CROP_BYTES
import com.signa.app.domain.model.submission.Submission
import com.signa.app.domain.model.submission.SubmissionFailure
import com.signa.app.domain.model.submission.SubmissionSource
import com.signa.app.domain.repository.SettingsRepository
import com.signa.app.domain.repository.SubmissionRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

/**
 * Đề xuất mới vào hàng đợi Room rồi [SubmissionSyncWorker] gửi khi có mạng;
 * danh sách đã gửi đọc trực tiếp từ backend.
 */
@Singleton
class SubmissionRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dao: SubmissionDao,
    private val workManager: WorkManager,
    private val api: SubmissionApi,
    private val json: Json,
    private val settings: SettingsRepository,
    private val sessions: SessionManager,
    @param:ApplicationScope private val scope: CoroutineScope
) : SubmissionRepository {
    private val started = AtomicBoolean()
    private val syncLock = Mutex()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun startSync() {
        if (!started.compareAndSet(false, true)) return
        LEGACY_WORK.forEach(workManager::cancelUniqueWork)
        val recovery = PeriodicWorkRequestBuilder<SubmissionSyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints(wifiOnly = false))
            .setInitialDelay(15, TimeUnit.MINUTES)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniquePeriodicWork(RECOVERY_WORK, ExistingPeriodicWorkPolicy.KEEP, recovery)
        scope.launch {
            sessions.session.flatMapLatest { session ->
                settings.settingsFor(session).map { preferences ->
                    session?.takeIf { preferences.contributionEnabled }?.accountKey to preferences.wifiOnly
                }
            }.distinctUntilChanged().collect { (owner, wifiOnly) ->
                if (owner != null && dao.hasPending(owner)) schedule(wifiOnly, ExistingWorkPolicy.REPLACE)
            }
        }
    }

    override fun observeQueue(session: Session) =
        dao.observe(session.accountKey).map { items -> items.map { it.toDomain() } }

    override suspend fun enqueue(session: Session, submission: Submission, jpeg: ByteArray) {
        require(jpeg.isNotEmpty() && jpeg.size <= MAX_CROP_BYTES)
        val preferences = settings.settingsFor(session).first()
        require(sessions.current?.accountKey == session.accountKey)
        require(preferences.contributionEnabled)
        val metadata = submission.toDto()
        dao.enqueue(SubmissionEntity(
            clientId = metadata.clientId,
            owner = session.accountKey,
            signTypeCode = metadata.signTypeCode,
            capturedAt = metadata.capturedAt,
            metadataJson = json.encodeToString(metadata),
            jpeg = jpeg
        ))
        schedule(preferences.wifiOnly, ExistingWorkPolicy.APPEND_OR_REPLACE)
    }

    override suspend fun enqueueSighting(sighting: SignSighting) {
        val (owner, geo, capturedAt) = sighting.context
        val submission = Submission(
            clientId = UUID.randomUUID().toString(),
            signTypeCode = sighting.label.code,
            confidence = sighting.confidence,
            position = geo.point,
            headingDeg = geo.headingDeg,
            source = SubmissionSource.CAMERA,
            flags = if (sighting.splitVote) listOf(SPLIT_VOTE_FLAG) else emptyList(),
            model = sighting.model,
            capturedAt = capturedAt.toString()
        )
        enqueue(owner, submission, sighting.jpeg)
    }

    override suspend fun submitted(userId: String, page: Int, size: Int) =
        api.list(SubmissionOwner(userId), page, size).toDomain()

    /** Gửi lần lượt các đề xuất của phiên hiện tại; trả về false khi cần WorkManager thử lại. */
    internal suspend fun sync(): Boolean = syncLock.withLock {
        val session = sessions.session.first() ?: return@withLock true
        while (true) {
            val photo = dao.next(session.accountKey) ?: break
            val preferences = settings.settingsFor(session).first()
            if (!preferences.contributionEnabled || sessions.current?.accountKey != session.accountKey) break
            if (preferences.wifiOnly && !isWifiConnected()) return@withLock false

            try {
                apiCall(json) { api.upload(SubmissionOwner(session.user.id), photo.metadataJson, photo.jpeg) }
                dao.remove(photo.orderId)
            } catch (failure: ApiException) {
                if (failure.status !in PERMANENT_REJECTIONS) return@withLock false
                dao.fail(photo.orderId, SubmissionFailure.REJECTED.name)
            } catch (_: IOException) {
                return@withLock false
            } catch (_: IllegalArgumentException) {
                dao.fail(photo.orderId, SubmissionFailure.INVALID.name)
            } catch (_: IllegalStateException) {
                return@withLock false
            }
        }
        true
    }

    private fun schedule(wifiOnly: Boolean, policy: ExistingWorkPolicy) {
        val work = OneTimeWorkRequestBuilder<SubmissionSyncWorker>()
            .setConstraints(constraints(wifiOnly))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork(SYNC_WORK, policy, work)
    }

    private fun constraints(wifiOnly: Boolean): Constraints {
        val builder = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED)
        if (wifiOnly) {
            val network = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .build()
            builder.setRequiredNetworkRequest(network, NetworkType.CONNECTED)
        }
        return builder.build()
    }

    private fun isWifiConnected(): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
        return manager.getNetworkCapabilities(manager.activeNetwork)
            ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }

    private companion object {
        const val SYNC_WORK = "signa-submission-sync"
        const val RECOVERY_WORK = "signa-submission-sync-recovery"
        const val SPLIT_VOTE_FLAG = "SPLIT_VOTE"

        /** Mã HTTP gửi lại cũng không khác; 401 và 5xx thì để WorkManager thử lại. */
        val PERMANENT_REJECTIONS = setOf(400, 403, 404, 413, 415, 422)

        /** Tên công việc của bản trước, trỏ tới lớp worker cũ đã đổi tên. */
        val LEGACY_WORK = listOf("signa-photo-submissions", "signa-photo-submissions-recovery")
    }
}
