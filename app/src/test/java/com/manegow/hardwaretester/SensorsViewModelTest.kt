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
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRuleSensor(
    val dispatcher: TestDispatcher = StandardTestDispatcher()
) : TestWatcher() {

    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class SensorsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRuleSensor()

    private lateinit var sensorsReader: SensorsReader
    private lateinit var repository: DiagnosticSessionRepository

    @Before
    fun setUp() {
        sensorsReader = mockk(relaxed = true)
        every { sensorsReader.resetMeasurements() } just runs
        repository = DiagnosticSessionRepository()
    }

    private fun baseSnapshot(): GuidedSensorsSnapshot = GuidedSensorsSnapshot(
        items = listOf(
            GuidedSensorItem(
                type = SensorTestType.ACCELEROMETER,
                isAvailable = true,
                latestReadingText = "X: 0.02 • Y: 9.81 • Z: 0.01 m/s²",
                progressFraction = 0.1f,
                thresholdDescription = "Meta: Δ 1.5 m/s² (máx: 0.15)",
                status = IndividualSensorStatus.PENDING,
                lastEventTimestampMs = null
            ),
            GuidedSensorItem(
                type = SensorTestType.GYROSCOPE,
                isAvailable = true,
                latestReadingText = "X: 0.05 • Y: 0.00 • Z: 0.00 rad/s",
                progressFraction = 0.06f,
                thresholdDescription = "Meta: 0.8 rad/s (máx: 0.05)",
                status = IndividualSensorStatus.PENDING,
                lastEventTimestampMs = null
            ),
            GuidedSensorItem(
                type = SensorTestType.LIGHT,
                isAvailable = true,
                latestReadingText = "150.0 lx",
                progressFraction = 0f,
                thresholdDescription = "Meta: Δ 30 lx (máx: 0.0)",
                status = IndividualSensorStatus.PENDING,
                lastEventTimestampMs = null
            ),
            GuidedSensorItem(
                type = SensorTestType.PROXIMITY,
                isAvailable = false,
                latestReadingText = "No disponible en este equipo",
                progressFraction = 0f,
                thresholdDescription = "Sensor ausente",
                status = IndividualSensorStatus.UNAVAILABLE,
                lastEventTimestampMs = null
            )
        )
    )

    @Test
    fun `observeGuidedSensors updates individual sensor progress and automatic PASSED threshold`() =
        runTest(mainDispatcherRule.dispatcher) {
            val sensorFlow = MutableSharedFlow<GuidedSensorsSnapshot>()
            every { sensorsReader.observeGuidedSensors() } returns sensorFlow

            val viewModel = SensorsViewModel(sensorsReader, repository)
            runCurrent()

            viewModel.enterGuidedSensor(SensorTestType.GYROSCOPE)
            val initialSnapshot = baseSnapshot()
            sensorFlow.emit(initialSnapshot)
            runCurrent()

            assertEquals(0, viewModel.uiState.value.passedCount)
            assertEquals(3, viewModel.uiState.value.availableCount)
            assertEquals(
                IndividualSensorStatus.PENDING,
                viewModel.uiState.value.resolvedItems.first { it.type == SensorTestType.GYROSCOPE }.status
            )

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
        runTest(mainDispatcherRule.dispatcher) {
            val sensorFlow = MutableSharedFlow<GuidedSensorsSnapshot>()
            every { sensorsReader.observeGuidedSensors() } returns sensorFlow

            val viewModel = SensorsViewModel(sensorsReader, repository)
            runCurrent()

            viewModel.enterGuidedSensor(SensorTestType.GYROSCOPE)
            sensorFlow.emit(
                GuidedSensorsSnapshot(
                    items = listOf(
                        GuidedSensorItem(
                            type = SensorTestType.GYROSCOPE,
                            isAvailable = true,
                            latestReadingText = "X: 1.25 • Y: 0.10 • Z: 0.00 rad/s",
                            progressFraction = 1f,
                            thresholdDescription = "Meta: 0.8 rad/s (máx: 1.25)",
                            status = IndividualSensorStatus.PASSED,
                            lastEventTimestampMs = null
                        )
                    )
                )
            )
            runCurrent()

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
        runTest(mainDispatcherRule.dispatcher) {
            val sensorFlow = MutableSharedFlow<GuidedSensorsSnapshot>()
            every { sensorsReader.observeGuidedSensors() } returns sensorFlow

            val accelPassed = GuidedSensorItem(
                type = SensorTestType.ACCELEROMETER,
                isAvailable = true,
                latestReadingText = "X: 0.40 • Y: 9.81 • Z: 1.85 m/s²",
                progressFraction = 1f,
                thresholdDescription = "Meta: Δ 1.5 m/s² (máx: 1.90)",
                status = IndividualSensorStatus.PASSED,
                lastEventTimestampMs = null
            )
            val gyroPending = GuidedSensorItem(
                type = SensorTestType.GYROSCOPE,
                isAvailable = true,
                latestReadingText = "X: 0.00 • Y: 0.00 • Z: 0.00 rad/s",
                progressFraction = 0f,
                thresholdDescription = "Meta: 0.8 rad/s (máx: 0.00)",
                status = IndividualSensorStatus.PENDING,
                lastEventTimestampMs = null
            )

            val viewModel = SensorsViewModel(sensorsReader, repository)
            runCurrent()

            viewModel.enterGuidedSensor(SensorTestType.ACCELEROMETER)
            sensorFlow.emit(GuidedSensorsSnapshot(items = listOf(accelPassed, gyroPending)))
            runCurrent()

            viewModel.markSensorFailed(SensorTestType.GYROSCOPE)
            viewModel.markModuleResult(TestStatus.FAILED)
            advanceUntilIdle()

            val saved = repository.results.value[HardwareModule.SENSORS]
            assertEquals(TestStatus.FAILED, viewModel.uiState.value.lastRecordedStatus)
            assertEquals(TestStatus.FAILED, saved?.status)
            assertEquals("Aprobados: 1/2 • Fallas: 1", saved?.summary)
            assertEquals(
                "FAILED (X: 0.00 • Y: 0.00 • Z: 0.00 rad/s)",
                saved?.details?.get("gyroscope")
            )
        }

    @Test
    fun `guided sensor marks stalled after timeout and resets on restart`() =
        runTest(mainDispatcherRule.dispatcher) {
            val lightPending = GuidedSensorItem(
                type = SensorTestType.LIGHT,
                isAvailable = true,
                latestReadingText = "100.0 lx",
                progressFraction = 0f,
                thresholdDescription = "Meta: Δ 30 lx",
                status = IndividualSensorStatus.PENDING,
                lastEventTimestampMs = null
            )
            every { sensorsReader.observeGuidedSensors() } returns flowOf(
                GuidedSensorsSnapshot(items = listOf(lightPending))
            )

            val viewModel = SensorsViewModel(sensorsReader, repository)
            advanceUntilIdle()

            viewModel.enterGuidedSensor(SensorTestType.LIGHT)
            assertFalse(viewModel.uiState.value.isGuidedSensorStalled)

            advanceTimeBy(10_000L.milliseconds)
            runCurrent()
            assertTrue(viewModel.uiState.value.isGuidedSensorStalled)

            viewModel.restartGuidedSensor(SensorTestType.LIGHT)
            runCurrent()
            assertFalse(viewModel.uiState.value.isGuidedSensorStalled)
        }
}
