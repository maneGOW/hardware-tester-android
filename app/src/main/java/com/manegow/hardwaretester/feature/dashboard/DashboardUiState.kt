package com.manegow.hardwaretester.feature.dashboard

import com.manegow.hardwaretester.core.model.DiagnosticResult
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus

data class DashboardUiState(
    val items: List<DiagnosticResult> = emptyList(),
    val passedCount: Int = 0,
    val failedCount: Int = 0,
    val untestedCount: Int = 0
) {
    val totalCount: Int get() = items.size

    companion object {
        fun fromResults(resultsMap: Map<HardwareModule, DiagnosticResult>): DashboardUiState {
            val ordered = HardwareModule.entries.map { module ->
                resultsMap[module] ?: DiagnosticResult(module = module)
            }
            return DashboardUiState(
                items = ordered,
                passedCount = ordered.count { it.status == TestStatus.PASSED },
                failedCount = ordered.count { it.status == TestStatus.FAILED },
                untestedCount = ordered.count { it.status == TestStatus.UNTESTED }
            )
        }
    }
}