package com.manegow.hardwaretester

import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.DiagnosticFailureCode
import com.manegow.hardwaretester.core.model.DiagnosticOutcome
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.feature.audio.ActiveAudioRunner
import com.manegow.hardwaretester.feature.audio.AudioConfig
import com.manegow.hardwaretester.feature.audio.AudioHardwareController
import com.manegow.hardwaretester.feature.audio.AudioSubTestStatus
import com.manegow.hardwaretester.feature.audio.AudioSubTestType
import com.manegow.hardwaretester.feature.audio.AudioViewModel
import com.manegow.hardwaretester.feature.audio.MicCapturePhase
import com.manegow.hardwaretester.feature.audio.ToneGenerationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRuleAudio(
    val dispatcher: TestDispatcher = StandardTestDispatcher()
) : TestWatcher() {

    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

private class FakeAudioHardwareController : AudioHardwareController {
    var hasSample: Boolean = false
    var clearSampleCalls: Int = 0
    var stopAllCalls: Int = 0
    var discardRecordingCalls: Int = 0

    var nextToneResult: ToneGenerationResult = ToneGenerationResult(
        succeeded = true,
        note = "Completado automáticamente: señal enviada y ruta activa."
    )
    var startRecordingOutcome: DiagnosticOutcome<Unit> = DiagnosticOutcome(value = Unit)
    var amplitudeQueue: ArrayDeque<Int> = ArrayDeque()
    var defaultAmplitude: Int = 0
    var playSampleResult: DiagnosticOutcome<Unit> = DiagnosticOutcome(value = Unit)

    private var onPlaybackComplete: (() -> Unit)? = null

    override fun hasRecordedSample(): Boolean = hasSample

    override fun clearRecordedSample() {
        clearSampleCalls++
        hasSample = false
        onPlaybackComplete = null
    }

    override suspend fun playTone(
        forEarpiece: Boolean,
        frequencyHz: Double,
        durationMs: Long,
        shouldContinue: () -> Boolean
    ): ToneGenerationResult {
        var elapsed = 0L
        val step = 50L
        while (elapsed < durationMs && shouldContinue()) {
            val waitMs = minOf(step, durationMs - elapsed)
            delay(waitMs.milliseconds)
            elapsed += waitMs
        }
        return nextToneResult
    }

    override fun startRecording(): DiagnosticOutcome<Unit> {
        if (!startRecordingOutcome.isSuccess) {
            hasSample = false
            return startRecordingOutcome
        }
        hasSample = true
        return DiagnosticOutcome(value = Unit)
    }

    override suspend fun sampleRecordingAmplitude(): Int {
        return if (amplitudeQueue.isNotEmpty()) amplitudeQueue.removeFirst() else defaultAmplitude
    }

    override fun stopRecording(discardSample: Boolean) {
        if (discardSample) {
            discardRecordingCalls++
            hasSample = false
        }
    }

    override fun playSample(onCompletion: () -> Unit): DiagnosticOutcome<Unit> {
        if (!hasSample) {
            return DiagnosticOutcome(
                code = DiagnosticFailureCode.IO_ERROR,
                detail = "No hay muestra grabada"
            )
        }
        if (!playSampleResult.isSuccess) {
            return playSampleResult
        }
        onPlaybackComplete = onCompletion
        return DiagnosticOutcome(value = Unit)
    }

    fun completeSamplePlayback() {
        val callback = onPlaybackComplete
        onPlaybackComplete = null
        callback?.invoke()
    }

    override fun stopAll() {
        stopAllCalls++
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AudioViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRuleAudio()

    private val testConfig = AudioConfig(
        toneFrequencyHz = 440.0,
        autoToneDurationMs = 1_000L,
        recordDurationMs = 600L, // 4 slices de 150 ms
        minMicPeakDb = -30
    )

    private fun createViewModel(
        fakeAudio: FakeAudioHardwareController,
        repository: DiagnosticSessionRepository
    ): AudioViewModel = AudioViewModel(
        hardwareController = fakeAudio,
        sessionRepository = repository,
        config = testConfig,
        stringProvider = FakeStringProvider()
    )

    @Test
    fun `runAutoOutputTest updates speaker status to PASSED after duration`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeAudio = FakeAudioHardwareController()
            val repository = DiagnosticSessionRepository()
            val viewModel = createViewModel(fakeAudio, repository)

            viewModel.openSubTest(AudioSubTestType.SPEAKER)
            assertEquals(ActiveAudioRunner.SPEAKER, viewModel.uiState.value.activeRunner)

            viewModel.runAutoOutputTest(forEarpiece = false)
            runCurrent()
            assertTrue(viewModel.uiState.value.isTonePlaying)

            advanceTimeBy((testConfig.autoToneDurationMs + 1L).milliseconds)
            runCurrent()

            assertFalse(viewModel.uiState.value.isTonePlaying)
            assertEquals(AudioSubTestStatus.PASSED, viewModel.uiState.value.speakerResult)
            assertEquals(1, viewModel.uiState.value.passedCount)
        }

    @Test
    fun `startMicrophoneRecording detects static when dynamic range is flat`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeAudio = FakeAudioHardwareController().apply {
                amplitudeQueue = ArrayDeque(listOf(10_000, 9_800, 10_100, 9_900))
            }
            val repository = DiagnosticSessionRepository()
            val viewModel = createViewModel(fakeAudio, repository)

            viewModel.openSubTest(AudioSubTestType.MICROPHONE)
            viewModel.startMicrophoneRecording()
            runCurrent()
            assertEquals(MicCapturePhase.RECORDING, viewModel.uiState.value.micPhase)

            advanceTimeBy((testConfig.recordDurationMs + 100L).milliseconds)
            runCurrent()

            val state = viewModel.uiState.value
            assertEquals(MicCapturePhase.READY_TO_PLAY, state.micPhase)
            assertTrue(state.possibleStaticDetected)
            assertFalse(state.hasListenedToSample)
            assertEquals(AudioSubTestStatus.FAILED, state.micResult)
        }

    @Test
    fun `startMicrophoneRecording passes when signal has dynamic variation above threshold`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeAudio = FakeAudioHardwareController().apply {
                amplitudeQueue = ArrayDeque(listOf(200, 12_000, 600, 8_500))
            }
            val repository = DiagnosticSessionRepository()
            val viewModel = createViewModel(fakeAudio, repository)

            viewModel.openSubTest(AudioSubTestType.MICROPHONE)
            viewModel.startMicrophoneRecording()

            advanceTimeBy((testConfig.recordDurationMs + 100L).milliseconds)
            runCurrent()

            val state = viewModel.uiState.value
            assertEquals(MicCapturePhase.READY_TO_PLAY, state.micPhase)
            assertFalse(state.possibleStaticDetected)
            assertEquals(AudioSubTestStatus.PASSED, state.micResult)
        }

    @Test
    fun `startMicrophoneRecording marks FAILED when controller returns error`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeAudio = FakeAudioHardwareController().apply {
                startRecordingOutcome = DiagnosticOutcome(
                    code = DiagnosticFailureCode.PERMISSION_DENIED,
                    detail = "Permission denied"
                )
            }
            val repository = DiagnosticSessionRepository()
            val viewModel = createViewModel(fakeAudio, repository)

            viewModel.openSubTest(AudioSubTestType.MICROPHONE)
            viewModel.startMicrophoneRecording()
            runCurrent()

            val state = viewModel.uiState.value
            assertEquals(MicCapturePhase.IDLE, state.micPhase)
            assertEquals(AudioSubTestStatus.FAILED, state.micResult)
            assertTrue(state.statusMessage != null)
        }

    @Test
    fun `playRecordedSample transitions through PLAYING to READY_TO_PLAY and marks listened`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeAudio = FakeAudioHardwareController().apply {
                hasSample = true
            }
            val repository = DiagnosticSessionRepository()
            val viewModel = createViewModel(fakeAudio, repository)

            viewModel.openSubTest(AudioSubTestType.MICROPHONE)
            assertEquals(MicCapturePhase.READY_TO_PLAY, viewModel.uiState.value.micPhase)

            viewModel.playRecordedSample()
            assertEquals(MicCapturePhase.PLAYING, viewModel.uiState.value.micPhase)
            assertTrue(viewModel.uiState.value.hasListenedToSample)

            fakeAudio.completeSamplePlayback()
            assertEquals(MicCapturePhase.READY_TO_PLAY, viewModel.uiState.value.micPhase)
        }

    @Test
    fun `markModuleResult persists subtest statuses in DiagnosticSessionRepository`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeAudio = FakeAudioHardwareController()
            val repository = DiagnosticSessionRepository()
            val viewModel = createViewModel(fakeAudio, repository)

            viewModel.runAutoOutputTest(forEarpiece = false)
            advanceTimeBy((testConfig.autoToneDurationMs + 1L).milliseconds)
            runCurrent()

            viewModel.overrideOutputStatus(forEarpiece = true, AudioSubTestStatus.FAILED)
            viewModel.markModuleResult(TestStatus.FAILED)
            advanceUntilIdle()

            val saved = repository.results.value[HardwareModule.AUDIO]
            assertEquals(TestStatus.FAILED, saved?.status)
            assertTrue(saved?.summary?.isNotBlank() == true)
            assertEquals("PASSED", saved?.details?.get("altavoz"))
            assertEquals("FAILED", saved?.details?.get("auricular"))
            assertEquals("PENDING", saved?.details?.get("microfono"))
        }

    @Test
    fun `resetAllTests clears recording sample and resets statuses to PENDING`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeAudio = FakeAudioHardwareController().apply {
                hasSample = true
            }
            val repository = DiagnosticSessionRepository()
            val viewModel = createViewModel(fakeAudio, repository)

            viewModel.overrideMicrophoneStatus(AudioSubTestStatus.PASSED)
            viewModel.resetAllTests()

            val state = viewModel.uiState.value
            assertEquals(1, fakeAudio.clearSampleCalls)
            assertFalse(fakeAudio.hasSample)
            assertEquals(AudioSubTestStatus.PENDING, state.micResult)
            assertEquals(MicCapturePhase.IDLE, state.micPhase)
            assertEquals(ActiveAudioRunner.NONE, state.activeRunner)
        }
}
