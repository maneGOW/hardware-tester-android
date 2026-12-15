package com.manegow.hardwaretester.feature.battery

import com.manegow.hardwaretester.core.model.TestStatus

data class BatteryUiState(
    val isLoading: Boolean = true,
    val reading: BatteryReading? = null,
    val lastRecordedStatus: TestStatus = TestStatus.UNTESTED,
    val errorMessage: String? = null
)