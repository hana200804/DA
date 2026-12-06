package com.signa.app.domain.model.report

class ReportPhoto(val bytes: ByteArray, val mimeType: String, val filename: String) {
    companion object {
        const val MAX_BYTES = 5 * 1024 * 1024
    }
}
