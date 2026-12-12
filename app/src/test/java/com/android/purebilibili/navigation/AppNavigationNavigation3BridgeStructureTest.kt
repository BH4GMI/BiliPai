package com.android.purebilibili.navigation

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 结构守护：NavDisplay 单一主链、导航键→内容角色分发与视频卡片返回会话的接线点。
 *
 * 取样一律锚定真实的函数边界（`fun Render*EntryContent(` 之间）或稳定的调用锚点，
 * 不再按「when 分支内联代码」做行内切片；标记缺失会由 SourceTextAssertions.slice 直接失败，
 * 避免切片退化成整文件而让断言静默失去意义。
 */
class AppNavigationNavigation3BridgeStructureTest {

    private fun appNavigationSource(): String = SourceTextAssertions.read(APP_NAVIGATION)

    /** 局部 Composable 的函数体：从声明到下一个局部 Composable 声明。 */
    private fun entryContentBody(entry: String, nextEntry: String): String =
        SourceTextAssertions.slice(appNavigationSource(), "fun $entry(", "fun $nextEntry(")

    private fun videoDetailEntryBody(): String =
        entryContentBody("RenderVideoDetailEntryContent", "RenderVideoDetailCompanionEntryContent")

    private fun navHostCall(): String = SourceTextAssertions.slice(
        appNavigationSource(),
        "BiliPaiNavDisplayHost(",
        ") { key ->",
    )

    private fun secondaryDestinationSource(): String = SourceTextAssertions.read(SECONDARY_DESTINATIONS)

    @Test
    fun appNavigationMirrorsLegacyBackStackIntoNavigation3Keys() {
        val source = appNavigationSource()

        assertTrue(source.contains("navigation3BackStack"))
        assertTrue(source.contains("pushBiliPaiNavKey"))
        assertTrue(source.contains("popBiliPaiNavKey"))
        assertTrue(source.contains("legacyRouteToBiliPaiNavKey"))
    }

    @Test
    fun videoReturnRouteLayerUsesNavigation3MotionDecision() {
        val source = navigation3Source()

        assertTrue(source.contains("resolveBiliPaiNavMotionDecision"))
        assertTrue(source.contains("BiliPaiNavRouteTransition.NO_OP_SHARED_ELEMENT"))
        assertTrue(source.contains("resolveBiliPaiBackGestureDecision"))
    }

    @Test
    fun appNavigationMirrorsReturnStateIntoNavigation3SessionBeforeLegacyFallback() {
        val source = appNavigationSource()

        assertTrue(source.contains("BiliPaiReturnSessionState"))
        assertTrue(source.contains("navigation3ReturnSession"))
        assertTrue(source.contains("resolveBiliPaiNavSourceMetadata"))
        assertTrue(source.contains("captureVideoCardTransitionSession("))
        assertTrue(source.contains("navigation3ReturnSession.transitionSession"))
        assertTrue(source.contains("?.hasUsableSourceGeometry"))
        assertFalse(source.contains("cardKey = CardPositionManager.lastClickedVideoSourceKey"))
        assertFalse(source.contains("sessionKey = navigation3ReturnSession.lastVideoSourceKey"))
        assertTrue(source.contains("matchedVisibleCardRoute"))
        assertTrue(source.contains("navigation3ReturnSession.markReturning"))
        assertTrue(source.contains("navigation3ReturnSession.isQuickReturnFromDetail"))
        assertFalse(source.contains("isQuickReturnFromDetail = CardPositionManager.isQuickReturnFromDetail"))
    }

    @Test
    fun sharedElementDisabledStillMarksVideoReturnState() {
        val source = appNavigationSource()
        val backMarker = SourceTextAssertions.slice(
            source,
            "fun markNavigation3VideoReturnBeforeBackAction",
            "val performSystemBackAction",
        )
        val videoDetail = videoDetailEntryBody()

        SourceTextAssertions.assertNotContains(backMarker, "if (!cardTransitionEnabled) return")
        SourceTextAssertions.assertContains(videoDetail, "onMarkReturningFromDetail = {")
        SourceTextAssertions.assertNotContains(
            videoDetail,
            "onMarkReturningFromDetail = { if (cardTransitionEnabled)",
        )
        SourceTextAssertions.assertNotContains(videoDetail, "onBack = { if (cardTransitionEnabled)")
        SourceTextAssertions.assertNotContains(videoDetail, "onHomeClick = { if (cardTransitionEnabled)")
    }

