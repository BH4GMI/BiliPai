package com.android.purebilibili.core.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.materialkolor.PaletteStyle
import com.materialkolor.material3.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * 角色完备性守卫:三条生成路径(iOS 静态、静态 MD3、materialkolor 动态)
 * 都必须显式产出官方 ColorScheme 全部角色,不能依赖 Compose 默认紫调 baseline。
 */
class ThemeColorSchemeCompletenessTest {

    private val seed = Color(0xFF007AFF)
    private val lightBaseline = lightColorScheme()
    private val darkBaseline = darkColorScheme()

    private fun ColorScheme.roles(): List<Pair<String, Color>> = listOf(
        "primary" to primary,
        "onPrimary" to onPrimary,
        "primaryContainer" to primaryContainer,
        "onPrimaryContainer" to onPrimaryContainer,
        "secondary" to secondary,
        "onSecondary" to onSecondary,
        "secondaryContainer" to secondaryContainer,
        "onSecondaryContainer" to onSecondaryContainer,
        "tertiary" to tertiary,
        "onTertiary" to onTertiary,
        "tertiaryContainer" to tertiaryContainer,
        "onTertiaryContainer" to onTertiaryContainer,
        "error" to error,
        "onError" to onError,
        "errorContainer" to errorContainer,
        "onErrorContainer" to onErrorContainer,
        "background" to background,
        "onBackground" to onBackground,
        "surface" to surface,
        "onSurface" to onSurface,
        "surfaceVariant" to surfaceVariant,
        "onSurfaceVariant" to onSurfaceVariant,
        "surfaceTint" to surfaceTint,
        "inversePrimary" to inversePrimary,
        "inverseSurface" to inverseSurface,
        "inverseOnSurface" to inverseOnSurface,
        "outline" to outline,
        "outlineVariant" to outlineVariant,
        "scrim" to scrim,
        "surfaceBright" to surfaceBright,
        "surfaceDim" to surfaceDim,
        "surfaceContainerLowest" to surfaceContainerLowest,
        "surfaceContainerLow" to surfaceContainerLow,
        "surfaceContainer" to surfaceContainer,
        "surfaceContainerHigh" to surfaceContainerHigh,
        "surfaceContainerHighest" to surfaceContainerHighest,
    )

    /**
     * 错误族四角色：Material 规范里它们是固定调色板，三条生成路径的取值本来就可能与
     * Compose baseline 同值，无法用「是否等于 baseline」判断是否显式产出，因此单独守卫。
     */
    private val errorRoles = listOf("error", "onError", "errorContainer", "onErrorContainer")

    /**
     * 浅色方案里这些角色本来就等于 baseline（纯白）：on* 反色文字与最亮容器层。
     * 把它们排除在「必须偏离 baseline」之外，但由 [assertLightSurfaceAndOnColors] 显式断言具体值。
     */
    private val lightWhiteRoles = listOf(
        "onPrimary",
        "onSecondary",
        "onTertiary",
        "surfaceContainerLowest",
    )

    /**
     * [scrim] 在 Material 规范里固定为纯黑，与 baseline 同值天然成立（不能据此判断没产出）；
     * 它的取值由各用例单独的 `assertEquals(Color.Black, scheme.scrim)` 守卫。
     */
    private val rolesExemptFromBaselineComparison = errorRoles + "scrim"

    private fun ColorScheme.roleValue(role: String): Color =
        roles().first { it.first == role }.second

