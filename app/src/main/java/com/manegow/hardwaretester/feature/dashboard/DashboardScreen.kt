package com.manegow.hardwaretester.feature.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manegow.hardwaretester.core.model.DiagnosticResult
import com.manegow.hardwaretester.core.model.HardwareModule
import com.manegow.hardwaretester.core.model.TestStatus
import com.manegow.hardwaretester.ui.theme.HardwareTesterTheme

@Composable
fun DashboardScreen(
    onModuleClick: (HardwareModule) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    DashboardContent(
        state = state,
        onModuleClick = onModuleClick,
        onResetClick = viewModel::resetSession
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardContent(
    state: DashboardUiState,
    onModuleClick: (HardwareModule) -> Unit,
    onResetClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Hardware Tester") },
                actions = {
                    TextButton(onClick = onResetClick) {
                        Text("Reiniciar")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SessionSummaryCard(state = state)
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
private fun SessionSummaryCard(state: DashboardUiState) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Resumen de diagnóstico",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("OK: ${state.passedCount}")
                Text("Falla: ${state.failedCount}")
                Text("Pendientes: ${state.untestedCount}/${state.totalCount}")
            }
        }
    }
}

@Composable
private fun ModuleDiagnosticCard(
    result: DiagnosticResult,
    onClick: () -> Unit
) {
    val statusLabel = when (result.status) {
        TestStatus.UNTESTED -> "Sin probar"
        TestStatus.PASSED -> "OK"
        TestStatus.FAILED -> "Con falla"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.module.title,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = result.module.description,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = result.summary,
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Spacer(modifier = Modifier.padding(horizontal = 8.dp))
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Preview(showBackground = true, name = "Dashboard - Sesión inicial")
@Composable
private fun DashboardInitialPreview() {
    HardwareTesterTheme {
        DashboardContent(
            state = DashboardUiState.fromResults(emptyMap()),
            onModuleClick = {},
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
            summary = "3.92 V • 31.4 °C • Salud buena"
        ),
        HardwareModule.AUDIO to DiagnosticResult(
            module = HardwareModule.AUDIO,
            status = TestStatus.FAILED,
            summary = "Micrófono principal sin respuesta"
        )
    )

    HardwareTesterTheme {
        DashboardContent(
            state = DashboardUiState.fromResults(sampleResults),
            onModuleClick = {},
            onResetClick = {}
        )
    }
}
