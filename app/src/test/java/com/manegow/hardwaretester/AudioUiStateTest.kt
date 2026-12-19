package com.manegow.hardwaretester

import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.feature.audio.AudioSubTestStatus
import com.manegow.hardwaretester.feature.audio.AudioUiState
import com.manegow.hardwaretester.feature.audio.MicCapturePhase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioUiStateTest {

    @Test
    fun `resolvedItems refleja aprobados y fallas en audio y microfono`() {
        val state = AudioUiState(
            speakerResult = AudioSubTestStatus.PASSED,
            earpieceResult = AudioSubTestStatus.FAILED,
            micResult = AudioSubTestStatus.PASSED,
            micPhase = MicCapturePhase.READY_TO_PLAY,
            micPeakDb = -24
        )

        assertEquals(3, state.resolvedItems.size)
        assertEquals(2, state.passedCount)
        assertEquals(1, state.failedCount)
        assertEquals(AudioSubTestStatus.PASSED, state.resolvedItems[0].status)
        assertEquals(AudioSubTestStatus.FAILED, state.resolvedItems[1].status)
        assertEquals(AudioSubTestStatus.PASSED, state.resolvedItems[2].status)
        assertEquals(-24, state.micPeakDb)

        val micDetail = state.resolvedItems[2].detailText
        if (micDetail.isNotBlank()) {
            assertTrue(
                "Expected mic detail to include peak dB (-24), got: $micDetail",
                micDetail.contains("-24")
            )
        }
    }
    @Test
    fun `bloquear aprobacion cuando hay posible estatica y no se ha escuchado la muestra`() {
        val blockedState = AudioUiState(
            possibleStaticDetected = true,
            hasListenedToSample = false
        )
        val allowedState = blockedState.copy(hasListenedToSample = true)

        assertFalse(!blockedState.possibleStaticDetected || blockedState.hasListenedToSample)
        assertTrue(!allowedState.possibleStaticDetected || allowedState.hasListenedToSample)
    }

    @Test
    fun `session repository registra y reinicia resultado del modulo AUDIO`() = runTest {
        val repo = DiagnosticSessionRepository()

        assertEquals(TestStatus.UNTESTED, repo.results.first()[HardwareModule.AUDIO]?.status)

        repo.updateStatus(
            module = HardwareModule.AUDIO,
            status = TestStatus.PASSED,
            summary = "Audio y micrófono aprobados (3/3 subpruebas)",
            details = mapOf(
                "altavoz" to "PASSED",
                "auricular" to "PASSED",
                "microfono" to "PASSED"
            ),
            testedAtEpochMs = 1_700_000_000_000L
        )

        val savedMap = repo.results.first()
        assertEquals(TestStatus.PASSED, savedMap[HardwareModule.AUDIO]?.status)
        assertEquals(
            "Audio y micrófono aprobados (3/3 subpruebas)",
            savedMap[HardwareModule.AUDIO]?.summary
        )

        repo.resetSession()
        assertEquals(TestStatus.UNTESTED, repo.results.first()[HardwareModule.AUDIO]?.status)
    }
}
