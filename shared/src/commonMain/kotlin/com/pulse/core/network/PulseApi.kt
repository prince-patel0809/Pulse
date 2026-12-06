package com.pulse.core.network

import com.pulse.core.model.AppResult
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

/**
 * Contract matching Pulse Backend API Reference (`https://pulse-backend-rsx4.onrender.com`):
 * - GET  /health
 * - POST /auth/otp/request
 * - POST /auth/otp/verify
 * - GET  /wallet
 * - POST /wallet/topups
 * - GET  /listeners
 * - POST /calls
 * - POST /calls/:id/heartbeat
 * - POST /calls/:id/end
 */
interface PulseApi {
    suspend fun checkHealth(): AppResult<HealthResponseDto>
    suspend fun requestOtp(request: OtpRequestDto): AppResult<OtpResponseDto>
    suspend fun verifyOtp(request: OtpVerifyRequestDto): AppResult<AuthResponseDto>
    suspend fun logout(accessToken: String)
    suspend fun getWallet(accessToken: String): AppResult<WalletResponseDto>
    suspend fun topUpWallet(
        accessToken: String,
        request: TopUpRequestDto,
        idempotencyKey: String? = null
    ): AppResult<TopUpResponseDto>
    suspend fun getListeners(accessToken: String): AppResult<ListenersResponseDto>
    suspend fun startCall(
        accessToken: String,
        request: StartCallRequestDto,
        idempotencyKey: String? = null
    ): AppResult<CallResponseDto>
    suspend fun sendHeartbeat(accessToken: String, callId: String): AppResult<CallResponseDto>
    suspend fun endCall(accessToken: String, callId: String): AppResult<CallResponseDto>
}
