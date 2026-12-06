package com.pulse.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulse.domain.repository.CallRepository
import com.pulse.domain.repository.WalletRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ActivityViewModel(
    private val callRepository: CallRepository,
    private val walletRepository: WalletRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ActivityUiState())
    val uiState: StateFlow<ActivityUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                callRepository.callHistory,
                walletRepository.transactions
            ) { calls, transactions ->
                calls to transactions
            }.collect { (calls, transactions) ->
                _uiState.update {
                    it.copy(calls = calls, transactions = transactions)
                }
            }
        }
        refresh()
    }

    fun selectTab(tab: ActivityTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            walletRepository.refreshWallet()
            _uiState.update { it.copy(isLoading = false) }
        }
    }
}
