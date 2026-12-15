package com.manegow.hardwaretester.feature.display

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manegow.hardwaretester.core.model.TestStatus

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
                onDone = viewModel::closeRunner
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
        onMarkModulePassed = { viewModel.markModuleResult(TestStatus.PASSED) },
        onMarkModuleFailed = { viewModel.markModuleResult(TestStatus.FAILED) }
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
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pantalla y Táctil") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Regresar"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onResetAll) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reiniciar pruebas de pantalla"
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
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Completadas: ${state.passedCount}/${state.resolvedItems.size} • Fallas: ${state.failedCount}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Toca Probar en cada revisión para inspeccionar el panel o el táctil.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                items(state.resolvedItems, key = { it.type.name }) { item ->
                    val statusText = when (item.status) {
                        SubTestStatus.PASSED -> "Completado"
                        SubTestStatus.FAILED -> "Con falla"
                        SubTestStatus.PENDING -> "Pendiente"
                    }

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = item.type.title,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (item.detailText.isNotBlank()) {
                                        "$statusText • ${item.detailText}"
                                    } else {
                                        statusText
                                    },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }

                            Button(
                                onClick = { onStartSubTest(item.type) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                                Text("Probar")
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Registro general del módulo: ${state.lastRecordedStatus.name}",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onMarkModuleFailed,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Marcar falla")
                }
                Button(
                    onClick = onMarkModulePassed,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Marcar aprobado")
                }
            }
        }
    }
}

@Composable
private fun SolidColorRunnerOverlay(
    step: SolidColorStep,
    stepNumber: Int,
    totalSteps: Int,
    onNextColor: () -> Unit,
    onMarkFailed: () -> Unit,
    onExit: () -> Unit
) {
    val contentColor = if (step.usesLightForeground) Color.White else Color.Black
    val pillBg = if (step.usesLightForeground) {
        Color.Black.copy(alpha = 0.35f)
    } else {
        Color.White.copy(alpha = 0.55f)
    }
    var controlsVisible by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(step.color)
            .clickable(onClick = onNextColor)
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
                    color = pillBg,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.clickable(onClick = onNextColor)
                ) {
                    Text(
                        text = "${step.label} ($stepNumber/$totalSteps) • Toca pantalla",
                        color = contentColor,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Surface(
                    color = pillBg,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.clickable { controlsVisible = !controlsVisible }
                ) {
                    Text(
                        text = if (controlsVisible) "Ocultar" else "Controles",
                        color = contentColor,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (controlsVisible) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = pillBg,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.clickable(onClick = onMarkFailed)
                    ) {
                        Text(
                            text = "Marcar falla",
                            color = contentColor,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        color = pillBg,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.clickable(onClick = onExit)
                    ) {
                        Text(
                            text = "Salir",
                            color = contentColor,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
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
        val col = ((offset.x / gridSize.width) * config.gridColumns)
            .toInt()
            .coerceIn(0, config.gridColumns - 1)
        val row = ((offset.y / gridSize.height) * config.gridRows)
            .toInt()
            .coerceIn(0, config.gridRows - 1)
        return row * config.gridColumns + col
    }

    Box(
        modifier = Modifier.fillMaxSize()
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
                                .fillMaxSize()
                                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                .background(
                                    if (isTouched) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface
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
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                shape = MaterialTheme.shapes.small
            ) {
                Text(
                    text = if (allCovered) {
                        "Completo (${touchedCellIndices.size}/${config.totalCells})"
                    } else {
                        "Táctil: ${touchedCellIndices.size}/${config.totalCells}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.clickable(onClick = onMarkFailed)
                ) {
                    Text(
                        text = "Falla",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.clickable(onClick = onDone)
                ) {
                    Text(
                        text = "Listo",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121417))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        when (event.type) {
                            PointerEventType.Press,
                            PointerEventType.Move,
                            PointerEventType.Release -> {
                                event.changes.forEach { change ->
                                    if (change.pressed) {
                                        activePointers[change.id.value] = change.position
                                    } else {
                                        activePointers.remove(change.id.value)
                                    }
                                }
                            }
                            else -> {
                                event.changes.forEach { change ->
                                    if (!change.pressed) {
                                        activePointers.remove(change.id.value)
                                    }
                                }
                            }
                        }
                        if (activePointers.isNotEmpty()) {
                            onActivePointersChanged(activePointers.size)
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
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx())
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = "Activos: ${activePointers.size} • Máx: $maxSimultaneousTouches (mín. $minPointers)",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.clickable(onClick = onMarkFailed)
                    ) {
                        Text(
                            text = "Falla",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.clickable(onClick = onDone)
                    ) {
                        Text(
                            text = "Listo",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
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
                text = "Tasa de refresco (Hz / FPS)",
                style = MaterialTheme.typography.titleLarge
            )
            OutlinedButton(onClick = onMarkFailed) {
                Text("Falla")
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (measuredHz > 0) "$measuredHz Hz" else "Midiendo...",
                style = MaterialTheme.typography.displayMedium
            )
            Text(
                text = "Muestras de cuadro: $samplesCount",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Listo")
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
                color = Color.Black.copy(alpha = 0.65f),
                shape = MaterialTheme.shapes.small
            ) {
                Text(
                    text = if (sweepCompleted) "Barrido completado" else "Observando barrido...",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.clickable(onClick = onMarkFailed)
                ) {
                    Text(
                        text = "Falla",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.clickable(onClick = onDone)
                ) {
                    Text(
                        text = "Listo",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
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
                color = Color.Black.copy(alpha = 0.72f),
                shape = MaterialTheme.shapes.small
            ) {
                Text(
                    text = "Patrón ${columns}x${rows}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.clickable(onClick = onMarkFailed)
                ) {
                    Text(
                        text = "Falla",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.clickable(onClick = onDone)
                ) {
                    Text(
                        text = "Listo",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
