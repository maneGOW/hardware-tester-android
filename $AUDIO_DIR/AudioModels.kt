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
