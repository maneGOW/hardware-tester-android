package com.manegow.hardwaretester

import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.feature.sensors.GuidedSensorItem
import com.manegow.hardwaretester.feature.sensors.GuidedSensorsSnapshot
import com.manegow.hardwaretester.feature.sensors.IndividualSensorStatus
import com.manegow.hardwaretester.feature.sensors.SensorTestType
import com.manegow.hardwaretester.feature.sensors.SensorsReader
import com.manegow.hardwaretester.feature.sensors.SensorsViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SensorsViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var sensorsReader: SensorsReader
    private lateinit var repository: DiagnosticSessionRepository

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        sensorsReader = mockk()
        repository = DiagnosticSessionRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `observeGuidedSensors updates individual sensor progress and automatic PASSED threshold`() =
        runTest(dispatcher) {
            val sensorFlow = MutableSharedFlow<GuidedSensorsSnapshot>()
            every { sensorsReader.observeGuidedSensors() } returns sensorFlow

            val viewModel = SensorsViewModel(sensorsReader, repository)
            runCurrent()

            val initialSnapshot = GuidedSensorsSnapshot(
                items = listOf(
                    GuidedSensorItem(
                        type = SensorTestType.ACCELEROMETER,
                        isAvailable = true,
                        latestReadingText = "X: 0.02 • Y: 9.81 • Z: 0.01 m/s²",
                        progressFraction = 0.1f,
                        thresholdDescription = "Meta: Δ 1.5 m/s² (máx: 0.15)",
                        status = IndividualSensorStatus.PENDING
                    ),
                    GuidedSensorItem(
                        type = SensorTestType.GYROSCOPE,
                        isAvailable = true,
                        latestReadingText = "X: 0.05 • Y: 0.00 • Z: 0.00 rad/s",
                        progressFraction = 0.06f,
                        thresholdDescription = "Meta: 0.8 rad/s (máx: 0.05)",
                        status = IndividualSensorStatus.PENDING
                    ),
                    GuidedSensorItem(
                        type = SensorTestType.LIGHT,
                        isAvailable = true,
                        latestReadingText = "150.0 lx",
                        progressFraction = 0f,
                        thresholdDescription = "Meta: Δ 30 lx (máx: 0.0)",
                        status = IndividualSensorStatus.PENDING
                    ),
                    GuidedSensorItem(
                        type = SensorTestType.PROXIMITY,
                        isAvailable = false,
                        latestReadingText = "No disponible en este equipo",
                        progressFraction = 0f,
                        thresholdDescription = "Sensor ausente",
                        status = IndividualSensorStatus.UNAVAILABLE
                    )
                )
            )
            sensorFlow.emit(initialSnapshot)
            runCurrent()

            assertEquals(0, viewModel.uiState.value.passedCount)
            assertEquals(3, viewModel.uiState.value.availableCount)
            assertEquals(
                IndividualSensorStatus.PENDING,
                viewModel.uiState.value.resolvedItems.first { it.type == SensorTestType.GYROSCOPE }.status
            )

            // Simula que el giroscopio supera el umbral automático y la luz se mantiene pendiente
            val afterGyroPassed = initialSnapshot.copy(
                items = initialSnapshot.items.map { item ->
                    if (item.type == SensorTestType.GYROSCOPE) {
                        item.copy(
                            latestReadingText = "X: 1.15 • Y: -0.20 • Z: 0.10 rad/s",
                            progressFraction = 1f,
                            thresholdDescription = "Meta: 0.8 rad/s (máx: 1.15)",
                            status = IndividualSensorStatus.PASSED
                        )
                    } else {
                        item
                    }
                }
            )
            sensorFlow.emit(afterGyroPassed)
            runCurrent()

            assertEquals(1, viewModel.uiState.value.passedCount)
            assertEquals(
                IndividualSensorStatus.PASSED,
                viewModel.uiState.value.resolvedItems.first { it.type == SensorTestType.GYROSCOPE }.status
            )
            assertEquals(
                IndividualSensorStatus.PENDING,
                viewModel.uiState.value.resolvedItems.first { it.type == SensorTestType.LIGHT }.status
            )
        }

    @Test
    fun `markSensorFailed overrides individual sensor and clearSensorOverride restores automatic status`() =
        runTest(dispatcher) {
            val passedGyroItem = GuidedSensorItem(
                type = SensorTestType.GYROSCOPE,
                isAvailable = true,
                latestReadingText = "X: 1.25 • Y: 0.10 • Z: 0.00 rad/s",
                progressFraction = 1f,
                thresholdDescription = "Meta: 0.8 rad/s (máx: 1.25)",
                status = IndividualSensorStatus.PASSED
            )
            every { sensorsReader.observeGuidedSensors() } returns flowOf(
                GuidedSensorsSnapshot(items = listOf(passedGyroItem))
            )

            val viewModel = SensorsViewModel(sensorsReader, repository)
            advanceUntilIdle()

            viewModel.markSensorFailed(SensorTestType.GYROSCOPE)
            assertEquals(1, viewModel.uiState.value.failedCount)
            assertEquals(0, viewModel.uiState.value.passedCount)
            assertEquals(
                IndividualSensorStatus.FAILED,
                viewModel.uiState.value.resolvedItems.first().status
            )

            viewModel.clearSensorOverride(SensorTestType.GYROSCOPE)
            assertEquals(0, viewModel.uiState.value.failedCount)
            assertEquals(1, viewModel.uiState.value.passedCount)
            assertEquals(
                IndividualSensorStatus.PASSED,
                viewModel.uiState.value.resolvedItems.first().status
            )
        }

    @Test
    fun `markModuleResult saves passed count, failed count, and sensor details in repository`() =
        runTest(dispatcher) {
            val accelPassed = GuidedSensorItem(
                type = SensorTestType.ACCELEROMETER,
                isAvailable = true,
                latestReadingText = "X: 0.40 • Y: 9.81 • Z: 1.85 m/s²",
                progressFraction = 1f,
                thresholdDescription = "Meta: Δ 1.5 m/s² (máx: 1.90)",
                status = IndividualSensorStatus.PASSED
            )
            val gyroPending = GuidedSensorItem(
                type = SensorTestType.GYROSCOPE,
                isAvailable = true,
                latestReadingText = "X: 0.00 • Y: 0.00 • Z: 0.00 rad/s",
                progressFraction = 0f,
                thresholdDescription = "Meta: 0.8 rad/s (máx: 0.00)",
                status = IndividualSensorStatus.PENDING
            )
            every { sensorsReader.observeGuidedSensors() } returns flowOf(
                GuidedSensorsSnapshot(items = listOf(accelPassed, gyroPending))
            )

            val viewModel = SensorsViewModel(sensorsReader, repository)
            advanceUntilIdle()

            viewModel.markSensorFailed(SensorTestType.GYROSCOPE)
            viewModel.markModuleResult(TestStatus.FAILED)

            val saved = repository.results.value[HardwareModule.SENSORS]
            assertEquals(TestStatus.FAILED, viewModel.uiState.value.lastRecordedStatus)
            assertEquals(TestStatus.FAILED, saved?.status)
            assertEquals(
                "Aprobados: 1/2 • Fallas: 1",
                saved?.summary
            )
            assertEquals(
                "FAILED (X: 0.00 • Y: 0.00 • Z: 0.00 rad/s)",
                saved?.details?.get("gyroscope")
            )
        }
}
