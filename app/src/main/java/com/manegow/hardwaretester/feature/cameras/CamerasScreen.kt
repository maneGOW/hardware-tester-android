package com.manegow.hardwaretester.feature.cameras

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.ui.theme.HardwareTesterTheme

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
    val permissionDeniedMessage = stringResource(R.string.cameras_permission_denied)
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
            viewModel.onPermissionDenied(permissionDeniedMessage)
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

    fun handleStepResult(status: CameraSubTestStatus) {
        val isLastStep = state.selectedStep == CameraSubTestType.entries.last()
        viewModel.markCurrentStepAndAdvance(status)

        if (isLastStep) {
            viewModel.closePreview()
            val moduleStatus = if (status == CameraSubTestStatus.PASSED && state.failedCount == 0) {
                TestStatus.PASSED
            } else {
                TestStatus.FAILED
            }
            viewModel.markModuleResult(moduleStatus)
            onNavigateBack()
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
        onPreviewError = viewModel::onPreviewError,
        onStepPassed = { handleStepResult(CameraSubTestStatus.PASSED) },
        onStepFailed = { handleStepResult(CameraSubTestStatus.FAILED) }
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
    onPreviewError: (String) -> Unit,
    onStepPassed: () -> Unit,
    onStepFailed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeStep = state.selectedStep
    val activeItem = state.currentItem
    val isFlashStep = activeStep == CameraSubTestType.FLASHLIGHT
    val steps = CameraSubTestType.entries
    val stepIndex = steps.indexOf(activeStep).coerceAtLeast(0) + 1

    val totalSteps = steps.size
    val reviewedCount = state.resolvedItems.count { it.status != CameraSubTestStatus.PENDING }
    val progress by animateFloatAsState(
        targetValue = if (totalSteps > 0) (reviewedCount.toFloat() / totalSteps).coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "camerasProgress"
    )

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
                            text = stringResource(R.string.cameras_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(
                                R.string.cameras_subtitle,
                                stepIndex,
                                totalSteps,
                                state.passedCount,
                                state.failedCount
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
                            contentDescription = stringResource(R.string.common_back)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onResetAll) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.cameras_cd_reset)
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
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(steps, key = { it.name }) { step ->
                        FilterChip(
                            selected = step == activeStep,
                            onClick = { onSelectStep(step) },
                            label = { Text(stringResource(step.titleRes)) }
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
                                text = stringResource(activeStep.titleRes),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            CameraStatusChip(status = activeItem.status)
                        }

                        Text(
                            text = stringResource(activeStep.guideInstructionRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        state.statusMessage?.let { msg ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        if (!isFlashStep) {
                            CameraPreviewBox(
                                lensFacing = state.activeLensFacing,
                                isPreviewActive = state.isPreviewActive,
                                onPreviewError = onPreviewError,
                                modifier = Modifier.height(220.dp)
                            )

                            if (!state.isPreviewActive) {
                                Button(
                                    onClick = { onStartStepTest(activeStep) },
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
                                        when (activeStep) {
                                            CameraSubTestType.FRONT_CAMERA -> stringResource(
                                                R.string.cameras_action_test_front
                                            )
                                            CameraSubTestType.AUTOFOCUS -> stringResource(
                                                R.string.cameras_action_test_autofocus
                                            )
                                            else -> stringResource(R.string.cameras_action_test_rear)
                                        }
                                    )
                                }
                            }
                        } else {
                            Button(
                                onClick = { onStartStepTest(CameraSubTestType.FLASHLIGHT) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = if (state.isTorchOn) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.tertiary,
                                        contentColor = MaterialTheme.colorScheme.onTertiary
                                    )
                                } else {
                                    ButtonDefaults.buttonColors()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FlashlightOn,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (state.isTorchOn) {
                                        stringResource(R.string.cameras_action_flash_off)
                                    } else {
                                        stringResource(R.string.cameras_action_flash_on)
                                    }
                                )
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
                    onClick = onStepFailed,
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
                    onClick = onStepPassed,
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
private fun CameraStatusChip(status: CameraSubTestStatus) {
    val (label, container, content, icon) = when (status) {
        CameraSubTestStatus.PASSED -> CameraChipStyle(
            label = stringResource(R.string.status_ok),
            container = MaterialTheme.colorScheme.primaryContainer,
            content = MaterialTheme.colorScheme.onPrimaryContainer,
            icon = Icons.Rounded.CheckCircle
        )
        CameraSubTestStatus.FAILED -> CameraChipStyle(
            label = stringResource(R.string.status_failed),
            container = MaterialTheme.colorScheme.errorContainer,
            content = MaterialTheme.colorScheme.onErrorContainer,
            icon = Icons.Rounded.Error
        )
        CameraSubTestStatus.PENDING -> CameraChipStyle(
            label = stringResource(R.string.status_pending),
            container = MaterialTheme.colorScheme.surfaceContainerHighest,
            content = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = Icons.Outlined.RadioButtonUnchecked
        )
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = content
            )
        }
    }
}

private data class CameraChipStyle(
    val label: String,
    val container: Color,
    val content: Color,
    val icon: ImageVector
)

@Preview(showBackground = true, name = "Cámaras - Paso guiado")
@Composable
private fun CamerasScreenPreview() {
    HardwareTesterTheme {
        CamerasScreenContent(
            state = CamerasUiState(
                selectedStep = CameraSubTestType.REAR_CAMERA,
                isPreviewActive = false,
                lastRecordedStatus = TestStatus.UNTESTED
            ),
            onNavigateBack = {},
            onResetAll = {},
            onSelectStep = {},
            onStartStepTest = {},
            onPreviewError = {},
            onStepPassed = {},
            onStepFailed = {}
        )
    }
}
