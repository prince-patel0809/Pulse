package com.pulse.feature.home

import com.pulse.domain.model.CallSession
import com.pulse.domain.model.Listener

data class HomeUiState(
    val userPhone: String = "",
    val balanceRupees: Int = 0,
    val listeners: List<Listener> = emptyList(),
    val startingListenerId: String? = null,
    val isRefreshing: Boolean = false,
    val isTopUpSheetVisible: Boolean = false,
    val selectedTopUpAmount: Int = 5,
    val customTopUpInput: String = "",
    val isToppingUp: Boolean = false,
    val topUpError: String? = null,
    val insufficientBalanceListener: Listener? = null,
    val bannerMessage: String? = null
)

sealed interface HomeEffect {
    data class NavigateToCall(val session: CallSession) : HomeEffect
    data object NavigateToActivity : HomeEffect
    data object LoggedOut : HomeEffect
}
