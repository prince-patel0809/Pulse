package com.pulse.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulse.core.model.AppResult
import com.pulse.core.model.PulseError
import com.pulse.core.platform.PlatformInfo
import com.pulse.domain.model.Listener
import com.pulse.domain.repository.AuthRepository
import com.pulse.domain.repository.CallRepository
import com.pulse.domain.repository.ListenerRepository
import com.pulse.domain.repository.WalletRepository
import com.pulse.domain.usecase.StartCallUseCase
import com.pulse.domain.usecase.TopUpWalletUseCase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

class HomeViewModel(
    private val authRepository: AuthRepository,
    private val walletRepository: WalletRepository,
    private val listenerRepository: ListenerRepository,
    private val callRepository: CallRepository,
    private val topUpWalletUseCase: TopUpWalletUseCase,
    private val startCallUseCase: StartCallUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<HomeEffect>(extraBufferCapacity = 4)
    val effects: SharedFlow<HomeEffect> = _effects.asSharedFlow()

    init {
        viewModelScope.launch {
            combine(
                authRepository.session,
                walletRepository.wallet,
                listenerRepository.listeners
            ) { session, wallet, listeners ->
                Triple(session?.phone.orEmpty(), wallet.balanceRupees, listeners)
            }.collect { (phone, balance, listeners) ->
                _uiState.update {
                    it.copy(
                        userPhone = phone,
                        balanceRupees = balance,
                        listeners = listeners
                    )
                }
            }
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            walletRepository.refreshWallet()
            listenerRepository.refreshListeners()
            _uiState.update { it.copy(isRefreshing = false) }
        }
    }

    fun openTopUpSheet(presetAmount: Int = 5) {
        _uiState.update {
            it.copy(
                isTopUpSheetVisible = true,
                selectedTopUpAmount = presetAmount,
                customTopUpInput = "",
                topUpError = null,
                insufficientBalanceListener = null
            )
        }
    }

    fun dismissTopUpSheet() {
        _uiState.update {
            it.copy(
                isTopUpSheetVisible = false,
                topUpError = null
            )
        }
    }

    fun selectPresetTopUp(amount: Int) {
        _uiState.update {
            it.copy(
                selectedTopUpAmount = amount,
                customTopUpInput = "",
                topUpError = null
            )
        }
    }

    fun onCustomTopUpChanged(value: String) {
        val digitsOnly = value.filter { it.isDigit() }.take(6)
        _uiState.update {
            it.copy(
                customTopUpInput = digitsOnly,
                topUpError = null
            )
        }
    }

    fun submitTopUp() {
        val current = _uiState.value
        if (current.isToppingUp) return

        val amount = if (current.customTopUpInput.isNotBlank()) {
            current.customTopUpInput.toIntOrNull() ?: 0
        } else {
            current.selectedTopUpAmount
        }

        val idempotencyKey = generateIdempotencyKey("topup")

        viewModelScope.launch {
            _uiState.update { it.copy(isToppingUp = true, topUpError = null) }
            when (val result = topUpWalletUseCase(amount, idempotencyKey)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isToppingUp = false,
                            isTopUpSheetVisible = false,
                            customTopUpInput = "",
                            bannerMessage = "Added ₹$amount to your wallet. Balance: ₹${result.data.balanceRupees}"
                        )
                    }
                }

                is AppResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isToppingUp = false,
                            topUpError = result.error.message
                        )
                    }
                }
            }
        }
    }

    /**
     * Double-tap safe call initiation:
     * Synchronous [startingListenerId] guard + server Idempotency-Key prevent duplicate calls.
     */
    fun onStartCall(listener: Listener) {
        if (_uiState.value.startingListenerId != null) return
        _uiState.update {
            it.copy(
                startingListenerId = listener.id,
                bannerMessage = null,
                insufficientBalanceListener = null
            )
        }

        val idempotencyKey = generateIdempotencyKey("call")

        viewModelScope.launch {
            when (val result = startCallUseCase(listener.id, idempotencyKey)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(startingListenerId = null) }
                    _effects.tryEmit(HomeEffect.NavigateToCall(result.data))
                }

                is AppResult.Failure -> {
                    val insufficientTarget = if (result.error is PulseError.InsufficientBalance) listener else null
                    _uiState.update {
                        it.copy(
                            startingListenerId = null,
                            insufficientBalanceListener = insufficientTarget,
                            bannerMessage = if (insufficientTarget == null) result.error.message else null
                        )
                    }
                }
            }
        }
    }

    fun dismissInsufficientBalanceDialog() {
        _uiState.update { it.copy(insufficientBalanceListener = null) }
    }

    fun topUpQuickAndCall(listener: Listener, amountRupees: Int = 5) {
        if (_uiState.value.isToppingUp || _uiState.value.startingListenerId != null) return
        _uiState.update {
            it.copy(
                insufficientBalanceListener = null,
                startingListenerId = listener.id
            )
        }
        val topUpKey = generateIdempotencyKey("topup")
        val callKey = generateIdempotencyKey("call")
        viewModelScope.launch {
            when (val topUp = topUpWalletUseCase(amountRupees, topUpKey)) {
                is AppResult.Success -> {
                    when (val callResult = startCallUseCase(listener.id, callKey)) {
                        is AppResult.Success -> {
                            _uiState.update { it.copy(startingListenerId = null) }
                            _effects.tryEmit(HomeEffect.NavigateToCall(callResult.data))
                        }

                        is AppResult.Failure -> {
                            _uiState.update {
                                it.copy(
                                    startingListenerId = null,
                                    bannerMessage = callResult.error.message
                                )
                            }
                        }
                    }
                }

                is AppResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            startingListenerId = null,
                            bannerMessage = topUp.error.message
                        )
                    }
                }
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    fun openActivity() {
        _effects.tryEmit(HomeEffect.NavigateToActivity)
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            walletRepository.clearSessionData()
            callRepository.clearSessionData()
            _effects.tryEmit(HomeEffect.LoggedOut)
        }
    }

    private fun generateIdempotencyKey(prefix: String): String {
        val now = PlatformInfo.currentTimeMillis()
        val rand = Random.nextInt(100_000, 999_999)
        return "$prefix-$now-$rand"
    }
}
