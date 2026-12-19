package com.manegow.hardwaretester.feature.display

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.di.StringProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class DisplayViewModel @Inject constructor(
    private val sessionRepository: DiagnosticSessionRepository,
    private val stringProvider: StringProvider,
    private val config: DisplayTouchConfig = DisplayTouchConfig()
) : ViewModel() {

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
                manualOverrides = state.manualOverrides - DisplaySubTestType.SOLID_COLORS,
                visitedSolidColors = state.visitedSolidColors + current
            )
        }
    }

    fun nextSolidColor() {
        _uiState.update { state ->
            if (state.isLastSolidColor) {
                state.copy(
                    visitedSolidColors = state.visitedSolidColors + state.currentSolidColor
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
                manualOverrides = it.manualOverrides - DisplaySubTestType.TOUCH_GRID,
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
                manualOverrides = it.manualOverrides - DisplaySubTestType.MULTI_TOUCH,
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
                manualOverrides = it.manualOverrides - DisplaySubTestType.REFRESH_RATE,
                measuredHz = 0,
                refreshSampleCount = 0
            )
        }
    }

    fun onRefreshSample(hz: Int, samples: Int) {
        _uiState.update {
            it.copy(
                measuredHz = hz.coerceAtLeast(0),
                refreshSampleCount = samples.coerceAtLeast(0)
            )
        }
    }

    fun openSweepRunner() {
        _uiState.update {
            it.copy(
                activeRunner = ActiveDisplayRunner.SWEEP_GRADIENT,
                manualOverrides = it.manualOverrides - DisplaySubTestType.SWEEP_GRADIENT,
                sweepCompleted = false
            )
        }
    }

    fun onSweepCompleted() {
        _uiState.update { state ->
            if (state.sweepCompleted) state else state.copy(sweepCompleted = true)
        }
    }

    fun openCheckerboardRunner() {
        _uiState.update {
            it.copy(
                activeRunner = ActiveDisplayRunner.CHECKERBOARD,
                manualOverrides = it.manualOverrides - DisplaySubTestType.CHECKERBOARD
            )
        }
    }

    fun completeCheckerboardInspection() {
        _uiState.update {
            it.copy(
                checkerboardInspected = true,
                activeRunner = ActiveDisplayRunner.NONE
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
            TestStatus.PASSED -> stringProvider.getString(
                R.string.display_summary_passed,
                current.passedCount,
                totalSubTests,
                current.failedCount
            )
            TestStatus.FAILED -> stringProvider.getString(
                R.string.display_summary_failed,
                current.failedCount,
                totalSubTests
            )
            TestStatus.UNTESTED -> stringProvider.getString(R.string.common_pending_module_summary)
        }
        val okLabel = stringProvider.getString(R.string.status_ok)
        val pendingLabel = stringProvider.getString(R.string.status_pending)
        val details = mapOf(
            "colores" to "${current.visitedSolidColors.size}/${SolidColorStep.entries.size}",
            "tactil" to "${current.touchedCellIndices.size}/${current.config.totalCells}",
            "multitouch" to "max:${current.maxSimultaneousTouches}",
            "hz" to if (current.measuredHz > 0) {
                stringProvider.getString(R.string.display_refresh_hz, current.measuredHz)
            } else {
                stringProvider.getString(R.string.display_detail_na)
            },
            "barrido" to if (current.sweepCompleted) okLabel else pendingLabel,
            "patron" to if (current.checkerboardInspected) okLabel else pendingLabel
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
