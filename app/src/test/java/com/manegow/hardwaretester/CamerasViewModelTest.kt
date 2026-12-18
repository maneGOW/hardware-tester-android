package com.manegow.hardwaretester

import android.hardware.camera2.CameraCharacteristics
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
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

    var flashlightResult: Result<String> = Result.success("0")
    val torchStatesHistory = mutableListOf<Boolean>()
    var silentTurnOffCount: Int = 0

    override fun inspectCameras(): CameraInspectionReport = report

    override fun setFlashlightEnabled(enabled: Boolean): Result<String> {
        torchStatesHistory.add(enabled)
        return flashlightResult
    }

    override fun turnOffFlashlightSilently() {
        silentTurnOffCount++
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CamerasViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var fakeCameraController: FakeCameraHardwareController
    private lateinit var repository: DiagnosticSessionRepository
    private lateinit var viewModel: CamerasViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        fakeCameraController = FakeCameraHardwareController()
        repository = DiagnosticSessionRepository()
        viewModel = CamerasViewModel(fakeCameraController, repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `startGuidedTestForStep en camara trasera activa vista previa y reporta disponibilidad`() {
        viewModel.startGuidedTestForStep(CameraSubTestType.REAR_CAMERA)

        val state = viewModel.uiState.value
        assertEquals(CameraSubTestType.REAR_CAMERA, state.selectedStep)
        assertEquals(CameraCharacteristics.LENS_FACING_BACK, state.activeLensFacing)
        assertTrue(state.isPreviewActive)
        assertTrue(state.rearCameraDetail.contains("1 cámara(s) trasera(s)"))
    }

    @Test
    fun `startGuidedTestForStep en enfoque distingue enfoque automatico de foco fijo`() {
        viewModel.startGuidedTestForStep(CameraSubTestType.AUTOFOCUS)
        assertTrue(viewModel.uiState.value.autofocusDetail.contains("Enfoque automático soportado"))

        fakeCameraController.report = fakeCameraController.report.copy(supportsAutofocus = false)
        viewModel.startGuidedTestForStep(CameraSubTestType.AUTOFOCUS)
        assertTrue(viewModel.uiState.value.autofocusDetail.contains("Foco fijo"))
    }

    @Test
    fun `toggleFlashlight enciende y apaga linterna y maneja error si falla`() {
        viewModel.selectStep(CameraSubTestType.FLASHLIGHT)
        viewModel.toggleFlashlight()

        assertTrue(viewModel.uiState.value.isTorchOn)
        assertEquals(CameraSubTestStatus.PASSED, viewModel.uiState.value.flashlightStatus)
        assertEquals(listOf(true), fakeCameraController.torchStatesHistory)

        viewModel.toggleFlashlight()
        assertFalse(viewModel.uiState.value.isTorchOn)
        assertEquals(listOf(true, false), fakeCameraController.torchStatesHistory)

        fakeCameraController.flashlightResult = Result.failure(IllegalStateException("Sin linterna"))
        viewModel.toggleFlashlight()
        assertFalse(viewModel.uiState.value.isTorchOn)
        assertEquals(CameraSubTestStatus.FAILED, viewModel.uiState.value.flashlightStatus)
    }

    @Test
    fun `onPermissionDenied muestra mensaje sin marcar falla de hardware`() {
        viewModel.onPermissionDenied("Permiso de cámara denegado")

        val state = viewModel.uiState.value
        assertFalse(state.isPreviewActive)
        assertEquals("Permiso de cámara denegado", state.statusMessage)
        assertEquals(CameraSubTestStatus.PENDING, state.rearCameraStatus)
        assertEquals(CameraSubTestStatus.PENDING, state.frontCameraStatus)
    }

    @Test
    fun `overrideSubTestStatus y resetAllTests actualizan y limpian el estado`() {
        viewModel.overrideSubTestStatus(
            CameraSubTestType.REAR_CAMERA,
            CameraSubTestStatus.PASSED
        )
        assertEquals(CameraSubTestStatus.PASSED, viewModel.uiState.value.rearCameraStatus)
        assertEquals(1, viewModel.uiState.value.passedCount)

        viewModel.resetAllTests()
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