    @Test
    fun videoDetailTopBackUsesNavDisplayProgrammaticBackCoordinator() {
        val source = appNavigationSource()
        val videoDetail = videoDetailEntryBody()
        val onBackBlock = videoDetail
            .substringAfter("onBack = {")
            .substringBefore("onHomeClick = {")

        assertTrue(onBackBlock.contains("navigation3ProgrammaticBackDispatcher.dispatch()"))
        assertTrue(onBackBlock.contains("performSystemBackAction()"))
        assertFalse(onBackBlock.contains("popVideoDetailWithSharedReturnState("))
        assertTrue(
            source.contains(
                "programmaticBackDispatcher = navigation3ProgrammaticBackDispatcher"
            )
        )
    }

    @Test
    fun videoDetailHomeClickUsesPopToRootSoHorizontalReturnTransitionPlays() {
        val videoDetail = videoDetailEntryBody()
        val onHomeClickBlock = videoDetail
            .substringAfter("onHomeClick = {")
            .substringBefore("onNavigateToAudioMode")

        // 必须走 pop 路径才能触发 popTransitionSpec → 方向化横向过渡。
        assertTrue(onHomeClickBlock.contains("popBiliPaiNavKeyToRoot(navigation3BackStack)"))
        // 先把底栏页静默切到 HOME，再 pop，动画起点与落点一致。
        assertTrue(onHomeClickBlock.contains("switchMainBottomPagerPage("))
        // 不再用 push 把 Home 叠到栈顶；避免 fade 兜底以及栈泄漏。
        assertFalse(onHomeClickBlock.contains("pushNavigation3Route(ScreenRoutes.Home.route)"))
    }

    @Test
    fun videoDetailRelatedVideoClickUsesParentDetailRouteForSharedElementPairing() {
        val videoDetail = videoDetailEntryBody()
        val onVideoClickBlock = videoDetail
            .substringAfter("onVideoClick = { vid, options ->")

        assertTrue(onVideoClickBlock.contains("sourceRoute = \"video/${'$'}{videoKey.bvid}\""))
    }

    @Test
    fun portraitRedirectsResolveBeforeReservingNavigationDebounce() {
        val videoNavigation = SourceTextAssertions.slice(
            appNavigationSource(),
            "fun navigateToVideoRouteInNavigation3(",
            "fun navigateToVideoInNavigation3Impl(",
        )
        val debounceIndex = videoNavigation.indexOf(
            "if (!fromExternalLink && !canNavigate(false)) return"
        )

        assertTrue(debounceIndex >= 0, "Navigation debounce must stay reserved in the route entry")
        val portraitIndex = videoNavigation.indexOf("navigateToPortraitStoryInNavigation3(")
        assertTrue(portraitIndex >= 0, "Portrait-story delegation must stay in the route entry")
        assertTrue(debounceIndex > portraitIndex)
        // 竖屏方向解析（缓存标记 + 竖屏直达种子）必须全部早于防抖占位；记号缺失要显式失败。
        val verticalResolutionIndex = videoNavigation.indexOf("getCachedVerticalFlag(")
        assertTrue(
            verticalResolutionIndex >= 0,
            "Portrait/vertical resolution must stay in the route entry",
        )
        assertTrue(debounceIndex > verticalResolutionIndex)
        val pushIndex = videoNavigation.indexOf("latestPushNavigation3WithSource.value(")
        assertTrue(pushIndex >= 0, "Route entry must commit through the shared push helper")
        assertTrue(debounceIndex < pushIndex)
        assertTrue(videoNavigation.contains("parsedKey.copy("))
    }

