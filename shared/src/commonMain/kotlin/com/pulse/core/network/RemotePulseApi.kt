package com.pulse.core.network

import com.pulse.core.model.AppResult
import com.pulse.core.model.PulseError
import com.pulse.core.network.dto.ApiErrorEnvelopeDto
import com.pulse.core.network.dto.AuthResponseDto
import com.pulse.core.network.dto.CallResponseDto
import com.pulse.core.network.dto.HealthResponseDto
import com.pulse.core.network.dto.ListenersResponseDto
import com.pulse.core.network.dto.OtpRequestDto
import com.pulse.core.network.dto.OtpResponseDto
import com.pulse.core.network.dto.OtpVerifyRequestDto
import com.pulse.core.network.dto.StartCallRequestDto
import com.pulse.core.network.dto.TopUpRequestDto
import com.pulse.core.network.dto.TopUpResponseDto
import com.pulse.core.network.dto.WalletResponseDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException

/**
 * Production HTTP client implementing [PulseApi] against the live Pulse Backend:
 * https://pulse-backend-rsx4.onrender.com
 */
class RemotePulseApi(
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val client: HttpClient = createPulseHttpClient()
) : PulseApi {

    private val normalizedBaseUrl = baseUrl.trimEnd('/')

    override suspend fun checkHealth(): AppResult<HealthResponseDto> =
        execute {
            client.get("$normalizedBaseUrl/health")
        }

    override suspend fun requestOtp(request: OtpRequestDto): AppResult<OtpResponseDto> =
        execute {
            client.post("$normalizedBaseUrl/auth/otp/request") {
                setBody(request)
            }
        }

    override suspend fun verifyOtp(request: OtpVerifyRequestDto): AppResult<AuthResponseDto> =
        execute {
            client.post("$normalizedBaseUrl/auth/otp/verify") {
                setBody(request)
            }
        }

    override suspend fun logout(accessToken: String) {
        // Stateless Bearer JWT authentication: client discards token locally.
    }

    override suspend fun getWallet(accessToken: String): AppResult<WalletResponseDto> =
        execute {
            client.get("$normalizedBaseUrl/wallet") {
                bearerAuth(accessToken)
            }
        }

    override suspend fun topUpWallet(
        accessToken: String,
        request: TopUpRequestDto,
        idempotencyKey: String?
    ): AppResult<TopUpResponseDto> =
        execute {
            client.post("$normalizedBaseUrl/wallet/topups") {
                bearerAuth(accessToken)
                if (!idempotencyKey.isNullOrBlank()) {
                    header(HEADER_IDEMPOTENCY_KEY, idempotencyKey)
                }
                setBody(request)
            }
        }

    override suspend fun getListeners(accessToken: String): AppResult<ListenersResponseDto> =
        execute {
            client.get("$normalizedBaseUrl/listeners") {
                bearerAuth(accessToken)
            }
        }

    override suspend fun startCall(
        accessToken: String,
        request: StartCallRequestDto,
        idempotencyKey: String?
    ): AppResult<CallResponseDto> =
        execute {
            client.post("$normalizedBaseUrl/calls") {
                bearerAuth(accessToken)
                if (!idempotencyKey.isNullOrBlank()) {
                    header(HEADER_IDEMPOTENCY_KEY, idempotencyKey)
                }
                setBody(request)
            }
        }

    override suspend fun sendHeartbeat(
        accessToken: String,
        callId: String
    ): AppResult<CallResponseDto> =
        execute {
            client.post("$normalizedBaseUrl/calls/$callId/heartbeat") {
                bearerAuth(accessToken)
            }
        }

    override suspend fun endCall(
        accessToken: String,
        callId: String
    ): AppResult<CallResponseDto> =
        execute {
            client.post("$normalizedBaseUrl/calls/$callId/end") {
                bearerAuth(accessToken)
            }
        }

    private fun HttpRequestBuilder.bearerAuth(token: String) {
        header(HttpHeaders.Authorization, "Bearer $token")
    }

    private suspend inline fun <reified T> execute(
        crossinline block: suspend () -> HttpResponse
    ): AppResult<T> {
        return try {
            val response = block()
            if (response.status.isSuccess()) {
                AppResult.Success(response.body<T>())
            } else {
                AppResult.Failure(parseApiError(response))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val detail = t.message?.takeIf { it.isNotBlank() }
                ?: "Unable to reach Pulse server. Please try again."
            AppResult.Failure(PulseError.Network(detail))
        }
    }

    private suspend fun parseApiError(response: HttpResponse): PulseError {
        val rawBody = runCatching { response.bodyAsText() }.getOrNull().orEmpty()
        val parsed = runCatching {
            pulseJson.decodeFromString<ApiErrorEnvelopeDto>(rawBody)
        }.getOrNull()?.error

        if (parsed != null) {
            return when (parsed.code) {
                "INSUFFICIENT_BALANCE" -> PulseError.InsufficientBalance(
                    currentBalance = parsed.details?.balance ?: 0,
                    requiredAmount = parsed.details?.required ?: 1
                )

                "CALL_ALREADY_ACTIVE" -> PulseError.CallConflict(parsed.message)

                "OTP_NOT_FOUND",
                "OTP_EXPIRED",
                "OTP_LOCKED",
                "INVALID_OTP" -> PulseError.InvalidOtp(parsed.message)

                "UNAUTHORIZED" -> PulseError.Unauthorized(parsed.message)

                "LISTENER_NOT_FOUND",
                "WALLET_NOT_FOUND",
                "CALL_NOT_FOUND" -> PulseError.NotFound(parsed.message)

                "VALIDATION_ERROR" -> PulseError.Validation(parsed.message)

                else -> PulseError.Network(parsed.message)
            }
        }

        return when (response.status.value) {
            401 -> PulseError.Unauthorized()
            402 -> PulseError.InsufficientBalance(currentBalance = 0, requiredAmount = 1)
            404 -> PulseError.NotFound("Requested resource was not found.")
            409 -> PulseError.CallConflict()
            in 400..499 -> PulseError.Validation("Request rejected (${response.status.value}).")
            else -> PulseError.Network("Server unavailable (${response.status.value}). Please retry.")
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://pulse-backend-rsx4.onrender.com"
        const val HEADER_IDEMPOTENCY_KEY = "Idempotency-Key"
    }
}
