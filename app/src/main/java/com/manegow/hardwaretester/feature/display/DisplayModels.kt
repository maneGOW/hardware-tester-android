package com.manegow.hardwaretester.feature.display

import androidx.compose.ui.graphics.Color

enum class DisplaySubTestType(
    val title: String,
    val instruction: String
) {
    SOLID_COLORS(
        title = "Colores sólidos y panel",
        instruction = "Toca la pantalla para recorrer los colores y detectar manchas, líneas o píxeles muertos."
    ),
    TOUCH_GRID(
        title = "Respuesta táctil",
        instruction = "Desliza o toca todas las celdas para comprobar que el táctil responde en toda la pantalla."
    ),
    MULTI_TOUCH(
        title = "Multi-touch",
        instruction = "Apoya varios dedos a la vez y muévelos para comprobar puntos simultáneos sin pérdida."
    ),
    REFRESH_RATE(
        title = "Tasa de refresco (Hz / FPS)",
        instruction = "Observa la tasa de refresco del panel y los FPS reales medidos en cuadro."
    ),
    SWEEP_GRADIENT(
        title = "Barrido de pantalla",
        instruction = "Revisa el barrido en movimiento y degradado para detectar ghosting, estela o banding."
    ),
    CHECKERBOARD(
        title = "Patrón y grises",
        instruction = "Revisa la cuadrícula de contraste y tonos para detectar uniformidad, banding o artefactos."
    )
}

enum class SubTestStatus {
    PENDING,
    PASSED,
    FAILED
}

enum class SolidColorStep(
    val label: String,
    val color: Color,
    val usesLightForeground: Boolean
) {
    RED("Rojo", Color(0xFFD32F2F), usesLightForeground = true),
    GREEN("Verde", Color(0xFF2E7D32), usesLightForeground = true),
    BLUE("Azul", Color(0xFF1565C0), usesLightForeground = true),
    WHITE("Blanco", Color(0xFFFFFFFF), usesLightForeground = false),
    BLACK("Negro", Color(0xFF000000), usesLightForeground = true)
}

data class DisplayTouchConfig(
    val gridColumns: Int = 5,
    val gridRows: Int = 8,
    val minMultiTouchPointers: Int = 2,
    val checkerboardColumns: Int = 8,
    val checkerboardRows: Int = 14
) {
    val totalCells: Int get() = gridColumns * gridRows
}

data class DisplaySubTestItem(
    val type: DisplaySubTestType,
    val status: SubTestStatus = SubTestStatus.PENDING,
    val detailText: String = ""
)
