package com.manegow.hardwaretester.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.manegow.hardwaretester.core.data.DiagnosticSessionRepository
import com.manegow.hardwaretester.core.model.HardwareModule
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val sessionRepository: DiagnosticSessionRepository
): ViewModel() {
    val uiState: StateFlow<DashboardUiState> = sessionRepository.results
        .map { DashboardUiState.fromResults(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DashboardUiState.fromResults(sessionRepository.results.value)
        )

    fun resetSession() = sessionRepository.resetSession()
    fun findModuleById(moduleId: String) : HardwareModule? = HardwareModule.entries.firstOrNull { it.id == moduleId }
}