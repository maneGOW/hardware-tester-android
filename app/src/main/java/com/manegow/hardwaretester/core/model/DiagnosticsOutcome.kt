package com.manegow.hardwaretester.core.model

enum class DiagnosticFailureCode {
    NONE,
    CANCELLED,
    TIMEOUT,
    PERMISSION_DENIED,
    HARDWARE_BUSY,
    HARDWARE_UNSUPPORTED,
    IO_ERROR,
    UNKNOWN
}

data class DiagnosticOutcome<T>(
    val value: T? = null,
    val code: DiagnosticFailureCode = DiagnosticFailureCode.NONE,
    val detail: String? = null
) {
    val isSuccess: Boolean get() = code == DiagnosticFailureCode.NONE
}
