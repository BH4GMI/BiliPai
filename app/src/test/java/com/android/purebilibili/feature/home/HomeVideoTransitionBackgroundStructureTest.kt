package com.android.purebilibili.feature.home

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeVideoTransitionBackgroundStructureTest {

    @Test
    fun headerAndFeedShareOneDepthSnapshot() {
        val source = SourceTextAssertions.read(HOME_SCREEN)
        val layout = SourceTextAssertions.slice(
            source,
            "val scaffoldLayout: @Composable () -> Unit = {",
            "// 指示器位置逻辑也移入 graphicsLayer",
        )
        assertTrue(layout.indexOf(".then(homeFeedSnapshotModifier)") < layout.indexOf("AppScaffold("))
        // 是否记录快照由命名策略统一解析，scaffold 之前只保留一份 modifier。
        assertTrue(source.contains("resolveHomeFeedSnapshotModifier("))
        assertTrue(source.contains("homeFeedOwnsVideoCardSnapshot = homeFeedOwnsVideoCardSnapshot"))
        assertTrue(layout.split(".then(homeFeedSnapshotModifier)").size == 2)
    }

    @Test
    fun homeRootNoLongerOwnsVideoTransitionBackgroundBlurAndScrim() {
        val source = SourceTextAssertions.read(HOME_SCREEN)

        assertFalse(source.contains("homeVideoTransitionBackgroundProgress"))
        assertFalse(source.contains("HomeVideoTransitionBackgroundPhase"))
        assertFalse(source.contains("homeVideoTransitionBackgroundEffect"))
    }

    @Test
    fun homePageRecordsHostSnapshotAndRetainsHeaderFallback() {
        val source = SourceTextAssertions.read(HOME_SCREEN)

        assertTrue(source.contains("shouldHomeFeedOwnVideoCardTransitionSnapshot("))
        assertTrue(source.contains("videoCardTransitionBackgroundEffect("))
        assertTrue(source.contains(".then(homeFeedSnapshotModifier)"))
        assertTrue(source.contains("BottomBarMatchedDockVisibility("))
        assertTrue(source.contains("edge = BottomBarMatchedDockEdge.TOP"))
        assertTrue(source.contains("videoCardTransitionOverlayDepthEffect("))
        assertTrue(source.contains("shouldShowHomeOverlayChromeDuringVideoCardTransition("))
        // 顶栏景深层：整层 Box 铺满后按 activeHeaderDepthClock 的条件挂 depth effect。
        SourceTextAssertions.assertContains(
            source,
            "Box( modifier = Modifier .fillMaxSize() .then( " +
                "if (activeHeaderDepthClock != null) { Modifier.videoCardTransitionOverlayDepthEffect(",
        )
        val headerDepthLayer = SourceTextAssertions.slice(
            source,
            "if (activeHeaderDepthClock != null) {",
            "BottomBarMatchedDockVisibility(",
        )
        assertTrue(headerDepthLayer.contains("Modifier.videoCardTransitionOverlayDepthEffect("))
        assertTrue(headerDepthLayer.contains("progressProvider = { activeHeaderDepthClock.depthProgress() }"))
    }

    @Test
    fun navigationHostOnlyProvidesVideoTransitionBackgroundState() {
        val source = SourceTextAssertions.read(NAV_DISPLAY_HOST)

        assertTrue(source.contains("VideoCardTransitionBackgroundPhase.OPENING"))
        assertTrue(source.contains("VideoCardTransitionBackgroundPhase.RETURNING"))
        assertTrue(source.contains("LocalVideoCardTransitionBackgroundState provides"))
        assertTrue(source.contains("if (reduceMotion) MotionTier.Reduced else MotionTier.Normal"))
        assertFalse(source.contains("runtimeGuardDecision.effectiveMotionTier"))
        assertFalse(source.contains("videoCardTransitionBackgroundEffect("))
    }

    @Test
    fun appNavigationAppliesVideoTransitionBackgroundToRealRouteContent() {
        val source = SourceTextAssertions.read(APP_NAVIGATION)

        assertTrue(source.contains("VideoCardTransitionBackgroundRouteContent("))
        assertTrue(source.contains("videoCardTransitionBackgroundEffect("))
        assertTrue(source.contains("videoCardTransitionLiveBackgroundEffect("))
        assertTrue(source.contains("realtimeBlurEnabledProvider"))
        assertTrue(source.contains("shouldApplyVideoCardTransitionBackgroundToRoute("))
        assertTrue(source.contains("shouldApplyVideoCardTransitionSnapshotOnRouteShell("))
        assertTrue(source.contains("shouldUseHostOwnedVideoCardTransitionSnapshot("))
        assertTrue(source.contains("RenderNavigationContent(key)"))
        assertTrue(source.contains("sourceRoute = backgroundState.sourceRouteProvider()"))
        assertTrue(source.contains("sourceBoundsProvider = backgroundState.sourceBoundsProvider"))
        assertFalse(source.contains("val predictiveBlurProgress = predictiveBackState.progressProvider()"))
    }

    @Test
    fun mainHostOwnsExactlyOneVideoTransitionBackgroundLayer() {
        val source = SourceTextAssertions.read(APP_NAVIGATION)
        val mainHostBranch = SourceTextAssertions.slice(
            source,
            "BiliPaiNavEntryContentRole.MAIN_HOST -> {",
            "BiliPaiNavEntryContentRole.HOME ->",
        )

        assertFalse(
            mainHostBranch.contains("VideoCardTransitionBackgroundRouteContent("),
            "MainHost Pager must not recursively record the root snapshot GraphicsLayer",
        )
        assertTrue(
            source.substringAfter("BiliPaiNavDisplayHost(")
                .contains("VideoCardTransitionBackgroundRouteContent(key)"),
            "NavDisplay entry shell must remain the single transition background owner",
        )
        assertTrue(
            source.contains("val activeMainHostRoute = currentBottomNavItem.route"),
            "MainHost transition matching must retain the selected pager route while VideoDetail is top-most",
        )
        // 产品缺陷：5852 行仍传 activeBottomTabRoute（顶层视频路由），与 2309-2312 的契约注释冲突。
        // 该断言保留失败，等待产品侧改为 activeMainHostRoute = activeMainHostRoute。
        assertFalse(
            source.contains("activeMainHostRoute = activeBottomTabRoute"),
            "The top-most video route cannot be reused as the retained MainHost page identity",
        )
    }

    @Test
    fun videoCardTransitionBackgroundUsesFrozenSnapshotLayerForDynamicBlur() {
        val policy = SourceTextAssertions.read(VIDEO_CARD_TRANSITION_POLICY)
        val snapshotLayer = SourceTextAssertions.read(VIDEO_CARD_TRANSITION_SNAPSHOT_LAYER)

        // 冻结快照的 GraphicsLayer 集中在 SnapshotHandle，policy 只消费 handle 提供的 contentLayer。
        assertTrue(snapshotLayer.contains("rememberGraphicsLayer()"))
        assertTrue(snapshotLayer.contains("contentLayer.record("))
        assertTrue(snapshotLayer.contains("BlurEffect("))
        assertTrue(policy.contains("rememberVideoCardTransitionSnapshotHandle()"))
        assertTrue(policy.contains("val contentLayer = effectiveSnapshotHandle.contentLayer"))
        assertTrue(policy.contains("shouldUseVideoCardTransitionSnapshotBlur"))
        assertTrue(policy.contains("freezeRecording"))
        val overlayDepthEffect = SourceTextAssertions.slice(
            policy,
            "internal fun Modifier.videoCardTransitionOverlayDepthEffect(",
            "internal fun resolveVideoCardTransitionBackgroundScalePivotOffset(",
        )
        assertTrue(overlayDepthEffect.contains("resolveVideoCardTransitionBackgroundFrame("))
        assertTrue(overlayDepthEffect.contains("frame.blurRadiusPx"))
        assertTrue(policy.contains("DisposableEffect(snapshotState, contentLayer, isHostOwnedSnapshot)"))
        assertTrue(policy.contains("shouldInvalidateSnapshotOnSourceDispose"))
        assertTrue(policy.contains("snapshotState.invalidateRecordedContent()"))
        // 冻结后不得每帧对 live content 再挂 android RenderEffect
        assertFalse(policy.contains("android.graphics.RenderEffect"))
        assertFalse(policy.contains("createBlurEffect("))
        assertFalse(snapshotLayer.contains("android.graphics.RenderEffect"))
        assertFalse(snapshotLayer.contains("createBlurEffect("))
    }

    @Test
    fun navDisplayHostOwnsSessionDepthLayerUnderNavDisplay() {
        val source = SourceTextAssertions.read(NAV_DISPLAY_HOST)
        assertTrue(source.contains("VideoCardTransitionHostDepthLayer("))
        assertTrue(source.contains("shouldReleaseHostOwnedDepthLayer("))
        assertTrue(source.contains("videoCardSnapshotHandle.releaseSession()"))
        // SettledHidden 不得再 clear 糊层，否则预测手势无满糊起点
        assertFalse(
            source.contains(
                "effectiveVideoCardExposure == VideoCardTransitionExposure.SettledHidden ||",
            ),
        )
        // 景深层必须挂在 NavDisplay 之前（作为底层），这里用实际调用点而非 import 定位。
        assertTrue(
            source.lastIndexOf("VideoCardTransitionHostDepthLayer(") in
                0 until source.indexOf("BiliPaiAndroidXNavDisplay("),
            "Session depth layer must be composed under the navigation display",
        )
    }

    private companion object {
        const val HOME_SCREEN = "app/src/main/java/com/android/purebilibili/feature/home/HomeScreen.kt"
        const val NAV_DISPLAY_HOST =
            "app/src/main/java/com/android/purebilibili/navigation3/BiliPaiNavDisplayHost.kt"
        const val APP_NAVIGATION =
            "app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt"
        const val VIDEO_CARD_TRANSITION_POLICY =
            "app/src/main/java/com/android/purebilibili/core/ui/transition/VideoCardTransitionBackgroundPolicy.kt"
        const val VIDEO_CARD_TRANSITION_SNAPSHOT_LAYER =
            "app/src/main/java/com/android/purebilibili/core/ui/transition/VideoCardTransitionSnapshotLayer.kt"
    }
}
