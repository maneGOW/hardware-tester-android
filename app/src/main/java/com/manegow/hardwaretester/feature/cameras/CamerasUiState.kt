package com.manegow.hardwaretester.feature.cameras

import android.hardware.camera2.CameraCharacteristics
import androidx.annotation.StringRes
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.model.HardwareTestState
import com.manegow.hardwaretester.core.model.TestStatus

sealed interface CameraDetailText {
    data class Resource(
        @StringRes val resId: Int,
        val args: List<Any> = emptyList()
    ) : CameraDetailText

    data class Literal(val value: String) : CameraDetailText
}

data class CamerasUiState(
    val selectedStep: CameraSubTestType = CameraSubTestType.REAR_CAMERA,
    val detectedCameras: List<DetectedCameraInfo> = emptyList(),
    val activeCameraId: String? = null,
    val rearCameraStatus: CameraSubTestStatus = CameraSubTestStatus.PENDING,
    val rearCameraDetail: CameraDetailText = CameraDetailText.Resource(R.string.common_unchecked),
    val frontCameraStatus: CameraSubTestStatus = CameraSubTestStatus.PENDING,
    val frontCameraDetail: CameraDetailText = CameraDetailText.Resource(R.string.common_unchecked),
    val autofocusStatus: CameraSubTestStatus = CameraSubTestStatus.PENDING,
    val autofocusDetail: CameraDetailText = CameraDetailText.Resource(R.string.common_unchecked),
    val flashlightStatus: CameraSubTestStatus = CameraSubTestStatus.PENDING,
    val flashlightDetail: CameraDetailText = CameraDetailText.Resource(R.string.common_unchecked),
    val isPreviewActive: Boolean = false,
    val activeLensFacing: Int = CameraCharacteristics.LENS_FACING_BACK,
    val isTorchOn: Boolean = false,
    val isScanning: Boolean = false,
    val statusMessage: String? = null,
    val lastRecordedStatus: TestStatus = TestStatus.UNTESTED
) {
    val resolvedItems: List<CameraSubTestItem>
        get() = listOf(
            CameraSubTestItem(CameraSubTestType.REAR_CAMERA, rearCameraStatus, ""),
            CameraSubTestItem(CameraSubTestType.FRONT_CAMERA, frontCameraStatus, ""),
            CameraSubTestItem(CameraSubTestType.AUTOFOCUS, autofocusStatus, ""),
            CameraSubTestItem(CameraSubTestType.FLASHLIGHT, flashlightStatus, "")
        )

    val resolvedDetails: Map<CameraSubTestType, CameraDetailText>
        get() = mapOf(
            CameraSubTestType.REAR_CAMERA to rearCameraDetail,
            CameraSubTestType.FRONT_CAMERA to frontCameraDetail,
            CameraSubTestType.AUTOFOCUS to autofocusDetail,
            CameraSubTestType.FLASHLIGHT to flashlightDetail
        )

    val currentItem: CameraSubTestItem
        get() = resolvedItems.first { it.type == selectedStep }

    val passedCount: Int
        get() = resolvedItems.count { it.status == CameraSubTestStatus.PASSED }

    val failedCount: Int
        get() = resolvedItems.count { it.status == CameraSubTestStatus.FAILED }

    val moduleTestState: HardwareTestState
        get() = when {
            isPreviewActive || isTorchOn -> HardwareTestState.RUNNING
            lastRecordedStatus == TestStatus.PASSED -> HardwareTestState.PASSED
            lastRecordedStatus == TestStatus.FAILED -> HardwareTestState.FAILED
            failedCount > 0 || passedCount > 0 -> HardwareTestState.RUNNING
            else -> HardwareTestState.IDLE
        }
}
