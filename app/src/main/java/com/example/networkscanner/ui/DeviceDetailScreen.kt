package com.example.networkscanner.ui

import android.content.Context
import android.net.TrafficStats
import android.net.wifi.WifiManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.networkscanner.model.ConnectionType
import com.example.networkscanner.model.Device
import com.example.networkscanner.ui.theme.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceDetailScreen(
    device: Device,
    onBack: () -> Unit,
    onRename: (String?) -> Unit
) {
    var showRenameDialog by remember { mutableStateOf(false) }
    var showBlockInfoDialog by remember { mutableStateOf(false) }
    var infoExpanded by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = BackgroundBlack,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Retour", tint = TextPrimary)
                    }
                },
                actions = {
                    TextButton(onClick = { showRenameDialog = true }) {
                        Text("PERSONNALISER", color = AccentGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundBlack)
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .background(BackgroundBlack)
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            // --- En-tête : icône, nom, statut ---
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier
                        .padding(top = 8.dp)
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(CardDark),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        iconForCategory(device.category),
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(40.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    device.displayName,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(GreenBadge)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text("Connecté", color = GreenBadgeText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            Spacer(Modifier.height(20.dp))

            // --- Carte de connexion ---
            ConnectionCard(device)

            Spacer(Modifier.height(24.dp))

            // --- Section Informations ---
            SectionHeader("Informations")

            InfoRow("Nom par défaut", device.defaultName)
            InfoDivider()
            InfoRow("Constructeur", device.vendor ?: "Constructeur inconnu")
            InfoDivider()
            InfoRow("Adresse IP", device.ip)
            InfoDivider()
            InfoRow("Adresse MAC", device.mac ?: "Non disponible")
            InfoDivider()

            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { infoExpanded = !infoExpanded }
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Autres informations", color = TextPrimary, fontSize = 16.sp)
                Icon(
                    if (infoExpanded) Icons.Default.ExpandLess else Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = TextSecondary
                )
            }
            AnimatedVisibility(visible = infoExpanded) {
                Column {
                    InfoDivider()
                    InfoRow(
                        "Temps de réponse",
                        device.responseTimeMs?.let { "$it ms" } ?: "Non mesuré (entrée ARP)"
                    )
                    InfoDivider()
                    InfoRow("Dernière détection", formatTimestamp(device.lastSeenAt))
                    InfoDivider()
                    InfoRow(
                        "Type de connexion détecté",
                        when (device.connectionType) {
                            ConnectionType.WIFI -> "Wi-Fi"
                            ConnectionType.ETHERNET -> "Ethernet"
                            ConnectionType.UNKNOWN -> if (device.isSelf) "Inconnu" else "Réseau local (type non déterminable)"
                        }
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            // --- Bouton de blocage ---
            OutlinedButton(
                onClick = { showBlockInfoDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DownloadRed),
                border = androidx.compose.foundation.BorderStroke(1.dp, DownloadRed)
            ) {
                Text("Bloquer cet appareil", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(32.dp))
        }
    }

    if (showRenameDialog) {
        RenameDialog(
            currentName = device.customName ?: "",
            defaultName = device.defaultName,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                onRename(newName.takeIf { it.isNotBlank() })
                showRenameDialog = false
            },
            onResetToDefault = {
                onRename(null)
                showRenameDialog = false
            }
        )
    }

    if (showBlockInfoDialog) {
        AlertDialog(
            onDismissRequest = { showBlockInfoDialog = false },
            title = { Text("Blocage indisponible") },
            text = {
                Text(
                    "Bloquer un appareil nécessite d'agir directement sur votre routeur/box " +
                        "(filtrage MAC ou pare-feu). Cette application scanne le réseau depuis un " +
                        "simple téléphone client et n'a pas les droits d'administration nécessaires " +
                        "pour couper l'accès d'un autre appareil."
                )
            },
            confirmButton = {
                TextButton(onClick = { showBlockInfoDialog = false }) {
                    Text("Compris")
                }
            }
        )
    }
}

@Composable
private fun ConnectionCard(device: Device) {
    val context = LocalContext.current

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(CardDark)
            .padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (device.isSelf) {
            SelfConnectionInfo(context)
        } else {
            OtherDeviceConnectionInfo(device)
        }
    }
}

/** Pour l'appareil courant : on peut lire de vraies infos Wi-Fi (SSID, niveau de signal)
 *  et estimer un débit à partir du compteur système [TrafficStats]. */
@Composable
private fun SelfConnectionInfo(context: Context) {
    val wifiInfo = remember {
        runCatching {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            wm.connectionInfo
        }.getOrNull()
    }
    val ssid = wifiInfo?.ssid?.trim('"')?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
    val rssi = wifiInfo?.rssi

    Icon(Icons.Default.Wifi, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(36.dp))
    Spacer(Modifier.height(10.dp))
    Text(
        if (ssid != null) "Connecté à « $ssid »" else "Connecté au réseau local",
        color = TextPrimary,
        fontSize = 16.sp
    )
    Spacer(Modifier.height(4.dp))
    Text(
        signalLabel(rssi),
        color = AccentGreen,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium
    )

    Spacer(Modifier.height(16.dp))
    HorizontalDivider(color = TextSecondary.copy(alpha = 0.2f))
    Spacer(Modifier.height(14.dp))

    var rxSpeed by remember { mutableLongStateOf(0L) }
    var txSpeed by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        var lastRx = TrafficStats.getTotalRxBytes()
        var lastTx = TrafficStats.getTotalTxBytes()
        var lastTime = System.currentTimeMillis()
        while (true) {
            delay(1000)
            val now = System.currentTimeMillis()
            val rx = TrafficStats.getTotalRxBytes()
            val tx = TrafficStats.getTotalTxBytes()
            val dt = ((now - lastTime).coerceAtLeast(1)) / 1000.0
            if (rx != TrafficStats.UNSUPPORTED.toLong() && lastRx != TrafficStats.UNSUPPORTED.toLong()) {
                rxSpeed = ((rx - lastRx) / dt / 1024).toLong().coerceAtLeast(0)
                txSpeed = ((tx - lastTx) / dt / 1024).toLong().coerceAtLeast(0)
            }
            lastRx = rx; lastTx = tx; lastTime = now
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        SpeedIndicator(Icons.Default.ArrowUpward, DownloadRed, "$txSpeed Kb/s")
        SpeedIndicator(Icons.Default.ArrowDownward, DownloadRed, "$rxSpeed Kb/s")
    }
    Spacer(Modifier.height(4.dp))
    Text(
        "Débit total de ce téléphone (tous réseaux/apps confondus)",
        color = TextSecondary,
        fontSize = 11.sp
    )
}

/** Pour les autres appareils : on affiche honnêtement ce qu'un simple scan réseau
 *  permet de savoir, sans inventer un débit ou un niveau de signal qu'on ne mesure pas. */
@Composable
private fun OtherDeviceConnectionInfo(device: Device) {
    Icon(Icons.Default.DeviceHub, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(36.dp))
    Spacer(Modifier.height(10.dp))
    Text("Détecté sur le réseau local", color = TextPrimary, fontSize = 16.sp)
    Spacer(Modifier.height(4.dp))
    ConnectionBadge(device.connectionType, device.isSelf)
    Spacer(Modifier.height(14.dp))
    Text(
        "Le débit et le type de liaison (Wi-Fi/Ethernet) précis de cet appareil ne sont " +
            "visibles que depuis l'interface d'administration de votre routeur.",
        color = TextSecondary,
        fontSize = 12.sp,
        modifier = Modifier.padding(horizontal = 20.dp)
    )
}

@Composable
private fun SpeedIndicator(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: androidx.compose.ui.graphics.Color, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(2.dp))
        Text(value, color = TextPrimary, fontSize = 14.sp)
    }
}

private fun signalLabel(rssi: Int?): String {
    if (rssi == null) return "Wi-Fi"
    val quality = when {
        rssi >= -55 -> "Signal excellent"
        rssi >= -67 -> "Bon signal"
        rssi >= -75 -> "Signal moyen"
        else -> "Signal faible"
    }
    return "Wi-Fi - $quality"
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        color = TextSecondary,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = TextSecondary, fontSize = 15.sp)
        Text(value, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun InfoDivider() {
    HorizontalDivider(
        color = TextSecondary.copy(alpha = 0.15f),
        modifier = Modifier.padding(horizontal = 20.dp)
    )
}

@Composable
private fun RenameDialog(
    currentName: String,
    defaultName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    onResetToDefault: () -> Unit
) {
    var text by remember { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Personnaliser le nom") },
        text = {
            Column {
                Text(
                    "Cet alias est enregistré uniquement sur ce téléphone.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(defaultName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }) { Text("Enregistrer") }
        },
        dismissButton = {
            TextButton(onClick = onResetToDefault) { Text("Réinitialiser") }
        }
    )
}

private fun formatTimestamp(millis: Long): String {
    val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.FRANCE)
    return fmt.format(Date(millis))
}
