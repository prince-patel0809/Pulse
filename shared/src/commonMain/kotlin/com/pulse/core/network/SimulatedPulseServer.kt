package com.pulse.core.network

import com.pulse.core.model.AppResult
import com.pulse.core.model.PulseError
import com.pulse.core.network.dto.AuthResponseDto
import com.pulse.core.network.dto.AuthUserDto
import com.pulse.core.network.dto.AuthWalletDto
import com.pulse.core.network.dto.CallDto
import com.pulse.core.network.dto.CallResponseDto
import com.pulse.core.network.dto.HealthResponseDto
import com.pulse.core.network.dto.ListenerDto
import com.pulse.core.network.dto.ListenersResponseDto
import com.pulse.core.network.dto.OtpRequestDto
import com.pulse.core.network.dto.OtpResponseDto
import com.pulse.core.network.dto.OtpVerifyRequestDto
import com.pulse.core.network.dto.StartCallRequestDto
import com.pulse.core.network.dto.TopUpRequestDto
import com.pulse.core.network.dto.TopUpResponseDto
import com.pulse.core.network.dto.WalletResponseDto
import com.pulse.core.network.dto.WalletTransactionDto
import com.pulse.core.platform.PlatformInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Deterministic in-memory mirror of the Pulse backend API for offline unit testing.
 * Mirrors every endpoint, status, error code, and idempotency behavior from Pulse-API-Documentation.pdf.
 */
