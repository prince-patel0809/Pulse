package com.pulse.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pulse.app.di.AppContainer
import com.pulse.app.navigation.PulseRoute
import com.pulse.core.designsystem.theme.PulseTheme
import com.pulse.feature.auth.LoginEffect
import com.pulse.feature.auth.LoginScreen
import com.pulse.feature.call.CallSummaryScreen
import com.pulse.feature.call.InCallEffect
import com.pulse.feature.call.InCallScreen
import com.pulse.feature.history.ActivityScreen
import com.pulse.feature.home.HomeEffect
import com.pulse.feature.home.HomeScreen

@Composable
fun PulseApp(
    container: AppContainer = remember { AppContainer() }
) {
    PulseTheme {
        var currentRoute by remember { mutableStateOf<PulseRoute>(PulseRoute.Login) }

        AnimatedContent(
            targetState = currentRoute,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "pulseRootNavigation"
        ) { route ->
            when (route) {
                is PulseRoute.Login -> {
                    val vm = viewModel(key = "login_${route.hashCode()}") {
                        container.createLoginViewModel()
                    }
                    val state by vm.uiState.collectAsStateWithLifecycle()

                    LaunchedEffect(vm) {
                        vm.effects.collect { effect ->
                            when (effect) {
                                is LoginEffect.SignedIn -> {
                                    currentRoute = PulseRoute.Home
                                }
                            }
                        }
                    }

                    LoginScreen(
                        uiState = state,
                        onPhoneChanged = vm::onPhoneChanged,
                        onUseSeededCaller = vm::onUseSeededCaller,
                        onRequestOtp = vm::onRequestOtp,
                        onOtpChanged = vm::onOtpChanged,
                        onAutoFillDevOtp = vm::onAutoFillDevOtp,
                        onVerifyOtp = vm::onVerifyOtp,
                        onChangePhone = vm::onChangePhone,
                        onRetryHealthCheck = vm::checkServerHealth
                    )
                }

                is PulseRoute.Home -> {
                    val vm = viewModel(key = "home") {
                        container.createHomeViewModel()
                    }
                    val state by vm.uiState.collectAsStateWithLifecycle()

                    LaunchedEffect(vm) {
                        vm.refresh()
                        vm.effects.collect { effect ->
                            when (effect) {
                                is HomeEffect.NavigateToCall -> {
                                    currentRoute = PulseRoute.InCall(effect.session)
                                }

                                is HomeEffect.NavigateToActivity -> {
                                    currentRoute = PulseRoute.ActivityHistory
                                }

                                is HomeEffect.LoggedOut -> {
                                    currentRoute = PulseRoute.Login
                                }
                            }
                        }
                    }

                    HomeScreen(
                        uiState = state,
                        onRefresh = vm::refresh,
                        onOpenTopUp = { vm.openTopUpSheet() },
                        onDismissTopUp = vm::dismissTopUpSheet,
                        onSelectPresetTopUp = vm::selectPresetTopUp,
                        onCustomTopUpChanged = vm::onCustomTopUpChanged,
                        onSubmitTopUp = vm::submitTopUp,
                        onStartCall = vm::onStartCall,
                        onDismissInsufficientBalance = vm::dismissInsufficientBalanceDialog,
                        onQuickTopUpAndCall = { listener -> vm.topUpQuickAndCall(listener) },
                        onClearBanner = vm::clearBanner,
                        onOpenActivity = vm::openActivity,
                        onLogout = vm::logout
                    )
                }

                is PulseRoute.InCall -> {
                    val vm = viewModel(key = "call_${route.session.callId}") {
                        container.createInCallViewModel(route.session)
                    }
                    val state by vm.uiState.collectAsStateWithLifecycle()

                    LaunchedEffect(vm) {
                        vm.effects.collect { effect ->
                            when (effect) {
                                is InCallEffect.CallFinished -> {
                                    currentRoute = PulseRoute.CallSummaryRoute(effect.summary)
                                }
                            }
                        }
                    }

                    InCallScreen(
                        uiState = state,
                        onToggleMute = vm::toggleMute,
                        onToggleSpeaker = vm::toggleSpeaker,
                        onSyncHeartbeatNow = vm::syncHeartbeatNow,
                        onEndCall = vm::onEndCall
                    )
                }

                is PulseRoute.CallSummaryRoute -> {
                    val homeVm = viewModel(key = "home") {
                        container.createHomeViewModel()
                    }
                    CallSummaryScreen(
                        summary = route.summary,
                        onDoneHome = {
                            currentRoute = PulseRoute.Home
                        },
                        onTopUpAndHome = {
                            homeVm.openTopUpSheet(presetAmount = 5)
                            currentRoute = PulseRoute.Home
                        }
                    )
                }

                is PulseRoute.ActivityHistory -> {
                    val vm = viewModel(key = "activity_${route.hashCode()}") {
                        container.createActivityViewModel()
                    }
                    val state by vm.uiState.collectAsStateWithLifecycle()

                    ActivityScreen(
                        uiState = state,
                        onSelectTab = vm::selectTab,
                        onBack = { currentRoute = PulseRoute.Home }
                    )
                }
            }
        }
    }
}
