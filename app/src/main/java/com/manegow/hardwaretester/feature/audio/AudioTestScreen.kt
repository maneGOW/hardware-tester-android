package com.manegow.hardwaretester.feature.audio

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Hearing
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Speaker
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.ui.theme.HardwareTesterTheme
import java.util.Locale
import androidx.compose.ui.platform.LocalLocale

@Composable
fun AudioTestScreen(
    onNavigateBack: () -> Unit,
    viewModel: AudioViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startMicrophoneRecording()
        }
    }

    fun triggerMicRecord() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            viewModel.startMicrophoneRecording()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    AudioTestContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onResetAllTests = viewModel::resetAllTests,
        onOpenSubTest = viewModel::openSubTest,
        onCloseRunner = viewModel::closeRunner,
        onRunAutoOutputTest = viewModel::runAutoOutputTest,
        onOverrideOutputStatus = viewModel::overrideOutputStatus,
        onStartMicRecording = ::triggerMicRecord,
        onPlayRecordedSample = viewModel::playRecordedSample,
        onOverrideMicStatus = viewModel::overrideMicrophoneStatus,
        onMarkModuleFailed = { viewModel.markModuleResult(TestStatus.FAILED) },
        onMarkModulePassed = {
            viewModel.markModuleResult(TestStatus.PASSED)
            onNavigateBack()
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioTestContent(
    state: AudioUiState,
    onNavigateBack: () -> Unit,
    onResetAllTests: () -> Unit,
    onOpenSubTest: (AudioSubTestType) -> Unit,
    onCloseRunner: () -> Unit,
    onRunAutoOutputTest: (Boolean) -> Unit,
    onOverrideOutputStatus: (Boolean, AudioSubTestStatus) -> Unit,
    onStartMicRecording: () -> Unit,
    onPlayRecordedSample: () -> Unit,
    onOverrideMicStatus: (AudioSubTestStatus) -> Unit,
    onMarkModuleFailed: () -> Unit,
    onMarkModulePassed: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (state.activeRunner) {
        ActiveAudioRunner.SPEAKER -> {
            OutputAutoRunnerContent(
                title = stringResource(AudioSubTestType.SPEAKER.titleRes),
                instruction = stringResource(AudioSubTestType.SPEAKER.instructionRes),
                icon = Icons.Outlined.Speaker,
                frequencyHz = state.config.toneFrequencyHz.toInt(),
                durationSec = (state.config.autoToneDurationMs / 1000.0),
                isPlaying = state.isTonePlaying,
                result = state.speakerResult,
                diagnosticNote = state.outputDiagnosticNote,
                onRunAutoTest = { onRunAutoOutputTest(false) },
                onMarkFailed = { onOverrideOutputStatus(false, AudioSubTestStatus.FAILED) },
                onMarkPassed = { onOverrideOutputStatus(false, AudioSubTestStatus.PASSED) },
                onClose = onCloseRunner,
                modifier = modifier
            )
            return
        }

        ActiveAudioRunner.EARPIECE -> {
            OutputAutoRunnerContent(
                title = stringResource(AudioSubTestType.EARPIECE.titleRes),
                instruction = stringResource(AudioSubTestType.EARPIECE.instructionRes),
                icon = Icons.Outlined.Hearing,
                frequencyHz = state.config.toneFrequencyHz.toInt(),
                durationSec = (state.config.autoToneDurationMs / 1000.0),
                isPlaying = state.isTonePlaying,
                result = state.earpieceResult,
                diagnosticNote = state.outputDiagnosticNote,
                onRunAutoTest = { onRunAutoOutputTest(true) },
                onMarkFailed = { onOverrideOutputStatus(true, AudioSubTestStatus.FAILED) },
                onMarkPassed = { onOverrideOutputStatus(true, AudioSubTestStatus.PASSED) },
                onClose = onCloseRunner,
                modifier = modifier
            )
            return
        }

        ActiveAudioRunner.MICROPHONE -> {
            MicrophoneAutoRunnerContent(
                phase = state.micPhase,
                result = state.micResult,
                peakDb = state.micPeakDb,
                minPeakDb = state.config.minMicPeakDb,
                possibleStaticDetected = state.possibleStaticDetected,
                hasListenedToSample = state.hasListenedToSample,
                statusMessage = state.statusMessage,
                onRecordClick = onStartMicRecording,
                onPlayClick = onPlayRecordedSample,
                onMarkFailed = { onOverrideMicStatus(AudioSubTestStatus.FAILED) },
                onMarkPassed = { onOverrideMicStatus(AudioSubTestStatus.PASSED) },
                onClose = onCloseRunner,
                modifier = modifier
            )
            return
        }

        ActiveAudioRunner.NONE -> Unit
    }

    val context = LocalContext.current
    val totalItems = state.resolvedItems.size.coerceAtLeast(1)
    val reviewedCount = state.resolvedItems.count { it.status != AudioSubTestStatus.PENDING }
    val pendingCount = (state.resolvedItems.size - reviewedCount).coerceAtLeast(0)
    val progress = reviewedCount.toFloat() / totalItems.toFloat()

    val moduleStatusLabel = when (state.lastRecordedStatus) {
        TestStatus.UNTESTED -> stringResource(R.string.common_unregistered)
        TestStatus.PASSED -> stringResource(R.string.status_passed)
        TestStatus.FAILED -> stringResource(R.string.status_failed)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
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
                            text = stringResource(R.string.audio_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.audio_session_status, moduleStatusLabel),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.common_back)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onResetAllTests) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.audio_cd_reset)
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
                item(key = "audio_summary") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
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
                                    text = stringResource(R.string.audio_summary_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(
                                        R.string.audio_reviewed_count,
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
                                AudioCounterPill(
                                    label = stringResource(R.string.status_ok),
                                    count = state.passedCount,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                AudioCounterPill(
                                    label = stringResource(R.string.status_fail),
                                    count = state.failedCount,
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                AudioCounterPill(
                                    label = stringResource(R.string.status_pending),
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
                        AudioSubTestStatus.PASSED -> AudioBadgeStyle(
                            label = stringResource(R.string.status_ok),
                            container = MaterialTheme.colorScheme.primaryContainer,
                            content = MaterialTheme.colorScheme.onPrimaryContainer,
                            icon = Icons.Rounded.CheckCircle
                        )
                        AudioSubTestStatus.FAILED -> AudioBadgeStyle(
                            label = stringResource(R.string.status_fail),
                            container = MaterialTheme.colorScheme.errorContainer,
                            content = MaterialTheme.colorScheme.onErrorContainer,
                            icon = Icons.Rounded.Error
                        )
                        AudioSubTestStatus.PENDING -> AudioBadgeStyle(
                            label = stringResource(R.string.status_pending),
                            container = MaterialTheme.colorScheme.surfaceContainerHighest,
                            content = MaterialTheme.colorScheme.onSurfaceVariant,
                            icon = Icons.Outlined.RadioButtonUnchecked
                        )
                    }

                    val resolvedDetail = when (val detail = state.resolvedDetails[item.type]) {
                        is AudioDetailText.Resource -> {
                            if (detail.args.isEmpty()) stringResource(detail.resId)
                            else stringResource(detail.resId, *detail.args.toTypedArray())
                        }
                        AudioDetailText.Empty, null -> item.detailText
                    }
                    val cleanDetail = resolvedDetail.trim().takeIf {
                        item.status != AudioSubTestStatus.PENDING && it.isNotEmpty()
                    }

                    Card(
                        onClick = { onOpenSubTest(item.type) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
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
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = audioSubTestIcon(item.type),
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
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = badgeContainer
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
                                onClick = { onOpenSubTest(item.type) },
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
private fun AudioCounterPill(
    label: String,
    count: Int,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = containerColor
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

private data class AudioBadgeStyle(
    val label: String,
    val container: Color,
    val content: Color,
    val icon: ImageVector
)

private fun audioSubTestIcon(type: AudioSubTestType): ImageVector {
    return when (type) {
        AudioSubTestType.SPEAKER -> Icons.Outlined.Speaker
        AudioSubTestType.EARPIECE -> Icons.Outlined.Hearing
        AudioSubTestType.MICROPHONE -> Icons.Outlined.Mic
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OutputAutoRunnerContent(
    title: String,
    instruction: String,
    icon: ImageVector,
    frequencyHz: Int,
    durationSec: Double,
    isPlaying: Boolean,
    result: AudioSubTestStatus,
    diagnosticNote: String?,
    onRunAutoTest: () -> Unit,
    onMarkFailed: () -> Unit,
    onMarkPassed: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resultLabel = when (result) {
        AudioSubTestStatus.PASSED -> stringResource(R.string.status_ok)
        AudioSubTestStatus.FAILED -> stringResource(R.string.status_fail)
        AudioSubTestStatus.PENDING -> stringResource(R.string.status_pending)
    }
    val formattedDuration = String.format(LocalLocale.current.platformLocale, "%.1f", durationSec)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                title = { Text(title, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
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
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.audio_instruction_label),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = instruction,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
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
                                text = if (isPlaying) {
                                    stringResource(R.string.audio_playing_tone, formattedDuration)
                                } else {
                                    stringResource(R.string.audio_runner_status, resultLabel)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = diagnosticNote ?: stringResource(
                                    R.string.audio_tone_frequency,
                                    frequencyHz
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Button(
                    onClick = onRunAutoTest,
                    enabled = !isPlaying,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (isPlaying) {
                            stringResource(R.string.audio_evaluating_output)
                        } else {
                            stringResource(R.string.audio_start_auto_test)
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onMarkFailed,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.common_failed))
                }
                Button(
                    onClick = onMarkPassed,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.common_passed))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MicrophoneAutoRunnerContent(
    phase: MicCapturePhase,
    result: AudioSubTestStatus,
    peakDb: Int?,
    minPeakDb: Int,
    possibleStaticDetected: Boolean,
    hasListenedToSample: Boolean,
    statusMessage: String?,
    onRecordClick: () -> Unit,
    onPlayClick: () -> Unit,
    onMarkFailed: () -> Unit,
    onMarkPassed: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val phaseLabel = when (phase) {
        MicCapturePhase.IDLE -> stringResource(R.string.audio_mic_idle)
        MicCapturePhase.RECORDING -> stringResource(R.string.audio_mic_recording)
        MicCapturePhase.READY_TO_PLAY -> when {
            possibleStaticDetected -> stringResource(R.string.audio_mic_static_warning)
            result == AudioSubTestStatus.PASSED -> stringResource(R.string.audio_mic_ready_ok)
            result == AudioSubTestStatus.FAILED -> stringResource(
                R.string.audio_mic_ready_low,
                minPeakDb
            )
            else -> stringResource(R.string.audio_mic_ready_play)
        }
        MicCapturePhase.PLAYING -> stringResource(R.string.audio_mic_playing)
    }

    val canApprove = !possibleStaticDetected || hasListenedToSample

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                title = {
                    Text(
                        stringResource(AudioSubTestType.MICROPHONE.titleRes),
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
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
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Text(
                        text = stringResource(AudioSubTestType.MICROPHONE.instructionRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }

                if (possibleStaticDetected) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.audio_mic_static_warning),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = stringResource(R.string.audio_mic_static_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = phaseLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        peakDb?.let { db ->
                            Text(
                                text = stringResource(
                                    R.string.audio_mic_peak_db,
                                    db,
                                    minPeakDb
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        statusMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Button(
                    onClick = onRecordClick,
                    enabled = phase != MicCapturePhase.RECORDING,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (phase == MicCapturePhase.RECORDING) {
                            stringResource(R.string.audio_mic_recording_btn)
                        } else {
                            stringResource(R.string.audio_mic_record_btn)
                        }
                    )
                }

                OutlinedButton(
                    onClick = onPlayClick,
                    enabled = phase == MicCapturePhase.READY_TO_PLAY || phase == MicCapturePhase.PLAYING,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (phase == MicCapturePhase.PLAYING) {
                            stringResource(R.string.audio_mic_playing_btn)
                        } else {
                            stringResource(R.string.audio_mic_play_btn)
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onMarkFailed,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.common_failed))
                }
                Button(
                    onClick = onMarkPassed,
                    enabled = canApprove,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.common_passed))
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Audio - Selector inicial")
@Composable
private fun AudioSelectorInitialPreview() {
    HardwareTesterTheme {
        AudioTestContent(
            state = AudioUiState(),
            onNavigateBack = {},
            onResetAllTests = {},
            onOpenSubTest = {},
            onCloseRunner = {},
            onRunAutoOutputTest = {},
            onOverrideOutputStatus = { _, _ -> },
            onStartMicRecording = {},
            onPlayRecordedSample = {},
            onOverrideMicStatus = {},
            onMarkModuleFailed = {},
            onMarkModulePassed = {}
        )
    }
}

@Preview(showBackground = true, name = "Audio - Runner salida (Altavoz)")
@Composable
private fun OutputAutoRunnerPreview() {
    HardwareTesterTheme {
        OutputAutoRunnerContent(
            title = stringResource(AudioSubTestType.SPEAKER.titleRes),
            instruction = stringResource(AudioSubTestType.SPEAKER.instructionRes),
            icon = Icons.Outlined.Speaker,
            frequencyHz = 1000,
            durationSec = 2.0,
            isPlaying = false,
            result = AudioSubTestStatus.PASSED,
            diagnosticNote = "Tono limpio detectado en salida principal",
            onRunAutoTest = {},
            onMarkFailed = {},
            onMarkPassed = {},
            onClose = {}
        )
    }
}

@Preview(showBackground = true, name = "Audio - Runner micrófono con estática")
@Composable
private fun MicrophoneAutoRunnerStaticPreview() {
    HardwareTesterTheme {
        MicrophoneAutoRunnerContent(
            phase = MicCapturePhase.READY_TO_PLAY,
            result = AudioSubTestStatus.PENDING,
            peakDb = -14,
            minPeakDb = -35,
            possibleStaticDetected = true,
            hasListenedToSample = false,
            statusMessage = null,
            onRecordClick = {},
            onPlayClick = {},
            onMarkFailed = {},
            onMarkPassed = {},
            onClose = {}
        )
    }
}
