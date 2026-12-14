package com.signa.app.vision

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import com.signa.app.domain.model.recognition.VisionBox
import com.signa.app.domain.model.recognition.VisionLabel
import com.signa.app.vision.analyzer.FramePreprocessor
import com.signa.app.vision.analyzer.Letterbox
import com.signa.app.vision.detector.DetectionDecoder
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import javax.imageio.ImageIO
import kotlin.math.abs
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PythonVisionParityTest {
    private val fixture = open("fixture.json").reader(Charsets.UTF_8).use { Json.parseToJsonElement(it.readText()).jsonObject }
    private val size = fixture["size"].asInt
    private val cases = fixture["cases"].asJsonArray.map { it.asJsonObject }

    @Test
    fun letterboxMatchesPythonTensorByteForByte() {
        val preprocessor = FramePreprocessor(size)
        for (case in cases) {
            val name = case["image"].asString
            val image = open(name).use { ImageIO.read(it) }
            val pixels = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
            val prepared = preprocessor.prepare(pixels, image.width, image.height)
            val configured = case.transform()
            assertEquals(name, configured, prepared.transform)

            val tensor = prepared.tensor.duplicate().order(ByteOrder.nativeOrder()).asFloatBuffer()
            val bytes = ByteBuffer.allocate(tensor.remaining() * Float.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
            bytes.asFloatBuffer().put(tensor)
            val hash = MessageDigest.getInstance("SHA-256").digest(bytes.array()).joinToString("") { "%02x".format(it) }
            assertEquals(name, case["inputSha256"].asString, hash)
        }
    }

    @Test
    fun letterboxCopiesRgbExactlyWhenOnlyPaddingIsNeeded() {
        val preprocessor = FramePreprocessor(4)
        val pixels = IntArray(8) { index ->
            0xff000000.toInt() or (index shl 16) or ((index * 2) shl 8) or (index * 3)
        }
        for ((width, height) in listOf(4 to 2, 2 to 4)) {
            val expected = FloatArray(4 * 4 * 3) { 114 / 255f }
            val left = (4 - width) / 2
            val top = (4 - height) / 2
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val source = y * width + x
                    val target = ((y + top) * 4 + x + left) * 3
                    expected[target] = source / 255f
                    expected[target + 1] = source * 2 / 255f
                    expected[target + 2] = source * 3 / 255f
                }
            }
            val tensor = preprocessor.prepare(pixels, width, height).tensor.asFloatBuffer()
            val actual = FloatArray(tensor.remaining())
            tensor.get(actual)
            assertArrayEquals(expected, actual, 0f)
        }
    }

    @Test
    fun decodeAndNmsMatchPythonOnRawTfliteOutput() {
        val labels = fixture["labels"].asJsonArray.map {
            val label = it.asJsonObject
            VisionLabel(label["id"].asInt, label["code"].asString, label["name"].asString)
        }
        val decoder = DetectionDecoder(labels, fixture["threshold"].asFloat, fixture["nmsIou"].asFloat, fixture["maxDet"].asInt)
        for (case in cases) {
            val name = case["image"].asString
            val raw = open(case["raw"].asString).use { GZIPInputStream(it).readBytes() }
            val values = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            val actual = decoder.decode(values, case["anchors"].asInt, case.transform())
            val expected = case["detections"].asJsonArray.map { it.asJsonObject }
            assertEquals(name, expected.size, actual.size)
            var minIou = 1f
            var maxDelta = 0f
            for ((reference, detection) in expected.zip(actual)) {
                val b = reference["box"].asJsonArray.map { it.asFloat }
                val iou = detection.box.iou(VisionBox(b[0], b[1], b[2], b[3]))
                val delta = abs(reference["confidence"].asFloat - detection.confidence)
                assertEquals(name, reference["code"].asString, detection.label.code)
                assertTrue("$name IoU=$iou", iou >= .99f)
                assertTrue("$name chênh lệch confidence=$delta", delta <= 1e-4f)
                minIou = minOf(minIou, iou)
                maxDelta = maxOf(maxDelta, delta)
            }
            println("$name: ${actual.size} phát hiện, IoU nhỏ nhất $minIou, chênh lệch lớn nhất $maxDelta")
        }
    }

    private fun JsonObject.transform(): Letterbox {
        val spec = getValue("letterbox").jsonObject
        return Letterbox(this@PythonVisionParityTest.size, spec["width"].asInt, spec["height"].asInt, spec["resized_width"].asInt,
            spec["resized_height"].asInt, spec["left"].asInt, spec["top"].asInt)
    }

    private fun open(name: String): InputStream = checkNotNull(javaClass.getResourceAsStream("/vision/$name"))
}

// Đọc fixture bằng kotlinx.serialization giống phần còn lại của dự án.
private val JsonElement?.asInt get() = requireNotNull(this).jsonPrimitive.int
private val JsonElement?.asFloat get() = requireNotNull(this).jsonPrimitive.float
private val JsonElement?.asString get() = requireNotNull(this).jsonPrimitive.content
private val JsonElement?.asJsonArray get() = requireNotNull(this).jsonArray
private val JsonElement?.asJsonObject get() = requireNotNull(this).jsonObject
