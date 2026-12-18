package com.manegow.hardwaretester

import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.feature.connectivity.ConnectivityHardwareController
import com.manegow.hardwaretester.feature.connectivity.ConnectivityScanReport
import com.manegow.hardwaretester.feature.connectivity.ConnectivitySubTestStatus
import com.manegow.hardwaretester.feature.connectivity.ConnectivitySubTestType
import com.manegow.hardwaretester.feature.connectivity.ConnectivityViewModel
import com.manegow.hardwaretester.feature.connectivity.SubTestCheckResult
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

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

    var runAllChecksCalls: Int = 0
    val checkedTypes = mutableListOf<ConnectivitySubTestType>()

    override fun checkWifi(): SubTestCheckResult {
        checkedTypes.add(ConnectivitySubTestType.WIFI)
        return wifiResult
    }

    override fun checkBluetooth(): SubTestCheckResult {
        checkedTypes.add(ConnectivitySubTestType.BLUETOOTH)
        return bluetoothResult
    }

    override fun checkCellular(): SubTestCheckResult {
        checkedTypes.add(ConnectivitySubTestType.CELLULAR)
        return cellularResult
    }

    override fun checkGps(): SubTestCheckResult {
        checkedTypes.add(ConnectivitySubTestType.GPS)
        return gpsResult
    }

    override fun runAllChecks(): ConnectivityScanReport {
        runAllChecksCalls++
        return ConnectivityScanReport(
            wifi = checkWifi(),
            bluetooth = checkBluetooth(),
            cellular = checkCellular(),
            gps = checkGps()
        )
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ConnectivityViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var fakeController: FakeConnectivityHardwareController
    private lateinit var repository: DiagnosticSessionRepository
    private lateinit var viewModel: ConnectivityViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        fakeController = FakeConnectivityHardwareController()
        repository = DiagnosticSessionRepository()
        viewModel = ConnectivityViewModel(fakeController, repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `runAllChecks actualiza subpruebas y conserva radio inactivo como PENDING sin falso fallo`() {
        viewModel.runAllChecks()

        val state = viewModel.uiState.value
        assertEquals(1, fakeController.runAllChecksCalls)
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
    fun `checkSubTest evalua solo el enlace solicitado`() {
        fakeController.bluetoothResult = SubTestCheckResult(
            status = ConnectivitySubTestStatus.FAILED,
            detail = "Hardware Bluetooth no reportado"
        )

        viewModel.checkSubTest(ConnectivitySubTestType.BLUETOOTH)

        val state = viewModel.uiState.value
        assertEquals(listOf(ConnectivitySubTestType.BLUETOOTH), fakeController.checkedTypes)
        assertEquals(ConnectivitySubTestStatus.FAILED, state.bluetoothStatus)
        assertEquals("Hardware Bluetooth no reportado", state.bluetoothDetail)
        assertEquals(ConnectivitySubTestStatus.PENDING, state.wifiStatus)
        assertEquals(ConnectivitySubTestStatus.PENDING, state.cellularStatus)
        assertEquals(ConnectivitySubTestStatus.PENDING, state.gpsStatus)
    }

    @Test
    fun `overrideSubTestStatus y resetAllTests actualizan y limpian estados y mensajes`() {
        viewModel.overrideSubTestStatus(
            ConnectivitySubTestType.CELLULAR,
            ConnectivitySubTestStatus.PASSED
        )
        assertEquals(ConnectivitySubTestStatus.PASSED, viewModel.uiState.value.cellularStatus)
        assertEquals("Marcado manualmente: OK", viewModel.uiState.value.cellularDetail)

        viewModel.resetAllTests()

        val state = viewModel.uiState.value
        assertEquals(ConnectivitySubTestStatus.PENDING, state.wifiStatus)
        assertEquals(ConnectivitySubTestStatus.PENDING, state.bluetoothStatus)
        assertEquals(ConnectivitySubTestStatus.PENDING, state.cellularStatus)
        assertEquals(ConnectivitySubTestStatus.PENDING, state.gpsStatus)
        assertEquals("Sin comprobar", state.wifiDetail)
        assertNull(state.statusMessage)
        assertFalse(state.isScanning)
    }

    @Test
    fun `markModuleResult persiste resumen y detalles en DiagnosticSessionRepository`() =
        runTest(dispatcher) {
            viewModel.runAllChecks()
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
