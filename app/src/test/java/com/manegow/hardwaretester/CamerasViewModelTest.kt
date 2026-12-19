package com.manegow.hardwaretester

import android.hardware.camera2.CameraCharacteristics
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.DiagnosticFailureCode
import com.manegow.hardwaretester.core.model.DiagnosticOutcome
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.feature.cameras.CameraHardwareController
import com.manegow.hardwaretester.feature.cameras.CameraInspectionReport
import com.manegow.hardwaretester.feature.cameras.CameraSubTestStatus
import com.manegow.hardwaretester.feature.cameras.CameraSubTestType
import com.manegow.hardwaretester.feature.cameras.CamerasViewModel
import com.manegow.hardwaretester.feature.cameras.DetectedCameraInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeCameraHardwareController : CameraHardwareController {
    var report: CameraInspectionReport = CameraInspectionReport(
        hasAnyCameraFeature = true,
        cameras = listOf(
            DetectedCameraInfo(
                id = "0",
                label = "Trasera #0 (ID 0)",
                lensFacing = CameraCharacteristics.LENS_FACING_BACK,
                hasFlash = true,
                supportsAutofocus = true
            ),
            DetectedCameraInfo(
                id = "1",
                label = "Frontal / IR #1 (ID 1)",
                lensFacing = CameraCharacteristics.LENS_FACING_FRONT,
                hasFlash = false,
                supportsAutofocus = false
            )
        ),
        rearCount = 1,
        frontCount = 1,
        auxCount = 0,
        supportsAutofocus = true,
        flashCameraId = "0"
    )

    var inspectionOutcome: DiagnosticOutcome<CameraInspectionReport>? = null
    var flashlightOutcome: DiagnosticOutcome<String> = DiagnosticOutcome(value = "0")
    val torchStatesHistory = mutableListOf<Boolean>()
    var silentTurnOffCount: Int = 0

    override fun inspectCameras(): CameraInspectionReport = report

    override fun setFlashlightEnabled(enabled: Boolean): Result<String> {
        torchStatesHistory.add(enabled)
        return if (flashlightOutcome.isSuccess && flashlightOutcome.value != null) {
            Result.success(flashlightOutcome.value!!)
        } else {
            Result.failure(IllegalStateException(flashlightOutcome.detail ?: "Sin linterna"))
        }
    }

    override fun turnOffFlashlightSilently() {
        silentTurnOffCount++
    }

    override suspend fun inspectCamerasWithTimeout(
        timeoutMs: Long
    ): DiagnosticOutcome<CameraInspectionReport> =
        inspectionOutcome ?: DiagnosticOutcome(value = report)

    override suspend fun setFlashlightEnabledOutcome(
        enabled: Boolean,
        timeoutMs: Long
    ): DiagnosticOutcome<String> {
        torchStatesHistory.add(enabled)
        return flashlightOutcome
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CamerasViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var fakeCameraController: FakeCameraHardwareController
    private lateinit var repository: DiagnosticSessionRepository
    private lateinit var stringProvider: FakeStringProvider
    private lateinit var viewModel: CamerasViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        fakeCameraController = FakeCameraHardwareController()
        repository = DiagnosticSessionRepository()
        stringProvider = FakeStringProvider()
        viewModel = CamerasViewModel(fakeCameraController, repository, stringProvider)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `startGuidedTestForStep en camara trasera activa vista previa y reporta disponibilidad`() =
        runTest(dispatcher) {
            viewModel.startGuidedTestForStep(CameraSubTestType.REAR_CAMERA)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(CameraSubTestType.REAR_CAMERA, state.selectedStep)
            assertEquals(CameraCharacteristics.LENS_FACING_BACK, state.activeLensFacing)
            assertTrue(state.isPreviewActive)
            assertNotNull(state.rearCameraDetail)
        }

    @Test
    fun `startGuidedTestForStep en enfoque actualiza detalle al cambiar soporte`() =
        runTest(dispatcher) {
            viewModel.startGuidedTestForStep(CameraSubTestType.AUTOFOCUS)
            advanceUntilIdle()
            val withAf = viewModel.uiState.value.autofocusDetail
            assertNotNull(withAf)

            fakeCameraController.report = fakeCameraController.report.copy(supportsAutofocus = false)
            viewModel.startGuidedTestForStep(CameraSubTestType.AUTOFOCUS)
            advanceUntilIdle()
            val fixedFocus = viewModel.uiState.value.autofocusDetail
            assertNotNull(fixedFocus)
            assertTrue(withAf != fixedFocus)
        }


    @Test
    fun `toggleFlashlight enciende y apaga linterna y registra HARDWARE_BUSY si falla`() =
        runTest(dispatcher) {
            viewModel.selectStep(CameraSubTestType.FLASHLIGHT)
            viewModel.toggleFlashlight()
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.isTorchOn)
            assertEquals(CameraSubTestStatus.PASSED, viewModel.uiState.value.flashlightStatus)
            assertEquals(listOf(true), fakeCameraController.torchStatesHistory)

            fakeCameraController.flashlightOutcome = DiagnosticOutcome(
                code = DiagnosticFailureCode.HARDWARE_BUSY,
                detail = "Camera HAL in use"
            )
            viewModel.toggleFlashlight()
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isTorchOn)
            assertEquals(CameraSubTestStatus.FAILED, viewModel.uiState.value.flashlightStatus)
            assertNotNull(viewModel.uiState.value.statusMessage)

            viewModel.markModuleResult(TestStatus.FAILED)
            advanceUntilIdle()

            val saved = repository.results.value[HardwareModule.CAMERAS]
            assertEquals(TestStatus.FAILED, saved?.status)
            assertEquals(DiagnosticFailureCode.HARDWARE_BUSY.name, saved?.details?.get("failure_code"))
        }

    @Test
    fun `onPermissionDenied muestra mensaje sin marcar falla de hardware`() {
        viewModel.onPermissionDenied("Permiso de cámara denegado")

        val state = viewModel.uiState.value
        assertFalse(state.isPreviewActive)
        assertTrue(state.statusMessage?.contains("Permiso de cámara denegado") == true)
        assertEquals(CameraSubTestStatus.PENDING, state.rearCameraStatus)
        assertEquals(CameraSubTestStatus.PENDING, state.frontCameraStatus)
    }

    @Test
    fun `overrideSubTestStatus y resetAllTests actualizan y limpian el estado`() = runTest(dispatcher) {
        viewModel.overrideSubTestStatus(CameraSubTestType.REAR_CAMERA, CameraSubTestStatus.PASSED)
        assertEquals(CameraSubTestStatus.PASSED, viewModel.uiState.value.rearCameraStatus)
        assertEquals(1, viewModel.uiState.value.passedCount)

        viewModel.resetAllTests()
        advanceUntilIdle()

        assertEquals(1, fakeCameraController.silentTurnOffCount)
        assertEquals(CameraSubTestStatus.PENDING, viewModel.uiState.value.rearCameraStatus)
        assertEquals(0, viewModel.uiState.value.passedCount)
    }

    @Test
    fun `markModuleResult persiste estado y detalles en sessionRepository`() = runTest(dispatcher) {
        viewModel.overrideSubTestStatus(CameraSubTestType.REAR_CAMERA, CameraSubTestStatus.PASSED)
        viewModel.overrideSubTestStatus(CameraSubTestType.FLASHLIGHT, CameraSubTestStatus.FAILED)

        viewModel.markModuleResult(TestStatus.FAILED)
        advanceUntilIdle()

        val saved = repository.results.value[HardwareModule.CAMERAS]
        assertEquals(TestStatus.FAILED, saved?.status)
        assertEquals(TestStatus.FAILED, viewModel.uiState.value.lastRecordedStatus)
        assertEquals("PASSED", saved?.details?.get("camara_trasera"))
        assertEquals("FAILED", saved?.details?.get("flash"))
        assertEquals(1, fakeCameraController.silentTurnOffCount)
    }
}
