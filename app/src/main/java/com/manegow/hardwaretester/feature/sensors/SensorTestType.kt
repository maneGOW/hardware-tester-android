package com.manegow.hardwaretester.feature.sensors

enum class SensorTestType(
    val title: String,
    val instruction: String
) {
    ACCELEROMETER(
        title = "Acelerómetro",
        instruction = "Inclina o agita suavemente el teléfono para generar movimiento en X, Y o Z."
    ),
    GYROSCOPE(
        title = "Giroscopio",
        instruction = "Gira el equipo sobre su propio eje o muévelo en arco para detectar rotación."
    ),
    LIGHT(
        title = "Luz ambiental",
        instruction = "Cubre la parte superior con tu mano o acércalo a una lámpara para cambiar la luz."
    ),
    PROXIMITY(
        title = "Proximidad",
        instruction = "Acerca y aleja la mano frente a la zona superior (cerca del auricular)."
    )
}

enum class IndividualSensorStatus {
    UNAVAILABLE,
    PENDING,
    PASSED,
    FAILED
}

data class GuidedSensorItem(
    val type: SensorTestType,
    val isAvailable: Boolean,
    val latestReadingText: String,
    val progressFraction: Float,
    val thresholdDescription: String,
    val status: IndividualSensorStatus
)
