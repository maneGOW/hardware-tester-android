package com.manegow.hardwaretester.feature.sensors

enum class IndividualSensorStatus {
    UNAVAILABLE,
    PENDING,
    PASSED,
    FAILED
}

data class GuidedSensorItem(
    val type: SensorTestType,
    val isAvailable: Boolean,
    val latestReadingText: String,
    val progressFraction: Float,
    val thresholdDescription: String,
    val status: IndividualSensorStatus,
    val lastEventTimestampMs: Long?
)

data class GuidedSensorsSnapshot(
    val items: List<GuidedSensorItem>
) {
    val availableCount: Int get() = items.count { it.isAvailable }
    val passedCount: Int get() = items.count { it.status == IndividualSensorStatus.PASSED }
    val allAvailablePassed: Boolean
        get() = availableCount > 0 && items.filter { it.isAvailable }.all { it.status == IndividualSensorStatus.PASSED }
}