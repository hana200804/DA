package com.signa.app.data.local.session

import com.signa.app.domain.model.auth.Session
import com.signa.app.domain.model.auth.User
import com.signa.app.domain.model.settings.VehicleType
import kotlinx.serialization.Serializable

@Serializable
internal data class SessionRecord(
    val id: String,
    val userId: String,
    val displayName: String,
    val email: String,
    val vehicleType: String,
    val expiresAtEpochMillis: Long,
    val source: String,
    val role: String? = null,
    val permissions: List<String> = emptyList()
) {
    fun toDomain() = Session(
        id = id,
        user = User(
            userId, displayName, email,
            VehicleType.entries.firstOrNull { it.name == vehicleType } ?: VehicleType.CAR,
            role, permissions
        ),
        expiresAtEpochMillis = expiresAtEpochMillis
    )

    companion object {
        /** Phiên tạo từ chế độ giả lập cũ mang nguồn khác và bị loại khi khôi phục. */
        const val REMOTE_SOURCE = "REMOTE"

        fun from(session: Session) = SessionRecord(
            session.id, session.user.id, session.user.displayName, session.user.email,
            session.user.vehicleType.name, session.expiresAtEpochMillis, REMOTE_SOURCE,
            session.user.role, session.user.permissions
        )
    }
}
