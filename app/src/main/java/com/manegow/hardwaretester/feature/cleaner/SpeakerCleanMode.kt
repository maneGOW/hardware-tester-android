package com.manegow.hardwaretester.feature.cleaner

enum class SpeakerCleanMode(
    val label: String,
    val detail: String
) {
    PULSE_165_HZ("Pulso 165 Hz", "Vibración rítmica ideal para expulsar gotas"),
    SWEEP_100_400_HZ("Barrido 100–400 Hz", "Recorre frecuencias bajas y medias"),
    CONTINUOUS_165_HZ("Continuo 165 Hz", "Tono constante para polvo o humedad leve")
}