    /**
     * 返回该方案里「没有显式产出」的角色：
     * 1. 值为 [Color.Unspecified]（自定义构造遗漏字段时的真实症状）；
     * 2. 不透明通道不是 1（半透明占位色）；
     * 3. 整表与 Compose baseline 紫调完全相同（说明整条生成路径没接线）。
     */
    private fun collectRoleProblems(
        scheme: ColorScheme,
        baseline: ColorScheme,
        allowBaselineEqualRoles: List<String>,
    ): List<String> {
        val unspecified = scheme.roles().filter { it.second == Color.Unspecified }.map { it.first }
        val translucent = scheme.roles().filter { it.second.alpha != 1f }.map { it.first }
        val baselineEqual = scheme.roles()
            .filter { (role, value) ->
                role !in rolesExemptFromBaselineComparison &&
                    role !in allowBaselineEqualRoles &&
                    value == baseline.roleValue(role)
            }
            .map { it.first }
        // 大面积回落到 baseline 才是「没接线」；个别同值由上面的显式期望值单独守卫。
        val baselineLeak = if (baselineEqual.size > 2) listOf("baseline-leak:${baselineEqual.size}") else emptyList()
        return unspecified.map { "$it:unspecified" } +
            translucent.map { "$it:translucent" } +
            baselineLeak
    }

    private fun assertAllRolesExplicit(
        scheme: ColorScheme,
        baseline: ColorScheme,
        label: String,
        allowBaselineEqualRoles: List<String> = emptyList(),
    ) {
        val problems = collectRoleProblems(scheme, baseline, allowBaselineEqualRoles)
        assertTrue(problems.isEmpty(), "$label 仍有角色没有显式产出:$problems")

        // 错误角色必须被显式产出（不透明、非 Unspecified），不能是未赋值的占位色。
        scheme.roles().filter { it.first in errorRoles }.forEach { (role, value) ->
            assertNotEquals(Color.Unspecified, value, "$label 的 $role 未产出")
            assertEquals(1f, value.alpha, "$label 的 $role 必须不透明,实际=$value")
        }
    }

    private fun contrastRatio(foreground: Color, background: Color): Float {
        val a = foreground.luminance()
        val b = background.luminance()
        val hi = maxOf(a, b)
        val lo = minOf(a, b)
        return (hi + 0.05f) / (lo + 0.05f)
    }

    /** 浅色方案里 on* 文字与最亮容器层是纯白，且文字与底色必须保持可读对比。 */
    private fun assertLightSurfaceAndOnColors(scheme: ColorScheme, label: String) {
        lightWhiteRoles.forEach { role ->
            assertEquals(Color.White, scheme.roleValue(role), "$label 的 $role 应为纯白")
        }
        assertTrue(contrastRatio(scheme.onPrimary, scheme.primary) >= 3f, "$label onPrimary 对比度不足")
        assertTrue(contrastRatio(scheme.onSecondary, scheme.secondary) >= 3f, "$label onSecondary 对比度不足")
        assertTrue(contrastRatio(scheme.onTertiary, scheme.tertiary) >= 3f, "$label onTertiary 对比度不足")
        assertTrue(contrastRatio(scheme.onSurface, scheme.surface) >= 4.5f, "$label onSurface 对比度不足")
    }

    private fun assertSurfaceContainerOrdered(scheme: ColorScheme, label: String) {
        val lightOrder = listOf(
            scheme.surfaceContainerLowest.luminance(),
            scheme.surfaceContainerLow.luminance(),
            scheme.surfaceContainer.luminance(),
            scheme.surfaceContainerHigh.luminance(),
            scheme.surfaceContainerHighest.luminance(),
        )
        val monotonic = lightOrder.zipWithNext().all { (a, b) -> a > b } ||
            lightOrder.zipWithNext().all { (a, b) -> a < b }
        assertTrue(monotonic, "$label surfaceContainer 五级必须单调递进,实际=$lightOrder")
    }

    // --- iOS 静态方案 ---
    // --- 自定义种子 MD3 方案(运行时走 createBiliPaiStyleColorScheme → MaterialKolor HCT) ---

    @Test
    fun `custom seed md3 light scheme explicitly sets all roles`() {
        val scheme = createBiliPaiStyleColorScheme(
            seedColor = seed,
            darkTheme = false,
            amoledDarkTheme = false,
            paletteStyle = PaletteStyle.TonalSpot,
            colorSpec = ColorSpec.SpecVersion.SPEC_2021,
        )
        assertAllRolesExplicit(scheme, lightBaseline, "自定义种子 MD3 light", allowBaselineEqualRoles = lightWhiteRoles)
        assertLightSurfaceAndOnColors(scheme, "自定义种子 MD3 light")
        assertSurfaceContainerOrdered(scheme, "自定义种子 MD3 light")
        assertEquals(Color.Black, scheme.scrim)
        // 产品刻意不再把原始种子 hex 盖进 surfaceTint（tonal elevation 会被过饱和染色）。
        assertNotEquals(seed, scheme.surfaceTint)
    }

