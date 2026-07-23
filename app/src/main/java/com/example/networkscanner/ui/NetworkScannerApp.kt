package com.example.networkscanner.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.networkscanner.model.Device
import com.example.networkscanner.viewmodel.DeviceViewModel

/**
 * Racine de l'UI : gère la navigation simple entre la liste des appareils et
 * l'écran de détail d'un appareil sélectionné.
 */
@Composable
fun NetworkScannerApp(viewModel: DeviceViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedId by remember { mutableStateOf<String?>(null) }

    // Garde la sélection synchronisée avec les données les plus récentes du scan
    // (ex : après un renommage ou un nouveau scan qui met à jour l'appareil affiché).
    val selectedDevice = remember(uiState.devices, selectedId) {
        selectedId?.let { id -> uiState.devices.find { it.stableId == id } }
    }

    BackHandler(enabled = selectedDevice != null) { selectedId = null }

    if (selectedDevice == null) {
        DeviceListScreen(
            uiState = uiState,
            onRefresh = { viewModel.startScan() },
            onDeviceClick = { device: Device -> selectedId = device.stableId }
        )
    } else {
        DeviceDetailScreen(
            device = selectedDevice,
            onBack = { selectedId = null },
            onRename = { newName -> viewModel.renameDevice(selectedDevice, newName) }
        )
    }
}
