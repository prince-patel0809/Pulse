package com.pulse.feature.auth

import com.pulse.core.network.SimulatedPulseServer
import com.pulse.domain.model.UserSession

enum class LoginStep {
    PHONE_ENTRY,
    OTP_VERIFICATION
}

enum class ServerHealthStatus {
    CHECKING,
    ONLINE,
    UNREACHABLE
}

data class LoginUiState(
    val step: LoginStep = LoginStep.PHONE_ENTRY,
    val phoneInput: String = SimulatedPulseServer.SEEDED_CALLER_PHONE,
    val otpInput: String = "",
    val devOtpCode: String? = null,
    val otpRemainingSeconds: Int = 0,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val serverHealthStatus: ServerHealthStatus = ServerHealthStatus.CHECKING,
    val serverHealthDetail: String = "Connecting to Pulse backend..."
)

sealed interface LoginEffect {
    data class SignedIn(val session: UserSession) : LoginEffect
}
