package com.manegow.hardwaretester

import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.feature.connectivity.ConnectivitySubTestStatus
import com.manegow.hardwaretester.feature.connectivity.ConnectivityUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConnectivityUiStateTest {

    @Test
    fun `resolvedItems contabiliza aprobados y fallas en las cuatro subpruebas`() {
        val state = ConnectivityUiState(
            wifiStatus = ConnectivitySubTestStatus.PASSED,
            bluetoothStatus = ConnectivitySubTestStatus.PASSED,
            cellularStatus = ConnectivitySubTestStatus.FAILED,
            gpsStatus = ConnectivitySubTestStatus.PASSED
        )

        assertEquals(4, state.resolvedItems.size)
        assertEquals(3, state.passedCount)
        assertEquals(1, state.failedCount)
        assertEquals(
            listOf(
                ConnectivitySubTestStatus.PASSED,
                ConnectivitySubTestStatus.PASSED,
                ConnectivitySubTestStatus.FAILED,
                ConnectivitySubTestStatus.PASSED
            ),
            state.resolvedItems.map { it.status }
        )
    }

    @Test
    fun `sessionRepository registra y reinicia resultado de CONNECTIVITY`() = runTest {
        val repo = DiagnosticSessionRepository()

        repo.updateStatus(
            module = HardwareModule.CONNECTIVITY,
            status = TestStatus.PASSED,
            summary = "Conectividad aprobada (4/4 subpruebas)",
            details = mapOf(
                "wifi" to "PASSED",
                "bluetooth" to "PASSED",
                "datos_moviles" to "PASSED",
                "gps" to "PASSED"
            )
        )

        val saved = repo.results.first()[HardwareModule.CONNECTIVITY]
        assertEquals(TestStatus.PASSED, saved?.status)
        assertEquals("PASSED", saved?.details?.get("wifi"))

        repo.resetSession()
        val resetResult = repo.results.first()[HardwareModule.CONNECTIVITY]
        assertEquals(TestStatus.UNTESTED, resetResult?.status)
        assertNull(resetResult?.details?.get("wifi"))
    }
}
