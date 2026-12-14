package com.signa.app.vision.analyzer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect

internal data class NormalizedFrame(val bitmap: Bitmap, val transform: Letterbox)

/** Camera và video dùng cùng khung 640 × 480; nhận sở hữu ảnh nguồn. */
internal object FrameNormalizer {
    const val WIDTH = 640
    const val HEIGHT = 480

    fun normalize(source: Bitmap): NormalizedFrame {
        val transform = Letterbox.fit(source.width, source.height, WIDTH, HEIGHT)
        if (source.width == WIDTH && source.height == HEIGHT) return NormalizedFrame(source, transform)
        val target = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        return try {
            val canvas = Canvas(target)
            canvas.drawColor(Color.rgb(114, 114, 114))
            canvas.drawBitmap(source, null, Rect(transform.left, transform.top,
                transform.left + transform.resizedWidth, transform.top + transform.resizedHeight),
                Paint(Paint.FILTER_BITMAP_FLAG))
            NormalizedFrame(target, transform)
        } catch (failure: Throwable) {
            target.recycle()
            throw failure
        } finally {
            source.recycle()
        }
    }
}
