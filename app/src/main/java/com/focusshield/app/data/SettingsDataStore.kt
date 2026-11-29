package com.focusshield.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.focusShieldDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "focus_shield_prefs"
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val SHIELD_STATE = stringPreferencesKey("shield_state")
        val STATE_EXPIRES_AT = longPreferencesKey("state_expires_at")
        val SESSION_PAUSED = booleanPreferencesKey("session_paused")
        val PAUSED_REMAINING_MILLIS = longPreferencesKey("paused_remaining_millis")
        val FRICTION_DURATION_SEC = intPreferencesKey("friction_duration_sec")
        val SESSION_DURATION_MIN = intPreferencesKey("session_duration_min")
        val COOLDOWN_DURATION_MIN = intPreferencesKey("cooldown_duration_min")
        val CUSTOM_READING_PACKAGE = stringPreferencesKey("custom_reading_package")
    }

    val stateFlow: Flow<PersistedShieldState> = context.focusShieldDataStore.data.map { prefs ->
        PersistedShieldState(
            state = ShieldState.fromName(prefs[Keys.SHIELD_STATE]),
            expiresAtMillis = prefs[Keys.STATE_EXPIRES_AT] ?: 0L,
            sessionPaused = prefs[Keys.SESSION_PAUSED] ?: false,
            pausedRemainingMillis = prefs[Keys.PAUSED_REMAINING_MILLIS] ?: 0L
        )
    }

    val settingsFlow: Flow<ShieldSettings> = context.focusShieldDataStore.data.map { prefs ->
        ShieldSettings(
            frictionDurationSec = (prefs[Keys.FRICTION_DURATION_SEC]
                ?: ShieldSettings.DEFAULT_FRICTION_SEC)
                .coerceIn(ShieldSettings.MIN_FRICTION_SEC, ShieldSettings.MAX_FRICTION_SEC),
            sessionDurationMin = (prefs[Keys.SESSION_DURATION_MIN]
                ?: ShieldSettings.DEFAULT_SESSION_MIN)
                .coerceIn(ShieldSettings.MIN_SESSION_MIN, ShieldSettings.MAX_SESSION_MIN),
            cooldownDurationMin = (prefs[Keys.COOLDOWN_DURATION_MIN]
                ?: ShieldSettings.DEFAULT_COOLDOWN_MIN)
                .coerceIn(ShieldSettings.MIN_COOLDOWN_MIN, ShieldSettings.MAX_COOLDOWN_MIN),
            customReadingPackage = prefs[Keys.CUSTOM_READING_PACKAGE] ?: ""
        )
    }

    suspend fun getCurrentState(): PersistedShieldState = stateFlow.first()

    suspend fun getCurrentSettings(): ShieldSettings = settingsFlow.first()

    suspend fun setShieldState(
        state: ShieldState,
        expiresAtMillis: Long = 0L,
        sessionPaused: Boolean = false,
        pausedRemainingMillis: Long = 0L
    ) {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.SHIELD_STATE] = state.name
            prefs[Keys.STATE_EXPIRES_AT] = expiresAtMillis
            prefs[Keys.SESSION_PAUSED] = sessionPaused
            prefs[Keys.PAUSED_REMAINING_MILLIS] = pausedRemainingMillis
        }
    }

    suspend fun setFrictionDurationSec(seconds: Int) {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.FRICTION_DURATION_SEC] = seconds.coerceIn(
                ShieldSettings.MIN_FRICTION_SEC,
                ShieldSettings.MAX_FRICTION_SEC
            )
        }
    }

    suspend fun setSessionDurationMin(minutes: Int) {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.SESSION_DURATION_MIN] = minutes.coerceIn(
                ShieldSettings.MIN_SESSION_MIN,
                ShieldSettings.MAX_SESSION_MIN
            )
        }
    }

    suspend fun setCooldownDurationMin(minutes: Int) {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.COOLDOWN_DURATION_MIN] = minutes.coerceIn(
                ShieldSettings.MIN_COOLDOWN_MIN,
                ShieldSettings.MAX_COOLDOWN_MIN
            )
        }
    }

    suspend fun setCustomReadingPackage(packageName: String) {
        context.focusShieldDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_READING_PACKAGE] = packageName.trim()
        }
    }
}
