package com.manegow.hardwaretester.feature.cameras

import android.annotation.SuppressLint
import android.hardware.camera2.CameraCharacteristics
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.di.StringProvider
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
    private val sessionRepository: DiagnosticSessionRepository,
    private val stringProvider: StringProvider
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
                    CameraDetailText.Resource(R.string.camera_af_supported)
                } else {
                    CameraDetailText.Resource(R.string.camera_af_fixed)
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
            val missingDetail = CameraDetailText.Resource(R.string.camera_none_reported)
            _uiState.update {
                it.copy(
                    detectedCameras = emptyList(),
                    isPreviewActive = false,
                    rearCameraStatus = CameraSubTestStatus.FAILED,
                    rearCameraDetail = missingDetail,
                    frontCameraStatus = CameraSubTestStatus.FAILED,
                    frontCameraDetail = missingDetail,
                    statusMessage = stringProvider.getString(R.string.camera_no_hardware)
                )
            }
            return
        }

        val rearDetail = if (report.rearCount > 0) {
            CameraDetailText.Resource(
                resId = R.string.camera_rear_detected,
                args = listOf(report.rearCount)
            )
        } else {
            CameraDetailText.Resource(R.string.camera_rear_not_found)
        }
        val frontDetail = when {
            report.frontCount > 0 && report.auxCount > 0 ->
                CameraDetailText.Resource(
                    resId = R.string.camera_front_with_aux,
                    args = listOf(report.frontCount, report.auxCount)
                )
            report.frontCount > 0 ->
                CameraDetailText.Resource(
                    resId = R.string.camera_front_detected,
                    args = listOf(report.frontCount)
                )
            else -> CameraDetailText.Resource(R.string.camera_front_not_found)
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

    fun onPermissionDenied(
        message: String = stringProvider.getString(R.string.cameras_permission_denied)
    ) {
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
                    frontCameraDetail = CameraDetailText.Resource(R.string.camera_preview_front_error),
                    statusMessage = message
                )
                else -> state.copy(
                    isPreviewActive = false,
                    rearCameraStatus = CameraSubTestStatus.FAILED,
                    rearCameraDetail = CameraDetailText.Resource(R.string.camera_preview_rear_error),
                    statusMessage = message
                )
            }
        }
    }

    fun toggleFlashlight() {
        val nextTorchState = !_uiState.value.isTorchOn
        val result = cameraController.setFlashlightEnabled(nextTorchState)

        result.onSuccess { flashId ->
            val detail = if (nextTorchState) {
                CameraDetailText.Resource(
                    resId = R.string.camera_torch_on,
                    args = listOf(flashId)
                )
            } else {
                CameraDetailText.Resource(
                    resId = R.string.camera_torch_off,
                    args = listOf(flashId)
                )
            }
            _uiState.update {
                it.copy(
                    isTorchOn = nextTorchState,
                    flashlightStatus = CameraSubTestStatus.PASSED,
                    flashlightDetail = detail,
                    statusMessage = null
                )
            }
        }.onFailure { error ->
            _uiState.update {
                it.copy(
                    isTorchOn = false,
                    flashlightStatus = CameraSubTestStatus.FAILED,
                    flashlightDetail = CameraDetailText.Resource(R.string.camera_torch_error_detail),
                    statusMessage = error.localizedMessage
                        ?: stringProvider.getString(R.string.camera_torch_error_msg)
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
        val detail = if (status == CameraSubTestStatus.PASSED) {
            CameraDetailText.Resource(R.string.common_manual_ok)
        } else {
            CameraDetailText.Resource(R.string.common_manual_failed)
        }
        _uiState.update { state ->
            when (type) {
                CameraSubTestType.REAR_CAMERA -> state.copy(rearCameraStatus = status, rearCameraDetail = detail)
                CameraSubTestType.FRONT_CAMERA -> state.copy(frontCameraStatus = status, frontCameraDetail = detail)
                CameraSubTestType.AUTOFOCUS -> state.copy(autofocusStatus = status, autofocusDetail = detail)
                CameraSubTestType.FLASHLIGHT -> state.copy(flashlightStatus = status, flashlightDetail = detail)
            }
        }
    }

    fun resetAllTests() {
        cameraController.turnOffFlashlightSilently()
        val unchecked = CameraDetailText.Resource(R.string.common_unchecked)
        _uiState.update {
            it.copy(
                selectedStep = CameraSubTestType.REAR_CAMERA,
                activeCameraId = null,
                rearCameraStatus = CameraSubTestStatus.PENDING,
                rearCameraDetail = unchecked,
                frontCameraStatus = CameraSubTestStatus.PENDING,
                frontCameraDetail = unchecked,
                autofocusStatus = CameraSubTestStatus.PENDING,
                autofocusDetail = unchecked,
                flashlightStatus = CameraSubTestStatus.PENDING,
                flashlightDetail = unchecked,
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
            TestStatus.PASSED -> stringProvider.getString(
                R.string.camera_summary_passed,
                current.passedCount,
                total
            )
            TestStatus.FAILED -> stringProvider.getString(R.string.camera_summary_failed)
            TestStatus.UNTESTED -> stringProvider.getString(R.string.common_pending_module_summary)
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
