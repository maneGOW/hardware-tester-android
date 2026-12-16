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
    private var latestRawSnapshot: GuidedSensorsSnapshot? = null
    private var armedGuidedSensors = setOf<SensorTestType>()
    private var activeGuidedSensor: SensorTestType? = null
    private var unlockedAfterEntry = setOf<SensorTestType>()

    init {
        startObserving()
    }

    fun startObserving() {
        observingJob?.cancel()
        armedGuidedSensors = emptySet()
        activeGuidedSensor = null
        latestRawSnapshot = null
        unlockedAfterEntry = emptySet()
        sensorsReader.resetMeasurements()

        observingJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    snapshot = null,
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
                .collect { rawSnapshot ->
                    latestRawSnapshot = rawSnapshot
                    publishFilteredSnapshot()
                }
        }
    }

    fun enterGuidedSensor(type: SensorTestType) {
        activeGuidedSensor = type
        armedGuidedSensors = armedGuidedSensors + type
        unlockedAfterEntry = unlockedAfterEntry - type
        sensorsReader.resetMeasurements()

        _uiState.update { current ->
            val resetItems = current.snapshot?.items?.map { item ->
                if (item.type == type && item.isAvailable && item.status != IndividualSensorStatus.UNAVAILABLE) {
                    item.copy(
                        progressFraction = 0f,
                        status = IndividualSensorStatus.PENDING
                    )
                } else {
                    item
                }
            }
            current.copy(
                snapshot = resetItems?.let { GuidedSensorsSnapshot(it) },
                manualOverrides = current.manualOverrides - type
            )
        }
    }

    fun exitGuidedSensor() {
        activeGuidedSensor = null
        publishFilteredSnapshot()
    }

    fun restartGuidedSensor(type: SensorTestType) {
        enterGuidedSensor(type)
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

    private fun publishFilteredSnapshot() {
        val raw = latestRawSnapshot ?: return
        val filteredItems = raw.items.map { item ->
            if (!item.isAvailable || item.status == IndividualSensorStatus.UNAVAILABLE) {
                item
            } else if (item.type !in armedGuidedSensors) {
                item.copy(
                    progressFraction = 0f,
                    status = IndividualSensorStatus.PENDING
                )
            } else {
                if (activeGuidedSensor == item.type && item.progressFraction > 0.02f) {
                    unlockedAfterEntry = unlockedAfterEntry + item.type
                }

                if (item.type in unlockedAfterEntry) {
                    item
                } else {
                    item.copy(
                        progressFraction = 0f,
                        status = IndividualSensorStatus.PENDING
                    )
                }
            }
        }

        _uiState.update {
            it.copy(
                isLoading = false,
                snapshot = GuidedSensorsSnapshot(items = filteredItems),
                errorMessage = null
            )
        }
    }
}
