package com.manegow.hardwaretester.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manegow.hardwaretester.R
import com.manegow.hardwaretester.core.ads.AdPlacementPolicy
import com.manegow.hardwaretester.core.ads.AdScreenSlot
import com.manegow.hardwaretester.core.ads.AdsManager
import com.manegow.hardwaretester.core.ads.HardwareAdBanner
import com.manegow.hardwaretester.core.model.DiagnosticResult
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.ui.theme.HardwareTesterTheme

@Composable
fun DashboardScreen(
    onModuleClick: (HardwareModule) -> Unit,
    onSettingsClick: () -> Unit,
    adsRemoved: Boolean = false,
    bannerAdUnitId: String = AdsManager.TEST_BANNER_AD_UNIT_ID,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    DashboardContent(
        state = state,
        adsRemoved = adsRemoved,
        bannerAdUnitId = bannerAdUnitId,
        onModuleClick = onModuleClick,
        onSettingsClick = onSettingsClick,
        onResetClick = viewModel::resetSession
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardContent(
    state: DashboardUiState,
    onModuleClick: (HardwareModule) -> Unit,
    onSettingsClick: () -> Unit,
    onResetClick: () -> Unit,
    modifier: Modifier = Modifier,
    adsRemoved: Boolean = false,
    bannerAdUnitId: String = AdsManager.TEST_BANNER_AD_UNIT_ID
) {
    val nextPendingModule = state.items.firstOrNull { it.status == TestStatus.UNTESTED }?.module
    val hasAnyResult = state.items.any { it.status != TestStatus.UNTESTED }
    var showResetDialog by remember { mutableStateOf(false) }

    val showBanner = AdPlacementPolicy.canShowBanner(
        slot = AdScreenSlot.DASHBOARD,
        adsRemoved = adsRemoved
    )

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.dashboard_reset_dialog_title)) },
            text = {
                Text(stringResource(R.string.dashboard_reset_dialog_body))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetClick()
                    }
                ) {
                    Text(stringResource(R.string.dashboard_reset_dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.dashboard_reset_dialog_cancel))
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.dashboard_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.dashboard_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = stringResource(R.string.dashboard_cd_settings)
                        )
                    }
                    IconButton(
                        onClick = {
                            if (hasAnyResult) {
                                showResetDialog = true
                            } else {
                                onResetClick()
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.dashboard_cd_reset)
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (showBanner) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    HardwareAdBanner(
                        slot = AdScreenSlot.DASHBOARD,
                        adUnitId = bannerAdUnitId,
                        adsRemoved = adsRemoved,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "session_summary") {
                SessionSummaryCard(
                    state = state,
                    nextModule = nextPendingModule,
                    onContinueClick = { nextPendingModule?.let(onModuleClick) }
                )
            }

            item(key = "modules_header") {
                Text(
                    text = stringResource(R.string.dashboard_modules_header, state.totalCount),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                )
            }

            items(state.items, key = { it.module.id }) { item ->
                ModuleDiagnosticCard(
                    result = item,
                    onClick = { onModuleClick(item.module) }
                )
            }
        }
    }
}

