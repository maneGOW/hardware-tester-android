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
    val speakerResult: AudioSubTestStatus = AudioSubTestStatus.PENDING,
    val earpieceResult: AudioSubTestStatus = AudioSubTestStatus.PENDING,
    val outputDiagnosticNote: String? = null,
    val micPhase: MicCapturePhase = MicCapturePhase.IDLE,
    val micResult: AudioSubTestStatus = AudioSubTestStatus.PENDING,
    val micPeakDb: Int? = null,
    val possibleStaticDetected: Boolean = false,
    val hasListenedToSample: Boolean = false,
    val statusMessage: String? = null,
    val lastRecordedStatus: TestStatus = TestStatus.UNTESTED
)
 {
    val resolvedItems: List<AudioSubTestItem>
        get() = AudioSubTestType.entries.map { type ->
            val (status, detail) = when (type) {
                AudioSubTestType.SPEAKER -> {
                    val text = when (speakerResult) {
                        AudioSubTestStatus.PASSED -> "Auto: ruta OK (${config.toneFrequencyHz.toInt()} Hz)"
                        AudioSubTestStatus.FAILED -> "Auto: falla en salida"
                        AudioSubTestStatus.PENDING -> "Pendiente de prueba"
                    }
                    speakerResult to text
                }

                AudioSubTestType.EARPIECE -> {
                    val text = when (earpieceResult) {
                        AudioSubTestStatus.PASSED -> "Auto: ruta auricular OK"
                        AudioSubTestStatus.FAILED -> "Auto: falla en auricular"
                        AudioSubTestStatus.PENDING -> "Pendiente de prueba"
                    }
                    earpieceResult to text
                }

                AudioSubTestType.MICROPHONE -> {
                    val dbPart = micPeakDb?.let { " • Pico ${it} dBFS" } ?: ""
                    val text = when (micResult) {
                        AudioSubTestStatus.PASSED -> "Auto: señal captada$dbPart"
                        AudioSubTestStatus.FAILED -> "Auto: señal baja o nula$dbPart"
                        AudioSubTestStatus.PENDING -> "Sin grabación"
                    }
                    micResult to text
                }
            }

            AudioSubTestItem(
                type = type,
                status = status,
                detailText = detail
            )
        }

    val passedCount: Int get() = resolvedItems.count { it.status == AudioSubTestStatus.PASSED }
    val failedCount: Int get() = resolvedItems.count { it.status == AudioSubTestStatus.FAILED }
}
