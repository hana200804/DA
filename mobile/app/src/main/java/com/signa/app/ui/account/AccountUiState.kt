package com.signa.app.ui.account

import com.signa.app.domain.model.auth.AuthError
import com.signa.app.domain.model.auth.User
import com.signa.app.domain.model.settings.VehicleType

data class AccountUiState(
    val user: User? = null,
    val vehicleType: VehicleType = VehicleType.CAR,
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val operationError: AuthError? = null,
    val retryAfterSeconds: Int? = null,
    val isSigningOut: Boolean = false,
    val isUpdatingProfile: Boolean = false
)
