package com.manegow.hardwaretester.feature.burnin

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
import kotlin.time.Duration.Companion.milliseconds

enum class OledRefreshMode(
    @StringRes val labelRes: Int,
    @StringRes val detailRes: Int
) {
    GRAY_SWEEP(
        labelRes = R.string.oled_mode_gray_sweep_label,
        detailRes = R.string.oled_mode_gray_sweep_detail
    ),
    SHIFTING_GRID(
        labelRes = R.string.oled_mode_shifting_grid_label,
        detailRes = R.string.oled_mode_shifting_grid_detail
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OledBurnInScreen(
    onNavigateBack: () -> Unit,
    @SuppressLint("ModifierParameter") modifier: Modifier = Modifier
) {
    val durationsSeconds = remember { listOf(60, 180, 300) }
    var selectedMode by remember { mutableStateOf(OledRefreshMode.GRAY_SWEEP) }
    var selectedDuration by remember { mutableIntStateOf(180) }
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

    LaunchedEffect(isRunning, selectedDuration) {
        if (!isRunning) return@LaunchedEffect
        delay((selectedDuration * 1_000L).milliseconds)
        isRunning = false
    }

    if (isRunning) {
        Dialog(
            onDismissRequest = { isRunning = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            OledRefreshCanvas(
                mode = selectedMode,
                onStop = { isRunning = false }
            )
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.oled_title)) },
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
                        text = stringResource(R.string.oled_section_mode),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OledRefreshMode.entries.forEach { mode ->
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
                        text = stringResource(R.string.oled_section_duration),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        durationsSeconds.forEach { sec ->
                            FilterChip(
                                selected = sec == selectedDuration,
                                onClick = { selectedDuration = sec },
                                label = {
                                    Text(stringResource(R.string.common_duration_minutes, sec / 60))
                                }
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
                        text = stringResource(R.string.oled_warning_text),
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
                    text = stringResource(R.string.oled_start_cycle, selectedDuration / 60),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun OledRefreshCanvas(
    mode: OledRefreshMode,
    onStop: () -> Unit
) {
    val grays = remember {
        listOf(
            Color(0xFF1C1C1C),
            Color(0xFF3A3A3A),
            Color(0xFF5E5E5E),
            Color(0xFF8A8A8A),
            Color(0xFF5E5E5E),
            Color(0xFF3A3A3A)
        )
    }
    var tick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(mode) {
        val stepMs = if (mode == OledRefreshMode.GRAY_SWEEP) 900L else 60L
        while (true) {
            delay(stepMs.milliseconds)
            tick += 1L
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (mode == OledRefreshMode.GRAY_SWEEP) grays[(tick % grays.size).toInt()]
                else Color(0xFF121212)
            )
            .clickable(onClick = onStop)
    ) {
        if (mode == OledRefreshMode.SHIFTING_GRID) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stripeWidth = 48f
                val offset = (tick * 6f) % (stripeWidth * 2f)
                var x = -stripeWidth * 2f + offset
                while (x < size.width + stripeWidth) {
                    drawRect(
                        color = Color(0xFF4A4A4A),
                        topLeft = Offset(x, 0f),
                        size = Size(stripeWidth, size.height)
                    )
                    x += stripeWidth * 2f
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
