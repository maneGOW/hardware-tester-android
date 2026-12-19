package com.manegow.hardwaretester.feature.cameras

import android.annotation.SuppressLint
import android.hardware.camera2.CameraCharacteristics
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.DiagnosticFailureCode
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.di.StringProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class CamerasViewModel @Inject constructor(
    private val cameraController: CameraHardwareController,
    private val sessionRepository: DiagnosticSessionRepository,
    private val stringProvider: StringProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(CamerasUiState())
    val uiState: StateFlow<CamerasUiState> = _uiState.asStateFlow()

    private var hardwareJob: Job? = null
    private var lastFailureCode: DiagnosticFailureCode = DiagnosticFailureCode.NONE
    private var lastFailureDetail: String? = null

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
                hardwareJob?.cancel()
                hardwareJob = viewModelScope.launch {
                    try {
                        val outcome = cameraController.inspectCamerasWithTimeout()
                        val report = outcome.value
                        if (!outcome.isSuccess || report == null) {
                            recordFailure(
                                code = outcome.code,
                                detail = outcome.detail,
                                message = outcome.detail
                                    ?: stringProvider.getString(R.string.camera_no_hardware)
                            )
                            return@launch
                        }

                        clearFailure()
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
                    } catch (e: CancellationException) {
                        throw e
                    }
                }
            }
            CameraSubTestType.FLASHLIGHT -> toggleFlashlight()
        }
    }

    fun openPreview(lensFacing: Int) {
        hardwareJob?.cancel()
        hardwareJob = viewModelScope.launch {
            try {
                val outcome = cameraController.inspectCamerasWithTimeout()
                val report = outcome.value

                if (report == null) {
                    recordFailure(
                        code = outcome.code,
                        detail = outcome.detail,
                        message = "[${outcome.code.name}] ${outcome.detail ?: stringProvider.getString(R.string.camera_no_hardware)}"
                    )
                    return@launch
                }

                if (!report.hasAnyCameraFeature) {
                    lastFailureCode = DiagnosticFailureCode.HARDWARE_UNSUPPORTED
                    lastFailureDetail = stringProvider.getString(R.string.camera_no_hardware)
                    val missingDetail = CameraDetailText.Resource(R.string.camera_none_reported)
                    _uiState.update {
                        it.copy(
                            detectedCameras = emptyList(),
                            isPreviewActive = false,
                            rearCameraStatus = CameraSubTestStatus.FAILED,
                            rearCameraDetail = missingDetail,
                            frontCameraStatus = CameraSubTestStatus.FAILED,
                            frontCameraDetail = missingDetail,
                            statusMessage = "[${lastFailureCode.name}] ${stringProvider.getString(R.string.camera_no_hardware)}"
                        )
                    }
                    return@launch
                }

                clearFailure()
                val matchedId = report.cameras.firstOrNull { it.lensFacing == lensFacing }?.id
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
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun closePreview() {
        _uiState.update { it.copy(isPreviewActive = false) }
    }

    fun onPermissionDenied(
        message: String = stringProvider.getString(R.string.cameras_permission_denied)
    ) {
        lastFailureCode = DiagnosticFailureCode.PERMISSION_DENIED
        lastFailureDetail = message
        _uiState.update {
            it.copy(
                isPreviewActive = false,
                statusMessage = "[${DiagnosticFailureCode.PERMISSION_DENIED.name}] $message"
            )
        }
    }

    fun onPreviewError(message: String) {
        lastFailureCode = DiagnosticFailureCode.HARDWARE_BUSY
        lastFailureDetail = message
        val currentStep = _uiState.value.selectedStep
        _uiState.update { state ->
            val formattedMessage = "[${DiagnosticFailureCode.HARDWARE_BUSY.name}] $message"
            when (currentStep) {
                CameraSubTestType.FRONT_CAMERA -> state.copy(
                    isPreviewActive = false,
                    frontCameraStatus = CameraSubTestStatus.FAILED,
                    frontCameraDetail = CameraDetailText.Resource(R.string.camera_preview_front_error),
                    statusMessage = formattedMessage
                )
                else -> state.copy(
                    isPreviewActive = false,
                    rearCameraStatus = CameraSubTestStatus.FAILED,
                    rearCameraDetail = CameraDetailText.Resource(R.string.camera_preview_rear_error),
                    statusMessage = formattedMessage
                )
            }
        }
    }

    fun toggleFlashlight() {
        val nextTorchState = !_uiState.value.isTorchOn
        hardwareJob?.cancel()
        hardwareJob = viewModelScope.launch {
            try {
                val outcome = cameraController.setFlashlightEnabledOutcome(nextTorchState)
                val flashId = outcome.value
                if (outcome.isSuccess && flashId != null) {
                    clearFailure()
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
                } else {
                    val fallbackMsg = outcome.detail
                        ?: stringProvider.getString(R.string.camera_torch_error_msg)
                    lastFailureCode = outcome.code
                    lastFailureDetail = fallbackMsg
                    _uiState.update {
                        it.copy(
                            isTorchOn = false,
                            flashlightStatus = CameraSubTestStatus.FAILED,
                            flashlightDetail = CameraDetailText.Resource(R.string.camera_torch_error_detail),
                            statusMessage = "[${outcome.code.name}] $fallbackMsg"
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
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
        hardwareJob?.cancel()
        hardwareJob = null
        clearFailure()
        viewModelScope.launch {
            withContext(NonCancellable) {
                cameraController.turnOffFlashlightSilently()
            }
        }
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
        hardwareJob?.cancel()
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
        val details = buildMap {
            put("camara_trasera", current.rearCameraStatus.name)
            put("camara_frontal", current.frontCameraStatus.name)
            put("enfoque", current.autofocusStatus.name)
            put("flash", current.flashlightStatus.name)
            if (lastFailureCode != DiagnosticFailureCode.NONE) {
                put("failure_code", lastFailureCode.name)
                lastFailureDetail?.takeIf { it.isNotBlank() }?.let { put("failure_detail", it) }
            }
        }

        viewModelScope.launch {
            withContext(NonCancellable) {
                cameraController.turnOffFlashlightSilently()
            }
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

    private fun recordFailure(
        code: DiagnosticFailureCode,
        detail: String?,
        message: String
    ) {
        lastFailureCode = code
        lastFailureDetail = detail
        _uiState.update {
            it.copy(
                isPreviewActive = false,
                statusMessage = message
            )
        }
    }

    private fun clearFailure() {
        lastFailureCode = DiagnosticFailureCode.NONE
        lastFailureDetail = null
    }

    @SuppressLint("EmptySuperCall")
    override fun onCleared() {
        hardwareJob?.cancel()
        cameraController.turnOffFlashlightSilently()
        super.onCleared()
    }
}
