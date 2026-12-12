package com.android.purebilibili.feature.audio.screen

import com.android.purebilibili.testutil.SourceTextAssertions
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class MusicPlayerContentStructureTest {

    @Test
    fun `compact player exposes liquid play lyrics segmented control`() {
        val source = loadSource()
        val compactBranch = SourceTextAssertions.slice(
            source,
            "MusicPlayerLayout.COMPACT_PAGER ->",
            "MusicPlayerLayout.EXPANDED_SPLIT ->",
        )

        assertTrue(compactBranch.contains("BottomBarLiquidSegmentedControl("))
        assertTrue(compactBranch.contains("resolveMusicPlayerPageTabs()"))
        assertTrue(compactBranch.contains("onSelected = { page ->"))
        assertTrue(compactBranch.contains("animatePagerSelection(pagerState, page)"))
        assertTrue(compactBranch.contains("showBottomControls = false"))
        assertTrue(compactBranch.contains("playButtonSizeDp = 56"))
        assertTrue(compactBranch.contains("LyricsImmersiveProgress(state = displayState)"))
        assertTrue(compactBranch.contains("height = 48.dp"))
        assertTrue(compactBranch.contains("indicatorHeight = 36.dp"))
        assertTrue(compactBranch.contains("containerVerticalPadding = 6.dp"))
        assertTrue(compactBranch.contains("indicatorPositionProvider"))
        assertTrue(compactBranch.contains("pagerScope.launch"))
        assertTrue(compactBranch.contains("navigationBarsPadding()"))
        assertTrue(compactBranch.contains("miuixBackdrop = musicBackdrop"))
        assertTrue(compactBranch.contains("MUSIC_PLAYER_COMPACT_DOCK_BOTTOM_PADDING_DP"))
        assertTrue(!compactBranch.contains("visible = pagerState.currentPage != 1"))
        assertTrue(!compactBranch.contains("forceLiquidChrome = true"))
        assertTrue(!compactBranch.contains("containerColorOverride"))
        assertTrue(!compactBranch.contains("indicatorIdleSurfaceColorOverride"))
        assertTrue(compactBranch.contains("selectedTextColorOverride = AppContentColors.primaryText()"))
        assertTrue(compactBranch.contains("unselectedTextColorOverride = AppContentColors.primaryText()"))
    }

    @Test
    fun `compact landscape exposes transport below artwork`() {
        val source = loadSource()
        val compactLandscape = SourceTextAssertions.slice(
            source,
            "MusicPlayerLayout.COMPACT_LANDSCAPE ->",
            "MusicPlayerLayout.COMPACT_PAGER ->",
        )

        assertTrue(compactLandscape.contains("MusicArtwork("))
        assertTrue(compactLandscape.contains("MusicProgress("))
        assertTrue(compactLandscape.contains("MusicPlayPauseButton("))
        assertTrue(compactLandscape.contains("onPlayPause = onPlayPause"))
        assertTrue(compactLandscape.contains("progressSeekRevision += 1"))
        assertTrue(compactLandscape.contains("if (landscapeLyrics)"))
        assertTrue(compactLandscape.contains("val landscapeHeaderHeight = 48.dp"))
        assertTrue(compactLandscape.contains("contentAlignment = if (landscapeLyrics) {"))
        assertTrue(compactLandscape.contains("Alignment.TopCenter"))
        assertTrue(compactLandscape.contains("Alignment.Center"))
    }

    @Test
    fun `music backdrop records opaque page background before glass samples it`() {
        val source = loadSource()
        assertTrue(source.contains("val musicBackdrop = musicBackdropSource.backdrop"))
        assertTrue(source.contains(".then(musicBackdropSource.modifier)\n                    .background(pageBackground)"))
    }

    @Test
    fun `lyrics browsing pauses auto follow without seeking playback`() {
        val source = loadSource()
        SourceTextAssertions.requireMarker(source, "private fun LyricsPage(")
        val lyricsPage = source.substringAfter("private fun LyricsPage(")

        assertTrue(lyricsPage.contains("collectIsDraggedAsState()"))
        assertTrue(lyricsPage.contains("resolveLyricFocusScrollOffsetPx("))
        assertTrue(lyricsPage.contains("R.string.pm_aud_back_to_current_lyric"))
        assertTrue(!lyricsPage.contains("resolveDraggedLyricIndex("))
        assertTrue(!lyricsPage.contains("LYRIC_AUTO_FOLLOW_RESUME_DELAY_MS"))
        assertTrue(!lyricsPage.contains("scrollToItem(currentIndex, -160)"))
        assertTrue(!lyricsPage.contains("animateScrollToItem(currentIndex, -160)"))
        assertTrue(source.contains("progressSeekRevision"))
        assertTrue(lyricsPage.contains("LaunchedEffect(progressSeekRevision)"))
    }

    @Test
    fun `player uses bbplayer secondary transport and keeps actions in sheet`() {
        val source = loadSource()
        val menuSource = loadSource(
            "app/src/main/java/com/android/purebilibili/feature/audio/screen/MusicMoreMenuEntry.kt"
        )
        val playerPage = SourceTextAssertions.slice(
            source,
            "private fun PlayerPage(",
            "internal fun MusicArtwork(",
        )

        assertTrue(playerPage.contains("MusicSecondaryControls("))
        assertTrue(playerPage.contains("CircleShape"))
        assertTrue(playerPage.contains("shouldRotateMusicArtwork("))
        assertTrue(source.contains("rememberMusicArtworkRotationDegrees("))
        assertTrue(source.contains("playbackSpeed = state.playbackSpeed"))
        assertTrue(playerPage.contains("onLikeClick"))
        assertTrue(source.contains("MusicPlayerIcons.Shuffle"))
        assertTrue(source.contains("MusicPlayerIcons.Repeat"))
        assertTrue(source.contains("MusicPlayerIcons.Comments"))
        assertTrue(source.contains("MusicPlayerIcons.Queue"))
        assertTrue(source.contains("PlaybackIconButton("))
        assertTrue(source.contains("MusicWavySlider("))
        assertTrue(playerPage.contains("MusicVolumeSlider("))
        // Both progress and volume use the capsule wavy slider; the native/wavy switch helpers
        // are no longer routed from this screen.
        assertTrue(source.contains("wavy = false"))
        assertTrue(source.contains("capsuleStyle = true"))
        assertTrue(source.contains("resolveMusicPlayerChromeSpec("))
        assertTrue(source.contains("onShuffleEnabledChange"))
        assertTrue(playerPage.contains("playButtonSizeDp = if (compactLandscape) 56 else chromeSpec.playButtonSizeDp"))
        assertTrue(source.contains("showActions"))
        assertTrue(source.contains("R.string.pm_aud_player_actions"))
        // 菜单文案来自枚举 + 资源映射，不在页面里写死中文。
        assertTrue(menuSource.contains("DOWNLOAD(\"download\", \"缓存音频\", MusicMoreMenuGroup.TOOLS)"))
        assertTrue(menuSource.contains("MusicMoreMenuEntry.DOWNLOAD -> stringResource(R.string.w9u_music_menu_download)"))
        // 只有提供回调时才把下载入口加进菜单。
        assertTrue(source.contains("onDownloadClick?.let { add(MusicMoreMenuEntry.DOWNLOAD, action = it) }"))
        assertTrue(source.contains("onCollectionClick"))
        assertTrue(!source.contains("MusicPlayModeDock("))
        assertTrue(!source.contains("listOf(\"顺序播放\", \"随机播放\", \"单曲循环\", \"列表循环\")"))
    }

    @Test
    fun `artwork uses one reversible playback scale timeline`() {
        val source = loadSource()
        val artwork = SourceTextAssertions.slice(
            source,
            "internal fun MusicArtwork(",
            "private fun MusicProgress(",
        )

        assertTrue(artwork.contains("animateFloatAsState("))
        assertTrue(artwork.contains("APPLE_MUSIC_COVER_MOTION_STIFFNESS"))
        assertTrue(artwork.contains("resolveAppleMusicCoverShadowElevation(playbackProgress)"))
        assertTrue(artwork.contains("scaleX = artworkScale"))
        assertTrue(artwork.contains("scaleY = artworkScale"))
        assertTrue(artwork.contains("if (reduceMotion)"))
    }

    @Test
    fun `lyrics expose progress playback controls and immersive chrome`() {
        val source = loadSource()
        SourceTextAssertions.requireMarker(source, "private fun LyricsPage(")
        val lyricsPage = source.substringAfter("private fun LyricsPage(")
        val lyricsControls = SourceTextAssertions.slice(
            source,
            "private fun LyricsPrimaryControls(",
            "private fun formatLyricsOffset(",
        )
        val topBar = SourceTextAssertions.slice(
            source,
            "private fun MusicTopBar(",
            "private fun GlassIconButton(",
        )

        assertTrue(lyricsPage.contains("showProgress = !immersiveLyrics"))
        assertTrue(lyricsPage.contains("PlaybackControls("))
        assertTrue(lyricsPage.contains("AnimatedVisibility("))
        assertTrue(lyricsPage.contains("LyricsImmersiveProgress("))
        assertTrue(lyricsPage.contains("!immersiveLyrics"))
        assertTrue(lyricsPage.contains("R.string.pm_aud_lyrics_settings"))
        assertTrue(lyricsPage.contains("R.string.pm_aud_collapse"))
        assertTrue(lyricsPage.contains("onControlsVisibleChange(false)"))
        assertTrue(lyricsPage.contains("bottom = 260.dp"))
        assertTrue(lyricsPage.contains("R.string.pm_aud_lyrics_load_failed"))
        assertTrue(lyricsPage.contains("R.string.pm_aud_lyrics_not_found"))
        assertTrue(!lyricsControls.contains("AppSurfaceTokens.surfaceContainer()"))
        assertTrue(
            SourceTextAssertions.compact(lyricsControls).contains(
                "resolveMusicImmersivePanelColor( glassTintColor, MaterialTheme.colorScheme.surface, )"
            )
        )
        assertTrue(lyricsControls.contains("if (miuixBackdrop != null) Color.Transparent else panelColor"))
        assertTrue(lyricsControls.contains("val panelShape = AppShapes.borderedContainer(ContainerLevel.Card)"))
        assertTrue(lyricsControls.contains(".biliPaiFloatingDockShell("))
        assertTrue(lyricsControls.contains("color = Color.Transparent"))
        assertTrue(lyricsControls.contains("LocalMusicPlayerMaterial provides panelMaterial"))
        assertTrue(topBar.contains("rememberAppBackIcon()"))
        assertTrue(topBar.contains("MusicPlayerIcons.More"))
        assertTrue(!source.contains("BottomBarMatchedReusableLiquidDock("))
        assertTrue(!topBar.contains("?: Spacer"))
        assertTrue(!source.contains("private fun Modifier.musicGlassSurface("))
        assertTrue(!source.contains("bottomBarMatchedLiquidDockSurface("))
        assertTrue(!source.contains("blurRadius = 20.dp"))
    }

    @Test
    fun `lyrics settings expose quarter second offset correction and reset`() {
        val source = loadSource()
        val settings = SourceTextAssertions.slice(
            source,
            "private fun LyricsSettingsContent(",
            "private fun LyricLineContent(",
        )

        assertTrue(settings.contains("onLyricsOffsetChange(-250L)"))
        assertTrue(settings.contains("onLyricsOffsetChange(250L)"))
        assertTrue(settings.contains("onLyricsOffsetChange(-lyricsOffsetMs)"))
        assertTrue(settings.contains("formatLyricsOffset(lyricsOffsetMs)"))
    }

    @Test
    fun `lyrics ui style switches from more menu and supports karaoke fill`() {
        val source = loadSource()
        SourceTextAssertions.requireMarker(source, "private fun LyricsPage(")
        val lyricsPage = source.substringAfter("private fun LyricsPage(")

        assertTrue(source.contains("MusicMoreMenuEntry.LYRICS_STYLE"))
        assertTrue(source.contains("lyricsUiStyle.next()"))
        assertTrue(
            loadSource(MORE_MENU_PATH).contains("LYRICS_STYLE(\"lyrics_style\", \"歌词界面\""),
            "lyrics style menu entry must keep its user-facing label",
        )
        assertTrue(source.contains("SettingsManager.setMusicLyricsUiStyle"))
        assertTrue(lyricsPage.contains("lyricsUiStyle: SettingsManager.MusicLyricsUiStyle"))
        assertTrue(lyricsPage.contains("immersiveLyrics"))
        assertTrue(lyricsPage.contains("resolveMusicLyricFocusStyle("))
        assertTrue(lyricsPage.contains("LaunchedEffect(currentIndex, isAutoFollowPaused, reduceMotion, immersiveLyrics, pageActive)"))
        assertTrue(source.contains("appendKaraokeFill("))
        assertTrue(source.contains("resolveSpanHighlightProgress"))
        assertTrue(source.contains("resolveLineSweepProgress"))
        assertTrue(source.contains("resolveCharHighlightAlpha"))
    }

    @Test
    fun `glass controls reuse home search backdrop instead of shader background`() {
        val source = loadSource()
        SourceTextAssertions.requireMarker(source, "private fun GlassIconButton(")
        val topButtons = source.substringAfter("private fun GlassIconButton(")

        assertTrue(source.contains("MiuixBackdrop?"))
        assertTrue(source.contains("rememberChromeBackdropSource()"))
        assertTrue(source.contains(".then(musicBackdropSource.modifier)"))
        assertTrue(topButtons.contains(".biliPaiFloatingDockShell("))
        assertTrue(topButtons.contains("backdrop = miuixBackdrop"))
        assertTrue(topButtons.contains("enabled = glassEnabled"))
        assertTrue(topButtons.contains("blurEnabled = !glassEnabled"))
        assertTrue(topButtons.contains("liquidGlassTuning = liquidGlassTuning"))
        assertTrue(source.contains("homeSettings.liquidGlassProgress"))
        assertTrue(source.contains("homeSettings.liquidGlassAdvancedSettings"))
        assertTrue(source.contains("homeSettings.liquidGlassReadabilityMode"))
        assertTrue(!source.contains("BottomBarMatchedReusableLiquidDock("))
        assertTrue(!source.contains("biliPaiMiuixFloatingDockSurface("))
        assertTrue(!source.contains("liquidGlassBackground("))
        assertTrue(!source.contains("forceLiquidChrome = true"))
        assertTrue(!source.contains("containerColorOverride"))
        assertTrue(!source.contains("indicatorIdleSurfaceColorOverride"))
        assertTrue(source.contains("MusicGlassMaterialMode.FROSTED"))
        assertTrue(source.contains("LocalMusicPlayerMaterial provides musicMaterial"))
        assertTrue(source.contains("blurEnabled = !glassEnabled"))
    }

    @Test
    fun `queue exposes 3D cover flow view and switch`() {
        val source = loadSource()
        val coverFlowSource = loadSource("app/src/main/java/com/android/purebilibili/feature/audio/screen/Music3DCoverFlow.kt")

        assertTrue(source.contains("Music3DCoverFlow("))
        assertTrue(source.contains("R.string.pm_aud_cover_flow_3d"))
        assertTrue(coverFlowSource.contains("cameraDistance = (fittedCardSizeDp * 0.075f).coerceIn(8f, 14f) * density"))
        assertTrue(coverFlowSource.contains("rotationY = (visualPageOffset * -32f).coerceIn(-52f, 52f)"))
        assertTrue(coverFlowSource.contains("scaleY = -1f"))
        assertTrue(coverFlowSource.contains("BlendMode.DstIn"))
        assertTrue(coverFlowSource.contains("rememberSaveable { mutableStateOf(false) }"))
        assertTrue(coverFlowSource.contains("AppMotionTokens.emphasizedSpec<Float>()"))
        assertTrue(coverFlowSource.contains("if (reduceMotion) 0f else"))
        assertTrue(!source.contains("preview_p2"))
        assertTrue(!source.contains("(Remix)"))
    }

    private fun loadSource(
        path: String = "app/src/main/java/com/android/purebilibili/feature/audio/screen/MusicPlayerContent.kt"
    ): String {
        val normalizedPath = path.removePrefix("app/")
        return listOf(File(path), File(normalizedPath)).firstOrNull(File::exists)?.readText()
            ?: error("Cannot locate $path from ${File(".").absolutePath}")
    }

    private companion object {
        const val MORE_MENU_PATH =
            "app/src/main/java/com/android/purebilibili/feature/audio/screen/MusicMoreMenuEntry.kt"
    }
}