    @Test
    fun videoCardOpeningIsPrearmedBeforeTheDetailDestinationMounts() {
        val host = SourceTextAssertions.read(NAV_DISPLAY_HOST)
        val navHostCall = navHostCall()
        val openEffect = SourceTextAssertions.slice(
            host,
            "openedCardDestination ->",
            "returnedFromCardDestination ->",
        )

        // 点击会话的来源路由随 sourceMetadata 进入宿主，宿主在栈变化那一帧预热开场姿态。
        SourceTextAssertions.assertContains(navHostCall, "videoCardClock = videoCardTransitionClock")
        SourceTextAssertions.assertContains(navHostCall, "sourceMetadata = navigation3SourceMetadata")
        SourceTextAssertions.assertContains(
            openEffect,
            "videoCardClock.beginOpeningIfNeeded(sourceMetadata.sourceRoute)",
        )
        SourceTextAssertions.assertContains(
            host,
            "val openedCardDestination = isCardMorphDestinationNavKey(currentKey) &&",
        )
    }

    @Test
    fun immediateVideoDetailBackTargetKeepsLoadedPreviewContent() {
        val videoDetail = videoDetailEntryBody()

        SourceTextAssertions.assertContains(videoDetail, "keepLoadedContentForBackPreview =")
        // 「上一页就是本视频」是保留已加载内容（返回预览不重拉）的唯一条件。
        SourceTextAssertions.assertContains(
            videoDetail,
            "val isImmediateVideoBackPreview = navigation3BackStack.getOrNull( " +
                "navigation3BackStack.lastIndex - 1 ) == videoKey",
        )
        SourceTextAssertions.assertContains(
            videoDetail,
            "keepLoadedContentForBackPreview = isImmediateVideoBackPreview",
        )
    }

    @Test
    fun videoBackCancellationRestoresOnlyTheCurrentVideoPlayerSurface() {
        val source = appNavigationSource()
        val navHostCall = navHostCall()

        SourceTextAssertions.assertContains(navHostCall, "onCancelVideoCardGesture = {")
        SourceTextAssertions.assertContains(
            navHostCall,
            "shouldRecoverVideoPlayerAfterBackCancellation(",
        )
        SourceTextAssertions.assertContains(
            navHostCall,
            "predictiveBackCancelRecovery = cancelledRoute to (predictiveBackCancelRecovery.second + 1)",
        )
        SourceTextAssertions.assertContains(
            source,
            "predictiveBackCancelRecoveryGeneration =",
        )
        SourceTextAssertions.assertContains(source, "shouldBindVideoDetailBackPreviewPlayer(")
    }

    @Test
    fun videoBackPreviewActivatesTargetPlaybackOnlyThroughTheExplicitBindPolicy() {
        val videoDetail = videoDetailEntryBody()

        assertTrue(videoDetail.contains("val videoDetailPlaybackSessionActive ="))
        assertTrue(videoDetail.contains("isVisible = videoDetailPlaybackSessionActive &&"))
        assertTrue(videoDetail.contains("isPlaybackSessionActive = videoDetailPlaybackSessionActive"))
        assertTrue(videoDetail.contains("bindLivePlayerForBackPreview = bindVideoBackPreviewPlayer"))
        assertTrue(videoDetail.contains("activateBackPreviewPlayback ="))
        assertTrue(videoDetail.contains("activateVideoBackPreviewPlayback"))
        assertTrue(videoDetail.contains("navigation3ReturnSession.isReturningFromDetail"))
        assertFalse(videoDetail.contains("isVisible = true"))
    }