class SimulatedPulseServer(
    private val clockMillis: () -> Long = { PlatformInfo.currentTimeMillis() },
    private val simulatedLatencyMillis: Long = 100L
) : PulseApi {

    private data class OtpRecord(
        val code: String,
        val expiresAtMillis: Long
    )

    private data class UserAccount(
        val userId: String,
        val phone: String,
        val name: String,
        var balanceRupees: Int,
        val topUpByIdempotencyKey: MutableMap<String, TopUpResponseDto> = mutableMapOf()
    )

    private data class ActiveCallRecord(
        val callId: String,
        val userId: String,
        val listenerId: String,
        val listenerName: String,
        val ratePerMinute: Int,
        val startedAtMillis: Long,
        var billedMinutes: Int,
        var totalCharged: Int,
        var status: String,
        var endReason: String? = null,
        var finalDurationSeconds: Long? = null
    )

    private val mutex = Mutex()
    private val otpByPhone = mutableMapOf<String, OtpRecord>()
    private val usersByPhone = mutableMapOf<String, UserAccount>()
    private val phoneByToken = mutableMapOf<String, String>()
    private val callsById = mutableMapOf<String, ActiveCallRecord>()
    private val callByIdempotencyKey = mutableMapOf<String, CallResponseDto>()
    private var idSequence = 100

    private val seededListeners = listOf(
        ListenerDto(
            id = SEEDED_LISTENER_ID,
            name = "Asha",
            ratePerMinute = 1,
            isAvailable = true
        )
    )

    init {
        val seeded = UserAccount(
            userId = SEEDED_USER_ID,
            phone = SEEDED_CALLER_PHONE,
            name = "Demo Caller",
            balanceRupees = 0
        )
        usersByPhone[SEEDED_CALLER_PHONE] = seeded
    }

    private suspend fun simulateLatency() {
        if (simulatedLatencyMillis > 0L) delay(simulatedLatencyMillis)
    }

    override suspend fun checkHealth(): AppResult<HealthResponseDto> {
        return AppResult.Success(HealthResponseDto(status = "ok", database = "connected"))
    }

    override suspend fun requestOtp(request: OtpRequestDto): AppResult<OtpResponseDto> {
        simulateLatency()
        return mutex.withLock {
            val now = clockMillis()
            val code = if (request.phone == SEEDED_CALLER_PHONE) "123456" else "482910"
            otpByPhone[request.phone] = OtpRecord(
                code = code,
                expiresAtMillis = now + OTP_EXPIRY_SECONDS * 1000L
            )
            AppResult.Success(
                OtpResponseDto(
                    phone = request.phone,
                    expiresAt = "2026-12-05T07:05:00.000Z",
                    message = "OTP generated (mock SMS)",
                    devCode = code
                )
            )
        }
    }

    override suspend fun verifyOtp(request: OtpVerifyRequestDto): AppResult<AuthResponseDto> {
        simulateLatency()
        return mutex.withLock {
            val record = otpByPhone[request.phone]
                ?: return@withLock AppResult.Failure(PulseError.InvalidOtp("OTP not found. Request a new code."))
            if (clockMillis() > record.expiresAtMillis) {
                otpByPhone.remove(request.phone)
                return@withLock AppResult.Failure(PulseError.InvalidOtp("OTP expired. Request a new code."))
            }
            if (record.code != request.code) {
                return@withLock AppResult.Failure(PulseError.InvalidOtp("Invalid OTP code."))
            }
            otpByPhone.remove(request.phone)

            val user = usersByPhone.getOrPut(request.phone) {
                idSequence++
                UserAccount(
                    userId = "usr_$idSequence",
                    phone = request.phone,
                    name = "Demo Caller",
                    balanceRupees = 0
                )
            }
            idSequence++
            val token = "mock_jwt_${user.userId}_$idSequence"
            phoneByToken[token] = user.phone

            AppResult.Success(
                AuthResponseDto(
                    token = token,
                    user = AuthUserDto(id = user.userId, phone = user.phone, name = user.name),
                    wallet = AuthWalletDto(balance = user.balanceRupees, currency = "INR")
                )
            )
        }
    }

    override suspend fun logout(accessToken: String) {
        mutex.withLock { phoneByToken.remove(accessToken) }
    }

    override suspend fun getWallet(accessToken: String): AppResult<WalletResponseDto> {
        return mutex.withLock {
            val user = authenticate(accessToken) ?: return@withLock AppResult.Failure(PulseError.Unauthorized())
            AppResult.Success(WalletResponseDto(balance = user.balanceRupees, currency = "INR"))
        }
    }

    override suspend fun topUpWallet(
        accessToken: String,
        request: TopUpRequestDto,
        idempotencyKey: String?
    ): AppResult<TopUpResponseDto> {
        simulateLatency()
        return mutex.withLock {
            val user = authenticate(accessToken) ?: return@withLock AppResult.Failure(PulseError.Unauthorized())
            if (request.amount !in 1..100_000) {
                return@withLock AppResult.Failure(PulseError.Validation("Amount must be between 1 and 100000."))
            }
            if (!idempotencyKey.isNullOrBlank()) {
                user.topUpByIdempotencyKey[idempotencyKey]?.let { cached ->
                    return@withLock AppResult.Success(cached.copy(idempotent = true))
                }
            }
            user.balanceRupees += request.amount
            idSequence++
            val response = TopUpResponseDto(
                balance = user.balanceRupees,
                currency = "INR",
                idempotent = false,
                transaction = WalletTransactionDto(
                    id = "txn_$idSequence",
                    type = "TOPUP",
                    amount = request.amount,
                    balanceAfter = user.balanceRupees
                )
            )
            if (!idempotencyKey.isNullOrBlank()) {
                user.topUpByIdempotencyKey[idempotencyKey] = response
            }
            AppResult.Success(response)
        }
    }

    override suspend fun getListeners(accessToken: String): AppResult<ListenersResponseDto> {
        return mutex.withLock {
            if (authenticate(accessToken) == null) return@withLock AppResult.Failure(PulseError.Unauthorized())
            AppResult.Success(ListenersResponseDto(listeners = seededListeners))
        }
    }

    override suspend fun startCall(
        accessToken: String,
        request: StartCallRequestDto,
        idempotencyKey: String?
    ): AppResult<CallResponseDto> {
        simulateLatency()
        return mutex.withLock {
            val user = authenticate(accessToken) ?: return@withLock AppResult.Failure(PulseError.Unauthorized())
            if (!idempotencyKey.isNullOrBlank()) {
                callByIdempotencyKey["${user.userId}:$idempotencyKey"]?.let { cached ->
                    return@withLock AppResult.Success(cached.copy(idempotent = true))
                }
            }

            val existingActive = callsById.values.firstOrNull {
                it.userId == user.userId && it.status == STATUS_ACTIVE
            }
            if (existingActive != null) {
                if (existingActive.listenerId == request.listenerId) {
                    return@withLock AppResult.Success(
                        CallResponseDto(
                            call = existingActive.toDto(elapsedSeconds = 0L),
                            balance = user.balanceRupees,
                            idempotent = true
                        )
                    )
                }
                return@withLock AppResult.Failure(PulseError.CallConflict("Caller already has an active call."))
            }

            val listener = seededListeners.firstOrNull { it.id == request.listenerId }
                ?: return@withLock AppResult.Failure(PulseError.NotFound("Listener not found."))
            if (user.balanceRupees < listener.ratePerMinute) {
                return@withLock AppResult.Failure(
                    PulseError.InsufficientBalance(
                        currentBalance = user.balanceRupees,
                        requiredAmount = listener.ratePerMinute
                    )
                )
            }

            user.balanceRupees -= listener.ratePerMinute
            idSequence++
            val call = ActiveCallRecord(
                callId = "call_$idSequence",
                userId = user.userId,
                listenerId = listener.id,
                listenerName = listener.name,
                ratePerMinute = listener.ratePerMinute,
                startedAtMillis = clockMillis(),
                billedMinutes = 1,
                totalCharged = listener.ratePerMinute,
                status = STATUS_ACTIVE
            )
            callsById[call.callId] = call
            val response = CallResponseDto(
                call = call.toDto(elapsedSeconds = 0L),
                balance = user.balanceRupees,
                idempotent = false
            )
            if (!idempotencyKey.isNullOrBlank()) {
                callByIdempotencyKey["${user.userId}:$idempotencyKey"] = response
            }
            AppResult.Success(response)
        }
    }

    override suspend fun sendHeartbeat(
        accessToken: String,
        callId: String
    ): AppResult<CallResponseDto> {
        return mutex.withLock {
            val user = authenticate(accessToken) ?: return@withLock AppResult.Failure(PulseError.Unauthorized())
            val call = callsById[callId] ?: return@withLock AppResult.Failure(PulseError.NotFound("Call not found."))
            if (call.userId != user.userId) return@withLock AppResult.Failure(PulseError.Unauthorized())

            if (call.status == STATUS_ENDED) {
                return@withLock AppResult.Success(
                    CallResponseDto(
                        call = call.toDto(call.finalDurationSeconds ?: 0L),
                        balance = user.balanceRupees,
                        autoEnded = call.endReason == END_REASON_INSUFFICIENT_BALANCE
                    )
                )
            }

            val elapsedSeconds = ((clockMillis() - call.startedAtMillis) / 1000L).coerceAtLeast(0L)
            val startedMinute = (elapsedSeconds / 60L).toInt() + 1

            if (startedMinute > call.billedMinutes) {
                val needed = startedMinute - call.billedMinutes
                for (i in 1..needed) {
                    if (user.balanceRupees >= call.ratePerMinute) {
                        user.balanceRupees -= call.ratePerMinute
                        call.billedMinutes += 1
                        call.totalCharged += call.ratePerMinute
                    } else {
                        call.status = STATUS_ENDED
                        call.endReason = END_REASON_INSUFFICIENT_BALANCE
                        call.finalDurationSeconds = elapsedSeconds
                        return@withLock AppResult.Success(
                            CallResponseDto(
                                call = call.toDto(elapsedSeconds),
                                balance = user.balanceRupees,
                                autoEnded = true
                            )
                        )
                    }
                }
            }

            AppResult.Success(
                CallResponseDto(
                    call = call.toDto(elapsedSeconds),
                    balance = user.balanceRupees,
                    autoEnded = false
                )
            )
        }
    }

    override suspend fun endCall(
        accessToken: String,
        callId: String
    ): AppResult<CallResponseDto> {
        simulateLatency()
        return mutex.withLock {
            val user = authenticate(accessToken) ?: return@withLock AppResult.Failure(PulseError.Unauthorized())
            val call = callsById[callId] ?: return@withLock AppResult.Failure(PulseError.NotFound("Call not found."))
            if (call.userId != user.userId) return@withLock AppResult.Failure(PulseError.Unauthorized())

            if (call.status == STATUS_ENDED) {
                return@withLock AppResult.Success(
                    CallResponseDto(
                        call = call.toDto(call.finalDurationSeconds ?: 0L),
                        balance = user.balanceRupees,
                        idempotent = true
                    )
                )
            }

            val elapsedSeconds = ((clockMillis() - call.startedAtMillis) / 1000L).coerceAtLeast(0L)
            val startedMinute = (elapsedSeconds / 60L).toInt() + 1
            if (startedMinute > call.billedMinutes) {
                val needed = startedMinute - call.billedMinutes
                for (i in 1..needed) {
                    if (user.balanceRupees >= call.ratePerMinute) {
                        user.balanceRupees -= call.ratePerMinute
                        call.billedMinutes += 1
                        call.totalCharged += call.ratePerMinute
                    } else {
                        break
                    }
                }
            }

            call.status = STATUS_ENDED
            call.endReason = END_REASON_CALLER
            call.finalDurationSeconds = elapsedSeconds

            AppResult.Success(
                CallResponseDto(
                    call = call.toDto(elapsedSeconds),
                    balance = user.balanceRupees,
                    idempotent = false
                )
            )
        }
    }

    private fun authenticate(accessToken: String): UserAccount? {
        val phone = phoneByToken[accessToken] ?: return null
        return usersByPhone[phone]
    }

    private fun ActiveCallRecord.toDto(elapsedSeconds: Long): CallDto = CallDto(
        id = callId,
        listenerId = listenerId,
        listenerName = listenerName,
        status = status,
        endReason = endReason,
        elapsedSeconds = elapsedSeconds,
        billedMinutes = billedMinutes,
        totalCharged = totalCharged,
        ratePerMinute = ratePerMinute
    )

    companion object {
        const val SEEDED_CALLER_PHONE = "+910000000001"
        const val SEEDED_USER_ID = "00000000-0000-4000-8000-000000000001"
        const val SEEDED_LISTENER_ID = "11111111-1111-4111-8111-111111111111"
        const val OTP_EXPIRY_SECONDS = 300
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_ENDED = "ENDED"
        const val END_REASON_CALLER = "CALLER_ENDED"
        const val END_REASON_INSUFFICIENT_BALANCE = "INSUFFICIENT_BALANCE"
    }
}
