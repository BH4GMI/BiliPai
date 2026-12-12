package com.android.purebilibili.feature.message

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.android.purebilibili.feature.home.components.cards.WallpaperPalette
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MessageGlassSurfacePolicyTest {

    @Test
    fun bubbleWidthAdaptsToAvailableSpaceAndCapsOnLargeScreens() {
        assertEquals(0.dp, resolveMessageBubbleMaxWidth(0.dp))
        assertEquals(275.52f, resolveMessageBubbleMaxWidth(328.dp).value, 0.01f)
        assertEquals(420.dp, resolveMessageBubbleMaxWidth(600.dp))
    }

    @Test
    fun yFractionClampsToVisibleScreen() {
        assertEquals(0.5f, resolveMessageGlassYFraction(positionY = Float.NaN, screenHeightPx = 1000f))
        assertEquals(0.5f, resolveMessageGlassYFraction(positionY = 100f, screenHeightPx = 0f))
        assertEquals(0f, resolveMessageGlassYFraction(positionY = -20f, screenHeightPx = 1000f))
        assertEquals(1f, resolveMessageGlassYFraction(positionY = 2000f, screenHeightPx = 1000f))
        assertEquals(0.25f, resolveMessageGlassYFraction(positionY = 250f, screenHeightPx = 1000f))
    }

    @Test
    fun bubbleFallbackKeepsOutgoingPrimaryAndIncomingVariant() {
        val primary = Color.Red
        val variant = Color.Gray
        assertEquals(
            primary,
            resolveMessageBubbleFallbackContainerColor(
                isOwnMessage = true,
                primary = primary,
                surfaceVariant = variant,
            ),
        )
        assertEquals(
            variant,
            resolveMessageBubbleFallbackContainerColor(
                isOwnMessage = false,
                primary = primary,
                surfaceVariant = variant,
            ),
        )
    }

    @Test
    fun glassSpecReusesCardWallpaperTintWhenBackdropIsVisible() {
        val palette = WallpaperPalette(
            topColor = Color.Blue,
            bottomColor = Color.Red,
        )
        val spec = resolveMessageGlassDrawSpec(
            wallpaperPalette = palette,
            yFraction = 0f,
            isDarkTheme = true,
            defaultContainerColor = Color.White,
            defaultBorderColor = Color.Black,
            wallpaperVisible = true,
            dynamicTintEnabled = true,
        )
        // 壁纸取色经主题容器约束明度（resolveWallpaperCardTint）：保留壁纸色相，
        // 但不会得到纯蓝，且毛玻璃下带透明度。
        assertTrue(spec.containerColor != Color.White, "must reuse the wallpaper tint")
        assertTrue(spec.containerColor != Color.Blue, "container tone must constrain pure wallpaper color")
        assertTrue(spec.containerColor.luminance() > Color.Blue.luminance())
        assertTrue(spec.containerColor.alpha < 1f)
    }

    @Test
    fun glassSpecKeepsWallpaperTintOpaqueWhenFrostedTintDisabled() {
        // MessageGlassSurfacePolicy 把 dynamicTintEnabled 接到毛玻璃开关上（调用点
        // MessageGlassSurface.kt 在关闭动态取色时已提前回退纯色背景），因此这里覆盖
        // 「非毛玻璃取色」分支：保留壁纸色相、不透明衬色、无封面微光。
        val spec = resolveMessageGlassDrawSpec(
            wallpaperPalette = WallpaperPalette(topColor = Color.Blue, bottomColor = Color.Red),
            yFraction = 0f,
            isDarkTheme = false,
            defaultContainerColor = Color.White,
            defaultBorderColor = Color.Black,
            wallpaperVisible = true,
            dynamicTintEnabled = false,
        )
        assertTrue(spec.containerColor != Color.White)
        assertTrue(spec.containerColor != Color.Blue)
        assertEquals(1f, spec.containerColor.alpha)
        assertEquals(0f, spec.coverGlowAlpha)
    }
}
