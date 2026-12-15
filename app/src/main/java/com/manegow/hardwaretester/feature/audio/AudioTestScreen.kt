package com.manegow.hardwaretester.feature.audio

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manegow.hardwaretester.core.model.TestStatus

@OptIn(ExperimentalMaterial3Api::class)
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

    when (state.activeRunner) {
        ActiveAudioRunner.SPEAKER -> {
            OutputAutoRunnerContent(
                title = AudioSubTestType.SPEAKER.title,
                instruction = AudioSubTestType.SPEAKER.instruction,
                frequencyHz = state.config.toneFrequencyHz.toInt(),
                durationSec = (state.config.autoToneDurationMs / 1000.0),
                isPlaying = state.isTonePlaying,
                result = state.speakerResult,
                diagnosticNote = state.outputDiagnosticNote,
                onRunAutoTest = { viewModel.runAutoOutputTest(forEarpiece = false) },
                onMarkFailed = { viewModel.overrideOutputStatus(forEarpiece = false, AudioSubTestStatus.FAILED) },
                onMarkPassed = { viewModel.overrideOutputStatus(forEarpiece = false, AudioSubTestStatus.PASSED) },
                onClose = viewModel::closeRunner
            )
            return
        }

        ActiveAudioRunner.EARPIECE -> {
            OutputAutoRunnerContent(
                title = AudioSubTestType.EARPIECE.title,
                instruction = AudioSubTestType.EARPIECE.instruction,
                frequencyHz = state.config.toneFrequencyHz.toInt(),
                durationSec = (state.config.autoToneDurationMs / 1000.0),
                isPlaying = state.isTonePlaying,
                result = state.earpieceResult,
                diagnosticNote = state.outputDiagnosticNote,
                onRunAutoTest = { viewModel.runAutoOutputTest(forEarpiece = true) },
                onMarkFailed = { viewModel.overrideOutputStatus(forEarpiece = true, AudioSubTestStatus.FAILED) },
                onMarkPassed = { viewModel.overrideOutputStatus(forEarpiece = true, AudioSubTestStatus.PASSED) },
                onClose = viewModel::closeRunner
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
                onRecordClick = ::triggerMicRecord,
                onPlayClick = viewModel::playRecordedSample,
                onMarkFailed = { viewModel.overrideMicrophoneStatus(AudioSubTestStatus.FAILED) },
                onMarkPassed = { viewModel.overrideMicrophoneStatus(AudioSubTestStatus.PASSED) },
                onClose = viewModel::closeRunner
            )
            return
        }

        ActiveAudioRunner.NONE -> Unit
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Audio y Micrófono") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Regresar"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::resetAllTests) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reiniciar pruebas de audio"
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
                                text = "Cada prueba resuelve automáticamente su estado al terminar y permite corregir manualmente si notas algún detalle.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                items(state.resolvedItems, key = { it.type.name }) { item ->
                    val statusText = when (item.status) {
                        AudioSubTestStatus.PASSED -> "Completado"
                        AudioSubTestStatus.FAILED -> "Con falla"
                        AudioSubTestStatus.PENDING -> "Pendiente"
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
                                    text = "$statusText • ${item.detailText}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }

                            Button(
                                onClick = { viewModel.openSubTest(item.type) },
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
                    onClick = { viewModel.markModuleResult(TestStatus.FAILED) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Marcar falla")
                }
                Button(
                    onClick = { viewModel.markModuleResult(TestStatus.PASSED) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Marcar aprobado")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OutputAutoRunnerContent(
    title: String,
    instruction: String,
    frequencyHz: Int,
    durationSec: Double,
    isPlaying: Boolean,
    result: AudioSubTestStatus,
    diagnosticNote: String?,
    onRunAutoTest: () -> Unit,
    onMarkFailed: () -> Unit,
    onMarkPassed: () -> Unit,
    onClose: () -> Unit
) {
    val resultLabel = when (result) {
        AudioSubTestStatus.PASSED -> "Resultado automático: APROBADO"
        AudioSubTestStatus.FAILED -> "Resultado automático: FALLA"
        AudioSubTestStatus.PENDING -> "Resultado automático: PENDIENTE"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Cerrar prueba"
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
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = instruction,
                    style = MaterialTheme.typography.bodyLarge
                )
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isPlaying) "Reproduciendo (${durationSec}s)..." else resultLabel,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = diagnosticNote ?: "Tono de referencia: $frequencyHz Hz",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null
                        )
                    }
                }

                Button(
                    onClick = onRunAutoTest,
                    enabled = !isPlaying,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text(if (isPlaying) "Evaluando salida..." else "Iniciar prueba automática")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onMarkFailed,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Forzar falla")
                }
                Button(
                    onClick = onMarkPassed,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Forzar aprobado")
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
    onClose: () -> Unit
) {
    val phaseLabel = when (phase) {
        MicCapturePhase.IDLE -> "Listo para grabar"
        MicCapturePhase.RECORDING -> "Grabando y midiendo nivel..."
        MicCapturePhase.READY_TO_PLAY -> when {
            possibleStaticDetected -> "Captura lista • Posible estática o ruido constante"
            result == AudioSubTestStatus.PASSED -> "Captura lista • Auto: APROBADO"
            result == AudioSubTestStatus.FAILED -> "Captura lista • Auto: FALLA (umbral ${minPeakDb} dBFS)"
            else -> "Muestra lista para escuchar"
        }
        MicCapturePhase.PLAYING -> "Reproduciendo captura..."
    }

    val canApprove = !possibleStaticDetected || hasListenedToSample

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(AudioSubTestType.MICROPHONE.title) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Cerrar prueba"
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
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = AudioSubTestType.MICROPHONE.instruction,
                    style = MaterialTheme.typography.bodyLarge
                )

                if (possibleStaticDetected) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Posible estática o ruido constante detectado",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "Pulsa \"Escuchar grabación\" para comprobar si hay estática o zumbido antes de aprobar.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = phaseLabel,
                            style = MaterialTheme.typography.titleMedium
                        )
                        peakDb?.let { db ->
                            Text(
                                text = "Nivel máximo detectado: $db dBFS (mín. $minPeakDb dBFS)",
                                style = MaterialTheme.typography.bodyMedium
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
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text(if (phase == MicCapturePhase.RECORDING) "Grabando..." else "Grabar prueba")
                }

                OutlinedButton(
                    onClick = onPlayClick,
                    enabled = phase == MicCapturePhase.READY_TO_PLAY || phase == MicCapturePhase.PLAYING,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text(if (phase == MicCapturePhase.PLAYING) "Reproduciendo..." else "Escuchar grabación")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onMarkFailed,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Forzar falla")
                }
                Button(
                    onClick = onMarkPassed,
                    enabled = canApprove,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Forzar aprobado")
                }
            }
        }
    }
}
