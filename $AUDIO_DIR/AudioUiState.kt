package com.manegow.hardwaretester.feature.audio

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

data class AudioUiState(
    val config: AudioConfig = AudioConfig(),
    val activeRunner: ActiveAudioRunner = ActiveAudioRunner.NONE,
    val isTonePlaying: Boolean = false,
    val speakerVerified: Boolean = false,
    val earpieceVerified: Boolean = false,
    val micPhase: MicCapturePhase = MicCapturePhase.IDLE,
    val micVerified: Boolean = false,
    val micPeakDb: Int? = null,
    val statusMessage: String? = null,
    val manualOverrides: Map<AudioSubTestType, AudioSubTestStatus> = emptyMap(),
    val lastRecordedStatus: TestStatus = TestStatus.UNTESTED
) {
    val resolvedItems: List<AudioSubTestItem>
        get() = AudioSubTestType.entries.map { type ->
            val autoStatus = when (type) {
                AudioSubTestType.SPEAKER ->
                    if (speakerVerified) AudioSubTestStatus.PASSED else AudioSubTestStatus.PENDING
                AudioSubTestType.EARPIECE ->
                    if (earpieceVerified) AudioSubTestStatus.PASSED else AudioSubTestStatus.PENDING
                AudioSubTestType.MICROPHONE ->
                    if (micVerified) AudioSubTestStatus.PASSED else AudioSubTestStatus.PENDING
            }

            val finalStatus = manualOverrides[type] ?: autoStatus
            val detail = when (type) {
                AudioSubTestType.SPEAKER ->
                    if (speakerVerified) "Tono \${config.toneFrequencyHz.toInt()} Hz verificado" else "Pendiente de prueba"
                AudioSubTestType.EARPIECE ->
                    if (earpieceVerified) "Canal auricular verificado" else "Pendiente de prueba"
                AudioSubTestType.MICROPHONE -> {
                    val dbText = micPeakDb?.let { " • Pico \${it} dB" } ?: ""
                    if (micVerified) "Captura verificada\$dbText" else "Sin grabación"
                }
            }

            AudioSubTestItem(
                type = type,
                status = finalStatus,
                detailText = detail
            )
        }

    val passedCount: Int get() = resolvedItems.count { it.status == AudioSubTestStatus.PASSED }
    val failedCount: Int get() = resolvedItems.count { it.status == AudioSubTestStatus.FAILED }
}
