package com.pulse.domain.repository

import com.pulse.core.model.AppResult
import com.pulse.domain.model.CallSession
import com.pulse.domain.model.CallSummary
import com.pulse.domain.model.Listener
import com.pulse.domain.model.OtpChallenge
import com.pulse.domain.model.UserSession
import com.pulse.domain.model.Wallet
import com.pulse.domain.model.WalletTransaction
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val session: StateFlow<UserSession?>
    suspend fun checkHealth(): AppResult<String>
    suspend fun requestOtp(phone: String): AppResult<OtpChallenge>
    suspend fun verifyOtp(phone: String, code: String): AppResult<UserSession>
    suspend fun logout()
}

interface WalletRepository {
    val wallet: StateFlow<Wallet>
    val transactions: StateFlow<List<WalletTransaction>>
    fun setInitialBalance(balanceRupees: Int)
    fun recordCallDebit(summary: CallSummary)
    fun clearSessionData()
    suspend fun refreshWallet(): AppResult<Wallet>
    suspend fun topUp(amountRupees: Int, idempotencyKey: String? = null): AppResult<Wallet>
}

interface ListenerRepository {
    val listeners: StateFlow<List<Listener>>
    suspend fun refreshListeners(): AppResult<List<Listener>>
    fun getListenerById(id: String): Listener?
}

interface CallRepository {
    val callHistory: StateFlow<List<CallSummary>>
    fun recordCompletedCall(summary: CallSummary)
    fun clearSessionData()
    suspend fun startCall(listenerId: String, idempotencyKey: String? = null): AppResult<CallSession>
    suspend fun sendHeartbeat(
        callId: String,
        fallbackListenerId: String = "",
        fallbackListenerName: String = "Listener"
    ): AppResult<CallSession>
    suspend fun endCall(
        callId: String,
        fallbackListenerId: String = "",
        fallbackListenerName: String = "Listener"
    ): AppResult<CallSummary>
}
