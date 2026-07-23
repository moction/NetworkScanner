package com.example.networkscanner.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.networkscanner.model.Device
import com.example.networkscanner.network.NetworkScanner
import com.example.networkscanner.storage.DeviceNameStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ScanUiState(
    val isScanning: Boolean = false,
    val devices: List<Device> = emptyList(),
    val subnetCidr: String = "-",
    val progressDone: Int = 0,
    val progressTotal: Int = 0,
    val errorMessage: String? = null
)

class DeviceViewModel(application: Application) : AndroidViewModel(application) {

    private val scanner = NetworkScanner(application)
    private val nameStore = DeviceNameStore(application)

    private val _uiState = MutableStateFlow(ScanUiState())
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    init {
        startScan()
    }

    fun startScan() {
        if (_uiState.value.isScanning) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isScanning = true, errorMessage = null, progressDone = 0, progressTotal = 0)
            try {
                val result = scanner.scan { done, total ->
                    _uiState.value = _uiState.value.copy(progressDone = done, progressTotal = total)
                }
                val withNames = result.devices.map { device ->
                    device.copy(customName = nameStore.getName(device.stableId))
                }
                _uiState.value = _uiState.value.copy(
                    isScanning = false,
                    devices = withNames,
                    subnetCidr = result.subnetCidr
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isScanning = false,
                    errorMessage = e.message ?: "Erreur lors du scan"
                )
            }
        }
    }

    /** Enregistre un alias local pour cet appareil (persiste uniquement sur ce téléphone). */
    fun renameDevice(device: Device, newName: String?) {
        nameStore.setName(device.stableId, newName)
        _uiState.value = _uiState.value.copy(
            devices = _uiState.value.devices.map {
                if (it.stableId == device.stableId) it.copy(customName = newName?.takeIf { n -> n.isNotBlank() }) else it
            }
        )
    }
}
