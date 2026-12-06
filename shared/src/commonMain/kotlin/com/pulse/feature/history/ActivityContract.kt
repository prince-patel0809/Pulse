package com.pulse.feature.history

import com.pulse.domain.model.CallSummary
import com.pulse.domain.model.WalletTransaction

enum class ActivityTab {
    CALLS,
    WALLET
}

data class ActivityUiState(
    val selectedTab: ActivityTab = ActivityTab.CALLS,
    val calls: List<CallSummary> = emptyList(),
    val transactions: List<WalletTransaction> = emptyList(),
    val isLoading: Boolean = false
)
