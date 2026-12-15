package com.manegow.hardwaretester.core.model

enum class HardwareModule(
    val id: String,
    val title: String,
    val description: String
) {
    BATTERY(
        id = "battery",
        title = "Batería y Carga",
        description = "Voltaje, temperatura, salud, estado de carga y corriente"
    ),
    DISPLAY(
        id = "display",
        title = "Pantalla y Táctil",
        description = "Colores sólidos, píxeles muertos, brillo y respuesta táctil"
    ),
    AUDIO(
        id = "audio",
        title = "Audio y Micrófonos",
        description = "Bocina auricular, altavoz multimedia, micrófono y grabación"
    ),
    SENSORS(
        id = "sensors",
        title = "Sensores",
        description = "Acelerómetro, giroscopio, proximidad, luz ambiental y magnetómetro"
    ),
    CONNECTIVITY(
        id = "connectivity",
        title = "Conectividad",
        description = "Wi-Fi, Bluetooth, datos móviles y GPS"
    ),
    CAMERAS(
        id = "cameras",
        title = "Cámaras y Flash",
        description = "Cámara frontal, trasera, enfoque y linterna"
    )

}