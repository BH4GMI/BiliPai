package com.android.purebilibili.navigation

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ListenVideoNavigationStructureTest {

    @Test
    fun `listen video page exposes liquid segmented pager`() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/audio/screen/ListenVideoScreen.kt"
        )

        assertTrue(source.contains("BottomBarLiquidSegmentedControl("))
        assertTrue(source.contains("HorizontalPager("))
        assertTrue(source.contains("indicatorPositionProvider"))
        assertTrue(source.contains("w13_aud_tab_playlists"))
        assertTrue(source.contains("collectAsStateWithLifecycle()"))
        // 启动副作用统一成 LaunchedEffect(Unit)，不再按 viewModel 实例重跑。
        assertTrue(source.contains("LaunchedEffect(Unit)"))
    }

    @Test
    fun `main host wires listen tracks to external audio playlist`() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt"
        )
        val listenVideoEntry = SourceTextAssertions.slice(
            source,
            "fun RenderListenVideoEntryContent(",
            "fun RenderHistoryEntryContent(",
        )

        assertTrue(listenVideoEntry.contains("ListenVideoRoute("))
        assertTrue(listenVideoEntry.contains("PlaylistManager.setExternalPlaylist("))
        assertTrue(listenVideoEntry.contains("ExternalPlaylistSource.FAVORITE"))
        assertTrue(listenVideoEntry.contains("BiliPaiNavKey.AudioMode("))
        assertFalse(listenVideoEntry.contains("startAudio = true"))
        assertFalse(listenVideoEntry.contains("BiliPaiNavKey.VideoDetail("))
        assertFalse(listenVideoEntry.contains("Box(modifier = Modifier.fillMaxSize())"))
    }

    @Test
    fun `now playing card reopens current audio item`() {
        val screenSource = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/audio/screen/ListenVideoScreen.kt"
        )
        val navigationSource = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt"
        )

        assertTrue(screenSource.contains("onNowPlayingClick"))
        assertTrue(screenSource.contains("item.bvid"))
        assertTrue(navigationSource.contains("onNowPlayingClick ="))
        assertTrue(navigationSource.contains("BiliPaiNavKey.AudioMode(sourceBvid = bvid)"))
    }
}
