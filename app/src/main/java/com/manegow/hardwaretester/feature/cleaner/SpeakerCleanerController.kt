package com.manegow.hardwaretester.feature.cleaner

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.annotation.StringRes
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.di.StringProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

class SpeakerCleanerController(
    private val sampleRate: Int = 44_100,
    private val stringProvider: StringProvider? = null
) {
    private var scope: CoroutineScope? = null
    private var playbackJob: Job? = null

    @Volatile
    private var stopRequested = false

    fun start(
        mode: SpeakerCleanMode,
        durationSeconds: Int,
        onError: (String) -> Unit = {}
    ) {
        stop()
        if (durationSeconds <= 0) return

        stopRequested = false
        val activeScope = scope ?: CoroutineScope(SupervisorJob() + Dispatchers.Default).also {
            scope = it
        }

        playbackJob = activeScope.launch {
            val channelConfig = AudioFormat.CHANNEL_OUT_MONO
            val audioFormat = AudioFormat.ENCODING_PCM_16BIT
            val minBufferSize = AudioTrack.getMinBufferSize(sampleRate, channelConfig, audioFormat)
            if (minBufferSize <= 0) {
                onError(
                    resolveError(
                        R.string.common_audio_buffer_unavailable,
                        "Buffer de audio no disponible"
                    )
                )
                return@launch
            }

            val bufferSamples = (sampleRate / 20).coerceAtLeast(minBufferSize / 2)
            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(audioFormat)
                        .setSampleRate(sampleRate)
                        .setChannelMask(channelConfig)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBufferSize, bufferSamples * 2))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            if (audioTrack.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { audioTrack.release() }
                onError(
                    resolveError(
                        R.string.cleaner_audiotrack_init_failed,
                        "No se pudo inicializar AudioTrack"
                    )
                )
                return@launch
            }

            val pcmBuffer = ShortArray(bufferSamples)
            val totalSamples = sampleRate.toLong() * durationSeconds
            var sampleIndex = 0L
            var phase = 0.0

            try {
                audioTrack.play()

                while (isActive && !stopRequested && sampleIndex < totalSamples) {
                    val remaining = totalSamples - sampleIndex
                    val count = minOf(bufferSamples.toLong(), remaining).toInt()

                    for (i in 0 until count) {
                        val globalSample = sampleIndex + i
                        val progress = (globalSample.toDouble() / sampleRate.toDouble())
                            .let { t -> (t % 2.0) / 2.0 }

                        val frequency = when (mode) {
                            SpeakerCleanMode.CONTINUOUS_165_HZ -> 165.0
                            SpeakerCleanMode.PULSE_165_HZ -> 165.0
                            SpeakerCleanMode.SWEEP_100_400_HZ -> 100.0 + (300.0 * progress)
                        }

                        val envelope = when (mode) {
                            SpeakerCleanMode.PULSE_165_HZ -> {
                                val cyclePos = (globalSample % (sampleRate / 2)).toDouble() / (sampleRate / 2.0)
                                val rawGate = if (cyclePos < 0.65) 1.0 else 0.0
                                smoothEdge(rawGate, cyclePos)
                            }
                            SpeakerCleanMode.SWEEP_100_400_HZ,
                            SpeakerCleanMode.CONTINUOUS_165_HZ -> 1.0
                        }

                        val sampleValue = sin(phase) * envelope
                        pcmBuffer[i] = (sampleValue * Short.MAX_VALUE * 0.92).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort()

                        phase += (2.0 * PI * frequency) / sampleRate.toDouble()
                        if (phase >= 2.0 * PI) {
                            phase -= 2.0 * PI
                        }
                    }

                    val written = audioTrack.write(pcmBuffer, 0, count)
                    if (written < 0) {
                        onError(
                            resolveError(
                                R.string.cleaner_write_samples_failed,
                                "Error al escribir muestras de audio"
                            )
                        )
                        break
                    }
                    sampleIndex += written
                }
            } catch (_: Exception) {
                onError(
                    resolveError(
                        R.string.cleaner_playback_error,
                        "Error durante la reproducción de limpieza"
                    )
                )
            } finally {
                runCatching {
                    if (audioTrack.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        audioTrack.stop()
                    }
                }
                runCatching { audioTrack.release() }
            }
        }
    }

    fun stop() {
        stopRequested = true
        playbackJob?.cancel()
        playbackJob = null
    }

    fun release() {
        stop()
        scope?.cancel()
        scope = null
    }

    private fun smoothEdge(gate: Double, cyclePos: Double): Double {
        if (gate == 0.0) return 0.0
        val fadeWindow = 0.08
        return when {
            cyclePos < fadeWindow -> cyclePos / fadeWindow
            cyclePos > 0.65 - fadeWindow -> ((0.65 - cyclePos) / fadeWindow).coerceAtLeast(0.0)
            else -> 1.0
        }
    }

    private fun resolveError(@StringRes resId: Int, fallback: String): String =
        stringProvider?.getString(resId) ?: fallback
}
