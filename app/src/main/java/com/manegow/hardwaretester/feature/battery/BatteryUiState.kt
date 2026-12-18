package com.manegow.hardwaretester.feature.battery

import com.manegow.hardwaretester.core.model.HardwareTestState
import com.manegow.hardwaretester.core.model.TestStatus

enum class BatteryAutoPhase {
    WAITING_UNPLUG,
    WAITING_PLUG,
    COMPLETED
}

enum class BatteryErrorReason {
    READ_FAILED,
    OBSERVATION_INTERRUPTED,
    UNSUPPORTED_HARDWARE
}

data class BatteryUiState(
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val testState: HardwareTestState = HardwareTestState.IDLE,
    val reading: BatteryReading? = null,
    val autoPhase: BatteryAutoPhase = BatteryAutoPhase.WAITING_UNPLUG,
    val unpluggedDetected: Boolean = false,
    val pluggedDetected: Boolean = false,
    val minVoltageVolts: Float? = null,
    val maxVoltageVolts: Float? = null,
    val maxTemperatureCelsius: Float? = null,
    val lastRecordedStatus: TestStatus = TestStatus.UNTESTED,
    val errorReason: BatteryErrorReason? = null
)
