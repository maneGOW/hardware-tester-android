package com.manegow.hardwaretester.feature.display

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Gradient
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Pinch
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.model.HardwareTestState
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.ui.theme.HardwareTesterTheme

@Composable
fun DisplayTestScreen(
    onNavigateBack: () -> Unit,
    viewModel: DisplayViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    when (state.activeRunner) {
        ActiveDisplayRunner.SOLID_COLORS -> {
            ImmersiveSystemBarsEffect()
            SolidColorRunnerOverlay(
                step = state.currentSolidColor,
                stepNumber = state.solidColorIndex + 1,
                totalSteps = SolidColorStep.entries.size,
                isLastStep = state.isLastSolidColor,
                onNextColor = viewModel::nextSolidColor,
                onMarkFailed = { viewModel.markSubTestFailed(DisplaySubTestType.SOLID_COLORS) },
                onExit = viewModel::closeRunner
            )
            return
        }

        ActiveDisplayRunner.TOUCH_GRID -> {
            ImmersiveSystemBarsEffect()
            TouchGridRunnerOverlay(
                config = state.config,
                touchedCellIndices = state.touchedCellIndices,
                allCovered = state.allTouchCellsCovered,
                onMarkCell = viewModel::markTouchCell,
                onMarkFailed = { viewModel.markSubTestFailed(DisplaySubTestType.TOUCH_GRID) },
                onDone = viewModel::closeRunner
            )
            return
        }

        ActiveDisplayRunner.MULTI_TOUCH -> {
            ImmersiveSystemBarsEffect()
            MultiTouchRunnerOverlay(
                minPointers = state.config.minMultiTouchPointers,
                maxSimultaneousTouches = state.maxSimultaneousTouches,
                onActivePointersChanged = viewModel::onActivePointersChanged,
                onMarkFailed = { viewModel.markSubTestFailed(DisplaySubTestType.MULTI_TOUCH) },
                onDone = viewModel::closeRunner
            )
            return
        }

        ActiveDisplayRunner.REFRESH_RATE -> {
            ImmersiveSystemBarsEffect()
            RefreshRateRunnerOverlay(
                measuredHz = state.measuredHz,
                samplesCount = state.refreshSampleCount,
                onSample = viewModel::onRefreshSample,
                onMarkFailed = { viewModel.markSubTestFailed(DisplaySubTestType.REFRESH_RATE) },
                onDone = viewModel::closeRunner
            )
            return
        }

        ActiveDisplayRunner.SWEEP_GRADIENT -> {
            ImmersiveSystemBarsEffect()
            SweepRunnerOverlay(
                sweepCompleted = state.sweepCompleted,
                onSweepCompleted = viewModel::onSweepCompleted,
                onMarkFailed = { viewModel.markSubTestFailed(DisplaySubTestType.SWEEP_GRADIENT) },
                onDone = viewModel::closeRunner
            )
            return
        }

        ActiveDisplayRunner.CHECKERBOARD -> {
            ImmersiveSystemBarsEffect()
            CheckerboardRunnerOverlay(
                columns = state.config.checkerboardColumns,
                rows = state.config.checkerboardRows,
                onMarkFailed = { viewModel.markSubTestFailed(DisplaySubTestType.CHECKERBOARD) },
                onDone = viewModel::completeCheckerboardInspection
            )
            return
        }

        ActiveDisplayRunner.NONE -> Unit
    }

    DisplaySelectorContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onResetAll = viewModel::resetAllTests,
        onStartSubTest = { type ->
            when (type) {
                DisplaySubTestType.SOLID_COLORS -> viewModel.openSolidColorRunner()
                DisplaySubTestType.TOUCH_GRID -> viewModel.openTouchGridRunner()
                DisplaySubTestType.MULTI_TOUCH -> viewModel.openMultiTouchRunner()
                DisplaySubTestType.REFRESH_RATE -> viewModel.openRefreshRateRunner()
                DisplaySubTestType.SWEEP_GRADIENT -> viewModel.openSweepRunner()
                DisplaySubTestType.CHECKERBOARD -> viewModel.openCheckerboardRunner()
            }
        },
        onMarkModulePassed = {
            viewModel.markModuleResult(TestStatus.PASSED)
            onNavigateBack()
        },
        onMarkModuleFailed = {
            viewModel.markModuleResult(TestStatus.FAILED)
        }
    )
}

