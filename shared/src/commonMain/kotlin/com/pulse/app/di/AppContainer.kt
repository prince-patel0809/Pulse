package com.pulse.app.di

import com.pulse.core.network.PulseApi
import com.pulse.core.network.RemotePulseApi
import com.pulse.data.repository.AuthRepositoryImpl
import com.pulse.data.repository.CallRepositoryImpl
import com.pulse.data.repository.ListenerRepositoryImpl
import com.pulse.data.repository.WalletRepositoryImpl
import com.pulse.domain.model.CallSession
import com.pulse.domain.repository.AuthRepository
import com.pulse.domain.repository.CallRepository
import com.pulse.domain.repository.ListenerRepository
import com.pulse.domain.repository.WalletRepository
import com.pulse.domain.usecase.EndCallUseCase
import com.pulse.domain.usecase.RequestOtpUseCase
import com.pulse.domain.usecase.SendHeartbeatUseCase
import com.pulse.domain.usecase.StartCallUseCase
import com.pulse.domain.usecase.TopUpWalletUseCase
import com.pulse.domain.usecase.VerifyOtpUseCase
import com.pulse.feature.auth.LoginViewModel
import com.pulse.feature.call.InCallViewModel
import com.pulse.feature.history.ActivityViewModel
import com.pulse.feature.home.HomeViewModel

class AppContainer(
    private val api: PulseApi = RemotePulseApi()
) {
    val authRepository: AuthRepository = AuthRepositoryImpl(api)
    val walletRepository: WalletRepository = WalletRepositoryImpl(api, authRepository)
    val listenerRepository: ListenerRepository = ListenerRepositoryImpl(api, authRepository)
    val callRepository: CallRepository = CallRepositoryImpl(api, authRepository)

    val requestOtpUseCase = RequestOtpUseCase(authRepository)
    val verifyOtpUseCase = VerifyOtpUseCase(authRepository, walletRepository, listenerRepository)
    val topUpWalletUseCase = TopUpWalletUseCase(walletRepository)
    val startCallUseCase = StartCallUseCase(callRepository, walletRepository)
    val sendHeartbeatUseCase = SendHeartbeatUseCase(callRepository, walletRepository)
    val endCallUseCase = EndCallUseCase(callRepository, walletRepository)

    fun createLoginViewModel(): LoginViewModel = LoginViewModel(
        authRepository = authRepository,
        requestOtpUseCase = requestOtpUseCase,
        verifyOtpUseCase = verifyOtpUseCase
    )

    fun createHomeViewModel(): HomeViewModel = HomeViewModel(
        authRepository = authRepository,
        walletRepository = walletRepository,
        listenerRepository = listenerRepository,
        callRepository = callRepository,
        topUpWalletUseCase = topUpWalletUseCase,
        startCallUseCase = startCallUseCase
    )

    fun createInCallViewModel(session: CallSession): InCallViewModel = InCallViewModel(
        initialSession = session,
        sendHeartbeatUseCase = sendHeartbeatUseCase,
        endCallUseCase = endCallUseCase
    )

    fun createActivityViewModel(): ActivityViewModel = ActivityViewModel(
        callRepository = callRepository,
        walletRepository = walletRepository
    )
}
