package com.manegow.hardwaretester.feature.sensors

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
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.model.HardwareTestState
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.ui.theme.HardwareTesterTheme

@Composable
fun SensorsTestScreen(
    onNavigateBack: () -> Unit,
    viewModel: SensorsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedItem = state.activeGuidedItem

    if (selectedItem != null) {
        GuidedSensorRunnerScreen(
            item = selectedItem,
            isStalled = state.isGuidedSensorStalled,
            onBackToSensorsList = viewModel::exitGuidedSensor,
            onRestartSensors = { viewModel.restartGuidedSensor(selectedItem.type) },
            onMarkFailed = { viewModel.markSensorFailed(selectedItem.type) },
            onClearOverride = { viewModel.clearSensorOverride(selectedItem.type) }
        )
        return
    }

    SensorsTestContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onRestartObserving = viewModel::startObserving,
        onStartGuidedSensor = viewModel::enterGuidedSensor,
        onMarkModulePassed = {
            viewModel.markModuleResult(TestStatus.PASSED)
            onNavigateBack()
        },
        onMarkModuleFailed = {
            viewModel.markModuleResult(TestStatus.FAILED)
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SensorsTestContent(
    state: SensorsUiState,
    onNavigateBack: () -> Unit,
    onRestartObserving: () -> Unit,
    onStartGuidedSensor: (SensorTestType) -> Unit,
    onMarkModulePassed: () -> Unit,
    onMarkModuleFailed: () -> Unit,
    modifier: Modifier = Modifier
) {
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

    val errorMessage: String? = state.errorReason?.toUserMessage()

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
                            text = stringResource(R.string.sensors_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(
                                R.string.sensors_subtitle,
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
                            contentDescription = stringResource(R.string.common_nav_back)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRestartObserving) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.sensors_cd_reset)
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
            when {
                state.isLoading -> {
                    LoadingSensorsState(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }

                errorMessage != null -> {
                    ErrorSensorsCard(
                        errorMessage = errorMessage,
                        isUnsupported = state.moduleTestState == HardwareTestState.UNSUPPORTED,
                        onRetry = onRestartObserving,
                        modifier = Modifier.weight(1f)
                    )
                }

                else -> {
                    SensorsAvailableContent(
                        state = state,
                        onStartGuidedSensor = onStartGuidedSensor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            ModuleResultFooter(
                enabled = !state.isLoading,
                onMarkModuleFailed = onMarkModuleFailed,
                onMarkModulePassed = onMarkModulePassed
            )
        }
    }
}

@Composable
private fun SensorErrorReason.toUserMessage(): String = when (this) {
    SensorErrorReason.READ_INTERRUPTED -> stringResource(R.string.sensors_error_read_interrupted)
    SensorErrorReason.UNSUPPORTED_HARDWARE -> stringResource(R.string.sensors_error_unsupported_hardware)
    SensorErrorReason.SENSOR_TIMEOUT -> stringResource(R.string.sensors_error_timeout)
}

@Composable
private fun LoadingSensorsState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircularProgressIndicator()
            Text(
                text = stringResource(R.string.sensors_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ErrorSensorsCard(
    errorMessage: String,
    isUnsupported: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (isUnsupported) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = if (isUnsupported) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }
    val secondaryColor = if (isUnsupported) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = containerColor)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isUnsupported) {
                        stringResource(R.string.sensors_error_title_unsupported)
                    } else {
                        stringResource(R.string.sensors_error_title_read)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryColor
                )
                OutlinedButton(onClick = onRetry) {
                    Text(stringResource(R.string.common_retry))
                }
            }
        }
    }
}

