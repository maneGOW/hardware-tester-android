package com.manegow.hardwaretester.feature.cameras

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class CamerasViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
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
            CameraSubTestType.REAR_CAMERA -> {
                inspectCameras()
                openPreview(CameraCharacteristics.LENS_FACING_BACK)
            }
            CameraSubTestType.FRONT_CAMERA -> {
                inspectCameras()
                openPreview(CameraCharacteristics.LENS_FACING_FRONT)
            }
            CameraSubTestType.AUTOFOCUS -> {
                checkAutofocus()
                openPreview(CameraCharacteristics.LENS_FACING_BACK)
            }
            CameraSubTestType.FLASHLIGHT -> {
                toggleFlashlight()
            }
        }
    }

    fun selectCameraById(cameraId: String) {
        val info = _uiState.value.detectedCameras.firstOrNull { it.id == cameraId } ?: return
        _uiState.update {
            it.copy(
                activeCameraId = info.id,
                activeLensFacing = info.lensFacing,
                isPreviewActive = true,
                statusMessage = null
            )
        }
    }

    fun openPreview(lensFacing: Int) {
        inspectCameras()
        val matchedId = _uiState.value.detectedCameras.firstOrNull { it.lensFacing == lensFacing }?.id
        _uiState.update {
            it.copy(
                activeLensFacing = lensFacing,
                activeCameraId = matchedId,
                isPreviewActive = true,
                statusMessage = null
            )
        }
    }

    fun closePreview() {
        _uiState.update { it.copy(isPreviewActive = false) }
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
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        val flashCameraId = findFlashCameraId(cameraManager)

        if (cameraManager == null || flashCameraId == null) {
            _uiState.update {
                it.copy(
                    isTorchOn = false,
                    flashlightStatus = CameraSubTestStatus.FAILED,
                    flashlightDetail = "Sin cámara con flash/linterna disponible"
                )
            }
            return
        }

        val nextTorchState = !_uiState.value.isTorchOn
        try {
            cameraManager.setTorchMode(flashCameraId, nextTorchState)
            _uiState.update {
                it.copy(
                    isTorchOn = nextTorchState,
                    flashlightStatus = CameraSubTestStatus.PASSED,
                    flashlightDetail = if (nextTorchState) {
                        "Linterna encendida (ID $flashCameraId)"
                    } else {
                        "Linterna probada y apagada (ID $flashCameraId)"
                    },
                    statusMessage = null
                )
            }
        } catch (ex: Exception) {
            _uiState.update {
                it.copy(
                    isTorchOn = false,
                    flashlightStatus = CameraSubTestStatus.FAILED,
                    flashlightDetail = "Error al controlar linterna",
                    statusMessage = ex.localizedMessage ?: "No se pudo cambiar el estado del flash"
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
                    isPreviewActive = nextStep == CameraSubTestType.REAR_CAMERA ||
                            nextStep == CameraSubTestType.FRONT_CAMERA ||
                            nextStep == CameraSubTestType.AUTOFOCUS,
                    activeLensFacing = if (nextStep == CameraSubTestType.FRONT_CAMERA) {
                        CameraCharacteristics.LENS_FACING_FRONT
                    } else {
                        CameraCharacteristics.LENS_FACING_BACK
                    }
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
        turnOffTorchSilently()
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
        turnOffTorchSilently()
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

    override fun onCleared() {
        turnOffTorchSilently()
        super.onCleared()
    }

    private fun turnOffTorchSilently() {
        if (!_uiState.value.isTorchOn) return
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        val flashCameraId = findFlashCameraId(cameraManager) ?: return
        runCatching { cameraManager.setTorchMode(flashCameraId, false) }
    }

    private fun inspectCameras() {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            _uiState.update {
                it.copy(
                    detectedCameras = emptyList(),
                    rearCameraStatus = CameraSubTestStatus.FAILED,
                    rearCameraDetail = "Sin cámara reportada en el equipo",
                    frontCameraStatus = CameraSubTestStatus.FAILED,
                    frontCameraDetail = "Sin cámara reportada en el equipo"
                )
            }
            return
        }

        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        val ids = runCatching { cameraManager?.cameraIdList.orEmpty() }.getOrDefault(emptyArray())

        val cameras = ids.mapIndexedNotNull { index, id ->
            val chars = runCatching { cameraManager?.getCameraCharacteristics(id) }.getOrNull() ?: return@mapIndexedNotNull null
            val facing = chars.get(CameraCharacteristics.LENS_FACING) ?: CameraCharacteristics.LENS_FACING_BACK
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            val afModes = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: intArrayOf()
            val supportsAf = afModes.any { mode -> mode != CameraMetadata.CONTROL_AF_MODE_OFF }

            val baseLabel = when (facing) {
                CameraCharacteristics.LENS_FACING_BACK -> "Trasera"
                CameraCharacteristics.LENS_FACING_FRONT -> "Frontal / IR"
                CameraCharacteristics.LENS_FACING_EXTERNAL -> "Externa / Aux"
                else -> "Lente"
            }
            DetectedCameraInfo(
                id = id,
                label = "$baseLabel #$index (ID $id)",
                lensFacing = facing,
                hasFlash = hasFlash,
                supportsAutofocus = supportsAf
            )
        }

        val rearCount = cameras.count { it.lensFacing == CameraCharacteristics.LENS_FACING_BACK }
        val frontCount = cameras.count { it.lensFacing == CameraCharacteristics.LENS_FACING_FRONT }
        val auxCount = cameras.count {
            it.lensFacing != CameraCharacteristics.LENS_FACING_BACK &&
                    it.lensFacing != CameraCharacteristics.LENS_FACING_FRONT
        }

        val frontDetail = when {
            frontCount > 0 && auxCount > 0 -> "$frontCount frontal(es) + $auxCount lente(s) extra detectado(s)"
            frontCount > 0 -> "$frontCount cámara(s) frontal(es) detectada(s)"
            else -> "Cámara frontal no encontrada"
        }

        _uiState.update {
            it.copy(
                detectedCameras = cameras,
                rearCameraStatus = if (rearCount > 0) CameraSubTestStatus.PASSED else CameraSubTestStatus.FAILED,
                rearCameraDetail = if (rearCount > 0) "$rearCount cámara(s) trasera(s) detectada(s)" else "Cámara trasera no encontrada",
                frontCameraStatus = if (frontCount > 0) CameraSubTestStatus.PASSED else CameraSubTestStatus.FAILED,
                frontCameraDetail = frontDetail
            )
        }
    }

    private fun checkAutofocus() {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        val ids = runCatching { cameraManager?.cameraIdList.orEmpty() }.getOrDefault(emptyArray())

        val supportsAf = ids.any { id ->
            val chars = runCatching { cameraManager?.getCameraCharacteristics(id) }.getOrNull()
            val modes = chars?.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: return@any false
            modes.any { mode -> mode != CameraMetadata.CONTROL_AF_MODE_OFF }
        }

        _uiState.update {
            it.copy(
                autofocusStatus = if (supportsAf) CameraSubTestStatus.PASSED else CameraSubTestStatus.FAILED,
                autofocusDetail = if (supportsAf) "Enfoque automático soportado" else "Sin enfoque automático reportado"
            )
        }
    }

    private fun findFlashCameraId(cameraManager: CameraManager?): String? {
        if (cameraManager == null) return null
        val ids = runCatching { cameraManager.cameraIdList }.getOrDefault(emptyArray())
        return ids.firstOrNull { id ->
            val chars = runCatching { cameraManager.getCameraCharacteristics(id) }.getOrNull()
            chars?.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }
}
