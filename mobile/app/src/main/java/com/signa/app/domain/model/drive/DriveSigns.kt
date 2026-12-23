package com.signa.app.domain.model.drive

/** Tracker đã xác nhận nhãn đầu tiên. Chỉ cần lọc dao động khi đổi nhãn. */
internal class DriveSigns(private val warning: SpeedWarning) {
    private class Track(var code: String, var lastSeen: Long) {
        var candidate = code
        var hits = 0

        fun changedTo(label: String): Boolean {
            if (candidate != label) {
                candidate = label
                hits = 0
            }
            if (label == code) return false
            hits++
            if (hits < 3) return false
            code = label
            return true
        }
    }

    private val tracks = mutableMapOf<Long, Track>()
    private var latestLimitTrack: Long? = null

    fun expire(now: Long) {
        tracks.entries.removeAll { now - it.value.lastSeen > 15_000L }
    }

    /** Chỉ đọc một lần mỗi track, kể cả khi giới hạn được sửa sau đó. */
    fun observe(id: Long, code: String, speedKmh: Int?, now: Long): Boolean {
        val track = tracks[id]
        if (track == null) {
            tracks[id] = Track(code, now)
        } else {
            track.lastSeen = now
            if (!track.changedTo(code)) return false
        }

        val limit = when {
            code.startsWith("P.127_") -> speedKmh ?: code.substringAfter('_').toIntOrNull() ?: return track == null
            code in END_LIMIT_CODES || id == latestLimitTrack -> null
            else -> return track == null
        }
        // Tracker cấp ID tăng dần. Nhãn sửa muộn của biển cũ không được ghi đè biển mới.
        val latest = latestLimitTrack
        if (latest == null || id >= latest) {
            latestLimitTrack = id
            warning.changeLimit(limit)
        }
        return track == null
    }

    fun reset() {
        tracks.clear()
        latestLimitTrack = null
        warning.changeLimit(null)
        warning.clearSpeed()
    }

    private companion object {
        val END_LIMIT_CODES = setOf("P.134", "DP.134", "P.135", "DP.135")
    }
}
