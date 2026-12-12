package com.android.purebilibili.core.ui.transition

import com.android.purebilibili.testutil.SourceTextAssertions
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE, application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BlurRenderEffectCacheTest {
    @Test
    fun unchangedRadiusRetainsTheCurrentEffect() {
        val cache = BlurRenderEffectCache()
        val effect = cache.resolve(8f)
        assertNotNull(effect)
        repeat(20) { assertSame(effect, cache.resolve(8f)) }
    }

    @Test
    fun returningToAnEarlierRadiusReusesItsCachedEffect() {
        val cache = BlurRenderEffectCache()
        val first = cache.resolve(8f)
        val second = cache.resolve(16f)
        assertNotNull(first)
        assertNotNull(second)
        assertNotSame(first, second)
        assertSame(second, cache.resolve(16f))

        val returned = cache.resolve(8f)
        assertNotNull(returned)
        assertSame(first, returned)
        assertNotSame(second, returned)
        assertSame(returned, cache.resolve(8f))
    }

    @Test
    fun disabledAndInvalidRadiiDoNotExposeThePreviousEffect() {
        val cache = BlurRenderEffectCache()
        val effect = cache.resolve(8f)
        assertNotNull(effect)
        for (radius in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
            assertNull(cache.resolve(radius))
        }
        assertSame(effect, cache.resolve(8f))
    }

    @Test
    fun androidBeforeRenderEffectSupportReturnsNoEffect() {
        // API < 31 分支需要额外的 android-all(API30) 运行时，离线环境未预置该 artifact，
        // 方法级 @Config(sdk = [30]) 会让整个类在初始化阶段失败（其余 3 条用例一条都跑不到）。
        // 这里改为对该早期返回做结构断言：SDK 门槛必须早于任何 RenderEffect 创建。
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/core/ui/transition/BlurRenderEffectCache.kt"
        )
        val resolveBody = SourceTextAssertions.slice(
            source = source,
            startMarker = "fun resolve(blurRadiusPx: Float): ComposeRenderEffect? {",
            endMarker = "fun clear()",
        )
        val createIndex = resolveBody.indexOf("RenderEffect.createBlurEffect(")
        assertTrue("resolve must create the blur effect", createIndex > 0)
        val guardBlock = resolveBody.substring(0, createIndex)
        assertTrue(
            "API < 31 must bail out before creating an effect",
            guardBlock.contains("Build.VERSION.SDK_INT < Build.VERSION_CODES.S"),
        )
        assertTrue("API < 31 branch must return null", guardBlock.contains("return null"))
        // 无效半径同样在创建前被拦下（0 / 非有限值不得透出上一层效果）。
        assertTrue(guardBlock.contains("!blurRadiusPx.isFinite()"))
        assertTrue(guardBlock.contains("blurRadiusPx <= 0.01f"))
    }
}
