package com.manegow.hardwaretester.feature.cameras

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.model.DiagnosticFailureCode
import com.manegow.hardwaretester.core.model.DiagnosticOutcome
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

interface CameraHardwareController {
    fun inspectCameras(): CameraInspectionReport
    fun setFlashlightEnabled(enabled: Boolean): Result<String>
    fun turnOffFlashlightSilently()

    suspend fun inspectCamerasWithTimeout(timeoutMs: Long = 3_000L): DiagnosticOutcome<CameraInspectionReport>
    suspend fun setFlashlightEnabledOutcome(
        enabled: Boolean,
        timeoutMs: Long = 2_000L
    ): DiagnosticOutcome<String>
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
                CameraCharacteristics.LENS_FACING_BACK -> context.getString(R.string.camera_lens_back)
                CameraCharacteristics.LENS_FACING_FRONT -> context.getString(R.string.camera_lens_front)
                CameraCharacteristics.LENS_FACING_EXTERNAL -> context.getString(R.string.camera_lens_external)
                else -> context.getString(R.string.camera_lens_generic)
            }

            DetectedCameraInfo(
                id = id,
                label = context.getString(R.string.camera_label_format, baseLabel, index, id),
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
        val outcome = setFlashlightEnabledBlocking(enabled)
        return if (outcome.isSuccess && outcome.value != null) {
            Result.success(outcome.value)
        } else {
            Result.failure(
                IllegalStateException(
                    outcome.detail ?: context.getString(R.string.camera_torch_error_msg)
                )
            )
        }
    }

    override fun turnOffFlashlightSilently() {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return
        val flashId = runCatching { inspectCameras().flashCameraId }.getOrNull() ?: return
        runCatching { cameraManager.setTorchMode(flashId, false) }
    }

    override suspend fun inspectCamerasWithTimeout(
        timeoutMs: Long
    ): DiagnosticOutcome<CameraInspectionReport> {
        return try {
            val report = withTimeoutOrNull(timeoutMs.milliseconds) {
                withContext(Dispatchers.IO) {
                    inspectCameras()
                }
            }
            if (report == null) {
                DiagnosticOutcome(
                    code = DiagnosticFailureCode.TIMEOUT,
                    detail = "Camera inspection exceeded ${timeoutMs}ms"
                )
            } else if (!report.hasAnyCameraFeature) {
                DiagnosticOutcome(
                    value = report,
                    code = DiagnosticFailureCode.HARDWARE_UNSUPPORTED,
                    detail = context.getString(R.string.camera_no_hardware)
                )
            } else {
                DiagnosticOutcome(value = report)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            DiagnosticOutcome(code = DiagnosticFailureCode.PERMISSION_DENIED, detail = e.message)
        } catch (e: Exception) {
            DiagnosticOutcome(code = DiagnosticFailureCode.UNKNOWN, detail = e.message)
        }
    }

    override suspend fun setFlashlightEnabledOutcome(
        enabled: Boolean,
        timeoutMs: Long
    ): DiagnosticOutcome<String> {
        return try {
            val outcome = withTimeoutOrNull(timeoutMs.milliseconds) {
                withContext(Dispatchers.IO) {
                    setFlashlightEnabledBlocking(enabled)
                }
            }
            outcome ?: DiagnosticOutcome(
                code = DiagnosticFailureCode.TIMEOUT,
                detail = "Torch operation exceeded ${timeoutMs}ms"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DiagnosticOutcome(code = DiagnosticFailureCode.UNKNOWN, detail = e.message)
        }
    }

    private fun setFlashlightEnabledBlocking(enabled: Boolean): DiagnosticOutcome<String> {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return DiagnosticOutcome(
                code = DiagnosticFailureCode.HARDWARE_UNSUPPORTED,
                detail = context.getString(R.string.camera_service_unavailable)
            )
        val flashId = inspectCameras().flashCameraId
            ?: return DiagnosticOutcome(
                code = DiagnosticFailureCode.HARDWARE_UNSUPPORTED,
                detail = context.getString(R.string.camera_flash_unavailable)
            )

        return try {
            cameraManager.setTorchMode(flashId, enabled)
            DiagnosticOutcome(value = flashId)
        } catch (e: SecurityException) {
            DiagnosticOutcome(code = DiagnosticFailureCode.PERMISSION_DENIED, detail = e.message)
        } catch (e: CameraAccessException) {
            DiagnosticOutcome(code = DiagnosticFailureCode.HARDWARE_BUSY, detail = e.message)
        } catch (e: IllegalStateException) {
            DiagnosticOutcome(code = DiagnosticFailureCode.HARDWARE_BUSY, detail = e.message)
        } catch (e: Exception) {
            DiagnosticOutcome(code = DiagnosticFailureCode.UNKNOWN, detail = e.message)
        }
    }
}
