package com.focusshield.app.data

import com.focusshield.app.data.dao.FocusSessionDao
import com.focusshield.app.data.dao.InterceptionEventDao
import com.focusshield.app.data.entity.FocusSession
import com.focusshield.app.data.entity.InterceptionEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.Calendar

class FocusShieldRepository(
    private val interceptionEventDao: InterceptionEventDao,
    private val focusSessionDao: FocusSessionDao,
    private val settingsDataStore: SettingsDataStore
) {

    val shieldStateFlow: Flow<PersistedShieldState> = settingsDataStore.stateFlow
    val settingsFlow: Flow<ShieldSettings> = settingsDataStore.settingsFlow

    fun observeTodayMetrics(): Flow<DailyMetrics> {
        val startOfDay = startOfTodayMillis()
        return combine(
            interceptionEventDao.observeCountByActionSince(
                InterceptionEvent.ACTION_REDIRECTED_READING,
                startOfDay
            ),
            interceptionEventDao.observeCountByActionSince(
                InterceptionEvent.ACTION_CLOSED,
                startOfDay
            ),
            interceptionEventDao.observeCountByActionSince(
                InterceptionEvent.ACTION_BYPASSED,
                startOfDay
            ),
            focusSessionDao.observeFocusMinutesSince(startOfDay)
        ) { redirected, closed, bypassed, focusMin ->
            DailyMetrics(
                redirectedReadingCount = redirected,
                closedTikTokCount = closed,
                bypassedCount = bypassed,
                focusMinutes = focusMin
            )
        }
    }

    suspend fun recordInterceptionEvent(appPackage: String, actionTaken: String) {
        interceptionEventDao.insert(
            InterceptionEvent(
                timestamp = System.currentTimeMillis(),
                appPackage = appPackage,
                actionTaken = actionTaken
            )
        )
    }

    suspend fun recordFocusSession(
        startTime: Long,
        targetDurationMin: Int,
        actualDurationMin: Int,
        completed: Boolean
    ) {
        focusSessionDao.insert(
            FocusSession(
                startTime = startTime,
                targetDurationMin = targetDurationMin,
                actualDurationMin = actualDurationMin,
                completed = completed
            )
        )
    }

    suspend fun getEffectiveState(nowMillis: Long = System.currentTimeMillis()): PersistedShieldState {
        val current = settingsDataStore.getCurrentState()
        val settings = settingsDataStore.getCurrentSettings()
        return when (current.state) {
            ShieldState.SESSION_ALLOWED -> {
                if (current.sessionPaused) {
                    if (current.pausedRemainingMillis > 0L) {
                        current
                    } else {
                        val locked = PersistedShieldState(
                            state = ShieldState.COOLDOWN_LOCKED,
                            expiresAtMillis = nowMillis + settings.cooldownDurationMin * 60_000L
                        )
                        settingsDataStore.setShieldState(locked.state, locked.expiresAtMillis)
                        locked
                    }
                } else if (current.expiresAtMillis > nowMillis) {
                    current
                } else {
                    val cooldownEnd = current.expiresAtMillis + settings.cooldownDurationMin * 60_000L
                    if (cooldownEnd > nowMillis) {
                        val locked = PersistedShieldState(ShieldState.COOLDOWN_LOCKED, cooldownEnd)
                        settingsDataStore.setShieldState(locked.state, locked.expiresAtMillis)
                        locked
                    } else {
                        val idle = PersistedShieldState(ShieldState.IDLE, 0L)
                        settingsDataStore.setShieldState(idle.state, 0L)
                        idle
                    }
                }
            }

            ShieldState.COOLDOWN_LOCKED -> {
                if (current.expiresAtMillis > nowMillis) {
                    current
                } else {
                    val idle = PersistedShieldState(ShieldState.IDLE, 0L)
                    settingsDataStore.setShieldState(idle.state, 0L)
                    idle
                }
            }

            ShieldState.IDLE, ShieldState.FRICTION_ACTIVE -> current
        }
    }

    suspend fun getSettings(): ShieldSettings = settingsDataStore.getCurrentSettings()

    suspend fun setIdle() {
        settingsDataStore.setShieldState(ShieldState.IDLE, 0L)
    }

    suspend fun setFrictionActive() {
        settingsDataStore.setShieldState(ShieldState.FRICTION_ACTIVE, 0L)
    }

    suspend fun startAllowedSession(durationMin: Int): Long {
        val expiresAt = System.currentTimeMillis() + durationMin * 60_000L
        settingsDataStore.setShieldState(
            state = ShieldState.SESSION_ALLOWED,
            expiresAtMillis = expiresAt,
            sessionPaused = false,
            pausedRemainingMillis = 0L
        )
        return expiresAt
    }

    suspend fun pauseAllowedSession(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val current = settingsDataStore.getCurrentState()
        if (current.state != ShieldState.SESSION_ALLOWED || current.sessionPaused) {
            return false
        }
        val remaining = (current.expiresAtMillis - nowMillis).coerceAtLeast(0L)
        if (remaining > 0L) {
            settingsDataStore.setShieldState(
                state = ShieldState.SESSION_ALLOWED,
                expiresAtMillis = 0L,
                sessionPaused = true,
                pausedRemainingMillis = remaining
            )
            return true
        } else {
            val settings = settingsDataStore.getCurrentSettings()
            startCooldown(settings.cooldownDurationMin)
            return false
        }
    }

    suspend fun resumeAllowedSession(nowMillis: Long = System.currentTimeMillis()): Long? {
        val current = settingsDataStore.getCurrentState()
        if (current.state != ShieldState.SESSION_ALLOWED) return null
        if (!current.sessionPaused) {
            return if (current.expiresAtMillis > nowMillis) current.expiresAtMillis else null
        }
        val remaining = current.pausedRemainingMillis
        if (remaining <= 0L) return null
        val newExpiresAt = nowMillis + remaining
        settingsDataStore.setShieldState(
            state = ShieldState.SESSION_ALLOWED,
            expiresAtMillis = newExpiresAt,
            sessionPaused = false,
            pausedRemainingMillis = 0L
        )
        return newExpiresAt
    }

    suspend fun startCooldown(cooldownMin: Int): Long {
        val expiresAt = System.currentTimeMillis() + cooldownMin * 60_000L
        settingsDataStore.setShieldState(
            state = ShieldState.COOLDOWN_LOCKED,
            expiresAtMillis = expiresAt,
            sessionPaused = false,
            pausedRemainingMillis = 0L
        )
        return expiresAt
    }

    suspend fun updateFrictionDurationSec(seconds: Int) =
        settingsDataStore.setFrictionDurationSec(seconds)

    suspend fun updateSessionDurationMin(minutes: Int) =
        settingsDataStore.setSessionDurationMin(minutes)

    suspend fun updateCooldownDurationMin(minutes: Int) =
        settingsDataStore.setCooldownDurationMin(minutes)

    suspend fun updateCustomReadingPackage(packageName: String) =
        settingsDataStore.setCustomReadingPackage(packageName)

    companion object {
        fun startOfTodayMillis(): Long {
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }
    }
}
