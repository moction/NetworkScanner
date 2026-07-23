package com.example.networkscanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.networkscanner.model.ConnectionType
import com.example.networkscanner.model.Device
import com.example.networkscanner.model.DeviceCategory
import com.example.networkscanner.ui.theme.*
import com.example.networkscanner.viewmodel.ScanUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceListScreen(
    uiState: ScanUiState,
    onRefresh: () -> Unit,
    onDeviceClick: (Device) -> Unit
) {
    Scaffold(
        containerColor = BackgroundBlack,
        topBar = {
            Column(Modifier.background(BackgroundBlack)) {
                TopAppBar(
                    title = {
                        Text(
                            "${uiState.devices.size} appareils connectés",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    },
                    navigationIcon = {
                        Icon(Icons.Default.ArrowBack, contentDescription = null, tint = TextPrimary)
                    },
                    actions = {
                        IconButton(onClick = onRefresh) {
                            if (uiState.isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = AccentGreen
                                )
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Relancer le scan", tint = TextPrimary)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = BackgroundBlack,
                        titleContentColor = TextPrimary
                    )
                )
                if (uiState.isScanning && uiState.progressTotal > 0) {
                    LinearProgressIndicator(
                        progress = { uiState.progressDone / uiState.progressTotal.toFloat() },
                        modifier = Modifier.fillMaxWidth(),
                        color = AccentGreen,
                        trackColor = CardDark
                    )
                }
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .background(BackgroundBlack)
                .padding(padding)
        ) {
            Text(
                "Réseau : ${uiState.subnetCidr}",
                color = TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
            Text(
                "Actuellement connectés",
                color = TextSecondary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )

            uiState.errorMessage?.let {
                Text(
                    "Erreur : $it",
                    color = DownloadRed,
                    modifier = Modifier.padding(20.dp)
                )
            }

            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp)
            ) {
                items(uiState.devices, key = { it.stableId }) { device ->
                    DeviceRow(device, onClick = { onDeviceClick(device) })
                    Spacer(Modifier.height(2.dp))
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun DeviceRow(device: Device, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CardDark)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(iconForCategory(device.category), contentDescription = null, tint = TextPrimary)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                device.displayName + if (device.isSelf) " (cet appareil)" else "",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                maxLines = 1
            )
            Text(
                device.vendor ?: "Constructeur inconnu",
                color = TextSecondary,
                fontSize = 14.sp,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            ConnectionBadge(device.connectionType, device.isSelf)
            Spacer(Modifier.height(4.dp))
            Text(
                device.ip,
                color = TextSecondary,
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
    }
}

private data class BadgeStyle(
    val background: androidx.compose.ui.graphics.Color,
    val foreground: androidx.compose.ui.graphics.Color,
    val label: String,
    val icon: ImageVector
)

@Composable
fun ConnectionBadge(type: ConnectionType, isSelf: Boolean) {
    val style = when (type) {
        ConnectionType.WIFI -> BadgeStyle(GreenBadge, GreenBadgeText, "Wi-Fi", Icons.Default.Wifi)
        ConnectionType.ETHERNET -> BadgeStyle(GreenBadge, GreenBadgeText, "Ethernet", Icons.Default.Cable)
        ConnectionType.UNKNOWN -> BadgeStyle(OrangeBadge, OrangeBadgeText, if (isSelf) "-" else "LAN", Icons.Default.DeviceHub)
    }

    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(style.background)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(style.icon, contentDescription = null, tint = style.foreground, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(style.label, color = style.foreground, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

fun iconForCategory(category: DeviceCategory): ImageVector = when (category) {
    DeviceCategory.PHONE -> Icons.Default.PhoneAndroid
    DeviceCategory.COMPUTER -> Icons.Default.Computer
    DeviceCategory.CAMERA -> Icons.Default.Videocam
    DeviceCategory.TV_STREAMING -> Icons.Default.Cast
    DeviceCategory.ROBOT -> Icons.Default.SmartToy
    DeviceCategory.PRINTER -> Icons.Default.Print
    DeviceCategory.ROUTER -> Icons.Default.Router
    DeviceCategory.IOT -> Icons.Default.SensorDoor
    DeviceCategory.UNKNOWN -> Icons.Default.DeviceUnknown
}
