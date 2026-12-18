package com.manegow.hardwaretester.feature.connectivity

import com.manegow.hardwaretester.core.model.HardwareTestState
import com.manegow.hardwaretester.core.model.TestStatus

data class ConnectivityUiState(
    val wifiStatus: ConnectivitySubTestStatus = ConnectivitySubTestStatus.PENDING,
    val wifiDetail: String = "Sin comprobar",
    val bluetoothStatus: ConnectivitySubTestStatus = ConnectivitySubTestStatus.PENDING,
    val bluetoothDetail: String = "Sin comprobar",
    val cellularStatus: ConnectivitySubTestStatus = ConnectivitySubTestStatus.PENDING,
    val cellularDetail: String = "Sin comprobar",
    val gpsStatus: ConnectivitySubTestStatus = ConnectivitySubTestStatus.PENDING,
    val gpsDetail: String = "Sin comprobar",
    val isScanning: Boolean = false,
    val statusMessage: String? = null,
    val lastRecordedStatus: TestStatus = TestStatus.UNTESTED
) {
    val resolvedItems: List<ConnectivitySubTestItem>
        get() = listOf(
            ConnectivitySubTestItem(ConnectivitySubTestType.WIFI, wifiStatus, wifiDetail),
            ConnectivitySubTestItem(ConnectivitySubTestType.BLUETOOTH, bluetoothStatus, bluetoothDetail),
            ConnectivitySubTestItem(ConnectivitySubTestType.CELLULAR, cellularStatus, cellularDetail),
            ConnectivitySubTestItem(ConnectivitySubTestType.GPS, gpsStatus, gpsDetail)
        )

    val passedCount: Int
        get() = resolvedItems.count { it.status == ConnectivitySubTestStatus.PASSED }

    val failedCount: Int
        get() = resolvedItems.count { it.status == ConnectivitySubTestStatus.FAILED }

    val moduleTestState: HardwareTestState
        get() = when {
            isScanning -> HardwareTestState.RUNNING
            lastRecordedStatus == TestStatus.PASSED -> HardwareTestState.PASSED
            lastRecordedStatus == TestStatus.FAILED -> HardwareTestState.FAILED
            failedCount > 0 || passedCount > 0 -> HardwareTestState.RUNNING
            else -> HardwareTestState.IDLE
        }
}
