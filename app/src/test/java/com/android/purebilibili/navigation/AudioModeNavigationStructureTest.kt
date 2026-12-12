package com.android.purebilibili.navigation

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertTrue

class AudioModeNavigationStructureTest {

    @Test
    fun `navigation3 audio mode reuses the previous video detail player owner`() {
        val source = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt"
        )
        val videoDetailEntry = SourceTextAssertions.slice(
            source,
            "fun RenderVideoDetailEntryContent(",
            "fun RenderVideoDetailCompanionEntryContent(",
        )
        val audioModeEntry = SourceTextAssertions.slice(
            source,
            "fun RenderAudioModeEntryContent(",
            "fun RenderSeasonSeriesDetailEntryContent(",
        )

        assertTrue(videoDetailEntry.contains("videoDetailViewModelOwners[videoKey] = videoDetailOwner"))
        // 详情页播放器由点击时准备的实例按 openId 接管；音频模式复用同一 ViewModelStoreOwner。
        assertTrue(videoDetailEntry.contains("preparedPlayer = preparedVideoPlayers[videoKey.openId]"))
        assertTrue(audioModeEntry.contains("previousVideoKey?.let(videoDetailViewModelOwners::get)"))
        assertTrue(audioModeEntry.contains("viewModel(viewModelStoreOwner = sharedVideoOwner)"))
        assertTrue(audioModeEntry.contains("viewModel.uiState.value is"))
        assertTrue(videoDetailEntry.contains("isPlaybackSessionActive = videoDetailPlaybackSessionActive"))
        SourceTextAssertions.assertContains(
            videoDetailEntry,
            "navigation3BackStack.lastOrNull() !is BiliPaiNavKey.AudioMode",
        )
    }
}
