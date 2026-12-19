package com.manegow.hardwaretester.feature.sensors

import com.manegow.hardwaretester.core.model.HardwareTestState
import com.manegow.hardwaretester.core.model.TestStatus

enum class SensorErrorReason {
    READ_INTERRUPTED,
    UNSUPPORTED_HARDWARE,
    SENSOR_TIMEOUT
}

data class SensorsUiState(
    val isLoading: Boolean = true,
    val snapshot: GuidedSensorsSnapshot? = null,
    val activeGuidedSensor: SensorTestType? = null,
    val armedGuidedSensors: Set<SensorTestType> = emptySet(),
    val unlockedSensors: Set<SensorTestType> = emptySet(),
    val committedPassedSensors: Set<SensorTestType> = emptySet(),
    val lastKnownReadings: Map<SensorTestType, GuidedSensorItem> = emptyMap(),
    val manualOverrides: Map<SensorTestType, IndividualSensorStatus> = emptyMap(),
    val isGuidedSensorStalled: Boolean = false,
    val lastRecordedStatus: TestStatus = TestStatus.UNTESTED,
    val errorReason: SensorErrorReason? = null
) {
    val resolvedItems: List<GuidedSensorItem>
        get() = snapshot?.items?.map { item ->
            val overrideStatus = manualOverrides[item.type]
            when {
                !item.isAvailable || item.status == IndividualSensorStatus.UNAVAILABLE -> item
                overrideStatus == IndividualSensorStatus.FAILED -> item.copy(status = overrideStatus)
                item.type in committedPassedSensors && item.status != IndividualSensorStatus.PASSED -> {
                    val cached = lastKnownReadings[item.type]
                    item.copy(
                        status = IndividualSensorStatus.PASSED,
                        progressFraction = maxOf(item.progressFraction, cached?.progressFraction ?: 1f),
                        latestReadingText = item.latestReadingText.ifBlank { cached?.latestReadingText.orEmpty() },
                        lastEventTimestampMs = item.lastEventTimestampMs ?: cached?.lastEventTimestampMs
                    )
                }
                else -> item
            }
        }.orEmpty()

    val activeGuidedItem: GuidedSensorItem?
        get() = activeGuidedSensor?.let { activeType ->
            resolvedItems.find { it.type == activeType }
        }

    val availableCount: Int
        get() = resolvedItems.count { it.isAvailable }

    val passedCount: Int
        get() = resolvedItems.count { it.status == IndividualSensorStatus.PASSED }

    val failedCount: Int
        get() = resolvedItems.count { it.status == IndividualSensorStatus.FAILED }

    val moduleTestState: HardwareTestState
        get() = when {
            isLoading -> HardwareTestState.IDLE
            errorReason == SensorErrorReason.UNSUPPORTED_HARDWARE ||
                    (!isLoading && snapshot != null && availableCount == 0) -> HardwareTestState.UNSUPPORTED
            errorReason == SensorErrorReason.READ_INTERRUPTED -> HardwareTestState.FAILED
            activeGuidedSensor != null -> HardwareTestState.RUNNING
            lastRecordedStatus == TestStatus.PASSED -> HardwareTestState.PASSED
            lastRecordedStatus == TestStatus.FAILED -> HardwareTestState.FAILED
            armedGuidedSensors.isNotEmpty() || passedCount > 0 || failedCount > 0 -> HardwareTestState.RUNNING
            else -> HardwareTestState.IDLE
        }
}
