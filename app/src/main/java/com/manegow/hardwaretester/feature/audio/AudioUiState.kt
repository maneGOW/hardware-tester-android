package com.manegow.hardwaretester.feature.audio

import androidx.annotation.StringRes
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.model.DiagnosticFailureCode
import com.manegow.hardwaretester.core.model.TestStatus

enum class ActiveAudioRunner {
    NONE,
    SPEAKER,
    EARPIECE,
    MICROPHONE
}

enum class MicCapturePhase {
    IDLE,
    RECORDING,
    READY_TO_PLAY,
    PLAYING
}

sealed interface AudioDetailText {
    data object Empty : AudioDetailText
    data class Resource(
        @StringRes val resId: Int,
        val args: List<Any> = emptyList()
    ) : AudioDetailText
}

data class AudioUiState(
    val config: AudioConfig = AudioConfig(),
    val activeRunner: ActiveAudioRunner = ActiveAudioRunner.NONE,
    val isTonePlaying: Boolean = false,
    val speakerResult: AudioSubTestStatus = AudioSubTestStatus.PENDING,
    val earpieceResult: AudioSubTestStatus = AudioSubTestStatus.PENDING,
    val outputDiagnosticNote: String? = null,
    val micPhase: MicCapturePhase = MicCapturePhase.IDLE,
    val micResult: AudioSubTestStatus = AudioSubTestStatus.PENDING,
    val micPeakDb: Int? = null,
    val possibleStaticDetected: Boolean = false,
    val hasListenedToSample: Boolean = false,
    val statusMessage: String? = null,
    val lastRecordedStatus: TestStatus = TestStatus.UNTESTED,
    val lastFailureCode: DiagnosticFailureCode = DiagnosticFailureCode.NONE,
    val lastFailureDetail: String? = null
) {
    val resolvedDetails: Map<AudioSubTestType, AudioDetailText>
        get() = buildMap {
            put(
                AudioSubTestType.SPEAKER,
                when (speakerResult) {
                    AudioSubTestStatus.PASSED -> AudioDetailText.Resource(
                        resId = R.string.audio_detail_speaker_ok,
                        args = listOf(config.toneFrequencyHz.toInt())
                    )
                    AudioSubTestStatus.FAILED -> AudioDetailText.Resource(
                        resId = R.string.audio_detail_speaker_fail
                    )
                    AudioSubTestStatus.PENDING -> AudioDetailText.Resource(
                        resId = R.string.status_pending
                    )
                }
            )
            put(
                AudioSubTestType.EARPIECE,
                when (earpieceResult) {
                    AudioSubTestStatus.PASSED -> AudioDetailText.Resource(
                        resId = R.string.audio_detail_earpiece_ok
                    )
                    AudioSubTestStatus.FAILED -> AudioDetailText.Resource(
                        resId = R.string.audio_detail_earpiece_fail
                    )
                    AudioSubTestStatus.PENDING -> AudioDetailText.Resource(
                        resId = R.string.status_pending
                    )
                }
            )
            put(
                AudioSubTestType.MICROPHONE,
                when (micResult) {
                    AudioSubTestStatus.PASSED -> AudioDetailText.Resource(
                        resId = R.string.audio_detail_mic_ok,
                        args = listOfNotNull(micPeakDb)
                    )
                    AudioSubTestStatus.FAILED -> AudioDetailText.Resource(
                        resId = R.string.audio_detail_mic_fail,
                        args = listOfNotNull(micPeakDb)
                    )
                    AudioSubTestStatus.PENDING -> AudioDetailText.Resource(
                        resId = R.string.common_unchecked
                    )
                }
            )
        }

    val resolvedItems: List<AudioSubTestItem>
        get() = AudioSubTestType.entries.map { type ->
            val status = when (type) {
                AudioSubTestType.SPEAKER -> speakerResult
                AudioSubTestType.EARPIECE -> earpieceResult
                AudioSubTestType.MICROPHONE -> micResult
            }
            AudioSubTestItem(
                type = type,
                status = status,
                detailText = ""
            )
        }

    val passedCount: Int get() = resolvedItems.count { it.status == AudioSubTestStatus.PASSED }
    val failedCount: Int get() = resolvedItems.count { it.status == AudioSubTestStatus.FAILED }
}
