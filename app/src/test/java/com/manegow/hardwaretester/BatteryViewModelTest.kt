package com.manegow.hardwaretester

import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.feature.battery.BatteryReader
import com.manegow.hardwaretester.feature.battery.BatteryReading
import com.manegow.hardwaretester.feature.battery.BatteryViewModel
import io.mockk.coEvery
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
class BatteryViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var batteryReader: BatteryReader
    private lateinit var repository: DiagnosticSessionRepository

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
    fun `markResult PASSED updates battery reading and session repository`() = runTest(dispatcher) {
        coEvery { batteryReader.readBattery() } returns BatteryReading(
            levelPercent = 78,
            voltageVolts = 4.05f,
            temperatureCelsius = 30.2f,
            isCharging = false,
            statusLabel = "Descargando",
            healthLabel = "Buena"
        )

        val viewModel = BatteryViewModel(batteryReader, repository)
        advanceUntilIdle()

        viewModel.markResult(TestStatus.PASSED)

        assertEquals(TestStatus.PASSED, viewModel.uiState.value.lastRecordedStatus)
        assertEquals(
            TestStatus.PASSED,
            repository.results.value[HardwareModule.BATTERY]?.status
        )
    }
}