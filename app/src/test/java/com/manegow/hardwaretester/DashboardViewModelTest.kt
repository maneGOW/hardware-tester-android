package com.manegow.hardwaretester

import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.feature.dashboard.DashboardViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: DiagnosticSessionRepository
    private lateinit var viewModel: DashboardViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = DiagnosticSessionRepository()
        viewModel = DashboardViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `estado inicial refleja todos los modulos en UNTESTED`() = runTest(dispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(HardwareModule.entries.size, state.totalCount)
        assertEquals(0, state.passedCount)
        assertEquals(0, state.failedCount)
        assertEquals(HardwareModule.entries.size, state.untestedCount)
        assertEquals(HardwareModule.entries, state.items.map { it.module })
    }

    @Test
    fun `actualizaciones en repositorio recalculan contadores y resumenes en uiState`() =
        runTest(dispatcher) {
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }

            repository.updateStatus(
                module = HardwareModule.CAMERAS,
                status = TestStatus.PASSED,
                summary = "Cámaras y flash aprobados (4/4 subpruebas)"
            )
            repository.updateStatus(
                module = HardwareModule.CONNECTIVITY,
                status = TestStatus.FAILED,
                summary = "Falla detectada en conectividad (fallas: 1/4)"
            )
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(1, state.passedCount)
            assertEquals(1, state.failedCount)
            assertEquals(HardwareModule.entries.size - 2, state.untestedCount)

            val camerasItem = state.items.first { it.module == HardwareModule.CAMERAS }
            assertEquals(TestStatus.PASSED, camerasItem.status)
            assertEquals("Cámaras y flash aprobados (4/4 subpruebas)", camerasItem.summary)

            val connectivityItem = state.items.first { it.module == HardwareModule.CONNECTIVITY }
            assertEquals(TestStatus.FAILED, connectivityItem.status)
            assertEquals("Falla detectada en conectividad (fallas: 1/4)", connectivityItem.summary)
        }

    @Test
    fun `resetSession limpia resultados y devuelve contadores a estado inicial`() =
        runTest(dispatcher) {
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }

            repository.updateStatus(
                module = HardwareModule.CAMERAS,
                status = TestStatus.PASSED,
                summary = "OK"
            )
            advanceUntilIdle()
            assertEquals(1, viewModel.uiState.value.passedCount)

            viewModel.resetSession()
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(0, state.passedCount)
            assertEquals(0, state.failedCount)
            assertEquals(HardwareModule.entries.size, state.untestedCount)
            assertTrueAllUntested(state.items.map { it.status })
        }

    @Test
    fun `findModuleById resuelve modulo valido y devuelve null para id desconocido`() {
        val firstModule = HardwareModule.entries.first()
        val resolved = viewModel.findModuleById(firstModule.id)

        assertNotNull(resolved)
        assertEquals(firstModule, resolved)
        assertNull(viewModel.findModuleById("modulo_inexistente_xyz"))
    }

    private fun assertTrueAllUntested(statuses: List<TestStatus>) {
        statuses.forEach { status ->
            assertEquals(TestStatus.UNTESTED, status)
        }
    }
}
