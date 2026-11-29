package com.focusshield.app

import com.focusshield.app.data.PersistedShieldState
import com.focusshield.app.data.ShieldState
import com.focusshield.app.service.DetectedReadingApp
import com.focusshield.app.service.OverlayManager
import com.focusshield.app.service.ReadingRedirector
import com.focusshield.app.service.TikTokDetectorService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusShieldLogicTest {

    @Test
    fun shieldStateFromName_parsesValidAndFallsBackToIdle() {
        assertEquals(ShieldState.IDLE, ShieldState.fromName("IDLE"))
        assertEquals(ShieldState.FRICTION_ACTIVE, ShieldState.fromName("FRICTION_ACTIVE"))
        assertEquals(ShieldState.SESSION_ALLOWED, ShieldState.fromName("SESSION_ALLOWED"))
        assertEquals(ShieldState.COOLDOWN_LOCKED, ShieldState.fromName("COOLDOWN_LOCKED"))
        assertEquals(ShieldState.IDLE, ShieldState.fromName("UNKNOWN"))
        assertEquals(ShieldState.IDLE, ShieldState.fromName(null))
    }

    @Test
    fun persistedShieldState_computesRemainingMillisSafely() {
        val now = 1_000_000L
        val active = PersistedShieldState(ShieldState.SESSION_ALLOWED, now + 60_000L)
        assertEquals(60_000L, active.remainingMillis(now))

        val expired = PersistedShieldState(ShieldState.COOLDOWN_LOCKED, now - 5_000L)
        assertEquals(0L, expired.remainingMillis(now))

        val idle = PersistedShieldState(ShieldState.IDLE, 0L)
        assertEquals(0L, idle.remainingMillis(now))

        val paused = PersistedShieldState(
            state = ShieldState.SESSION_ALLOWED,
            expiresAtMillis = 0L,
            sessionPaused = true,
            pausedRemainingMillis = 12 * 60_000L
        )
        // Paused session stays frozen regardless of wall-clock time advancing
        assertEquals(12 * 60_000L, paused.remainingMillis(now))
        assertEquals(12 * 60_000L, paused.remainingMillis(now + 3_600_000L))
    }

    @Test
    fun tikTokDetector_interceptsOnlyTikTokPackagesAndIgnoresSelfAndSystemUi() {
        val ownPkg = "com.focusshield.app"
        assertTrue(TikTokDetectorService.shouldInterceptPackage("com.zhiliaoapp.musically", ownPkg))
        assertTrue(TikTokDetectorService.shouldInterceptPackage("com.ss.android.ugc.trill", ownPkg))

        assertFalse(TikTokDetectorService.shouldInterceptPackage(ownPkg, ownPkg))
        assertFalse(TikTokDetectorService.shouldInterceptPackage("com.android.systemui", ownPkg))
        assertFalse(TikTokDetectorService.shouldInterceptPackage(ReadingRedirector.DEFAULT_LNREADER_PACKAGE, ownPkg))
        assertFalse(TikTokDetectorService.shouldInterceptPackage(null, ownPkg))
        assertFalse(TikTokDetectorService.shouldInterceptPackage("", ownPkg))
    }

    @Test
    fun readingRedirector_prefersCustomOverrideThenOfficialThenFallback() {
        val official = DetectedReadingApp(
            packageName = ReadingRedirector.DEFAULT_LNREADER_PACKAGE,
            label = "LNReader",
            isCustomOverride = false
        )
        val fork = DetectedReadingApp(
            packageName = "com.example.lnreader.debug",
            label = "LNReader Debug",
            isCustomOverride = false
        )
        val customApp = DetectedReadingApp(
            packageName = "org.readera",
            label = "ReadEra",
            isCustomOverride = false
        )

        // 1. Custom override wins when present
        val overridden = ReadingRedirector.findMatchingReadingApp(
            installedApps = listOf(official, fork, customApp),
            customPackageOverride = "org.readera"
        )
        assertNotNull(overridden)
        assertEquals("org.readera", overridden?.packageName)
        assertTrue(overridden?.isCustomOverride == true)

        // 2. Official package wins when no override
        val resolvedOfficial = ReadingRedirector.findMatchingReadingApp(
            installedApps = listOf(fork, official, customApp),
            customPackageOverride = ""
        )
        assertEquals(ReadingRedirector.DEFAULT_LNREADER_PACKAGE, resolvedOfficial?.packageName)
        assertFalse(resolvedOfficial?.isCustomOverride == true)

        // 3. Fallback matches fork/debug package containing "lnreader"
        val resolvedFork = ReadingRedirector.findMatchingReadingApp(
            installedApps = listOf(customApp, fork),
            customPackageOverride = ""
        )
        assertEquals("com.example.lnreader.debug", resolvedFork?.packageName)

        // 4. Fallback matches by label containing "lnreader" (case-insensitive)
        val labelMatch = DetectedReadingApp("com.custom.reader", "My LnReader Fork", false)
        val resolvedByLabel = ReadingRedirector.findMatchingReadingApp(
            installedApps = listOf(customApp, labelMatch),
            customPackageOverride = ""
        )
        assertEquals("com.custom.reader", resolvedByLabel?.packageName)

        // 5. Returns null when nothing matches
        val none = ReadingRedirector.findMatchingReadingApp(
            installedApps = listOf(customApp),
            customPackageOverride = ""
        )
        assertNull(none)
    }

    @Test
    fun overlayFormatDuration_formatsMinutesAndHoursCorrectly() {
        assertEquals("00:00", OverlayManager.formatDuration(0L))
        assertEquals("00:00", OverlayManager.formatDuration(-5000L))
        assertEquals("00:10", OverlayManager.formatDuration(10_000L))
        assertEquals("05:00", OverlayManager.formatDuration(5 * 60_000L))
        assertEquals("01:00:00", OverlayManager.formatDuration(60 * 60_000L))
        assertEquals("01:05:09", OverlayManager.formatDuration((3600 + 5 * 60 + 9) * 1000L))
    }
}
