package com.signa.app.vision.analyzer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.view.TransformExperimental
import androidx.camera.view.transform.ImageProxyTransformFactory
import androidx.camera.view.transform.OutputTransform
import androidx.core.content.ContextCompat
import com.signa.app.BuildConfig
import com.signa.app.domain.model.recognition.CaptureSource
import com.signa.app.domain.model.recognition.RecognitionModel
import com.signa.app.domain.model.recognition.SignSighting
import com.signa.app.domain.model.recognition.VisionFrame
import com.signa.app.vision.detector.ModelHashException
import com.signa.app.vision.detector.SignDetector
import com.signa.app.vision.geo.ObservationLocator
import com.signa.app.vision.tracker.FinishedTrack
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

@androidx.annotation.OptIn(TransformExperimental::class)
internal class FrameAnalyzer(
    context: Context,
    private val captureSource: () -> CaptureSource?,
    private val onSighting: (SignSighting) -> Unit,
    private val onFrame: (VisionFrame, OutputTransform) -> Unit,
    private val onError: (checksumError: Boolean) -> Unit,
    private val onAnalyzedFrame: (VisionFrame) -> Unit = {}
) : ImageAnalysis.Analyzer, AutoCloseable {
    private val main = ContextCompat.getMainExecutor(context)
    private val assets = context.assets
    private val power = context.getSystemService(PowerManager::class.java)
    private val closed = AtomicBoolean()
    private val latestFrame = AtomicReference<Pair<VisionFrame, OutputTransform>?>(null)
    val worker = Executors.newSingleThreadExecutor()
    private val transforms = ImageProxyTransformFactory().apply { isUsingRotationDegrees = true }
    private var pipeline: VisionPipeline? = null
    private var sourceGeometry: Triple<Int, Int, Int>? = null
    private var failed = false
    private var skipNextHotFrame = false
    private var measuredFrames = 0
    private var preprocessNs = 0L
    private var inferenceNs = 0L

    override fun analyze(image: ImageProxy) {
        val started = SystemClock.elapsedRealtimeNanos()
        var bitmap: Bitmap? = null
        var oriented: Bitmap? = null
        var normalized: Bitmap? = null
        try {
            if (closed.get() || failed || shouldSkip()) return
            val transform = transforms.getOutputTransform(image)
            val capture = captureSource()?.let { ObservationLocator.capture(it, started) }
            bitmap = image.toBitmap()
            oriented = bitmap.rotate(image.imageInfo.rotationDegrees)
            val geometry = Triple(oriented.width, oriented.height, image.imageInfo.rotationDegrees)
            val prepared = FrameNormalizer.normalize(oriented)
            normalized = prepared.bitmap
            val active = pipeline ?: VisionPipeline(SignDetector.load(assets), ::emitSighting).also { pipeline = it }
            if (sourceGeometry != null && sourceGeometry != geometry) active.finishTracks()
            sourceGeometry = geometry
            val frame = active.process(prepared.bitmap, capture, started)
            // Overlay CameraX vẫn dùng hệ tọa độ ảnh đã xoay trước chuẩn hóa.
            val result = frame.copy(detections = frame.detections.map { detection ->
                detection.copy(box = prepared.transform.toOriginal(detection.box))
            }.filter { it.box.width > 0 && it.box.height > 0 })
            onAnalyzedFrame(result)
            if (BuildConfig.DEBUG) logTimings(image.width, image.height, result)
            if (latestFrame.getAndSet(result to transform) == null) {
                main.execute {
                    val frame = latestFrame.getAndSet(null)
                    if (!closed.get() && frame != null) onFrame(frame.first, frame.second)
                }
            }
        } catch (failure: Exception) {
            fail(failure)
        } catch (failure: LinkageError) {
            fail(failure)
        } finally {
            if (normalized !== oriented) normalized?.recycle()
            if (oriented !== bitmap && oriented?.isRecycled == false) oriented.recycle()
            if (bitmap?.isRecycled == false) bitmap.recycle()
            image.close()
        }
    }

    private fun logTimings(width: Int, height: Int, frame: VisionFrame) {
        // Khung đầu gồm thời gian nạp mô hình.
        if (frame.fps == 0f) return
        preprocessNs += frame.timing.preprocessNs
        inferenceNs += frame.timing.inferenceNs
        measuredFrames++
        if (measuredFrames < TIMING_BATCH_SIZE) return

        val divisor = measuredFrames * 1e6
        Log.d("SignaVision", "analysis=${width}x$height normalized=640x480 preprocessRuntime=CPU fps=${frame.fps} frames=$measuredFrames " +
            "preprocessMs=${preprocessNs / divisor} inferenceMs=${inferenceNs / divisor}")
        measuredFrames = 0
        preprocessNs = 0L
        inferenceNs = 0L
    }

    private fun emitSighting(model: RecognitionModel, track: FinishedTrack<TrackEvidence>) {
        val evidence = track.evidence ?: return
        onSighting(SignSighting(model, track.label, track.confidence, track.splitVote, evidence.context, evidence.jpeg))
    }

    private fun shouldSkip(): Boolean {
        val hot = Build.VERSION.SDK_INT >= 29 &&
            (power?.currentThermalStatus ?: 0) >= PowerManager.THERMAL_STATUS_MODERATE
        val skip = hot && skipNextHotFrame
        skipNextHotFrame = hot && !skipNextHotFrame
        return skip
    }

    private fun fail(failure: Throwable) {
        failed = true
        Log.e("SignaVision", "Không thể phân tích khung camera", failure)
        main.execute { if (!closed.get()) onError(failure is ModelHashException) }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        worker.execute { pipeline?.close() }
        worker.shutdown()
    }

    private companion object { const val TIMING_BATCH_SIZE = 60 }
}

internal fun Bitmap.rotate(degrees: Int): Bitmap = if (degrees == 0) this else
    Bitmap.createBitmap(this, 0, 0, width, height, Matrix().apply { setRotate(degrees.toFloat()) }, false)
