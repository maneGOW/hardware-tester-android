package com.manegow.hardwaretester.feature.audio

import android.annotation.SuppressLint
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.DiagnosticFailureCode
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.di.StringProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.log10
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

@HiltViewModel
class AudioViewModel @Inject constructor(
    private val hardwareController: AudioHardwareController,
    private val sessionRepository: DiagnosticSessionRepository,
    private val stringProvider: StringProvider,
    private val config: AudioConfig = AudioConfig()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AudioUiState(config = config))
    val uiState: StateFlow<AudioUiState> = _uiState.asStateFlow()

    private var toneJob: Job? = null
    private var recorderJob: Job? = null
    private var lastFailureCode: DiagnosticFailureCode = DiagnosticFailureCode.NONE
    private var lastFailureDetail: String? = null

    init {
        viewModelScope.launch {
            sessionRepository.results.collect { resultsMap ->
                val existing = resultsMap[HardwareModule.AUDIO]?.status ?: TestStatus.UNTESTED
                _uiState.update { it.copy(lastRecordedStatus = existing) }
            }
        }
    }

    fun openSubTest(type: AudioSubTestType) {
        stopActiveJobsAndHardware(discardIncompleteRecording = false)
        val runner = when (type) {
            AudioSubTestType.SPEAKER -> ActiveAudioRunner.SPEAKER
            AudioSubTestType.EARPIECE -> ActiveAudioRunner.EARPIECE
            AudioSubTestType.MICROPHONE -> ActiveAudioRunner.MICROPHONE
        }
        _uiState.update {
            it.copy(
                activeRunner = runner,
                isTonePlaying = false,
                outputDiagnosticNote = null,
                statusMessage = null,
                micPhase = if (type == AudioSubTestType.MICROPHONE) {
                    if (hardwareController.hasRecordedSample()) {
                        MicCapturePhase.READY_TO_PLAY
                    } else {
                        MicCapturePhase.IDLE
                    }
                } else {
                    it.micPhase
                }
            )
        }
    }

    fun closeRunner() {
        stopActiveJobsAndHardware(discardIncompleteRecording = false)
        _uiState.update {
            it.copy(
                activeRunner = ActiveAudioRunner.NONE,
                isTonePlaying = false,
                outputDiagnosticNote = null,
                statusMessage = null,
                micPhase = if (it.micPhase == MicCapturePhase.RECORDING || it.micPhase == MicCapturePhase.PLAYING) {
                    if (hardwareController.hasRecordedSample()) {
                        MicCapturePhase.READY_TO_PLAY
                    } else {
                        MicCapturePhase.IDLE
                    }
                } else {
                    it.micPhase
                }
            )
        }
    }

    fun runAutoOutputTest(forEarpiece: Boolean) {
        stopActiveJobsAndHardware(discardIncompleteRecording = false)
        _uiState.update {
            it.copy(
                isTonePlaying = true,
                outputDiagnosticNote = stringProvider.getString(R.string.audio_verifying_output),
                statusMessage = null
            )
        }

        toneJob = viewModelScope.launch {
            try {
                val outcome = hardwareController.playTone(
                    forEarpiece = forEarpiece,
                    frequencyHz = config.toneFrequencyHz,
                    durationMs = config.autoToneDurationMs,
                    shouldContinue = { _uiState.value.isTonePlaying }
                )
                val status = if (outcome.succeeded) {
                    lastFailureCode = DiagnosticFailureCode.NONE
                    lastFailureDetail = null
                    AudioSubTestStatus.PASSED
                } else {
                    lastFailureCode = outcome.failureCode
                    lastFailureDetail = outcome.note
                    AudioSubTestStatus.FAILED
                }
                val noteWithCode = if (outcome.succeeded || outcome.failureCode == DiagnosticFailureCode.NONE) {
                    outcome.note
                } else {
                    "[${outcome.failureCode.name}] ${outcome.note}"
                }

                _uiState.update { state ->
                    if (forEarpiece) {
                        state.copy(
                            isTonePlaying = false,
                            earpieceResult = status,
                            outputDiagnosticNote = noteWithCode
                        )
                    } else {
                        state.copy(
                            isTonePlaying = false,
                            speakerResult = status,
                            outputDiagnosticNote = noteWithCode
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun overrideOutputStatus(forEarpiece: Boolean, status: AudioSubTestStatus) {
        stopActiveJobsAndHardware(discardIncompleteRecording = false)
        _uiState.update { state ->
            if (forEarpiece) {
                state.copy(
                    isTonePlaying = false,
                    earpieceResult = status,
                    activeRunner = ActiveAudioRunner.NONE,
                    outputDiagnosticNote = null,
                    statusMessage = null
                )
            } else {
                state.copy(
                    isTonePlaying = false,
                    speakerResult = status,
                    activeRunner = ActiveAudioRunner.NONE,
                    outputDiagnosticNote = null,
                    statusMessage = null
                )
            }
        }
    }

    fun startMicrophoneRecording() {
        stopActiveJobsAndHardware(discardIncompleteRecording = true)
        val startResult = hardwareController.startRecording()
        if (!startResult.isSuccess) {
            lastFailureCode = startResult.code
            lastFailureDetail = startResult.detail
            val baseMsg = stringProvider.getString(R.string.audio_mic_start_failed)
            val msg = startResult.detail?.let { "$baseMsg (${startResult.code.name}: $it)" }
                ?: "$baseMsg (${startResult.code.name})"
            _uiState.update {
                it.copy(
                    micPhase = MicCapturePhase.IDLE,
                    micResult = AudioSubTestStatus.FAILED,
                    possibleStaticDetected = false,
                    hasListenedToSample = false,
                    statusMessage = msg
                )
            }
            return
        }

        lastFailureCode = DiagnosticFailureCode.NONE
        lastFailureDetail = null

        _uiState.update {
            it.copy(
                micPhase = MicCapturePhase.RECORDING,
                micPeakDb = null,
                possibleStaticDetected = false,
                hasListenedToSample = false,
                statusMessage = null
            )
        }

        recorderJob = viewModelScope.launch {
            var maxAmplitude = 0
            val samples = mutableListOf<Int>()
            val sliceMs = 150L
            val totalSlices = (config.recordDurationMs / sliceMs).toInt().coerceAtLeast(1)
            val budgetMs = (config.recordDurationMs + 2_500L).coerceAtLeast(3_000L)

            try {
                val completedInBudget = withTimeoutOrNull(budgetMs.milliseconds) {
                    repeat(totalSlices) {
                        delay(sliceMs.milliseconds)
                        val amp = hardwareController.sampleRecordingAmplitude()
                        samples.add(amp)
                        if (amp > maxAmplitude) maxAmplitude = amp
                    }
                    true
                }

                hardwareController.stopRecording(discardSample = false)

                if (completedInBudget == null) {
                    lastFailureCode = DiagnosticFailureCode.TIMEOUT
                    lastFailureDetail = "Mic sampling budget exceeded"
                    _uiState.update {
                        it.copy(
                            micPhase = MicCapturePhase.IDLE,
                            micResult = AudioSubTestStatus.FAILED,
                            statusMessage = "[${DiagnosticFailureCode.TIMEOUT.name}] ${stringProvider.getString(R.string.audio_mic_start_failed)}"
                        )
                    }
                    return@launch
                }

                val db = if (maxAmplitude > 0) {
                    (20.0 * log10(maxAmplitude.toDouble() / Short.MAX_VALUE.toDouble())).toInt()
                } else {
                    -96
                }

                val minSample = samples.minOrNull() ?: 0
                val dynamicRange = maxAmplitude - minSample
                val staticSuspected = maxAmplitude > 4_000 && dynamicRange < (maxAmplitude * 0.25)

                val autoMicStatus = when {
                    staticSuspected -> AudioSubTestStatus.FAILED
                    db >= config.minMicPeakDb -> AudioSubTestStatus.PASSED
                    else -> AudioSubTestStatus.FAILED
                }

                _uiState.update {
                    it.copy(
                        micPhase = MicCapturePhase.READY_TO_PLAY,
                        micPeakDb = db,
                        possibleStaticDetected = staticSuspected,
                        hasListenedToSample = false,
                        micResult = autoMicStatus
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                withContext(NonCancellable) {
                    hardwareController.stopRecording(discardSample = false)
                }
            }
        }
    }

    fun playRecordedSample() {
        if (!hardwareController.hasRecordedSample()) return
        stopActiveJobsAndHardware(discardIncompleteRecording = false)

        val playResult = hardwareController.playSample(
            onCompletion = {
                _uiState.update {
                    it.copy(
                        micPhase = MicCapturePhase.READY_TO_PLAY,
                        hasListenedToSample = true
                    )
                }
            }
        )

        if (playResult.isSuccess) {
            _uiState.update {
                it.copy(
                    micPhase = MicCapturePhase.PLAYING,
                    hasListenedToSample = true,
                    statusMessage = null
                )
            }
        } else {
            lastFailureCode = playResult.code
            lastFailureDetail = playResult.detail
            val baseMsg = stringProvider.getString(R.string.audio_play_sample_failed)
            val msg = playResult.detail?.let { "$baseMsg (${playResult.code.name}: $it)" }
                ?: "$baseMsg (${playResult.code.name})"
            _uiState.update {
                it.copy(
                    micPhase = MicCapturePhase.READY_TO_PLAY,
                    statusMessage = msg
                )
            }
        }
    }

    fun overrideMicrophoneStatus(status: AudioSubTestStatus) {
        stopActiveJobsAndHardware(discardIncompleteRecording = false)
        _uiState.update {
            it.copy(
                micResult = status,
                activeRunner = ActiveAudioRunner.NONE,
                statusMessage = null,
                micPhase = if (hardwareController.hasRecordedSample()) {
                    MicCapturePhase.READY_TO_PLAY
                } else {
                    MicCapturePhase.IDLE
                }
            )
        }
    }

    fun resetAllTests() {
        stopActiveJobsAndHardware(discardIncompleteRecording = true)
        hardwareController.clearRecordedSample()
        lastFailureCode = DiagnosticFailureCode.NONE
        lastFailureDetail = null
        _uiState.update {
            it.copy(
                activeRunner = ActiveAudioRunner.NONE,
                isTonePlaying = false,
                speakerResult = AudioSubTestStatus.PENDING,
                earpieceResult = AudioSubTestStatus.PENDING,
                outputDiagnosticNote = null,
                micPhase = MicCapturePhase.IDLE,
                micResult = AudioSubTestStatus.PENDING,
                micPeakDb = null,
                possibleStaticDetected = false,
                hasListenedToSample = false,
                statusMessage = null
            )
        }
    }

    fun markModuleResult(status: TestStatus) {
        val current = _uiState.value
        val total = AudioSubTestType.entries.size
        val summary = when (status) {
            TestStatus.PASSED -> stringProvider.getString(
                R.string.audio_summary_passed,
                current.passedCount,
                total
            )
            TestStatus.FAILED -> stringProvider.getString(R.string.audio_summary_failed)
            TestStatus.UNTESTED -> stringProvider.getString(R.string.common_pending_module_summary)
        }
        val details = buildMap {
            put("altavoz", current.speakerResult.name)
            put("auricular", current.earpieceResult.name)
            put("microfono", current.micResult.name)
            if (lastFailureCode != DiagnosticFailureCode.NONE) {
                put("failure_code", lastFailureCode.name)
                lastFailureDetail?.takeIf { it.isNotBlank() }?.let { put("failure_detail", it) }
            }
        }

        viewModelScope.launch {
            sessionRepository.updateStatus(
                module = HardwareModule.AUDIO,
                status = status,
                summary = summary,
                details = details
            )
            _uiState.update { it.copy(lastRecordedStatus = status) }
        }
    }

    private fun stopActiveJobsAndHardware(discardIncompleteRecording: Boolean) {
        _uiState.update { it.copy(isTonePlaying = false) }
        toneJob?.cancel()
        toneJob = null
        recorderJob?.cancel()
        recorderJob = null
        if (discardIncompleteRecording) {
            hardwareController.stopRecording(discardSample = true)
        }
        hardwareController.stopAll()
    }

    @SuppressLint("EmptySuperCall")
    override fun onCleared() {
        stopActiveJobsAndHardware(discardIncompleteRecording = false)
        super.onCleared()
    }
}