@Composable
private fun SessionSummaryCard(
    state: DashboardUiState,
    nextModule: HardwareModule?,
    onContinueClick: () -> Unit
) {
    val completedCount = (state.totalCount - state.untestedCount).coerceAtLeast(0)
    val progress = if (state.totalCount > 0) {
        completedCount.toFloat() / state.totalCount.toFloat()
    } else {
        0f
    }
    val progressDescription = stringResource(
        R.string.dashboard_progress_cd,
        completedCount,
        state.totalCount
    )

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
                    text = stringResource(R.string.dashboard_progress_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(
                        R.string.dashboard_progress_reviewed,
                        completedCount,
                        state.totalCount
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .semantics {
                        contentDescription = progressDescription
                    },
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryCounterPill(
                    label = stringResource(R.string.status_ok),
                    count = state.passedCount,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                SummaryCounterPill(
                    label = stringResource(R.string.status_fail),
                    count = state.failedCount,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
                SummaryCounterPill(
                    label = stringResource(R.string.status_pending_plural),
                    count = state.untestedCount,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }

            if (nextModule != null) {
                val nextModuleTitle = stringResource(nextModule.titleRes)
                Button(
                    onClick = onContinueClick,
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
                        text = stringResource(R.string.dashboard_test_module, nextModuleTitle),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_all_modules_done),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCounterPill(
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
private fun ModuleDiagnosticCard(
    result: DiagnosticResult,
    onClick: () -> Unit
) {
    val pendingLabel = stringResource(R.string.status_pending)
    val untestedAltLabel = stringResource(R.string.common_untested)

    val (statusLabel, badgeContainer, badgeContent, statusIcon) = when (result.status) {
        TestStatus.UNTESTED -> QuadStatusStyle(
            label = pendingLabel,
            container = MaterialTheme.colorScheme.surfaceContainerHighest,
            content = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = Icons.Outlined.RadioButtonUnchecked
        )

        TestStatus.PASSED -> QuadStatusStyle(
            label = stringResource(R.string.status_ok),
            container = MaterialTheme.colorScheme.primaryContainer,
            content = MaterialTheme.colorScheme.onPrimaryContainer,
            icon = Icons.Rounded.CheckCircle
        )

        TestStatus.FAILED -> QuadStatusStyle(
            label = stringResource(R.string.status_fail),
            container = MaterialTheme.colorScheme.errorContainer,
            content = MaterialTheme.colorScheme.onErrorContainer,
            icon = Icons.Rounded.Error
        )
    }

    val cleanSummary = result.summary
        .trim()
        .takeIf { summary ->
            result.status != TestStatus.UNTESTED &&
                    summary.isNotEmpty() &&
                    !summary.equals(untestedAltLabel, ignoreCase = true) &&
                    !summary.equals(pendingLabel, ignoreCase = true)
        }

    Card(
        onClick = onClick,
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
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = moduleIcon(result.module),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = stringResource(result.module.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(result.module.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (cleanSummary != null) {
                    Text(
                        text = cleanSummary,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = badgeContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = badgeContent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = badgeContent,
                        maxLines = 1
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private data class QuadStatusStyle(
    val label: String,
    val container: Color,
    val content: Color,
    val icon: ImageVector
)

private fun moduleIcon(module: HardwareModule): ImageVector {
    return when (module.name) {
        "BATTERY" -> Icons.Outlined.BatteryChargingFull
        "DISPLAY" -> Icons.Outlined.Smartphone
        "AUDIO" -> Icons.Outlined.GraphicEq
        "SENSORS" -> Icons.Outlined.Sensors
        "CONNECTIVITY" -> Icons.Outlined.Wifi
        "CAMERAS" -> Icons.Outlined.CameraAlt
        else -> Icons.Outlined.Memory
    }
}

@Preview(showBackground = true, name = "Dashboard - Sesión inicial")
@Composable
private fun DashboardInitialPreview() {
    HardwareTesterTheme {
        DashboardContent(
            state = DashboardUiState.fromResults(emptyMap()),
            onModuleClick = {},
            onSettingsClick = {},
            onResetClick = {}
        )
    }
}

@Preview(showBackground = true, name = "Dashboard - Con resultados")
@Composable
private fun DashboardWithResultsPreview() {
    val sampleResults = mapOf(
        HardwareModule.BATTERY to DiagnosticResult(
            module = HardwareModule.BATTERY,
            status = TestStatus.PASSED,
            summary = stringResource(R.string.dashboard_preview_battery_summary)
        ),
        HardwareModule.AUDIO to DiagnosticResult(
            module = HardwareModule.AUDIO,
            status = TestStatus.FAILED,
            summary = stringResource(R.string.dashboard_preview_audio_summary)
        )
    )

    HardwareTesterTheme {
        DashboardContent(
            state = DashboardUiState.fromResults(sampleResults),
            onModuleClick = {},
            onSettingsClick = {},
            onResetClick = {}
        )
    }
}
