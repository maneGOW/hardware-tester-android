package com.manegow.hardwaretester.feature.battery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.di.HardwareModuleBindings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class BatteryViewModel @Inject constructor(
    private val batteryReader: BatteryReader,
    private val sessionRepository: DiagnosticSessionRepository,
): ViewModel() {
    private val _uiState = MutableStateFlow(
        BatteryUiState(
            lastRecordedStatus = sessionRepository.results.value[HardwareModule.BATTERY]?.status ?: TestStatus.UNTESTED
        )
    )

    val uiState : StateFlow<BatteryUiState> = _uiState.asStateFlow()

    init {
        refreshReading()
    }

    fun refreshReading() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val reading = batteryReader.readBattery()
            _uiState.update {
                if (reading != null) {
                    it.copy(isLoading = false, reading = reading, errorMessage = null)
                } else {
                    it.copy(
                        isLoading = false,
                        errorMessage = "No se pudo leer el estado de la batería"
                    )
                }
            }
        }
    }

    fun markResult(status: TestStatus) {
        val currentReading = _uiState.value.reading
        val summary = currentReading?.let { r ->
            String.format(
                Locale.US,
                "%d%% • %.2f V • %.1f °C • %s",
                r.levelPercent,
                r.voltageVolts,
                r.temperatureCelsius,
                r.statusLabel
            )
        } ?: if (status == TestStatus.PASSED) "Batería verificada" else "Falla reportada"

        val details = currentReading?.let { r ->
            mapOf(
                "nivel" to "${r.levelPercent}%",
                "voltaje" to String.format(Locale.US, "%.2f V", r.voltageVolts),
                "temperatura" to String.format(Locale.US, "%.1f °C", r.temperatureCelsius),
                "estado" to r.statusLabel,
                "salud" to r.healthLabel
            )
        } ?: emptyMap()

        sessionRepository.updateStatus(
            module = HardwareModule.BATTERY,
            status = status,
            summary = summary,
            details = details
        )
        _uiState.update { it.copy(lastRecordedStatus = status) }
    }
}