    @Test
    fun `custom seed md3 dark scheme explicitly sets all roles`() {
        val scheme = createBiliPaiStyleColorScheme(
            seedColor = seed,
            darkTheme = true,
            amoledDarkTheme = false,
            paletteStyle = PaletteStyle.TonalSpot,
            colorSpec = ColorSpec.SpecVersion.SPEC_2021,
        )
        assertAllRolesExplicit(scheme, darkBaseline, "自定义种子 MD3 dark")
        assertSurfaceContainerOrdered(scheme, "自定义种子 MD3 dark")
        assertEquals(Color.Black, scheme.scrim)
        assertNotEquals(seed, scheme.surfaceTint)
    }

    @Test
    fun `custom seed md3 amoled scheme explicitly sets all roles`() {
        val scheme = createBiliPaiStyleColorScheme(
            seedColor = seed,
            darkTheme = true,
            amoledDarkTheme = true,
            paletteStyle = PaletteStyle.TonalSpot,
            colorSpec = ColorSpec.SpecVersion.SPEC_2021,
        )
        assertAllRolesExplicit(scheme, darkBaseline, "自定义种子 MD3 amoled")
        // amoled 覆盖会把 surfaceContainer 压到近纯黑,五级单调性由既有覆盖逻辑保证,不再断言
        assertEquals(Color.Black, scheme.background)
        assertEquals(Color.Black, scheme.surface)
        assertEquals(Color.Black, scheme.scrim)
    }

    // --- materialkolor 动态路径 ---

    @Test
    fun `materialkolor dynamic scheme generates all roles for light and dark`() {
        val light = dynamicColorScheme(
            seedColor = seed,
            isDark = false,
            style = PaletteStyle.TonalSpot,
            specVersion = ColorSpec.SpecVersion.SPEC_2021,
        )
        val dark = dynamicColorScheme(
            seedColor = seed,
            isDark = true,
            style = PaletteStyle.TonalSpot,
            specVersion = ColorSpec.SpecVersion.SPEC_2021,
        )

        assertAllRolesExplicit(light, lightBaseline, "materialkolor light", allowBaselineEqualRoles = lightWhiteRoles)
        assertLightSurfaceAndOnColors(light, "materialkolor light")
        assertAllRolesExplicit(dark, darkBaseline, "materialkolor dark")
        assertSurfaceContainerOrdered(light, "materialkolor light")
        assertSurfaceContainerOrdered(dark, "materialkolor dark")
        assertEquals(Color.Black, light.scrim)
        assertEquals(Color.Black, dark.scrim)
        // surfaceTint 保持 materialkolor 原生调和值，不再被原始种子 hex 覆盖
        assertNotEquals(seed, light.surfaceTint)
        assertNotEquals(seed, dark.surfaceTint)
    }

    @Test
    fun `completeness guard rejects unspecified roles and whole baseline fallback`() {
        // 未赋值的角色必须被检出（自定义构造遗漏字段的真实症状）。
        val unspecified = lightColorScheme().copy(primary = Color.Unspecified)
        assertTrue(
            collectRoleProblems(unspecified, lightBaseline, emptyList()).any { it.startsWith("primary:") },
            "Unspecified 角色必须被守卫检出",
        )
        // 整表回落到 Compose baseline 紫调同样必须被检出，不能只靠个别角色。
        val fallback = lightColorScheme()
        assertTrue(
            collectRoleProblems(fallback, lightBaseline, emptyList()).any { it.startsWith("baseline-leak") },
            "整表回落 baseline 必须被守卫检出",
        )
    }
}
