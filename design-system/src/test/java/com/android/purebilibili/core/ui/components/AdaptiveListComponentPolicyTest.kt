package com.android.purebilibili.core.ui.components

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.iOSBlue
import com.android.purebilibili.core.theme.iOSGreen
import com.android.purebilibili.core.theme.iOSPurple
import com.android.purebilibili.core.theme.iOSRed
import com.android.purebilibili.core.theme.iOSSystemGray
import com.android.purebilibili.core.ui.AppIconStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdaptiveListComponentPolicyTest {

    @Test
    fun `material3 style should use more native material search and group geometry`() {
        val spec = resolveAdaptiveListComponentVisualSpec(AppUiStyle.MATERIAL3)

        assertEquals(48, spec.searchBarHeightDp)
        assertEquals(14, spec.searchBarCornerRadiusDp)
        assertEquals(40, spec.iconContainerSizeDp)
        assertEquals(22, spec.iconGlyphSizeDp)
        assertEquals(24, spec.groupCornerRadiusDp)
        assertEquals(0.14f, spec.iconBackgroundAlpha, 0.0001f)
        assertEquals(0f, spec.dividerThicknessDp, 0.0001f)
        assertEquals(18, spec.dividerStartIndentDp)
        assertEquals(3, spec.groupTonalElevationDp)
    }


    @Test
    fun `material3 style should use compact app authored list row spacing`() {
        val spec = resolveAdaptiveListRowVisualSpec(AppUiStyle.MATERIAL3)

        assertEquals(16, spec.insideHorizontalPaddingDp)
        assertEquals(12, spec.insideVerticalPaddingDp)
        assertEquals(16, spec.trailingIconSizeDp)
        assertEquals(8, spec.trailingSpacingDp)
        assertEquals(44, spec.minTouchTargetHeightDp)
    }


    @Test
    fun `material3 style should map all settings icon tints to neutral content`() {
        val colorScheme = darkColorScheme()

        assertEquals(
            colorScheme.onSurfaceVariant,
            resolveAdaptiveSemanticIconTint(iOSBlue, AppUiStyle.MATERIAL3, colorScheme)
        )
        assertEquals(
            colorScheme.onSurfaceVariant,
            resolveAdaptiveSemanticIconTint(iOSGreen, AppUiStyle.MATERIAL3, colorScheme)
        )
        assertEquals(
            colorScheme.onSurfaceVariant,
            resolveAdaptiveSemanticIconTint(iOSPurple, AppUiStyle.MATERIAL3, colorScheme)
        )
        assertEquals(
            colorScheme.onSurfaceVariant,
            resolveAdaptiveSemanticIconTint(iOSRed, AppUiStyle.MATERIAL3, colorScheme)
        )
        assertEquals(
            colorScheme.onSurfaceVariant,
            resolveAdaptiveSemanticIconTint(iOSSystemGray, AppUiStyle.MATERIAL3, colorScheme)
        )
    }

    @Test
    fun `filled settings icons should use opaque containers and contrasting glyphs`() {
        val colorScheme = lightColorScheme(primary = Color(0xFF3366CC))

        assertEquals(
            1f,
            resolveAdaptivePreferenceIconBackgroundAlpha(
                treatment = AppPreferenceIconTreatment.FILLED,
                tonalAlpha = 0.14f,
            ),
        )
        assertEquals(
            colorScheme.onPrimary,
            resolveAdaptivePreferenceIconContentColor(colorScheme.primary, colorScheme),
        )
        assertEquals(
            Color.White,
            resolveAdaptivePreferenceIconContentColor(iOSBlue, colorScheme),
        )
        // AUTO 沿用调用方传入的语义入口色作为不透明容器底，不再回落到通用灰面。
        assertEquals(
            colorScheme.secondary,
            resolveAdaptivePreferenceIconContainerColor(
                iconTint = iOSBlue,
                semanticTint = colorScheme.secondary,
                treatment = AppPreferenceIconTreatment.FILLED,
                iconStyle = AppIconStyle.AUTO,
                colorScheme = colorScheme,
            ),
        )
        // 三种图标样式在容器来源上互不相同：入口色 / 主容器 / 透明。
        assertEquals(
            colorScheme.primaryContainer,
            resolveAdaptivePreferenceIconContainerColor(
                iconTint = iOSBlue,
                semanticTint = colorScheme.secondary,
                treatment = AppPreferenceIconTreatment.FILLED,
                iconStyle = AppIconStyle.THEME_CONTAINER,
                colorScheme = colorScheme,
            ),
        )
        assertEquals(
            Color.Transparent,
            resolveAdaptivePreferenceIconContainerColor(
                iconTint = iOSBlue,
                semanticTint = colorScheme.secondary,
                treatment = AppPreferenceIconTreatment.FILLED,
                iconStyle = AppIconStyle.MD3_STANDARD,
                colorScheme = colorScheme,
            ),
        )
        // 透明容器下字形仍取可读的中性角色，不会变成透明字。
        assertEquals(
            colorScheme.onSurfaceVariant,
            resolveAdaptivePreferenceIconContentColor(Color.Transparent, colorScheme),
        )
    }

    @Test
    fun `theme container icon style uses opaque primary container with on color glyphs`() {
        val colorScheme = lightColorScheme()

        assertEquals(
            colorScheme.primaryContainer,
            resolveAdaptivePreferenceIconContainerColor(
                iconTint = iOSBlue,
                semanticTint = colorScheme.primary,
                treatment = AppPreferenceIconTreatment.FILLED,
                iconStyle = AppIconStyle.THEME_CONTAINER,
                colorScheme = colorScheme,
            ),
        )
        assertEquals(
            1f,
            resolveAdaptivePreferenceIconBackgroundAlpha(
                treatment = AppPreferenceIconTreatment.FILLED,
                tonalAlpha = 0.14f,
                iconStyle = AppIconStyle.THEME_CONTAINER,
            ),
        )
        assertEquals(
            colorScheme.onPrimaryContainer,
            resolveAdaptivePreferenceIconContentColor(
                containerColor = colorScheme.primaryContainer,
                colorScheme = colorScheme,
                iconStyle = AppIconStyle.THEME_CONTAINER,
            ),
        )
        assertEquals(
            colorScheme.onPrimaryContainer,
            resolveAdaptivePreferenceIconGlyphColor(
                treatment = AppPreferenceIconTreatment.TONAL,
                iconStyle = AppIconStyle.THEME_CONTAINER,
                containerContentColor = colorScheme.onPrimaryContainer,
                semanticIconColor = colorScheme.primaryContainer,
            ),
        )
    }

    @Test
    fun `md3 standard icon style is monochrome without container`() {
        val colorScheme = lightColorScheme()

        assertEquals(
            Color.Transparent,
            resolveAdaptivePreferenceIconContainerColor(
                iconTint = iOSBlue,
                semanticTint = colorScheme.primary,
                treatment = AppPreferenceIconTreatment.FILLED,
                iconStyle = AppIconStyle.MD3_STANDARD,
                colorScheme = colorScheme,
            ),
        )
        assertEquals(
            0f,
            resolveAdaptivePreferenceIconBackgroundAlpha(
                treatment = AppPreferenceIconTreatment.FILLED,
                tonalAlpha = 0.14f,
                iconStyle = AppIconStyle.MD3_STANDARD,
            ),
        )
        assertEquals(
            colorScheme.onSurfaceVariant,
            resolveAdaptivePreferenceIconContentColor(
                containerColor = Color.Transparent,
                colorScheme = colorScheme,
                iconStyle = AppIconStyle.MD3_STANDARD,
            ),
        )
        // 回归：MD3_STANDARD 容器色为 Transparent，glyph 必须落到
        // containerContentColor（onSurfaceVariant 单色），否则图标透明消失只剩文字。
        assertEquals(
            colorScheme.onSurfaceVariant,
            resolveAdaptivePreferenceIconGlyphColor(
                treatment = AppPreferenceIconTreatment.TONAL,
                iconStyle = AppIconStyle.MD3_STANDARD,
                containerContentColor = colorScheme.onSurfaceVariant,
                semanticIconColor = Color.Transparent,
            ),
        )
    }

    @Test
    fun `md3 native preference rows keep the selected global icon treatment`() {
        val source = listOf(
            java.io.File("design-system/src/main/java/com/android/purebilibili/core/ui/components/AdaptivePreferenceComponents.kt"),
            java.io.File("src/main/java/com/android/purebilibili/core/ui/components/AdaptivePreferenceComponents.kt"),
        ).first { it.exists() }.readText()
        val nativeItemBlock = source
            .substringAfter("private fun Md3NativeListItemContent(")
            .substringBefore("internal fun AdaptivePreferenceContent(")
        val nativeSwitchBlock = source
            .substringAfter("internal fun AdaptiveSwitchPreferenceContent(")
            .substringBefore("fun AdaptivePreferenceSearchBarRenderer(")

        assertTrue(nativeItemBlock.contains("iconContainerColor.copy(alpha = iconBackgroundAlpha)"))
        assertTrue(nativeItemBlock.contains("tint = iconContentColor"))
        assertTrue(nativeSwitchBlock.contains("effectiveIconTint.copy(alpha = iconBackgroundAlpha)"))
        assertTrue(nativeSwitchBlock.contains("tint = iconContentColor"))
        assertFalse(nativeSwitchBlock.contains("tint = MaterialTheme.colorScheme.onSurfaceVariant"))
    }

    @Test
    fun `material3 style without dynamic color should collapse legacy accent tints to neutral content`() {
        val colorScheme = darkColorScheme()

        assertEquals(
            colorScheme.onSurfaceVariant,
            resolveAdaptiveSemanticIconTint(iOSBlue, AppUiStyle.MATERIAL3, colorScheme, useSemanticAccentRoles = false)
        )
        assertEquals(
            colorScheme.onSurfaceVariant,
            resolveAdaptiveSemanticIconTint(iOSPurple, AppUiStyle.MATERIAL3, colorScheme, useSemanticAccentRoles = false)
        )
        assertEquals(
            colorScheme.onSurfaceVariant,
            resolveAdaptiveSemanticIconTint(iOSGreen, AppUiStyle.MATERIAL3, colorScheme, useSemanticAccentRoles = false)
        )
        assertEquals(
            colorScheme.onSurfaceVariant,
            resolveAdaptiveSemanticIconTint(iOSRed, AppUiStyle.MATERIAL3, colorScheme, useSemanticAccentRoles = false)
        )
        assertEquals(
            colorScheme.onSurfaceVariant,
            resolveAdaptiveSemanticIconTint(iOSSystemGray, AppUiStyle.MATERIAL3, colorScheme, useSemanticAccentRoles = false)
        )
    }

    @Test
    fun `miuix style keeps each entry icon color while material3 uses the neutral role`() {
        val colorScheme = darkColorScheme()

        // Miuix 保留入口自带的多色图标，不因为换成中性设置排版而丢色。
        assertEquals(
            iOSPurple,
            resolveAdaptiveSemanticIconTint(
                iconTint = iOSPurple,
                uiStyle = AppUiStyle.MIUIX,
                colorScheme = colorScheme,
            ),
        )
        assertEquals(
            iOSRed,
            resolveAdaptiveSemanticIconTint(
                iconTint = iOSRed,
                uiStyle = AppUiStyle.MIUIX,
                colorScheme = colorScheme,
            ),
        )
        // 同一入口在 Material 3 下走中性内容色。
        assertEquals(
            colorScheme.onSurfaceVariant,
            resolveAdaptiveSemanticIconTint(
                iconTint = iOSPurple,
                uiStyle = AppUiStyle.MATERIAL3,
                colorScheme = colorScheme,
            ),
        )
    }

    @Test
    fun `material3 style should use material container colors for grouped settings and search`() {
        val colorScheme = lightColorScheme(
            surfaceContainer = Color(0xFFF0EBF4),
            surfaceContainerLow = Color(0xFFF4F0F8),
            surfaceContainerHigh = Color(0xFFECE6F0)
        )

        assertEquals(
            colorScheme.surfaceContainerLow,
            resolveAdaptiveGroupContainerColor(
                uiStyle = AppUiStyle.MATERIAL3,
                colorScheme = colorScheme,
            )
        )
        assertEquals(
            colorScheme.surfaceContainerHigh,
            resolveAdaptiveSearchBarContainerColor(
                uiStyle = AppUiStyle.MATERIAL3,
                colorScheme = colorScheme,
            )
        )
    }

    @Test
    fun `miuix style should use upstream search container tone`() {
        val colorScheme = lightColorScheme(
            surfaceContainer = Color(0xFFF0EBF4),
            surfaceContainerLow = Color(0xFFF4F0F8),
            surfaceContainerHigh = Color(0xFFECE6F0)
        )

        assertEquals(
            colorScheme.surfaceContainer,
            resolveAdaptiveGroupContainerColor(
                uiStyle = AppUiStyle.MIUIX,
                colorScheme = colorScheme,
            )
        )
        assertEquals(
            colorScheme.surfaceContainerHigh,
            resolveAdaptiveSearchBarContainerColor(
                uiStyle = AppUiStyle.MIUIX,
                colorScheme = colorScheme,
            )
        )
    }

    @Test
    fun `search container honors explicit override and otherwise uses semantic default`() {
        val fallback = Color(0xFF242424)
        val explicit = Color(0xFF334455)

        assertEquals(
            fallback,
            resolveAdaptiveSearchBarContainerOverride(Color.Unspecified, fallback),
        )
        assertEquals(
            explicit,
            resolveAdaptiveSearchBarContainerOverride(explicit, fallback),
        )
    }

    @Test
    fun `miuix style should route search to miuix field`() {
        assertTrue(
            shouldUseNativeMiuixSearchBar(
                uiStyle = AppUiStyle.MIUIX
            )
        )
        assertFalse(
            shouldUseNativeMiuixSearchBar(
                uiStyle = AppUiStyle.MATERIAL3
            )
        )
    }

    @Test
    fun `global wallpaper should make default grouped settings translucent`() {
        val colorScheme = lightColorScheme(
            surfaceContainer = Color(0xFFF0EBF4),
            surfaceContainerLow = Color(0xFFF4F0F8),
            surfaceContainerHigh = Color(0xFFECE6F0)
        )

        assertEquals(
            colorScheme.surfaceContainer.copy(alpha = 0.84f),
            resolveAdaptiveGroupContainerColor(
                uiStyle = AppUiStyle.MIUIX,
                colorScheme = colorScheme,
                globalWallpaperVisible = true
            )
        )
        assertEquals(
            colorScheme.surfaceContainerLow.copy(alpha = 0.62f),
            resolveAdaptiveGroupContainerColor(
                uiStyle = AppUiStyle.MATERIAL3,
                colorScheme = colorScheme,
                globalWallpaperVisible = true
            )
        )
        assertEquals(
            colorScheme.surfaceContainerHigh.copy(alpha = 0.48f),
            resolveAdaptiveSearchBarContainerColor(
                uiStyle = AppUiStyle.MIUIX,
                colorScheme = colorScheme,
                globalWallpaperVisible = true
            )
        )
    }

    @Test
    fun `miuix search bar uses the official input field geometry`() {
        val source = java.io.File("design-system/src/main/java/com/android/purebilibili/core/ui/components/AdaptivePreferenceComponents.kt")
            .takeIf { it.exists() }
            ?: java.io.File("src/main/java/com/android/purebilibili/core/ui/components/AdaptivePreferenceComponents.kt")
        val text = source.readText()
        // 搜索输入只保留一条紧凑渲染路径：原生 InputField 版 MiuixAdaptiveSearchBar 已无调用者并删除。
        assertFalse(text.contains("private fun MiuixAdaptiveSearchBar"))
        val rendererBlock = text.substringAfter("fun AdaptiveSearchFieldRenderer(")
            .substringBefore("\n@Composable")
        assertTrue(rendererBlock.contains("AppCompactInputField("))
        assertTrue(rendererBlock.contains("containerColor = "))
        assertFalse(rendererBlock.contains("BasicTextField("))
    }

    @Test
    fun `top bar search field delegates to the compact input renderer`() {
        val neutralApiSource = listOf(
            java.io.File("design-system/src/main/java/com/android/purebilibili/core/ui/components/AppPreferenceComponents.kt"),
            java.io.File("src/main/java/com/android/purebilibili/core/ui/components/AppPreferenceComponents.kt"),
        ).first { it.exists() }.readText()
        val rendererSource = listOf(
            java.io.File("design-system/src/main/java/com/android/purebilibili/core/ui/components/AdaptivePreferenceComponents.kt"),
            java.io.File("src/main/java/com/android/purebilibili/core/ui/components/AdaptivePreferenceComponents.kt"),
        ).first { it.exists() }.readText()
        val rendererBlock = rendererSource.substringAfter("fun AdaptiveSearchFieldRenderer(")
            .substringBefore("\n@Composable")

        assertTrue(neutralApiSource.contains("fun AppSearchField("))
        assertTrue(
            neutralApiSource.contains(
                "forceExpandedInput = presentation == AppSearchFieldPresentation.TOP_BAR"
            )
        )
        // 顶部栏由输入框自身承担清除按钮策略，不再额外叠加一层。
        assertTrue(
            neutralApiSource.contains(
                "showClearAction = presentation != AppSearchFieldPresentation.TOP_BAR"
            )
        )
        // 状态、焦点与搜索动作原样透传给紧凑输入渲染器。
        assertTrue(rendererBlock.contains("value = query"))
        assertTrue(rendererBlock.contains("onValueChange = onQueryChange"))
        assertTrue(rendererBlock.contains("autoFocusEnabled = autoFocusEnabled"))
        assertTrue(rendererBlock.contains("focusRequester = focusRequester"))
        assertTrue(rendererBlock.contains("onSearch = { onSearch() }"))
        assertFalse(rendererBlock.contains("OutlinedTextField("))
    }

    @Test
    fun `settings search screen pins input in scaffold header`() {
        val source = listOf(
            java.io.File("app/src/main/java/com/android/purebilibili/feature/settings/screen/SettingsSearchScreen.kt"),
            java.io.File("../app/src/main/java/com/android/purebilibili/feature/settings/screen/SettingsSearchScreen.kt"),
            java.io.File("src/main/java/com/android/purebilibili/feature/settings/screen/SettingsSearchScreen.kt"),
        ).first { it.exists() }.readText()

        assertTrue(source.contains("scrollHost = SettingsPageScrollHost.External"))
        assertTrue(source.contains("searchInput"))
        // 内联 header 与玻璃吸顶 header 二选一挂载，避免同一输入同时出现两次。
        assertTrue(source.contains("val inlineSearchHeader: @Composable () -> Unit = { searchHeader(null) }"))
        assertTrue(source.contains("header = inlineSearchHeader.takeUnless { pinGlassSearch }"))
        assertTrue(source.contains("glassSearchHeader = searchHeader.takeIf { pinGlassSearch }"))
        // 全文件只解析一次输入区，两个挂载点共用同一 TextFieldState。
        assertEquals(1, Regex("SettingsSearchBarSection\\(").findAll(source).count())
        assertTrue(source.contains("state = searchInput"))
        assertTrue(source.contains("val pinGlassSearch = useSettingsSearchContentBackdrop()"))
    }

    @Test
    fun `settings search bar delegates style rendering to neutral field`() {
        val source = listOf(
            java.io.File("app/src/main/java/com/android/purebilibili/feature/settings/screen/SettingsSearchUi.kt"),
            java.io.File("../app/src/main/java/com/android/purebilibili/feature/settings/screen/SettingsSearchUi.kt"),
            java.io.File("src/main/java/com/android/purebilibili/feature/settings/screen/SettingsSearchUi.kt"),
        ).first { it.exists() }.readText()
        val sectionBlock = source.substringAfter("fun SettingsSearchBarSection(")
            .substringBefore("\n@Composable")

        assertTrue(source.contains("fun SettingsSearchBarSection("))
        // 顶部搜索区把样式完全委托给中性字段，自己不再直接排版输入。
        assertTrue(sectionBlock.contains("AppLiquidAwareSearchTopBarField("))
        assertTrue(sectionBlock.contains("state = state"))
        assertTrue(sectionBlock.contains("onSearch = onSearch"))
        assertTrue(sectionBlock.contains("placeholder = placeholder"))
        assertTrue(sectionBlock.contains("autoFocusEnabled = autoFocusEnabled"))
        assertFalse(source.contains("BasicTextField("))
        assertFalse(source.contains("AdaptiveSearchFieldRenderer("))
        assertFalse(source.contains("AppSearchField("))
    }

    @Test
    fun `settings search bar uses the compact top bar input in both glass states`() {
        val fieldSource = listOf(
            java.io.File("app/src/main/java/com/android/purebilibili/core/ui/components/AppLiquidAwareSearchField.kt"),
            java.io.File("../app/src/main/java/com/android/purebilibili/core/ui/components/AppLiquidAwareSearchField.kt"),
            java.io.File("src/main/java/com/android/purebilibili/core/ui/components/AppLiquidAwareSearchField.kt"),
        ).first { it.exists() }.readText()
        val topBarBlock = fieldSource.substringAfter("fun AppLiquidAwareSearchTopBarField(")
            .substringBefore("\n@Composable")

        assertTrue(topBarBlock.contains("if (liquidChromeActive)"))
        // 玻璃分支用基本输入框 + 单行约束，IME 动作直接回到 onSearch。
        assertTrue(topBarBlock.contains("BasicTextField("))
        assertTrue(topBarBlock.contains("state = state"))
        assertTrue(topBarBlock.contains("lineLimits = TextFieldLineLimits.SingleLine"))
        assertTrue(topBarBlock.contains("onKeyboardAction = { onSearch() }"))
        // 普通分支复用同一状态对象和同一个搜索回调，切换样式不清查询。
        assertTrue(topBarBlock.contains("AppCompactSearchInputField("))
        assertTrue(topBarBlock.contains("onSearch = onSearch"))
        assertTrue(topBarBlock.contains("state = state"))
        assertEquals(2, Regex("state = state").findAll(topBarBlock).count())
    }

    @Test
    fun `generic search field never auto expands before user interaction`() {
        val fieldSource = listOf(
            java.io.File("app/src/main/java/com/android/purebilibili/core/ui/components/AppLiquidAwareSearchField.kt"),
            java.io.File("../app/src/main/java/com/android/purebilibili/core/ui/components/AppLiquidAwareSearchField.kt"),
            java.io.File("src/main/java/com/android/purebilibili/core/ui/components/AppLiquidAwareSearchField.kt"),
        ).first { it.exists() }.readText()
        val rendererSource = listOf(
            java.io.File("design-system/src/main/java/com/android/purebilibili/core/ui/components/AdaptivePreferenceComponents.kt"),
            java.io.File("src/main/java/com/android/purebilibili/core/ui/components/AdaptivePreferenceComponents.kt"),
        ).first { it.exists() }.readText()

        // 焦点只在显式要求时抢占：默认跟随 forceExpandedInput，而非常量 true。
        assertTrue(rendererSource.contains("autoFocusEnabled: Boolean = forceExpandedInput"))
        assertTrue(rendererSource.contains("autoFocusEnabled = autoFocusEnabled"))
        // 折叠输入不再由 query 派生 expanded 状态，用户未交互时不会自动展开。
        assertFalse(rendererSource.contains("expanded = expanded || query.isNotBlank()"))
        assertFalse(fieldSource.contains("expanded || query.isNotBlank()"))
        assertTrue(fieldSource.contains("private fun CompactLiquidSearchInput("))
    }

    @Test
    fun `trailing preference value max width scales down proportionally on narrow rows`() {
        assertEquals(
            126,
            resolveAdaptivePreferenceValueMaxWidthPx(
                availableWidthPx = 300,
                defaultMaxWidthPx = 200,
                shortValueWidthPx = 48,
            ),
        )
        assertEquals(
            200,
            resolveAdaptivePreferenceValueMaxWidthPx(
                availableWidthPx = 900,
                defaultMaxWidthPx = 200,
                shortValueWidthPx = 48,
            ),
        )
        assertEquals(
            48,
            resolveAdaptivePreferenceValueMaxWidthPx(
                availableWidthPx = 64,
                defaultMaxWidthPx = 200,
                shortValueWidthPx = 48,
            ),
        )
        assertEquals(
            32,
            resolveAdaptivePreferenceValueMaxWidthPx(
                availableWidthPx = 32,
                defaultMaxWidthPx = 200,
                shortValueWidthPx = 48,
            ),
        )
    }
}
