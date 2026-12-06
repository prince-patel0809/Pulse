package com.pulse.data.mapper

import com.pulse.core.network.SimulatedPulseServer
import com.pulse.core.network.dto.AuthResponseDto
import com.pulse.core.network.dto.CallResponseDto
import com.pulse.core.network.dto.ListenerDto
import com.pulse.core.network.dto.OtpResponseDto
import com.pulse.core.network.dto.WalletResponseDto
import com.pulse.core.network.dto.WalletTransactionDto
import com.pulse.core.platform.PlatformInfo
import com.pulse.domain.model.CallEndReason
import com.pulse.domain.model.CallSession
import com.pulse.domain.model.CallStatus
import com.pulse.domain.model.CallSummary
import com.pulse.domain.model.Listener
import com.pulse.domain.model.ListenerAvailability
import com.pulse.domain.model.OtpChallenge
import com.pulse.domain.model.TransactionType
import com.pulse.domain.model.UserSession
import com.pulse.domain.model.Wallet
import com.pulse.domain.model.WalletTransaction

fun OtpResponseDto.toDomain(): OtpChallenge = OtpChallenge(
    phone = phone,
    expiresInSeconds = SimulatedPulseServer.OTP_EXPIRY_SECONDS,
    expiresAt = expiresAt,
    message = message,
    devCode = devCode
)

fun AuthResponseDto.toDomain(): UserSession = UserSession(
    userId = user.id,
    phone = user.phone,
    userName = user.name?.takeIf { it.isNotBlank() } ?: "Pulse Caller",
    accessToken = token,
    initialBalanceRupees = wallet.balance
)

fun WalletResponseDto.toDomain(): Wallet = Wallet(
    balanceRupees = balance,
    currency = currency,
    lastSyncedAtMillis = PlatformInfo.currentTimeMillis()
)

fun WalletTransactionDto.toDomain(): WalletTransaction = WalletTransaction(
    id = id,
    type = if (type.equals("TOPUP", ignoreCase = true) || type.equals("TOP_UP", ignoreCase = true)) {
        TransactionType.TOP_UP
    } else {
        TransactionType.CALL_DEBIT
    },
    amountRupees = amount,
    description = if (type.equals("TOPUP", ignoreCase = true)) "Wallet Top-up" else "Audio Call Charge",
    timestampMillis = PlatformInfo.currentTimeMillis(),
    balanceAfterRupees = balanceAfter
)

fun ListenerDto.toDomain(): Listener {
    val isAsha = name.equals("Asha", ignoreCase = true)
    return Listener(
        id = id,
        name = name,
        tagline = if (isAsha) {
            "Calm, empathetic listener • Verified seeded Pulse listener"
        } else {
            "Verified Pulse audio listener"
        },
        languages = if (isAsha) listOf("English", "Hindi") else listOf("English"),
        ratePerMinuteRupees = ratePerMinute,
        rating = 4.9,
        totalCalls = if (isAsha) 1420 else 250,
        availability = if (isAvailable) ListenerAvailability.ONLINE else ListenerAvailability.BUSY,
        isFeatured = isAsha
    )
}

fun CallResponseDto.toCallSession(
    fallbackListenerId: String = "",
    fallbackListenerName: String = "Listener"
): CallSession = CallSession(
    callId = call.id,
    listenerId = call.listenerId ?: fallbackListenerId,
    listenerName = call.listenerName ?: fallbackListenerName,
    status = if (call.status.equals(SimulatedPulseServer.STATUS_ENDED, ignoreCase = true)) {
        CallStatus.ENDED
    } else {
        CallStatus.ACTIVE
    },
    elapsedSeconds = call.elapsedSeconds,
    remainingBalanceRupees = balance,
    totalBilledRupees = call.totalCharged,
    billedMinutes = call.billedMinutes,
    ratePerMinuteRupees = call.ratePerMinute,
    paidUntilSeconds = call.billedMinutes * 60L,
    endReason = call.endReason?.toCallEndReason() ?: if (autoEnded) CallEndReason.ZERO_BALANCE else null
)

fun CallResponseDto.toCallSummary(
    fallbackListenerId: String = "",
    fallbackListenerName: String = "Listener"
): CallSummary = CallSummary(
    callId = call.id,
    listenerId = call.listenerId ?: fallbackListenerId,
    listenerName = call.listenerName ?: fallbackListenerName,
    durationSeconds = call.elapsedSeconds,
    totalBilledRupees = call.totalCharged,
    remainingBalanceRupees = balance,
    endReason = call.endReason?.toCallEndReason()
        ?: if (autoEnded) CallEndReason.ZERO_BALANCE else CallEndReason.CALLER_ENDED,
    endedAtMillis = PlatformInfo.currentTimeMillis()
)

private fun String.toCallEndReason(): CallEndReason =
    if (equals(SimulatedPulseServer.END_REASON_INSUFFICIENT_BALANCE, ignoreCase = true) ||
        equals("ZERO_BALANCE", ignoreCase = true)
    ) {
        CallEndReason.ZERO_BALANCE
    } else {
        CallEndReason.CALLER_ENDED
    }
