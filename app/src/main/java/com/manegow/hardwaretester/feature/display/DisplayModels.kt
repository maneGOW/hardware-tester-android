package com.manegow.hardwaretester.feature.display

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.manegow.hardwaretester.R

enum class DisplaySubTestType(
    @StringRes val titleRes: Int,
    @StringRes val instructionRes: Int
) {
    SOLID_COLORS(
        titleRes = R.string.display_subtest_solid_colors_title,
        instructionRes = R.string.display_subtest_solid_colors_instruction
    ),
    TOUCH_GRID(
        titleRes = R.string.display_subtest_touch_grid_title,
        instructionRes = R.string.display_subtest_touch_grid_instruction
    ),
    MULTI_TOUCH(
        titleRes = R.string.display_subtest_multi_touch_title,
        instructionRes = R.string.display_subtest_multi_touch_instruction
    ),
    REFRESH_RATE(
        titleRes = R.string.display_subtest_refresh_rate_title,
        instructionRes = R.string.display_subtest_refresh_rate_instruction
    ),
    SWEEP_GRADIENT(
        titleRes = R.string.display_subtest_sweep_gradient_title,
        instructionRes = R.string.display_subtest_sweep_gradient_instruction
    ),
    CHECKERBOARD(
        titleRes = R.string.display_subtest_checkerboard_title,
        instructionRes = R.string.display_subtest_checkerboard_instruction
    )
}

enum class SubTestStatus {
    PENDING,
    PASSED,
    FAILED
}

enum class SolidColorStep(
    @StringRes val labelRes: Int,
    val color: Color,
    val usesLightForeground: Boolean
) {
    RED(R.string.display_color_red, Color(0xFFD32F2F), usesLightForeground = true),
    GREEN(R.string.display_color_green, Color(0xFF2E7D32), usesLightForeground = true),
    BLUE(R.string.display_color_blue, Color(0xFF1565C0), usesLightForeground = true),
    WHITE(R.string.display_color_white, Color(0xFFFFFFFF), usesLightForeground = false),
    BLACK(R.string.display_color_black, Color(0xFF000000), usesLightForeground = true)
}

data class DisplayTouchConfig(
    val gridColumns: Int = 5,
    val gridRows: Int = 8,
    val minMultiTouchPointers: Int = 2,
    val checkerboardColumns: Int = 8,
    val checkerboardRows: Int = 14
) {
    val totalCells: Int get() = gridColumns * gridRows
}

data class DisplaySubTestItem(
    val type: DisplaySubTestType,
    val status: SubTestStatus = SubTestStatus.PENDING,
    val detailText: String = ""
)
