package com.manegow.hardwaretester

import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.HardwareTestState
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.feature.battery.BatteryErrorReason
import com.manegow.hardwaretester.feature.battery.BatteryReader
import com.manegow.hardwaretester.feature.battery.BatteryReading
import com.manegow.hardwaretester.feature.battery.BatteryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeBatteryReader(
    private val stream: Flow<BatteryReading> = flowOf(),
    var fallbackReading: BatteryReading? = null,
    var refreshReading: BatteryReading? = null
) : BatteryReader {
    override fun observeBattery(): Flow<BatteryReading> = stream

    override suspend fun readBattery(): BatteryReading? {
        return refreshReading ?: fallbackReading
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class BatteryViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: DiagnosticSessionRepository

    private val sampleReading = BatteryReading(
        levelPercent = 78,
        voltageVolts = 4.05f,
        temperatureCelsius = 30.2f,
        isCharging = false,
        statusLabel = "Descargando",
        healthLabel = "Buena"
    )

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        repository = DiagnosticSessionRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial observation populates reading and sets RUNNING state`() = runTest(dispatcher) {
        val reader = FakeBatteryReader(stream = flowOf(sampleReading))

        val viewModel = BatteryViewModel(reader, repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isInitialLoading)
        assertEquals(HardwareTestState.RUNNING, state.testState)
        assertEquals(sampleReading, state.reading)
        assertNull(state.errorReason)
    }

    @Test
    fun `low battery while charging updates reading cleanly`() = runTest(dispatcher) {
        val lowCharging = sampleReading.copy(
            levelPercent = 12,
            voltageVolts = 3.72f,
            isCharging = true,
            statusLabel = "Cargando"
        )
        val reader = FakeBatteryReader(stream = flowOf(lowCharging))

        val viewModel = BatteryViewModel(reader, repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(12, state.reading?.levelPercent)
        assertTrue(state.reading?.isCharging == true)
        assertEquals(HardwareTestState.RUNNING, state.testState)
    }

    @Test
    fun `markResult PASSED updates testState, session status and repository`() = runTest(dispatcher) {
        val reader = FakeBatteryReader(stream = flowOf(sampleReading))

        val viewModel = BatteryViewModel(reader, repository)
        advanceUntilIdle()

        viewModel.markResult(TestStatus.PASSED)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(HardwareTestState.PASSED, state.testState)
        assertEquals(TestStatus.PASSED, state.lastRecordedStatus)
        assertEquals(
            TestStatus.PASSED,
            repository.results.value[HardwareModule.BATTERY]?.status
        )
    }

    @Test
    fun `refreshReading keeps existing reading when updated`() = runTest(dispatcher) {
        val updatedReading = sampleReading.copy(levelPercent = 80, voltageVolts = 4.10f)
        val reader = FakeBatteryReader(
            stream = flowOf(sampleReading),
            refreshReading = updatedReading
        )

        val viewModel = BatteryViewModel(reader, repository)
        advanceUntilIdle()

        viewModel.refreshReading()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isRefreshing)
        assertNotNull(state.reading)
        assertEquals(80, state.reading?.levelPercent)
        assertEquals(4.10f, state.reading?.voltageVolts)
    }

    @Test
    fun `when initial read fails without reading sets UNSUPPORTED state`() = runTest(dispatcher) {
        val failingFlow = flow<BatteryReading> {
            throw IllegalStateException("No battery sensor")
        }
        val reader = FakeBatteryReader(stream = failingFlow, fallbackReading = null)

        val viewModel = BatteryViewModel(reader, repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isInitialLoading)
        assertNull(state.reading)
        assertEquals(HardwareTestState.UNSUPPORTED, state.testState)
        assertEquals(BatteryErrorReason.OBSERVATION_INTERRUPTED, state.errorReason)
    }

    @Test
    fun `when stream drops but fallback read succeeds keeps reading`() = runTest(dispatcher) {
        val shared = MutableSharedFlow<BatteryReading>()
        val failingThenComplete = flow {
            emit(sampleReading)
            throw IllegalStateException("Stream closed")
        }
        val reader = FakeBatteryReader(
            stream = failingThenComplete,
            fallbackReading = sampleReading.copy(levelPercent = 75)
        )
        val s = shared

        val viewModel = BatteryViewModel(reader, repository)
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.reading)
        assertEquals(BatteryErrorReason.OBSERVATION_INTERRUPTED, viewModel.uiState.value.errorReason)
    }
}
