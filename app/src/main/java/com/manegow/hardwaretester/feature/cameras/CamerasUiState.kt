package com.manegow.hardwaretester.feature.cameras

import android.hardware.camera2.CameraCharacteristics
import com.manegow.hardwaretester.core.model.HardwareTestState
import com.manegow.hardwaretester.core.model.TestStatus

data class CamerasUiState(
    val selectedStep: CameraSubTestType = CameraSubTestType.REAR_CAMERA,
    val detectedCameras: List<DetectedCameraInfo> = emptyList(),
    val activeCameraId: String? = null,
    val rearCameraStatus: CameraSubTestStatus = CameraSubTestStatus.PENDING,
    val rearCameraDetail: String = "Sin comprobar",
    val frontCameraStatus: CameraSubTestStatus = CameraSubTestStatus.PENDING,
    val frontCameraDetail: String = "Sin comprobar",
    val autofocusStatus: CameraSubTestStatus = CameraSubTestStatus.PENDING,
    val autofocusDetail: String = "Sin comprobar",
    val flashlightStatus: CameraSubTestStatus = CameraSubTestStatus.PENDING,
    val flashlightDetail: String = "Sin comprobar",
    val isPreviewActive: Boolean = false,
    val activeLensFacing: Int = CameraCharacteristics.LENS_FACING_BACK,
    val isTorchOn: Boolean = false,
    val isScanning: Boolean = false,
    val statusMessage: String? = null,
    val lastRecordedStatus: TestStatus = TestStatus.UNTESTED
) {
    val resolvedItems: List<CameraSubTestItem>
        get() = listOf(
            CameraSubTestItem(CameraSubTestType.REAR_CAMERA, rearCameraStatus, rearCameraDetail),
            CameraSubTestItem(CameraSubTestType.FRONT_CAMERA, frontCameraStatus, frontCameraDetail),
            CameraSubTestItem(CameraSubTestType.AUTOFOCUS, autofocusStatus, autofocusDetail),
            CameraSubTestItem(CameraSubTestType.FLASHLIGHT, flashlightStatus, flashlightDetail)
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
