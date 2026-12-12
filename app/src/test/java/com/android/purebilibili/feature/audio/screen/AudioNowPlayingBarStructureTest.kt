package com.android.purebilibili.feature.audio.screen

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AudioNowPlayingBarStructureTest {

    @Test
    fun nowPlayingBarUsesBottomBarCapsuleGlassAndCoverSpin() {
        val source = SourceTextAssertions.read(BAR_PATH)

        assertTrue(source.contains("resolveSharedBottomBarCapsuleShape()"))
        assertTrue(source.contains(".biliPaiFloatingDockShell("))
        assertTrue(source.contains("enabled = glassActive"))
        // Artwork rotation is owned by the outer player host; this bar only honours the pause flag.
        assertTrue(source.contains("pauseArtworkRotation: Boolean = false"))
        assertTrue(source.contains("!pauseArtworkRotation"))
        assertFalse(source.contains("rememberMusicArtworkRotationDegrees("))
        // The spin decision lives in the shared rotation policy; this bar only honours the flag.
        assertTrue(
            SourceTextAssertions.read(ROTATION_POLICY_PATH)
                .contains("internal fun shouldRotateMusicArtwork(")
        )
        assertTrue(source.contains("consumeNavigationBarsPadding"))
        assertTrue(source.contains("artistAvatarUrl"))
        assertTrue(source.contains("state.artistAvatarUrl"))
        assertTrue(source.contains("basicMarquee(iterations = Int.MAX_VALUE)"))
        assertTrue(source.contains("modifier = if (state.isPlaying && decorativeMotionAllowed)"))
        assertTrue(source.contains("overflow = TextOverflow.Clip"))
        assertTrue(source.contains("iconOnlyProgress: () -> Float"))
        assertTrue(source.contains("resolveAudioNowPlayingSupplementalProgress"))
        assertTrue(source.contains("AudioNowPlayingBarContentRow("))
        // 行高统一 64dp：与底栏导航行同高，percent=50 共享胶囊的圆角始终一致。
        // Row height comes from the shared metrics policy instead of a per-branch dp switch.
        assertTrue(source.contains("resolveAudioNowPlayingBarRowMetrics("))
        assertFalse(source.contains("if (dockHosted) 56.dp"))
        assertFalse(source.contains("if (primaryContentProgress > 0.001f)"))
        assertFalse(source.contains("if (supplementalContentProgress > 0.05f)"))
        assertFalse(source.contains("searchProgress >= 0.999f"))
        assertFalse(source.contains("dockMergeProgress > 0.5f"))
        assertFalse(source.contains("enabled = false"))
        assertFalse(source.contains("backdrop = null"))
        assertFalse(source.contains("ContainerLevel.Card"))
    }

    @Test
    fun appNavigationHostsNowPlayingBarBesideBottomBarBackdrop() {
        val bottomChrome = SourceTextAssertions.read(BOTTOM_CHROME_PATH)
        val dockBlock = SourceTextAssertions.sliceInclusive(
            bottomChrome,
            "if (driveBottomBarByProgress && !sharedNowPlayingTransitionVisible) {",
            "AudioNowPlayingBarPresenceHost(",
        )

        assertTrue(dockBlock.contains("AudioNowPlayingBar("))
        assertTrue(dockBlock.contains("miuixBackdrop = bottomBarBackdrop"))
        assertTrue(dockBlock.contains("glassEnabled = nowPlayingGlassEnabled"))
        assertTrue(dockBlock.contains("resolveAudioNowPlayingBarExpandRoute("))
        assertTrue(dockBlock.contains("expandDestinationLabel ="))
        assertTrue(dockBlock.contains("BottomBarMatchedDockVisibility("))
        assertTrue(dockBlock.contains("videoCardTransitionChromeReveal("))
        assertTrue(dockBlock.contains("LinkedDockNowPlayingSlot"))
        assertTrue(dockBlock.contains("dockAudioContent?.invoke(Modifier, { 0f }, { 0f }, null, true, true)"))
        assertTrue(dockBlock.contains("showAudioNowPlayingInDock"))
        assertTrue(dockBlock.contains("consumeNavigationBarsPadding = false"))
        assertTrue(
            dockBlock.contains("playbackSpeed = playbackManager.player?.playbackParameters?.speed ?: 1f")
        )
        assertFalse(dockBlock.contains("isChromeTransitionRunning"))
        assertFalse(dockBlock.contains("miuixBackdrop = null"))

        // The standalone presence host still renders the bar for non-dock layouts.
        val presenceHost = SourceTextAssertions.slice(
            bottomChrome,
            "AudioNowPlayingBarPresenceHost(\n        visible = showAudioNowPlayingIndependent",
            "compactClickActionLabel = stringResource(R.string.w15_nav_expand_bar),",
        )
        assertTrue(presenceHost.contains("AudioNowPlayingBar("))
        assertTrue(presenceHost.contains("miuixBackdrop = bottomBarBackdrop"))

        val appNavigation = SourceTextAssertions.read(APP_NAVIGATION_PATH)
        assertTrue(appNavigation.contains("SettingsManager.getAudioNowPlayingBarEnabled(context)"))
        assertTrue(appNavigation.contains("SettingsManager.getAudioNowPlayingBarOpensAudioMode(context)"))
        assertTrue(appNavigation.contains("resolveAudioNowPlayingVisible("))
    }

    private companion object {
        const val BAR_PATH =
            "app/src/main/java/com/android/purebilibili/feature/audio/screen/AudioNowPlayingBar.kt"
        const val ROTATION_POLICY_PATH =
            "app/src/main/java/com/android/purebilibili/feature/audio/screen/MusicArtworkRotationPolicy.kt"
        const val BOTTOM_CHROME_PATH =
            "app/src/main/java/com/android/purebilibili/navigation/AppNavigationBottomChrome.kt"
        const val APP_NAVIGATION_PATH =
            "app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt"
    }
}