@Composable
private fun ImmersiveSystemBarsEffect() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.let {
            it.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            it.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

private fun DisplayDetailText.resolve(context: Context): String = when (this) {
    is DisplayDetailText.Literal -> value
    is DisplayDetailText.Resource -> {
        if (args.isEmpty()) context.getString(resId)
        else context.getString(resId, *args.toTypedArray())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DisplaySelectorContent(
    state: DisplayUiState,
    onNavigateBack: () -> Unit,
    onResetAll: () -> Unit,
    onStartSubTest: (DisplaySubTestType) -> Unit,
    onMarkModulePassed: () -> Unit,
    onMarkModuleFailed: () -> Unit
) {
    val context = LocalContext.current
    val totalSubTests = state.resolvedItems.size.coerceAtLeast(1)
    val reviewedCount = state.resolvedItems.count { it.status != SubTestStatus.PENDING }
    val pendingCount = (state.resolvedItems.size - reviewedCount).coerceAtLeast(0)
    val progress = reviewedCount.toFloat() / totalSubTests.toFloat()

    val moduleStatusLabel = when (state.lastRecordedStatus) {
        TestStatus.UNTESTED -> stringResource(R.string.common_unregistered)
        TestStatus.PASSED -> stringResource(R.string.status_passed)
        TestStatus.FAILED -> stringResource(R.string.status_failed)
    }

    val testStateLabel = when (state.moduleTestState) {
        HardwareTestState.IDLE -> stringResource(R.string.status_idle)
        HardwareTestState.RUNNING -> stringResource(R.string.status_running)
        HardwareTestState.PASSED -> stringResource(R.string.status_passed)
        HardwareTestState.FAILED -> stringResource(R.string.status_failed)
        HardwareTestState.UNSUPPORTED -> stringResource(R.string.status_unsupported)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.display_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(
                                R.string.display_subtitle,
                                testStateLabel,
                                moduleStatusLabel
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.common_nav_back),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onResetAll) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.display_cd_reset),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "display_summary") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.display_summary_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(
                                        R.string.dashboard_progress_reviewed,
                                        reviewedCount,
                                        state.resolvedItems.size
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp),
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DisplayCounterPill(
                                    label = stringResource(R.string.status_ok),
                                    count = state.passedCount,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                DisplayCounterPill(
                                    label = stringResource(R.string.status_fail),
                                    count = state.failedCount,
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                DisplayCounterPill(
                                    label = stringResource(R.string.status_pending_plural),
                                    count = pendingCount,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                items(state.resolvedItems, key = { it.type.name }) { item ->
                    val (statusLabel, badgeContainer, badgeContent, statusIcon) = when (item.status) {
                        SubTestStatus.PASSED -> DisplayBadgeStyle(
                            label = stringResource(R.string.status_ok),
                            container = MaterialTheme.colorScheme.primaryContainer,
                            content = MaterialTheme.colorScheme.onPrimaryContainer,
                            icon = Icons.Rounded.CheckCircle
                        )
                        SubTestStatus.FAILED -> DisplayBadgeStyle(
                            label = stringResource(R.string.status_fail),
                            container = MaterialTheme.colorScheme.errorContainer,
                            content = MaterialTheme.colorScheme.onErrorContainer,
                            icon = Icons.Rounded.Error
                        )
                        SubTestStatus.PENDING -> DisplayBadgeStyle(
                            label = stringResource(R.string.status_pending),
                            container = MaterialTheme.colorScheme.surfaceContainerHighest,
                            content = MaterialTheme.colorScheme.onSurfaceVariant,
                            icon = Icons.Outlined.RadioButtonUnchecked
                        )
                    }

                    val resolvedDetailText = state.resolvedDetails[item.type]?.resolve(context).orEmpty()
                    val cleanDetail = (resolvedDetailText.ifBlank { item.detailText })
                        .trim()
                        .takeIf { item.status != SubTestStatus.PENDING && it.isNotEmpty() }

                    Card(
                        onClick = { onStartSubTest(item.type) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = subTestIcon(item.type),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(item.type.titleRes),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = badgeContainer,
                                        contentColor = badgeContent
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = statusIcon,
                                                contentDescription = null,
                                                tint = badgeContent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = statusLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = badgeContent
                                            )
                                        }
                                    }

                                    if (cleanDetail != null) {
                                        Text(
                                            text = cleanDetail,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = { onStartSubTest(item.type) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.common_test))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onMarkModuleFailed,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.common_failed))
                }
                Button(
                    onClick = onMarkModulePassed,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.common_passed))
                }
            }
        }
    }
}

