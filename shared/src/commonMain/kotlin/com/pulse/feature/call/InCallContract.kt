package com.pulse.feature.call

import com.pulse.domain.model.CallEndReason
import com.pulse.domain.model.CallSession
import com.pulse.domain.model.CallSummary

data class InCallUiState(
    val callId: String = "",
    val listenerId: String = "",
    val listenerName: String = "",
    val elapsedSeconds: Long = 0L,
    val remainingBalanceRupees: Int = 0,
    val totalBilledRupees: Int = 0,
    val billedMinutes: Int = 1,
    val ratePerMinuteRupees: Int = 1,
    val paidUntilSeconds: Long = 60L,
    val secondsUntilNextHeartbeat: Int = 15,
    val heartbeatCount: Int = 0,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isSyncingHeartbeat: Boolean = false,
    val isEnding: Boolean = false,
    val isEnded: Boolean = false,
    val errorMessage: String? = null
) {
    companion object {
        fun fromSession(session: CallSession): InCallUiState = InCallUiState(
            callId = session.callId,
            listenerId = session.listenerId,
            listenerName = session.listenerName,
            elapsedSeconds = session.elapsedSeconds,
            remainingBalanceRupees = session.remainingBalanceRupees,
            totalBilledRupees = session.totalBilledRupees,
            billedMinutes = session.billedMinutes,
            ratePerMinuteRupees = session.ratePerMinuteRupees,
            paidUntilSeconds = session.paidUntilSeconds,
            isEnded = session.endReason != null
        )
    }
}

sealed interface InCallEffect {
    data class CallFinished(val summary: CallSummary) : InCallEffect
}
