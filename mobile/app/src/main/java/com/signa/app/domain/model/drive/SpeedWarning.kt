package com.signa.app.domain.model.drive

data class DriveSpeed(
    val kmh: Float? = null,
    val limit: Int? = null,
    val exceeding: Boolean = false
)

/** Feed only measurements from the current drive, using a monotonic clock. */
internal class SpeedWarning {
    var limit: Int? = null
        private set
    var speed: Float? = null
        private set
    private var lastFix: Long? = null
    private var since: Long? = null
    private var lastWarning: Long? = null

    fun changeLimit(value: Int?) {
        if (value == limit) return
        limit = value
        resetWarning()
    }

    fun measure(metersPerSecond: Float?, captured: Long, now: Long): Int? {
        val previous = lastFix
        if (previous != null && captured <= previous) return null
        if (previous != null && captured - previous > MAX_FIX_AGE) resetWarning()
        if (now - captured !in 0..MAX_FIX_AGE || metersPerSecond == null ||
            !metersPerSecond.isFinite() || metersPerSecond < 0f) {
            clearSpeed()
            return null
        }
        lastFix = captured
        val kmh = metersPerSecond * 3.6f
        speed = kmh
        val currentLimit = limit
        if (currentLimit == null || kmh <= currentLimit + 3f) {
            resetWarning()
            return null
        }
        val started = since ?: captured.also { since = it }
        if (captured - started < 3_000L || lastWarning?.let { captured - it < 30_000L } == true) return null
        lastWarning = captured
        return currentLimit
    }

    fun expire(now: Long) {
        if (lastFix?.let { now - it > MAX_FIX_AGE } == true) clearSpeed()
    }

    fun clearSpeed() {
        speed = null
        lastFix = null
        resetWarning()
    }

    fun status() = DriveSpeed(speed, limit, lastWarning != null)

    private fun resetWarning() {
        since = null
        lastWarning = null
    }

    private companion object {
        const val MAX_FIX_AGE = 4_000L
    }
}
