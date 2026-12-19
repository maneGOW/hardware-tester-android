package com.manegow.hardwaretester.feature.connectivity

import androidx.annotation.StringRes
import com.manegow.hardwaretester.R

enum class ConnectivitySubTestType(
    @StringRes val titleRes: Int,
    @StringRes val instructionRes: Int
) {
    WIFI(
        titleRes = R.string.connectivity_subtest_wifi_title,
        instructionRes = R.string.connectivity_subtest_wifi_instruction
    ),
    BLUETOOTH(
        titleRes = R.string.connectivity_subtest_bluetooth_title,
        instructionRes = R.string.connectivity_subtest_bluetooth_instruction
    ),
    CELLULAR(
        titleRes = R.string.connectivity_subtest_cellular_title,
        instructionRes = R.string.connectivity_subtest_cellular_instruction
    ),
    GPS(
        titleRes = R.string.connectivity_subtest_gps_title,
        instructionRes = R.string.connectivity_subtest_gps_instruction
    )
}

enum class ConnectivitySubTestStatus {
    PENDING,
    PASSED,
    FAILED
}

data class ConnectivitySubTestItem(
    val type: ConnectivitySubTestType,
    val status: ConnectivitySubTestStatus,
    val detailText: String
)

data class SubTestCheckResult(
    val status: ConnectivitySubTestStatus,
    val detail: String,
    val message: String? = null
)

data class ConnectivityScanReport(
    val wifi: SubTestCheckResult,
    val bluetooth: SubTestCheckResult,
    val cellular: SubTestCheckResult,
    val gps: SubTestCheckResult
)
