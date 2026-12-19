package com.manegow.hardwaretester.feature.cleaner

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.ui.theme.HardwareTesterTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeakerCleanerScreen(
    uiState: SpeakerCleanerUiState,
    onSelectMode: (SpeakerCleanMode) -> Unit,
    onSelectDuration: (Int) -> Unit,
    onStartCleaning: () -> Unit,
    onStopCleaning: () -> Unit,
    onNavigateBack: () -> Unit,
    @SuppressLint("ModifierParameter") modifier: Modifier = Modifier
) {
    val durationOptions = remember { listOf(15, 30, 60) }
    val currentIsRunning by rememberUpdatedState(uiState.isRunning)
    val currentOnStop by rememberUpdatedState(onStopCleaning)

    DisposableEffect(Unit) {
        onDispose {
            if (currentIsRunning) {
                currentOnStop()
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.cleaner_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (uiState.isRunning) {
                                onStopCleaning()
                            }
                            onNavigateBack()
                        }
                    ) {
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
            StatusCard(
                mode = uiState.selectedMode,
                remainingSeconds = uiState.remainingSeconds,
                progress = uiState.progress,
                isRunning = uiState.isRunning
            )

            ModeSelectorSection(
                selectedMode = uiState.selectedMode,
                enabled = !uiState.isRunning,
                onSelectMode = onSelectMode
            )

            DurationSelectorSection(
                options = durationOptions,
                selectedDuration = uiState.selectedDurationSeconds,
                enabled = !uiState.isRunning,
                onSelectDuration = onSelectDuration
            )

            WarningBanner()

            Spacer(modifier = Modifier.height(4.dp))

            if (uiState.isRunning) {
                Button(
                    onClick = onStopCleaning,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.cleaner_stop_cleaning),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                Button(
                    onClick = onStartCleaning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.cleaner_start_cleaning),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusCard(
    mode: SpeakerCleanMode,
    remainingSeconds: Int,
    progress: Float,
    isRunning: Boolean
) {
    val modeLabel = stringResource(mode.labelRes)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isRunning) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = if (isRunning) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )

            Text(
                text = formatSeconds(remainingSeconds),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = if (isRunning) {
                    stringResource(R.string.cleaner_emitting_mode, modeLabel)
                } else {
                    stringResource(R.string.cleaner_ready_to_start)
                },
                style = MaterialTheme.typography.titleMedium
            )

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModeSelectorSection(
    selectedMode: SpeakerCleanMode,
    enabled: Boolean,
    onSelectMode: (SpeakerCleanMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.cleaner_section_mode),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SpeakerCleanMode.entries.forEach { mode ->
                FilterChip(
                    selected = mode == selectedMode,
                    onClick = { onSelectMode(mode) },
                    enabled = enabled,
                    label = {
                        Text(
                            text = stringResource(mode.labelRes),
                            maxLines = 1
                        )
                    }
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

@Composable
private fun DurationSelectorSection(
    options: List<Int>,
    selectedDuration: Int,
    enabled: Boolean,
    onSelectDuration: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.cleaner_section_timer),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { seconds ->
                FilterChip(
                    selected = seconds == selectedDuration,
                    onClick = { onSelectDuration(seconds) },
                    enabled = enabled,
                    label = { Text(stringResource(R.string.common_duration_seconds, seconds)) }
                )
            }
        }
    }
}

@Composable
private fun WarningBanner() {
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
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null
            )
            Text(
                text = stringResource(R.string.cleaner_warning_text),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

private fun formatSeconds(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(mins, secs)
}

@Preview(showBackground = true)
@Composable
private fun SpeakerCleanerScreenPreview() {
    HardwareTesterTheme {
        SpeakerCleanerScreen(
            uiState = SpeakerCleanerUiState(),
            onSelectMode = {},
            onSelectDuration = {},
            onStartCleaning = {},
            onStopCleaning = {},
            onNavigateBack = {}
        )
    }
}
