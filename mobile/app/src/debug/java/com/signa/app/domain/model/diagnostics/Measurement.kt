package com.signa.app.domain.model.diagnostics

import com.signa.app.domain.model.recognition.FrameTiming
import kotlin.math.ceil

data class Latency(val p50Ms: Double, val p95Ms: Double)

data class MeasurementSummary(
    val frames: Int,
    val elapsedSeconds: Double,
    val fps: Double,
    val latency: List<Latency>,
    val rawDetections: Int = 0,
    val confirmedTracks: Int = 0,
    val runtime: String = ""
)

/** Pure aggregation: wall time includes camera delivery gaps or video decoding, as appropriate. */
class Measurement {
    private val samples = mutableListOf<FrameTiming>()
    private var startedNs: Long? = null
    private var endedNs = 0L

    fun add(timing: FrameTiming, nowNs: Long) {
        if (startedNs == null) startedNs = nowNs - timing.totalNs
        endedNs = nowNs
        samples += timing
    }

    fun summary(): MeasurementSummary {
        val elapsed = (endedNs - (startedNs ?: endedNs)).coerceAtLeast(0) / 1e9
        fun stage(select: (FrameTiming) -> Long): Latency {
            val sorted = samples.map(select).sorted()
            fun percentile(q: Double) = if (sorted.isEmpty()) 0.0 else sorted[ceil(q * sorted.size).toInt() - 1] / 1e6
            return Latency(percentile(.5), percentile(.95))
        }
        return MeasurementSummary(samples.size, elapsed, if (elapsed > 0) samples.size / elapsed else 0.0,
            listOf(stage { it.preprocessNs }, stage { it.inferenceNs }, stage { it.postprocessNs },
                stage { it.trackerNs }, stage { it.totalNs }))
    }
}
