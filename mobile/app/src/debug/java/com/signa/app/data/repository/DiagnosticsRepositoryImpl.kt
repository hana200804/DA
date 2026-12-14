package com.signa.app.data.repository

import android.app.ActivityManager
import android.content.Context
import androidx.core.net.toUri
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import com.signa.app.BuildConfig
import com.signa.app.di.IoDispatcher
import com.signa.app.domain.model.diagnostics.Measurement
import com.signa.app.domain.model.location.DeviceLocation
import com.signa.app.domain.model.recognition.VisionFrame
import com.signa.app.domain.repository.DiagnosticResult
import com.signa.app.domain.repository.DiagnosticsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ViewModelScoped
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** One instance per screen/session; no submission repository or backend writes. */
@ViewModelScoped
class DiagnosticsRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val io: CoroutineDispatcher
) : DiagnosticsRepository {
    private var measurement = Measurement()
    private var rows = JSONArray()
    private var startedNs = 0L
    private var warmupNs = 0L
    private var startedAt = ""
    private var thermalStart: Int? = null
    private var backend = ""
    private var receivedFrames = 0
    private var rawDetectionCount = 0
    private val tracks = mutableSetOf<Long>()

    private fun thermal(): Int? = if (Build.VERSION.SDK_INT >= 29)
        context.getSystemService(PowerManager::class.java)?.currentThermalStatus else null

    override suspend fun deviceInformation(): String = withContext(io) { device().toString(2) }

    private fun device(): JSONObject {
        val memory = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(memory)
        return JSONObject().put("manufacturer", Build.MANUFACTURER).put("device", Build.MODEL)
            .put("soc", if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else Build.HARDWARE)
            .put("ramBytes", memory.totalMem).put("android", Build.VERSION.RELEASE).put("sdk", Build.VERSION.SDK_INT)
            .put("appVersion", BuildConfig.VERSION_NAME).put("commit", BuildConfig.SOURCE_REVISION)
            .put("model", JSONObject(context.assets.open("models/model.json").bufferedReader().use { it.readText() }))
            .put("tracker", JSONObject().put("iou", .3).put("hits", 3).put("window", 5).put("maxMisses", 10)
                .put("splitVoteThreshold", .6).put("voteWeight", "confidence * boxArea"))
    }

    @Synchronized override fun begin(warmupSeconds: Int) {
        measurement = Measurement(); rows = JSONArray(); tracks.clear(); receivedFrames = 0; rawDetectionCount = 0
        startedNs = SystemClock.elapsedRealtimeNanos(); warmupNs = warmupSeconds * 1_000_000_000L
        startedAt = Instant.now().toString(); thermalStart = thermal(); backend = ""
    }

    @Synchronized override fun record(frame: VisionFrame, location: DeviceLocation?) {
        val now = SystemClock.elapsedRealtimeNanos()
        receivedFrames++
        rawDetectionCount += frame.rawDetections.size
        backend = frame.runtime
        val included = now - startedNs >= warmupNs
        if (included) measurement.add(frame.timing, now)
        frame.detections.mapNotNullTo(tracks) { it.trackId }
        val timing = frame.timing
        val row = JSONObject().put("frame", receivedFrames).put("elapsedMs", (now - startedNs) / 1e6)
            .put("includedInMetrics", included).put("thermal", thermal())
            .put("preprocessNs", timing.preprocessNs).put("inferenceNs", timing.inferenceNs)
            .put("postprocessNs", timing.postprocessNs).put("trackerNs", timing.trackerNs)
            .put("rawDetections", detections(frame.rawDetections)).put("visibleDetections", detections(frame.detections))
        if (location != null) row.put("deviceObservationLocation", JSONObject()
            .put("lat", location.point.latitude).put("lng", location.point.longitude).put("accuracyMeters", location.accuracyMeters)
            .put("capturedAtEpochMillis", location.capturedAtEpochMillis).put("approximate", location.isApproximate)
            .put("ageMs", locationAgeSeconds(location) * 1000))
        rows.put(row)
    }

    private fun detections(items: List<com.signa.app.domain.model.recognition.VisionDetection>) = JSONArray().apply {
        items.forEach { item -> put(JSONObject().put("code", item.label.code).put("confidence", item.confidence)
            .put("trackId", item.trackId).put("box", JSONArray(listOf(item.box.left, item.box.top, item.box.right, item.box.bottom)))) }
    }

    @Synchronized override fun snapshot() = measurement.summary().copy(rawDetections = rawDetectionCount,
        confirmedTracks = tracks.size, runtime = backend)

    override fun locationAgeSeconds(location: DeviceLocation): Double =
        location.elapsedRealtimeNanos?.let { ((SystemClock.elapsedRealtimeNanos() - it) / 1e9).coerceAtLeast(0.0) }
            ?: ((System.currentTimeMillis() - location.capturedAtEpochMillis) / 1000.0).coerceAtLeast(0.0)

    override suspend fun finish(metadata: Map<String, String>): DiagnosticResult = withContext(io) {
        val device = device()
        synchronized(this@DiagnosticsRepositoryImpl) {
            val summary = snapshot()
            val json = JSONObject().put("schemaVersion", 1).put("startedAt", startedAt)
                .put("device", device).put("runtime", backend).put("warmupSeconds", warmupNs / 1e9)
                .put("thermalStart", thermalStart).put("thermalEnd", thermal())
                .put("receivedFrames", receivedFrames).put("measuredFrames", summary.frames)
                .put("elapsedSeconds", summary.elapsedSeconds).put("fps", summary.fps)
                .put("rawDetectionCount", rawDetectionCount).put("confirmedTrackIds", tracks.size).put("samples", rows)
                .put("latencyMs", JSONArray(summary.latency.map { JSONObject().put("p50", it.p50Ms).put("p95", it.p95Ms) }))
                .put("metadata", JSONObject(metadata))
            DiagnosticResult(summary, json.toString(2))
        }
    }

    override suspend fun export(document: String, content: String) = withContext(io) {
        checkNotNull(context.contentResolver.openOutputStream(document.toUri(), "wt")).bufferedWriter().use { it.write(content) }
    }
}
