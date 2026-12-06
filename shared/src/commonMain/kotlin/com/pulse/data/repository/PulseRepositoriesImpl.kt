package com.pulse.data.repository

import com.pulse.core.model.AppResult
import com.pulse.core.model.PulseError
import com.pulse.core.model.map
import com.pulse.core.model.onSuccess
import com.pulse.core.network.PulseApi
import com.pulse.core.network.dto.OtpRequestDto
import com.pulse.core.network.dto.OtpVerifyRequestDto
import com.pulse.core.network.dto.StartCallRequestDto
import com.pulse.core.network.dto.TopUpRequestDto
import com.pulse.core.platform.PlatformInfo
import com.pulse.data.mapper.toCallSession
import com.pulse.data.mapper.toCallSummary
import com.pulse.data.mapper.toDomain
import com.pulse.domain.model.CallSession
import com.pulse.domain.model.CallSummary
import com.pulse.domain.model.Listener
import com.pulse.domain.model.OtpChallenge
import com.pulse.domain.model.TransactionType
import com.pulse.domain.model.UserSession
import com.pulse.domain.model.Wallet
import com.pulse.domain.model.WalletTransaction
import com.pulse.domain.repository.AuthRepository
import com.pulse.domain.repository.CallRepository
import com.pulse.domain.repository.ListenerRepository
import com.pulse.domain.repository.WalletRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class AuthRepositoryImpl(
    private val api: PulseApi
) : AuthRepository {

    private val _session = MutableStateFlow<UserSession?>(null)
    override val session: StateFlow<UserSession?> = _session.asStateFlow()

    override suspend fun checkHealth(): AppResult<String> {
        return api.checkHealth().map { "${it.status} • DB ${it.database}" }
    }

    override suspend fun requestOtp(phone: String): AppResult<OtpChallenge> {
        return api.requestOtp(OtpRequestDto(phone)).map { it.toDomain() }
    }

    override suspend fun verifyOtp(phone: String, code: String): AppResult<UserSession> {
        return api.verifyOtp(OtpVerifyRequestDto(phone, code))
            .map { it.toDomain() }
            .onSuccess { _session.value = it }
    }

    override suspend fun logout() {
        val currentToken = _session.value?.accessToken
        if (currentToken != null) {
            api.logout(currentToken)
        }
        _session.value = null
    }
}

class WalletRepositoryImpl(
    private val api: PulseApi,
    private val authRepository: AuthRepository
) : WalletRepository {

    private val _wallet = MutableStateFlow(Wallet(balanceRupees = 0, lastSyncedAtMillis = 0L))
    override val wallet: StateFlow<Wallet> = _wallet.asStateFlow()

    private val _transactions = MutableStateFlow<List<WalletTransaction>>(emptyList())
    override val transactions: StateFlow<List<WalletTransaction>> = _transactions.asStateFlow()

    override fun setInitialBalance(balanceRupees: Int) {
        _wallet.value = Wallet(
            balanceRupees = balanceRupees,
            lastSyncedAtMillis = PlatformInfo.currentTimeMillis()
        )
    }

    override fun recordCallDebit(summary: CallSummary) {
        _wallet.update {
            it.copy(
                balanceRupees = summary.remainingBalanceRupees,
                lastSyncedAtMillis = summary.endedAtMillis
            )
        }
        if (summary.totalBilledRupees > 0) {
            val entry = WalletTransaction(
                id = "call_debit_${summary.callId}",
                type = TransactionType.CALL_DEBIT,
                amountRupees = summary.totalBilledRupees,
                description = "Audio call with ${summary.listenerName}",
                timestampMillis = summary.endedAtMillis,
                balanceAfterRupees = summary.remainingBalanceRupees
            )
            _transactions.update { list ->
                if (list.any { it.id == entry.id }) list else listOf(entry) + list
            }
        }
    }

    override fun clearSessionData() {
        _wallet.value = Wallet(balanceRupees = 0, lastSyncedAtMillis = 0L)
        _transactions.value = emptyList()
    }

    override suspend fun refreshWallet(): AppResult<Wallet> {
        val token = authRepository.session.value?.accessToken
            ?: return AppResult.Failure(PulseError.Unauthorized())
        return api.getWallet(token)
            .map { it.toDomain() }
            .onSuccess { _wallet.value = it }
    }

    override suspend fun topUp(amountRupees: Int, idempotencyKey: String?): AppResult<Wallet> {
        val token = authRepository.session.value?.accessToken
            ?: return AppResult.Failure(PulseError.Unauthorized())
        return api.topUpWallet(token, TopUpRequestDto(amountRupees), idempotencyKey)
            .onSuccess { dto ->
                _wallet.value = Wallet(
                    balanceRupees = dto.balance,
                    currency = dto.currency,
                    lastSyncedAtMillis = PlatformInfo.currentTimeMillis()
                )
                val txn = dto.transaction.toDomain()
                _transactions.update { list ->
                    if (list.any { it.id == txn.id }) list else listOf(txn) + list
                }
            }
            .map { dto ->
                Wallet(
                    balanceRupees = dto.balance,
                    currency = dto.currency,
                    lastSyncedAtMillis = PlatformInfo.currentTimeMillis()
                )
            }
    }
}

