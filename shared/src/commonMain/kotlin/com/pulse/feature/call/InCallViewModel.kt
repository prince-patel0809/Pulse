package com.pulse.feature.call

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulse.core.model.AppResult
import com.pulse.core.platform.PlatformInfo
import com.pulse.domain.model.CallEndReason
import com.pulse.domain.model.CallSession
import com.pulse.domain.model.CallStatus
import com.pulse.domain.model.CallSummary
import com.pulse.domain.usecase.EndCallUseCase
import com.pulse.domain.usecase.SendHeartbeatUseCase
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

class InCallViewModel(
    initialSession: CallSession,
    private val sendHeartbeatUseCase: SendHeartbeatUseCase,
    private val endCallUseCase: EndCallUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(InCallUiState.fromSession(initialSession))
    val uiState: StateFlow<InCallUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<InCallEffect>(extraBufferCapacity = 1)
    val effects: SharedFlow<InCallEffect> = _effects.asSharedFlow()

    private var clockTickerJob: Job? = null
    private var heartbeatLoopJob: Job? = null
    private var hasFinished = false

    init {
        startClockTicker()
        startHeartbeatLoop()
    }

    fun toggleMute() {
        _uiState.update { it.copy(isMuted = !it.isMuted) }
    }

    fun toggleSpeaker() {
        _uiState.update { it.copy(isSpeakerOn = !it.isSpeakerOn) }
    }

    fun syncHeartbeatNow() {
        if (hasFinished || _uiState.value.isEnding || _uiState.value.isSyncingHeartbeat) return
        viewModelScope.launch {
            performHeartbeat()
        }
    }

    fun onEndCall() {
        if (hasFinished || _uiState.value.isEnding) return
        _uiState.update { it.copy(isEnding = true, errorMessage = null) }

        val state = _uiState.value
        viewModelScope.launch {
            when (
                val result = endCallUseCase(
                    callId = state.callId,
                    listenerId = state.listenerId,
                    listenerName = state.listenerName
                )
            ) {
                is AppResult.Success -> {
                    finishWithSummary(result.data)
                }

                is AppResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isEnding = false,
                            errorMessage = result.error.message
                        )
                    }
                }
            }
        }
    }

    private fun startClockTicker() {
        clockTickerJob?.cancel()
        clockTickerJob = viewModelScope.launch {
            while (!hasFinished) {
                delay(1000L)
                if (hasFinished) break

                var shouldBoundarySync = false
                _uiState.update { state ->
                    val nextElapsed = state.elapsedSeconds + 1L
                    val nextCountdown = if (state.secondsUntilNextHeartbeat <= 1) {
                        HEARTBEAT_INTERVAL_SECONDS
                    } else {
                        state.secondsUntilNextHeartbeat - 1
                    }
                    if (state.remainingBalanceRupees <= 0 &&
                        nextElapsed >= state.paidUntilSeconds &&
                        !state.isSyncingHeartbeat
                    ) {
                        shouldBoundarySync = true
                    }
                    state.copy(
                        elapsedSeconds = nextElapsed,
                        secondsUntilNextHeartbeat = nextCountdown
                    )
                }

                if (shouldBoundarySync) {
                    performHeartbeat()
                }
            }
        }
    }

    private fun startHeartbeatLoop() {
        heartbeatLoopJob?.cancel()
        heartbeatLoopJob = viewModelScope.launch {
            while (!hasFinished) {
                delay(HEARTBEAT_INTERVAL_SECONDS * 1000L)
                if (!hasFinished) {
                    performHeartbeat()
                }
            }
        }
    }

    private suspend fun performHeartbeat() {
        if (hasFinished || _uiState.value.isEnding) return
        _uiState.update { it.copy(isSyncingHeartbeat = true) }

        val current = _uiState.value
        when (
            val result = sendHeartbeatUseCase(
                callId = current.callId,
                listenerId = current.listenerId,
                listenerName = current.listenerName
            )
        ) {
            is AppResult.Success -> {
                val updated = result.data
                if (updated.status == CallStatus.ENDED) {
                    val summary = CallSummary(
                        callId = updated.callId,
                        listenerId = updated.listenerId.ifBlank { current.listenerId },
                        listenerName = updated.listenerName.ifBlank { current.listenerName },
                        durationSeconds = updated.elapsedSeconds,
                        totalBilledRupees = updated.totalBilledRupees,
                        remainingBalanceRupees = updated.remainingBalanceRupees,
                        endReason = updated.endReason ?: CallEndReason.ZERO_BALANCE,
                        endedAtMillis = PlatformInfo.currentTimeMillis()
                    )
                    finishWithSummary(summary)
                } else {
                    _uiState.update { state ->
                        state.copy(
                            elapsedSeconds = maxOf(state.elapsedSeconds, updated.elapsedSeconds),
                            remainingBalanceRupees = updated.remainingBalanceRupees,
                            totalBilledRupees = updated.totalBilledRupees,
                            billedMinutes = updated.billedMinutes,
                            paidUntilSeconds = updated.paidUntilSeconds,
                            heartbeatCount = state.heartbeatCount + 1,
                            secondsUntilNextHeartbeat = HEARTBEAT_INTERVAL_SECONDS,
                            isSyncingHeartbeat = false,
                            errorMessage = null
                        )
                    }
                }
            }

            is AppResult.Failure -> {
                _uiState.update {
                    it.copy(
                        isSyncingHeartbeat = false,
                        errorMessage = result.error.message
                    )
                }
            }
        }
    }

    private fun finishWithSummary(summary: CallSummary) {
        if (hasFinished) return
        hasFinished = true
        clockTickerJob?.cancel()
        heartbeatLoopJob?.cancel()
        _uiState.update {
            it.copy(
                isEnding = false,
                isEnded = true,
                isSyncingHeartbeat = false,
                elapsedSeconds = summary.durationSeconds,
                remainingBalanceRupees = summary.remainingBalanceRupees,
                totalBilledRupees = summary.totalBilledRupees
            )
        }
        _effects.tryEmit(InCallEffect.CallFinished(summary))
    }

    override fun onCleared() {
        clockTickerJob?.cancel()
        heartbeatLoopJob?.cancel()
        super.onCleared()
    }

    companion object {
        const val HEARTBEAT_INTERVAL_SECONDS = 15
    }
}
