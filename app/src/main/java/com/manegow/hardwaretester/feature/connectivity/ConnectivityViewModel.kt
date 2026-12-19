package com.manegow.hardwaretester.feature.connectivity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.di.StringProvider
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
    private val sessionRepository: DiagnosticSessionRepository,
    private val stringProvider: StringProvider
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
                wifiDetail = ConnectivityDetailText.Literal(report.wifi.detail),
                bluetoothStatus = report.bluetooth.status,
                bluetoothDetail = ConnectivityDetailText.Literal(report.bluetooth.detail),
                cellularStatus = report.cellular.status,
                cellularDetail = ConnectivityDetailText.Literal(report.cellular.detail),
                gpsStatus = report.gps.status,
                gpsDetail = ConnectivityDetailText.Literal(report.gps.detail),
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
            val detail = ConnectivityDetailText.Literal(result.detail)
            val updated = when (type) {
                ConnectivitySubTestType.WIFI -> state.copy(
                    wifiStatus = result.status,
                    wifiDetail = detail
                )
                ConnectivitySubTestType.BLUETOOTH -> state.copy(
                    bluetoothStatus = result.status,
                    bluetoothDetail = detail
                )
                ConnectivitySubTestType.CELLULAR -> state.copy(
                    cellularStatus = result.status,
                    cellularDetail = detail
                )
                ConnectivitySubTestType.GPS -> state.copy(
                    gpsStatus = result.status,
                    gpsDetail = detail
                )
            }
            updated.copy(
                isScanning = false,
                statusMessage = result.message
            )
        }
    }

    fun overrideSubTestStatus(type: ConnectivitySubTestType, status: ConnectivitySubTestStatus) {
        val detail = if (status == ConnectivitySubTestStatus.PASSED) {
            ConnectivityDetailText.Resource(R.string.common_manual_ok)
        } else {
            ConnectivityDetailText.Resource(R.string.common_manual_failed)
        }
        _uiState.update { state ->
            when (type) {
                ConnectivitySubTestType.WIFI -> state.copy(wifiStatus = status, wifiDetail = detail)
                ConnectivitySubTestType.BLUETOOTH -> state.copy(bluetoothStatus = status, bluetoothDetail = detail)
                ConnectivitySubTestType.CELLULAR -> state.copy(cellularStatus = status, cellularDetail = detail)
                ConnectivitySubTestType.GPS -> state.copy(gpsStatus = status, gpsDetail = detail)
            }
        }
    }

    fun resetAllTests() {
        val unchecked = ConnectivityDetailText.Resource(R.string.common_unchecked)
        _uiState.update {
            it.copy(
                wifiStatus = ConnectivitySubTestStatus.PENDING,
                wifiDetail = unchecked,
                bluetoothStatus = ConnectivitySubTestStatus.PENDING,
                bluetoothDetail = unchecked,
                cellularStatus = ConnectivitySubTestStatus.PENDING,
                cellularDetail = unchecked,
                gpsStatus = ConnectivitySubTestStatus.PENDING,
                gpsDetail = unchecked,
                isScanning = false,
                statusMessage = null
            )
        }
    }

    fun markModuleResult(status: TestStatus) {
        val current = _uiState.value
        val total = ConnectivitySubTestType.entries.size
        val summary = when (status) {
            TestStatus.PASSED -> stringProvider.getString(
                R.string.connectivity_summary_passed,
                current.passedCount,
                total,
                current.failedCount
            )
            TestStatus.FAILED -> stringProvider.getString(
                R.string.connectivity_summary_failed,
                current.failedCount,
                total
            )
            TestStatus.UNTESTED -> stringProvider.getString(R.string.common_pending_module_summary)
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
