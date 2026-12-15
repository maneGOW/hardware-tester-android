package com.manegow.hardwaretester.feature.cameras

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.remote.creation.dsl.step
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manegow.hardwaretester.core.model.TestStatus

private sealed interface PendingCameraStepAction {
    data class StartStep(val step: CameraSubTestType) : PendingCameraStepAction
}

@Composable
fun CamerasScreen(
    onNavigateBack: () -> Unit,
    viewModel: CamerasViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingAction by remember { mutableStateOf<PendingCameraStepAction?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingAction
        pendingAction = null
        if (granted && action != null) {
            when (action) {
                is PendingCameraStepAction.StartStep -> {
                    viewModel.startGuidedTestForStep(action.step)
                }
            }
        } else if (!granted) {
            viewModel.onPreviewError("Permiso de cámara denegado")
        }
    }

    fun handleStartStep(step: CameraSubTestType) {
        if (step == CameraSubTestType.FLASHLIGHT) {
            viewModel.startGuidedTestForStep(step)
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.startGuidedTestForStep(step)
        } else {
            pendingAction = PendingCameraStepAction.StartStep(step)
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    CamerasScreenContent(
        state = state,
        onNavigateBack = {
            viewModel.closePreview()
            onNavigateBack()
        },
        onResetAll = viewModel::resetAllTests,
        onSelectStep = viewModel::selectStep,
        onStartStepTest = ::handleStartStep,
        onSelectCameraId = viewModel::selectCameraById,
        onClosePreview = viewModel::closePreview,
        onPreviewError = viewModel::onPreviewError,
        onMarkStepResult = viewModel::markCurrentStepAndAdvance,
        onMarkModuleResult = viewModel::markModuleResult
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CamerasScreenContent(
    state: CamerasUiState,
    onNavigateBack: () -> Unit,
    onResetAll: () -> Unit,
    onSelectStep: (CameraSubTestType) -> Unit,
    onStartStepTest: (CameraSubTestType) -> Unit,
    onSelectCameraId: (String) -> Unit,
    onClosePreview: () -> Unit,
    onPreviewError: (String) -> Unit,
    onMarkStepResult: (CameraSubTestStatus) -> Unit,
    onMarkModuleResult: (TestStatus) -> Unit
) {
    val activeStep = state.selectedStep
    val activeItem = state.currentItem
    val showPreviewCard = activeStep != CameraSubTestType.FLASHLIGHT

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cámaras y Flash") },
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
                            contentDescription = "Reiniciar pruebas de cámaras"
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
                    Text(
                        text = "Progreso: ${state.passedCount}/4 OK • ${state.failedCount} fallas • Módulo: ${state.lastRecordedStatus.name}",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CameraSubTestType.entries, key = { it.name }) { step ->
                            FilterChip(
                                selected = step == activeStep,
                                onClick = { onSelectStep(step) },
                                label = { Text(step.title) }
                            )
                        }
                    }
                }

                item(key = "guided_station") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = activeStep.stepHint,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "${activeStep.title} — ${activeItem.detailText}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = activeStep.guideInstruction,
                                style = MaterialTheme.typography.bodyMedium
                            )

                            state.statusMessage?.let { msg ->
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            if (showPreviewCard) {
                                if (state.isPreviewActive) {
                                    CameraPreviewBox(
                                        lensFacing = state.activeLensFacing,
                                        isPreviewActive = true,
                                        onPreviewError = onPreviewError,
                                        modifier = Modifier.height(210.dp)
                                    )
                                    OutlinedButton(
                                        onClick = onClosePreview,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Ocultar vista previa")
                                    }
                                } else {
                                    Button(
                                        onClick = { onStartStepTest(activeStep) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.padding(end = 6.dp)
                                        )
                                        Text(
                                            when (activeStep) {
                                                CameraSubTestType.FRONT_CAMERA -> "Abrir cámara frontal"
                                                CameraSubTestType.AUTOFOCUS -> "Abrir visor para probar enfoque"
                                                else -> "Abrir cámara trasera"
                                            }
                                        )
                                    }
                                }

                                if (state.detectedCameras.isNotEmpty()) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(state.detectedCameras, key = { it.id }) { cam ->
                                            FilterChip(
                                                selected = cam.id == state.activeCameraId && state.isPreviewActive,
                                                onClick = { onSelectCameraId(cam.id) },
                                                label = { Text(cam.label) }
                                            )
                                        }
                                    }
                                }
                            } else {
                                Button(
                                    onClick = { onStartStepTest(CameraSubTestType.FLASHLIGHT) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (state.isTorchOn) "Apagar flash / linterna" else "Encender flash / linterna")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onMarkStepResult(CameraSubTestStatus.FAILED) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Falla en paso")
                                }
                                Button(
                                    onClick = { onMarkStepResult(CameraSubTestStatus.PASSED) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("OK y siguiente")
                                }
                            }
                        }
                    }
                }

                items(state.resolvedItems, key = { "summary_${it.type.name}" }) { item ->
                    val statusText = when (item.status) {
                        CameraSubTestStatus.PASSED -> "OK"
                        CameraSubTestStatus.FAILED -> "Falla"
                        CameraSubTestStatus.PENDING -> "Pendiente"
                    }
                    Card(
                        onClick = { onSelectStep(item.type) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.type.title, style = MaterialTheme.typography.bodyLarge)
                                Text(item.detailText, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(statusText, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { onMarkModuleResult(TestStatus.FAILED) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Marcar falla")
                }
                Button(
                    onClick = { onMarkModuleResult(TestStatus.PASSED) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Marcar aprobado")
                }
            }
        }
    }
}
