package com.signa.app.ui.components

import androidx.annotation.StringRes
import com.signa.app.R
import com.signa.app.domain.model.report.ReportReason
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException

@StringRes
internal fun ReportReason.title(): Int = when (this) {
    ReportReason.NOT_EXIST -> R.string.sign_report_missing
    ReportReason.WRONG_TYPE -> R.string.sign_report_wrong_type
    ReportReason.WRONG_LOCATION -> R.string.sign_report_wrong_location
    ReportReason.OTHER -> R.string.sign_report_other
}

internal fun signDate(value: String): String = try {
    DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault()).format(Instant.parse(value))
} catch (_: java.time.DateTimeException) {
    value
}

/** Gọi một thao tác dữ liệu biển; lỗi thành [Result.failure], huỷ thì ném lại. */
internal suspend fun <T> signDataCall(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failure: Exception) {
    Result.failure(failure)
}

/** Chuẩn hoá chữ để tìm biển không dấu, không phân biệt hoa thường. */
internal fun normalizeSignSearch(value: String) = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}"), "").replace('đ', 'd').replace('Đ', 'D').lowercase(Locale.ROOT)
