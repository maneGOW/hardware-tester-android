package com.manegow.hardwaretester.feature.connectivity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.dispatchers.AppDispatchers
import com.manegow.hardwaretester.core.model.DiagnosticFailureCode
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.di.StringProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.concurrent.TimeoutException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

@HiltViewModel
class ConnectivityViewModel @Inject constructor(
    private val hardwareController: ConnectivityHardwareController,
    private val sessionRepository: DiagnosticSessionRepository,
    private val stringProvider: StringProvider,
    private val dispatchers: AppDispatchers
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConnectivityUiState())
    val uiState: StateFlow<ConnectivityUiState> = _uiState.asStateFlow()

    private var scanJob: Job? = null
    private var lastFailureCode: DiagnosticFailureCode = DiagnosticFailureCode.NONE
    private var lastFailureDetail: String? = null

    init {
        viewModelScope.launch {
            sessionRepository.results.collect { resultsMap ->
                val existing = resultsMap[HardwareModule.CONNECTIVITY]?.status ?: TestStatus.UNTESTED
                _uiState.update { it.copy(lastRecordedStatus = existing) }
            }
        }
    }

    fun runAllChecks() {
        scanJob?.cancel()
        _uiState.update { it.copy(isScanning = true, statusMessage = null) }

        scanJob = viewModelScope.launch {
            try {
                val reportResult = hardwareController.runAllChecksWithTimeout(timeoutMs = 4_000L)
                val report = reportResult.getOrElse { error ->
                    val code = mapFailureCode(error)
                    lastFailureCode = code
                    lastFailureDetail = error.message
                    _uiState.update {
                        it.copy(
                            isScanning = false,
                            statusMessage = "[${code.name}] ${error.message ?: ""}".trim()
                        )
                    }
                    return@launch
                }

                lastFailureCode = DiagnosticFailureCode.NONE
                lastFailureDetail = null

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
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun checkSubTest(type: ConnectivitySubTestType) {
        scanJob?.cancel()
        _uiState.update { it.copy(isScanning = true, statusMessage = null) }

        scanJob = viewModelScope.launch {
            try {
                val result = withTimeoutOrNull(2_500.milliseconds) {
                    withContext(dispatchers.io) {
                        when (type) {
                            ConnectivitySubTestType.WIFI -> hardwareController.checkWifi()
                            ConnectivitySubTestType.BLUETOOTH -> hardwareController.checkBluetooth()
                            ConnectivitySubTestType.CELLULAR -> hardwareController.checkCellular()
                            ConnectivitySubTestType.GPS -> hardwareController.checkGps()
                        }
                    }
                }

                if (result == null) {
                    lastFailureCode = DiagnosticFailureCode.TIMEOUT
                    lastFailureDetail = "${type.name} check timed out"
                    _uiState.update {
                        it.copy(
                            isScanning = false,
                            statusMessage = "[${DiagnosticFailureCode.TIMEOUT.name}] ${type.name}"
                        )
                    }
                    return@launch
                }

                lastFailureCode = if (result.status == ConnectivitySubTestStatus.FAILED) {
                    DiagnosticFailureCode.HARDWARE_UNSUPPORTED
                } else {
                    DiagnosticFailureCode.NONE
                }
                lastFailureDetail = result.message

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
            } catch (e: CancellationException) {
                throw e
            }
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
        scanJob?.cancel()
        scanJob = null
        lastFailureCode = DiagnosticFailureCode.NONE
        lastFailureDetail = null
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
        val details = buildMap {
            put("wifi", current.wifiStatus.name)
            put("bluetooth", current.bluetoothStatus.name)
            put("datos_moviles", current.cellularStatus.name)
            put("gps", current.gpsStatus.name)
            if (lastFailureCode != DiagnosticFailureCode.NONE) {
                put("failure_code", lastFailureCode.name)
                lastFailureDetail?.takeIf { it.isNotBlank() }?.let { put("failure_detail", it) }
            }
        }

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

    private fun mapFailureCode(error: Throwable): DiagnosticFailureCode = when (error) {
        is TimeoutException -> DiagnosticFailureCode.TIMEOUT
        is SecurityException -> DiagnosticFailureCode.PERMISSION_DENIED
        else -> DiagnosticFailureCode.UNKNOWN
    }
}
