package com.pulse.feature.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pulse.core.designsystem.components.DevOtpBanner
import com.pulse.core.designsystem.components.PulsePrimaryButton
import com.pulse.core.designsystem.components.StatusPill
import com.pulse.core.designsystem.theme.PulseColors
import com.pulse.core.network.SimulatedPulseServer

@Composable
fun LoginScreen(
    uiState: LoginUiState,
    onPhoneChanged: (String) -> Unit,
    onUseSeededCaller: () -> Unit,
    onRequestOtp: () -> Unit,
    onOtpChanged: (String) -> Unit,
    onAutoFillDevOtp: () -> Unit,
    onVerifyOtp: () -> Unit,
    onChangePhone: () -> Unit,
    onRetryHealthCheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
            .safeDrawingPadding()
            .imePadding()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp)
        ) {
            BrandHeader(
                healthStatus = uiState.serverHealthStatus,
                healthDetail = uiState.serverHealthDetail,
                onRetryHealthCheck = onRetryHealthCheck
            )

            Spacer(Modifier.height(24.dp))

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = uiState.step,
                    label = "loginStepTransition"
                ) { step ->
                    when (step) {
                        LoginStep.PHONE_ENTRY -> PhoneEntryContent(
                            uiState = uiState,
                            onPhoneChanged = onPhoneChanged,
                            onUseSeededCaller = onUseSeededCaller,
                            onRequestOtp = onRequestOtp
                        )

                        LoginStep.OTP_VERIFICATION -> OtpVerificationContent(
                            uiState = uiState,
                            onOtpChanged = onOtpChanged,
                            onAutoFillDevOtp = onAutoFillDevOtp,
                            onVerifyOtp = onVerifyOtp,
                            onResendOtp = onRequestOtp,
                            onChangePhone = onChangePhone
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = "Connected to pulse-backend-rsx4.onrender.com • ₹1/min",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BrandHeader(
    healthStatus: ServerHealthStatus,
    healthDetail: String,
    onRetryHealthCheck: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.secondary
                        )
                    )
                )
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = "Pulse logo",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Pulse",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Paid 1-on-1 voice conversations, billed per minute",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        val (bg, fg, dot) = when (healthStatus) {
            ServerHealthStatus.ONLINE -> Triple(
                PulseColors.EmeraldOnline.copy(alpha = 0.14f),
                PulseColors.EmeraldOnline,
                PulseColors.EmeraldOnline
            )

            ServerHealthStatus.CHECKING -> Triple(
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.onPrimaryContainer,
                MaterialTheme.colorScheme.primary
            )

            ServerHealthStatus.UNREACHABLE -> Triple(
                PulseColors.AmberWarn.copy(alpha = 0.16f),
                PulseColors.AmberWarn,
                PulseColors.AmberWarn
            )
        }

        StatusPill(
            label = healthDetail,
            containerColor = bg,
            contentColor = fg,
            dotColor = dot,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onRetryHealthCheck)
        )
    }
}

@Composable
private fun PhoneEntryContent(
    uiState: LoginUiState,
    onPhoneChanged: (String) -> Unit,
    onUseSeededCaller: () -> Unit,
    onRequestOtp: () -> Unit
) {
    Column(modifier = Modifier.padding(22.dp)) {
        Text(
            text = "Sign in with Phone",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Enter your E.164 phone number to receive a 6-digit OTP from the Pulse server.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(18.dp))

        OutlinedTextField(
            value = uiState.phoneInput,
            onValueChange = onPhoneChanged,
            label = { Text("Phone number") },
            placeholder = { Text(SimulatedPulseServer.SEEDED_CALLER_PHONE) },
            leadingIcon = {
                Icon(Icons.Rounded.Phone, contentDescription = null)
            },
            singleLine = true,
            isError = uiState.errorMessage != null,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onRequestOtp() }),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        AssistChip(
            onClick = onUseSeededCaller,
            label = {
                Text(
                    text = "Seeded caller: ${SimulatedPulseServer.SEEDED_CALLER_PHONE}",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        )

        if (uiState.errorMessage != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = uiState.errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(Modifier.height(20.dp))

        PulsePrimaryButton(
            text = "Get OTP",
            onClick = onRequestOtp,
            isLoading = uiState.isLoading,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun OtpVerificationContent(
    uiState: LoginUiState,
    onOtpChanged: (String) -> Unit,
    onAutoFillDevOtp: () -> Unit,
    onVerifyOtp: () -> Unit,
    onResendOtp: () -> Unit,
    onChangePhone: () -> Unit
) {
    Column(modifier = Modifier.padding(22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onChangePhone) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Change phone number"
                )
            }
            Spacer(Modifier.width(4.dp))
            Column {
                Text(
                    text = "Verify OTP",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Sent to ${uiState.phoneInput}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        if (uiState.devOtpCode != null) {
            DevOtpBanner(
                devCode = uiState.devOtpCode,
                expiresInSeconds = uiState.otpRemainingSeconds,
                onAutoFill = onAutoFillDevOtp
            )
            Spacer(Modifier.height(16.dp))
        }

        OutlinedTextField(
            value = uiState.otpInput,
            onValueChange = onOtpChanged,
            label = { Text("6-digit OTP code") },
            placeholder = { Text("482910") },
            leadingIcon = {
                Icon(Icons.Rounded.Lock, contentDescription = null)
            },
            singleLine = true,
            isError = uiState.errorMessage != null,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onVerifyOtp() }),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (uiState.errorMessage != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = uiState.errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(Modifier.height(18.dp))

        PulsePrimaryButton(
            text = "Verify & Enter Pulse",
            onClick = onVerifyOtp,
            isLoading = uiState.isLoading,
            enabled = uiState.otpInput.length == 6,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (uiState.otpRemainingSeconds > 0) {
                    "Expires in ${uiState.otpRemainingSeconds}s"
                } else {
                    "Code expired"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = onResendOtp,
                enabled = !uiState.isLoading
            ) {
                Text("Resend OTP")
            }
        }
    }
}
