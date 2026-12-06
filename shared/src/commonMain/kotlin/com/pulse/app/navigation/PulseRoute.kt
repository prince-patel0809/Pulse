package com.pulse.app.navigation

import com.pulse.domain.model.CallSession
import com.pulse.domain.model.CallSummary

sealed interface PulseRoute {
    data object Login : PulseRoute
    data object Home : PulseRoute
    data class InCall(val session: CallSession) : PulseRoute
    data class CallSummaryRoute(val summary: CallSummary) : PulseRoute
    data object ActivityHistory : PulseRoute
}
