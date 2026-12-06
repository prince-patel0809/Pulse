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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pulse.core.designsystem.components.AudioPulseVisualizer
import com.pulse.core.designsystem.components.PulsePrimaryButton
import com.pulse.core.designsystem.components.StatusPill
import com.pulse.core.designsystem.theme.PulseColors
import com.pulse.core.model.Formatters

@Composable
fun InCallScreen(
    uiState: InCallUiState,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onSyncHeartbeatNow: () -> Unit,
    onEndCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            // Top call status bar
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                StatusPill(
                    label = "Connected • Mock Audio",
                    containerColor = PulseColors.EmeraldOnline.copy(alpha = 0.16f),
                    contentColor = PulseColors.EmeraldOnline,
                    dotColor = PulseColors.EmeraldOnline
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = uiState.listenerName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "₹${uiState.ratePerMinuteRupees}/min • Started minute ${uiState.billedMinutes}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Center visualizer & elapsed timer
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AudioPulseVisualizer(
                    initialLetter = uiState.listenerName.take(1).ifBlank { "A" },
                    isActive = !uiState.isEnded,
                    isMuted = uiState.isMuted
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = Formatters.formatDuration(uiState.elapsedSeconds),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(Modifier.height(18.dp))

                // Server-authoritative billing telemetry card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            MetricColumn(
                                label = "Remaining Balance",
                                value = Formatters.formatRupees(uiState.remainingBalanceRupees),
                                highlightColor = if (uiState.remainingBalanceRupees == 0) {
                                    PulseColors.AmberWarn
                                } else {
                                    PulseColors.EmeraldOnline
                                }
                            )
                            MetricColumn(
                                label = "Server Billed",
                                value = Formatters.formatRupees(uiState.totalBilledRupees),
                                highlightColor = MaterialTheme.colorScheme.onSurface,
                                alignment = Alignment.End
                            )
                        }

                        if (uiState.remainingBalanceRupees == 0) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Balance is ₹0 — call will auto-end at ${Formatters.formatDuration(uiState.paidUntilSeconds)} with no extra debit.",
                                style = MaterialTheme.typography.labelMedium,
                                color = PulseColors.AmberWarn
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (uiState.isSyncingHeartbeat) {
                                        "Syncing heartbeat..."
                                    } else {
                                        "Heartbeat in ${uiState.secondsUntilNextHeartbeat}s (${uiState.heartbeatCount} sent)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            TextButton(
                                onClick = onSyncHeartbeatNow,
                                enabled = !uiState.isSyncingHeartbeat && !uiState.isEnding
                            ) {
                                Text("Sync now")
                            }
                        }
                    }
                }
            }

            // Bottom call controls
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (uiState.errorMessage != null) {
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FilledTonalIconToggleButton(
                            checked = uiState.isMuted,
                            onCheckedChange = { onToggleMute() },
                            colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                                checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                checkedContentColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.size(58.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = if (uiState.isMuted) "Unmute" else "Mute"
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (uiState.isMuted) "Muted" else "Mute",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FilledTonalIconToggleButton(
                            checked = uiState.isSpeakerOn,
                            onCheckedChange = { onToggleSpeaker() },
                            colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                                checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                checkedContentColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.size(58.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.isSpeakerOn) {
                                    Icons.AutoMirrored.Rounded.VolumeUp
                                } else {
                                    Icons.AutoMirrored.Rounded.VolumeDown
                                },
                                contentDescription = "Toggle speaker"
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (uiState.isSpeakerOn) "Speaker On" else "Speaker",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))

                PulsePrimaryButton(
                    text = if (uiState.isEnding) "Ending Call..." else "End Call",
                    onClick = onEndCall,
                    isLoading = uiState.isEnding,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PulseColors.CrimsonEnd,
                        contentColor = Color.White
                    ),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.CallEnd,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun MetricColumn(
    label: String,
    value: String,
    highlightColor: Color,
    alignment: Alignment.Horizontal = Alignment.Start
) {
    Column(horizontalAlignment = alignment) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.Bold
            ),
            color = highlightColor
        )
    }
}
