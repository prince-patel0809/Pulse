package com.pulse.domain.usecase

import com.pulse.core.model.AppResult
import com.pulse.core.model.Formatters
import com.pulse.core.model.PulseError
import com.pulse.domain.model.CallSession
import com.pulse.domain.model.CallStatus
import com.pulse.domain.model.CallSummary
import com.pulse.domain.model.OtpChallenge
import com.pulse.domain.model.UserSession
import com.pulse.domain.model.Wallet
import com.pulse.domain.repository.AuthRepository
import com.pulse.domain.repository.CallRepository
import com.pulse.domain.repository.ListenerRepository
import com.pulse.domain.repository.WalletRepository

class RequestOtpUseCase(private val authRepository: AuthRepository) {
    suspend operator fun invoke(rawPhone: String): AppResult<OtpChallenge> {
        val normalized = Formatters.normalizePhone(rawPhone)
        if (!normalized.matches(E164_REGEX)) {
            return AppResult.Failure(
                PulseError.Validation("Enter a valid E.164 phone number (e.g. +910000000001).")
            )
        }
        return authRepository.requestOtp(normalized)
    }

    private companion object {
        val E164_REGEX = Regex("^\\+[1-9]\\d{7,14}$")
    }
}

class VerifyOtpUseCase(
    private val authRepository: AuthRepository,
    private val walletRepository: WalletRepository,
    private val listenerRepository: ListenerRepository
) {
    suspend operator fun invoke(rawPhone: String, code: String): AppResult<UserSession> {
        val normalized = Formatters.normalizePhone(rawPhone)
        val trimmedCode = code.trim()
        if (trimmedCode.length != 6 || !trimmedCode.all { it.isDigit() }) {
            return AppResult.Failure(PulseError.Validation("Enter the 6-digit numeric OTP code."))
        }
        val result = authRepository.verifyOtp(normalized, trimmedCode)
        if (result is AppResult.Success) {
            walletRepository.setInitialBalance(result.data.initialBalanceRupees)
            walletRepository.refreshWallet()
            listenerRepository.refreshListeners()
        }
        return result
    }
}

class TopUpWalletUseCase(private val walletRepository: WalletRepository) {
    suspend operator fun invoke(
        amountRupees: Int,
        idempotencyKey: String? = null
    ): AppResult<Wallet> {
        if (amountRupees <= 0) {
            return AppResult.Failure(PulseError.Validation("Top-up amount must be at least ₹1."))
        }
        if (amountRupees > 100_000) {
            return AppResult.Failure(PulseError.Validation("Maximum single top-up is ₹100,000."))
        }
        return walletRepository.topUp(amountRupees, idempotencyKey)
    }
}

class StartCallUseCase(
    private val callRepository: CallRepository,
    private val walletRepository: WalletRepository
) {
    suspend operator fun invoke(
        listenerId: String,
        idempotencyKey: String? = null
    ): AppResult<CallSession> {
        val result = callRepository.startCall(listenerId, idempotencyKey)
        if (result is AppResult.Success) {
            walletRepository.setInitialBalance(result.data.remainingBalanceRupees)
        }
        return result
    }
}

class SendHeartbeatUseCase(
    private val callRepository: CallRepository,
    private val walletRepository: WalletRepository
) {
    suspend operator fun invoke(
        callId: String,
        listenerId: String,
        listenerName: String
    ): AppResult<CallSession> {
        val result = callRepository.sendHeartbeat(
            callId = callId,
            fallbackListenerId = listenerId,
            fallbackListenerName = listenerName
        )
        if (result is AppResult.Success) {
            val session = result.data
            walletRepository.setInitialBalance(session.remainingBalanceRupees)
            if (session.status == CallStatus.ENDED) {
                val summary = CallSummary(
                    callId = session.callId,
                    listenerId = session.listenerId,
                    listenerName = session.listenerName,
                    durationSeconds = session.elapsedSeconds,
                    totalBilledRupees = session.totalBilledRupees,
                    remainingBalanceRupees = session.remainingBalanceRupees,
                    endReason = session.endReason ?: com.pulse.domain.model.CallEndReason.ZERO_BALANCE,
                    endedAtMillis = com.pulse.core.platform.PlatformInfo.currentTimeMillis()
                )
                callRepository.recordCompletedCall(summary)
                walletRepository.recordCallDebit(summary)
            }
        }
        return result
    }
}

class EndCallUseCase(
    private val callRepository: CallRepository,
    private val walletRepository: WalletRepository
) {
    suspend operator fun invoke(
        callId: String,
        listenerId: String,
        listenerName: String
    ): AppResult<CallSummary> {
        val result = callRepository.endCall(
            callId = callId,
            fallbackListenerId = listenerId,
            fallbackListenerName = listenerName
        )
        if (result is AppResult.Success) {
            walletRepository.recordCallDebit(result.data)
            walletRepository.refreshWallet()
        }
        return result
    }
}
