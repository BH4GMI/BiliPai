package com.android.purebilibili.feature.home.components

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.theme.AndroidNativeVariant
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.UiPreset
import com.android.purebilibili.core.theme.resolveUiStyle
import com.android.purebilibili.core.ui.AppTopTabPresentation
import com.android.purebilibili.core.ui.resolveAppTopChromePolicy
import com.android.purebilibili.testutil.SourceTextAssertions
import java.io.File
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TopTabStylePolicyTest {

    @Test
    fun `md3 top tabs use official floating toolbar only when liquid glass is off`() {
        assertTrue(
            shouldUseOfficialMd3HomeTopToolbar(
                uiStyle = AppUiStyle.MATERIAL3,
                liquidGlassEnabled = false,
            )
        )
        assertFalse(
            shouldUseOfficialMd3HomeTopToolbar(
                uiStyle = AppUiStyle.MATERIAL3,
                liquidGlassEnabled = true,
            )
        )
        assertFalse(
            shouldUseOfficialMd3HomeTopToolbar(
                uiStyle = AppUiStyle.MIUIX,
                liquidGlassEnabled = false,
            )
        )
        assertTrue(
            shouldUseOfficialMiuixHomeTopTabs(
                uiStyle = AppUiStyle.MIUIX,
                liquidGlassEnabled = false,
            )
        )
        assertFalse(
            shouldUseOfficialMiuixHomeTopTabs(
                uiStyle = AppUiStyle.MIUIX,
                liquidGlassEnabled = true,
            )
        )
        assertFalse(
            shouldUseOfficialMiuixHomeTopTabs(
                uiStyle = AppUiStyle.MATERIAL3,
                liquidGlassEnabled = false,
            )
        )

        val topDock = sourceText(
            "app/src/main/java/com/android/purebilibili/feature/home/components/" +
                "HomeTopTabFloatingDock.kt"
        )
        assertTrue(topDock.contains("AppMaterial3Toolbar("))
        assertTrue(topDock.contains("FilledTonalButton("))
        assertTrue(topDock.contains("FilledTonalIconButton("))
        val topBar = sourceText("app/src/main/java/com/android/purebilibili/feature/home/components/TopBar.kt")
        assertTrue(topBar.contains("shouldUseOfficialMiuixHomeTopTabs("))
        assertFalse(topBar.contains("AppNativeTabRow("))
        assertTrue(topBar.contains("showIcon = showIcon"))
        assertTrue(topBar.contains("showText = showText"))
        assertTrue(topBar.contains(".align(Alignment.Center)"))
    }

    @Test
    fun `floating plus liquid uses liquid glass`() {
        val state = resolveTopTabStyle(
            isBottomBarFloating = true,
            isBottomBarBlurEnabled = true,
            isLiquidGlassEnabled = true
        )

        assertEquals(true, state.floating)
        assertEquals(TopTabMaterialMode.LIQUID_GLASS, state.materialMode)
    }

    @Test
    fun `floating without liquid but blur enabled uses blur`() {
        val state = resolveTopTabStyle(
            isBottomBarFloating = true,
            isBottomBarBlurEnabled = true,
            isLiquidGlassEnabled = false
        )

        assertEquals(true, state.floating)
        assertEquals(TopTabMaterialMode.BLUR, state.materialMode)
    }

    @Test
    fun `floating without blur and liquid uses plain`() {
        val state = resolveTopTabStyle(
            isBottomBarFloating = true,
            isBottomBarBlurEnabled = false,
            isLiquidGlassEnabled = false
        )

        assertEquals(true, state.floating)
        assertEquals(TopTabMaterialMode.PLAIN, state.materialMode)
    }

    @Test
    fun `docked with blur uses blur`() {
        val state = resolveTopTabStyle(
            isBottomBarFloating = false,
            isBottomBarBlurEnabled = true,
            isLiquidGlassEnabled = false
        )

        assertEquals(false, state.floating)
        assertEquals(TopTabMaterialMode.BLUR, state.materialMode)
    }

    @Test
    fun `docked with liquid uses liquid glass when blur enabled`() {
        val state = resolveTopTabStyle(
            isBottomBarFloating = false,
            isBottomBarBlurEnabled = true,
            isLiquidGlassEnabled = true
        )

        assertEquals(false, state.floating)
        assertEquals(TopTabMaterialMode.LIQUID_GLASS, state.materialMode)
    }

    @Test
    fun `docked with liquid uses liquid glass without blur`() {
        val state = resolveTopTabStyle(
            isBottomBarFloating = false,
            isBottomBarBlurEnabled = false,
            isLiquidGlassEnabled = true
        )

        assertEquals(false, state.floating)
        assertEquals(TopTabMaterialMode.LIQUID_GLASS, state.materialMode)
    }

    @Test
    fun `reduced interaction budget keeps liquid glass home header tab material mode`() {
        assertEquals(
            TopTabMaterialMode.LIQUID_GLASS,
            resolveEffectiveHomeHeaderTabMaterialMode(
                materialMode = TopTabMaterialMode.LIQUID_GLASS,
                interactionBudget = HomeInteractionMotionBudget.REDUCED
            )
        )
        assertEquals(
            TopTabMaterialMode.BLUR,
            resolveEffectiveHomeHeaderTabMaterialMode(
                materialMode = TopTabMaterialMode.BLUR,
                interactionBudget = HomeInteractionMotionBudget.REDUCED
            )
        )
    }

    @Test
    fun `top tab liquid glass follows requested state regardless of interaction budget`() {
        assertTrue(
            resolveEffectiveTopTabLiquidGlassEnabled(
                isLiquidGlassEnabled = true,
                interactionBudget = HomeInteractionMotionBudget.FULL
            )
        )
        assertTrue(
            resolveEffectiveTopTabLiquidGlassEnabled(
                isLiquidGlassEnabled = true,
                interactionBudget = HomeInteractionMotionBudget.REDUCED
            )
        )
        assertFalse(
            resolveEffectiveTopTabLiquidGlassEnabled(
                isLiquidGlassEnabled = false,
                interactionBudget = HomeInteractionMotionBudget.FULL
            )
        )
    }

    @Test
    fun `home top tab material mode only keeps blur or plain`() {
        assertEquals(TopTabMaterialMode.BLUR, resolveHomeTopTabMaterialMode(headerBlurEnabled = true))
        assertEquals(TopTabMaterialMode.PLAIN, resolveHomeTopTabMaterialMode(headerBlurEnabled = false))
    }

    @Test
    fun `home top tab presentation routes by preset and native variant`() {
        // iOS 输入经迁移表并入 MIUIX，两值风格现在共用新的移动指示器呈现。
        assertEquals(
            AppTopTabPresentation.MATERIAL_UNDERLINE,
            topStyle(UiPreset.IOS, AndroidNativeVariant.MATERIAL3).presentation
        )
        assertEquals(
            AppTopTabPresentation.MATERIAL_UNDERLINE,
            topStyle(UiPreset.MD3, AndroidNativeVariant.MATERIAL3).presentation
        )
        assertEquals(
            AppTopTabPresentation.MATERIAL_UNDERLINE,
            topStyle(UiPreset.MD3, AndroidNativeVariant.MIUIX).presentation
        )
        assertEquals(
            AppTopTabPresentation.MATERIAL_UNDERLINE,
            topStyle(UiPreset.MD3, AndroidNativeVariant.MIUIX, labelMode = 0).presentation
        )
    }

    @Test
    fun `home top preset style keeps migrated ios aligned with miuix text tabs`() {
        val ios = topStyle(UiPreset.IOS, AndroidNativeVariant.MATERIAL3)
        val material3 = topStyle(UiPreset.MD3, AndroidNativeVariant.MATERIAL3)
        val miuix = topStyle(UiPreset.MD3, AndroidNativeVariant.MIUIX)

        // 2B 迁移：iOS 输入并入 MIUIX，与 miuix 呈现完全一致。
        assertEquals(miuix.searchBarHeight, ios.searchBarHeight)
        assertEquals(miuix.unifiedPanelCornerRadius, ios.unifiedPanelCornerRadius)
        // MD3 原生主题保留 48dp 紧凑搜索高度，MIUIX 使用 44dp。
        assertEquals(48.dp, material3.searchBarHeight)
        assertNotEquals(material3.searchBarHeight, miuix.searchBarHeight)
        // 2B 迁移：iOS 输入并入 MIUIX，与 miuix 呈现一致。
        assertEquals(AppTopTabPresentation.MATERIAL_UNDERLINE, ios.presentation)
        assertEquals(AppTopTabPresentation.MATERIAL_UNDERLINE, material3.presentation)
        assertEquals(AppTopTabPresentation.MATERIAL_UNDERLINE, miuix.presentation)
        assertEquals(TopTabIndicatorStyle.MATERIAL, ios.indicatorStyle)
        assertEquals(TopTabIndicatorStyle.MATERIAL, material3.indicatorStyle)
        assertEquals(TopTabIndicatorStyle.MATERIAL, miuix.indicatorStyle)
    }

    @Test
    fun `miuix icon modes use the shared compact top tab geometry`() {
        val iconAndText = topStyle(UiPreset.MD3, AndroidNativeVariant.MIUIX, labelMode = 0)

        assertEquals(AppTopTabPresentation.MATERIAL_UNDERLINE, iconAndText.presentation)
        assertEquals(resolveHomeTopDockShellHeight(isFloatingStyle = false), iconAndText.tabRowHeightDocked)
        assertEquals(resolveHomeTopDockShellHeight(isFloatingStyle = true), iconAndText.tabRowHeightFloating)
        assertEquals(30.dp, iconAndText.md3VisualSpec.selectedCapsuleHeight)
        // 动作按钮尺寸与 MATERIAL_UNDERLINE 预设同源（32 + 8 + 2 = 42dp），不再写死旧档位 44dp。
        assertEquals(
            resolveMd3TopTabActionButtonSize(
                isFloatingStyle = false,
                presentation = AppTopTabPresentation.MATERIAL_UNDERLINE,
            ),
            iconAndText.actionButtonSizeDocked,
        )
    }

    @Test
    fun `miuix top panel reserves extra content gap below category tabs`() {
        val ios = topStyle(UiPreset.IOS, AndroidNativeVariant.MATERIAL3)
        val material3 = topStyle(UiPreset.MD3, AndroidNativeVariant.MATERIAL3)
        val miuix = topStyle(UiPreset.MD3, AndroidNativeVariant.MIUIX)

        // 2B 迁移：iOS 输入并入 MIUIX；MATERIAL_UNDERLINE 不再预留内容底部间隙。
        assertEquals(0.dp, ios.reservedContentBottomGap)
        assertEquals(0.dp, material3.reservedContentBottomGap)
        assertEquals(0.dp, miuix.reservedContentBottomGap)
        assertEquals(
            0.dp,
            resolveHomeTopReservedContentBottomGap(
                uiPreset = UiPreset.MD3,
                androidNativeVariant = AndroidNativeVariant.MIUIX
            )
        )
        // Feed air under dock is owned by tabsToContent (list padding), not panel bottom gap.
        assertEquals(6.dp, ios.tabsToContentSpacing)
        assertEquals(6.dp, material3.tabsToContentSpacing)
        assertEquals(6.dp, miuix.tabsToContentSpacing)
    }

    @Test
    fun `home top settings button converges to unified edge control height`() {
        assertEquals(
            36.dp, // 两主题统一：与头像、搜索胶囊同高
            resolveHomeTopSettingsButtonSize(
                uiPreset = UiPreset.IOS,
                androidNativeVariant = AndroidNativeVariant.MATERIAL3
            )
        )
        assertEquals(
            36.dp,
            resolveHomeTopSettingsButtonSize(
                uiPreset = UiPreset.MD3,
                androidNativeVariant = AndroidNativeVariant.MATERIAL3
            )
        )
        assertEquals(
            36.dp,
            resolveHomeTopSettingsButtonSize(
                uiPreset = UiPreset.MD3,
                androidNativeVariant = AndroidNativeVariant.MIUIX
            )
        )
        assertEquals(
            18.dp,
            resolveHomeTopSettingsIconSize(
                uiPreset = UiPreset.IOS,
                androidNativeVariant = AndroidNativeVariant.MATERIAL3
            )
        )
        assertEquals(
            18.dp,
            resolveHomeTopSettingsIconSize(
                uiPreset = UiPreset.MD3,
                androidNativeVariant = AndroidNativeVariant.MATERIAL3
            )
        )
        assertEquals(
            18.dp,
            resolveHomeTopSettingsIconSize(
                uiPreset = UiPreset.MD3,
                androidNativeVariant = AndroidNativeVariant.MIUIX
            )
        )
    }


    @Test
    fun `clicking selected top tab scrolls to top while other tabs select`() {
        assertEquals(
            TopTabClickAction.SCROLL_TO_TOP,
            resolveTopTabClickAction(index = 2, selectedIndex = 2)
        )
        assertEquals(
            TopTabClickAction.SELECT_TAB,
            resolveTopTabClickAction(index = 3, selectedIndex = 2)
        )
    }

    @Test
    fun `ios top tab tuning uses the compact shared top tab footprint`() {
        val tuning = resolveTopTabVisualTuning(AppTopTabPresentation.MOVING_CAPSULE)

        assertEquals(30f, tuning.nonFloatingIndicatorHeightDp, 0.001f)
        assertEquals(9f, tuning.nonFloatingIndicatorCornerDp, 0.001f)
        assertEquals(1.18f, tuning.nonFloatingIndicatorWidthRatio, 0.001f)
        assertEquals(84f, tuning.nonFloatingIndicatorMinWidthDp, 0.001f)
        assertEquals(0f, tuning.nonFloatingIndicatorHorizontalInsetDp, 0.001f)
        assertEquals(30f, tuning.floatingIndicatorHeightDp, 0.001f)
        assertEquals(15f, tuning.tabTextSizeSp, 0.001f)
        assertEquals(20f, tuning.tabTextLineHeightSp, 0.001f)
        assertEquals(30f, tuning.tabContentMinHeightDp, 0.001f)
        assertEquals(18f, tuning.tabIconWithTextSizeDp, 0.001f)
        assertEquals(18f, tuning.tabIconOnlySizeDp, 0.001f)
    }

    @Test
    fun `md3 top tab tuning uses the compact shared top tab shape`() {
        val tuning = resolveTopTabVisualTuning(AppTopTabPresentation.MATERIAL_UNDERLINE)

        assertEquals(30f, tuning.nonFloatingIndicatorHeightDp, 0.001f)
        assertEquals(9f, tuning.nonFloatingIndicatorCornerDp, 0.001f)
        assertEquals(30f, tuning.floatingIndicatorHeightDp, 0.001f)
        assertEquals(15f, tuning.tabTextSizeSp, 0.001f)
    }

    @Test
    fun `ios top tab keeps icon plus text scale stable inside large capsule`() {
        assertEquals(
            1f,
            resolveTopTabContentScale(
                selectionFraction = 1f,
                showIcon = true,
                showText = true,
                presentation = AppTopTabPresentation.MOVING_CAPSULE
            ),
            0.001f
        )
        assertEquals(
            1.03f,
            resolveTopTabContentScale(
                selectionFraction = 1f,
                showIcon = true,
                showText = false,
                presentation = AppTopTabPresentation.MOVING_CAPSULE
            ),
            0.001f
        )
    }

    @Test
    fun `ios lightweight top tab uses bottom bar capsule indicator shape`() {
        val source = sourceText("app/src/main/java/com/android/purebilibili/feature/home/components/TopBar.kt")
        val itemBlock = source
            .substringAfter("private fun LightweightTopTabItem(")
            .substringBefore("Box(")

        assertTrue(itemBlock.contains("presentation == AppTopTabPresentation.MOVING_CAPSULE -> resolveSharedBottomBarCapsuleShape()"))
        assertFalse(itemBlock.contains("presentation == AppTopTabPresentation.MOVING_CAPSULE -> AppShapes.container(ContainerLevel.Pill)"))
    }

    @Test
    fun `top tab chrome centers wrapped dock`() {
        val platform = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/home/components/HomeTopTabChrome.kt"
        )

        assertTrue(platform.contains("val dockAlignment = hingeSlot.alignment"))
        assertTrue(platform.contains(".align(dockAlignment)"))
        assertFalse(platform.contains("val dockAlignment = Alignment.CenterStart"))
    }

    @Test
    fun `liquid top tab glyphs switch below indicator while glass is moving`() {
        val source = sourceText("app/src/main/java/com/android/purebilibili/feature/home/components/TopBar.kt")

        assertTrue(source.contains("val topTabVisibleContentZIndex = if (useTopTabGlassColorPath) 0f else 2f"))
        // 可见内容按 zIndex 值分层：静止态在指示器之上，玻璃移动时降到其下。
        assertTrue(source.contains(".zIndex(topTabVisibleContentZIndex)"))
        assertTrue(source.contains("resolveTopTabVisibleContentAlpha("))
        // 指示器导出层固定 zIndex = 1，位于可见内容与导出内容之间。
        val indicatorZIndex = source.indexOf("Box(Modifier.fillMaxSize().zIndex(1f)")
        assertTrue("Expected the exported indicator layer to sit at zIndex(1f)", indicatorZIndex >= 0)
        assertTrue(
            "Visible tab content must be declared before the indicator export layer",
            source.indexOf(".zIndex(topTabVisibleContentZIndex)") < indicatorZIndex,
        )
    }

    @Test
    fun `liquid top tab visible glyph fades as export coverage increases`() {
        assertEquals(1f, resolveTopTabVisibleContentAlpha(false, 1f), 0.001f)
        assertEquals(1f, resolveTopTabVisibleContentAlpha(true, 0f), 0.001f)
        assertEquals(0.5f, resolveTopTabVisibleContentAlpha(true, 0.5f), 0.001f)
        assertEquals(0f, resolveTopTabVisibleContentAlpha(true, 1f), 0.001f)
    }

    @Test
    fun `capsule top tabs reuse the bottom-bar floating dock shell`() {
        assertTrue(
            shouldHomeTopTabUseFloatingBottomBarDock(
                skinPlainStyle = false,
                hasSkinStickerIcons = false,
                presentation = AppTopTabPresentation.MOVING_CAPSULE,
                liquidGlassEnabled = true,
                selectionIndicatorStyle = HomeSelectionIndicatorStyle.CAPSULE,
            )
        )
        assertFalse(
            shouldHomeTopTabUseFloatingBottomBarDock(
                skinPlainStyle = false,
                hasSkinStickerIcons = false,
                presentation = AppTopTabPresentation.MATERIAL_UNDERLINE,
                liquidGlassEnabled = false,
                selectionIndicatorStyle = HomeSelectionIndicatorStyle.MD3_UNDERLINE,
            )
        )
        assertFalse(
            shouldHomeTopTabUseFloatingBottomBarDock(
                skinPlainStyle = false,
                hasSkinStickerIcons = false,
                presentation = AppTopTabPresentation.MOVING_CAPSULE,
                liquidGlassEnabled = false,
                selectionIndicatorStyle = HomeSelectionIndicatorStyle.CAPSULE,
            )
        )
        assertFalse(
            shouldHomeTopTabUseFloatingBottomBarDock(
                skinPlainStyle = true,
                hasSkinStickerIcons = false,
                presentation = AppTopTabPresentation.MOVING_CAPSULE,
                liquidGlassEnabled = true,
                selectionIndicatorStyle = HomeSelectionIndicatorStyle.CAPSULE,
            )
        )
        assertFalse(
            shouldHomeTopTabChromeDrawOuterShell(
                drawOuterChrome = true,
                innerOwnsFloatingDock = true,
            )
        )
        assertEquals(56.dp, FloatingBottomBarDefaultShellHeight)
        // 静止指示器与壳同高（56dp），顶部 dock 壳高由 resolveHomeTopDockShellHeight 单独收缩。
        assertEquals(FloatingBottomBarDefaultShellHeight, FloatingBottomBarIndicatorHeight)
        assertEquals(
            resolveBiliPaiFloatingBottomBarWidth(
                containerWidth = 360.dp,
                itemCount = 4,
                minEdgePadding = 20.dp,
                labelMode = 0,
                cornerRadius = resolveHomeTopDockShellHeight(isFloatingStyle = true) / 2,
            ),
            resolveHomeTopTabFloatingDockWidth(
                containerWidth = 360.dp,
                itemCount = 4,
                labelMode = 0,
            ),
        )
        val topBar = sourceText("app/src/main/java/com/android/purebilibili/feature/home/components/TopBar.kt")
        val chrome = sourceText(
            "app/src/main/java/com/android/purebilibili/feature/home/components/HomeTopTabChrome.kt"
        )
        val dock = sourceText(
            "app/src/main/java/com/android/purebilibili/feature/home/components/BottomBarFloatingSegmentedControl.kt"
        )
        assertTrue(topBar.contains("HomeTopTabFloatingDock("))
        assertTrue(topBar.contains("resolveHomeTopTabFloatingDockWidth("))
        // 内容放得下时为 null（等分），溢出滚动时固定槽宽。
        assertTrue(topBar.contains("itemWidth = scrollingSlotWidth.takeIf { needsDockScroll }"))
        assertTrue(topBar.contains("scrollState = dockScrollState.takeIf { needsDockScroll }"))
        assertTrue(topBar.contains("resolveFloatingDockLabelFontSize("))
        assertTrue(topBar.contains("showIcon = showIcon"))
        assertTrue(topBar.contains("showText = showText"))
        assertTrue(chrome.contains("resolveHomeTopTabFloatingDockWidth("))
        assertTrue(dock.contains("itemIndex = index"))
        val header = sourceText(
            "app/src/main/java/com/android/purebilibili/feature/home/components/HomeHeader.kt"
        )
        // 默认把分类栏计入顶栏模糊高度；内层独占 dock 壳时取消外层垂直留白。
        assertTrue(header.contains("includeTabInBlur: Boolean = true"))
        assertTrue(
            header.contains(
                "tabVerticalPadding = if (embedTopTabsInUnifiedPanel || topTabInnerOwnsFloatingDockShell)"
            )
        )
    }

    @Test
    fun `liquid top tab keeps selected icon and text on the export layer even at rest`() {
        assertTrue(resolveTopTabUsesGlassExportForSelectedGlyphs(liquidGlassEnabled = true))
        assertFalse(resolveTopTabUsesGlassExportForSelectedGlyphs(liquidGlassEnabled = false))
        val source = sourceText("app/src/main/java/com/android/purebilibili/feature/home/components/TopBar.kt")
        assertTrue(source.contains("resolveTopTabUsesGlassExportForSelectedGlyphs("))
        assertFalse(
            source.contains(
                "resolveSharedLiquidIndicatorUseGlassColorPath(\n            liquidGlassEnabled = shouldUseLiquidGlassIndicator,"
            )
        )
    }

    @Test
    fun `ios lightweight top tab capsule uses gray white while content keeps theme primary`() {
        val colorScheme = lightColorScheme(primary = Color(0xFF2D6A4F))
        val capsuleColor = resolveIosTopTabCapsuleContainerColor(
            isDarkTheme = false,
            selectionFraction = 1f
        )
        val bottomIndicatorColor = resolveBottomBarMovingIndicatorSurfaceColor(isDarkTheme = false)

        assertEquals(bottomIndicatorColor.red, capsuleColor.red, 0.001f)
        assertEquals(bottomIndicatorColor.green, capsuleColor.green, 0.001f)
        assertEquals(bottomIndicatorColor.blue, capsuleColor.blue, 0.001f)
        assertEquals(0.28f, capsuleColor.alpha, 0.002f)
        assertEquals(
            colorScheme.primary,
            resolveIosTopTabSelectedContentColor(colorScheme)
        )
        assertFalse(capsuleColor == colorScheme.primary.copy(alpha = 0.10f))
    }

    @Test
    fun `ios top tab icon modes use readable glyph sizes`() {
        assertEquals(18f, resolveTopTabIconSizeDp(labelMode = 0), 0.001f)
        assertEquals(18f, resolveTopTabIconSizeDp(labelMode = 1), 0.001f)
        assertEquals(24f, resolveHomeTopDockIconSizeDp(labelMode = 1, liquidGlassEnabled = false), 0.001f)
        assertEquals(18f, resolveHomeTopDockIconSizeDp(labelMode = 1, liquidGlassEnabled = true), 0.001f)
        assertEquals(18f, resolveHomeTopDockIconSizeDp(labelMode = 0, liquidGlassEnabled = false), 0.001f)
        assertEquals(6f, resolveTopTabIconTextSpacingDp(labelMode = 0), 0.001f)
        // Must match compact chrome track (HomeTopPresetStyle 32/36) or labels clip to "...".
        assertEquals(32.dp, resolveIosTopTabRowHeight(isFloatingStyle = false))
        assertEquals(36.dp, resolveIosTopTabRowHeight(isFloatingStyle = true))
        // 侧钮缩小一档，给五个标签与扁圆指示器让出宽度。
        assertEquals(32.dp, resolveIosTopTabActionButtonSize(isFloatingStyle = false))
        assertEquals(20.dp, resolveIosTopTabActionIconSize(isFloatingStyle = false))
        assertEquals(36.dp, resolveIosTopTabActionButtonSize(isFloatingStyle = true))
        assertEquals(20.dp, resolveIosTopTabActionIconSize(isFloatingStyle = true))
    }

    @Test
    fun `all three top tab presentations use the shrunken top dock shell`() {
        listOf(
            topStyle(UiPreset.IOS, AndroidNativeVariant.MATERIAL3),
            topStyle(UiPreset.MD3, AndroidNativeVariant.MATERIAL3),
            topStyle(UiPreset.MD3, AndroidNativeVariant.MIUIX)
        ).forEach { style ->
            assertEquals(48.dp, style.tabRowHeightDocked)
            assertEquals(52.dp, style.tabRowHeightFloating)
        }

        assertEquals(32.dp, resolveIosTopTabRowHeight(isFloatingStyle = false))
        assertEquals(36.dp, resolveIosTopTabRowHeight(isFloatingStyle = true))
        assertEquals(
            32.dp,
            resolveMd3TopTabVisualSpec(
                isFloatingStyle = false,
                presentation = AppTopTabPresentation.MATERIAL_UNDERLINE
            ).rowHeight
        )
        assertEquals(
            36.dp,
            resolveMd3TopTabVisualSpec(
                isFloatingStyle = true,
                presentation = AppTopTabPresentation.MATERIAL_UNDERLINE
            ).rowHeight
        )
        assertEquals(
            32.dp,
            resolveMd3TopTabVisualSpec(
                isFloatingStyle = false,
                presentation = AppTopTabPresentation.TONAL_CAPSULE
            ).rowHeight
        )
    }

    @Test
    fun `md3 top tabs keep material typography spacing`() {
        val textSize = resolveTopTabLabelTextSizeSp(labelMode = 0)
        val lineHeight = resolveTopTabLabelLineHeightSp(labelMode = 0)

        assertEquals(15f, textSize, 0.001f)
        assertEquals(20f, lineHeight, 0.001f)
        assertTrue(lineHeight >= textSize)
    }

    @Test
    fun `md3 top tabs use compact rounded rectangle sizing`() {
        val spec = resolveMd3TopTabVisualSpec(isFloatingStyle = false)

        assertEquals(32.dp, spec.rowHeight)
        assertEquals(30.dp, spec.selectedCapsuleHeight)
        assertEquals(9.dp, spec.selectedCapsuleCornerRadius)
        assertEquals(18.dp, spec.iconSize)
        assertEquals(15.sp, spec.labelTextSize)
        assertEquals(20.sp, spec.labelLineHeight)
        assertEquals(0.dp, spec.iconLabelSpacing)
        assertEquals(10.dp, spec.itemHorizontalPadding)
        assertEquals(0.dp, spec.selectedCapsuleShadowElevation)
        assertEquals(0.dp, spec.selectedCapsuleTonalElevation)
    }

    @Test
    fun `md3 icon plus text top tabs reserve enough height`() {
        val spec = resolveMd3TopTabVisualSpec(
            isFloatingStyle = false,
            labelMode = 0
        )

        assertEquals(48.dp, spec.rowHeight)
        assertEquals(10.dp, spec.itemHorizontalPadding)
        assertEquals(6.dp, spec.iconLabelSpacing)
        assertEquals(18.dp, spec.iconSize)
        assertEquals(15.sp, spec.labelTextSize)
        assertTrue(spec.labelLineHeight >= spec.labelTextSize)
    }

    @Test
    fun `android native miuix top tabs should promote capsule selection styling`() {
        val spec = resolveMd3TopTabVisualSpec(
            isFloatingStyle = false,
            presentation = AppTopTabPresentation.TONAL_CAPSULE
        )

        assertEquals(32.dp, spec.rowHeight)
        assertEquals(30.dp, spec.selectedCapsuleHeight)
        assertEquals(9.dp, spec.selectedCapsuleCornerRadius)
        assertEquals(10.dp, spec.itemHorizontalPadding)
        assertEquals(0.dp, spec.iconLabelSpacing)
        assertEquals(15.sp, spec.labelTextSize)
    }


    @Test
    fun `top tabs only draw outer dock for liquid glass`() {
        assertTrue(
            shouldDrawHomeTopTabOuterChromeSurface(
                presentation = AppTopTabPresentation.TONAL_CAPSULE,
                materialMode = TopTabMaterialMode.LIQUID_GLASS
            )
        )
        assertFalse(
            shouldDrawHomeTopTabOuterChromeSurface(
                presentation = AppTopTabPresentation.TONAL_CAPSULE,
                materialMode = TopTabMaterialMode.BLUR
            )
        )
        assertFalse(
            shouldDrawHomeTopTabOuterChromeSurface(
                presentation = AppTopTabPresentation.TONAL_CAPSULE,
                materialMode = TopTabMaterialMode.PLAIN
            )
        )
        assertTrue(
            shouldDrawHomeTopTabOuterChromeSurface(
                presentation = AppTopTabPresentation.MATERIAL_UNDERLINE,
                materialMode = TopTabMaterialMode.LIQUID_GLASS
            )
        )
        assertFalse(
            shouldDrawHomeTopTabOuterChromeSurface(
                presentation = AppTopTabPresentation.MATERIAL_UNDERLINE,
                materialMode = TopTabMaterialMode.PLAIN
            )
        )
        assertFalse(
            shouldDrawHomeTopTabOuterChromeSurface(
                presentation = AppTopTabPresentation.MATERIAL_UNDERLINE,
                materialMode = TopTabMaterialMode.BLUR
            )
        )
        assertTrue(
            shouldDrawHomeTopTabOuterChromeSurface(
                presentation = AppTopTabPresentation.MOVING_CAPSULE,
                materialMode = TopTabMaterialMode.LIQUID_GLASS
            )
        )
    }

    @Test
    fun `md3 selected top tab should reuse material primary emphasis`() {
        val colorScheme = lightColorScheme(
            surface = Color.White,
            primary = Color(0xFF2D6A4F),
            secondaryContainer = Color(0xFFDCEFD8),
            onSecondaryContainer = Color(0xFF1A1C18),
            onSurface = Color(0xFF1B1C1F),
            onSurfaceVariant = Color(0xFF6A5E61)
        )

        assertEquals(colorScheme.primary, resolveMd3TopTabSelectedContainerColor(colorScheme))
        assertEquals(colorScheme.primary, resolveMd3TopTabSelectedIconColor(colorScheme))
        assertEquals(colorScheme.primary, resolveMd3TopTabSelectedLabelColor(colorScheme))
        assertEquals(colorScheme.onSurfaceVariant, resolveMd3TopTabUnselectedIconColor(colorScheme))
        assertEquals(colorScheme.onSurfaceVariant, resolveMd3TopTabUnselectedLabelColor(colorScheme))
    }

    @Test
    fun `android native miuix top tabs should use theme accent content color`() {
        val colorScheme = lightColorScheme(
            primary = Color(0xFF2D6A4F),
            surfaceContainerHigh = Color(0xFFF4ECE1),
            secondaryContainer = Color(0xFFDCEFD8),
            onSecondaryContainer = Color(0xFF1A1C18),
            onSurface = Color(0xFF1E1B16),
            onSurfaceVariant = Color(0xFF6A5E61)
        )

        assertEquals(
            colorScheme.primary,
            resolveMd3TopTabSelectedContainerColor(
                colorScheme = colorScheme,
                presentation = AppTopTabPresentation.MATERIAL_UNDERLINE,
                uiStyle = AppUiStyle.MIUIX
            )
        )
        assertEquals(
            colorScheme.primary,
            resolveMd3TopTabSelectedIconColor(
                colorScheme = colorScheme,
                presentation = AppTopTabPresentation.MATERIAL_UNDERLINE,
                uiStyle = AppUiStyle.MIUIX
            )
        )
        assertEquals(
            colorScheme.primary,
            resolveMd3TopTabSelectedLabelColor(
                colorScheme = colorScheme,
                presentation = AppTopTabPresentation.MATERIAL_UNDERLINE,
                uiStyle = AppUiStyle.MIUIX
            )
        )
        assertEquals(
            colorScheme.primary,
            resolveIosTopTabSelectedContentColor(
                colorScheme = colorScheme,
                uiStyle = AppUiStyle.MIUIX
            )
        )
    }


    @Test
    fun `md3 preset uses material tab indicator style`() {
        assertEquals(
            TopTabIndicatorStyle.MATERIAL,
            resolveTopTabIndicatorStyle(AppTopTabPresentation.MATERIAL_UNDERLINE)
        )
        assertEquals(
            TopTabIndicatorStyle.CAPSULE,
            resolveTopTabIndicatorStyle(AppTopTabPresentation.MOVING_CAPSULE)
        )
    }

    @Test
    fun `md3 top tabs always use material indicator after removing top liquid glass`() {
        assertTrue(
            shouldUseMd3TopTabMaterialIndicator(
                presentation = AppTopTabPresentation.MATERIAL_UNDERLINE,
                liquidGlassEnabled = true
            )
        )
        assertTrue(
            shouldUseMd3TopTabMaterialIndicator(
                presentation = AppTopTabPresentation.MATERIAL_UNDERLINE,
                liquidGlassEnabled = false
            )
        )
    }

    @Test
    fun `md3 top tabs only keep outer dock in liquid glass mode`() {
        assertFalse(
            shouldDrawHomeTopTabOuterChromeSurface(
                presentation = AppTopTabPresentation.MATERIAL_UNDERLINE,
                materialMode = TopTabMaterialMode.BLUR
            )
        )
        assertFalse(
            shouldDrawHomeTopTabOuterChromeSurface(
                presentation = AppTopTabPresentation.MATERIAL_UNDERLINE,
                materialMode = TopTabMaterialMode.PLAIN
            )
        )
        assertTrue(
            shouldDrawHomeTopTabOuterChromeSurface(
                presentation = AppTopTabPresentation.MATERIAL_UNDERLINE,
                materialMode = TopTabMaterialMode.LIQUID_GLASS
            )
        )
    }

    @Test
    fun `md3 top tabs use underline row semantics and tighter action shape`() {
        assertEquals(
            "UNDERLINE_FIXED",
            resolveMd3TopTabRowVariant().name
        )
        assertEquals(16.dp, resolveMd3TopTabActionButtonCorner(isFloatingStyle = true))
        assertEquals(12.dp, resolveMd3TopTabActionButtonCorner(isFloatingStyle = false))
        assertEquals(48.dp, resolveMd3TopTabActionButtonSize(isFloatingStyle = true))
        assertEquals(42.dp, resolveMd3TopTabActionButtonSize(isFloatingStyle = false))
        assertEquals(24.dp, resolveMd3TopTabActionIconSize(isFloatingStyle = true))
        assertEquals(22.dp, resolveMd3TopTabActionIconSize(isFloatingStyle = false))
        assertEquals(4.dp, resolveMd3TopTabActionContentBottomPadding())
        assertEquals(4f, resolveMd3TopTabVerticalLiftDp(), 0.001f)
        assertEquals(8.dp, resolveMd3TopTabIndicatorBottomPadding())
    }

    @Test
    fun `skin top tabs use compact readable underline layout`() {
        assertEquals(46.dp, resolveHomeSkinTopTabRowHeight())
        assertTrue(resolveHomeSkinTopTabRowHeight() >= 44.dp)
        assertTrue(resolveHomeSkinTopTabRowHeight() <= 48.dp)
        assertEquals(44.dp, resolveHomeSkinTopTabActionButtonSize())
        assertEquals(24.dp, resolveHomeSkinTopTabActionIconSize())
        assertEquals(4.dp, resolveHomeSkinTopTabIndicatorBottomPadding())
        assertEquals(32.dp, resolveTopTabSkinStickerIconSize(showText = true))
        assertEquals(36.dp, resolveTopTabSkinStickerIconSize(showText = false))
        assertEquals(32.dp, resolveTopTabSkinPartitionIconSize())
        assertEquals(28.dp, resolveTopTabSkinStickerIndicatorWidth())
        assertEquals(
            64.dp,
            resolveTopTabSkinStickerRowHeight(
                baseRowHeight = 56.dp,
                hasSkinStickerIcons = true,
                showIcon = true,
                showText = true
            )
        )
        assertEquals(
            52.dp,
            resolveTopTabSkinStickerRowHeight(
                baseRowHeight = 52.dp,
                hasSkinStickerIcons = false,
                showIcon = true,
                showText = true
            )
        )
        assertEquals(2.dp, resolveTopTabSkinStickerItemVerticalPadding(showText = true))
    }

    @Test
    fun `skin top tab colors stay readable on light and dark skin backgrounds`() {
        val darkBackgroundContent = resolveHomeSkinTopTabContentColor(Color(0xFF2E2A1E))
        val midDarkBackgroundContent = resolveHomeSkinTopTabContentColor(Color(0xFF778675))
        val lightBackgroundContent = resolveHomeSkinTopTabContentColor(Color(0xFFE4F6FF))

        assertEquals(Color.White.copy(alpha = 0.98f), darkBackgroundContent)
        assertEquals(Color.White.copy(alpha = 0.98f), midDarkBackgroundContent)
        assertEquals(Color(0xFF111820).copy(alpha = 0.96f), lightBackgroundContent)
        assertEquals(
            Color.White.copy(alpha = 0.84f),
            resolveHomeSkinTopTabUnselectedContentColor(darkBackgroundContent)
        )
        assertEquals(
            Color(0xFF111820).copy(alpha = 0.78f),
            resolveHomeSkinTopTabUnselectedContentColor(lightBackgroundContent)
        )
        assertEquals(darkBackgroundContent, resolveHomeSkinTopTabIndicatorColor(darkBackgroundContent))
        assertEquals(lightBackgroundContent, resolveHomeSkinTopTabIndicatorColor(lightBackgroundContent))
    }

    @Test
    fun `skin top tab image backed dark mode uses light content for all presets`() {
        // 图片自身偏暗（luminance < 0.55）时，暗色主题下所有预设都用亮色前景。
        val darkImageTint = Color(0xFF1E2A38)
        val presets = listOf(
            UiPreset.IOS to AndroidNativeVariant.MATERIAL3,
            UiPreset.MD3 to AndroidNativeVariant.MATERIAL3,
            UiPreset.MD3 to AndroidNativeVariant.MIUIX
        )

        presets.forEach { (uiPreset, androidNativeVariant) ->
            topStyle(uiPreset, androidNativeVariant, labelMode = 0)
            val contentColor = resolveHomeSkinTopTabContentColor(
                topAtmosphereTint = darkImageTint,
                hasTopAtmosphereImage = true,
                darkTheme = true
            )

            assertEquals(
                "$uiPreset/$androidNativeVariant should stay readable over dark image-backed skin",
                Color.White.copy(alpha = 0.98f),
                contentColor
            )
        }
    }

    @Test
    fun `skin top tabs render sticker image before host vector icon fallback`() {
        val source = sourceText("src/main/java/com/android/purebilibili/feature/home/components/TopBar.kt")
        val rowCallSource = source
            .substringAfter("LightweightHomeTopTabs(")
            .substringBefore("private fun rememberTopTabPagerDragHeld(")
        val itemSource = source
            .substringAfter("private fun LightweightTopTabItem(")
            .substringBefore("@OptIn(ExperimentalMaterial3Api::class)")

        assertTrue(rowCallSource.contains("topTabSkinIconPaths = topTabSkinIconPaths"))
        assertTrue(rowCallSource.contains("partitionSkinIconPath = partitionSkinIconPath"))
        assertTrue(itemSource.contains("skinIconPath"))
        assertTrue(itemSource.contains("AsyncImage("))
        assertTrue(itemSource.contains("model = File(skinIconPath)"))
        assertTrue(itemSource.contains("resolveTopTabSkinStickerIconSize(showText = showText)"))
        assertTrue(rowCallSource.contains("resolveTopTabSkinPartitionIconSize()"))
        assertTrue(rowCallSource.contains("resolveTopTabSkinStickerRowHeight("))
        // 纯色 wash 胶囊仅限非 skin 主题的 MD3 下划线路径；skin 普通样式与贴纸图标走原生下划线。
        assertTrue(rowCallSource.contains("effectivePresentation == AppTopTabPresentation.MATERIAL_UNDERLINE &&"))
        assertTrue(rowCallSource.contains("!skinPlainStyle &&"))
        assertTrue(rowCallSource.contains("!hasSkinStickerIcons &&"))
        assertTrue(rowCallSource.contains("shouldUseHomeCapsule"))
        assertTrue(itemSource.contains("resolveTopTabSkinStickerItemVerticalPadding(showText = showText)"))
        assertTrue(itemSource.contains("resolveTopTabSkinStickerIndicatorWidth()"))
        assertTrue(itemSource.contains("alpha(selectionFraction)"))
        assertTrue(itemSource.indexOf("AsyncImage(") < itemSource.indexOf("TopTabBlendedIcon("))
        assertTrue(itemSource.contains("else {"))
        assertTrue(itemSource.contains("resolveTopTabCategoryIcon("))
        assertFalse(itemSource.contains("resolveMiuixPreferredTopTabCategoryIcon("))
        // Host still passes the shared icon family into LightweightHomeTopTabs.
        assertTrue(rowCallSource.contains("iconFamily = topTabIconFamily") || source.contains("iconFamily = topTabIconFamily"))
    }

    @Test
    fun `skin top tab stickers keep ios md3 and miuix on shared item indicator path`() {
        val source = sourceText("src/main/java/com/android/purebilibili/feature/home/components/TopBar.kt")
        val categoryTabRowSource = source
            .substringAfter("fun CategoryTabRow(")
            .substringBefore("@Composable\nprivate fun rememberTopTabPagerDragHeld(")

        assertTrue(categoryTabRowSource.contains("val hasSkinStickerIcons = topTabSkinIconPaths.isNotEmpty() || !partitionSkinIconPath.isNullOrBlank()"))
        assertTrue(categoryTabRowSource.contains("topTabSkinIconPaths = topTabSkinIconPaths"))
        assertTrue(categoryTabRowSource.contains("partitionSkinIconPath = partitionSkinIconPath"))
    }

    @Test
    fun `android native miuix top tabs should slightly enlarge action button chrome`() {
        assertEquals(
            18.dp,
            resolveMd3TopTabActionButtonCorner(
                isFloatingStyle = true,
                presentation = AppTopTabPresentation.TONAL_CAPSULE
            )
        )
        assertEquals(
            14.dp,
            resolveMd3TopTabActionButtonCorner(
                isFloatingStyle = false,
                presentation = AppTopTabPresentation.TONAL_CAPSULE
            )
        )
        assertEquals(
            50.dp,
            resolveMd3TopTabActionButtonSize(
                isFloatingStyle = true,
                presentation = AppTopTabPresentation.TONAL_CAPSULE
            )
        )
        assertEquals(
            44.dp,
            resolveMd3TopTabActionButtonSize(
                isFloatingStyle = false,
                presentation = AppTopTabPresentation.TONAL_CAPSULE
            )
        )
    }

    private fun topStyle(
        uiPreset: UiPreset,
        androidNativeVariant: AndroidNativeVariant,
        labelMode: Int = 2,
    ): HomeTopPresetStyle = resolveHomeTopPresetStyle(
        // 兼容桥接：旧 pair 输入经迁移表落到两值风格。
        chromePolicy = resolveAppTopChromePolicy(resolveUiStyle(uiPreset, androidNativeVariant)),
        labelMode = labelMode,
    )

    private fun sourceText(path: String): String {
        val normalizedPath = path.removePrefix("app/")
        val sourceFile = listOf(
            File(path),
            File(normalizedPath)
        ).firstOrNull { it.exists() }
        require(sourceFile != null) { "Cannot locate $path from ${File(".").absolutePath}" }
        return sourceFile.readText().replace("\r\n", "\n")
    }
}
