package com.manegow.hardwaretester.feature.display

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
            val detail = when (type) {
                DisplaySubTestType.SOLID_COLORS ->
                    "Colores: ${visitedSolidColors.size}/${SolidColorStep.entries.size}"
                DisplaySubTestType.TOUCH_GRID ->
                    "Celdas: ${touchedCellIndices.size}/${config.totalCells}"
                DisplaySubTestType.MULTI_TOUCH ->
                    if (maxSimultaneousTouches > 0) {
                        "Máx. dedos: $maxSimultaneousTouches (mín. ${config.minMultiTouchPointers})"
                    } else {
                        "Sin toques"
                    }
                DisplaySubTestType.REFRESH_RATE ->
                    if (measuredHz > 0) "Medido: $measuredHz Hz" else "Sin medición"
                DisplaySubTestType.SWEEP_GRADIENT ->
                    if (sweepCompleted) "Barrido completado" else "Pendiente"
                DisplaySubTestType.CHECKERBOARD ->
                    if (checkerboardInspected) "Patrón revisado" else "Pendiente"
            }

            DisplaySubTestItem(
                type = type,
                status = finalStatus,
                detailText = detail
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