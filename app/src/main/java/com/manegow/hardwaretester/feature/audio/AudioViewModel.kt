package com.manegow.hardwaretester.feature.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class AudioViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessionRepository: DiagnosticSessionRepository
) : ViewModel() {

    private val config = AudioConfig()
    private val _uiState = MutableStateFlow(AudioUiState(config = config))
    val uiState: StateFlow<AudioUiState> = _uiState.asStateFlow()

    private var toneJob: Job? = null
    private var audioTrack: AudioTrack? = null
    private var recorderJob: Job? = null
    private var mediaRecorder: MediaRecorder? = null
    private var mediaPlayer: MediaPlayer? = null
    private val recordingFile: File by lazy {
        File(context.cacheDir, "mic_diagnostic_sample.m4a")
    }

    init {
        viewModelScope.launch {
            sessionRepository.results.collect { resultsMap ->
                val existing = resultsMap[HardwareModule.AUDIO]?.status ?: TestStatus.UNTESTED
                _uiState.update { it.copy(lastRecordedStatus = existing) }
            }
        }
    }

    fun openSubTest(type: AudioSubTestType) {
        stopPlaybackAndRecording()
        val runner = when (type) {
            AudioSubTestType.SPEAKER -> ActiveAudioRunner.SPEAKER
            AudioSubTestType.EARPIECE -> ActiveAudioRunner.EARPIECE
            AudioSubTestType.MICROPHONE -> ActiveAudioRunner.MICROPHONE
        }
        _uiState.update {
            it.copy(
                activeRunner = runner,
                outputDiagnosticNote = null,
                statusMessage = null,
                micPhase = if (type == AudioSubTestType.MICROPHONE) {
                    if (recordingFile.exists() && recordingFile.length() > 0L) {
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
        stopPlaybackAndRecording()
        _uiState.update {
            it.copy(
                activeRunner = ActiveAudioRunner.NONE,
                isTonePlaying = false
            )
        }
    }

    fun runAutoOutputTest(forEarpiece: Boolean) {
        stopPlaybackAndRecording()
        val usage = if (forEarpiece) {
            AudioAttributes.USAGE_VOICE_COMMUNICATION
        } else {
            AudioAttributes.USAGE_MEDIA
        }

        _uiState.update {
            it.copy(
                isTonePlaying = true,
                outputDiagnosticNote = "Verificando ruta y envío de señal..."
            )
        }

        toneJob = viewModelScope.launch {
            val sampleRate = 44_100
            val minBuffer = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            if (minBuffer <= 0) {
                setAutoOutputResult(
                    forEarpiece = forEarpiece,
                    status = AudioSubTestStatus.FAILED,
                    note = "Buffer de audio no disponible"
                )
                return@launch
            }

            var writeFailed = false
            var wroteAnyFrames = false

            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(usage)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuffer.coerceAtLeast(sampleRate / 2))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                if (track.state != AudioTrack.STATE_INITIALIZED) {
                    track.release()
                    setAutoOutputResult(
                        forEarpiece = forEarpiece,
                        status = AudioSubTestStatus.FAILED,
                        note = "No se inicializó AudioTrack"
                    )
                    return@launch
                }

                audioTrack = track
                track.play()

                val samples = ShortArray(sampleRate / 20)
                var phase = 0.0
                val step = (2.0 * PI * config.toneFrequencyHz) / sampleRate
                val deadlineMs = System.currentTimeMillis() + config.autoToneDurationMs

                withContext(Dispatchers.Default) {
                    while (
                        isActive &&
                        _uiState.value.isTonePlaying &&
                        System.currentTimeMillis() < deadlineMs
                    ) {
                        for (i in samples.indices) {
                            samples[i] = (sin(phase) * Short.MAX_VALUE * 0.35).toInt().toShort()
                            phase += step
                            if (phase >= 2.0 * PI) phase -= 2.0 * PI
                        }

                        var offset = 0
                        while (offset < samples.size && isActive && _uiState.value.isTonePlaying) {
                            val written = track.write(
                                samples,
                                offset,
                                samples.size - offset,
                                AudioTrack.WRITE_NON_BLOCKING
                            )
                            if (written > 0) {
                                wroteAnyFrames = true
                                offset += written
                            } else if (written == 0) {
                                delay(10L)
                            } else {
                                writeFailed = true
                                break
                            }
                        }
                        if (writeFailed) break
                    }
                }

                val hasRoutedDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    track.routedDevice != null
                } else {
                    true
                }

                val autoStatus = if (!writeFailed && wroteAnyFrames && hasRoutedDevice) {
                    AudioSubTestStatus.PASSED
                } else {
                    AudioSubTestStatus.FAILED
                }

                val note = if (autoStatus == AudioSubTestStatus.PASSED) {
                    "Completado automáticamente: señal enviada y ruta activa."
                } else {
                    "Fallo automático: sin ruta activa o error de escritura."
                }

                setAutoOutputResult(
                    forEarpiece = forEarpiece,
                    status = autoStatus,
                    note = note
                )
            } catch (_: Exception) {
                setAutoOutputResult(
                    forEarpiece = forEarpiece,
                    status = AudioSubTestStatus.FAILED,
                    note = "Excepción al reproducir tono de prueba."
                )
            } finally {
                releaseAudioTrack()
                _uiState.update { it.copy(isTonePlaying = false) }
            }
        }
    }

    private fun setAutoOutputResult(
        forEarpiece: Boolean,
        status: AudioSubTestStatus,
        note: String
    ) {
        _uiState.update { state ->
            if (forEarpiece) {
                state.copy(
                    isTonePlaying = false,
                    earpieceResult = status,
                    outputDiagnosticNote = note
                )
            } else {
                state.copy(
                    isTonePlaying = false,
                    speakerResult = status,
                    outputDiagnosticNote = note
                )
            }
        }
    }

    fun overrideOutputStatus(forEarpiece: Boolean, status: AudioSubTestStatus) {
        stopTonePlayback()
        _uiState.update { state ->
            if (forEarpiece) {
                state.copy(earpieceResult = status, activeRunner = ActiveAudioRunner.NONE)
            } else {
                state.copy(speakerResult = status, activeRunner = ActiveAudioRunner.NONE)
            }
        }
    }

    fun startMicrophoneRecording() {
        stopPlaybackAndRecording()
        var maxAmplitude = 0

        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        try {
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44_100)
                setAudioEncodingBitRate(128_000)
                setOutputFile(recordingFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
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
                val samples = mutableListOf<Int>()
                val sliceMs = 150L
                val totalSlices = (config.recordDurationMs / sliceMs).toInt().coerceAtLeast(1)
                repeat(totalSlices) {
                    delay(sliceMs)
                    val amp = runCatching { mediaRecorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    samples.add(amp)
                    if (amp > maxAmplitude) maxAmplitude = amp
                }
                stopRecorderInternal()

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
            }
        } catch (_: Exception) {
            releaseRecorder()
            _uiState.update {
                it.copy(
                    micPhase = MicCapturePhase.IDLE,
                    micResult = AudioSubTestStatus.FAILED,
                    possibleStaticDetected = false,
                    hasListenedToSample = false,
                    statusMessage = "No se pudo iniciar la grabación. Revisa el permiso de micrófono."
                )
            }
        }
    }

    fun playRecordedSample() {
        if (!recordingFile.exists() || recordingFile.length() == 0L) return
        stopPlaybackAndRecording()
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(recordingFile.absolutePath)
                setOnCompletionListener {
                    releasePlayer()
                    _uiState.update {
                        it.copy(
                            micPhase = MicCapturePhase.READY_TO_PLAY,
                            hasListenedToSample = true
                        )
                    }
                }
                prepare()
                start()
            }
            mediaPlayer = player
            _uiState.update {
                it.copy(
                    micPhase = MicCapturePhase.PLAYING,
                    hasListenedToSample = true
                )
            }
        } catch (_: Exception) {
            releasePlayer()
            _uiState.update {
                it.copy(
                    micPhase = MicCapturePhase.READY_TO_PLAY,
                    statusMessage = "No se pudo reproducir la captura."
                )
            }
        }
    }

    fun overrideMicrophoneStatus(status: AudioSubTestStatus) {
        stopPlaybackAndRecording()
        _uiState.update {
            it.copy(micResult = status, activeRunner = ActiveAudioRunner.NONE)
        }
    }

    fun resetAllTests() {
        stopPlaybackAndRecording()
        if (recordingFile.exists()) {
            recordingFile.delete()
        }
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
            TestStatus.PASSED -> "Audio y micrófono aprobados (${current.passedCount}/$total subpruebas)"
            TestStatus.FAILED -> "Falla detectada en audio o micrófono"
            TestStatus.UNTESTED -> "Prueba de audio y micrófono pendiente"
        }
        val details = mapOf(
            "altavoz" to current.speakerResult.name,
            "auricular" to current.earpieceResult.name,
            "microfono" to current.micResult.name
        )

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

    private fun stopTonePlayback() {
        _uiState.update { it.copy(isTonePlaying = false) }
        toneJob?.cancel()
        toneJob = null
        releaseAudioTrack()
    }

    private fun stopRecorderInternal() {
        recorderJob?.cancel()
        recorderJob = null
        releaseRecorder()
    }

    private fun stopPlaybackAndRecording() {
        stopTonePlayback()
        stopRecorderInternal()
        releasePlayer()
    }

    private fun releaseAudioTrack() {
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
    }

    private fun releaseRecorder() {
        runCatching {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        }
        mediaRecorder = null
    }

    private fun releasePlayer() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    override fun onCleared() {
        stopPlaybackAndRecording()
        super.onCleared()
    }
}
