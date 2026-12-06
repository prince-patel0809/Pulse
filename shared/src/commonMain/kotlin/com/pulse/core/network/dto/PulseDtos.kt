package com.pulse.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class HealthResponseDto(
    val status: String,
    val database: String
)

@Serializable
data class OtpRequestDto(
    val phone: String
)

@Serializable
data class OtpResponseDto(
    val phone: String,
    val expiresAt: String,
    val message: String,
    val devCode: String? = null
)

@Serializable
data class OtpVerifyRequestDto(
    val phone: String,
    val code: String
)

@Serializable
data class AuthUserDto(
    val id: String,
    val phone: String,
    val name: String? = null
)

@Serializable
data class AuthWalletDto(
    val balance: Int,
    val currency: String = "INR"
)

@Serializable
data class AuthResponseDto(
    val token: String,
    val user: AuthUserDto,
    val wallet: AuthWalletDto
)

@Serializable
data class WalletResponseDto(
    val balance: Int,
    val currency: String = "INR",
    val updatedAt: String? = null
)

@Serializable
data class TopUpRequestDto(
    val amount: Int
)

@Serializable
data class WalletTransactionDto(
    val id: String,
    val type: String,
    val amount: Int,
    val balanceAfter: Int,
    val createdAt: String? = null
)

@Serializable
data class TopUpResponseDto(
    val balance: Int,
    val currency: String = "INR",
    val idempotent: Boolean = false,
    val transaction: WalletTransactionDto
)

@Serializable
data class ListenerDto(
    val id: String,
    val name: String,
    val ratePerMinute: Int,
    val isAvailable: Boolean
)

@Serializable
data class ListenersResponseDto(
    val listeners: List<ListenerDto>
)

@Serializable
data class StartCallRequestDto(
    @SerialName("listener_id")
    val listenerId: String
)

@Serializable
data class CallDto(
    val id: String,
    val listenerId: String? = null,
    val listenerName: String? = null,
    val status: String,
    val startedAt: String? = null,
    val endedAt: String? = null,
    val endReason: String? = null,
    val elapsedSeconds: Long = 0L,
    val billedMinutes: Int = 1,
    val totalCharged: Int = 1,
    val ratePerMinute: Int = 1
)

@Serializable
data class CallResponseDto(
    val call: CallDto,
    val balance: Int,
    val idempotent: Boolean = false,
    val autoEnded: Boolean = false
)

@Serializable
data class ApiErrorDetailsDto(
    val balance: Int? = null,
    val required: Int? = null
)

@Serializable
data class ApiErrorBodyDto(
    val code: String,
    val message: String,
    val details: ApiErrorDetailsDto? = null
)

@Serializable
data class ApiErrorEnvelopeDto(
    val error: ApiErrorBodyDto
)