    @Test
    fun homeVideoUsesComposeCardShellContainerTransformWithoutNativeBackgroundPreview() {
        val source = appNavigationSource()
        val videoDetail = videoDetailEntryBody()
        val homeVideoClickBlock = SourceTextAssertions.slice(
            source,
            "fun navigateToHomeVideoInNavigation3(request: HomeVideoClickRequest)",
            "val navigation3SourceMetadata = if (sharedVideoCardTransitionEnabled)",
        )
        val navHostCall = navHostCall()

        assertFalse(source.contains("fun shouldUseNativeVideoBackgroundReturnEffect("))
        assertFalse(source.contains("LocalNativeVideoCardTransitionController.current"))
        assertFalse(source.contains("NativeVideoCardTransitionOpenRequest"))
        assertFalse(source.contains("NativeVideoCardTransitionCloseRequest"))
        assertFalse(homeVideoClickBlock.contains("startOpen("))
        assertFalse(source.contains("&&\n                            !intent.isVerticalVideo"))
        assertFalse(videoDetail.contains("!shouldUseNativeVideoCardTransition(videoKey)"))
        assertFalse(videoDetail.contains("!shouldUseNativeVideoBackgroundReturnEffect(videoKey)"))
        assertTrue(videoDetail.contains("transitionEnabled = shouldEnableVideoDetailSharedTransition("))
        assertTrue(videoDetail.contains("shouldEnableVideoDetailSharedTransition("))
        assertTrue(videoDetail.contains("sourceRouteForSharedElement = videoKey.sourceRoute"))
        assertFalse(videoDetail.contains("nativeVideoBackPreviewVideoKey == videoKey.bvid"))
        assertFalse(videoDetail.contains("hideVideoDetailForNativeBackPreview"))
        assertFalse(source.contains("previewNativeVideoBackProgress("))
        assertFalse(source.contains("nativeVideoBackPreviewVideoKey"))
        assertFalse(navHostCall.contains("onNativeVideoBackProgress = ::previewNativeVideoBackProgress"))
    }

    @Test
    fun inlinePartitionVideoClickKeepsPartitionAsVideoSourceRoute() {
        val homeEntry = entryContentBody("RenderHomeEntryContent", "RenderListenVideoEntryContent")
        val partitionVideoClickBlock = homeEntry
            .substringAfter("onPartitionVideoClick = { video ->")
            .substringBefore("onLiveClick = {")

        assertTrue(partitionVideoClickBlock.contains("sourceRoute = ScreenRoutes.Partition.route"))
    }

    @Test
    fun favoriteVideoClickKeepsFavoriteAsVideoSourceRoute() {
        val favoriteEntry = entryContentBody("RenderFavoriteEntryContent", "RenderLikedVideosEntryContent")
        val videoClickBlock = favoriteEntry
            .substringAfter("onVideoClick = { bvid, cid, cover, isVertical ->")
            .substringBefore("onFavoriteFolderClick =")

        assertTrue(videoClickBlock.contains("sourceRoute = ScreenRoutes.Favorite.route"))
    }

    @Test
    fun seasonSeriesVideosUseMatchingSharedElementSourceRoute() {
        val detailBranch = entryContentBody(
            "RenderSeasonSeriesDetailEntryContent",
            "RenderNativeMusicEntryContent",
        )

        assertTrue(detailBranch.contains("val seasonSeriesSourceRoute ="))
        SourceTextAssertions.assertContains(
            detailBranch,
            "LocalVideoCardSharedElementSourceRoute provides seasonSeriesSourceRoute",
        )
        assertTrue(detailBranch.contains("sourceRoute = seasonSeriesSourceRoute"))
    }

    @Test
    fun dynamicDetailProvidesVideoCardSourceRouteForSharedElementReturn() {
        val dynamicEntry = entryContentBody(
            "RenderDynamicDetailEntryContent",
            "RenderArticleCollectionEntryContent",
        )
        val dynamicDestination = SourceTextAssertions.slice(
            appNavigationSource(),
            "fun RenderDynamicDestination(",
            "fun RenderSpaceDestination(",
        )

        // 入口只做分发，来源路由由 Dynamic 目的地的 CompositionLocal 提供给卡片。
        SourceTextAssertions.assertContains(
            dynamicEntry,
            "RenderDynamicDestination(key as BiliPaiNavKey.DynamicDetail)",
        )
        SourceTextAssertions.assertContains(
            dynamicDestination,
            "LocalVideoCardSharedElementSourceRoute provides dynamicKey.toLegacyRoute()",
        )
        assertTrue(dynamicDestination.contains("DynamicDetailScreen("))
    }

