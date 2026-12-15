package com.manegow.hardwaretester.feature.connectivity

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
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
        onMarkModuleResult = viewModel::markModuleResult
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
    onMarkModuleResult: (TestStatus) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Conectividad") },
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
                            contentDescription = "Reiniciar pruebas de conectividad"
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
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Completadas: ${state.passedCount}/${state.resolvedItems.size} • Fallas: ${state.failedCount}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Evalúa Wi-Fi, Bluetooth, datos móviles y GPS o marca cada subprueba manualmente.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Button(
                                onClick = onRunAllChecks,
                                enabled = !state.isScanning,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                                Text(if (state.isScanning) "Comprobando..." else "Comprobar todo")
                            }
                        }
                    }
                }

                items(state.resolvedItems, key = { it.type.name }) { item ->
                    val statusLabel = when (item.status) {
                        ConnectivitySubTestStatus.PASSED -> "OK"
                        ConnectivitySubTestStatus.FAILED -> "Falla"
                        ConnectivitySubTestStatus.PENDING -> "Pendiente"
                    }

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${item.type.title} ($statusLabel)",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = item.detailText,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onCheckSubTest(item.type) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Probar")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onOverrideSubTest(item.type, ConnectivitySubTestStatus.FAILED) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Marcar falla")
                                }
                                OutlinedButton(
                                    onClick = { onOverrideSubTest(item.type, ConnectivitySubTestStatus.PASSED) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Marcar OK")
                                }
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
