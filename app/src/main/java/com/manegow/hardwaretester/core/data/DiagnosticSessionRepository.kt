package com.manegow.hardwaretester.core.data

import com.manegow.hardwaretester.core.model.DiagnosticResult
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DiagnosticSessionRepository @Inject constructor() {

    private val initialResults: Map<HardwareModule, DiagnosticResult> =
        HardwareModule.entries.associateWith { module ->
            DiagnosticResult(module = module)
        }

    private val _results = MutableStateFlow(initialResults)
    val results = _results.asStateFlow()

    fun recordResult(result: DiagnosticResult) {
        _results.update { current ->
            current + (result.module to result)
        }
    }

    fun updateStatus(
        module: HardwareModule,
        status: TestStatus,
        summary: String,
        details: Map<String, String> = emptyMap(),
        testedAtEpochMs: Long = System.currentTimeMillis()
    ) {
        recordResult(
            DiagnosticResult(
                module = module,
                status = status,
                summary = summary,
                details = details,
                testedAtEpochMs = testedAtEpochMs
            )
        )
    }

    fun resetSession() {
        _results.value = initialResults
    }
}