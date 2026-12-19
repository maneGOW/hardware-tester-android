package com.manegow.hardwaretester.feature.connectivity

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.CellTower
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.manegow.hardwaretester.core.model.HardwareTestState
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.ui.theme.HardwareTesterTheme

@Composable
fun ConnectivityScreen(
    onNavigateBack: () -> Unit,
    viewModel: ConnectivityViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.checkSubTest(ConnectivitySubTestType.BLUETOOTH)
    }

    fun handleCheckSubTest(type: ConnectivitySubTestType) {
        if (type == ConnectivitySubTestType.BLUETOOTH && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                return
            }
        }
        viewModel.checkSubTest(type)
    }

    ConnectivityScreenContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onResetAll = viewModel::resetAllTests,
        onRunAllChecks = viewModel::runAllChecks,
        onCheckSubTest = ::handleCheckSubTest,
        onOverrideSubTest = viewModel::overrideSubTestStatus,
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
fun ConnectivityScreenContent(
    state: ConnectivityUiState,
    onNavigateBack: () -> Unit,
    onResetAll: () -> Unit,
    onRunAllChecks: () -> Unit,
    onCheckSubTest: (ConnectivitySubTestType) -> Unit,
    onOverrideSubTest: (ConnectivitySubTestType, ConnectivitySubTestStatus) -> Unit,
    onMarkModulePassed: () -> Unit,
    onMarkModuleFailed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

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

    val items = state.resolvedItems
    val totalSubTests = items.size
    val reviewedCount = items.count { it.status != ConnectivitySubTestStatus.PENDING }
    val pendingCount = items.count { it.status == ConnectivitySubTestStatus.PENDING }
    val targetProgress = if (totalSubTests > 0) {
        (reviewedCount.toFloat() / totalSubTests.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "connectivityProgress"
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
                            text = stringResource(R.string.connectivity_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(
                                R.string.connectivity_subtitle,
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
                    IconButton(onClick = onResetAll, enabled = !state.isScanning) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.connectivity_cd_reset),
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
                item(key = "connectivity_summary") {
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
                                    text = stringResource(R.string.connectivity_summary_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(
                                        R.string.connectivity_reviewed_count,
                                        reviewedCount,
                                        totalSubTests
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp),
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ConnectivityCounterPill(
                                    label = stringResource(R.string.status_ok),
                                    count = state.passedCount,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                ConnectivityCounterPill(
                                    label = stringResource(R.string.status_fail),
                                    count = state.failedCount,
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                ConnectivityCounterPill(
                                    label = stringResource(R.string.status_pending_plural),
                                    count = pendingCount,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (!state.statusMessage.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = state.statusMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = onRunAllChecks,
                                enabled = !state.isScanning,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                if (state.isScanning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.connectivity_scanning))
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.connectivity_check_all))
                                }
                            }
                        }
                    }
                }

                items(items, key = { it.type.name }) { item ->
                    val resolvedDetail = state.resolvedDetails[item.type]?.let { detail ->
                        when (detail) {
                            is ConnectivityDetailText.Literal -> detail.value
                            is ConnectivityDetailText.Resource -> {
                                if (detail.args.isEmpty()) context.getString(detail.resId)
                                else context.getString(detail.resId, *detail.args.toTypedArray())
                            }
                        }
                    } ?: item.detailText

                    ConnectivitySubTestCard(
                        item = item.copy(detailText = resolvedDetail),
                        isScanning = state.isScanning,
                        onCheckSubTest = { onCheckSubTest(item.type) },
                        onOverrideStatus = { status -> onOverrideSubTest(item.type, status) }
                    )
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
private fun ConnectivityCounterPill(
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

@Composable
private fun ConnectivitySubTestCard(
    item: ConnectivitySubTestItem,
    isScanning: Boolean,
    onCheckSubTest: () -> Unit,
    onOverrideStatus: (ConnectivitySubTestStatus) -> Unit
) {
    val (statusLabel, badgeContainer, badgeContent, statusIcon) = when (item.status) {
        ConnectivitySubTestStatus.PASSED -> ConnectivityBadgeStyle(
            label = stringResource(R.string.status_ok),
            container = MaterialTheme.colorScheme.primaryContainer,
            content = MaterialTheme.colorScheme.onPrimaryContainer,
            icon = Icons.Rounded.CheckCircle
        )
        ConnectivitySubTestStatus.FAILED -> ConnectivityBadgeStyle(
            label = stringResource(R.string.status_fail),
            container = MaterialTheme.colorScheme.errorContainer,
            content = MaterialTheme.colorScheme.onErrorContainer,
            icon = Icons.Rounded.Error
        )
        ConnectivitySubTestStatus.PENDING -> ConnectivityBadgeStyle(
            label = stringResource(R.string.status_pending),
            container = MaterialTheme.colorScheme.surfaceContainerHighest,
            content = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = Icons.Outlined.RadioButtonUnchecked
        )
    }

    val leadingIcon = connectivityIconFor(item.type)
    val isMarkedPassed = item.status == ConnectivitySubTestStatus.PASSED
    val isMarkedFailed = item.status == ConnectivitySubTestStatus.FAILED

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
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            imageVector = leadingIcon,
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

                    if (item.detailText.isNotBlank()) {
                        Text(
                            text = item.detailText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = onCheckSubTest,
                    enabled = !isScanning,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(R.string.common_test))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onOverrideStatus(ConnectivitySubTestStatus.FAILED) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isMarkedFailed) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                        } else {
                            Color.Transparent
                        }
                    )
                ) {
                    Text(stringResource(R.string.common_mark_failed))
                }

                OutlinedButton(
                    onClick = { onOverrideStatus(ConnectivitySubTestStatus.PASSED) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isMarkedPassed) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            Color.Transparent
                        }
                    )
                ) {
                    Text(stringResource(R.string.connectivity_action_override_ok))
                }
            }
        }
    }
}