    @Test
    fun categoryPassesVideoReturnStateToSuppressCardEnterAnimation() {
        val categoryBranch = SourceTextAssertions.slice(
            secondaryDestinationSource(),
            "BiliPaiNavEntryContentRole.CATEGORY ->",
            "BiliPaiNavEntryContentRole.BANGUMI ->",
        )

        assertTrue(
            categoryBranch.contains(
                "isReturningFromVideoDetail = returnSession.isReturningFromDetail"
            )
        )
        assertTrue(categoryBranch.contains("isQuickReturningFromVideoDetail ="))
        assertTrue(categoryBranch.contains("returnSession.isQuickReturnFromDetail"))
    }

    @Test
    fun searchPassesVideoReturnStateToSuppressCardEnterAnimation() {
        val searchEntry = entryContentBody("RenderSearchEntryContent", "RenderSearchTrendingEntryContent")

        assertTrue(
            searchEntry.contains(
                "isReturningFromVideoDetail = navigation3ReturnSession.isReturningFromDetail"
            )
        )
        assertTrue(searchEntry.contains("isQuickReturningFromVideoDetail ="))
        assertTrue(searchEntry.contains("navigation3ReturnSession.isQuickReturnFromDetail"))
        assertTrue(searchEntry.contains("onVideoDetailReturnAnimationConsumed ="))
        assertTrue(searchEntry.contains("sourceRoute = ScreenRoutes.Search.route"))
    }

    @Test
    fun categoryCardsReceiveVideoReturnStateToSuppressEnterAnimation() {
        val source = SourceTextAssertions.read(CATEGORY_SCREEN)

        assertTrue(source.contains("isReturningFromVideoDetail: Boolean = false"))
        assertTrue(source.contains("isQuickReturningFromVideoDetail: Boolean = false"))
        assertTrue(source.contains("isReturningFromVideoDetail = isReturningFromVideoDetail"))
        assertTrue(source.contains("isQuickReturningFromVideoDetail = isQuickReturningFromVideoDetail"))
    }

    @Test
    fun appNavigationUsesUnifiedBackGestureDecision() {
        val source = appNavigationSource()

        val decisionIndex = source.indexOf("val backGestureDecision = remember(")
        val handlerIndex = source.indexOf("MainHostTabBackHandler(")

        assertTrue(decisionIndex >= 0)
        assertTrue(handlerIndex > decisionIndex)
        assertTrue(source.contains("resolveBiliPaiBackGestureDecision("))
        assertTrue(source.contains("shouldInterceptTabBack = backGestureDecision.interceptSystemBack"))
        assertTrue(source.contains("sourceMetadata = navigation3SourceMetadata"))
        assertFalse(source.contains("shouldUseClassicBackForVideoSharedElementReturn("))
        assertFalse(source.contains("shouldInterceptVideoSharedElementReturn ||"))
    }

    @Test
    fun appNavigationDoesNotOwnRemovedBackPreviewProgressState() {
        val source = appNavigationSource()

        assertFalse(source.contains("navigation3PredictiveBackGestureState"))
        assertFalse(source.contains("onPredictiveBackGestureChange"))
        assertFalse(source.contains("video" + "PredictiveReturnToCardEnabled"))
        assertFalse(source.contains("video" + "PredictiveReturnSourceBounds"))
        assertFalse(source.contains("shouldEnableVideo" + "PredictiveReturnToCard"))
        assertTrue(source.contains("isQuickReturnFromDetail = navigation3ReturnSession.isQuickReturnFromDetail"))
        assertTrue(source.contains("BiliPaiPredictiveBackAnimationStyle.fromStorageValue("))
        assertTrue(source.contains("appNavigationSettings.predictiveBackAnimationStyle"))
        assertFalse(source.contains("shouldUseClassicBackHandler"))
    }

