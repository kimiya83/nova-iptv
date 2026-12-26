package com.novaiptv.app.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteControlSettingsTest {

    @Test
    fun defaultValuesMatchExpectedConfiguration() {
        val defaults = RemoteControlSettings.Default
        assertEquals(OkButtonAction.PLAY_PAUSE, defaults.okButtonAction)
        assertEquals(BackButtonAction.EXIT_SCREEN, defaults.backButtonAction)
        assertEquals(ChannelZapBehavior.INSTANT, defaults.channelZapBehavior)
        assertEquals(LongPressOkAction.TOGGLE_FAVORITE, defaults.longPressOkAction)
        assertEquals(ColorButtonAction.FAVORITES, defaults.redButtonAction)
        assertEquals(ColorButtonAction.SEARCH, defaults.greenButtonAction)
        assertEquals(ColorButtonAction.CATEGORIES, defaults.yellowButtonAction)
        assertEquals(ColorButtonAction.SETTINGS, defaults.blueButtonAction)
        assertEquals(FocusSpeed.MEDIUM, defaults.focusSpeed)
        assertTrue(defaults.loopChannelList)
        assertTrue(defaults.fastJumpOnHold)
        assertFalse(defaults.vibrateOnPress)
        assertTrue(defaults.clickSound)
        assertTrue(defaults.showButtonHints)
        assertEquals(LongPressSensitivity.SHORT, defaults.longPressSensitivity)
    }

    @Test
    fun cycleEnumWrapsForwardAndBackward() {
        val entries = OkButtonAction.entries
        assertEquals(OkButtonAction.OPEN_DETAILS, cycleEnum(entries, OkButtonAction.PLAY_PAUSE, +1))
        assertEquals(OkButtonAction.QUICK_MENU, cycleEnum(entries, OkButtonAction.PLAY_PAUSE, -1))
        assertEquals(OkButtonAction.PLAY_PAUSE, cycleEnum(entries, OkButtonAction.QUICK_MENU, +1))
    }

    @Test
    fun enumFromNameFallsBackSafelyForUnknownValues() {
        assertEquals(OkButtonAction.PLAY_PAUSE, OkButtonAction.fromName("UNKNOWN"))
        assertEquals(BackButtonAction.EXIT_SCREEN, BackButtonAction.fromName(null))
        assertEquals(ChannelZapBehavior.INSTANT, ChannelZapBehavior.fromName("BAD"))
        assertEquals(LongPressOkAction.TOGGLE_FAVORITE, LongPressOkAction.fromName(""))
        assertEquals(ColorButtonAction.NONE, ColorButtonAction.fromName("NOPE"))
        assertEquals(FocusSpeed.MEDIUM, FocusSpeed.fromName("TURBO"))
        assertEquals(LongPressSensitivity.SHORT, LongPressSensitivity.fromName("ULTRA"))
    }

    @Test
    fun longPressSensitivityMapsLegacyDuration() {
        assertEquals(LongPressSensitivity.SHORT, LongPressSensitivity.fromDurationMs(600L))
        assertEquals(LongPressSensitivity.MEDIUM, LongPressSensitivity.fromDurationMs(1000L))
        assertEquals(LongPressSensitivity.LONG, LongPressSensitivity.fromDurationMs(1500L))
    }

    @Test
    fun focusSpeedDurationsAreOrderedSlowestToFastest() {
        assertTrue(FocusSpeed.SLOW.animationDurationMs > FocusSpeed.MEDIUM.animationDurationMs)
        assertTrue(FocusSpeed.MEDIUM.animationDurationMs > FocusSpeed.FAST.animationDurationMs)
    }
}
