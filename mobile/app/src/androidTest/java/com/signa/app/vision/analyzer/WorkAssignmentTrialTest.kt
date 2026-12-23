package com.signa.app.vision.analyzer

import android.Manifest
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.filters.RequiresDevice
import androidx.test.platform.app.InstrumentationRegistry
import com.signa.app.domain.model.recognition.VisionDetection
import com.signa.app.vision.detector.DetectorAcceleration
import com.signa.app.vision.detector.SignDetector
import java.nio.ByteOrder
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@RequiresDevice
@SdkSuppress(minSdkVersion = 29)
class WorkAssignmentTrialTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun comparesWorkAssignmentsWithoutChangingModel() {
        instrumentation.uiAutomation.adoptShellPermissionIdentity(Manifest.permission.WAKE_LOCK)
        val lock = instrumentation.targetContext.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Signa:WorkAssignmentTrial")
        try {
            lock.acquire(240_000L)
            GpuPreprocessorTrial(640).use { gpu ->
                verifyFixtures(gpu)
                val original = image("vts_002564.png")
                try {
                    for ((width, height) in listOf(640 to 480, 1280 to 720)) {
                        val bitmap = Bitmap.createScaledBitmap(original, width, height, true)
                        try {
                            measure(bitmap, gpu)
                        } finally {
                            if (bitmap !== original) bitmap.recycle()
                        }
                    }
                } finally {
                    original.recycle()
                }
            }
            assertTrue("Benchmark exceeded CPU wake lock timeout", lock.isHeld)
        } finally {
            if (lock.isHeld) lock.release()
            instrumentation.uiAutomation.dropShellPermissionIdentity()
        }
    }

    private fun verifyFixtures(gpu: GpuPreprocessorTrial) {
        val cases = instrumentation.context.assets.open("fixture.json").bufferedReader()
            .use { JSONObject(it.readText()).getJSONArray("cases") }
        SignDetector.load(instrumentation.targetContext.assets, DetectorAcceleration.GPU).use { detector ->
            val cpu = FramePreprocessor(640)
            for (i in 0 until cases.length()) {
                val name = cases.getJSONObject(i).getString("image")
                val bitmap = image(name)
                try {
                    val pixels = IntArray(bitmap.width * bitmap.height)
                    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                    val reference = cpu.prepare(pixels, bitmap.width, bitmap.height)
                    val candidate = gpu.prepare(pixels, bitmap.width, bitmap.height)
                    assertEquals(reference.transform, candidate.transform)
                    val a = reference.tensor.duplicate().order(ByteOrder.nativeOrder()).asFloatBuffer()
                    val b = candidate.tensor.duplicate().order(ByteOrder.nativeOrder()).asFloatBuffer()
                    var maximum = 0f
                    var changed = 0
                    repeat(a.remaining()) { index ->
                        val delta = abs(a[index] - b[index])
                        assertTrue("$name non-finite tensor", delta.isFinite())
                        maximum = maxOf(maximum, delta)
                        if (delta > 1e-6f) changed++
                    }
                    report(JSONObject().put("fixture", name).put("maxTensorDelta", maximum)
                        .put("changedChannelsAbove1e6", changed))
                    assertTrue("$name tensor differs by more than one pixel level", maximum <= 1f / 255 + 1e-6f)
                    detector.infer(reference)
                    val expected = detector.decode(reference)
                    detector.infer(candidate)
                    compare(name, expected, detector.decode(candidate))
                } finally {
                    bitmap.recycle()
                }
            }
        }
    }

    private fun measure(bitmap: Bitmap, gpu: GpuPreprocessorTrial) {
        val pixels = IntArray(bitmap.width * bitmap.height)
        val modes = listOf("cpu-original", "cpu-buffered", "gpu-prepare",
            "gpu-prepare", "cpu-buffered", "cpu-original")
        val references = mutableListOf<VisionDetection>()
        for ((round, mode) in modes.withIndex()) {
            SignDetector.load(instrumentation.targetContext.assets, DetectorAcceleration.GPU,
                bufferedDecode = mode != "cpu-original").use { detector ->
                val cpu = FramePreprocessor(640)
                fun step(): DoubleArray {
                    val start = SystemClock.elapsedRealtimeNanos()
                    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                    val input = if (mode == "gpu-prepare") gpu.prepare(pixels, bitmap.width, bitmap.height)
                        else cpu.prepare(pixels, bitmap.width, bitmap.height)
                    val prepared = SystemClock.elapsedRealtimeNanos()
                    detector.infer(input)
                    val inferred = SystemClock.elapsedRealtimeNanos()
                    val actual = detector.decode(input)
                    val decoded = SystemClock.elapsedRealtimeNanos()
                    if (round == 0 && references.isEmpty()) references.addAll(actual)
                    if (mode == "gpu-prepare") compare(mode, references, actual)
                    else assertEquals("CPU buffered decoding must be identical", references, actual)
                    return doubleArrayOf((prepared - start) / 1e6, (inferred - prepared) / 1e6,
                        (decoded - inferred) / 1e6, (decoded - start) / 1e6)
                }
                repeat(3) { step() }
                val samples = List(8) { step() }
                report(JSONObject().put("mode", mode).put("round", round + 1)
                    .put("width", bitmap.width).put("height", bitmap.height)
                    .put("backend", detector.backend).put("stageOrder", "prepare,infer,decode,total")
                    .put("samplesMs", JSONArray(samples.map { JSONArray(it.toList()) })))
            }
        }
    }

    private fun compare(name: String, expected: List<VisionDetection>, actual: List<VisionDetection>) {
        assertEquals("$name detection count", expected.size, actual.size)
        val remaining = actual.toMutableList()
        for (reference in expected) {
            val candidate = remaining.filter { it.label.code == reference.label.code }
                .maxByOrNull { reference.box.iou(it.box) }
            val match = checkNotNull(candidate) { "$name missing ${reference.label.code}" }
            assertTrue("$name IoU", reference.box.iou(match.box) >= .95f)
            assertTrue("$name confidence", abs(reference.confidence - match.confidence) <= .03f)
            remaining.remove(match)
        }
    }

    private fun image(name: String): Bitmap = instrumentation.context.assets.open(name)
        .use { BitmapFactory.decodeStream(it) }

    private fun report(value: JSONObject) = instrumentation.sendStatus(0,
        Bundle().apply { putString("stream", "$value\n") })
}
