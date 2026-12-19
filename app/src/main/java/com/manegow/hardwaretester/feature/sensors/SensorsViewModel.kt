package com.manegow.hardwaretester.feature.sensors

import android.annotation.SuppressLint
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.DiagnosticFailureCode
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.di.StringProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@HiltViewModel
class SensorsViewModel @Inject constructor(
    private val sensorsReader: SensorsReader,
    private val sessionRepository: DiagnosticSessionRepository,
    private val stringProvider: StringProvider,
    private val thresholds: SensorThresholdsConfig = SensorThresholdsConfig()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SensorsUiState(
            lastRecordedStatus = sessionRepository.results.value[HardwareModule.SENSORS]?.status
                ?: TestStatus.UNTESTED
        )
    )
    val uiState: StateFlow<SensorsUiState> = _uiState.asStateFlow()

    private var observingJob: Job? = null
    private var guidedTimeoutJob: Job? = null
    private var latestRawSnapshot: GuidedSensorsSnapshot? = null
    private var lastFailureCode: DiagnosticFailureCode = DiagnosticFailureCode.NONE
    private var lastFailureDetail: String? = null

    init {
        viewModelScope.launch {
            sessionRepository.results.collect { results ->
                val status = results[HardwareModule.SENSORS]?.status ?: TestStatus.UNTESTED
                _uiState.update { it.copy(lastRecordedStatus = status) }
            }
        }
        startObserving()
    }

    fun startObserving() {
        observingJob?.cancel()
        guidedTimeoutJob?.cancel()
        latestRawSnapshot = null
        lastFailureCode = DiagnosticFailureCode.NONE
        lastFailureDetail = null
        sensorsReader.resetMeasurements()

        _uiState.update { current ->
            current.copy(
                isLoading = true,
                snapshot = null,
                activeGuidedSensor = null,
                armedGuidedSensors = emptySet(),
                unlockedSensors = emptySet(),
                committedPassedSensors = emptySet(),
                lastKnownReadings = emptyMap(),
                manualOverrides = emptyMap(),
                isGuidedSensorStalled = false,
                errorReason = null
            )
        }

        observingJob = viewModelScope.launch {
            try {
                sensorsReader.observeGuidedSensors()
                    .catch { cause ->
                        if (cause is CancellationException) throw cause
                        lastFailureCode = DiagnosticFailureCode.IO_ERROR
                        lastFailureDetail = cause.message ?: SensorErrorReason.READ_INTERRUPTED.name
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorReason = SensorErrorReason.READ_INTERRUPTED
                            )
                        }
                    }
                    .collect { rawSnapshot ->
                        latestRawSnapshot = rawSnapshot
                        publishFilteredSnapshot()
                    }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun enterGuidedSensor(type: SensorTestType) {
        sensorsReader.resetMeasurements(type)
        _uiState.update { current ->
            val resetItems = current.snapshot?.items?.map { item ->
                if (item.type == type && item.isAvailable && item.status != IndividualSensorStatus.UNAVAILABLE) {
                    item.copy(
                        latestReadingText = "",
                        progressFraction = 0f,
                        status = IndividualSensorStatus.PENDING,
                        lastEventTimestampMs = null
                    )
                } else {
                    item
                }
            }
            current.copy(
                activeGuidedSensor = type,
                armedGuidedSensors = current.armedGuidedSensors + type,
                unlockedSensors = current.unlockedSensors - type,
                committedPassedSensors = current.committedPassedSensors - type,
                lastKnownReadings = current.lastKnownReadings - type,
                snapshot = resetItems?.let { GuidedSensorsSnapshot(it) },
                manualOverrides = current.manualOverrides - type,
                isGuidedSensorStalled = false
            )
        }
        armGuidedTimeout(type)
    }

    fun exitGuidedSensor() {
        guidedTimeoutJob?.cancel()
        _uiState.update {
            it.copy(
                activeGuidedSensor = null,
                isGuidedSensorStalled = false
            )
        }
        publishFilteredSnapshot()
    }

    fun restartGuidedSensor(type: SensorTestType) {
        enterGuidedSensor(type)
    }

    fun markSensorFailed(type: SensorTestType) {
        guidedTimeoutJob?.cancel()
        _uiState.update { current ->
            val currentStatus = current.resolvedItems.find { it.type == type }?.status
            if (currentStatus == IndividualSensorStatus.UNAVAILABLE) return@update current
            current.copy(
                committedPassedSensors = current.committedPassedSensors - type,
                manualOverrides = current.manualOverrides + (type to IndividualSensorStatus.FAILED),
                isGuidedSensorStalled = false
            )
        }
    }

    fun clearSensorOverride(type: SensorTestType) {
        _uiState.update { current ->
            current.copy(manualOverrides = current.manualOverrides - type)
        }
        if (_uiState.value.activeGuidedSensor == type) {
            armGuidedTimeout(type)
        }
    }

    fun markModuleResult(status: TestStatus) {
        guidedTimeoutJob?.cancel()
        val state = _uiState.value
        val items = state.resolvedItems
        val summary = if (items.isNotEmpty()) {
            stringProvider.getString(
                R.string.sensors_summary_counts,
                state.passedCount,
                state.availableCount,
                state.failedCount
            )
        } else if (status == TestStatus.PASSED) {
            stringProvider.getString(R.string.sensors_summary_passed)
        } else {
            stringProvider.getString(R.string.sensors_summary_failed)
        }

        val details = buildMap {
            items.forEach { item ->
                put(item.type.name.lowercase(), "${item.status.name} (${item.latestReadingText})")
            }
            if (lastFailureCode != DiagnosticFailureCode.NONE) {
                put("failure_code", lastFailureCode.name)
                lastFailureDetail?.takeIf { it.isNotBlank() }?.let { put("failure_detail", it) }
            }
        }

        viewModelScope.launch {
            sessionRepository.updateStatus(
                module = HardwareModule.SENSORS,
                status = status,
                summary = summary,
                details = details
            )
            _uiState.update { it.copy(lastRecordedStatus = status) }
        }
    }

    private fun armGuidedTimeout(type: SensorTestType) {
        guidedTimeoutJob?.cancel()
        val timeoutMs = thresholds.guidedSensorTimeoutMs.coerceAtLeast(1L)
        guidedTimeoutJob = viewModelScope.launch {
            delay(timeoutMs.milliseconds)
            val current = _uiState.value
            val targetItem = current.resolvedItems.find { it.type == type }
            if (
                current.activeGuidedSensor == type &&
                targetItem != null &&
                targetItem.isAvailable &&
                targetItem.status == IndividualSensorStatus.PENDING &&
                targetItem.progressFraction <= 0.02f
            ) {
                lastFailureCode = DiagnosticFailureCode.TIMEOUT
                lastFailureDetail = "No events from ${type.name} within ${timeoutMs}ms"
                _uiState.update { it.copy(isGuidedSensorStalled = true) }
            }
        }
    }

    private fun publishFilteredSnapshot() {
        val raw = latestRawSnapshot ?: return
        _uiState.update { current ->
            val updatedUnlocked = if (
                current.activeGuidedSensor != null &&
                raw.items.any {
                    it.type == current.activeGuidedSensor &&
                            it.isAvailable &&
                            it.progressFraction > 0.02f
                }
            ) {
                current.unlockedSensors + current.activeGuidedSensor
            } else {
                current.unlockedSensors
            }

            val newlyPassedTypes = raw.items
                .filter { item ->
                    item.isAvailable &&
                            item.status == IndividualSensorStatus.PASSED &&
                            current.manualOverrides[item.type] != IndividualSensorStatus.FAILED
                }
                .map { it.type }
                .toSet()

            val updatedCommittedPassed = current.committedPassedSensors + newlyPassedTypes

            val updatedLastKnownReadings = current.lastKnownReadings + raw.items
                .filter { item ->
                    item.isAvailable &&
                            item.status != IndividualSensorStatus.UNAVAILABLE &&
                            (item.status == IndividualSensorStatus.PASSED || item.latestReadingText.isNotBlank())
                }
                .associateBy { it.type }

            val hasAnyAvailable = raw.items.any { it.isAvailable }
            val filteredItems = raw.items.map { item ->
                if (!item.isAvailable || item.status == IndividualSensorStatus.UNAVAILABLE) {
                    item
                } else if (item.type !in current.armedGuidedSensors || item.type !in updatedUnlocked) {
                    item.copy(
                        progressFraction = 0f,
                        status = IndividualSensorStatus.PENDING
                    )
                } else {
                    item
                }
            }

            val activeItem = current.activeGuidedSensor?.let { activeType ->
                filteredItems.find { it.type == activeType }
            }
            val shouldClearStall = activeItem == null ||
                    activeItem.status == IndividualSensorStatus.PASSED ||
                    activeItem.status == IndividualSensorStatus.FAILED ||
                    activeItem.progressFraction > 0.02f

            if (shouldClearStall) {
                guidedTimeoutJob?.cancel()
                if (lastFailureCode == DiagnosticFailureCode.TIMEOUT) {
                    lastFailureCode = DiagnosticFailureCode.NONE
                    lastFailureDetail = null
                }
            }

            val nextErrorReason = if (hasAnyAvailable) null else SensorErrorReason.UNSUPPORTED_HARDWARE
            if (nextErrorReason == SensorErrorReason.UNSUPPORTED_HARDWARE) {
                lastFailureCode = DiagnosticFailureCode.HARDWARE_UNSUPPORTED
                lastFailureDetail = SensorErrorReason.UNSUPPORTED_HARDWARE.name
            }

            current.copy(
                isLoading = false,
                unlockedSensors = updatedUnlocked,
                committedPassedSensors = updatedCommittedPassed,
                lastKnownReadings = updatedLastKnownReadings,
                snapshot = GuidedSensorsSnapshot(items = filteredItems),
                isGuidedSensorStalled = if (shouldClearStall) false else current.isGuidedSensorStalled,
                errorReason = nextErrorReason
            )
        }
    }

    @SuppressLint("EmptySuperCall")
    override fun onCleared() {
        guidedTimeoutJob?.cancel()
        observingJob?.cancel()
        super.onCleared()
    }
}
