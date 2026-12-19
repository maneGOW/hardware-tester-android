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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

private class FakeSensorsReader(
    var guidedFlow: Flow<GuidedSensorsSnapshot> = flowOf(GuidedSensorsSnapshot(emptyList()))
) : SensorsReader {
    val resetCalls = mutableListOf<SensorTestType?>()

    override fun observeGuidedSensors(): Flow<GuidedSensorsSnapshot> = guidedFlow

    override fun resetMeasurements(type: SensorTestType?) {
        resetCalls.add(type)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class SensorsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRuleSensor()

    private val stringProvider = FakeStringProvider()

    private fun createRepository(): DiagnosticSessionRepository = DiagnosticSessionRepository()

    @Test
    fun `entrar a PROXIMITY conserva ACELEROMETRO aprobado tras reset selectivo`() =
        runTest(mainDispatcherRule.dispatcher) {
            val repository = createRepository()
            val sensorFlow = MutableSharedFlow<GuidedSensorsSnapshot>(replay = 1)
            val reader = FakeSensorsReader(guidedFlow = sensorFlow)

            val viewModel = SensorsViewModel(reader, repository, stringProvider)
            val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            runCurrent()

            val accelReading = "X: 0.4 • Y: 9.8 • Z: 2.6 m/s²"
            viewModel.enterGuidedSensor(SensorTestType.ACCELEROMETER)
            sensorFlow.emit(
                GuidedSensorsSnapshot(
                    items = listOf(
                        GuidedSensorItem(
                            type = SensorTestType.ACCELEROMETER,
                            isAvailable = true,
                            latestReadingText = accelReading,
                            progressFraction = 1f,
                            thresholdDescription = "Δ 2.5 m/s²",
                            status = IndividualSensorStatus.PASSED,
                            lastEventTimestampMs = 100L
                        ),
                        GuidedSensorItem(
                            type = SensorTestType.PROXIMITY,
                            isAvailable = true,
                            latestReadingText = "5.0 cm",
                            progressFraction = 0f,
                            thresholdDescription = "Δ 2.5 cm",
                            status = IndividualSensorStatus.PENDING,
                            lastEventTimestampMs = null
                        )
                    )
                )
            )
            advanceUntilIdle()

            val accelResetsBeforeProximity = reader.resetCalls.count { it == SensorTestType.ACCELEROMETER }

            viewModel.enterGuidedSensor(SensorTestType.PROXIMITY)
            sensorFlow.emit(
                GuidedSensorsSnapshot(
                    items = listOf(
                        GuidedSensorItem(
                            type = SensorTestType.ACCELEROMETER,
                            isAvailable = true,
                            latestReadingText = "",
                            progressFraction = 0f,
                            thresholdDescription = "Δ 2.5 m/s²",
                            status = IndividualSensorStatus.PENDING,
                            lastEventTimestampMs = null
                        ),
                        GuidedSensorItem(
                            type = SensorTestType.PROXIMITY,
                            isAvailable = true,
                            latestReadingText = "0.0 cm",
                            progressFraction = 1f,
                            thresholdDescription = "Δ 2.5 cm",
                            status = IndividualSensorStatus.PASSED,
                            lastEventTimestampMs = 200L
                        )
                    )
                )
            )
            advanceUntilIdle()

            val state = viewModel.uiState.value
            val itemsByType = state.resolvedItems.associateBy { it.type }
            assertEquals(IndividualSensorStatus.PASSED, itemsByType[SensorTestType.ACCELEROMETER]?.status)
            assertEquals(accelReading, itemsByType[SensorTestType.ACCELEROMETER]?.latestReadingText)
            assertEquals(IndividualSensorStatus.PASSED, itemsByType[SensorTestType.PROXIMITY]?.status)
            assertEquals(2, state.passedCount)
            assertTrue(
                "Se esperaba reset selectivo de PROXIMITY, llamadas: ${reader.resetCalls}",
                SensorTestType.PROXIMITY in reader.resetCalls
            )
            val accelResetsAfterProximity = reader.resetCalls.count { it == SensorTestType.ACCELEROMETER }
            assertEquals(
                "No se esperaba un nuevo reset de ACCELEROMETER al entrar a PROXIMITY: ${reader.resetCalls}",
                accelResetsBeforeProximity,
                accelResetsAfterProximity
            )

            collectJob.cancel()
        }

    @Test
    fun `guided sensor marks stalled after timeout and resets on restart`() =
        runTest(mainDispatcherRule.dispatcher) {
            val repository = createRepository()
            val lightPending = GuidedSensorItem(
                type = SensorTestType.LIGHT,
                isAvailable = true,
                latestReadingText = "100.0 lx",
                progressFraction = 0f,
                thresholdDescription = "Meta: Δ 30 lx",
                status = IndividualSensorStatus.PENDING,
                lastEventTimestampMs = null
            )
            val reader = FakeSensorsReader(
                guidedFlow = flowOf(GuidedSensorsSnapshot(items = listOf(lightPending)))
            )

            val viewModel = SensorsViewModel(reader, repository, stringProvider)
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

    @Test
    fun `markModuleResult persists sensor summary in repository`() =
        runTest(mainDispatcherRule.dispatcher) {
            val repository = createRepository()
            val reader = FakeSensorsReader(
                guidedFlow = flowOf(
                    GuidedSensorsSnapshot(
                        items = listOf(
                            GuidedSensorItem(
                                type = SensorTestType.GYROSCOPE,
                                isAvailable = true,
                                latestReadingText = "1.2 rad/s",
                                progressFraction = 1f,
                                thresholdDescription = "1.5 rad/s",
                                status = IndividualSensorStatus.PASSED,
                                lastEventTimestampMs = 1L
                            )
                        )
                    )
                )
            )

            val viewModel = SensorsViewModel(reader, repository, stringProvider)
            advanceUntilIdle()
            viewModel.enterGuidedSensor(SensorTestType.GYROSCOPE)
            runCurrent()

            viewModel.markModuleResult(TestStatus.PASSED)
            advanceUntilIdle()

            val saved = repository.results.value[HardwareModule.SENSORS]
            assertEquals(TestStatus.PASSED, saved?.status)
            assertTrue(saved?.details?.containsKey("gyroscope") == true)
        }
}
