package com.manegow.hardwaretester.feature.audio

enum class AudioSubTestType(
    val title: String,
    val instruction: String
) {
    SPEAKER(
        title = "Altavoz principal",
        instruction = "Reproduce el tono para verificar la ruta de altavoz y comprobar que no haya distorsión."
    ),
    EARPIECE(
        title = "Auricular superior",
        instruction = "Acerca el oído a la bocina superior y verifica la ruta y claridad del auricular."
    ),
    MICROPHONE(
        title = "Micrófono y captura",
        instruction = "Habla o haz un sonido durante la grabación para validar nivel de entrada y reproducción."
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
