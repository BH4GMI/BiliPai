package com.android.purebilibili.core.ui.adaptive

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeviceUiProfilePolicyTest {

    @Test
    fun largeTabletPrefersEnhancedMotionTier() {
        val profile = resolveDeviceUiProfileSpec(
            widthClass = AdaptiveWidthClass.Large,
        )

        assertEquals(MotionTier.Enhanced, profile.motionTier)
        assertTrue(profile.isTablet)
    }

    @Test
    fun expandedTabletKeepsNormalMotionTierBelowTheLargeThreshold() {
        val profile = resolveDeviceUiProfileSpec(
            widthClass = AdaptiveWidthClass.Expanded,
        )

        assertEquals(MotionTier.Normal, profile.motionTier)
        assertTrue(profile.isTablet)
    }

    @Test
    fun extraLargeTabletPrefersEnhancedMotionTier() {
        val profile = resolveDeviceUiProfileSpec(
            widthClass = AdaptiveWidthClass.ExtraLarge,
        )

        assertEquals(MotionTier.Enhanced, profile.motionTier)
        assertTrue(profile.isTablet)
    }

    @Test
    fun flatPostureKeepsTheWidthDrivenTierWhileBookAndTabletopReduceMotion() {
        val flatLarge = resolveDeviceUiProfileSpec(
            widthClass = AdaptiveWidthClass.Large,
            foldPosture = AdaptiveFoldPosture.Flat,
        )
        val flatCompact = resolveDeviceUiProfileSpec(
            widthClass = AdaptiveWidthClass.Compact,
            foldPosture = AdaptiveFoldPosture.Flat,
        )
        val book = resolveDeviceUiProfileSpec(
            widthClass = AdaptiveWidthClass.Large,
            foldPosture = AdaptiveFoldPosture.Book,
        )
        val tabletop = resolveDeviceUiProfileSpec(
            widthClass = AdaptiveWidthClass.Large,
            foldPosture = AdaptiveFoldPosture.Tabletop,
        )

        assertEquals(MotionTier.Enhanced, flatLarge.motionTier)
        assertEquals(MotionTier.Normal, flatCompact.motionTier)
        assertEquals(MotionTier.Reduced, book.motionTier)
        assertEquals(MotionTier.Reduced, tabletop.motionTier)
    }

    @Test
    fun mediumTabletUsesNormalMotionTier() {
        val profile = resolveDeviceUiProfileSpec(
            widthClass = AdaptiveWidthClass.Medium,
        )

        assertEquals(MotionTier.Normal, profile.motionTier)
        assertTrue(profile.isTablet)
    }

    @Test
    fun compactPhoneUsesNormalMotionAndIsNotTablet() {
        val profile = resolveDeviceUiProfileSpec(
            widthClass = AdaptiveWidthClass.Compact,
        )

        assertEquals(MotionTier.Normal, profile.motionTier)
        assertFalse(profile.isTablet)
    }
}
