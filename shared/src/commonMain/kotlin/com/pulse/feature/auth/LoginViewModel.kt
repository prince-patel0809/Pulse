package com.pulse.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulse.core.model.AppResult
import com.pulse.core.network.SimulatedPulseServer
import com.pulse.domain.repository.AuthRepository
import com.pulse.domain.usecase.RequestOtpUseCase
import com.pulse.domain.usecase.VerifyOtpUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LoginViewModel(
    private val authRepository: AuthRepository,
    private val requestOtpUseCase: RequestOtpUseCase,
    private val verifyOtpUseCase: VerifyOtpUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<LoginEffect>(extraBufferCapacity = 1)
    val effects: SharedFlow<LoginEffect> = _effects.asSharedFlow()

    private var countdownJob: Job? = null

    init {
        checkServerHealth()
    }

    fun checkServerHealth() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    serverHealthStatus = ServerHealthStatus.CHECKING,
                    serverHealthDetail = "Checking Pulse server..."
                )
            }
            when (val res = authRepository.checkHealth()) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            serverHealthStatus = ServerHealthStatus.ONLINE,
                            serverHealthDetail = "Live API • ${res.data}"
                        )
                    }
                }

                is AppResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            serverHealthStatus = ServerHealthStatus.UNREACHABLE,
                            serverHealthDetail = "Server unreachable • Tap to retry"
                        )
                    }
                }
            }
        }
    }

    fun onPhoneChanged(value: String) {
        _uiState.update {
            it.copy(phoneInput = value, errorMessage = null)
        }
    }

    fun onUseSeededCaller() {
        _uiState.update {
            it.copy(
                phoneInput = SimulatedPulseServer.SEEDED_CALLER_PHONE,
                errorMessage = null
            )
        }
    }

    fun onOtpChanged(value: String) {
        val digitsOnly = value.filter { it.isDigit() }.take(6)
        _uiState.update {
            it.copy(otpInput = digitsOnly, errorMessage = null)
        }
    }

    fun onAutoFillDevOtp() {
        val code = _uiState.value.devOtpCode ?: return
        _uiState.update {
            it.copy(otpInput = code, errorMessage = null)
        }
    }

    fun onRequestOtp() {
        val current = _uiState.value
        if (current.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = requestOtpUseCase(current.phoneInput)) {
                is AppResult.Success -> {
                    val challenge = result.data
                    _uiState.update {
                        it.copy(
                            step = LoginStep.OTP_VERIFICATION,
                            phoneInput = challenge.phone,
                            otpInput = "",
                            devOtpCode = challenge.devCode,
                            otpRemainingSeconds = challenge.expiresInSeconds,
                            isLoading = false,
                            errorMessage = null,
                            serverHealthStatus = ServerHealthStatus.ONLINE
                        )
                    }
                    startOtpCountdown(challenge.expiresInSeconds)
                }

                is AppResult.Failure -> {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = result.error.message)
                    }
                }
            }
        }
    }

    fun onVerifyOtp() {
        val current = _uiState.value
        if (current.isLoading) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = verifyOtpUseCase(current.phoneInput, current.otpInput)) {
                is AppResult.Success -> {
                    countdownJob?.cancel()
                    _uiState.update { it.copy(isLoading = false) }
                    _effects.tryEmit(LoginEffect.SignedIn(result.data))
                }

                is AppResult.Failure -> {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = result.error.message)
                    }
                }
            }
        }
    }

    fun onChangePhone() {
        countdownJob?.cancel()
        _uiState.update {
            it.copy(
                step = LoginStep.PHONE_ENTRY,
                otpInput = "",
                devOtpCode = null,
                otpRemainingSeconds = 0,
                errorMessage = null
            )
        }
    }

    private fun startOtpCountdown(seconds: Int) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                delay(1000L)
                remaining -= 1
                _uiState.update { it.copy(otpRemainingSeconds = remaining) }
            }
        }
    }
}
