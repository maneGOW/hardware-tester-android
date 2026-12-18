package com.manegow.hardwaretester.feature.cameras

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

interface CameraHardwareController {
    fun inspectCameras(): CameraInspectionReport
    fun setFlashlightEnabled(enabled: Boolean): Result<String>
    fun turnOffFlashlightSilently()
}

class AndroidCameraHardwareController @Inject constructor(
    @ApplicationContext private val context: Context
) : CameraHardwareController {

    override fun inspectCameras(): CameraInspectionReport {
        val hasFeature = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

        if (!hasFeature || cameraManager == null) {
            return CameraInspectionReport(
                hasAnyCameraFeature = hasFeature,
                cameras = emptyList(),
                rearCount = 0,
                frontCount = 0,
                auxCount = 0,
                supportsAutofocus = false,
                flashCameraId = null
            )
        }

        val ids = runCatching { cameraManager.cameraIdList }.getOrDefault(emptyArray())
        val cameras = ids.mapIndexedNotNull { index, id ->
            val chars = runCatching { cameraManager.getCameraCharacteristics(id) }.getOrNull()
                ?: return@mapIndexedNotNull null
            val facing = chars.get(CameraCharacteristics.LENS_FACING)
                ?: CameraCharacteristics.LENS_FACING_BACK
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
        val supportsAf = cameras.any { it.supportsAutofocus }
        val flashId = cameras.firstOrNull { it.hasFlash }?.id

        return CameraInspectionReport(
            hasAnyCameraFeature = true,
            cameras = cameras,
            rearCount = rearCount,
            frontCount = frontCount,
            auxCount = auxCount,
            supportsAutofocus = supportsAf,
            flashCameraId = flashId
        )
    }

    override fun setFlashlightEnabled(enabled: Boolean): Result<String> {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return Result.failure(IllegalStateException("Servicio de cámara no disponible"))
        val flashId = inspectCameras().flashCameraId
            ?: return Result.failure(IllegalStateException("Sin flash/linterna disponible"))

        return runCatching {
            cameraManager.setTorchMode(flashId, enabled)
            flashId
        }
    }

    override fun turnOffFlashlightSilently() {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return
        val flashId = inspectCameras().flashCameraId ?: return
        runCatching { cameraManager.setTorchMode(flashId, false) }
    }
}
