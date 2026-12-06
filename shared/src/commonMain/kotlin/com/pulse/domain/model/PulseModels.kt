package com.pulse.domain.model

data class OtpChallenge(
    val phone: String,
    val expiresInSeconds: Int,
    val expiresAt: String,
    val message: String,
    val devCode: String?
)

data class UserSession(
    val userId: String,
    val phone: String,
    val userName: String,
    val accessToken: String,
    val initialBalanceRupees: Int
)

data class Wallet(
    val balanceRupees: Int,
    val currency: String = "INR",
    val lastSyncedAtMillis: Long
)

enum class TransactionType {
    TOP_UP,
    CALL_DEBIT
}

data class WalletTransaction(
    val id: String,
    val type: TransactionType,
    val amountRupees: Int,
    val description: String,
    val timestampMillis: Long,
    val balanceAfterRupees: Int
)

enum class ListenerAvailability {
    ONLINE,
    BUSY
}

data class Listener(
    val id: String,
    val name: String,
    val tagline: String,
    val languages: List<String>,
    val ratePerMinuteRupees: Int,
    val rating: Double,
    val totalCalls: Int,
    val availability: ListenerAvailability,
    val isFeatured: Boolean = false
)

enum class CallStatus {
    ACTIVE,
    ENDED
}

enum class CallEndReason {
    CALLER_ENDED,
    ZERO_BALANCE
}

data class CallSession(
    val callId: String,
    val listenerId: String,
    val listenerName: String,
    val status: CallStatus,
    val elapsedSeconds: Long,
    val remainingBalanceRupees: Int,
    val totalBilledRupees: Int,
    val billedMinutes: Int,
    val ratePerMinuteRupees: Int,
    val paidUntilSeconds: Long,
    val endReason: CallEndReason? = null
)

data class CallSummary(
    val callId: String,
    val listenerId: String,
    val listenerName: String,
    val durationSeconds: Long,
    val totalBilledRupees: Int,
    val remainingBalanceRupees: Int,
    val endReason: CallEndReason,
    val endedAtMillis: Long
)