class ListenerRepositoryImpl(
    private val api: PulseApi,
    private val authRepository: AuthRepository
) : ListenerRepository {

    private val _listeners = MutableStateFlow<List<Listener>>(emptyList())
    override val listeners: StateFlow<List<Listener>> = _listeners.asStateFlow()

    override suspend fun refreshListeners(): AppResult<List<Listener>> {
        val token = authRepository.session.value?.accessToken
            ?: return AppResult.Failure(PulseError.Unauthorized())
        return api.getListeners(token)
            .map { response -> response.listeners.map { it.toDomain() } }
            .onSuccess { _listeners.value = it }
    }

    override fun getListenerById(id: String): Listener? {
        return _listeners.value.firstOrNull { it.id == id }
    }
}

class CallRepositoryImpl(
    private val api: PulseApi,
    private val authRepository: AuthRepository
) : CallRepository {

    private val _callHistory = MutableStateFlow<List<CallSummary>>(emptyList())
    override val callHistory: StateFlow<List<CallSummary>> = _callHistory.asStateFlow()

    override fun recordCompletedCall(summary: CallSummary) {
        _callHistory.update { list ->
            if (list.any { it.callId == summary.callId }) list else listOf(summary) + list
        }
    }

    override fun clearSessionData() {
        _callHistory.value = emptyList()
    }

    override suspend fun startCall(
        listenerId: String,
        idempotencyKey: String?
    ): AppResult<CallSession> {
        val token = authRepository.session.value?.accessToken
            ?: return AppResult.Failure(PulseError.Unauthorized())
        return api.startCall(token, StartCallRequestDto(listenerId), idempotencyKey)
            .map { it.toCallSession(fallbackListenerId = listenerId) }
    }

    override suspend fun sendHeartbeat(
        callId: String,
        fallbackListenerId: String,
        fallbackListenerName: String
    ): AppResult<CallSession> {
        val token = authRepository.session.value?.accessToken
            ?: return AppResult.Failure(PulseError.Unauthorized())
        return api.sendHeartbeat(token, callId)
            .map {
                it.toCallSession(
                    fallbackListenerId = fallbackListenerId,
                    fallbackListenerName = fallbackListenerName
                )
            }
    }

    override suspend fun endCall(
        callId: String,
        fallbackListenerId: String,
        fallbackListenerName: String
    ): AppResult<CallSummary> {
        val token = authRepository.session.value?.accessToken
            ?: return AppResult.Failure(PulseError.Unauthorized())
        return api.endCall(token, callId)
            .map {
                it.toCallSummary(
                    fallbackListenerId = fallbackListenerId,
                    fallbackListenerName = fallbackListenerName
                )
            }
            .onSuccess { recordCompletedCall(it) }
    }
}
