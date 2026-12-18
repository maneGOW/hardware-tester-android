package com.manegow.hardwaretester.feature.battery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.HardwareTestState
import com.manegow.hardwaretester.core.model.TestStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class BatteryViewModel @Inject constructor(
    private val batteryReader: BatteryReader,
    private val sessionRepository: DiagnosticSessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        BatteryUiState(
            lastRecordedStatus = sessionRepository.results.value[HardwareModule.BATTERY]?.status
                ?: TestStatus.UNTESTED
        )
    )
    val uiState: StateFlow<BatteryUiState> = _uiState.asStateFlow()

    private val _navigateBackEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val navigateBackEvent: SharedFlow<Unit> = _navigateBackEvent.asSharedFlow()

    private var observationJob: Job? = null
    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            sessionRepository.results.collect { results ->
                val status = results[HardwareModule.BATTERY]?.status ?: TestStatus.UNTESTED
                _uiState.update { it.copy(lastRecordedStatus = status) }
            }
        }
        startAutoObservation()
    }

    fun startAutoObservation() {
        observationJob?.cancel()
        _uiState.update { current ->
            val nextTestState = when (current.testState) {
                HardwareTestState.PASSED,
                HardwareTestState.FAILED,
                HardwareTestState.UNSUPPORTED -> current.testState
                else -> HardwareTestState.RUNNING
            }
            current.copy(
                isInitialLoading = current.reading == null,
                testState = nextTestState,
                errorReason = null
            )
        }

        observationJob = viewModelScope.launch {
            batteryReader.observeBattery()
                .catch {
                    _uiState.update { current ->
                        val fallbackState = if (current.reading == null) {
                            HardwareTestState.UNSUPPORTED
                        } else {
                            HardwareTestState.FAILED
                        }
                        current.copy(
                            isInitialLoading = false,
                            isRefreshing = false,
                            testState = fallbackState,
                            errorReason = BatteryErrorReason.OBSERVATION_INTERRUPTED
                        )
                    }
                }
                .collect { reading ->
                    consumeReading(reading)
                }
        }
    }

    fun refreshReading() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    isInitialLoading = current.reading == null,
                    isRefreshing = current.reading != null,
                    errorReason = null
                )
            }

            val reading = runCatching { batteryReader.readBattery() }.getOrNull()
            if (reading != null) {
                consumeReading(reading)
            } else {
                _uiState.update { current ->
                    val nextTestState = if (current.reading == null) {
                        HardwareTestState.UNSUPPORTED
                    } else {
                        current.testState
                    }
                    current.copy(
                        isInitialLoading = false,
                        isRefreshing = false,
                        testState = nextTestState,
                        errorReason = BatteryErrorReason.READ_FAILED
                    )
                }
            }
        }
    }

    fun restartAutoCycle() {
        _uiState.update { current ->
            val currentVoltage = current.reading?.voltageVolts?.takeIf { it > 0f }
            val currentTemp = current.reading?.temperatureCelsius
            current.copy(
                testState = HardwareTestState.RUNNING,
                autoPhase = BatteryAutoPhase.WAITING_UNPLUG,
                unpluggedDetected = false,
                pluggedDetected = false,
                minVoltageVolts = currentVoltage,
                maxVoltageVolts = currentVoltage,
                maxTemperatureCelsius = currentTemp,
                errorReason = null
            )
        }
        _uiState.value.reading?.let(::consumeReading)
    }

    fun markUnsupported() {
        _uiState.update {
            it.copy(
                isInitialLoading = false,
                isRefreshing = false,
                testState = HardwareTestState.UNSUPPORTED,
                errorReason = BatteryErrorReason.UNSUPPORTED_HARDWARE
            )
        }
    }

    fun markResult(status: TestStatus, navigateAfterSave: Boolean = false) {
        val current = _uiState.value
        val r = current.reading

        val details = buildMap {
            if (r != null) {
                put("level_percent", r.levelPercent.toString())
                put("voltage_volts", r.voltageVolts.toString())
                put("temperature_celsius", r.temperatureCelsius.toString())
                put("is_charging", r.isCharging.toString())
                put("status_label", r.statusLabel)
                put("health_label", r.healthLabel)
            }
            put("unplugged_detected", current.unpluggedDetected.toString())
            put("plugged_detected", current.pluggedDetected.toString())
            current.minVoltageVolts?.let { put("min_voltage_volts", it.toString()) }
            current.maxVoltageVolts?.let { put("max_voltage_volts", it.toString()) }
            current.maxTemperatureCelsius?.let { put("max_temperature_celsius", it.toString()) }
        }

        val nextTestState = when (status) {
            TestStatus.PASSED -> HardwareTestState.PASSED
            TestStatus.FAILED -> HardwareTestState.FAILED
            TestStatus.UNTESTED -> HardwareTestState.IDLE
        }

        viewModelScope.launch {
            sessionRepository.updateStatus(
                module = HardwareModule.BATTERY,
                status = status,
                summary = r?.statusLabel ?: status.name,
                details = details
            )
            _uiState.update {
                it.copy(
                    testState = nextTestState,
                    lastRecordedStatus = status
                )
            }
            if (navigateAfterSave) {
                _navigateBackEvent.tryEmit(Unit)
            }
        }
    }

    private fun consumeReading(reading: BatteryReading) {
        _uiState.update { prev ->
            val validVoltage = reading.voltageVolts.takeIf { it > 0f }
            val minV = listOfNotNull(prev.minVoltageVolts, validVoltage).minOrNull()
            val maxV = listOfNotNull(prev.maxVoltageVolts, validVoltage).maxOrNull()
            val maxT = listOfNotNull(prev.maxTemperatureCelsius, reading.temperatureCelsius).maxOrNull()

            val unplugged = prev.unpluggedDetected || !reading.isCharging
            val plugged = prev.pluggedDetected || reading.isCharging

            val nextPhase = when {
                unplugged && plugged -> BatteryAutoPhase.COMPLETED
                reading.isCharging -> BatteryAutoPhase.WAITING_UNPLUG
                else -> BatteryAutoPhase.WAITING_PLUG
            }

            val nextTestState = when (prev.testState) {
                HardwareTestState.PASSED,
                HardwareTestState.FAILED,
                HardwareTestState.UNSUPPORTED -> prev.testState
                else -> HardwareTestState.RUNNING
            }

            prev.copy(
                isInitialLoading = false,
                isRefreshing = false,
                testState = nextTestState,
                reading = reading,
                unpluggedDetected = unplugged,
                pluggedDetected = plugged,
                minVoltageVolts = minV,
                maxVoltageVolts = maxV,
                maxTemperatureCelsius = maxT,
                autoPhase = nextPhase,
                errorReason = null
            )
        }
    }
}
