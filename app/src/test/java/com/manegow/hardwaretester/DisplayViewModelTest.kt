package com.manegow.hardwaretester

import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.feature.display.ActiveDisplayRunner
import com.manegow.hardwaretester.feature.display.DisplaySubTestType
import com.manegow.hardwaretester.feature.display.DisplayTouchConfig
import com.manegow.hardwaretester.feature.display.DisplayViewModel
import com.manegow.hardwaretester.feature.display.SolidColorStep
import com.manegow.hardwaretester.feature.display.SubTestStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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

@OptIn(ExperimentalCoroutinesApi::class)
class DisplayViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val testConfig = DisplayTouchConfig()
    private lateinit var repository: DiagnosticSessionRepository
    private lateinit var viewModel: DisplayViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = DiagnosticSessionRepository()
        viewModel = DisplayViewModel(
            sessionRepository = repository,
            stringProvider = FakeStringProvider(),
            config = testConfig
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `openSolidColorRunner y nextSolidColor avanzan hasta el ultimo color y cierran con closeRunner`() {
        viewModel.openSolidColorRunner()
        assertEquals(ActiveDisplayRunner.SOLID_COLORS, viewModel.uiState.value.activeRunner)
        assertEquals(0, viewModel.uiState.value.solidColorIndex)
        assertEquals(1, viewModel.uiState.value.visitedSolidColors.size)

        repeat(SolidColorStep.entries.size - 1) {
            viewModel.nextSolidColor()
        }
        assertTrue(viewModel.uiState.value.isLastSolidColor)
        assertEquals(SolidColorStep.entries.size, viewModel.uiState.value.visitedSolidColors.size)
        assertEquals(ActiveDisplayRunner.SOLID_COLORS, viewModel.uiState.value.activeRunner)

        // Llamar nextSolidColor() en el último paso mantiene el último color sin salirse de golpe
        viewModel.nextSolidColor()
        assertEquals(SolidColorStep.entries.lastIndex, viewModel.uiState.value.solidColorIndex)
        assertEquals(ActiveDisplayRunner.SOLID_COLORS, viewModel.uiState.value.activeRunner)

        viewModel.closeRunner()
        assertEquals(ActiveDisplayRunner.NONE, viewModel.uiState.value.activeRunner)
    }

    @Test
    fun `markTouchCell ignora indices fuera de rango y duplicados`() {
        val total = viewModel.uiState.value.config.totalCells
        viewModel.openTouchGridRunner()

        viewModel.markTouchCell(-1)
        viewModel.markTouchCell(total)
        viewModel.markTouchCell(0)
        viewModel.markTouchCell(0)
        viewModel.markTouchCell(1)

        assertEquals(setOf(0, 1), viewModel.uiState.value.touchedCellIndices)
    }

    @Test
    fun `onActivePointersChanged conserva solo el maximo de toques simultaneos`() {
        viewModel.openMultiTouchRunner()

        viewModel.onActivePointersChanged(0)
        viewModel.onActivePointersChanged(3)
        viewModel.onActivePointersChanged(2)
        viewModel.onActivePointersChanged(5)

        assertEquals(5, viewModel.uiState.value.maxSimultaneousTouches)
    }

    @Test
    fun `runners de tasa de refresco barrido y patron actualizan su estado`() {
        viewModel.openRefreshRateRunner()
        viewModel.onRefreshSample(hz = 120, samples = 24)
        assertEquals(120, viewModel.uiState.value.measuredHz)
        assertEquals(24, viewModel.uiState.value.refreshSampleCount)

        viewModel.openSweepRunner()
        assertFalse(viewModel.uiState.value.sweepCompleted)
        viewModel.onSweepCompleted()
        assertTrue(viewModel.uiState.value.sweepCompleted)

        viewModel.openCheckerboardRunner()
        assertEquals(ActiveDisplayRunner.CHECKERBOARD, viewModel.uiState.value.activeRunner)
        assertFalse(viewModel.uiState.value.checkerboardInspected)

        viewModel.completeCheckerboardInspection()
        assertTrue(viewModel.uiState.value.checkerboardInspected)
        assertEquals(ActiveDisplayRunner.NONE, viewModel.uiState.value.activeRunner)
    }

    @Test
    fun `markSubTestFailed marca falla manual y cierra el runner`() {
        viewModel.openTouchGridRunner()
        viewModel.markSubTestFailed(DisplaySubTestType.TOUCH_GRID)

        assertEquals(ActiveDisplayRunner.NONE, viewModel.uiState.value.activeRunner)
        assertEquals(
            SubTestStatus.FAILED,
            viewModel.uiState.value.manualOverrides[DisplaySubTestType.TOUCH_GRID]
        )
    }

    @Test
    fun `resetAllTests limpia subpruebas y overrides manuales`() {
        viewModel.openTouchGridRunner()
        viewModel.markTouchCell(2)
        viewModel.markSubTestFailed(DisplaySubTestType.TOUCH_GRID)
        viewModel.onSweepCompleted()

        viewModel.resetAllTests()

        val state = viewModel.uiState.value
        assertEquals(ActiveDisplayRunner.NONE, state.activeRunner)
        assertEquals(0, state.solidColorIndex)
        assertTrue(state.visitedSolidColors.isEmpty())
        assertTrue(state.touchedCellIndices.isEmpty())
        assertEquals(0, state.maxSimultaneousTouches)
        assertEquals(0, state.measuredHz)
        assertFalse(state.sweepCompleted)
        assertFalse(state.checkerboardInspected)
        assertTrue(state.manualOverrides.isEmpty())
    }

    @Test
    fun `markModuleResult guarda resultado y detalles en DiagnosticSessionRepository`() = runTest {
        viewModel.openRefreshRateRunner()
        viewModel.onRefreshSample(hz = 90, samples = 15)
        viewModel.markModuleResult(TestStatus.PASSED)
        advanceUntilIdle()

        val saved = repository.results.first()[HardwareModule.DISPLAY]
        val hzDetail = saved?.details?.get("hz")
        assertEquals(TestStatus.PASSED, saved?.status)
        assertNotNull(hzDetail)
        assertTrue(
            "Se esperaba que hz incluyera 90, pero fue: $hzDetail",
            hzDetail!!.contains("90")
        )
        assertEquals(TestStatus.PASSED, viewModel.uiState.value.lastRecordedStatus)
    }
}
