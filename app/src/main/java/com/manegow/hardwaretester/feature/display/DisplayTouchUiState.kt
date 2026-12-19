package com.manegow.hardwaretester.feature.display

import androidx.annotation.StringRes
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.model.HardwareTestState
import com.manegow.hardwaretester.core.model.TestStatus

enum class ActiveDisplayRunner {
    NONE,
    SOLID_COLORS,
    TOUCH_GRID,
    MULTI_TOUCH,
    REFRESH_RATE,
    SWEEP_GRADIENT,
    CHECKERBOARD
}

sealed interface DisplayDetailText {
    data class Resource(
        @StringRes val resId: Int,
        val args: List<Any> = emptyList()
    ) : DisplayDetailText

    data class Literal(val value: String) : DisplayDetailText
}

data class DisplayUiState(
    val config: DisplayTouchConfig = DisplayTouchConfig(),
    val activeRunner: ActiveDisplayRunner = ActiveDisplayRunner.NONE,
    val solidColorIndex: Int = 0,
    val visitedSolidColors: Set<SolidColorStep> = emptySet(),
    val touchedCellIndices: Set<Int> = emptySet(),
    val maxSimultaneousTouches: Int = 0,
    val measuredHz: Int = 0,
    val refreshSampleCount: Int = 0,
    val sweepCompleted: Boolean = false,
    val checkerboardInspected: Boolean = false,
    val manualOverrides: Map<DisplaySubTestType, SubTestStatus> = emptyMap(),
    val lastRecordedStatus: TestStatus = TestStatus.UNTESTED
) {
    val currentSolidColor: SolidColorStep
        get() = SolidColorStep.entries[solidColorIndex.coerceIn(0, SolidColorStep.entries.lastIndex)]

    val isLastSolidColor: Boolean
        get() = solidColorIndex >= SolidColorStep.entries.lastIndex

    val allTouchCellsCovered: Boolean
        get() = config.totalCells > 0 && touchedCellIndices.size >= config.totalCells

    val multiTouchPassed: Boolean
        get() = maxSimultaneousTouches >= config.minMultiTouchPointers

    val resolvedDetails: Map<DisplaySubTestType, DisplayDetailText>
        get() = DisplaySubTestType.entries.associateWith { type ->
            when (type) {
                DisplaySubTestType.SOLID_COLORS -> DisplayDetailText.Resource(
                    resId = R.string.display_detail_solid_colors,
                    args = listOf(visitedSolidColors.size, SolidColorStep.entries.size)
                )
                DisplaySubTestType.TOUCH_GRID -> DisplayDetailText.Resource(
                    resId = R.string.display_detail_touch_grid,
                    args = listOf(touchedCellIndices.size, config.totalCells)
                )
                DisplaySubTestType.MULTI_TOUCH -> {
                    if (maxSimultaneousTouches > 0) {
                        DisplayDetailText.Resource(
                            resId = R.string.display_detail_multitouch_max,
                            args = listOf(maxSimultaneousTouches, config.minMultiTouchPointers)
                        )
                    } else {
                        DisplayDetailText.Resource(R.string.display_detail_multitouch_none)
                    }
                }
                DisplaySubTestType.REFRESH_RATE -> {
                    if (measuredHz > 0) {
                        DisplayDetailText.Resource(
                            resId = R.string.display_detail_refresh_hz,
                            args = listOf(measuredHz)
                        )
                    } else {
                        DisplayDetailText.Resource(R.string.display_detail_refresh_none)
                    }
                }
                DisplaySubTestType.SWEEP_GRADIENT -> {
                    if (sweepCompleted) {
                        DisplayDetailText.Resource(R.string.common_sweep_completed)
                    } else {
                        DisplayDetailText.Resource(R.string.status_pending)
                    }
                }
                DisplaySubTestType.CHECKERBOARD -> {
                    if (checkerboardInspected) {
                        DisplayDetailText.Resource(R.string.display_detail_checkerboard_inspected)
                    } else {
                        DisplayDetailText.Resource(R.string.status_pending)
                    }
                }
            }
        }

    val resolvedItems: List<DisplaySubTestItem>
        get() = DisplaySubTestType.entries.map { type ->
            val autoStatus = when (type) {
                DisplaySubTestType.SOLID_COLORS -> {
                    if (visitedSolidColors.containsAll(SolidColorStep.entries.toSet())) {
                        SubTestStatus.PASSED
                    } else {
                        SubTestStatus.PENDING
                    }
                }
                DisplaySubTestType.TOUCH_GRID -> {
                    if (allTouchCellsCovered) {
                        SubTestStatus.PASSED
                    } else {
                        SubTestStatus.PENDING
                    }
                }
                DisplaySubTestType.MULTI_TOUCH -> {
                    if (multiTouchPassed) {
                        SubTestStatus.PASSED
                    } else {
                        SubTestStatus.PENDING
                    }
                }
                DisplaySubTestType.REFRESH_RATE -> {
                    if (refreshSampleCount > 0 && measuredHz > 0) {
                        SubTestStatus.PASSED
                    } else {
                        SubTestStatus.PENDING
                    }
                }
                DisplaySubTestType.SWEEP_GRADIENT -> {
                    if (sweepCompleted) {
                        SubTestStatus.PASSED
                    } else {
                        SubTestStatus.PENDING
                    }
                }
                DisplaySubTestType.CHECKERBOARD -> {
                    if (checkerboardInspected) {
                        SubTestStatus.PASSED
                    } else {
                        SubTestStatus.PENDING
                    }
                }
            }

            val finalStatus = manualOverrides[type] ?: autoStatus

            DisplaySubTestItem(
                type = type,
                status = finalStatus,
                detailText = ""
            )
        }

    val passedCount: Int get() = resolvedItems.count { it.status == SubTestStatus.PASSED }
    val failedCount: Int get() = resolvedItems.count { it.status == SubTestStatus.FAILED }

    val moduleTestState: HardwareTestState
        get() = when {
            activeRunner != ActiveDisplayRunner.NONE -> HardwareTestState.RUNNING
            lastRecordedStatus == TestStatus.PASSED -> HardwareTestState.PASSED
            lastRecordedStatus == TestStatus.FAILED -> HardwareTestState.FAILED
            failedCount > 0 || passedCount > 0 || visitedSolidColors.isNotEmpty() || touchedCellIndices.isNotEmpty() ->
                HardwareTestState.RUNNING
            else -> HardwareTestState.IDLE
        }
}
