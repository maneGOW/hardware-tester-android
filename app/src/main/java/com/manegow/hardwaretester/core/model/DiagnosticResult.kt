package com.manegow.hardwaretester.core.model

data class DiagnosticResult(
    val module: HardwareModule,
    val status: TestStatus = TestStatus.UNTESTED,
    val summary: String = "Sin probar",
    val details: Map<String, String> = emptyMap(),
    val testedAtEpochMs: Long? = null
)