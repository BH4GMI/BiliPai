package com.android.purebilibili.feature.home.components

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LiquidGlassRuntimeGuardStructureTest {

    @Test
    fun `runtime guard trims secondary effects without overriding primary glass toggle`() {
        val floatingChrome = source("FloatingDockChrome.kt")
        val floatingBar = source("FloatingBottomBar.kt")
        val progressiveTop = source("ProgressiveTopChrome.kt")
        val bottomBar = source("BottomBar.kt")
        val homeHeader = source("HomeHeader.kt")
        val videoCard = source("cards/VideoCard.kt")

        assertFalse(floatingChrome.contains("isLowBlurBudgetForced()"))
        assertTrue(floatingBar.contains("PlainMiuixFloatingBottomBar("))
        assertFalse(floatingBar.contains("isLowBlurBudgetForced()"))
        assertTrue(progressiveTop.contains("isLowBlurBudgetForced()"))
        // 底栏主玻璃开关不受预算覆盖；预算只作用于搜索联想槽等次级表面（5416 附近）。
        assertTrue(bottomBar.contains("val effectiveGlassEnabled = shouldRenderBottomBarLiquidGlassEffects("))
        assertFalse(bottomBar.contains("effectiveGlassEnabled = !isLowBlurBudgetForced()"))
        assertTrue(bottomBar.contains("val lowBlurBudgetForced = isLowBlurBudgetForced()"))
        assertTrue(homeHeader.contains("!isLowBlurBudgetForced(forceLowBlurBudget)"))
        assertFalse(homeHeader.contains("val isLiquidGlassMode = false"))
        assertTrue(homeHeader.contains("renderMode == HomeTopChromeRenderMode.LIQUID_GLASS_BACKDROP"))
        assertTrue(
            homeHeader.contains(
                "if (isLiquidGlassMode && !useProgressiveTopBlur && !useProgressiveTopFade)"
            )
        )
        // 卡片只在次级效果里读取预算，主材质开关不被覆盖。
        assertTrue(videoCard.contains("val lowBlurBudgetForced = isLowBlurBudgetForced()"))
        assertTrue(videoCard.contains("!lowBlurBudgetForced && Build.VERSION.SDK_INT >= 31"))
    }

    private fun source(name: String): String {
        val root = listOf(File("."), File("..")).first { File(it, "app/src/main").exists() }
        return File(
            root,
            "app/src/main/java/com/android/purebilibili/feature/home/components/$name",
        ).readText()
    }
}
