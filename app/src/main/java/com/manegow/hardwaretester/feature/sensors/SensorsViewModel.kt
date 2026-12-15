package com.manegow.hardwaretester.feature.sensors

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SensorsViewModel @Inject constructor(
    private val sensorsReader: SensorsReader,
    private val sessionRepository: DiagnosticSessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SensorsUiState(
            lastRecordedStatus = sessionRepository.results.value[HardwareModule.SENSORS]?.status
                ?: TestStatus.UNTESTED
        )
    )
    val uiState: StateFlow<SensorsUiState> = _uiState.asStateFlow()

    private var observingJob: Job? = null

    init {
        startObserving()
    }

    fun startObserving() {
        observingJob?.cancel()
        observingJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    manualOverrides = emptyMap(),
                    errorMessage = null
                )
            }
            sensorsReader.observeGuidedSensors()
                .catch {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "No se pudieron leer las pruebas de sensores"
                        )
                    }
                }
                .collect { snapshot ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            snapshot = snapshot,
                            errorMessage = null
                        )
                    }
                }
        }
    }

    fun markSensorFailed(type: SensorTestType) {
        _uiState.update { current ->
            val currentStatus = current.resolvedItems.find { it.type == type }?.status
            if (currentStatus == IndividualSensorStatus.UNAVAILABLE) return@update current
            current.copy(
                manualOverrides = current.manualOverrides + (type to IndividualSensorStatus.FAILED)
            )
        }
    }

    fun clearSensorOverride(type: SensorTestType) {
        _uiState.update { current ->
            current.copy(manualOverrides = current.manualOverrides - type)
        }
    }

    fun markModuleResult(status: TestStatus) {
        val state = _uiState.value
        val items = state.resolvedItems
        val summary = if (items.isNotEmpty()) {
            "Aprobados: ${state.passedCount}/${state.availableCount} • Fallas: ${state.failedCount}"
        } else if (status == TestStatus.PASSED) {
            "Sensores verificados"
        } else {
            "Falla en sensores"
        }

        val details = items.associate { item ->
            item.type.name.lowercase() to "${item.status.name} (${item.latestReadingText})"
        }

        sessionRepository.updateStatus(
            module = HardwareModule.SENSORS,
            status = status,
            summary = summary,
            details = details
        )
        _uiState.update { it.copy(lastRecordedStatus = status) }
    }
}
