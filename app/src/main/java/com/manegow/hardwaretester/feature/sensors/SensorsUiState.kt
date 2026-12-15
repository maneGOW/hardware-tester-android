package com.manegow.hardwaretester.feature.sensors

import com.manegow.hardwaretester.core.model.TestStatus

data class SensorsUiState(
    val isLoading: Boolean = true,
    val snapshot: GuidedSensorsSnapshot? = null,
    val manualOverrides: Map<SensorTestType, IndividualSensorStatus> = emptyMap(),
    val lastRecordedStatus: TestStatus = TestStatus.UNTESTED,
    val errorMessage: String? = null
) {
    val resolvedItems: List<GuidedSensorItem>
        get() = snapshot?.items?.map { item ->
            val overrideStatus = manualOverrides[item.type]
            if (overrideStatus != null && item.isAvailable) {
                item.copy(status = overrideStatus)
            } else {
                item
            }
        }.orEmpty()

    val availableCount: Int
        get() = resolvedItems.count { it.isAvailable }

    val passedCount: Int
        get() = resolvedItems.count { it.status == IndividualSensorStatus.PASSED }

    val failedCount: Int
        get() = resolvedItems.count { it.status == IndividualSensorStatus.FAILED }
}
