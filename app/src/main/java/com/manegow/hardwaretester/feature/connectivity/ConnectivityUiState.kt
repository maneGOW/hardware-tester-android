package com.manegow.hardwaretester.feature.connectivity

import androidx.annotation.StringRes
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.model.HardwareTestState
import com.manegow.hardwaretester.core.model.TestStatus

sealed interface ConnectivityDetailText {
    data class Resource(
        @StringRes val resId: Int,
        val args: List<Any> = emptyList()
    ) : ConnectivityDetailText

    data class Literal(val value: String) : ConnectivityDetailText
}

data class ConnectivityUiState(
    val wifiStatus: ConnectivitySubTestStatus = ConnectivitySubTestStatus.PENDING,
    val wifiDetail: ConnectivityDetailText = ConnectivityDetailText.Resource(R.string.common_unchecked),
    val bluetoothStatus: ConnectivitySubTestStatus = ConnectivitySubTestStatus.PENDING,
    val bluetoothDetail: ConnectivityDetailText = ConnectivityDetailText.Resource(R.string.common_unchecked),
    val cellularStatus: ConnectivitySubTestStatus = ConnectivitySubTestStatus.PENDING,
    val cellularDetail: ConnectivityDetailText = ConnectivityDetailText.Resource(R.string.common_unchecked),
    val gpsStatus: ConnectivitySubTestStatus = ConnectivitySubTestStatus.PENDING,
    val gpsDetail: ConnectivityDetailText = ConnectivityDetailText.Resource(R.string.common_unchecked),
    val isScanning: Boolean = false,
    val statusMessage: String? = null,
    val lastRecordedStatus: TestStatus = TestStatus.UNTESTED
) {
    val resolvedItems: List<ConnectivitySubTestItem>
        get() = listOf(
            ConnectivitySubTestItem(ConnectivitySubTestType.WIFI, wifiStatus, ""),
            ConnectivitySubTestItem(ConnectivitySubTestType.BLUETOOTH, bluetoothStatus, ""),
            ConnectivitySubTestItem(ConnectivitySubTestType.CELLULAR, cellularStatus, ""),
            ConnectivitySubTestItem(ConnectivitySubTestType.GPS, gpsStatus, "")
        )

    val resolvedDetails: Map<ConnectivitySubTestType, ConnectivityDetailText>
        get() = mapOf(
            ConnectivitySubTestType.WIFI to wifiDetail,
            ConnectivitySubTestType.BLUETOOTH to bluetoothDetail,
            ConnectivitySubTestType.CELLULAR to cellularDetail,
            ConnectivitySubTestType.GPS to gpsDetail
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
