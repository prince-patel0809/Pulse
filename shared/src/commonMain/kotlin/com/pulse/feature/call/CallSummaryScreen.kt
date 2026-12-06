package com.pulse.feature.call

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pulse.core.designsystem.components.PulsePrimaryButton
import com.pulse.core.designsystem.theme.PulseColors
import com.pulse.core.model.Formatters
import com.pulse.domain.model.CallEndReason
import com.pulse.domain.model.CallSummary

@Composable
fun CallSummaryScreen(
    summary: CallSummary,
    onDoneHome: () -> Unit,
    onTopUpAndHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val autoEnded = summary.endReason == CallEndReason.ZERO_BALANCE

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 2.dp,
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            if (autoEnded) {
                                PulseColors.AmberWarn.copy(alpha = 0.16f)
                            } else {
                                PulseColors.EmeraldOnline.copy(alpha = 0.16f)
                            }
                        )
                ) {
                    Icon(
                        imageVector = if (autoEnded) Icons.Rounded.Info else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (autoEnded) PulseColors.AmberWarn else PulseColors.EmeraldOnline,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = if (autoEnded) "Call Auto-Ended" else "Call Completed",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = if (autoEnded) {
                        "Your wallet reached ₹0, so the server ended the call cleanly with no extra charge."
                    } else {
                        "Conversation with ${summary.listenerName} ended cleanly."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(22.dp))

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        SummaryRow(label = "Listener", value = summary.listenerName)
                        SummaryRow(
                            label = "Duration",
                            value = "${Formatters.formatDuration(summary.durationSeconds)} (${Formatters.formatDurationVerbose(summary.durationSeconds)})"
                        )
                        SummaryRow(
                            label = "Total Billed",
                            value = Formatters.formatRupees(summary.totalBilledRupees),
                            emphasize = true
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SummaryRow(
                            label = "Remaining Wallet",
                            value = Formatters.formatRupees(summary.remainingBalanceRupees),
                            emphasize = true
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))

                if (summary.remainingBalanceRupees == 0) {
                    PulsePrimaryButton(
                        text = "Top Up Wallet",
                        onClick = onTopUpAndHome,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onDoneHome,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text("Back to Home")
                    }
                } else {
                    PulsePrimaryButton(
                        text = "Back to Home",
                        onClick = onDoneHome,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    emphasize: Boolean = false
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (emphasize) {
                MaterialTheme.typography.titleMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold
                )
            } else {
                MaterialTheme.typography.bodyLarge.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Medium
                )
            },
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
