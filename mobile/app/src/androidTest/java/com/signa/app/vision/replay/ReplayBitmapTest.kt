package com.signa.app.vision.replay

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signa.app.vision.analyzer.FrameNormalizer
import com.signa.app.domain.model.recognition.VisionBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReplayBitmapTest {
    @Test
    fun landscapeKeepsAspectRatioAndUsesNeutralPadding() {
        val source = solid(1280, 720)
        val actual = FrameNormalizer.normalize(source).bitmap
        try {
            assertEquals(640, actual.width)
            assertEquals(480, actual.height)
            assertEquals(Color.rgb(114, 114, 114), actual.getPixel(320, 59))
            assertEquals(Color.RED, actual.getPixel(320, 60))
            assertEquals(Color.RED, actual.getPixel(320, 419))
            assertEquals(Color.rgb(114, 114, 114), actual.getPixel(320, 420))
            assertTrue(source.isRecycled)
        } finally {
            actual.recycle()
        }
    }

    @Test
    fun portraitKeepsAspectRatioAndCentersContent() {
        val actual = FrameNormalizer.normalize(solid(480, 640)).bitmap
        try {
            assertEquals(Color.rgb(114, 114, 114), actual.getPixel(139, 240))
            assertEquals(Color.RED, actual.getPixel(140, 240))
            assertEquals(Color.RED, actual.getPixel(499, 240))
            assertEquals(Color.rgb(114, 114, 114), actual.getPixel(500, 240))
        } finally {
            actual.recycle()
        }
    }

    @Test
    fun alreadySizedFrameKeepsItsPixelsAndOwnership() {
        val source = solid(640, 480)
        try {
            assertSame(source, FrameNormalizer.normalize(source).bitmap)
            assertFalse(source.isRecycled)
            assertEquals(Color.RED, source.getPixel(0, 0))
        } finally {
            source.recycle()
        }
    }

    @Test
    fun cameraBoxesReturnToOriginalLandscapeCoordinates() {
        val normalized = FrameNormalizer.normalize(solid(1280, 720))
        try {
            assertEquals(VisionBox(200f, 100f, 400f, 300f),
                normalized.transform.toOriginal(VisionBox(100f, 110f, 200f, 210f)))
            assertEquals(VisionBox(0f, 0f, 1280f, 720f),
                normalized.transform.toOriginal(VisionBox(-10f, -10f, 650f, 490f)))
        } finally {
            normalized.bitmap.recycle()
        }
    }

    @Test
    fun cameraBoxesReturnToOriginalPortraitCoordinates() {
        val normalized = FrameNormalizer.normalize(solid(480, 640))
        try {
            assertEquals(VisionBox(80f, 80f, 240f, 240f),
                normalized.transform.toOriginal(VisionBox(200f, 60f, 320f, 180f)))
        } finally {
            normalized.bitmap.recycle()
        }
    }

    private fun solid(width: Int, height: Int) = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        .apply { eraseColor(Color.RED) }
}