@Composable
private fun SensorsAvailableContent(
    state: SensorsUiState,
    onStartGuidedSensor: (SensorTestType) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = state.resolvedItems
    val availableTotal = state.availableCount.coerceAtLeast(0)
    val reviewedAvailable = items.count {
        it.isAvailable && it.status != IndividualSensorStatus.PENDING
    }
    val pendingCount = items.count {
        it.isAvailable && it.status == IndividualSensorStatus.PENDING
    }
    val progress = if (availableTotal > 0) {
        (reviewedAvailable.toFloat() / availableTotal.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val nextPending = items.firstOrNull {
        it.isAvailable && it.status == IndividualSensorStatus.PENDING
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "sensors_summary") {
            SensorsSummaryCard(
                availableTotal = availableTotal,
                reviewedAvailable = reviewedAvailable,
                passedCount = state.passedCount,
                failedCount = state.failedCount,
                pendingCount = pendingCount,
                progress = progress,
                nextPending = nextPending,
                onStartGuidedSensor = onStartGuidedSensor
            )
        }

        items(items, key = { it.type.name }) { item ->
            SensorSelectorCard(
                item = item,
                onStartGuided = { onStartGuidedSensor(item.type) }
            )
        }
    }
}

@Composable
private fun SensorsSummaryCard(
    availableTotal: Int,
    reviewedAvailable: Int,
    passedCount: Int,
    failedCount: Int,
    pendingCount: Int,
    progress: Float,
    nextPending: GuidedSensorItem?,
    onStartGuidedSensor: (SensorTestType) -> Unit
) {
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
                    text = stringResource(R.string.sensors_summary_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(
                        R.string.dashboard_progress_reviewed,
                        reviewedAvailable,
                        availableTotal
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
                SensorCounterPill(
                    label = stringResource(R.string.status_ok),
                    count = passedCount,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                SensorCounterPill(
                    label = stringResource(R.string.status_fail),
                    count = failedCount,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
                SensorCounterPill(
                    label = stringResource(R.string.status_pending_plural),
                    count = pendingCount,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }

            if (nextPending != null) {
                val nextSensorTitle = stringResource(nextPending.type.titleRes)
                Button(
                    onClick = { onStartGuidedSensor(nextPending.type) },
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
                        text = stringResource(R.string.sensors_test_sensor, nextSensorTitle),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (availableTotal > 0) {
                Text(
                    text = stringResource(R.string.sensors_all_reviewed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ModuleResultFooter(
    enabled: Boolean,
    onMarkModuleFailed: () -> Unit,
    onMarkModulePassed: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(
            onClick = onMarkModuleFailed,
            enabled = enabled,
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
            enabled = enabled,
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

@Composable
private fun SensorCounterPill(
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

@Composable
private fun SensorSelectorCard(
    item: GuidedSensorItem,
    onStartGuided: () -> Unit
) {
    val (statusLabel, badgeContainer, badgeContent, statusIcon) = when (item.status) {
        IndividualSensorStatus.PASSED -> SensorBadgeStyle(
            label = stringResource(R.string.status_ok),
            container = MaterialTheme.colorScheme.primaryContainer,
            content = MaterialTheme.colorScheme.onPrimaryContainer,
            icon = Icons.Rounded.CheckCircle
        )
        IndividualSensorStatus.FAILED -> SensorBadgeStyle(
            label = stringResource(R.string.status_fail),
            container = MaterialTheme.colorScheme.errorContainer,
            content = MaterialTheme.colorScheme.onErrorContainer,
            icon = Icons.Rounded.Error
        )
        IndividualSensorStatus.PENDING -> SensorBadgeStyle(
            label = stringResource(R.string.status_pending),
            container = MaterialTheme.colorScheme.surfaceContainerHighest,
            content = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = Icons.Outlined.RadioButtonUnchecked
        )
        IndividualSensorStatus.UNAVAILABLE -> SensorBadgeStyle(
            label = stringResource(R.string.status_unavailable),
            container = MaterialTheme.colorScheme.surfaceContainerHigh,
            content = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = Icons.Outlined.Block
        )
    }

    Card(
        onClick = { if (item.isAvailable) onStartGuided() },
        enabled = item.isAvailable,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f)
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
                        imageVector = Icons.Outlined.Sensors,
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
            }

            Button(
                onClick = onStartGuided,
                enabled = item.isAvailable,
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

private data class SensorBadgeStyle(
    val label: String,
    val container: Color,
    val content: Color,
    val icon: ImageVector
)

@Preview(showBackground = true, name = "Sensores - Selector limpio")
@Composable
private fun SensorsTestPreview() {
    HardwareTesterTheme {
        SensorsTestContent(
            state = SensorsUiState(
                isLoading = false,
                snapshot = GuidedSensorsSnapshot(
                    items = listOf(
                        GuidedSensorItem(
                            type = SensorTestType.ACCELEROMETER,
                            isAvailable = true,
                            latestReadingText = "",
                            progressFraction = 0f,
                            thresholdDescription = "",
                            status = IndividualSensorStatus.PENDING,
                            lastEventTimestampMs = null
                        ),
                        GuidedSensorItem(
                            type = SensorTestType.GYROSCOPE,
                            isAvailable = true,
                            latestReadingText = "",
                            progressFraction = 0f,
                            thresholdDescription = "",
                            status = IndividualSensorStatus.PENDING,
                            lastEventTimestampMs = null
                        ),
                        GuidedSensorItem(
                            type = SensorTestType.LIGHT,
                            isAvailable = true,
                            latestReadingText = "",
                            progressFraction = 0f,
                            thresholdDescription = "",
                            status = IndividualSensorStatus.PENDING,
                            lastEventTimestampMs = null
                        ),
                        GuidedSensorItem(
                            type = SensorTestType.PROXIMITY,
                            isAvailable = false,
                            latestReadingText = "",
                            progressFraction = 0f,
                            thresholdDescription = "",
                            status = IndividualSensorStatus.UNAVAILABLE,
                            lastEventTimestampMs = null
                        )
                    )
                ),
                lastRecordedStatus = TestStatus.UNTESTED
            ),
            onNavigateBack = {},
            onRestartObserving = {},
            onStartGuidedSensor = {},
            onMarkModulePassed = {},
            onMarkModuleFailed = {}
        )
    }
}
