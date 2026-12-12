package com.android.purebilibili.core.ui.blur

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProgressiveFadeTest {

    @Test
    fun `alpha factors match telegram non-linear easing curve`() {
        val factors = ProgressiveFadeDefaults.ALPHA_FACTORS
        assertEquals(5, factors.size)
        // 1.0f (0xFF), ~0.91f (0xE8), ~0.69f (0xB0), ~0.38f (0x60), 0.0f
        assertEquals(1.0f, factors[0], 0.001f)
        assertEquals(232f / 255f, factors[1], 0.001f)
        assertEquals(176f / 255f, factors[2], 0.001f)
        assertEquals(96f / 255f, factors[3], 0.001f)
        assertEquals(0.0f, factors[4], 0.001f)

        // 必须严格单调递减
        for (i in 0 until factors.size - 1) {
            assertTrue(factors[i] > factors[i + 1], "Alpha factor at $i must be strictly greater than at ${i + 1}")
        }
    }

    @Test
    fun `createStops maps positions and scales alpha proportionally`() {
        val baseColor = Color(red = 1f, green = 1f, blue = 1f, alpha = 0.8f)
        val stops = ProgressiveFadeDefaults.createStops(baseColor)

        assertEquals(5, stops.size)

        // 检查位置
        assertEquals(0.00f, stops[0].first)
        assertEquals(0.25f, stops[1].first)
        assertEquals(0.50f, stops[2].first)
        assertEquals(0.75f, stops[3].first)
        assertEquals(1.00f, stops[4].first)

        // sRGB 颜色按 8 位通道编码，先量化基色 alpha 再乘因子，比较量化后的通道码。
        val factors = ProgressiveFadeDefaults.ALPHA_FACTORS
        for (index in factors.indices) {
            val expected = quantizedSrgbAlpha(baseAlpha = 0.8f, factor = factors[index])
            assertEquals(expected, stops[index].second.alpha, 0.0001f, "stop $index")
        }

        // RGB 通道不变
        for (stop in stops) {
            assertEquals(1f, stop.second.red)
            assertEquals(1f, stop.second.green)
            assertEquals(1f, stop.second.blue)
        }
    }

    @Test
    fun `adjacent stops stay one discernible code apart at every scale`() {
        // 0.8 基色下 96/255 与 0 之间仍应有可分辨的编码差；若因子表退化成同值必须失败。
        val stops = ProgressiveFadeDefaults.createStops(Color(1f, 1f, 1f, 0.8f))
        val codes = stops.map { Math.round(it.second.alpha * 255f) }
        assertEquals(listOf(204, 186, 141, 77, 0), codes)
        for (index in 0 until codes.size - 1) {
            assertTrue(codes[index] > codes[index + 1], "stop $index must stay lighter than ${index + 1}")
        }
    }

    @Test
    fun `protected fraction keeps a solid plateau before the fade`() {
        val baseColor = Color(1f, 1f, 1f, 0.8f)
        val stops = ProgressiveFadeDefaults.createStops(baseColor, protectedFraction = 0.5f)

        assertEquals(6, stops.size)
        assertEquals(0f, stops[0].first)
        assertEquals(baseColor.alpha, stops[0].second.alpha, 0.0001f)
        assertEquals(0.5f, stops[1].first)
        assertEquals(1f, stops[5].first)
        // 保护的平台段按比例压缩到剩余区间，起点仍是 8 位量化的完整基色。
        assertEquals(
            quantizedSrgbAlpha(0.8f, ProgressiveFadeDefaults.ALPHA_FACTORS[0]),
            stops[1].second.alpha,
            0.0001f,
        )
    }

    @Test
    fun `protected fraction is clamped to the supported range`() {
        val baseColor = Color(1f, 1f, 1f, 0.8f)
        assertEquals(5, ProgressiveFadeDefaults.createStops(baseColor, protectedFraction = -1f).size)
        val capped = ProgressiveFadeDefaults.createStops(baseColor, protectedFraction = 2f)
        assertEquals(0.85f, capped[1].first, 0.0001f)
        assertEquals(5, ProgressiveFadeDefaults.createStops(baseColor, Float.NaN).size)
    }

    @Test
    fun `transparent base color yields all zero alpha stops`() {
        val transparent = Color.Transparent
        val stops = ProgressiveFadeDefaults.createStops(transparent)
        for (stop in stops) {
            assertEquals(0f, stop.second.alpha, 0.001f)
        }
    }
}

/**
 * sRGB 的 [Color.copy] 把 alpha 重新打包成 8 位通道，因此期望值必须在同一量化域里计算：
 * 先把基色 alpha 量化成通道码，再乘缓动因子并取整。
 */
private fun quantizedSrgbAlpha(baseAlpha: Float, factor: Float): Float {
    val baseCode = Math.round(baseAlpha * 255f)
    return Math.round(baseCode * factor).toFloat() / 255f
}
