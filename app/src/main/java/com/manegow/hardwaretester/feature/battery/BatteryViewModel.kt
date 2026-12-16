package com.manegow.hardwaretester.feature.battery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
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
        _uiState.update { it.copy(isLoading = it.reading == null, errorMessage = null) }

        observationJob = viewModelScope.launch {
            batteryReader.observeBattery()
                .catch { ex ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = ex.localizedMessage ?: "No se pudo observar la batería"
                        )
                    }
                }
                .collect { reading ->
                    consumeReading(reading)
                }
        }
    }

    fun refreshReading() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val reading = batteryReader.readBattery()
            if (reading != null) {
                consumeReading(reading)
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "No se pudo leer el estado de la batería"
                    )
                }
            }
        }
    }

    fun restartAutoCycle() {
        _uiState.update {
            it.copy(
                autoPhase = BatteryAutoPhase.WAITING_UNPLUG,
                unpluggedDetected = false,
                pluggedDetected = false,
                minVoltageVolts = it.reading?.voltageVolts,
                maxVoltageVolts = it.reading?.voltageVolts,
                maxTemperatureCelsius = it.reading?.temperatureCelsius,
                errorMessage = null
            )
        }
        _uiState.value.reading?.let(::consumeReading)
    }

    fun markResult(status: TestStatus, navigateAfterSave: Boolean = false) {
        val current = _uiState.value
        val r = current.reading
        val summary = r?.let {
            String.format(
                Locale.US,
                "%d%% • %.2f V • %.1f °C • %s",
                it.levelPercent,
                it.voltageVolts,
                it.temperatureCelsius,
                it.statusLabel
            )
        } ?: if (status == TestStatus.PASSED) "Batería verificada" else "Falla reportada"

        val details = buildMap {
            if (r != null) {
                put("nivel", "${r.levelPercent}%")
                put("voltaje", String.format(Locale.US, "%.2f V", r.voltageVolts))
                put("temperatura", String.format(Locale.US, "%.1f °C", r.temperatureCelsius))
                put("estado", r.statusLabel)
                put("salud", r.healthLabel)
            }
            put("desconexion_usb", if (current.unpluggedDetected) "OK" else "Pendiente")
            put("conexion_usb", if (current.pluggedDetected) "OK" else "Pendiente")
            current.minVoltageVolts?.let {
                put("voltaje_min", String.format(Locale.US, "%.2f V", it))
            }
            current.maxVoltageVolts?.let {
                put("voltaje_max", String.format(Locale.US, "%.2f V", it))
            }
            current.maxTemperatureCelsius?.let {
                put("temp_max", String.format(Locale.US, "%.1f °C", it))
            }
        }

        viewModelScope.launch {
            sessionRepository.updateStatus(
                module = HardwareModule.BATTERY,
                status = status,
                summary = summary,
                details = details
            )
            _uiState.update { it.copy(lastRecordedStatus = status) }
            if (navigateAfterSave) {
                _navigateBackEvent.tryEmit(Unit)
            }
        }
    }

    private fun consumeReading(reading: BatteryReading) {
        _uiState.update { prev ->
            val minV = listOfNotNull(prev.minVoltageVolts, reading.voltageVolts)
                .filter { it > 0f }
                .minOrNull()
            val maxV = listOfNotNull(prev.maxVoltageVolts, reading.voltageVolts)
                .filter { it > 0f }
                .maxOrNull()
            val maxT = listOfNotNull(prev.maxTemperatureCelsius, reading.temperatureCelsius)
                .maxOrNull()

            val unplugged = prev.unpluggedDetected || !reading.isCharging
            val plugged = prev.pluggedDetected || reading.isCharging

            val nextPhase = when {
                unplugged && plugged -> BatteryAutoPhase.COMPLETED
                reading.isCharging -> BatteryAutoPhase.WAITING_UNPLUG
                else -> BatteryAutoPhase.WAITING_PLUG
            }

            prev.copy(
                isLoading = false,
                reading = reading,
                unpluggedDetected = unplugged,
                pluggedDetected = plugged,
                minVoltageVolts = minV,
                maxVoltageVolts = maxV,
                maxTemperatureCelsius = maxT,
                autoPhase = nextPhase,
                errorMessage = null
            )
        }
    }
}
