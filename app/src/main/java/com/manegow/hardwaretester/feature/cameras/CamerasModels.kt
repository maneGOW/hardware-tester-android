package com.manegow.hardwaretester.feature.cameras

import android.hardware.camera2.CameraCharacteristics
import com.manegow.hardwaretester.core.model.TestStatus

enum class CameraSubTestType(
    val title: String,
    val stepHint: String,
    val guideInstruction: String
) {
    REAR_CAMERA(
        title = "Cámara trasera",
        stepHint = "Paso 1 de 4 • Lente principal trasero",
        guideInstruction = "Observa la imagen en vivo: revisa nitidez, manchas en el lente, polvo interno o distorsión en bordes."
    ),
    FRONT_CAMERA(
        title = "Cámara frontal",
        stepHint = "Paso 2 de 4 • Selfie y cámaras frontales/IR",
        guideInstruction = "Cambia a frontal y revisa imagen clara. Si el equipo tiene lentes auxiliares/IR o sensores frontales visibles, compruébalos aquí."
    ),
    AUTOFOCUS(
        title = "Enfoque automático",
        stepHint = "Paso 3 de 4 • Precisión de enfoque",
        guideInstruction = "Acerca o aleja el equipo frente a un objeto con texto o textura y verifica que el enfoque responda sin quedarse borroso."
    ),
    FLASHLIGHT(
        title = "Flash / Linterna",
        stepHint = "Paso 4 de 4 • LED trasero",
        guideInstruction = "Enciende y apaga el flash/linterna y comprueba que el LED ilumine con brillo constante sin parpadeos ni calentamiento anómalo."
    )
}

enum class CameraSubTestStatus {
    PENDING,
    PASSED,
    FAILED
}

data class DetectedCameraInfo(
    val id: String,
    val label: String,
    val lensFacing: Int,
    val hasFlash: Boolean,
    val supportsAutofocus: Boolean
)

data class CameraSubTestItem(
    val type: CameraSubTestType,
    val status: CameraSubTestStatus,
    val detailText: String
)