@Composable
private fun DisplayCounterPill(
    label: String,
    count: Int,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        contentColor = contentColor
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class DisplayBadgeStyle(
    val label: String,
    val container: Color,
    val content: Color,
    val icon: ImageVector
)

private fun subTestIcon(type: DisplaySubTestType): ImageVector {
    return when (type) {
        DisplaySubTestType.SOLID_COLORS -> Icons.Outlined.Palette
        DisplaySubTestType.TOUCH_GRID -> Icons.Outlined.GridView
        DisplaySubTestType.MULTI_TOUCH -> Icons.Outlined.Pinch
        DisplaySubTestType.REFRESH_RATE -> Icons.Outlined.Speed
        DisplaySubTestType.SWEEP_GRADIENT -> Icons.Outlined.Gradient
        DisplaySubTestType.CHECKERBOARD -> Icons.Outlined.GridOn
    }
}

@Composable
private fun SolidColorRunnerOverlay(
    step: SolidColorStep,
    stepNumber: Int,
    totalSteps: Int,
    isLastStep: Boolean,
    onNextColor: () -> Unit,
    onMarkFailed: () -> Unit,
    onExit: () -> Unit
) {
    val contentColor = if (step.usesLightForeground) Color.White else Color.Black
    val pillBg = if (step.usesLightForeground) {
        Color.Black.copy(alpha = 0.55f)
    } else {
        Color.White.copy(alpha = 0.72f)
    }
    var controlsVisible by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(step.color)
            .pointerInput(onNextColor) {
                detectTapGestures { onNextColor() }
            }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = if (isLastStep) onExit else onNextColor,
                    color = pillBg,
                    contentColor = contentColor,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    val actionLabel = if (isLastStep) {
                        stringResource(R.string.display_solid_finished_exit)
                    } else {
                        stringResource(R.string.display_solid_next)
                    }
                    Text(
                        text = stringResource(
                            R.string.display_solid_step_label,
                            stringResource(step.labelRes),
                            stepNumber,
                            totalSteps,
                            actionLabel
                        ),
                        color = contentColor,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                Surface(
                    onClick = { controlsVisible = !controlsVisible },
                    color = pillBg,
                    contentColor = contentColor,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (controlsVisible) {
                                Icons.Outlined.VisibilityOff
                            } else {
                                Icons.Outlined.Visibility
                            },
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (controlsVisible) {
                                stringResource(R.string.display_hide_controls)
                            } else {
                                stringResource(R.string.display_show_controls)
                            },
                            color = contentColor,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            if (controlsVisible) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = onMarkFailed,
                        color = pillBg,
                        contentColor = contentColor,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.common_mark_failed),
                                color = contentColor,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    Surface(
                        onClick = onExit,
                        color = pillBg,
                        contentColor = contentColor,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.display_exit),
                                color = contentColor,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TouchGridRunnerOverlay(
    config: DisplayTouchConfig,
    touchedCellIndices: Set<Int>,
    allCovered: Boolean,
    onMarkCell: (Int) -> Unit,
    onMarkFailed: () -> Unit,
    onDone: () -> Unit
) {
    var gridSize by remember { mutableStateOf(IntSize.Zero) }

    fun cellIndexAt(offset: Offset): Int? {
        if (gridSize.width <= 0 || gridSize.height <= 0) return null
        if (config.gridColumns <= 0 || config.gridRows <= 0) return null
        val col = ((offset.x / gridSize.width) * config.gridColumns)
            .toInt()
            .coerceIn(0, config.gridColumns - 1)
        val row = ((offset.y / gridSize.height) * config.gridRows)
            .toInt()
            .coerceIn(0, config.gridRows - 1)
        val idx = row * config.gridColumns + col
        return idx.takeIf { it in 0 until config.totalCells }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { gridSize = it }
                .pointerInput(config.gridColumns, config.gridRows) {
                    detectTapGestures { offset ->
                        cellIndexAt(offset)?.let(onMarkCell)
                    }
                }
                .pointerInput(config.gridColumns, config.gridRows) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        cellIndexAt(change.position)?.let(onMarkCell)
                    }
                }
        ) {
            for (row in 0 until config.gridRows) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    for (col in 0 until config.gridColumns) {
                        val idx = row * config.gridColumns + col
                        val isTouched = idx in touchedCellIndices
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .border(0.5.dp, MaterialTheme.colorScheme.outline)
                                .background(
                                    if (isTouched) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    }
                                )
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = if (allCovered) {
                        stringResource(
                            R.string.display_touch_complete,
                            touchedCellIndices.size,
                            config.totalCells
                        )
                    } else {
                        stringResource(
                            R.string.display_touch_progress,
                            touchedCellIndices.size,
                            config.totalCells
                        )
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = onMarkFailed,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.95f),
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.status_fail),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                Surface(
                    onClick = onDone,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.95f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.display_runner_done),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MultiTouchRunnerOverlay(
    minPointers: Int,
    maxSimultaneousTouches: Int,
    onActivePointersChanged: (Int) -> Unit,
    onMarkFailed: () -> Unit,
    onDone: () -> Unit
) {
    val activePointers = remember { mutableStateMapOf<Long, Offset>() }
    var activeCount by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121417))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        activePointers.clear()
                        event.changes.forEach { change ->
                            if (change.pressed) {
                                activePointers[change.id.value] = change.position
                            }
                        }
                        val count = activePointers.size
                        activeCount = count
                        if (count > 0) {
                            onActivePointersChanged(count)
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radiusPx = 44.dp.toPx()
            activePointers.values.forEach { pos ->
                drawCircle(
                    color = Color(0xFF4FC3F7).copy(alpha = 0.35f),
                    radius = radiusPx,
                    center = pos
                )
                drawCircle(
                    color = Color(0xFF4FC3F7),
                    radius = radiusPx,
                    center = pos,
                    style = Stroke(width = 3.dp.toPx())
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.80f),
                contentColor = Color.White,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = stringResource(
                        R.string.display_multitouch_status,
                        activeCount,
                        maxSimultaneousTouches,
                        minPointers
                    ),
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = onMarkFailed,
                    color = Color.Black.copy(alpha = 0.80f),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.status_fail),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                Surface(
                    onClick = onDone,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.display_runner_done),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RefreshRateRunnerOverlay(
    measuredHz: Int,
    samplesCount: Int,
    onSample: (hz: Int, samples: Int) -> Unit,
    onMarkFailed: () -> Unit,
    onDone: () -> Unit
) {
    LaunchedEffect(Unit) {
        var lastFrameNanos = 0L
        var framesInWindow = 0
        var windowStartNanos = 0L
        var totalSamples = 0

        while (true) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos == 0L) {
                    lastFrameNanos = frameNanos
                    windowStartNanos = frameNanos
                } else {
                    framesInWindow++
                    totalSamples++
                    val elapsedNs = frameNanos - windowStartNanos
                    if (elapsedNs >= 500_000_000L) {
                        val hz = ((framesInWindow * 1_000_000_000.0) / elapsedNs)
                            .toInt()
                            .coerceIn(1, 240)
                        onSample(hz, totalSamples)
                        framesInWindow = 0
                        windowStartNanos = frameNanos
                    }
                    lastFrameNanos = frameNanos
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.display_subtest_refresh_rate_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedButton(
                onClick = onMarkFailed,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(stringResource(R.string.status_fail))
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (measuredHz > 0) {
                    stringResource(R.string.display_refresh_hz, measuredHz)
                } else {
                    stringResource(R.string.display_refresh_measuring)
                },
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.display_refresh_samples, samplesCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(stringResource(R.string.display_runner_done))
        }
    }
}

@Composable
private fun SweepRunnerOverlay(
    sweepCompleted: Boolean,
    onSweepCompleted: () -> Unit,
    onMarkFailed: () -> Unit,
    onDone: () -> Unit
) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = LinearEasing)
            )
            onSweepCompleted()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color(0xFF0B0B0B), Color(0xFF232323), Color(0xFF0B0B0B))
                )
            )
    ) {
        val barWidth = 28.dp
        val maxOffset = (maxWidth - barWidth).coerceAtLeast(0.dp)
        val xOffset = maxOffset * progress.value

        Box(
            modifier = Modifier
                .offset(x = xOffset)
                .fillMaxHeight()
                .width(barWidth)
                .background(Color.White.copy(alpha = 0.88f))
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                contentColor = Color.White,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = if (sweepCompleted) {
                        stringResource(R.string.common_sweep_completed)
                    } else {
                        stringResource(R.string.display_sweep_observing)
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = onMarkFailed,
                    color = Color.Black.copy(alpha = 0.78f),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.status_fail),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                Surface(
                    onClick = onDone,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.display_runner_done),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckerboardRunnerOverlay(
    columns: Int,
    rows: Int,
    onMarkFailed: () -> Unit,
    onDone: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val safeCols = columns.coerceAtLeast(1)
            val safeRows = rows.coerceAtLeast(1)
            val cellW = size.width / safeCols
            val cellH = size.height / safeRows

            for (r in 0 until safeRows) {
                for (c in 0 until safeCols) {
                    val isLight = (r + c) % 2 == 0
                    drawRect(
                        color = if (isLight) Color(0xFFE5E5E5) else Color(0xFF1A1A1A),
                        topLeft = Offset(c * cellW, r * cellH),
                        size = Size(cellW, cellH)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.80f),
                contentColor = Color.White,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.display_checkerboard_pattern, columns, rows),
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = onMarkFailed,
                    color = Color.Black.copy(alpha = 0.80f),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.status_fail),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                Surface(
                    onClick = onDone,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.display_runner_done),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Pantalla - Selector inicial")
@Composable
private fun DisplaySelectorInitialPreview() {
    HardwareTesterTheme {
        DisplaySelectorContent(
            state = DisplayUiState(),
            onNavigateBack = {},
            onResetAll = {},
            onStartSubTest = {},
            onMarkModulePassed = {},
            onMarkModuleFailed = {}
        )
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "Pantalla - Con resultados (Dark)"
)
@Composable
private fun DisplaySelectorWithResultsDarkPreview() {
    HardwareTesterTheme(darkTheme = true) {
        DisplaySelectorContent(
            state = DisplayUiState(
                visitedSolidColors = SolidColorStep.entries.toSet(),
                touchedCellIndices = (0 until DisplayTouchConfig().totalCells).toSet(),
                maxSimultaneousTouches = 4,
                measuredHz = 120,
                refreshSampleCount = 24,
                sweepCompleted = true,
                checkerboardInspected = true,
                manualOverrides = mapOf(
                    DisplaySubTestType.MULTI_TOUCH to SubTestStatus.FAILED
                ),
                lastRecordedStatus = TestStatus.FAILED
            ),
            onNavigateBack = {},
            onResetAll = {},
            onStartSubTest = {},
            onMarkModulePassed = {},
            onMarkModuleFailed = {}
        )
    }
}

@Preview(showBackground = true, name = "Runner - Colores sólidos")
@Composable
private fun SolidColorRunnerPreview() {
    HardwareTesterTheme {
        SolidColorRunnerOverlay(
            step = SolidColorStep.entries.first(),
            stepNumber = 1,
            totalSteps = SolidColorStep.entries.size,
            isLastStep = false,
            onNextColor = {},
            onMarkFailed = {},
            onExit = {}
        )
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "Runner - Cuadrícula táctil (Dark)"
)
@Composable
private fun TouchGridRunnerDarkPreview() {
    val config = DisplayTouchConfig()
    val partialTouches = (0 until config.totalCells / 2).toSet()

    HardwareTesterTheme(darkTheme = true) {
        TouchGridRunnerOverlay(
            config = config,
            touchedCellIndices = partialTouches,
            allCovered = false,
            onMarkCell = {},
            onMarkFailed = {},
            onDone = {}
        )
    }
}

@Preview(showBackground = true, name = "Runner - Tasa de refresco")
@Composable
private fun RefreshRateRunnerPreview() {
    HardwareTesterTheme {
        RefreshRateRunnerOverlay(
            measuredHz = 120,
            samplesCount = 24,
            onSample = { _, _ -> },
            onMarkFailed = {},
            onDone = {}
        )
    }
}
