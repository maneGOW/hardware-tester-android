package com.manegow.hardwaretester

import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.dispatchers.AppDispatchers
import com.manegow.hardwaretester.core.model.DiagnosticFailureCode
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.feature.connectivity.ConnectivityHardwareController
import com.manegow.hardwaretester.feature.connectivity.ConnectivityScanReport
import com.manegow.hardwaretester.feature.connectivity.ConnectivitySubTestStatus
import com.manegow.hardwaretester.feature.connectivity.ConnectivitySubTestType
import com.manegow.hardwaretester.feature.connectivity.ConnectivityViewModel
import com.manegow.hardwaretester.feature.connectivity.SubTestCheckResult
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRuleConnectivity(
    val dispatcher: TestDispatcher = StandardTestDispatcher()
) : TestWatcher() {

    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

private class FakeConnectivityHardwareController : ConnectivityHardwareController {
    var wifiResult: SubTestCheckResult = SubTestCheckResult(
        status = ConnectivitySubTestStatus.PASSED,
        detail = "Wi-Fi activo y conectado"
    )
    var bluetoothResult: SubTestCheckResult = SubTestCheckResult(
        status = ConnectivitySubTestStatus.PASSED,
        detail = "Bluetooth activo (Adaptador listo)"
    )
    var cellularResult: SubTestCheckResult = SubTestCheckResult(
        status = ConnectivitySubTestStatus.PENDING,
        detail = "Sin conexión celular activa (revisa SIM o datos)",
        message = "No hay enlace celular activo; verifica SIM, señal o datos móviles."
    )
    var gpsResult: SubTestCheckResult = SubTestCheckResult(
        status = ConnectivitySubTestStatus.PASSED,
        detail = "GPS habilitado y proveedor activo"
    )

    var scanDelayMs: Long = 0L
    var forceTimeout: Boolean = false
    val runAllChecksCalls = AtomicInteger(0)
    val timeoutCalls = AtomicInteger(0)
    val checkedTypes = CopyOnWriteArrayList<ConnectivitySubTestType>()

    @Volatile
    private var checkLatch: CountDownLatch? = null

    fun expectChecks(count: Int) {
        checkLatch = CountDownLatch(count)
    }

    fun awaitChecks(timeoutMs: Long = 2_000L): Boolean {
        return checkLatch?.await(timeoutMs, TimeUnit.MILLISECONDS) ?: true
    }

    private fun recordCheck(type: ConnectivitySubTestType) {
        checkedTypes.add(type)
        checkLatch?.countDown()
    }

    override fun checkWifi(): SubTestCheckResult {
        recordCheck(ConnectivitySubTestType.WIFI)
        return wifiResult
    }

    override fun checkBluetooth(): SubTestCheckResult {
        recordCheck(ConnectivitySubTestType.BLUETOOTH)
        return bluetoothResult
    }

    override fun checkCellular(): SubTestCheckResult {
        recordCheck(ConnectivitySubTestType.CELLULAR)
        return cellularResult
    }

    override fun checkGps(): SubTestCheckResult {
        recordCheck(ConnectivitySubTestType.GPS)
        return gpsResult
    }

    override fun runAllChecks(): ConnectivityScanReport {
        runAllChecksCalls.incrementAndGet()
        return ConnectivityScanReport(
            wifi = checkWifi(),
            bluetooth = checkBluetooth(),
            cellular = checkCellular(),
            gps = checkGps()
        )
    }

    override suspend fun runAllChecksWithTimeout(timeoutMs: Long): Result<ConnectivityScanReport> {
        timeoutCalls.incrementAndGet()
        if (scanDelayMs > 0L) delay(scanDelayMs.milliseconds)
        if (forceTimeout) {
            return Result.failure(TimeoutException("Scan timed out after ${timeoutMs}ms"))
        }
        return Result.success(runAllChecks())
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ConnectivityViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRuleConnectivity()

    private fun createViewModel(
        fakeController: FakeConnectivityHardwareController,
        repository: DiagnosticSessionRepository
    ): ConnectivityViewModel = ConnectivityViewModel(
        hardwareController = fakeController,
        sessionRepository = repository,
        stringProvider = FakeStringProvider(),
        dispatchers = AppDispatchers(
            io = mainDispatcherRule.dispatcher,
            default = mainDispatcherRule.dispatcher,
            main = mainDispatcherRule.dispatcher
        )
    )

    @Test
    fun `runAllChecks actualiza subpruebas y conserva radio inactivo como PENDING sin falso fallo`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeController = FakeConnectivityHardwareController().apply {
                expectChecks(4)
            }
            val repository = DiagnosticSessionRepository()
            val viewModel = createViewModel(fakeController, repository)

            viewModel.runAllChecks()
            runCurrent()
            fakeController.awaitChecks()
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(fakeController.runAllChecksCalls.get() > 0 || fakeController.timeoutCalls.get() > 0)
            assertFalse(state.isScanning)
            assertEquals(ConnectivitySubTestStatus.PASSED, state.wifiStatus)
            assertEquals(ConnectivitySubTestStatus.PASSED, state.bluetoothStatus)
            assertEquals(ConnectivitySubTestStatus.PENDING, state.cellularStatus)
            assertEquals(ConnectivitySubTestStatus.PASSED, state.gpsStatus)
            assertEquals(3, state.passedCount)
            assertEquals(0, state.failedCount)
            assertEquals(
                "No hay enlace celular activo; verifica SIM, señal o datos móviles.",
                state.statusMessage
            )
        }

    @Test
    fun `checkSubTest evalua solo el enlace solicitado`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeController = FakeConnectivityHardwareController().apply {
                bluetoothResult = SubTestCheckResult(
                    status = ConnectivitySubTestStatus.FAILED,
                    detail = "Hardware Bluetooth no reportado"
                )
                expectChecks(1)
            }
            val repository = DiagnosticSessionRepository()
            val viewModel = createViewModel(fakeController, repository)

            viewModel.checkSubTest(ConnectivitySubTestType.BLUETOOTH)
            runCurrent()
            val completed = fakeController.awaitChecks()
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(
                "completed=$completed, checkedTypes=${fakeController.checkedTypes}, isScanning=${state.isScanning}",
                fakeController.checkedTypes.contains(ConnectivitySubTestType.BLUETOOTH)
            )
            assertEquals(
                "statusMessage=${state.statusMessage}, isScanning=${state.isScanning}",
                ConnectivitySubTestStatus.FAILED,
                state.bluetoothStatus
            )
            assertEquals(ConnectivitySubTestStatus.PENDING, state.wifiStatus)
            assertEquals(ConnectivitySubTestStatus.PENDING, state.cellularStatus)
            assertEquals(ConnectivitySubTestStatus.PENDING, state.gpsStatus)
        }

    @Test
    fun `runAllChecks con timeout registra TIMEOUT y persiste failure_code`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeController = FakeConnectivityHardwareController().apply {
                forceTimeout = true
            }
            val repository = DiagnosticSessionRepository()
            val viewModel = createViewModel(fakeController, repository)

            viewModel.runAllChecks()
            advanceTimeBy(1_000L.milliseconds)
            advanceUntilIdle()

            assertNotNull(viewModel.uiState.value.statusMessage)

            viewModel.markModuleResult(TestStatus.FAILED)
            advanceUntilIdle()

            val saved = repository.results.value[HardwareModule.CONNECTIVITY]
            assertEquals(TestStatus.FAILED, saved?.status)
            assertEquals(DiagnosticFailureCode.TIMEOUT.name, saved?.details?.get("failure_code"))
        }

    @Test
    fun `overrideSubTestStatus y resetAllTests actualizan y limpian estados y mensajes`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeController = FakeConnectivityHardwareController()
            val repository = DiagnosticSessionRepository()
            val viewModel = createViewModel(fakeController, repository)

            viewModel.overrideSubTestStatus(
                ConnectivitySubTestType.CELLULAR,
                ConnectivitySubTestStatus.PASSED
            )
            assertEquals(ConnectivitySubTestStatus.PASSED, viewModel.uiState.value.cellularStatus)

            viewModel.resetAllTests()
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(ConnectivitySubTestStatus.PENDING, state.wifiStatus)
            assertEquals(ConnectivitySubTestStatus.PENDING, state.bluetoothStatus)
            assertEquals(ConnectivitySubTestStatus.PENDING, state.cellularStatus)
            assertEquals(ConnectivitySubTestStatus.PENDING, state.gpsStatus)
            assertNull(state.statusMessage)
            assertFalse(state.isScanning)
        }

    @Test
    fun `markModuleResult persiste resumen y detalles en DiagnosticSessionRepository`() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeController = FakeConnectivityHardwareController().apply {
                expectChecks(4)
            }
            val repository = DiagnosticSessionRepository()
            val viewModel = createViewModel(fakeController, repository)

            viewModel.runAllChecks()
            runCurrent()
            fakeController.awaitChecks()
            advanceUntilIdle()

            viewModel.overrideSubTestStatus(
                ConnectivitySubTestType.WIFI,
                ConnectivitySubTestStatus.FAILED
            )

            viewModel.markModuleResult(TestStatus.FAILED)
            advanceUntilIdle()

            val saved = repository.results.value[HardwareModule.CONNECTIVITY]
            assertEquals(TestStatus.FAILED, saved?.status)
            assertEquals(TestStatus.FAILED, viewModel.uiState.value.lastRecordedStatus)
            assertEquals("FAILED", saved?.details?.get("wifi"))
            assertEquals("PASSED", saved?.details?.get("bluetooth"))
            assertEquals("PENDING", saved?.details?.get("datos_moviles"))
            assertEquals("PASSED", saved?.details?.get("gps"))
        }
}
