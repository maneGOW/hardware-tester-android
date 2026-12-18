package com.manegow.hardwaretester.feature.cameras

import android.annotation.SuppressLint
import android.hardware.camera2.CameraCharacteristics
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class CamerasViewModel @Inject constructor(
    private val cameraController: CameraHardwareController,
    private val sessionRepository: DiagnosticSessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CamerasUiState())
    val uiState: StateFlow<CamerasUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionRepository.results.collect { resultsMap ->
                val existing = resultsMap[HardwareModule.CAMERAS]?.status ?: TestStatus.UNTESTED
                _uiState.update { it.copy(lastRecordedStatus = existing) }
            }
        }
    }

    fun selectStep(step: CameraSubTestType) {
        val (lensFacing, keepPreview) = when (step) {
            CameraSubTestType.REAR_CAMERA,
            CameraSubTestType.AUTOFOCUS -> CameraCharacteristics.LENS_FACING_BACK to _uiState.value.isPreviewActive
            CameraSubTestType.FRONT_CAMERA -> CameraCharacteristics.LENS_FACING_FRONT to _uiState.value.isPreviewActive
            CameraSubTestType.FLASHLIGHT -> _uiState.value.activeLensFacing to false
        }
        val matchedId = _uiState.value.detectedCameras.firstOrNull { it.lensFacing == lensFacing }?.id

        _uiState.update {
            it.copy(
                selectedStep = step,
                activeLensFacing = lensFacing,
                activeCameraId = matchedId,
                isPreviewActive = keepPreview,
                statusMessage = null
            )
        }
    }

    fun startGuidedTestForStep(step: CameraSubTestType = _uiState.value.selectedStep) {
        selectStep(step)
        when (step) {
            CameraSubTestType.REAR_CAMERA -> openPreview(CameraCharacteristics.LENS_FACING_BACK)
            CameraSubTestType.FRONT_CAMERA -> openPreview(CameraCharacteristics.LENS_FACING_FRONT)
            CameraSubTestType.AUTOFOCUS -> {
                val report = cameraController.inspectCameras()
                val afDetail = if (report.supportsAutofocus) {
                    "Enfoque automático soportado"
                } else {
                    "Foco fijo reportado (sin AF)"
                }
                _uiState.update {
                    it.copy(
                        detectedCameras = report.cameras,
                        autofocusDetail = afDetail,
                        activeLensFacing = CameraCharacteristics.LENS_FACING_BACK,
                        isPreviewActive = true,
                        statusMessage = null
                    )
                }
            }
            CameraSubTestType.FLASHLIGHT -> toggleFlashlight()
        }
    }

    fun openPreview(lensFacing: Int) {
        val report = cameraController.inspectCameras()
        val matchedId = report.cameras.firstOrNull { it.lensFacing == lensFacing }?.id

        if (!report.hasAnyCameraFeature) {
            _uiState.update {
                it.copy(
                    detectedCameras = emptyList(),
                    isPreviewActive = false,
                    rearCameraStatus = CameraSubTestStatus.FAILED,
                    rearCameraDetail = "Sin cámara reportada en el equipo",
                    frontCameraStatus = CameraSubTestStatus.FAILED,
                    frontCameraDetail = "Sin cámara reportada en el equipo",
                    statusMessage = "El dispositivo no reporta hardware de cámara"
                )
            }
            return
        }

        val rearDetail = if (report.rearCount > 0) {
            "${report.rearCount} cámara(s) trasera(s) detectada(s) • Verifica imagen"
        } else {
            "Cámara trasera no encontrada"
        }
        val frontDetail = when {
            report.frontCount > 0 && report.auxCount > 0 ->
                "${report.frontCount} frontal(es) + ${report.auxCount} lente(s) extra • Verifica imagen"
            report.frontCount > 0 ->
                "${report.frontCount} cámara(s) frontal(es) detectada(s) • Verifica imagen"
            else -> "Cámara frontal no encontrada"
        }

        _uiState.update {
            it.copy(
                detectedCameras = report.cameras,
                activeLensFacing = lensFacing,
                activeCameraId = matchedId,
                isPreviewActive = true,
                rearCameraDetail = rearDetail,
                frontCameraDetail = frontDetail,
                statusMessage = null
            )
        }
    }

    fun closePreview() {
        _uiState.update { it.copy(isPreviewActive = false) }
    }

    fun onPermissionDenied(message: String = "Permiso de cámara denegado") {
        _uiState.update {
            it.copy(
                isPreviewActive = false,
                statusMessage = message
            )
        }
    }

    fun onPreviewError(message: String) {
        val currentStep = _uiState.value.selectedStep
        _uiState.update { state ->
            when (currentStep) {
                CameraSubTestType.FRONT_CAMERA -> state.copy(
                    isPreviewActive = false,
                    frontCameraStatus = CameraSubTestStatus.FAILED,
                    frontCameraDetail = "Error al abrir vista frontal",
                    statusMessage = message
                )
                else -> state.copy(
                    isPreviewActive = false,
                    rearCameraStatus = CameraSubTestStatus.FAILED,
                    rearCameraDetail = "Error al abrir vista trasera",
                    statusMessage = message
                )
            }
        }
    }

    fun toggleFlashlight() {
        val nextTorchState = !_uiState.value.isTorchOn
        val result = cameraController.setFlashlightEnabled(nextTorchState)

        result.onSuccess { flashId ->
            _uiState.update {
                it.copy(
                    isTorchOn = nextTorchState,
                    flashlightStatus = CameraSubTestStatus.PASSED,
                    flashlightDetail = if (nextTorchState) {
                        "Linterna encendida (ID $flashId)"
                    } else {
                        "Linterna apagada tras prueba (ID $flashId)"
                    },
                    statusMessage = null
                )
            }
        }.onFailure { error ->
            _uiState.update {
                it.copy(
                    isTorchOn = false,
                    flashlightStatus = CameraSubTestStatus.FAILED,
                    flashlightDetail = "Sin flash/linterna o error al controlar",
                    statusMessage = error.localizedMessage ?: "No se pudo cambiar el estado del flash"
                )
            }
        }
    }

    fun markCurrentStepAndAdvance(status: CameraSubTestStatus) {
        val current = _uiState.value.selectedStep
        overrideSubTestStatus(current, status)

        val nextStep = CameraSubTestType.entries.getOrNull(current.ordinal + 1)
        if (nextStep != null) {
            _uiState.update {
                it.copy(
                    selectedStep = nextStep,
                    isPreviewActive = false,
                    activeLensFacing = if (nextStep == CameraSubTestType.FRONT_CAMERA) {
                        CameraCharacteristics.LENS_FACING_FRONT
                    } else {
                        CameraCharacteristics.LENS_FACING_BACK
                    },
                    statusMessage = null
                )
            }
        }
    }

    fun overrideSubTestStatus(type: CameraSubTestType, status: CameraSubTestStatus) {
        val label = if (status == CameraSubTestStatus.PASSED) {
            "Marcado manualmente: OK"
        } else {
            "Marcado manualmente: Falla"
        }
        _uiState.update { state ->
            when (type) {
                CameraSubTestType.REAR_CAMERA -> state.copy(rearCameraStatus = status, rearCameraDetail = label)
                CameraSubTestType.FRONT_CAMERA -> state.copy(frontCameraStatus = status, frontCameraDetail = label)
                CameraSubTestType.AUTOFOCUS -> state.copy(autofocusStatus = status, autofocusDetail = label)
                CameraSubTestType.FLASHLIGHT -> state.copy(flashlightStatus = status, flashlightDetail = label)
            }
        }
    }

    fun resetAllTests() {
        cameraController.turnOffFlashlightSilently()
        _uiState.update {
            it.copy(
                selectedStep = CameraSubTestType.REAR_CAMERA,
                activeCameraId = null,
                rearCameraStatus = CameraSubTestStatus.PENDING,
                rearCameraDetail = "Sin comprobar",
                frontCameraStatus = CameraSubTestStatus.PENDING,
                frontCameraDetail = "Sin comprobar",
                autofocusStatus = CameraSubTestStatus.PENDING,
                autofocusDetail = "Sin comprobar",
                flashlightStatus = CameraSubTestStatus.PENDING,
                flashlightDetail = "Sin comprobar",
                isPreviewActive = false,
                isTorchOn = false,
                isScanning = false,
                statusMessage = null
            )
        }
    }

    fun markModuleResult(status: TestStatus) {
        cameraController.turnOffFlashlightSilently()
        val current = _uiState.value
        val total = CameraSubTestType.entries.size
        val summary = when (status) {
            TestStatus.PASSED -> "Cámaras y flash aprobados (${current.passedCount}/$total subpruebas)"
            TestStatus.FAILED -> "Falla detectada en cámaras o flash"
            TestStatus.UNTESTED -> "Prueba de cámaras y flash pendiente"
        }
        val details = mapOf(
            "camara_trasera" to current.rearCameraStatus.name,
            "camara_frontal" to current.frontCameraStatus.name,
            "enfoque" to current.autofocusStatus.name,
            "flash" to current.flashlightStatus.name
        )

        viewModelScope.launch {
            sessionRepository.updateStatus(
                module = HardwareModule.CAMERAS,
                status = status,
                summary = summary,
                details = details
            )
            _uiState.update {
                it.copy(
                    isPreviewActive = false,
                    isTorchOn = false,
                    lastRecordedStatus = status
                )
            }
        }
    }

    @SuppressLint("EmptySuperCall")
    override fun onCleared() {
        cameraController.turnOffFlashlightSilently()
        super.onCleared()
    }
}