    @Test
    fun cardPositionManagerKeepsOnlyGeometryFallbackState() {
        val source = productionSourceExceptCardPositionManager()

        assertFalse(source.contains("CardPositionManager.isReturningFromDetail"))
        assertFalse(source.contains("CardPositionManager.isQuickReturnFromDetail"))
        assertFalse(source.contains("CardPositionManager.lastVideoSourceRoute"))
        assertFalse(source.contains("CardPositionManager.shouldLimitSharedElementsForQuickReturn()"))
        assertFalse(source.contains("CardPositionManager.markReturning()"))
        assertFalse(source.contains("CardPositionManager.clearReturning()"))
        assertFalse(source.contains("CardPositionManager.recordVideoSourceRoute("))
    }

    @Test
    fun appNavigationUsesNavDisplayAsSingleMainChain() {
        val source = appNavigationSource()
        val buildFile = appBuildGradleSource()
        val contentRoleSource = SourceTextAssertions.read(CONTENT_ROLE_POLICY)
        // 内容角色枚举是唯一真源：新增角色若忘记在 when 里分发会立刻在这里失败。
        val declaredRoles = Regex("""^ {4}([A-Z][A-Z0-9_]*),?$""", RegexOption.MULTILINE)
            .findAll(contentRoleSource)
            .map { it.groupValues[1] }
            .toSet()
        val renderWhen = SourceTextAssertions.slice(
            source,
            "val contentRole = resolveBiliPaiNavEntryContentRole(key)",
            "LaunchedEffect(companionVideoDetailKey",
        )
        val missingRoles = declaredRoles.filterNot { role ->
            renderWhen.contains("BiliPaiNavEntryContentRole.$role")
        }

        assertTrue(declaredRoles.size > 50, "Content role enum should stay the source of truth")
        assertTrue(missingRoles.isEmpty(), "RenderNavigationContent must route every role: $missingRoles")
        assertTrue(source.contains("BiliPaiNavDisplayHost("))
        assertTrue(renderWhen.contains("BiliPaiNavEntryContentRole.VIDEO_DETAIL ->"))
        assertTrue(source.contains("resolveBiliPaiNavEntryContentRole"))
        assertTrue(source.contains("SettingsSharedTransitionLayout(enabled = settingsSharedLayoutEnabled)"))
        SourceTextAssertions.assertContains(navHostCall(), "wrapInSharedTransitionLayout = false")
        assertTrue(source.contains("onBack = { performSystemBackAction() }"))
        assertFalse(source.contains("shouldUseBiliPaiNavDisplayMainChain()"))
        assertFalse(source.contains("DEFERRED_LEGACY_ROUTE"))
        assertFalse(source.contains("NavHost("))
        assertFalse(buildFile.contains("navigation-compose"))
    }

    @Test
    fun privacyProtectedNavigationUsesCentralAuthenticationGate() {
        val source = appNavigationSource()

        assertTrue(source.contains("SettingsManager.getPrivacyContentAuthenticationEnabled(context)"))
        assertTrue(source.contains("shouldRequirePrivacyAuthentication("))
        assertTrue(source.contains("privacyAuthenticationEnabled = privacyAuthenticationEnabled"))
        assertTrue(source.contains("onPrivacyAuthenticationRequired("))
        assertTrue(source.contains("pushNavigation3KeyDirect("))
        assertTrue(source.contains("PrivacyAuthenticationReason.OPEN_PRIVACY_CONTENT"))
    }

