package com.manegow.hardwaretester.feature.cameras

import androidx.annotation.StringRes
import com.manegow.hardwaretester.R

enum class CameraSubTestType(
    @StringRes val titleRes: Int,
    @StringRes val stepHintRes: Int,
    @StringRes val guideInstructionRes: Int
) {
    REAR_CAMERA(
        titleRes = R.string.camera_subtest_rear_title,
        stepHintRes = R.string.camera_subtest_rear_step,
        guideInstructionRes = R.string.camera_subtest_rear_guide
    ),
    FRONT_CAMERA(
        titleRes = R.string.camera_subtest_front_title,
        stepHintRes = R.string.camera_subtest_front_step,
        guideInstructionRes = R.string.camera_subtest_front_guide
    ),
    AUTOFOCUS(
        titleRes = R.string.camera_subtest_autofocus_title,
        stepHintRes = R.string.camera_subtest_autofocus_step,
        guideInstructionRes = R.string.camera_subtest_autofocus_guide
    ),
    FLASHLIGHT(
        titleRes = R.string.camera_subtest_flashlight_title,
        stepHintRes = R.string.camera_subtest_flashlight_step,
        guideInstructionRes = R.string.camera_subtest_flashlight_guide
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

data class CameraInspectionReport(
    val hasAnyCameraFeature: Boolean,
    val cameras: List<DetectedCameraInfo>,
    val rearCount: Int,
    val frontCount: Int,
    val auxCount: Int,
    val supportsAutofocus: Boolean,
    val flashCameraId: String?
)
