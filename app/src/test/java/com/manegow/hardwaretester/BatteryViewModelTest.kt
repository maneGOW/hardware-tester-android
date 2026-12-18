package com.manegow.hardwaretester

import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.HardwareTestState
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.feature.battery.BatteryErrorReason
import com.manegow.hardwaretester.feature.battery.BatteryReader
import com.manegow.hardwaretester.feature.battery.BatteryReading
import com.manegow.hardwaretester.feature.battery.BatteryViewModel
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BatteryViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var batteryReader: BatteryReader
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
        batteryReader = mockk()
        repository = DiagnosticSessionRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial observation populates reading and sets RUNNING state`() = runTest(dispatcher) {
        every { batteryReader.observeBattery() } returns flowOf(sampleReading)

        val viewModel = BatteryViewModel(batteryReader, repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isInitialLoading)
        assertEquals(HardwareTestState.RUNNING, state.testState)
        assertEquals(sampleReading, state.reading)
        assertNull(state.errorReason)
    }

    @Test
    fun `markResult PASSED updates testState, session status and repository`() = runTest(dispatcher) {
        every { batteryReader.observeBattery() } returns flowOf(sampleReading)

        val viewModel = BatteryViewModel(batteryReader, repository)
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
        every { batteryReader.observeBattery() } returns flowOf(sampleReading)
        coEvery { batteryReader.readBattery() } returns updatedReading

        val viewModel = BatteryViewModel(batteryReader, repository)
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
        every { batteryReader.observeBattery() } returns flow {
            throw IllegalStateException("No battery sensor")
        }
        coEvery { batteryReader.readBattery() } returns null

        val viewModel = BatteryViewModel(batteryReader, repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isInitialLoading)
        assertNull(state.reading)
        assertEquals(HardwareTestState.UNSUPPORTED, state.testState)
        assertEquals(BatteryErrorReason.OBSERVATION_INTERRUPTED, state.errorReason)
    }
}
