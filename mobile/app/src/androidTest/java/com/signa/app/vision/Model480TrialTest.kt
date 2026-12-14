package com.signa.app.vision

import android.Manifest
import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.filters.SdkSuppress
import com.signa.app.vision.analyzer.FramePreprocessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class Model480TrialTest {
    @Test
    fun comparesBaselineAndCandidate() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        assumeTrue(
            "Benchmark 480 requires -e signaModel480Trial true and the candidate model",
            InstrumentationRegistry.getArguments().getString("signaModel480Trial") == "true"
        )
        val power = instrumentation.targetContext.getSystemService(PowerManager::class.java)
        // Quyền chỉ có trong lượt đo; không thêm quyền hay wake lock vào ứng dụng.
        instrumentation.uiAutomation.adoptShellPermissionIdentity(Manifest.permission.WAKE_LOCK)
        val wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Signa:Model480Trial")
        try {
            wakeLock.acquire(180_000L)
            compareModels()
            assertTrue("Benchmark exceeded the CPU wake lock timeout", wakeLock.isHeld)
        } finally {
            if (wakeLock.isHeld) wakeLock.release()
            instrumentation.uiAutomation.dropShellPermissionIdentity()
        }
    }

    private fun compareModels() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val testAssets = instrumentation.context.assets
        val appAssets = instrumentation.targetContext.assets
        val bitmap = testAssets.open("vts_002564.png").use { BitmapFactory.decodeStream(it) }
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        bitmap.recycle()

        val baseline = Model("v8n-640", appAssets, "models/yolov8n-640-fp16.tflite", 640)
        val candidate = Model("v8s-480", testAssets, "signa-trial/yolov8s-480-fp16.tflite", 480)
        for ((round, model) in listOf(baseline, candidate, candidate, baseline).withIndex()) {
            val input = FramePreprocessor(model.size).prepare(pixels, width, height).tensor
            val bytes = model.assets.open(model.file).use { it.readBytes() }
            val buffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
            buffer.put(bytes)
            buffer.rewind()
            val options = Interpreter.Options().setUseXNNPACK(true).setNumThreads(2)
            Interpreter(buffer, options).use { interpreter ->
                val outputTensor = interpreter.getOutputTensor(0)
                assertTrue(interpreter.getInputTensor(0).shape().contentEquals(intArrayOf(1, model.size, model.size, 3)))
                assertTrue(outputTensor.dataType() == DataType.FLOAT32 && outputTensor.shape()[1] == 50)
                val output = ByteBuffer.allocateDirect(outputTensor.numBytes()).order(ByteOrder.nativeOrder())
                repeat(4) { interpreter.run(input.rewind(), output.rewind()) }
                val times = List(10) {
                    val start = SystemClock.elapsedRealtimeNanos()
                    interpreter.run(input.rewind(), output.rewind())
                    (SystemClock.elapsedRealtimeNanos() - start) / 1e6
                }.sorted()
                val shape = outputTensor.shape().joinToString("x")
                val result = "round=${round + 1} model=${model.name} shape=$shape " +
                    "medianMs=${(times[4] + times[5]) / 2} values=$times"
                Log.i("SignaModel480Trial", result)
                instrumentation.sendStatus(0, Bundle().apply { putString("stream", "$result\n") })
            }
        }
    }

    private data class Model(val name: String, val assets: AssetManager, val file: String, val size: Int)
}
