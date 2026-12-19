package com.manegow.hardwaretester.feature.audio

import androidx.annotation.StringRes
import com.manegow.hardwaretester.R

enum class AudioSubTestType(
    @StringRes val titleRes: Int,
    @StringRes val instructionRes: Int
) {
    SPEAKER(
        titleRes = R.string.audio_subtest_speaker_title,
        instructionRes = R.string.audio_subtest_speaker_instruction
    ),
    EARPIECE(
        titleRes = R.string.audio_subtest_earpiece_title,
        instructionRes = R.string.audio_subtest_earpiece_instruction
    ),
    MICROPHONE(
        titleRes = R.string.audio_subtest_microphone_title,
        instructionRes = R.string.audio_subtest_microphone_instruction
    )
}

enum class AudioSubTestStatus {
    PENDING,
    PASSED,
    FAILED
}

data class AudioConfig(
    val toneFrequencyHz: Double = 440.0,
    val autoToneDurationMs: Long = 1_800L,
    val recordDurationMs: Long = 3_000L,
    val minMicPeakDb: Int = -30
)

data class AudioSubTestItem(
    val type: AudioSubTestType,
    val status: AudioSubTestStatus = AudioSubTestStatus.PENDING,
    val detailText: String = ""
)
