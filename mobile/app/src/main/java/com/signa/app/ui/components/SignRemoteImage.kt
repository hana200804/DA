package com.signa.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.signa.app.domain.model.report.ReportPhoto
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun SignRemoteImage(
    url: String,
    description: String,
    modifier: Modifier,
    showFallbackWhileLoading: Boolean = false,
    fallback: @Composable () -> Unit
) {
    val result by produceState(imageCache.get(url)?.let { Result.success<Bitmap?>(it) }, url) {
        imageCache.get(url)?.let { value = Result.success(it); return@produceState }
        value = null
        value = signDataCall { withContext(Dispatchers.IO) { readSignImage(url) } }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        val bitmap = result?.getOrNull()
        when {
            bitmap != null -> Image(bitmap.asImageBitmap(), description, Modifier.matchParentSize(), contentScale = ContentScale.Fit)
            result == null && !showFallbackWhileLoading -> CircularProgressIndicator()
            else -> fallback()
        }
    }
}

/** Ảnh đã tải trong phiên (icon loại biển, ảnh biển), giới hạn ~16 MB. */
private val imageCache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap) = value.byteCount
}

/** Gọi trên dispatcher I/O. */
internal fun readSignImage(url: String): Bitmap? =
    imageCache.get(url) ?: downloadImage(url)?.also { imageCache.put(url, it) }

private fun downloadImage(url: String): Bitmap? {
    val connection = URL(url).openConnection() as? HttpURLConnection ?: return null
    return try {
        connection.connectTimeout = 5_000
        connection.readTimeout = 5_000
        connection.inputStream.use { stream ->
            val bytes = stream.readWithinLimit(ReportPhoto.MAX_BYTES) ?: return null
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            if (options.outWidth < 1 || options.outHeight < 1) return null
            options.inSampleSize = Integer.highestOneBit(maxOf(options.outWidth, options.outHeight) / 1024).coerceAtLeast(1)
            options.inJustDecodeBounds = false
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        }
    } finally {
        connection.disconnect()
    }
}

internal fun InputStream.readWithinLimit(limit: Int): ByteArray? {
    val result = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = read(buffer)
        if (count == -1) return result.toByteArray()
        if (result.size() + count > limit) return null
        result.write(buffer, 0, count)
    }
}
