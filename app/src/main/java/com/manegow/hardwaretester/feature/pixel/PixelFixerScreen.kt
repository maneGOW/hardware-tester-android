package com.manegow.hardwaretester.feature.pixel

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.manegow.hardwaretester.R
import kotlinx.coroutines.delay
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

enum class PixelFixMode(
    @StringRes val labelRes: Int,
    @StringRes val detailRes: Int
) {
    RGB_STROBE(
        labelRes = R.string.pixel_mode_rgb_strobe_label,
        detailRes = R.string.pixel_mode_rgb_strobe_detail
    ),
    NOISE_MATRIX(
        labelRes = R.string.pixel_mode_noise_matrix_label,
        detailRes = R.string.pixel_mode_noise_matrix_detail
    ),
    SOLID_SWEEP(
        labelRes = R.string.pixel_mode_solid_sweep_label,
        detailRes = R.string.pixel_mode_solid_sweep_detail
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PixelFixerScreen(
    onNavigateBack: () -> Unit,
    @SuppressLint("ModifierParameter") modifier: Modifier = Modifier
) {
    val durations = remember { listOf(15, 30, 60, 120) }
    var selectedMode by remember { mutableStateOf(PixelFixMode.RGB_STROBE) }
    var selectedDuration by remember { mutableIntStateOf(30) }
    var remainingSeconds by remember { mutableIntStateOf(30) }
    var isRunning by remember { mutableStateOf(false) }

    val view = LocalView.current
    val activity = remember(view) { view.context.findActivity() }

    DisposableEffect(isRunning, activity) {
        val previousKeepScreenOn = view.keepScreenOn
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }

        if (isRunning) {
            view.keepScreenOn = true
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            view.keepScreenOn = previousKeepScreenOn
            if (isRunning) {
                controller?.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(isRunning) {
        if (!isRunning) return@LaunchedEffect
        remainingSeconds = selectedDuration
        while (remainingSeconds > 0 && isRunning) {
            delay(1_000L.milliseconds)
            remainingSeconds -= 1
        }
        isRunning = false
        remainingSeconds = selectedDuration
    }

    if (isRunning) {
        Dialog(
            onDismissRequest = {
                isRunning = false
                remainingSeconds = selectedDuration
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            PixelFixCanvasOverlay(
                mode = selectedMode,
                onStop = {
                    isRunning = false
                    remainingSeconds = selectedDuration
                }
            )
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.pixel_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.common_back)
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.pixel_section_mode),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PixelFixMode.entries.forEach { mode ->
                            FilterChip(
                                selected = mode == selectedMode,
                                onClick = { selectedMode = mode },
                                label = { Text(stringResource(mode.labelRes)) }
                            )
                        }
                    }
                    Text(
                        text = stringResource(selectedMode.detailRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.pixel_section_duration),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        durations.forEach { sec ->
                            FilterChip(
                                selected = sec == selectedDuration,
                                onClick = {
                                    selectedDuration = sec
                                    remainingSeconds = sec
                                },
                                label = { Text(stringResource(R.string.common_duration_seconds, sec)) }
                            )
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null)
                    Text(
                        text = stringResource(R.string.pixel_warning_text),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Button(
                onClick = { isRunning = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.pixel_start_cycle, selectedDuration),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun PixelFixCanvasOverlay(
    mode: PixelFixMode,
    onStop: () -> Unit
) {
    val palette = remember {
        listOf(Color.Red, Color.Green, Color.Blue, Color.White, Color.Black)
    }
    var tick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(mode) {
        val frameDelay = when (mode) {
            PixelFixMode.RGB_STROBE -> 35L
            PixelFixMode.NOISE_MATRIX -> 50L
            PixelFixMode.SOLID_SWEEP -> 250L
        }
        while (true) {
            delay(frameDelay.milliseconds)
            tick += 1L
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (mode == PixelFixMode.NOISE_MATRIX) Color.Black
                else palette[(tick % palette.size).toInt()]
            )
            .clickable(onClick = onStop)
    ) {
        if (mode == PixelFixMode.NOISE_MATRIX) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val rng = Random(tick)
                val cell = 36f
                val cols = (size.width / cell).toInt().coerceAtLeast(1)
                val rows = (size.height / cell).toInt().coerceAtLeast(1)
                for (r in 0..rows) {
                    for (c in 0..cols) {
                        val color = palette[rng.nextInt(palette.size)]
                        drawRect(
                            color = color,
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell, cell)
                        )
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
