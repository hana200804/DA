package com.signa.app.ui.sign.detail.components

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.net.Uri
import com.signa.app.domain.model.report.ReportPhoto
import com.signa.app.ui.components.readWithinLimit
import com.signa.app.ui.sign.detail.SignReportPhotoException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun loadReportPhoto(resolver: ContentResolver, uri: Uri?): ReportPhoto? {
    if (uri == null) return null
    return withContext(Dispatchers.IO) {
        try {
            val bytes = resolver.openInputStream(uri)?.use { it.readWithinLimit(ReportPhoto.MAX_BYTES) }
                ?: throw SignReportPhotoException()
            val info = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, info)
            val extension = when (info.outMimeType) {
                "image/jpeg" -> "jpg"
                "image/png" -> "png"
                "image/webp" -> "webp"
                else -> throw SignReportPhotoException()
            }
            if (info.outWidth !in 1..4096 || info.outHeight !in 1..4096 ||
                info.outWidth.toLong() * info.outHeight > 8_000_000) throw SignReportPhotoException()
            ReportPhoto(bytes, info.outMimeType, "sign-report.$extension")
        } catch (_: IOException) {
            throw SignReportPhotoException()
        } catch (_: SecurityException) {
            throw SignReportPhotoException()
        }
    }
}
