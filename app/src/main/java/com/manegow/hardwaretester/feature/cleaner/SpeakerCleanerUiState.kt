package com.manegow.hardwaretester.feature.cleaner

import android.annotation.SuppressLint
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

data class SpeakerCleanerUiState(
    val selectedMode: SpeakerCleanMode = SpeakerCleanMode.PULSE_165_HZ,
    val selectedDurationSeconds: Int = 30,
    val remainingSeconds: Int = 30,
    val isRunning: Boolean = false
) {
    val progress: Float
        get() = if (selectedDurationSeconds > 0) {
            (selectedDurationSeconds - remainingSeconds)
                .coerceIn(0, selectedDurationSeconds) / selectedDurationSeconds.toFloat()
        } else {
            0f
        }
}

@HiltViewModel
class SpeakerCleanerViewModel @Inject constructor(
    private val controller: SpeakerCleanerController
) : ViewModel() {

    private val _uiState = MutableStateFlow(SpeakerCleanerUiState())
    val uiState: StateFlow<SpeakerCleanerUiState> = _uiState.asStateFlow()

    private var countdownJob: Job? = null

    fun selectMode(mode: SpeakerCleanMode) {
        if (_uiState.value.isRunning) return
        _uiState.update { it.copy(selectedMode = mode) }
    }

    fun selectDuration(seconds: Int) {
        if (_uiState.value.isRunning) return
        _uiState.update {
            it.copy(
                selectedDurationSeconds = seconds,
                remainingSeconds = seconds
            )
        }
    }

    fun startCleaning() {
        val current = _uiState.value
        val duration = current.selectedDurationSeconds.coerceAtLeast(1)

        stopInternal(resetRemainingToSelected = false)
        controller.start(mode = current.selectedMode, durationSeconds = duration)

        _uiState.update {
            it.copy(
                remainingSeconds = duration,
                isRunning = true
            )
        }

        countdownJob = viewModelScope.launch {
            var remaining = duration
            while (remaining > 0) {
                delay(1_000L.milliseconds)
                remaining -= 1
                _uiState.update { it.copy(remainingSeconds = remaining) }
            }
            stopInternal(resetRemainingToSelected = true)
        }
    }

    fun stopCleaning() {
        stopInternal(resetRemainingToSelected = true)
    }

    private fun stopInternal(resetRemainingToSelected: Boolean) {
        countdownJob?.cancel()
        countdownJob = null
        controller.stop()

        _uiState.update { state ->
            state.copy(
                isRunning = false,
                remainingSeconds = if (resetRemainingToSelected) {
                    state.selectedDurationSeconds
                } else {
                    state.remainingSeconds
                }
            )
        }
    }

    @SuppressLint("EmptySuperCall")
    override fun onCleared() {
        countdownJob?.cancel()
        countdownJob = null
        controller.release()
        super.onCleared()
    }
}