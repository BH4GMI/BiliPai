package com.android.purebilibili.testutil

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.test.assertEquals

/**
 * `androidx.compose.material3.ColorScheme` 没有结构化 `equals`：两个逐角色完全相同、
 * 但由不同调用生成的实例永远不相等（只有同一实例才相等）。直接 `assertEquals(schemeA, schemeB)`
 * 会给出「值看起来一模一样却失败」的假失败，因此统一用这里的逐角色比较。
 */
object ColorSchemeAssertions {

    private fun role(
        name: String,
        read: (ColorScheme) -> Color,
    ): Pair<String, (ColorScheme) -> Color> = name to read

    /** 官方 ColorScheme 全部角色（新增角色时应同步补进来）。 */
    val roles: List<Pair<String, (ColorScheme) -> Color>> = listOf(
        role("primary") { it.primary },
        role("onPrimary") { it.onPrimary },
        role("primaryContainer") { it.primaryContainer },
        role("onPrimaryContainer") { it.onPrimaryContainer },
        role("inversePrimary") { it.inversePrimary },
        role("secondary") { it.secondary },
        role("onSecondary") { it.onSecondary },
        role("secondaryContainer") { it.secondaryContainer },
        role("onSecondaryContainer") { it.onSecondaryContainer },
        role("tertiary") { it.tertiary },
        role("onTertiary") { it.onTertiary },
        role("tertiaryContainer") { it.tertiaryContainer },
        role("onTertiaryContainer") { it.onTertiaryContainer },
        role("background") { it.background },
        role("onBackground") { it.onBackground },
        role("surface") { it.surface },
        role("onSurface") { it.onSurface },
        role("surfaceVariant") { it.surfaceVariant },
        role("onSurfaceVariant") { it.onSurfaceVariant },
        role("surfaceTint") { it.surfaceTint },
        role("inverseSurface") { it.inverseSurface },
        role("inverseOnSurface") { it.inverseOnSurface },
        role("error") { it.error },
        role("onError") { it.onError },
        role("errorContainer") { it.errorContainer },
        role("onErrorContainer") { it.onErrorContainer },
        role("outline") { it.outline },
        role("outlineVariant") { it.outlineVariant },
        role("scrim") { it.scrim },
        role("surfaceBright") { it.surfaceBright },
        role("surfaceDim") { it.surfaceDim },
        role("surfaceContainer") { it.surfaceContainer },
        role("surfaceContainerHigh") { it.surfaceContainerHigh },
        role("surfaceContainerHighest") { it.surfaceContainerHighest },
        role("surfaceContainerLow") { it.surfaceContainerLow },
        role("surfaceContainerLowest") { it.surfaceContainerLowest },
        role("primaryFixed") { it.primaryFixed },
        role("primaryFixedDim") { it.primaryFixedDim },
        role("onPrimaryFixed") { it.onPrimaryFixed },
        role("onPrimaryFixedVariant") { it.onPrimaryFixedVariant },
        role("secondaryFixed") { it.secondaryFixed },
        role("secondaryFixedDim") { it.secondaryFixedDim },
        role("onSecondaryFixed") { it.onSecondaryFixed },
        role("onSecondaryFixedVariant") { it.onSecondaryFixedVariant },
        role("tertiaryFixed") { it.tertiaryFixed },
        role("tertiaryFixedDim") { it.tertiaryFixedDim },
        role("onTertiaryFixed") { it.onTertiaryFixed },
        role("onTertiaryFixedVariant") { it.onTertiaryFixedVariant },
    )

    /** 逐角色断言两个 scheme 取值一致（不依赖 `ColorScheme` 的实例同一性）。 */
    fun assertSameScheme(expected: ColorScheme, actual: ColorScheme, label: String) {
        val mismatched = roles.mapNotNull { (name, read) ->
            val expectedValue = read(expected)
            val actualValue = read(actual)
            if (expectedValue == actualValue) null else "$name expected=$expectedValue actual=$actualValue"
        }
        assertEquals(emptyList<String>(), mismatched, "$label 角色取值不一致: $mismatched")
    }
}
