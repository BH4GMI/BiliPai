package com.android.purebilibili.feature.video.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.android.purebilibili.core.plugin.BuiltinPlugin
import com.android.purebilibili.core.plugin.PluginInfo
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.plugin.SponsorBlockSessionApi
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.util.AnalyticsHelper
import com.android.purebilibili.feature.plugin.CdnTransferRuntime
import com.android.purebilibili.data.model.response.SponsorProgressMarker
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.plugin.sdk.PlayerPluginApi
import com.android.purebilibili.plugin.sdk.SkipAction
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class VideoPlaybackViewModelPluginSessionTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setup() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun teardown() { Dispatchers.resetMain() }

    @Test fun disablingSponsorRestoresVolumeAndClearsOldReviewAndButton() = runTest(dispatcher) {
        withFixture { fixture ->
            fixture.prepareMutedReview()
            fixture.enabled.value = emptyList()
            runCurrent()
            fixture.assertReleased()
        }
    }

    @Test fun changingCidEndsOldSessionAndClearsItsVolumeButtonAndReview() = runTest(dispatcher) {
        withFixture { fixture ->
            fixture.prepareMutedReview()
            fixture.state.value = success(cid = 2L)
            runCurrent()
            fixture.assertReleased(expectedPhase = SponsorContributionPhase.READY)
            assertEquals(2, fixture.definition.sessions.size)
            assertEquals(2L, fixture.definition.sessions.last().loadedCid)
            assertEquals(1, fixture.definition.sessions.last().updates)
        }
    }

    @Test fun pausedEventsReachBothPluginsAndResumeAtSamePosition() = runTest(dispatcher) {
        withFixture { fixture ->
            fixture.playing = false
            fixture.loadPlayer()
            fixture.owner.callPrivate("startPlaybackTasks")
            runCurrent()
            val second = Definition("second")
            fixture.enabled.value += PluginInfo(second, true)
            runCurrent()
            val sessions = listOf(fixture.definition.sessions.single(), second.sessions.single())
            fixture.notifyPlayerChanged()
            runCurrent()
            assertEquals(listOf(1, 1), sessions.map { it.updates })
            assertEquals(0.65f, fixture.volume)
            fixture.playing = true
            fixture.notifyPlayerChanged()
            runCurrent()
            fixture.notifyPlayerChanged()
            runCurrent()
            assertEquals(listOf(2, 2), sessions.map { it.updates })
            assertEquals(0f, fixture.volume)
        }
    }

    @Test fun adjacentEpisodesWithAdsEachOwnTheirMute() = runTest(dispatcher) {
        withFixture { fixture ->
            fixture.loadPlayer()
            fixture.owner.callPrivate("startPlaybackTasks")
            runCurrent()
            assertEquals(listOf(0f), fixture.volumeWrites)
            fixture.definition.adCid = 2L
            fixture.state.value = success(cid = 2L)
            runCurrent()
            assertEquals(listOf(0f, 0.65f, 0f), fixture.volumeWrites)
            fixture.enabled.value = emptyList()
            runCurrent()
            assertEquals(listOf(0f, 0.65f, 0f, 0.65f), fixture.volumeWrites)
        }
    }

    @Test fun explicitSeekInvalidatesSuspendedMute() = runTest(dispatcher) {
        withFixture { fixture ->
            fixture.loadPlayer()
            val session = fixture.definition.sessions.single()
            val late = CompletableDeferred<SkipAction>()
            session.pendingAction = late
            fixture.owner.callPrivate("startPlaybackTasks")
            runCurrent()
            fixture.position = 80_000L
            fixture.owner.notifyPluginsOfExplicitSeek(fixture.position)
            session.pendingAction = null
            late.complete(SkipAction.Mute(60_000L, "late mute", showToast = false))
            runCurrent()
            assertTrue(fixture.volumeWrites.isEmpty())
            assertEquals(0.65f, fixture.volume)
        }
    }

    @Test fun endingOldSessionRestoresOnlyItsOwnPlayer() = runTest(dispatcher) {
        withFixture { fixture ->
            fixture.prepareMutedReview()
            var otherVolume = 0.3f
            val replacement = mockk<ExoPlayer>(relaxed = true)
            every { replacement.volume } answers { otherVolume }
            every { replacement.volume = any() } answers { otherVolume = firstArg() }
            fixture.owner.setField("exoPlayer", replacement)
            fixture.enabled.value = emptyList()
            runCurrent()
            assertEquals(0.3f, otherVolume)
            assertEquals(listOf(0f, 0.65f), fixture.volumeWrites)
            fixture.assertReleased()
        }
    }

    @Test fun endingSessionRespectsVolumeChangedDuringMute() = runTest(dispatcher) {
        withFixture { fixture ->
            fixture.prepareMutedReview()
            fixture.volume = 0.4f
            fixture.enabled.value = emptyList()
            runCurrent()
            assertEquals(0.4f, fixture.volume)
            assertEquals(listOf(0f), fixture.volumeWrites)
        }
    }

    @Test fun originalZeroVolumeSurvivesRepeatedSeek() = runTest(dispatcher) {
        withFixture { fixture ->
            fixture.volume = 0f
            fixture.prepareMutedReview()
            fixture.owner.notifyPluginsOfExplicitSeek(80_000L)
            fixture.owner.notifyPluginsOfExplicitSeek(81_000L)
            assertEquals(0f, fixture.volume)
            assertTrue(fixture.volumeWrites.isEmpty())
        }
    }

    @Test fun localWriteFailureKeepsTheMarkedRangeAvailableForRetry() = runTest(dispatcher) {
        withFixture { fixture ->
            fixture.loadPlayer()
            val session = fixture.definition.sessions.single()
            session.localOnly = true
            session.submissionFailure = IOException("disk full")
            fixture.position = 7_000L
            fixture.owner.openSponsorContributionEditor()
            fixture.owner.editSponsorContribution(SponsorContributionEditorAction.SetTime(0, true, "00:02.000"))

            fixture.owner.submitSponsorContribution()
            runCurrent()
            val failed = fixture.owner.sponsorContributionUiState.value
            assertEquals(SponsorContributionPhase.REVIEW, failed.phase)
            assertEquals("00:02.000", failed.drafts.single().start)
            assertEquals("00:07.000", failed.drafts.single().end)
            assertTrue(failed.message.orEmpty().contains("保存本地片段失败"))

            session.submissionFailure = null
            fixture.owner.submitSponsorContribution()
            runCurrent()
            assertEquals(SponsorContributionPhase.SUCCESS, fixture.owner.sponsorContributionUiState.value.phase)
        }
    }

    @Test fun leavingPlayerRestoresVolumeAndClearsOldReviewAndButton() = runTest(dispatcher) {
        withFixture { fixture ->
            fixture.prepareMutedReview()
            fixture.owner.callPrivate("onCleared")
            fixture.assertReleased()
            fixture.owner.callPrivate("onCleared")
            assertEquals(1, fixture.definition.sessions.first().ends)
        }
    }

    @Test fun suspendedPositionActionCannotMuteAfterPluginWasDisabled() = runTest(dispatcher) {
        withFixture { fixture ->
            fixture.loadPlayer()
            val action = CompletableDeferred<SkipAction>()
            fixture.definition.sessions.single().pendingAction = action
            fixture.owner.callPrivate("startPlaybackTasks")
            runCurrent()
            advanceTimeBy(1_000L)
            runCurrent()
            fixture.enabled.value = emptyList()
            runCurrent()
            action.complete(SkipAction.Mute(60_000L, "late mute", showToast = false))
            runCurrent()
            fixture.assertReleased()
        }
    }

    @Test fun pausedPluginWaitsForEvents_andResumesPositionChecksWhenPlaying() = runTest(dispatcher) {
        withFixture { fixture ->
            fixture.playing = false
            fixture.loadPlayer()
            fixture.owner.callPrivate("startPlaybackTasks")
            runCurrent()
            val session = fixture.definition.sessions.single()
            val initialUpdates = session.updates
            val readsWhilePaused = fixture.positionReads
            advanceTimeBy(30_000L)
            runCurrent()
            assertEquals(initialUpdates, session.updates)
            assertEquals(readsWhilePaused, fixture.positionReads)

            fixture.position = 8_000L
            fixture.notifyPlayerChanged()
            runCurrent()
            assertEquals(initialUpdates + 1, session.updates)
            advanceTimeBy(30_000L)
            runCurrent()
            assertEquals(initialUpdates + 1, session.updates)

            fixture.playing = true
            fixture.notifyPlayerChanged()
            runCurrent()
            assertEquals(initialUpdates + 2, session.updates)
            fixture.position = 9_000L
            advanceTimeBy(750L)
            runCurrent()
            assertEquals(initialUpdates + 3, session.updates)
        }
    }

    @Test fun disablingLastPlugin_stopsPeriodicPlayerReadsWhenOtherSamplingIsDisabled() = runTest(dispatcher) {
        withFixture { fixture ->
            fixture.loadPlayer()
            fixture.owner.callPrivate("startPlaybackTasks")
            runCurrent()
            fixture.enabled.value = emptyList()
            runCurrent()
            val readsAfterDisable = fixture.positionReads
            advanceTimeBy(30_000L)
            runCurrent()
            assertEquals(readsAfterDisable, fixture.positionReads)
        }
    }

    @Test fun failedPluginRetriesAtItsDeadline_evenWhilePausedWithoutPositionPolling() = runTest(dispatcher) {
        withFixture { fixture ->
            fixture.playing = false
            fixture.definition.failNextLoads = 1
            fixture.loadPlayer()
            assertEquals(1, fixture.definition.loads)
            advanceTimeBy(1_999L)
            runCurrent()
            assertEquals(1, fixture.definition.loads)
            advanceTimeBy(1L)
            runCurrent()
            assertEquals(2, fixture.definition.loads)
            assertTrue(fixture.owner.sponsorProgressMarkers.value.isNotEmpty())
        }
    }

    @Test fun disablingPlugin_cancelsItsPendingLoadRetry() = runTest(dispatcher) {
        withFixture { fixture ->
            fixture.definition.failNextLoads = 1
            fixture.loadPlayer()
            fixture.enabled.value = emptyList()
            runCurrent()
            advanceTimeBy(30_000L)
            runCurrent()
            assertEquals(1, fixture.definition.loads)
            assertEquals(1, fixture.definition.sessions.single().ends)
        }
    }

    private suspend fun TestScope.withFixture(block: suspend (Fixture) -> Unit) {
        mockkObject(SettingsManager, PluginManager, AnalyticsHelper, CdnTransferRuntime)
        every { AnalyticsHelper.isCollectionEnabled() } returns false
        every { AnalyticsHelper.collectionEnabled } returns MutableStateFlow(false)
        every { CdnTransferRuntime.enabled } returns false
        every { CdnTransferRuntime.enabledFlow } returns MutableStateFlow(false)
        val application = mockk<Application>(relaxed = true)
        every { application.applicationContext } returns application
        every { SettingsManager.getPlaybackCdnPreference(application) } returns flowOf("base_url")
        val definition = Definition()
        val enabled = MutableStateFlow(listOf(PluginInfo(definition, true)))
        every { PluginManager.pluginsFlow } returns enabled
        every { PluginManager.getEnabledPlayerPlugins() } answers {
            enabled.value.filter { it.enabled }.map { it.plugin as PlayerPluginApi }
        }
        every { PluginManager.isEnabled(any()) } answers {
            val id = firstArg<String>()
            enabled.value.any { it.enabled && it.plugin.id == id }
        }
        val owner = VideoPlaybackViewModel(application)
        val fixture = Fixture(owner, definition, enabled, this)
        try {
            block(fixture)
        } finally {
            owner.viewModelScope.cancel()
            unmockkObject(SettingsManager, PluginManager, AnalyticsHelper, CdnTransferRuntime)
        }
    }

    private inner class Fixture(
        val owner: VideoPlaybackViewModel,
        val definition: Definition,
        val enabled: MutableStateFlow<List<PluginInfo>>,
        private val testScope: TestScope,
    ) {
        @Suppress("UNCHECKED_CAST")
        val state = owner.field("_uiState") as MutableStateFlow<VideoPlaybackUiState>
        val volumeWrites = mutableListOf<Float>()
        var volume = 0.65f
        var position = 1_000L
        var playing = true
        var positionReads = 0
        private val player = mockk<ExoPlayer>(relaxed = true).also { player ->
            every { player.volume } answers { volume }
            every { player.volume = any() } answers {
                volume = firstArg()
                volumeWrites.add(volume)
            }
            every { player.currentPosition } answers { positionReads++; position }
            every { player.duration } returns 120_000L
            every { player.isPlaying } answers { playing }
        }

        fun notifyPlayerChanged() {
            val listener = owner.field("playbackEndListener") as Player.Listener
            listener.onEvents(player, mockk<Player.Events>())
        }

        suspend fun loadPlayer() {
            owner.setField("exoPlayer", player)
            owner.field("playbackUseCase")!!.setField("exoPlayer", player)
            state.value = success(cid = 1L)
            testScope.runCurrent()
        }

        suspend fun prepareMutedReview() {
            loadPlayer()
            owner.callPrivate("startPlaybackTasks")
            testScope.runCurrent()
            testScope.advanceTimeBy(1_000L)
            testScope.runCurrent()
            assertEquals(0f, volume)
            position = 3_000L
            testScope.advanceTimeBy(1_000L)
            testScope.runCurrent()
            assertTrue(owner.showSkipButton.value)
            assertTrue(owner.sponsorProgressMarkers.value.isNotEmpty())
            assertEquals("segment", owner.currentSponsorSegment.value?.UUID)
            owner.openSponsorContributionEditor()
            assertEquals(SponsorContributionPhase.REVIEW, owner.sponsorContributionUiState.value.phase)
        }

        fun assertReleased(expectedPhase: SponsorContributionPhase = SponsorContributionPhase.HIDDEN) {
            assertEquals(0.65f, volume)
            assertNull(owner.field("sponsorMute"))
            assertFalse(owner.showSkipButton.value)
            assertNull(owner.currentSponsorSegment.value)
            assertTrue(owner.sponsorProgressMarkers.value.isEmpty())
            assertNull(owner.field("sponsorContributionRequest"))
            assertEquals(expectedPhase, owner.sponsorContributionUiState.value.phase)
            assertEquals(1, definition.sessions.first().ends)
        }
    }

    private class Definition(override val id: String = "test_sponsor_session") : BuiltinPlugin, PlayerPluginApi {
        override val name = "Test sponsor"
        override val description = ""
        override val version = "1"
        val sessions = mutableListOf<Session>()
        var failNextLoads = 0
        var loads = 0
        var adCid = 1L
        override fun createSession() = Session(adCid) {
            loads++
            if (failNextLoads > 0) {
                failNextLoads--
                throw IllegalStateException("load failed")
            }
        }.also(sessions::add)
    }

    private class Session(private val adCid: Long, private val load: () -> Unit) : SponsorBlockSessionApi {
        var ends = 0
        var updates = 0
        var loadedCid = 0L
        var pendingAction: CompletableDeferred<SkipAction>? = null
        var localOnly = false
        var submissionFailure: IOException? = null
        private val segment = SponsorSegment(
            segment = listOf(1f, 30f),
            UUID = "segment",
            category = SponsorCategory.SPONSOR,
        )
        override suspend fun onVideoLoad(bvid: String, cid: Long) { load(); loadedCid = cid }
        override suspend fun onPositionUpdate(positionMs: Long): SkipAction {
            pendingAction?.let { return it.await() }
            updates++
            if (loadedCid != adCid) return SkipAction.None
            return if (positionMs == 1_000L) SkipAction.Mute(60_000L, "mute", showToast = false)
            else SkipAction.ShowButton(30_000L, "skip", "segment")
        }
        override fun onVideoEnd() { ends++ }
        override fun markAsSkipped(segmentId: String): SponsorSegment? = null
        override fun getProgressMarkers(): List<SponsorProgressMarker> =
            if (loadedCid == adCid) listOf(
                SponsorProgressMarker("segment", SponsorCategory.SPONSOR, 1_000L, 30_000L),
            ) else emptyList()
        override fun getSegments(): List<SponsorSegment> =
            if (loadedCid == adCid) listOf(segment) else emptyList()
        override fun getActiveSegment(): SponsorSegment = segment
        override fun isCommunityContributionEnabled() = true
        override fun isLocalModeOnly() = localOnly
        override fun getCommunityServerBaseUrl() = "https://community.example"
        override suspend fun uploadViewedSegmentIfEnabled(segmentId: String) = Unit
        override suspend fun voteOnCommunitySegment(segmentId: String, voteType: Int) = Result.success(Unit)
        override suspend fun submitCommunitySegment(
            bvid: String, cid: Long, videoDurationSeconds: Float, startMs: Long, endMs: Long,
            category: String, actionType: String,
        ): Result<List<SponsorSegment>> {
            submissionFailure?.let { throw it }
            return Result.success(emptyList())
        }
    }

    private fun success(cid: Long) = VideoPlaybackUiState.Success(
        info = ViewInfo(bvid = "BV_session", cid = cid), playUrl = "",
    )

    private fun Any.field(name: String): Any? = javaClass.getDeclaredField(name).let {
        it.isAccessible = true
        it.get(this)
    }

    private fun Any.setField(name: String, value: Any?) {
        javaClass.getDeclaredField(name).let {
            it.isAccessible = true
            it.set(this, value)
        }
    }

    private fun Any.callPrivate(name: String) {
        javaClass.getDeclaredMethod(name).let {
            it.isAccessible = true
            it.invoke(this)
        }
    }
}
