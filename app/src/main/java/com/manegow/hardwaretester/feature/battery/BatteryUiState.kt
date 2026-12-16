package com.manegow.hardwaretester.feature.battery

import com.manegow.hardwaretester.core.model.TestStatus

enum class BatteryAutoPhase {
    WAITING_UNPLUG,
    WAITING_PLUG,
    COMPLETED
}

data class BatteryUiState(
    val isLoading: Boolean = true,
    val reading: BatteryReading? = null,
    val autoPhase: BatteryAutoPhase = BatteryAutoPhase.WAITING_UNPLUG,
    val unpluggedDetected: Boolean = false,
    val pluggedDetected: Boolean = false,
    val minVoltageVolts: Float? = null,
    val maxVoltageVolts: Float? = null,
    val maxTemperatureCelsius: Float? = null,
    val lastRecordedStatus: TestStatus = TestStatus.UNTESTED,
    val errorMessage: String? = null
)