private fun connectivityIconFor(type: ConnectivitySubTestType): ImageVector = when (type) {
    ConnectivitySubTestType.WIFI -> Icons.Outlined.Wifi
    ConnectivitySubTestType.BLUETOOTH -> Icons.Outlined.Bluetooth
    ConnectivitySubTestType.CELLULAR -> Icons.Outlined.CellTower
    ConnectivitySubTestType.GPS -> Icons.Outlined.GpsFixed
}

private data class ConnectivityBadgeStyle(
    val label: String,
    val container: Color,
    val content: Color,
    val icon: ImageVector
)

@Preview(showBackground = true, name = "Conectividad - General")
@Composable
private fun ConnectivityScreenPreview() {
    HardwareTesterTheme {
        ConnectivityScreenContent(
            state = ConnectivityUiState(
                wifiStatus = ConnectivitySubTestStatus.PASSED,
                wifiDetail = ConnectivityDetailText.Literal(stringResource(R.string.connectivity_wifi_connected)),
                bluetoothStatus = ConnectivitySubTestStatus.PENDING,
                bluetoothDetail = ConnectivityDetailText.Literal(stringResource(R.string.connectivity_bt_disabled_detail)),
                cellularStatus = ConnectivitySubTestStatus.PENDING,
                cellularDetail = ConnectivityDetailText.Literal(stringResource(R.string.connectivity_cell_inactive_detail)),
                gpsStatus = ConnectivitySubTestStatus.PASSED,
                gpsDetail = ConnectivityDetailText.Literal(stringResource(R.string.connectivity_gps_provider_active)),
                isScanning = false,
                statusMessage = stringResource(R.string.connectivity_bt_disabled_msg),
                lastRecordedStatus = TestStatus.UNTESTED
            ),
            onNavigateBack = {},
            onResetAll = {},
            onRunAllChecks = {},
            onCheckSubTest = {},
            onOverrideSubTest = { _, _ -> },
            onMarkModulePassed = {},
            onMarkModuleFailed = {}
        )
    }
}