package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.assistant.DeviceStatusState

/**
 * Wi-Fi / Mobil veri kapalıyken "Hangisini açayım?" sorusu ve
 * şarj %15'e düştüğünde "Şarja tak!" uyarısı gösteren yumuşak tonlu durum kartları.
 */
@Composable
fun DeviceStatusBanners(
    status: DeviceStatusState,
    onOpenWifi: () -> Unit,
    onOpenMobileData: () -> Unit,
    onDismissNetwork: () -> Unit,
    onDismissBattery: () -> Unit,
    darkOverlayStyle: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        AnimatedVisibility(
            visible = status.showNetworkPrompt && status.isBothDisconnected,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 }
        ) {
            val containerColor = if (darkOverlayStyle) Color(0xCC2A1424) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f)
            val contentColor = if (darkOverlayStyle) Color(0xFFFFE4E6) else MaterialTheme.colorScheme.onErrorContainer
            val accentTint = if (darkOverlayStyle) Color(0xFFFB7185) else MaterialTheme.colorScheme.error

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = containerColor,
                border = BorderStroke(1.dp, accentTint.copy(alpha = 0.42f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("network_choice_banner")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = "İnternet kapalı",
                            tint = accentTint,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "WiFi ve mobil veri kapalı",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = contentColor
                            )
                            Text(
                                text = "Hangisini açayım?",
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.85f)
                            )
                        }
                        IconButton(onClick = onDismissNetwork) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Kapat",
                                tint = contentColor.copy(alpha = 0.78f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onOpenWifi,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (darkOverlayStyle) Color(0xFF0EA5E9).copy(alpha = 0.28f)
                                else MaterialTheme.colorScheme.primaryContainer,
                                contentColor = if (darkOverlayStyle) Color(0xFFE0F2FE)
                                else MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_wifi_panel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Wifi,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(16.dp)
                            )
                            Text("WiFi Aç", maxLines = 1)
                        }

                        FilledTonalButton(
                            onClick = onOpenMobileData,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (darkOverlayStyle) Color(0xFF8B5CF6).copy(alpha = 0.28f)
                                else MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = if (darkOverlayStyle) Color(0xFFEDE9FE)
                                else MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_mobile_data_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SignalCellularAlt,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(16.dp)
                            )
                            Text("Mobil Veri", maxLines = 1)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = status.showLowBatteryAlert && !status.isCharging,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 }
        ) {
            val containerColor = if (darkOverlayStyle) Color(0xCC2E151B) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f)
            val contentColor = if (darkOverlayStyle) Color(0xFFFFE4E6) else MaterialTheme.colorScheme.onErrorContainer
            val accentTint = if (darkOverlayStyle) Color(0xFFFB7185) else MaterialTheme.colorScheme.error

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = containerColor,
                border = BorderStroke(1.dp, accentTint.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("low_battery_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryAlert,
                        contentDescription = "Düşük pil",
                        tint = accentTint,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Şarj %${status.batteryPercent} — Şarja tak!",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = contentColor
                        )
                        Text(
                            text = "Telefonunun kapanmaması için şarja takmanı öneririm.",
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.85f)
                        )
                    }
                    IconButton(onClick = onDismissBattery) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Kapat",
                            tint = contentColor.copy(alpha = 0.78f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
