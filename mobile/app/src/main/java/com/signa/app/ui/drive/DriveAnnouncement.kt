package com.signa.app.ui.drive

internal sealed interface DriveAnnouncement {
    data class Sign(val name: String) : DriveAnnouncement
    data class Overspeed(val limit: Int) : DriveAnnouncement
}
