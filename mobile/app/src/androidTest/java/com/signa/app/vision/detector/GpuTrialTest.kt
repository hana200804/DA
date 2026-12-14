package com.signa.app.vision.detector

import android.Manifest
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.filters.RequiresDevice
import androidx.test.platform.app.InstrumentationRegistry
import com.signa.app.domain.model.recognition.VisionDetection
import com.signa.app.vision.analyzer.FramePreprocessor
import com.signa.app.vision.analyzer.PreparedFrame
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
class GpuTrialTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun comparesSame640ModelOnCpuAndGpu() {
        val power = instrumentation.targetContext.getSystemService(PowerManager::class.java)
        instrumentation.uiAutomation.adoptShellPermissionIdentity(Manifest.permission.WAKE_LOCK)
        val lock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Signa:GpuTrial")
        try {
            lock.acquire(180_000L)
            val references = mutableMapOf<String, List<VisionDetection>>()
            val fixtures = instrumentation.context.assets.open("fixture.json")
                .bufferedReader().use { JSONObject(it.readText()).getJSONArray("cases") }
            val modes = listOf(DetectorAcceleration.CPU, DetectorAcceleration.GPU,
                DetectorAcceleration.GPU, DetectorAcceleration.CPU)
            for ((round, mode) in modes.withIndex()) {
                val started = SystemClock.elapsedRealtimeNanos()
                SignDetector.load(instrumentation.targetContext.assets, mode).use { detector ->
                    val initMs = (SystemClock.elapsedRealtimeNanos() - started) / 1e6
                    assertEquals(if (mode == DetectorAcceleration.CPU) "CPU XNNPACK" else "GPU", detector.backend)
                    assertEquals(640, detector.inputSize)
                    assertEquals("yolov8n-640-v1.1-syn-main-s0-fp16", detector.model.version)
                    for (index in 0 until fixtures.length()) {
                        val name = fixtures.getJSONObject(index).getString("image")
                        val input = prepare(name, detector.inputSize)
                        detector.infer(input)
                        val actual = detector.decode(input)
                        if (round == 0) references[name] = actual else compare(name, references.getValue(name), actual)
                    }
                    val input = prepare("vts_002564.png", detector.inputSize)
                    repeat(4) { detector.infer(input) }
                    val times = List(10) {
                        val before = SystemClock.elapsedRealtimeNanos()
                        detector.infer(input)
                        (SystemClock.elapsedRealtimeNanos() - before) / 1e6
                    }.sorted()
                    report(JSONObject().put("round", round + 1).put("backend", detector.backend)
                        .put("initMs", initMs).put("medianMs", (times[4] + times[5]) / 2)
                        .put("samplesMs", JSONArray(times)).put("fixturesPassed", fixtures.length()))
                }
            }
            SignDetector.load(instrumentation.targetContext.assets).use { detector ->
                detector.infer(prepare("vts_002564.png", detector.inputSize))
                report(JSONObject().put("autoBackend", detector.backend))
            }
            assertTrue("Benchmark exceeded wake lock timeout", lock.isHeld)
        } finally {
            if (lock.isHeld) lock.release()
            instrumentation.uiAutomation.dropShellPermissionIdentity()
        }
    }

    private fun prepare(name: String, size: Int): PreparedFrame {
        val bitmap = instrumentation.context.assets.open(name).use { BitmapFactory.decodeStream(it) }
        return try {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            FramePreprocessor(size).prepare(pixels, bitmap.width, bitmap.height)
        } finally {
            bitmap.recycle()
        }
    }

    private fun compare(name: String, expected: List<VisionDetection>, actual: List<VisionDetection>) {
        assertEquals("$name detection count", expected.size, actual.size)
        val remaining = actual.toMutableList()
        for (reference in expected) {
            val match = remaining.filter { it.label.code == reference.label.code }
                .maxByOrNull { reference.box.iou(it.box) }
            assertTrue("$name missing ${reference.label.code}", match != null)
            val detection = checkNotNull(match)
            assertTrue("$name box ${reference.label.code}", reference.box.iou(detection.box) >= .95f)
            assertTrue("$name confidence ${reference.label.code}", abs(reference.confidence - detection.confidence) <= .03f)
            remaining.remove(detection)
        }
    }

    private fun report(result: JSONObject) {
        instrumentation.sendStatus(0, Bundle().apply { putString("stream", "$result\n") })
    }
}