    @Test
    fun videoCardLaunchBottomBarUsesSimpleVisibilityOutsideBackdropSource() {
        val source = appNavigationSource()
        val bottomChrome = SourceTextAssertions.read(BOTTOM_CHROME)
        val sharedChrome = SourceTextAssertions.read(SHARED_LIQUID_CHROME)
        val mainHostBranch = SourceTextAssertions.slice(
            source,
            "BiliPaiNavEntryContentRole.MAIN_HOST -> {",
            "BiliPaiNavEntryContentRole.HOME ->",
        )
        val backdropContent = SourceTextAssertions.slice(
            source,
            "// ===== 内容层 (hazeSource) =====",
            "} // End of Content Box",
        )

        assertFalse(mainHostBranch.contains("VideoCardTransitionBackgroundRouteContent(bottomPagerNavKeyForItem(currentBottomNavItem))"))
        assertTrue(source.contains("val activeMainHostRoute = currentBottomNavItem.route"))
        assertFalse(source.contains("activeMainHostRoute = activeBottomTabRoute"))
        assertTrue(source.contains("val isVideoDetailDestination = isVideoDetailRoute(currentRoute)"))
        assertTrue(source.contains("val bottomBarMountRoute = resolveVideoCardTransitionChromeBottomBarRoute("))
        assertTrue(source.contains("activeRoute = bottomBarMountRoute"))
        val showBottomBarBlock = SourceTextAssertions.slice(
            source,
            "val showBottomBar = shouldShowBottomBarForNavigation(",
            "val finalBottomBarVisible",
        )
        assertTrue(showBottomBarBlock.contains("activeRoute = bottomBarMountRoute"))
        assertTrue(source.contains("shouldShowVideoCardTransitionSourceChrome("))
        assertTrue(source.contains("shouldDriveVideoCardTransitionChromeByProgress("))
        assertTrue(source.contains("isVideoCardTransitionBottomBarSource("))
        assertTrue(source.contains("sourceIsBottomBarDestination = sourceIsBottomBarDestination"))
        assertTrue(source.contains("resolveVideoCardTransitionChromeReveal("))
        assertTrue(source.contains("resolveVideoCardTransitionChromeReveal("))
        // chrome 折射 Modifier 随底栏 chrome 一起抽到 AppNavigationBottomChrome.kt。
        assertTrue(bottomChrome.contains("Modifier.videoCardTransitionChromeReveal("))
        assertTrue(bottomChrome.contains("resolveVideoCardTransitionChromeReveal(depthProgressProvider())"))
        assertTrue(source.contains("resolveVideoCardTransitionChromeBottomBarRoute("))
        assertTrue(source.contains("videoCardSourceChromeVisible"))
        assertTrue(source.contains("!isVideoDetailDestination"))
        assertTrue(source.contains("bottomBarMountGate ||"))
        assertTrue(source.contains("bottomBarVisibilityState.currentState ||"))
        assertTrue(source.contains("val sideBarRouteGate = shouldShowBottomBarForNavigation("))
        assertTrue(source.contains("windowSizeClass.shouldUseSideNavigation && sideBarMountGate"))
        assertTrue(source.contains("transitionSession?.hostOriginInRoot"))
        assertTrue(source.contains("hostOriginInRoot = navigationHostOriginInRoot"))
        assertTrue(source.contains("val bottomBarReservesSpace = bottomBarCanMount"))
        // 底栏 chrome 已抽到 AppNavigationBottomChrome.kt：显隐与折射都只由该文件持有。
        SourceTextAssertions.assertContains(bottomChrome, "visibleState = bottomBarVisibilityState")
        SourceTextAssertions.assertContains(bottomChrome, "BottomBarMatchedDockVisibility(")
        SourceTextAssertions.assertContains(bottomChrome, "edge = BottomBarMatchedDockEdge.BOTTOM")
        SourceTextAssertions.assertContains(bottomChrome, "miuixBackdrop = bottomBarBackdrop")
        SourceTextAssertions.assertNotContains(bottomChrome, "videoCardTransitionBackgroundEffect(")
        assertTrue(sharedChrome.contains("slideOutVertically("))
        assertTrue(sharedChrome.contains("scaleOut("))
        assertTrue(sharedChrome.contains("TransformOrigin(0.5f, 1f)"))
        assertFalse(source.contains("videoCardTransitionBackgroundProgress = videoCardTransitionBackgroundProgress"))
        assertFalse(source.contains("videoCardTransitionBackgroundPhaseState = videoCardTransitionBackgroundPhaseState"))
        // 底栏折射源由 bottomBarBackdropSource 提供，内容层不再挂 miuixBackdrop。
        SourceTextAssertions.assertNotContains(backdropContent, "miuixBackdrop = bottomBarBackdrop")
        assertTrue(backdropContent.contains("bottomBarBackdropSource?.modifier"))
        assertFalse(source.contains("RenderGlobalBottomBarOverlay()"))
        assertFalse(source.contains("miuixBackdrop = null"))
        assertFalse(source.contains("bottomBarVideoCardLaunchFeedback"))
        assertFalse(source.contains("videoCardLaunchFeedback"))
        assertFalse(source.contains("shouldPlayBottomBarVideoCardLaunchFeedback"))
    }

