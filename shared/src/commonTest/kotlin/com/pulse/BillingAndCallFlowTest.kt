package com.pulse

import com.pulse.app.di.AppContainer
import com.pulse.core.model.AppResult
import com.pulse.core.model.PulseError
import com.pulse.core.network.RemotePulseApi
import com.pulse.core.network.SimulatedPulseServer
import com.pulse.core.network.createPulseHttpClient
import com.pulse.core.network.dto.OtpRequestDto
import com.pulse.core.network.dto.OtpVerifyRequestDto
import com.pulse.core.network.dto.StartCallRequestDto
import com.pulse.core.network.dto.TopUpRequestDto
import com.pulse.domain.model.Listener
import com.pulse.domain.model.ListenerAvailability
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BillingAndCallFlowTest {

    private val testDispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun authenticateSeededCaller(server: SimulatedPulseServer): String {
        val otpRes = server.requestOtp(OtpRequestDto(SimulatedPulseServer.SEEDED_CALLER_PHONE))
        assertIs<AppResult.Success<*>>(otpRes)
        val devCode = (otpRes as AppResult.Success).data.devCode!!

        val authRes = server.verifyOtp(
            OtpVerifyRequestDto(
                phone = SimulatedPulseServer.SEEDED_CALLER_PHONE,
                code = devCode
            )
        )
        assertIs<AppResult.Success<*>>(authRes)
        return (authRes as AppResult.Success).data.token
    }

    @Test
    fun doubleHeartbeatInSameMinuteChargesOnlyOnce() = runTest(testDispatcher) {
        var nowMillis = 1_000_000L
        val server = SimulatedPulseServer(
            clockMillis = { nowMillis },
            simulatedLatencyMillis = 0L
        )
        val token = authenticateSeededCaller(server)
        server.topUpWallet(token, TopUpRequestDto(amount = 5))

        val start = server.startCall(token, StartCallRequestDto(SimulatedPulseServer.SEEDED_LISTENER_ID))
        assertIs<AppResult.Success<*>>(start)
        val callId = (start as AppResult.Success).data.call.id
        assertEquals(1, start.data.call.totalCharged)
        assertEquals(4, start.data.balance)

        // First heartbeat at 15s (still minute 1)
        nowMillis += 15_000L
        val hb1 = server.sendHeartbeat(token, callId) as AppResult.Success
        assertEquals(1, hb1.data.call.totalCharged)
        assertEquals(4, hb1.data.balance)

        // Second heartbeat at 30s (same minute 1) -> must still bill only ₹1
        nowMillis += 15_000L
        val hb2 = server.sendHeartbeat(token, callId) as AppResult.Success
        assertEquals(1, hb2.data.call.totalCharged)
        assertEquals(4, hb2.data.balance)
        assertEquals(SimulatedPulseServer.STATUS_ACTIVE, hb2.data.call.status)
    }

    @Test
    fun sixtyOneSecondCallBillsTwoRupees() = runTest(testDispatcher) {
        var nowMillis = 1_000_000L
        val server = SimulatedPulseServer(
            clockMillis = { nowMillis },
            simulatedLatencyMillis = 0L
        )
        val token = authenticateSeededCaller(server)
        server.topUpWallet(token, TopUpRequestDto(amount = 5))

        val start = server.startCall(token, StartCallRequestDto(SimulatedPulseServer.SEEDED_LISTENER_ID)) as AppResult.Success
        val callId = start.data.call.id

        // Advance to 61 seconds (started minute 2)
        nowMillis += 61_000L
        val hb = server.sendHeartbeat(token, callId) as AppResult.Success
        assertEquals(2, hb.data.call.totalCharged)
        assertEquals(3, hb.data.balance)

        val end = server.endCall(token, callId) as AppResult.Success
        assertEquals(61L, end.data.call.elapsedSeconds)
        assertEquals(2, end.data.call.totalCharged)
        assertEquals(3, end.data.balance)
    }

    @Test
    fun callAutoEndsAtZeroBalanceWithNoExtraDebit() = runTest(testDispatcher) {
        var nowMillis = 1_000_000L
        val server = SimulatedPulseServer(
            clockMillis = { nowMillis },
            simulatedLatencyMillis = 0L
        )
        val token = authenticateSeededCaller(server)
        server.topUpWallet(token, TopUpRequestDto(amount = 2))

        val start = server.startCall(token, StartCallRequestDto(SimulatedPulseServer.SEEDED_LISTENER_ID)) as AppResult.Success
        val callId = start.data.call.id
        assertEquals(1, start.data.call.totalCharged)
        assertEquals(1, start.data.balance)

        // Advance to 65s (minute 2): bills ₹1 -> remaining = ₹0, call stays active for minute 2
        nowMillis += 65_000L
        val hbMin2 = server.sendHeartbeat(token, callId) as AppResult.Success
        assertEquals(SimulatedPulseServer.STATUS_ACTIVE, hbMin2.data.call.status)
        assertEquals(2, hbMin2.data.call.totalCharged)
        assertEquals(0, hbMin2.data.balance)

        // Advance to 121s (minute 3): balance is ₹0 -> auto-ends with NO extra debit
        nowMillis += 56_000L
        val hbMin3 = server.sendHeartbeat(token, callId) as AppResult.Success
        assertEquals(SimulatedPulseServer.STATUS_ENDED, hbMin3.data.call.status)
        assertEquals(SimulatedPulseServer.END_REASON_INSUFFICIENT_BALANCE, hbMin3.data.call.endReason)
        assertEquals(true, hbMin3.data.autoEnded)
        assertEquals(2, hbMin3.data.call.totalCharged)
        assertEquals(0, hbMin3.data.balance)

        val wallet = server.getWallet(token) as AppResult.Success
        assertEquals(0, wallet.data.balance)
    }

    @Test
    fun startCallDoubleTapCreatesOnlySingleCall() = runTest(testDispatcher) {
        val server = SimulatedPulseServer(simulatedLatencyMillis = 50L)
        val container = AppContainer(api = server)

        val otp = container.requestOtpUseCase(SimulatedPulseServer.SEEDED_CALLER_PHONE) as AppResult.Success
        container.verifyOtpUseCase(SimulatedPulseServer.SEEDED_CALLER_PHONE, otp.data.devCode!!)
        container.topUpWalletUseCase(5)

        val homeVm = container.createHomeViewModel()
        advanceUntilIdle()

        val asha = Listener(
            id = SimulatedPulseServer.SEEDED_LISTENER_ID,
            name = "Asha",
            tagline = "Listener",
            languages = listOf("English"),
            ratePerMinuteRupees = 1,
            rating = 4.9,
            totalCalls = 100,
            availability = ListenerAvailability.ONLINE,
            isFeatured = true
        )

        // Rapid double tap on Start Call
        homeVm.onStartCall(asha)
        homeVm.onStartCall(asha)
        advanceUntilIdle()

        // Wallet should only be debited ₹1 (one active call), not ₹2
        assertEquals(4, container.walletRepository.wallet.value.balanceRupees)
    }

    @Test
    fun remotePulseApiParsesLiveSchemaAndErrorEnvelope() = runTest(testDispatcher) {
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        val mockEngine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/health" -> respond(
                    content = """{"status":"ok","database":"connected"}""",
                    status = HttpStatusCode.OK,
                    headers = jsonHeaders
                )

                "/calls" -> {
                    assertEquals(HttpMethod.Post, request.method)
                    assertEquals("Bearer jwt-token", request.headers[HttpHeaders.Authorization])
                    assertEquals("idem-key-1", request.headers[RemotePulseApi.HEADER_IDEMPOTENCY_KEY])
                    respond(
                        content = """
                            {
                              "error": {
                                "code": "INSUFFICIENT_BALANCE",
                                "message": "Insufficient balance to start call",
                                "details": { "balance": 0, "required": 1 }
                              }
                            }
                        """.trimIndent(),
                        status = HttpStatusCode.PaymentRequired,
                        headers = jsonHeaders
                    )
                }

                else -> respond(content = "{}", status = HttpStatusCode.NotFound, headers = jsonHeaders)
            }
        }

        val remoteApi = RemotePulseApi(
            baseUrl = RemotePulseApi.DEFAULT_BASE_URL,
            client = createPulseHttpClient(mockEngine)
        )

        val health = remoteApi.checkHealth()
        assertIs<AppResult.Success<*>>(health)
        assertEquals("ok", (health as AppResult.Success).data.status)

        val callFail = remoteApi.startCall(
            accessToken = "jwt-token",
            request = StartCallRequestDto(listenerId = SimulatedPulseServer.SEEDED_LISTENER_ID),
            idempotencyKey = "idem-key-1"
        )
        assertIs<AppResult.Failure>(callFail)
        val err = (callFail as AppResult.Failure).error
        assertTrue(err is PulseError.InsufficientBalance)
        assertEquals(0, err.currentBalance)
        assertEquals(1, err.requiredAmount)
    }
}
