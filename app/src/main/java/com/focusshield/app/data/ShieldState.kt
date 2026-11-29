package com.focusshield.app.data

enum class ShieldState {
    IDLE,
    FRICTION_ACTIVE,
    SESSION_ALLOWED,
    COOLDOWN_LOCKED;

    companion object {
        fun fromName(name: String?): ShieldState {
            return entries.firstOrNull { it.name == name } ?: IDLE
        }
    }
}

data class PersistedShieldState(
    val state: ShieldState = ShieldState.IDLE,
    val expiresAtMillis: Long = 0L,
    val sessionPaused: Boolean = false,
    val pausedRemainingMillis: Long = 0L
) {
    fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        if (state == ShieldState.SESSION_ALLOWED && sessionPaused) {
            return pausedRemainingMillis.coerceAtLeast(0L)
        }
        if (expiresAtMillis <= 0L) return 0L
        return (expiresAtMillis - nowMillis).coerceAtLeast(0L)
    }
}

data class ShieldSettings(
    val frictionDurationSec: Int = DEFAULT_FRICTION_SEC,
    val sessionDurationMin: Int = DEFAULT_SESSION_MIN,
    val cooldownDurationMin: Int = DEFAULT_COOLDOWN_MIN,
    val customReadingPackage: String = ""
) {
    companion object {
        const val DEFAULT_FRICTION_SEC = 10
        const val DEFAULT_SESSION_MIN = 5
        const val DEFAULT_COOLDOWN_MIN = 60

        const val MIN_FRICTION_SEC = 5
        const val MAX_FRICTION_SEC = 30
        const val MIN_SESSION_MIN = 2
        const val MAX_SESSION_MIN = 15
        const val MIN_COOLDOWN_MIN = 15
        const val MAX_COOLDOWN_MIN = 180
    }
}

data class DailyMetrics(
    val redirectedReadingCount: Int = 0,
    val closedTikTokCount: Int = 0,
    val bypassedCount: Int = 0,
    val focusMinutes: Int = 0
)
