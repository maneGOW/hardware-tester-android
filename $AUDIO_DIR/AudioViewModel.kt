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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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

    fun toggleTone(forEarpiece: Boolean) {
        if (_uiState.value.isTonePlaying) {
            stopTonePlayback()
            return
        }
        stopPlaybackAndRecording()
        val usage = if (forEarpiece) {
            AudioAttributes.USAGE_VOICE_COMMUNICATION
        } else {
            AudioAttributes.USAGE_MEDIA
        }

        _uiState.update {
            it.copy(
                isTonePlaying = true,
                statusMessage = null
            )
        }

        toneJob = viewModelScope.launch {
            val sampleRate = 44_100
            val minBuffer = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(sampleRate / 2)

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
                .setBufferSizeInBytes(minBuffer)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            audioTrack = track
            track.play()

            val samples = ShortArray(sampleRate / 10)
            var phase = 0.0
            val step = (2.0 * PI * config.toneFrequencyHz) / sampleRate

            try {
                while (_uiState.value.isTonePlaying) {
                    for (i in samples.indices) {
                        samples[i] = (sin(phase) * Short.MAX_VALUE * 0.35).toInt().toShort()
                        phase += step
                        if (phase >= 2.0 * PI) phase -= 2.0 * PI
                    }
                    track.write(samples, 0, samples.size)
                }
            } finally {
                releaseAudioTrack()
                _uiState.update { it.copy(isTonePlaying = false) }
            }
        }
    }

    fun confirmOutputPassed(forEarpiece: Boolean) {
        stopTonePlayback()
        _uiState.update {
            if (forEarpiece) {
                it.copy(earpieceVerified = true)
            } else {
                it.copy(speakerVerified = true)
            }
        }
        closeRunner()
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
                    statusMessage = null
                )
            }

            recorderJob = viewModelScope.launch {
                val sliceMs = 150L
                val totalSlices = (config.recordDurationMs / sliceMs).toInt().coerceAtLeast(1)
                repeat(totalSlices) {
                    delay(sliceMs)
                    val amp = runCatching { mediaRecorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    if (amp > maxAmplitude) maxAmplitude = amp
                }
                stopRecorderInternal()
                val db = if (maxAmplitude > 0) {
                    (20.0 * log10(maxAmplitude.toDouble() / Short.MAX_VALUE.toDouble())).toInt()
                } else {
                    null
                }
                _uiState.update {
                    it.copy(
                        micPhase = MicCapturePhase.READY_TO_PLAY,
                        micPeakDb = db
                    )
                }
            }
        } catch (_: Exception) {
            releaseRecorder()
            _uiState.update {
                it.copy(
                    micPhase = MicCapturePhase.IDLE,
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
                    _uiState.update { it.copy(micPhase = MicCapturePhase.READY_TO_PLAY) }
                }
                prepare()
                start()
            }
            mediaPlayer = player
            _uiState.update { it.copy(micPhase = MicCapturePhase.PLAYING) }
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

    fun confirmMicrophonePassed() {
        stopPlaybackAndRecording()
        _uiState.update { it.copy(micVerified = true) }
        closeRunner()
    }

    fun markSubTestFailed(type: AudioSubTestType) {
        stopPlaybackAndRecording()
        _uiState.update { state ->
            state.copy(
                manualOverrides = state.manualOverrides + (type to AudioSubTestStatus.FAILED),
                activeRunner = ActiveAudioRunner.NONE,
                isTonePlaying = false
            )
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
                speakerVerified = false,
                earpieceVerified = false,
                micPhase = MicCapturePhase.IDLE,
                micVerified = false,
                micPeakDb = null,
                statusMessage = null,
                manualOverrides = emptyMap()
            )
        }
    }

    fun markModuleResult(status: TestStatus) {
        val current

AUDIO_DIR="app/src/main/java/com/manegow/hardwaretester/feature/audio"
mkdir -p "$AUDIO_DIR"

cat << 'EOF' > "$AUDIO_DIR/AudioModels.kt"
package com.manegow.hardwaretester.feature.audio

enum class AudioSubTestType(
    val title: String,
    val instruction: String
) {
    SPEAKER(
        title = "Altavoz principal",
        instruction = "Reproduce el tono de prueba y revisa que el sonido sea limpio, sin distorsión ni cortes."
    ),
    EARPIECE(
        title = "Auricular superior",
        instruction = "Acerca el oído a la bocina superior y verifica la claridad del audio de llamada."
    ),
    MICROPHONE(
        title = "Micrófono y captura",
        instruction = "Graba un breve sonido o voz y escúchalo para comprobar que el micrófono capta bien."
    )
}

enum class AudioSubTestStatus {
    PENDING,
    PASSED,
    FAILED
}

data class AudioConfig(
    val toneFrequencyHz: Double = 440.0,
    val recordDurationMs: Long = 3_000L
)

data class AudioSubTestItem(
    val type: AudioSubTestType,
    val status: AudioSubTestStatus = AudioSubTestStatus.PENDING,
    val detailText: String = ""
)
