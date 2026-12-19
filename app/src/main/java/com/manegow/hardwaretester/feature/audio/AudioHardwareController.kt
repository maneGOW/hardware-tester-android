package com.manegow.hardwaretester.feature.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.model.DiagnosticFailureCode
import com.manegow.hardwaretester.core.model.DiagnosticOutcome
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

data class ToneGenerationResult(
    val succeeded: Boolean,
    val note: String,
    val failureCode: DiagnosticFailureCode = DiagnosticFailureCode.NONE
)

interface AudioHardwareController {
    fun hasRecordedSample(): Boolean
    fun clearRecordedSample()
    suspend fun playTone(
        forEarpiece: Boolean,
        frequencyHz: Double,
        durationMs: Long,
        shouldContinue: () -> Boolean
    ): ToneGenerationResult
    fun startRecording(): DiagnosticOutcome<Unit>
    suspend fun sampleRecordingAmplitude(): Int
    fun stopRecording(discardSample: Boolean)
    fun playSample(onCompletion: () -> Unit): DiagnosticOutcome<Unit>
    fun stopAll()
}

class AndroidAudioHardwareController @Inject constructor(
    @ApplicationContext private val context: Context
) : AudioHardwareController {

    private var audioTrack: AudioTrack? = null
    private var mediaRecorder: MediaRecorder? = null
    private var mediaPlayer: MediaPlayer? = null
    private var isRecordingActive = false

    private val recordingFile: File by lazy {
        File(context.cacheDir, "mic_diagnostic_sample.m4a")
    }

    override fun hasRecordedSample(): Boolean {
        return recordingFile.exists() && recordingFile.length() > 0L
    }

    override fun clearRecordedSample() {
        stopPlayerInternal()
        if (recordingFile.exists()) {
            runCatching { recordingFile.delete() }
        }
    }

    override suspend fun playTone(
        forEarpiece: Boolean,
        frequencyHz: Double,
        durationMs: Long,
        shouldContinue: () -> Boolean
    ): ToneGenerationResult {
        stopAll()
        val usage = if (forEarpiece) {
            AudioAttributes.USAGE_VOICE_COMMUNICATION
        } else {
            AudioAttributes.USAGE_MEDIA
        }

        val sampleRate = 44_100
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) {
            return ToneGenerationResult(
                succeeded = false,
                note = context.getString(R.string.common_audio_buffer_unavailable),
                failureCode = DiagnosticFailureCode.HARDWARE_UNSUPPORTED
            )
        }

        var writeFailed = false
        var wroteAnyFrames = false
        var timedOut = false

        return try {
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
                return ToneGenerationResult(
                    succeeded = false,
                    note = context.getString(R.string.audio_track_init_failed),
                    failureCode = DiagnosticFailureCode.HARDWARE_BUSY
                )
            }

            audioTrack = track
            track.play()

            val safetyBudgetMs = (durationMs + 2_500L).coerceAtLeast(3_000L)
            val completedWithinBudget = withTimeoutOrNull(safetyBudgetMs.milliseconds) {
                val chunkMs = 50L
                val samplesPerChunk = (sampleRate * chunkMs / 1_000L).toInt().coerceAtLeast(1)
                val samples = ShortArray(samplesPerChunk)
                var phase = 0.0
                val step = (2.0 * PI * frequencyHz) / sampleRate
                var elapsedMs = 0L

                while (elapsedMs < durationMs && shouldContinue()) {
                    val pcmChunk = withContext(Dispatchers.Default) {
                        for (i in samples.indices) {
                            samples[i] = (sin(phase) * Short.MAX_VALUE * 0.35).toInt().toShort()
                            phase += step
                            if (phase >= 2.0 * PI) phase -= 2.0 * PI
                        }
                        samples
                    }

                    var offset = 0
                    while (offset < pcmChunk.size && shouldContinue()) {
                        val written = track.write(
                            pcmChunk,
                            offset,
                            pcmChunk.size - offset,
                            AudioTrack.WRITE_NON_BLOCKING
                        )
                        if (written > 0) {
                            wroteAnyFrames = true
                            offset += written
                        } else if (written == 0) {
                            delay(10L.milliseconds)
                        } else {
                            writeFailed = true
                            break
                        }
                    }

                    if (writeFailed) break
                    val stepDelay = minOf(chunkMs, durationMs - elapsedMs)
                    if (stepDelay > 0L) {
                        delay(stepDelay.milliseconds)
                        elapsedMs += stepDelay
                    }
                }
                true
            }

            if (completedWithinBudget == null) {
                timedOut = true
            }

            val hasRoutedDevice =
                track.routedDevice != null

            when {
                timedOut -> ToneGenerationResult(
                    succeeded = false,
                    note = context.getString(R.string.audio_tone_failed),
                    failureCode = DiagnosticFailureCode.TIMEOUT
                )
                writeFailed -> ToneGenerationResult(
                    succeeded = false,
                    note = context.getString(R.string.audio_tone_failed),
                    failureCode = DiagnosticFailureCode.IO_ERROR
                )
                !wroteAnyFrames || !hasRoutedDevice -> ToneGenerationResult(
                    succeeded = false,
                    note = context.getString(R.string.audio_tone_failed),
                    failureCode = DiagnosticFailureCode.HARDWARE_BUSY
                )
                else -> ToneGenerationResult(
                    succeeded = true,
                    note = context.getString(R.string.audio_tone_success),
                    failureCode = DiagnosticFailureCode.NONE
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            ToneGenerationResult(
                succeeded = false,
                note = context.getString(R.string.audio_tone_exception),
                failureCode = DiagnosticFailureCode.PERMISSION_DENIED
            )
        } catch (e: Exception) {
            ToneGenerationResult(
                succeeded = false,
                note = context.getString(R.string.audio_tone_exception),
                failureCode = DiagnosticFailureCode.UNKNOWN
            )
        } finally {
            withContext(NonCancellable) {
                releaseAudioTrack()
            }
        }
    }

    override fun startRecording(): DiagnosticOutcome<Unit> {
        stopAll()
        if (recordingFile.exists()) {
            runCatching { recordingFile.delete() }
        }

        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        return try {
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
            isRecordingActive = true
            DiagnosticOutcome(value = Unit)
        } catch (e: SecurityException) {
            cleanupFailedRecording(recorder)
            DiagnosticOutcome(
                code = DiagnosticFailureCode.PERMISSION_DENIED,
                detail = e.message
            )
        } catch (e: IOException) {
            cleanupFailedRecording(recorder)
            DiagnosticOutcome(
                code = DiagnosticFailureCode.IO_ERROR,
                detail = e.message
            )
        } catch (e: IllegalStateException) {
            cleanupFailedRecording(recorder)
            DiagnosticOutcome(
                code = DiagnosticFailureCode.HARDWARE_BUSY,
                detail = e.message
            )
        } catch (e: Exception) {
            cleanupFailedRecording(recorder)
            DiagnosticOutcome(
                code = DiagnosticFailureCode.UNKNOWN,
                detail = e.message
            )
        }
    }

    private fun cleanupFailedRecording(recorder: MediaRecorder) {
        isRecordingActive = false
        mediaRecorder = null
        runCatching { recorder.release() }
        if (recordingFile.exists()) {
            runCatching { recordingFile.delete() }
        }
    }

    override suspend fun sampleRecordingAmplitude(): Int {
        if (!isRecordingActive) return 0
        return withContext(Dispatchers.Default) {
            runCatching { mediaRecorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        }
    }

    override fun stopRecording(discardSample: Boolean) {
        val wasActive = isRecordingActive
        isRecordingActive = false
        val recorder = mediaRecorder
        mediaRecorder = null

        if (recorder != null) {
            val stopOk = runCatching {
                if (wasActive) {
                    recorder.stop()
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            runCatching { recorder.release() }

            if ((discardSample || !stopOk) && recordingFile.exists()) {
                runCatching { recordingFile.delete() }
            }
        } else if (discardSample && recordingFile.exists()) {
            runCatching { recordingFile.delete() }
        }
    }

    override fun playSample(onCompletion: () -> Unit): DiagnosticOutcome<Unit> {
        if (!hasRecordedSample()) {
            return DiagnosticOutcome(
                code = DiagnosticFailureCode.IO_ERROR,
                detail = context.getString(R.string.audio_no_recorded_sample)
            )
        }
        stopAll()
        return try {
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
                    onCompletion()
                }
                prepare()
                start()
            }
            mediaPlayer = player
            DiagnosticOutcome(value = Unit)
        } catch (e: IOException) {
            releasePlayer()
            DiagnosticOutcome(
                code = DiagnosticFailureCode.IO_ERROR,
                detail = e.message
            )
        } catch (e: IllegalStateException) {
            releasePlayer()
            DiagnosticOutcome(
                code = DiagnosticFailureCode.HARDWARE_BUSY,
                detail = e.message
            )
        } catch (e: Exception) {
            releasePlayer()
            DiagnosticOutcome(
                code = DiagnosticFailureCode.UNKNOWN,
                detail = e.message
            )
        }
    }

    override fun stopAll() {
        stopRecording(discardSample = false)
        releaseAudioTrack()
        stopPlayerInternal()
    }

    private fun stopPlayerInternal() {
        releasePlayer()
    }

    private fun releaseAudioTrack() {
        val track = audioTrack
        audioTrack = null
        runCatching {
            track?.stop()
            track?.release()
        }
    }

    private fun releaseRecorder() {
        val recorder = mediaRecorder
        mediaRecorder = null
        runCatching {
            recorder?.release()
        }
    }

    private fun releasePlayer() {
        val player = mediaPlayer
        mediaPlayer = null
        runCatching {
            player?.stop()
            player?.release()
        }
    }
}
