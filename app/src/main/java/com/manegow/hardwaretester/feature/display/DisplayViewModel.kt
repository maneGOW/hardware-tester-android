package com.manegow.hardwaretester.feature.display

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class DisplayViewModel @Inject constructor(
    private val sessionRepository: DiagnosticSessionRepository
) : ViewModel() {

    private val config = DisplayTouchConfig()
    private val _uiState = MutableStateFlow(DisplayUiState(config = config))
    val uiState: StateFlow<DisplayUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionRepository.results.collect { resultsMap ->
                val existing = resultsMap[HardwareModule.DISPLAY]?.status ?: TestStatus.UNTESTED
                _uiState.update { it.copy(lastRecordedStatus = existing) }
            }
        }
    }

    fun openSolidColorRunner() {
        _uiState.update { state ->
            val current = state.currentSolidColor
            state.copy(
                activeRunner = ActiveDisplayRunner.SOLID_COLORS,
                visitedSolidColors = state.visitedSolidColors + current
            )
        }
    }

    fun nextSolidColor() {
        _uiState.update { state ->
            if (state.isLastSolidColor) {
                state.copy(
                    visitedSolidColors = state.visitedSolidColors + state.currentSolidColor,
                    activeRunner = ActiveDisplayRunner.NONE
                )
            } else {
                val nextIndex = state.solidColorIndex + 1
                val nextColor = SolidColorStep.entries[nextIndex]
                state.copy(
                    solidColorIndex = nextIndex,
                    visitedSolidColors = state.visitedSolidColors + nextColor
                )
            }
        }
    }

    fun openTouchGridRunner() {
        _uiState.update {
            it.copy(
                activeRunner = ActiveDisplayRunner.TOUCH_GRID,
                touchedCellIndices = emptySet()
            )
        }
    }

    fun markTouchCell(index: Int) {
        _uiState.update { state ->
            if (index !in 0 until state.config.totalCells) return@update state
            if (index in state.touchedCellIndices) return@update state
            state.copy(touchedCellIndices = state.touchedCellIndices + index)
        }
    }

    fun openMultiTouchRunner() {
        _uiState.update {
            it.copy(
                activeRunner = ActiveDisplayRunner.MULTI_TOUCH,
                maxSimultaneousTouches = 0
            )
        }
    }

    fun onActivePointersChanged(activeCount: Int) {
        if (activeCount <= 0) return
        _uiState.update { state ->
            if (activeCount <= state.maxSimultaneousTouches) state
            else state.copy(maxSimultaneousTouches = activeCount)
        }
    }

    fun openRefreshRateRunner() {
        _uiState.update {
            it.copy(
                activeRunner = ActiveDisplayRunner.REFRESH_RATE,
                measuredHz = 0,
                refreshSampleCount = 0
            )
        }
    }

    fun onRefreshSample(hz: Int, samples: Int) {
        _uiState.update {
            it.copy(
                measuredHz = hz,
                refreshSampleCount = samples
            )
        }
    }

    fun openSweepRunner() {
        _uiState.update {
            it.copy(
                activeRunner = ActiveDisplayRunner.SWEEP_GRADIENT,
                sweepCompleted = false
            )
        }
    }

    fun onSweepCompleted() {
        _uiState.update {
            it.copy(sweepCompleted = true)
        }
    }

    fun openCheckerboardRunner() {
        _uiState.update {
            it.copy(
                activeRunner = ActiveDisplayRunner.CHECKERBOARD,
                checkerboardInspected = true
            )
        }
    }

    fun closeRunner() {
        _uiState.update { it.copy(activeRunner = ActiveDisplayRunner.NONE) }
    }

    fun resetAllTests() {
        _uiState.update {
            it.copy(
                activeRunner = ActiveDisplayRunner.NONE,
                solidColorIndex = 0,
                visitedSolidColors = emptySet(),
                touchedCellIndices = emptySet(),
                maxSimultaneousTouches = 0,
                measuredHz = 0,
                refreshSampleCount = 0,
                sweepCompleted = false,
                checkerboardInspected = false,
                manualOverrides = emptyMap()
            )
        }
    }

    fun markSubTestFailed(type: DisplaySubTestType) {
        _uiState.update { state ->
            state.copy(
                manualOverrides = state.manualOverrides + (type to SubTestStatus.FAILED),
                activeRunner = ActiveDisplayRunner.NONE
            )
        }
    }

    fun markModuleResult(status: TestStatus) {
        val current = _uiState.value
        val totalSubTests = DisplaySubTestType.entries.size
        val summary = when (status) {
            TestStatus.PASSED -> "Pantalla y táctil aprobados (${current.passedCount}/$totalSubTests subpruebas)"
            TestStatus.FAILED -> "Falla detectada en pantalla o táctil"
            TestStatus.UNTESTED -> "Prueba de pantalla y táctil pendiente"
        }
        val details = mapOf(
            "colores" to "${current.visitedSolidColors.size}/${SolidColorStep.entries.size}",
            "tactil" to "${current.touchedCellIndices.size}/${current.config.totalCells}",
            "multitouch" to "max:${current.maxSimultaneousTouches}",
            "hz" to if (current.measuredHz > 0) "${current.measuredHz} Hz" else "N/A",
            "barrido" to if (current.sweepCompleted) "OK" else "Pendiente",
            "patron" to if (current.checkerboardInspected) "OK" else "Pendiente"
        )

        viewModelScope.launch {
            sessionRepository.updateStatus(
                module = HardwareModule.DISPLAY,
                status = status,
                summary = summary,
                details = details
            )
            _uiState.update { it.copy(lastRecordedStatus = status) }
        }
    }
}
