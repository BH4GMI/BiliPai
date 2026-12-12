package com.android.purebilibili.feature.video.ui.components

import androidx.compose.ui.unit.dp
import com.android.purebilibili.testutil.SourceTextAssertions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoSettingsPanelActionPolicyTest {

    private val panelSource: String by lazy {
        SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/video/ui/components/VideoSettingsPanel.kt"
        )
    }

    @Test
    fun nonGlassMiuixPanelUsesSemanticSpacingWithoutChangingLegacySpecs() {
        val miuixNonGlass = resolveVideoSettingsPanelVisualSpec(
            usesTonalContainerTreatment = false,
            useMiuixNonGlassPresentation = true,
        )
        assertEquals(16.dp, miuixNonGlass.rowHorizontalPadding)
        assertEquals(12.dp, miuixNonGlass.rowVerticalPadding)
        assertEquals(20.dp, miuixNonGlass.iconSize)
        assertEquals(12.dp, miuixNonGlass.iconGap)
        assertEquals(36.dp, miuixNonGlass.chipHeight)
        assertEquals(10.dp, miuixNonGlass.chipCornerRadius)
        assertEquals(12.dp, miuixNonGlass.chipHorizontalPadding)
        assertEquals(9.dp, miuixNonGlass.chipSpacing)

        val legacyTonal = resolveVideoSettingsPanelVisualSpec(
            usesTonalContainerTreatment = true,
            useMiuixNonGlassPresentation = false,
        )
        assertEquals(13.dp, legacyTonal.chipHorizontalPadding)
        assertEquals(7.dp, legacyTonal.chipSpacing)

        val legacyMaterial = resolveVideoSettingsPanelVisualSpec(
            usesTonalContainerTreatment = false,
            useMiuixNonGlassPresentation = false,
        )
        assertEquals(14.dp, legacyMaterial.rowVerticalPadding)
        assertEquals(24.dp, legacyMaterial.iconSize)
        assertEquals(16.dp, legacyMaterial.iconGap)
        assertEquals(8.dp, legacyMaterial.chipSpacing)
    }

    @Test
    fun customPanelTextMapsSemanticRolesToMaterialTypography() {
        val textFacade = SourceTextAssertions.slice(
            panelSource,
            "private enum class VideoSettingsPanelTextRole",
            "internal data class VideoSettingsPanelVisualSpec",
        )

        // 每个语义角色只映射一次 Typography，样式由 MaterialTheme 统一提供。
        assertTrue(textFacade.contains("VideoSettingsPanelTextRole.TITLE -> MaterialTheme.typography.titleSmall"))
        assertTrue(textFacade.contains("VideoSettingsPanelTextRole.BODY -> MaterialTheme.typography.bodySmall"))
        assertTrue(textFacade.contains("VideoSettingsPanelTextRole.OPTION -> MaterialTheme.typography.labelMedium"))
        assertTrue(textFacade.contains("VideoSettingsPanelTextRole.DIAGNOSTIC -> MaterialTheme.typography.labelSmall"))
        // 旧的字号覆盖已移除，但仍允许调用方传入字重。
        assertFalse(textFacade.contains("legacyFontSize"))
        assertTrue(textFacade.contains("legacyFontWeight: FontWeight? = null"))
        assertTrue(textFacade.contains("style = style"))
        assertTrue(panelSource.contains("val useMiuixNonGlassPresentation = isMiuixNonGlassEnabled()"))
    }

    @Test
    fun compactPhone_usesDenseScrollablePills() {
        val policy = resolveVideoSettingsPanelActionPolicy(widthDp = 393)

        assertEquals(10, policy.rowItemSpacingDp)
        assertEquals(46, policy.pillHeightDp)
        assertEquals(116, policy.pillMinWidthDp)
        assertEquals(18, policy.pillIconSizeDp)
        assertEquals(14, policy.pillHorizontalPaddingDp)
    }

    @Test
    fun mediumTablet_expandsPillTargets() {
        val policy = resolveVideoSettingsPanelActionPolicy(widthDp = 720)

        assertEquals(12, policy.rowItemSpacingDp)
        assertEquals(48, policy.pillHeightDp)
        assertEquals(126, policy.pillMinWidthDp)
        assertEquals(18, policy.pillIconSizeDp)
        assertEquals(16, policy.pillHorizontalPaddingDp)
    }

    @Test
    fun expandedTablet_usesLargestPillTier() {
        val policy = resolveVideoSettingsPanelActionPolicy(widthDp = 1024)

        assertEquals(12, policy.rowItemSpacingDp)
        assertEquals(50, policy.pillHeightDp)
        assertEquals(136, policy.pillMinWidthDp)
        assertEquals(19, policy.pillIconSizeDp)
        assertEquals(16, policy.pillHorizontalPaddingDp)
    }

    @Test
    fun videoSettingsPanel_exposesLongPressSpeedLockSwitch() {
        assertTrue(panelSource.contains("R.string.w9v_long_press_speed_lock_title"))
        assertTrue(panelSource.contains("R.string.w9v_long_press_speed_lock_sub"))
        assertTrue(panelSource.contains("setLongPressSpeedLockEnabled"))
    }

    @Test
    fun videoSettingsPanel_usesStyleNeutralPreferenceEntrypoints() {
        assertTrue(panelSource.contains("VideoSettingsSwitchRow("))
        assertTrue(panelSource.contains("AppSwitchPreference("))
        assertTrue(panelSource.contains("rememberAppPlayerChromeProfile()"))
        // 弹幕设置入口由 PlayerSettingsRow + 产品文案资源承载。
        assertTrue(panelSource.contains("PlayerSettingsRow(DANMAKU_SETTINGS.localizedTitle())"))
        assertTrue(panelSource.contains("onDanmakuSettingsClick"))
        assertFalse(
            "旧 AppPreference 入口已由 VideoSettingsSwitchRow/PlayerSettingsRow 取代",
            panelSource.contains("AppPreference("),
        )
        assertFalse(panelSource.contains("title = \"弹幕设置\""))
    }
}
