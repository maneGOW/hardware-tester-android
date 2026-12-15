package com.manegow.hardwaretester

import android.content.Context
import android.content.pm.PackageManager
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.feature.cameras.CameraSubTestStatus
import com.manegow.hardwaretester.feature.cameras.CameraSubTestType
import com.manegow.hardwaretester.feature.cameras.CamerasViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CamerasViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var packageManager: PackageManager
    private lateinit var repository: DiagnosticSessionRepository
    private lateinit var viewModel: CamerasViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        context = mockk(relaxed = true)
        packageManager = mockk(relaxed = true)
        every { context.packageManager } returns packageManager
        every { packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) } returns false

        repository = DiagnosticSessionRepository()
        viewModel = CamerasViewModel(context, repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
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
    }
}