    @Test
    fun profileAndHistoryBottomBarReselectScrollToTop() {
        val source = appNavigationSource()
        assertTrue(source.contains("val historyScrollChannel"))
        assertTrue(source.contains("val profileScrollChannel"))
        assertTrue(source.contains("val liveScrollChannel"))
        assertTrue(source.contains("val watchLaterScrollChannel"))
        assertTrue(source.contains("BottomNavItem.HISTORY -> historyScrollChannel.trySend(Unit)"))
        assertTrue(source.contains("BottomNavItem.PROFILE -> profileScrollChannel.trySend(Unit)"))
        assertTrue(source.contains("BottomNavItem.LIVE -> liveScrollChannel.trySend(Unit)"))
        assertTrue(source.contains("BottomNavItem.WATCHLATER -> watchLaterScrollChannel.trySend(Unit)"))
        assertTrue(source.contains("scrollToTopChannel = historyScrollChannel"))
        assertTrue(source.contains("scrollToTopChannel = profileScrollChannel"))
        assertTrue(source.contains("scrollToTopChannel = liveScrollChannel"))
        assertTrue(source.contains("scrollToTopChannel = watchLaterScrollChannel"))
    }

    @Test
    fun navigationBackStackReplacementIsAtomicForNavDisplay() {
        val source = appNavigationSource()
        val replacement = SourceTextAssertions.slice(
            source,
            "fun replaceNavigation3BackStack(keys: List<BiliPaiNavKey>)",
            "val navigation3ProgrammaticBackDispatcher",
        )

        assertTrue(replacement.contains("Snapshot.withMutableSnapshot"))
        assertTrue(replacement.contains("navigation3BackStack.clear()"))
        assertTrue(replacement.contains("navigation3BackStack.addAll(replacementStack)"))
    }

    private fun appBuildGradleSource(): String = SourceTextAssertions.read(APP_BUILD_GRADLE)

    private fun productionSourceExceptCardPositionManager(): String {
        val root = SourceTextAssertions.file("app/src/main/java")

        return root
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name != "CardPositionManager.kt" }
            .joinToString(separator = "\n") { it.readText() }
    }

    private fun navigation3Source(): String {
        val root = SourceTextAssertions.file("app/src/main/java/com/android/purebilibili/navigation3")

        return root
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .joinToString(separator = "\n") { it.readText() }
    }

    private companion object {
        const val APP_NAVIGATION =
            "app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt"
        const val BOTTOM_CHROME =
            "app/src/main/java/com/android/purebilibili/navigation/AppNavigationBottomChrome.kt"
        const val SECONDARY_DESTINATIONS =
            "app/src/main/java/com/android/purebilibili/navigation/AppSecondaryNavigationDestinations.kt"
        const val NAV_DISPLAY_HOST =
            "app/src/main/java/com/android/purebilibili/navigation3/BiliPaiNavDisplayHost.kt"
        const val CONTENT_ROLE_POLICY =
            "app/src/main/java/com/android/purebilibili/navigation3/BiliPaiNavEntryContentPolicy.kt"
        const val CATEGORY_SCREEN =
            "app/src/main/java/com/android/purebilibili/feature/category/CategoryScreen.kt"
        const val SHARED_LIQUID_CHROME =
            "app/src/main/java/com/android/purebilibili/feature/home/components/BottomBarMatchedLiquidChrome.kt"
        const val APP_BUILD_GRADLE = "app/build.gradle.kts"
    }
}
