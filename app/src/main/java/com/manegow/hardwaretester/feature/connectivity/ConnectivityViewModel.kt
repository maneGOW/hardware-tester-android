package com.manegow.hardwaretester.feature.connectivity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ConnectivityViewModel @Inject constructor(
    private val hardwareController: ConnectivityHardwareController,
    private val sessionRepository: DiagnosticSessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConnectivityUiState())
    val uiState: StateFlow<ConnectivityUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionRepository.results.collect { resultsMap ->
                val existing = resultsMap[HardwareModule.CONNECTIVITY]?.status ?: TestStatus.UNTESTED
                _uiState.update { it.copy(lastRecordedStatus = existing) }
            }
        }
    }

    fun runAllChecks() {
        _uiState.update { it.copy(isScanning = true, statusMessage = null) }
        val report = hardwareController.runAllChecks()
        val combinedMessage = listOfNotNull(
            report.wifi.message,
            report.bluetooth.message,
            report.cellular.message,
            report.gps.message
        ).firstOrNull()

        _uiState.update {
            it.copy(
                wifiStatus = report.wifi.status,
                wifiDetail = report.wifi.detail,
                bluetoothStatus = report.bluetooth.status,
                bluetoothDetail = report.bluetooth.detail,
                cellularStatus = report.cellular.status,
                cellularDetail = report.cellular.detail,
                gpsStatus = report.gps.status,
                gpsDetail = report.gps.detail,
                isScanning = false,
                statusMessage = combinedMessage
            )
        }
    }

    fun checkSubTest(type: ConnectivitySubTestType) {
        _uiState.update { it.copy(isScanning = true, statusMessage = null) }
        val result = when (type) {
            ConnectivitySubTestType.WIFI -> hardwareController.checkWifi()
            ConnectivitySubTestType.BLUETOOTH -> hardwareController.checkBluetooth()
            ConnectivitySubTestType.CELLULAR -> hardwareController.checkCellular()
            ConnectivitySubTestType.GPS -> hardwareController.checkGps()
        }

        _uiState.update { state ->
            val updated = when (type) {
                ConnectivitySubTestType.WIFI -> state.copy(
                    wifiStatus = result.status,
                    wifiDetail = result.detail
                )
                ConnectivitySubTestType.BLUETOOTH -> state.copy(
                    bluetoothStatus = result.status,
                    bluetoothDetail = result.detail
                )
                ConnectivitySubTestType.CELLULAR -> state.copy(
                    cellularStatus = result.status,
                    cellularDetail = result.detail
                )
                ConnectivitySubTestType.GPS -> state.copy(
                    gpsStatus = result.status,
                    gpsDetail = result.detail
                )
            }
            updated.copy(
                isScanning = false,
                statusMessage = result.message
            )
        }
    }

    fun overrideSubTestStatus(type: ConnectivitySubTestType, status: ConnectivitySubTestStatus) {
        val label = if (status == ConnectivitySubTestStatus.PASSED) {
            "Marcado manualmente: OK"
        } else {
            "Marcado manualmente: Falla"
        }
        _uiState.update { state ->
            when (type) {
                ConnectivitySubTestType.WIFI -> state.copy(wifiStatus = status, wifiDetail = label)
                ConnectivitySubTestType.BLUETOOTH -> state.copy(bluetoothStatus = status, bluetoothDetail = label)
                ConnectivitySubTestType.CELLULAR -> state.copy(cellularStatus = status, cellularDetail = label)
                ConnectivitySubTestType.GPS -> state.copy(gpsStatus = status, gpsDetail = label)
            }
        }
    }

    fun resetAllTests() {
        _uiState.update {
            it.copy(
                wifiStatus = ConnectivitySubTestStatus.PENDING,
                wifiDetail = "Sin comprobar",
                bluetoothStatus = ConnectivitySubTestStatus.PENDING,
                bluetoothDetail = "Sin comprobar",
                cellularStatus = ConnectivitySubTestStatus.PENDING,
                cellularDetail = "Sin comprobar",
                gpsStatus = ConnectivitySubTestStatus.PENDING,
                gpsDetail = "Sin comprobar",
                isScanning = false,
                statusMessage = null
            )
        }
    }

    fun markModuleResult(status: TestStatus) {
        val current = _uiState.value
        val total = ConnectivitySubTestType.entries.size
        val summary = when (status) {
            TestStatus.PASSED ->
                "Conectividad aprobada (${current.passedCount}/$total subpruebas, fallas: ${current.failedCount})"
            TestStatus.FAILED ->
                "Falla detectada en conectividad (fallas: ${current.failedCount}/$total)"
            TestStatus.UNTESTED ->
                "Prueba de conectividad pendiente"
        }
        val details = mapOf(
            "wifi" to current.wifiStatus.name,
            "bluetooth" to current.bluetoothStatus.name,
            "datos_moviles" to current.cellularStatus.name,
            "gps" to current.gpsStatus.name
        )

        viewModelScope.launch {
            sessionRepository.updateStatus(
                module = HardwareModule.CONNECTIVITY,
                status = status,
                summary = summary,
                details = details
            )
            _uiState.update { it.copy(lastRecordedStatus = status) }
        }
    }
}
