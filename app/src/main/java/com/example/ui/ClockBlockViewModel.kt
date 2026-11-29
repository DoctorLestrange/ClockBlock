package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.repository.FocusSessionRepository
import com.example.domain.AppThemeMode
import com.example.domain.FocusSessionRecord
import com.example.domain.FocusStatsSummary
import com.example.domain.PomodoroSettings
import com.example.domain.TimerPhase
import com.example.domain.TimerState
import com.example.service.TimerController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ClockBlockTab {
    TIMER,
    STATISTICS,
    SETTINGS
}

class ClockBlockViewModel(
    private val timerController: TimerController,
    private val sessionRepository: FocusSessionRepository
) : ViewModel() {

    private val clockEpochFlow = MutableStateFlow(System.currentTimeMillis())

    val timerState: StateFlow<TimerState> = timerController.state
    val settings: StateFlow<PomodoroSettings> = timerController.settings

    val stats: StateFlow<FocusStatsSummary> = sessionRepository
        .observeStatsSummary(clockEpochFlow)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = FocusStatsSummary()
        )

    fun onToggleStartPause() {
        timerController.toggleStartPause()
    }

    fun onReset() {
        timerController.reset()
    }

    fun onSkipPhase() {
        timerController.skipPhase()
    }

    fun onSelectPhase(phase: TimerPhase) {
        timerController.selectPhase(phase)
    }

    fun onAdjustIdleMinutes(deltaMinutes: Int) {
        timerController.adjustIdleFocusMinutes(deltaMinutes)
    }

    fun onToggleTheme() {
        timerController.updateSettings { current ->
            current.copy(themeMode = current.themeMode.toggled())
        }
    }

    fun onSelectTheme(mode: AppThemeMode) {
        timerController.updateSettings { current ->
            current.copy(themeMode = mode)
        }
    }

    fun onUpdateSettings(transform: (PomodoroSettings) -> PomodoroSettings) {
        timerController.updateSettings(transform)
    }

    fun onApplyPreset(focusMinutes: Int, shortBreakMinutes: Int, longBreakMinutes: Int) {
        timerController.updateSettings { current ->
            current.copy(
                focusMinutes = focusMinutes,
                shortBreakMinutes = shortBreakMinutes,
                longBreakMinutes = longBreakMinutes
            )
        }
    }

    fun onDeleteSession(sessionId: Long) {
        viewModelScope.launch {
            sessionRepository.deleteSession(sessionId)
        }
    }

    fun onRestoreSession(record: FocusSessionRecord) {
        viewModelScope.launch {
            sessionRepository.restoreSession(record)
        }
    }

    fun onClearHistory() {
        viewModelScope.launch {
            sessionRepository.clearAllSessions()
        }
    }

    fun onRefreshClock() {
        clockEpochFlow.value = System.currentTimeMillis()
    }

    fun onReconcileOnForeground() {
        clockEpochFlow.value = System.currentTimeMillis()
        viewModelScope.launch {
            timerController.reconcileNow()
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ClockBlockViewModel::class.java)) {
                return ClockBlockViewModel(
                    timerController = container.timerController,
                    sessionRepository = container.sessionRepository
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
