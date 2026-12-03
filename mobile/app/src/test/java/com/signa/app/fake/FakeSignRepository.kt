package com.signa.app.fake

import com.signa.app.domain.model.map.MapViewport
import com.signa.app.domain.model.map.VisibleSigns
import com.signa.app.domain.model.report.Report
import com.signa.app.domain.model.report.ReportDraft
import com.signa.app.domain.model.report.ReportPage
import com.signa.app.domain.model.report.ReportPhoto
import com.signa.app.domain.model.report.ReportReceipt
import com.signa.app.domain.model.report.ReportStatus
import com.signa.app.domain.model.sign.Sign
import com.signa.app.domain.model.sign.SignDetail
import com.signa.app.domain.model.sign.SignError
import com.signa.app.domain.model.sign.SignException
import com.signa.app.domain.model.sign.SignRating
import com.signa.app.domain.repository.ReportRepository
import com.signa.app.domain.repository.SignRepository
import java.io.IOException
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal const val PROHIBITORY = "PROHIBITORY"

private const val PAGE_SIZE = 20

class FakeSignRepository(private val currentUser: () -> String? = { "sample-user" }) : SignRepository, ReportRepository {
    private val mutex = Mutex()
    private val ratingsBySign = mutableMapOf<String, MutableMap<String, SignRating>>()
    private val reportsByUser = mutableMapOf<String, MutableList<Report>>()
    private val updatedAt = Instant.now().toString()

    override suspend fun visible(viewport: MapViewport, categories: Set<String>, signTypeCodes: Set<String>) =
        VisibleSigns(TestSigns.speedLimits.filter { sign ->
            val point = requireNotNull(sign.position)
            val inLongitude = if (viewport.west < viewport.east) point.longitude in viewport.west..viewport.east
                else point.longitude >= viewport.west || point.longitude <= viewport.east
            inLongitude && point.latitude in viewport.south..viewport.north &&
                (categories.isEmpty() || PROHIBITORY in categories) &&
                (signTypeCodes.isEmpty() || sign.code in signTypeCodes)
        }.map { Sign(it.id, it.code, PROHIBITORY, it.position, status = "APPROVED", confidence = 0.85) })

    override suspend fun detail(id: String): SignDetail = mutex.withLock {
        val sign = requireSampleSign(id)
        val ratings = ratingsBySign[id].orEmpty()
        SignDetail(
            id, sign.code, PROHIBITORY, sign.position, status = "APPROVED", confidence = 0.85,
            confirmCount = ratings.values.count { it == SignRating.CONFIRM },
            denyCount = ratings.values.count { it == SignRating.DENY },
            updatedAt = updatedAt, myRating = currentUser()?.let(ratings::get)
        )
    }

    override suspend fun rate(id: String, rating: SignRating) = mutex.withLock {
        requireSampleSign(id)
        ratingsBySign.getOrPut(id) { mutableMapOf() }[requireUser()] = rating
    }

    override suspend fun report(signId: String, report: ReportDraft, photo: ReportPhoto?): ReportReceipt =
        mutex.withLock {
            requireSampleSign(signId)
            val reports = reportsByUser.getOrPut(requireUser()) { mutableListOf() }
            if (reports.any { it.signId == signId && it.status == ReportStatus.PENDING }) {
                throw SignException(SignError.CONFLICT)
            }
            val saved = Report(UUID.randomUUID().toString(), signId, report.reason, report.description,
                ReportStatus.PENDING, createdAt = Instant.now().toString())
            reports.add(0, saved)
            ReportReceipt(saved.id, saved.status)
        }

    override suspend fun myReports(page: Int) = mutex.withLock {
        val reports = reportsByUser[requireUser()].orEmpty()
        ReportPage(reports.drop(page * PAGE_SIZE).take(PAGE_SIZE), page, PAGE_SIZE, reports.size.toLong())
    }

    private fun requireUser() = currentUser() ?: throw IOException("Chưa đăng nhập")

    private fun requireSampleSign(id: String) = TestSigns.speedLimits
        .firstOrNull { it.id == id } ?: throw IOException("Không tìm thấy biển báo")
}
