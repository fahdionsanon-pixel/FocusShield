package com.focusshield.app.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.focusshield.app.FocusShieldApp
import com.focusshield.app.data.DailyMetrics
import com.focusshield.app.data.FocusShieldRepository
import com.focusshield.app.data.PersistedShieldState
import com.focusshield.app.data.ShieldSettings
import com.focusshield.app.service.DetectedReadingApp
import com.focusshield.app.service.ReadingRedirector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class FocusTimerUiState(
    val selectedDurationMin: Int = 25,
    val isRunning: Boolean = false,
    val remainingSeconds: Int = 25 * 60,
    val lastSessionMessage: String? = null
)

class FocusShieldViewModel(
    application: Application,
    private val repository: FocusShieldRepository
) : AndroidViewModel(application) {

    val todayMetrics: StateFlow<DailyMetrics> = repository.observeTodayMetrics()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DailyMetrics())

    val shieldState: StateFlow<PersistedShieldState> = repository.shieldStateFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PersistedShieldState())

    val settings: StateFlow<ShieldSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ShieldSettings())

    private val _focusTimer = MutableStateFlow(FocusTimerUiState())
    val focusTimer: StateFlow<FocusTimerUiState> = _focusTimer.asStateFlow()

    private val _detectedReadingApp = MutableStateFlow<DetectedReadingApp?>(null)
    val detectedReadingApp: StateFlow<DetectedReadingApp?> = _detectedReadingApp.asStateFlow()

    private val _installedApps = MutableStateFlow<List<DetectedReadingApp>>(emptyList())
    val installedApps: StateFlow<List<DetectedReadingApp>> = _installedApps.asStateFlow()

    private var focusJob: Job? = null
    private var focusStartTimeMillis: Long = 0L

    init {
        viewModelScope.launch {
            settings.collect { currentSettings ->
                refreshDetectedReadingApp(currentSettings.customReadingPackage)
            }
        }
        viewModelScope.launch {
            repository.getEffectiveState()
        }
    }

    fun refreshShieldState() {
        viewModelScope.launch {
            repository.getEffectiveState()
        }
    }

    fun refreshDetectedReadingApp(overridePackage: String = settings.value.customReadingPackage) {
        viewModelScope.launch(Dispatchers.IO) {
            val resolved = ReadingRedirector.resolveTargetApp(
                context = getApplication(),
                customPackageOverride = overridePackage
            )
            _detectedReadingApp.value = resolved
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val apps = ReadingRedirector.getInstalledLaunchableApps(getApplication())
            _installedApps.value = apps
        }
    }

    fun launchReadingApp() {
        val customPkg = settings.value.customReadingPackage
        ReadingRedirector.launchReadingApp(
            context = getApplication(),
            customPackageOverride = customPkg
        )
    }

    fun selectFocusDuration(minutes: Int) {
        if (_focusTimer.value.isRunning) return
        _focusTimer.value = FocusTimerUiState(
            selectedDurationMin = minutes,
            isRunning = false,
            remainingSeconds = minutes * 60,
            lastSessionMessage = null
        )
    }

    fun startFocusSession() {
        if (_focusTimer.value.isRunning) return
        val targetMin = _focusTimer.value.selectedDurationMin
        val totalSeconds = targetMin * 60
        focusStartTimeMillis = System.currentTimeMillis()
        val focusEndTimeMillis = focusStartTimeMillis + totalSeconds * 1000L
        _focusTimer.value = _focusTimer.value.copy(
            isRunning = true,
            remainingSeconds = totalSeconds,
            lastSessionMessage = null
        )

        focusJob?.cancel()
        focusJob = viewModelScope.launch {
            while (isActive) {
                val remaining = ((focusEndTimeMillis - System.currentTimeMillis() + 999L) / 1000L)
                    .toInt()
                    .coerceAtLeast(0)
                _focusTimer.value = _focusTimer.value.copy(remainingSeconds = remaining)
                if (remaining == 0) {
                    withContext(Dispatchers.IO) {
                        repository.recordFocusSession(
                            startTime = focusStartTimeMillis,
                            targetDurationMin = targetMin,
                            actualDurationMin = targetMin,
                            completed = true
                        )
                    }
                    _focusTimer.value = FocusTimerUiState(
                        selectedDurationMin = targetMin,
                        isRunning = false,
                        remainingSeconds = targetMin * 60,
                        lastSessionMessage = "Session de $targetMin min terminée et enregistrée."
                    )
                    break
                }
                delay(1000L)
            }
        }
    }

    fun abandonFocusSession() {
        val current = _focusTimer.value
        if (!current.isRunning) return
        focusJob?.cancel()
        focusJob = null

        val elapsedSec = (current.selectedDurationMin * 60 - current.remainingSeconds)
            .coerceAtLeast(0)
        val actualMin = elapsedSec / 60

        viewModelScope.launch(Dispatchers.IO) {
            repository.recordFocusSession(
                startTime = focusStartTimeMillis,
                targetDurationMin = current.selectedDurationMin,
                actualDurationMin = actualMin,
                completed = false
            )
        }

        _focusTimer.value = FocusTimerUiState(
            selectedDurationMin = current.selectedDurationMin,
            isRunning = false,
            remainingSeconds = current.selectedDurationMin * 60,
            lastSessionMessage = "Session abandonnée ($actualMin min enregistrées)."
        )
    }

    fun updateFrictionDurationSec(seconds: Int) {
        viewModelScope.launch { repository.updateFrictionDurationSec(seconds) }
    }

    fun updateSessionDurationMin(minutes: Int) {
        viewModelScope.launch { repository.updateSessionDurationMin(minutes) }
    }

    fun updateCooldownDurationMin(minutes: Int) {
        viewModelScope.launch { repository.updateCooldownDurationMin(minutes) }
    }

    fun updateCustomReadingPackage(packageName: String) {
        viewModelScope.launch {
            repository.updateCustomReadingPackage(packageName)
            refreshDetectedReadingApp(packageName)
        }
    }

    override fun onCleared() {
        focusJob?.cancel()
        super.onCleared()
    }

    class Factory(private val app: FocusShieldApp) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FocusShieldViewModel(app, app.repository) as T
        }
    }
}
