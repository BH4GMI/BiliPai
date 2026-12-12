package com.android.purebilibili.navigation

import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.SettingsManager.BottomBarVisibilityMode
import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppNavigationAppearancePolicyTest {

    @Test
    fun scrollHideTakesPriorityOverCompactAndAudioMergeWithoutChangingSavedSettings() {
        for (glassEnabled in listOf(false, true)) {
            for (floating in listOf(false, true)) {
                val saved = HomeSettings(
                    androidNativeLiquidGlassEnabled = glassEnabled,
                    isBottomBarFloating = floating,
                    bottomBarScrollCompactEnabled = true,
                    linkedDockMergeOnScrollEnabled = true,
                )
                val effective = resolveBottomBarScrollSettings(saved, BottomBarVisibilityMode.SCROLL_HIDE)
                assertFalse(effective.bottomBarScrollCompactEnabled)
                assertFalse(effective.linkedDockMergeOnScrollEnabled)
                kotlin.test.assertEquals(
                    saved.copy(bottomBarScrollCompactEnabled = false, linkedDockMergeOnScrollEnabled = false),
                    effective,
                )
                assertTrue(saved.bottomBarScrollCompactEnabled)
                assertTrue(saved.linkedDockMergeOnScrollEnabled)
                kotlin.test.assertSame(saved, resolveBottomBarScrollSettings(saved, BottomBarVisibilityMode.ALWAYS_VISIBLE))
            }
        }
    }

    @Test
    fun scrollHideFollowsBothScrollDirectionsWhileFixedModesKeepTheirPriority() {
        assertFalse(resolveBottomBarVisibleForMode(BottomBarVisibilityMode.SCROLL_HIDE, scrollVisible = false))
        assertTrue(resolveBottomBarVisibleForMode(BottomBarVisibilityMode.SCROLL_HIDE, scrollVisible = true))
        for (scrollVisible in listOf(false, true)) {
            assertTrue(resolveBottomBarVisibleForMode(BottomBarVisibilityMode.ALWAYS_VISIBLE, scrollVisible))
            assertFalse(resolveBottomBarVisibleForMode(BottomBarVisibilityMode.ALWAYS_HIDDEN, scrollVisible))
        }
    }

    @Test
    fun fixedVisibilityModesPreserveExistingDockPreferences() {
        for (compact in listOf(false, true)) {
            for (merge in listOf(false, true)) {
                val saved = HomeSettings(bottomBarScrollCompactEnabled = compact, linkedDockMergeOnScrollEnabled = merge)
                kotlin.test.assertSame(saved, resolveBottomBarScrollSettings(saved, BottomBarVisibilityMode.ALWAYS_VISIBLE))
                kotlin.test.assertSame(saved, resolveBottomBarScrollSettings(saved, BottomBarVisibilityMode.ALWAYS_HIDDEN))
            }
        }
    }


    @Test
    fun mapsBottomBarAndTransitionFlagsFromHomeSettings() {
        val appearance = resolveAppNavigationAppearance(
            HomeSettings(
                isBottomBarFloating = false,
                bottomBarLabelMode = 2,
                isBottomBarBlurEnabled = false,
                cardTransitionEnabled = false
            )
        )

        assertFalse(appearance.cardTransitionEnabled)
        assertFalse(appearance.bottomBarBlurEnabled)
        kotlin.test.assertEquals(2, appearance.bottomBarLabelMode)
        assertFalse(appearance.bottomBarFloating)
    }

    @Test
    fun keepsDefaultsWithoutRemovedBackPreviewAppearanceState() {
        val appearance = resolveAppNavigationAppearance(HomeSettings())

        // R36：内置默认配置 card_transition_enabled=false，默认外观不再开启卡片过渡。
        assertFalse(appearance.cardTransitionEnabled)
        assertFalse(appearance.bottomBarBlurEnabled)
        kotlin.test.assertEquals(0, appearance.bottomBarLabelMode)
        // R36：内置默认配置 bottom_bar_floating=false，默认底栏贴底。
        assertFalse(appearance.bottomBarFloating)
        // 期望必须与随包发布的默认配置保持同一事实，避免上游改默认值后这里静默过期。
        assertTrue(bundledDefaultSettings().contains("\"card_transition_enabled\": false"))
        assertTrue(bundledDefaultSettings().contains("\"bottom_bar_floating\": false"))
    }

    @Test
    fun defaultSettings_keepDockedBottomBar() {
        val appearance = resolveAppNavigationAppearance(HomeSettings())

        // R36：默认底栏贴底（bottom_bar_floating=false），模糊与文字模式保持关闭/图标优先。
        assertFalse(appearance.bottomBarFloating)
        assertFalse(appearance.bottomBarBlurEnabled)
        kotlin.test.assertEquals(0, appearance.bottomBarLabelMode)
    }

    @Test
    fun explicitSettings_keepDockedBottomBarBlur() {
        val appearance = resolveAppNavigationAppearance(
            homeSettings = HomeSettings(
                isBottomBarFloating = false,
                isBottomBarBlurEnabled = true,
                androidNativeLiquidGlassEnabled = false,
            ),
        )

        assertFalse(appearance.bottomBarFloating)
        assertTrue(appearance.bottomBarBlurEnabled)
    }

    @Test
    fun defaultSettings_disableBottomBarBlur() {
        val appearance = resolveAppNavigationAppearance(HomeSettings())

        assertFalse(appearance.bottomBarBlurEnabled)
    }

    @Test
    fun preservesExplicitBottomBarShellCustomization() {
        val appearance = resolveAppNavigationAppearance(
            homeSettings = HomeSettings(
                isBottomBarFloating = true,
                bottomBarLabelMode = 1,
                isBottomBarBlurEnabled = false
            ),
        )

        assertTrue(appearance.bottomBarFloating)
        assertFalse(appearance.bottomBarBlurEnabled)
        kotlin.test.assertEquals(1, appearance.bottomBarLabelMode)
    }

    @Test
    fun shellDefaults_keepDockedBottomBar() {
        // 外壳（AppNavigation）默认外观等于 HomeSettings() 默认值，不再额外改写悬浮/模糊。
        val appearance = resolveAppNavigationAppearance(HomeSettings())

        // R36：default_settings_profile.json 的 bottom_bar_floating=false 同样是外壳默认值。
        assertFalse(appearance.bottomBarFloating)
        assertFalse(appearance.bottomBarBlurEnabled)
        kotlin.test.assertEquals(0, appearance.bottomBarLabelMode)
    }

    @Test
    fun bottomBarBackdropCapturesGlobalWallpaperBeforeNavDisplayContent() {
        val source = SourceTextAssertions.read(APP_NAVIGATION)
        // 内容层（hazeSource）是底栏模糊/折射的唯一来源层：全局壁纸与 NavDisplay 都在它内部。
        val contentLayer = SourceTextAssertions.slice(
            source,
            "// ===== 内容层 (hazeSource) =====",
            "} // End of Content Box",
        )

        val wallpaperIndex = contentLayer.indexOf("DepthSyncedGlobalHomeWallpaperBackdrop(")
        val navDisplayIndex = contentLayer.indexOf("BiliPaiNavDisplayHost(")

        assertTrue(
            wallpaperIndex >= 0,
            "Global wallpaper must stay inside the bottom-bar backdrop source layer",
        )
        assertTrue(
            navDisplayIndex > wallpaperIndex,
            "Navigation content must be recorded after the wallpaper so the dock captures both",
        )
        assertTrue(contentLayer.contains("depthProgressProvider"))
        assertTrue(contentLayer.contains("videoCardTransitionClock.depthProgress()"))
        assertTrue(contentLayer.contains("sourceBoundsProvider"))
        assertTrue(contentLayer.contains("navigation3SourceMetadata.sourceBounds"))
        assertFalse(contentLayer.contains("onVideoCardDepthFrame"))
        // 模糊源的挂载条件必须同时要求：导航允许记录、底栏模糊开启、haze 状态存在。
        SourceTextAssertions.assertContains(
            contentLayer,
            "if (navigationBackdropCaptureEnabled && isBottomBarBlurEnabled && mainHazeState != null &&",
        )
        assertTrue(contentLayer.contains("Modifier.hazeSourceCompat(mainHazeState)"))
        assertTrue(source.contains("mainHostTabRoute = currentBottomNavItem.route"))
        assertTrue(source.contains("LocalWallpaperPalette provides"))
        assertTrue(source.contains("WallpaperPaletteStore.loadWallpaperPalette("))
    }

    @Test
    fun appNavigationPassesSkinDecorationAsReadOnlyBottomBarInput() {
        val source = SourceTextAssertions.read(APP_NAVIGATION)

        assertTrue(source.contains("val uiSkinState by rememberUiSkinState(context)"))
        assertTrue(source.contains("val bottomBarUiSkinDecoration = rememberBottomBarUiSkinDecoration(uiSkinState)"))
        assertTrue(source.contains("uiSkinDecoration = bottomBarUiSkinDecoration"))
        assertFalse(source.contains("uiSkinState.copy("))
        assertFalse(source.contains("bottomBarLiquidGlassPreset = uiSkin"))
        assertFalse(source.contains("isBottomBarLiquidGlassEnabled = uiSkin"))
    }

    @Test
    fun appNavigationUsesNeutralBottomBarPolicyWithoutReadingStyleLocals() {
        val source = SourceTextAssertions.read(APP_NAVIGATION)

        assertTrue(source.contains("rememberAppBottomBarContentPadding("))
        assertFalse(source.contains("LocalUiPreset"))
        assertFalse(source.contains("LocalAndroidNativeVariant"))
        assertFalse(source.contains("UiPreset"))
        assertFalse(source.contains("AndroidNativeVariant"))
    }

    @Test
    fun appNavigationProvidesGlobalSharedTransitionSwitch() {
        val navigationSource = SourceTextAssertions.read(APP_NAVIGATION)
        val settingsTransitionSource = SourceTextAssertions.read(SETTINGS_CONTAINER_TRANSITION)
        val navHostSource = SourceTextAssertions.read(NAV_DISPLAY_HOST)
        val activitySource = SourceTextAssertions.read(MAIN_ACTIVITY)

        // 全局共享转场开关已由 SharedTransitionProvider 迁到 SettingsSharedTransitionLayout(enabled=…)，
        // 与设置容器 morph、视频卡片兜底容器共用同一 SharedTransitionLayout 槽位。
        assertTrue(
            navigationSource.contains(
                "SettingsSharedTransitionLayout(enabled = settingsSharedLayoutEnabled)"
            )
        )
        assertTrue(navigationSource.contains("val settingsSharedLayoutEnabled = !systemReduceMotion &&"))
        assertTrue(navigationSource.contains("cardTransitionEnabled && !systemReduceMotion"))
        assertTrue(
            navigationSource.contains(
                "VideoCardTransitionVisualTimeline.REDUCED_MOTION_DURATION_MILLIS"
            )
        )
        assertTrue(
            settingsTransitionSource.contains("internal fun SettingsSharedTransitionLayout(enabled: Boolean"),
            "The global shared transition switch must live in the settings container layout",
        )
        assertTrue(
            settingsTransitionSource.contains(
                "LocalSettingsContainerSharedScope provides if (enabled) this else null"
            )
        )
        // 卡片读取的全局开关仍由导航宿主提供，来源页与目标页必须看到同一个值。
        assertTrue(navHostSource.contains("LocalSharedTransitionEnabled provides videoCardTransitionEnabled"))
        // 旧的 SharedTransitionProvider 已无调用方（死代码，等下一轮清理 src/main 时删除）。
        val providerCallers = productionKotlinSources()
            .mapNotNull { (path, text) ->
                val calls = PROVIDER_CALL.findAll(text).count()
                val declarations = PROVIDER_DECLARATION.findAll(text).count()
                if (calls > declarations) path else null
            }
        assertTrue(
            providerCallers.isEmpty(),
            "Global shared transition must stay on SettingsSharedTransitionLayout: $providerCallers",
        )
        assertFalse(activitySource.contains("SharedTransitionProvider"))
    }

    @Test
    fun appNavigationReadsVideoTransitionRealtimeBlurSetting() {
        val source = SourceTextAssertions.read(APP_NAVIGATION)

        assertTrue(source.contains("videoTransitionRealtimeBlurEnabled"))
        assertTrue(source.contains("realtimeBlurEnabledProvider"))
        assertFalse(source.contains("video_source_background_blur"))
        assertFalse(source.contains("RenderEffect.createBlurEffect"))
    }

    @Test
    fun tabletSidebarReservesSpaceWithoutCoveringVideoCards() {
        val source = SourceTextAssertions.read(APP_NAVIGATION)
        val sidebarSlot = SourceTextAssertions.slice(
            source,
            "val renderSideBar: @Composable () -> Unit = {",
            "Row(modifier = Modifier.fillMaxSize()) {",
        )
        val navigationRow = SourceTextAssertions.slice(
            source,
            "Row(modifier = Modifier.fillMaxSize()) {",
            "} // End of navigation content row",
        )

        assertTrue(sidebarSlot.contains("AnimatedVisibility("))
        assertTrue(sidebarSlot.contains("FrostedSideBar("))
        // 侧栏在 Row 内独占一格，不得以悬浮层压在内容/视频卡上。
        assertFalse(sidebarSlot.contains(".align(Alignment.CenterStart)"))
        assertFalse(sidebarSlot.contains(".zIndex("))
        // 内容行里唯一的 zIndex 属于伴随分栏分隔线（它必须压在视频层之上）。
        val dividerStart = navigationRow.indexOf("CompanionPaneDivider(")
        assertTrue(dividerStart >= 0, "Companion pane divider must stay inside the navigation content row")
        val zIndexCalls = Z_INDEX.findAll(navigationRow).map { match -> match.range.first }.toList()
        assertTrue(zIndexCalls.isNotEmpty(), "The companion pane divider still needs to sit above the video layer")
        zIndexCalls.forEach { offset ->
            assertTrue(
                offset > dividerStart,
                "Only the companion pane divider may elevate itself above the video cards",
            )
        }
    }

    @Test
    fun appNavigationKeepsFlyingEntryAsTheOnlyTransitionPixelOwner() {
        val source = SourceTextAssertions.read(APP_NAVIGATION)
        val navHostSource = SourceTextAssertions.read(NAV_DISPLAY_HOST)
        val navHostCall = navHostCallArguments()

        assertFalse(source.contains("getVideoTransitionLiveReturnPreviewEnabled"))
        assertFalse(source.contains("videoTransitionLiveReturnPreviewEnabled"))
        assertTrue(navHostCall.contains("preferWholeCardReturn = false"))
        assertTrue(navHostSource.contains("preferWholeCardReturnProvider"))
        assertTrue(navHostSource.contains("preferWholeCardReturn: Boolean = false"))
    }

    @Test
    fun transitionRealtimeBlurDoesNotDependOnRemovedBackgroundScaleSetting() {
        val source = SourceTextAssertions.read(APP_NAVIGATION)
        val navHostSource = SourceTextAssertions.read(NAV_DISPLAY_HOST)
        val navHostCall = navHostCallArguments()

        // 实时模糊只由设置开关驱动；旧的「背景下沉/深度特效」参数已删除。
        assertTrue(
            navHostCall.contains(
                "videoTransitionRealtimeBlurEnabled = videoTransitionRealtimeBlurEnabled"
            )
        )
        assertFalse(navHostCall.contains("videoCardBackgroundSinkEnabled"))
        assertFalse(navHostSource.contains("isBackgroundSinkEnabledProvider ="))
        assertFalse(navHostSource.contains("videoCardBackgroundSinkEnabled"))
        assertTrue(navHostSource.contains("videoTransitionRealtimeBlurEnabled: Boolean = false"))
        assertFalse(navHostSource.contains("videoCardDepthEffectEnabled"))
    }

    @Test
    fun appNavigationAppearanceDoesNotExposeRemovedBackPreviewState() {
        val source = SourceTextAssertions.read(APP_NAVIGATION_APPEARANCE_POLICY)

        assertFalse(source.contains("Predictive" + "BackAnimationStyle"))
        assertFalse(source.contains("predictive" + "BackAnimationStyle"))
    }

    /** `BiliPaiNavDisplayHost(...)` 的具名实参：从调用到 tail lambda 之前。 */
    private fun navHostCallArguments(): String = SourceTextAssertions.slice(
        SourceTextAssertions.read(APP_NAVIGATION),
        "BiliPaiNavDisplayHost(",
        ") { key ->",
    )

    private fun bundledDefaultSettings(): String =
        SourceTextAssertions.read(DEFAULT_SETTINGS_PROFILE)

    private fun productionKotlinSources(): List<Pair<String, String>> {
        val root = SourceTextAssertions.file("app/src/main/java")
        return root.walkTopDown()
            .filter { file -> file.isFile && file.extension == "kt" }
            .map { file ->
                file.relativeTo(root).invariantSeparatorsPath to file.readText()
            }
            .toList()
    }

    private companion object {
        const val APP_NAVIGATION =
            "app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt"
        const val APP_NAVIGATION_APPEARANCE_POLICY =
            "app/src/main/java/com/android/purebilibili/navigation/AppNavigationAppearancePolicy.kt"
        const val NAV_DISPLAY_HOST =
            "app/src/main/java/com/android/purebilibili/navigation3/BiliPaiNavDisplayHost.kt"
        const val SETTINGS_CONTAINER_TRANSITION =
            "app/src/main/java/com/android/purebilibili/navigation3/SettingsSharedContainerTransition.kt"
        const val MAIN_ACTIVITY =
            "app/src/main/java/com/android/purebilibili/MainActivity.kt"
        const val DEFAULT_SETTINGS_PROFILE =
            "app/src/main/assets/default_settings_profile.json"

        val Z_INDEX = Regex("""\.zIndex\(""")
        val PROVIDER_CALL = Regex("""SharedTransitionProvider\(""")
        val PROVIDER_DECLARATION = Regex("""fun SharedTransitionProvider\(""")
    }
}