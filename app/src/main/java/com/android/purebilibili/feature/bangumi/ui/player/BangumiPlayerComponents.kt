// 文件路径: feature/bangumi/ui/player/BangumiPlayerComponents.kt
package com.android.purebilibili.feature.bangumi.ui.player

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.plugin.BuiltinPluginIds

import com.android.purebilibili.core.ui.AppSurfaceTokens

import com.android.purebilibili.core.ui.MediaContrastPalette

import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.feature.video.ui.overlay.NextWatchOverlay
import com.android.purebilibili.feature.video.usecase.playPlayerFromUserAction
import com.android.purebilibili.feature.video.usecase.togglePlayerPlaybackFromUserAction
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppHorizontalDivider

import android.app.Activity
import android.os.SystemClock
import com.android.purebilibili.core.player.SeekTickHapticPolicy
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import android.content.Context
import android.media.AudioManager
import android.view.Surface
import android.view.TextureView
import android.view.View
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
// 🌈 Material Icons Extended - 亮度图标
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.outlined.Check
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import coil3.BitmapImage
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.ContentScale
import com.android.purebilibili.core.ui.components.rememberContentImageDimFilter
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.motion.continuityTween
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.ui.PlayerView
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.data.model.response.VideoshotData
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.plugin.sdk.VideoEnhancementConfig
import com.android.purebilibili.feature.enhancement.gl.VideoEnhancementGLSurfaceView
import com.android.purebilibili.feature.enhancement.isVideoEnhancementGles3Available
import com.android.purebilibili.feature.enhancement.resolveInitialVideoEnhancementEnabled
import com.android.purebilibili.feature.enhancement.resolveVideoEnhancementOutputDecision
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.feature.video.danmaku.rememberPlayerDanmakuTargetFrameRateHz
import com.android.purebilibili.feature.video.danmaku.shouldUseIndependentDanmakuSurface
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.core.ui.rememberAppPlayerChromeProfile
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.feature.video.ui.components.AnimatedGesturePercentText
import com.android.purebilibili.feature.video.ui.components.SponsorSkipButton
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import com.android.purebilibili.feature.video.ui.components.resolveVideoViewportLayout
import com.android.purebilibili.feature.video.ui.components.toVideoEnhancementDisplayScaleMode
import com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayContent
import com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayHost
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.tabletopUpperViewportLayout
import com.android.purebilibili.feature.video.ui.gesture.detectEdgeSafeDragGestures
import com.android.purebilibili.feature.video.ui.gesture.resolveGestureLevelKind
import com.android.purebilibili.feature.video.ui.gesture.resolveGestureLevelOverlaySpec
import com.android.purebilibili.feature.video.ui.gesture.rememberGestureLevelOverlayStyle
import com.android.purebilibili.feature.video.ui.overlay.InlineStatusBarImage
import com.android.purebilibili.feature.video.ui.overlay.InlineVideoStatusBarState
import com.android.purebilibili.feature.video.ui.overlay.PlaybackDebugInfo
import com.android.purebilibili.feature.video.ui.overlay.LocalPlayerPageBackdrop
import com.android.purebilibili.feature.video.playback.audio.AudioQualityOption
import com.android.purebilibili.feature.video.ui.section.FULLSCREEN_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.DanmakuViewportHost
import com.android.purebilibili.feature.video.ui.section.PlayerPageBackdropCapture
import com.android.purebilibili.feature.video.ui.section.PlayerPageBackdropCaptureEffect
import com.android.purebilibili.feature.video.ui.section.VideoDanmakuRenderSurface
import com.android.purebilibili.feature.video.ui.section.rememberDanmakuRenderWorkActive
import com.android.purebilibili.feature.video.ui.section.FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.INLINE_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.INLINE_PLAYER_TOP_GESTURE_EXCLUSION_DP
import com.android.purebilibili.feature.video.ui.section.PlayerLongPressSpeedHint
import com.android.purebilibili.feature.video.ui.section.resolveVideoGestureMotionSpec
import com.android.purebilibili.feature.video.ui.section.shouldShowLongPressSpeedFeedback
import com.android.purebilibili.feature.video.ui.section.resolveLongPressPlaybackParameters
import com.android.purebilibili.feature.video.ui.section.ManualStartCoverPlayButton
import com.android.purebilibili.feature.video.ui.section.resolveVideoPlayerRevealMotionSpec
import com.android.purebilibili.feature.video.ui.section.VideoOutputRouter
import com.android.purebilibili.feature.video.ui.section.VideoGestureMode
import com.android.purebilibili.feature.video.ui.section.resolveVerticalGestureMode
import com.android.purebilibili.feature.video.ui.section.resolveVideoPlayerGestureVerticalExclusions
import com.android.purebilibili.feature.video.ui.section.shouldIgnoreVideoPlayerDragStart
import com.android.purebilibili.feature.video.ui.section.shouldIgnoreVideoPlayerHorizontalEdgeDragStart
import com.android.purebilibili.feature.video.ui.section.shouldTriggerFullscreenBySwipe
import com.android.purebilibili.feature.video.ui.section.resolveSystemStreamVolumeFromGesture
import com.android.purebilibili.feature.video.util.captureAndSaveVideoScreenshot
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.plugin.sdk.VideoEnhancementPluginApi
import com.android.purebilibili.feature.bangumi.resolveBangumiDanmakuTopInsetDp
import com.android.purebilibili.feature.bangumi.resolveBangumiPlayerTopControlsPaddingTopDp
import com.android.purebilibili.core.store.SettingsManager
import kotlinx.coroutines.launch
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

/**
 * 手势模式枚举
 */
enum class BangumiGestureMode { None, Brightness, Volume, Seek, SwipeToFullscreen }

/**
 * 增强版播放器视图
 * 支持：左侧亮度调节、右侧音量调节、进度拖动、弹幕显示、倍速、弹幕设置
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun BangumiPlayerView(
    exoPlayer: ExoPlayer,
    danmakuManager: DanmakuManager,
    danmakuEnabled: Boolean,
    onDanmakuToggle: () -> Unit = {},
    seasonId: Long = 0L,
    epId: Long = 0L,
    title: String = "",
    subtitle: String = "",
    bvid: String = "",
    aid: Long = 0L,
    cid: Long = 0L,
    videoshotData: VideoshotData? = null,
    coverUrl: String = "",
    waitingForManualStart: Boolean = false,
    statusBarBackdrop: InlineVideoStatusBarState? = null,
    currentVideoUrl: String = "",
    currentAudioUrl: String = "",
    debugInfo: PlaybackDebugInfo = PlaybackDebugInfo(),
    pages: List<Page> = emptyList(),
    currentPageIndex: Int = 0,
    onPageSelect: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
    features: BangumiPlayerFeatures = BangumiPlayerFeatures(),
    isFullscreen: Boolean = false,
    currentQuality: Int = 0,
    acceptQuality: List<Int> = emptyList(),
    acceptDescription: List<String> = emptyList(),
    isLoggedIn: Boolean = false,
    isVip: Boolean = false,
    onQualityChange: (Int) -> Unit = {},
    requestedAudioQuality: Int = -1,
    selectedAudioQuality: Int = -1,
    availableAudioQualities: List<AudioQualityOption> = emptyList(),
    onAudioQualityChange: (Int) -> Unit = {},
    onBack: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onScreenLockChanged: (Boolean) -> Unit = {},
    sponsorSegment: SponsorSegment? = null,
    showSponsorSkipButton: Boolean = false,
    onSponsorSkip: () -> Unit = {},
    onSponsorDismiss: () -> Unit = {},
    //  新增：倍速控制
    currentSpeed: Float = 1.0f,
    onSpeedChange: (Float) -> Unit = {},
    //  新增：弹幕设置
    danmakuOpacity: Float = 0.85f,
    danmakuFontScale: Float = 1.0f,
    danmakuSpeed: Float = 1.0f,
    danmakuDisplayArea: Float = 0.5f,
    danmakuMergeDuplicates: Boolean = true,
    danmakuDuplicateMergeWindowMs: Int = 500,
    danmakuDuplicateMergeCountThreshold: Int = 2,
    onDanmakuOpacityChange: (Float) -> Unit = {},
    onDanmakuFontScaleChange: (Float) -> Unit = {},
    onDanmakuSpeedChange: (Float) -> Unit = {},
    onDanmakuDisplayAreaChange: (Float) -> Unit = {},
    onDanmakuMergeDuplicatesChange: (Boolean) -> Unit = {},
    onDanmakuDuplicateMergeWindowMsChange: (Int) -> Unit = {},
    onDanmakuDuplicateMergeCountThresholdChange: (Int) -> Unit = {},
    isLiked: Boolean = false,
    likeStatusKnown: Boolean = false,
    coinCount: Int = 0,
    onToggleLike: () -> Unit = {},
    onCoin: () -> Unit = {},
    onReloadVideo: () -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val keepPlaybackAwake = com.android.purebilibili.feature.video.screen.rememberVideoPlaybackKeepAwake(exoPlayer)
    val sharedSurfaceVisible = com.android.purebilibili.navigation3.LocalNavigationSharedSurfaceVisible.current
    val context = LocalContext.current
    val playerInteractionSettings by SettingsManager.getPlayerInteractionSettings(context)
        .collectAsStateWithLifecycle(
            initialValue = com.android.purebilibili.core.store.PlayerInteractionSettings()
        )
    val latestOnToggleFullscreen by rememberUpdatedState(onToggleFullscreen)
    val statusBarsInsetTopDp = WindowInsets.statusBars
        .asPaddingValues()
        .calculateTopPadding()
        .value
    val topControlsPaddingTop = resolveBangumiPlayerTopControlsPaddingTopDp(
        isFullscreen = isFullscreen,
        statusBarsInsetDp = statusBarsInsetTopDp
    ).dp
    val danmakuTopInset = resolveBangumiDanmakuTopInsetDp(
        isFullscreen = isFullscreen,
        statusBarsInsetDp = statusBarsInsetTopDp
    ).dp

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }

    // 控制层状态
    var showControls by remember { mutableStateOf(true) }
    var isScreenLocked by rememberSaveable { mutableStateOf(false) }
    val latestOnScreenLockChanged by rememberUpdatedState(onScreenLockChanged)
    LaunchedEffect(isScreenLocked) {
        latestOnScreenLockChanged(isScreenLocked)
    }
    DisposableEffect(Unit) {
        onDispose { latestOnScreenLockChanged(false) }
    }
    var currentAspectRatio by remember { mutableStateOf(VideoAspectRatio.FIT) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val hostLifecycleStarted = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    val registeredPlugins by PluginManager.pluginsFlow.collectAsStateWithLifecycle()
    val enhancementPluginInfo = registeredPlugins.firstOrNull { it.plugin.id == BuiltinPluginIds.VIDEO_ENHANCEMENT }
    val enhancementPlugin = PluginManager.getPlugin(VideoEnhancementPluginApi::class)
    val enhancementConfig = if (enhancementPlugin == null) {
        VideoEnhancementConfig()
    } else {
        enhancementPlugin.configState.collectAsStateWithLifecycle().value
    }
    val enhancementGlesAvailable = remember(context) { isVideoEnhancementGles3Available(context) }
    var enhancementPipelineFailed by remember(exoPlayer) { mutableStateOf(false) }
    var enhancementInputSurface by remember(exoPlayer) { mutableStateOf<Surface?>(null) }
    var enhancementDisplayedFirstFrame by remember(currentVideoUrl, exoPlayer) { mutableStateOf(false) }
    var enhancementSurfaceViewRef by remember(exoPlayer) { mutableStateOf<VideoEnhancementGLSurfaceView?>(null) }
    var videoEnhancementSessionOverride by remember(currentVideoUrl, exoPlayer) {
        mutableStateOf<Boolean?>(null)
    }
    val videoEnhancementSessionRequested = videoEnhancementSessionOverride
        ?: resolveInitialVideoEnhancementEnabled(
            pluginEnabled = enhancementPluginInfo?.enabled == true,
            config = enhancementConfig
        )
    val videoEnhancementEnabled = enhancementPluginInfo?.enabled == true &&
        videoEnhancementSessionRequested
    LaunchedEffect(enhancementConfig.algorithm) {
        enhancementPipelineFailed = false
    }
    var videoInputFormat by remember(exoPlayer) { mutableStateOf<Format?>(null) }
    var videoSizeState by remember(exoPlayer) {
        mutableStateOf(exoPlayer.videoSize.let { it.width to it.height })
    }
    val enhancementOutputDecision = remember(
        videoEnhancementEnabled,
        enhancementGlesAvailable,
        enhancementPipelineFailed,
        videoInputFormat,
        lifecycleState,
        features.isInPipMode,
        features.isAudioOnly,
    ) {
        resolveVideoEnhancementOutputDecision(
            pluginEnabled = videoEnhancementEnabled,
            glAvailable = enhancementGlesAvailable && !enhancementPipelineFailed,
            colorTransfer = videoInputFormat?.colorInfo?.colorTransfer ?: 0,
            sampleMimeType = videoInputFormat?.sampleMimeType,
            isInPipMode = features.isInPipMode,
            isAudioOnly = features.isAudioOnly,
            hostLifecycleStarted = hostLifecycleStarted
        )
    }
    val requiresHdrSurface = com.android.purebilibili.feature.video.ui.section.requiresHdrSurfaceOutput(
        currentQualityId = currentQuality, colorTransfer = videoInputFormat?.colorInfo?.colorTransfer ?: 0,
    )
    val shouldUseEnhancementPipeline = enhancementOutputDecision.shouldUsePipeline
    val pageGlassSupported = com.android.purebilibili.feature.video.ui.section.supportsPlayerPageGlass(
        liquidGlassEnabled = LocalAppThemeConfig.current.playerGlassEnabled,
        fullscreen = isFullscreen,
        portraitFullscreen = false,
        detailInline = !isFullscreen,
        hdr = requiresHdrSurface,
        enhancement = shouldUseEnhancementPipeline,
        audioOnly = features.isAudioOnly,
        pip = features.isInPipMode,
    )
    var hasUsedPageGlassTexture by remember(exoPlayer) { mutableStateOf(false) }
    LaunchedEffect(pageGlassSupported) {
        if (pageGlassSupported) hasUsedPageGlassTexture = true
    }
    val useTextureSurface = com.android.purebilibili.feature.video.ui.section.shouldUsePlayerPageTexture(
        glassSupported = pageGlassSupported,
        retainedGlassTexture = hasUsedPageGlassTexture,
        hdr = requiresHdrSurface,
        existingTextureRequest = com.android.purebilibili.feature.video.ui.section.shouldUseTextureSurfaceForFlip(
            isFlippedHorizontal = features.isFlippedHorizontal,
            isFlippedVertical = features.isFlippedVertical,
            requiresHdrSurfaceOutput = requiresHdrSurface,
        ),
    )
    val shouldRenderEnhancementPipeline = shouldUseEnhancementPipeline &&
        videoSizeState.first > 0 &&
        videoSizeState.second > 0
    val enhancementBypassReason = enhancementOutputDecision.bypassReason
    val enhancementSurfaceReady = shouldRenderEnhancementPipeline && enhancementInputSurface != null
    val enhancementFrameVisible = enhancementSurfaceReady && enhancementDisplayedFirstFrame
    val videoOutputRouter = remember(exoPlayer) { VideoOutputRouter(exoPlayer) }

    var firstFrameReady by remember(exoPlayer, epId, cid, useTextureSurface) { mutableStateOf(false) }
    val outputFrameReady = if (shouldRenderEnhancementPipeline) enhancementFrameVisible else firstFrameReady
    val videoFrameVisible = sharedSurfaceVisible && !waitingForManualStart && outputFrameReady
    com.android.purebilibili.feature.video.ambient.BindPlayerAmbient(
        player = exoPlayer,
        playerView = playerViewRef,
        identity = cid,
        quality = currentQuality,
        width = videoSizeState.first,
        height = videoSizeState.second,
        foreground = hostLifecycleStarted,
        excluded = isFullscreen || features.isInPipMode || features.isAudioOnly,
        hdr = com.android.purebilibili.feature.video.ui.section.requiresHdrSurfaceOutput(
            currentQualityId = currentQuality,
            colorTransfer = videoInputFormat?.colorInfo?.colorTransfer ?: 0,
        ),
        enhancement = shouldUseEnhancementPipeline,
        transitioning = !sharedSurfaceVisible,
        firstFrameReady = videoFrameVisible,
        statusBar = statusBarBackdrop?.enabled == true && statusBarBackdrop.targetCid == cid &&
            LocalChromeBackdropRecordingAllowed.current,
        diagnosticLogging = false,
        statusBarCollapseProgress = statusBarBackdrop?.collapseProgress,
        statusBarFrame = statusBarBackdrop?.ambientFrame,
    )

    DisposableEffect(exoPlayer, epId, cid, useTextureSurface) {
        val analyticsListener = object : AnalyticsListener {
            override fun onVideoInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?
            ) {
                videoInputFormat = format
            }
        }
        val playerListener = object : Player.Listener {
            override fun onRenderedFirstFrame() { firstFrameReady = true }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                videoSizeState = videoSize.width to videoSize.height
            }
        }
        exoPlayer.addAnalyticsListener(analyticsListener)
        exoPlayer.addListener(playerListener)
        onDispose {
            exoPlayer.removeAnalyticsListener(analyticsListener)
            exoPlayer.removeListener(playerListener)
        }
    }

    // 后台节能可能只清除播放器的输出，PlayerView.player 仍指向同一个实例。
    var restoreOutput by remember(exoPlayer) { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner, exoPlayer) {
        var stopped = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> stopped = true
                Lifecycle.Event.ON_START -> if (stopped) {
                    stopped = false
                    restoreOutput = true
                }
                else -> Unit
            }
        }
        val listener = object : Player.Listener {
            override fun onPlayerErrorChanged(error: androidx.media3.common.PlaybackException?) {
                if (error == null) restoreOutput = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        exoPlayer.addListener(listener)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.removeListener(listener)
        }
    }

    DisposableEffect(videoOutputRouter) {
        onDispose { videoOutputRouter.release() }
    }

    LaunchedEffect(hostLifecycleStarted, shouldRenderEnhancementPipeline, enhancementSurfaceViewRef) {
        val surfaceView = enhancementSurfaceViewRef ?: return@LaunchedEffect
        if (shouldRenderEnhancementPipeline && hostLifecycleStarted) {
            surfaceView.onResume()
        } else {
            surfaceView.onPause()
        }
    }

    LaunchedEffect(
        playerViewRef,
        enhancementInputSurface,
        shouldRenderEnhancementPipeline,
        hostLifecycleStarted,
        videoOutputRouter,
        restoreOutput,
        sharedSurfaceVisible,
        features.isAudioOnly
    ) {
        val validInput = enhancementInputSurface?.takeIf { it.isValid }
        videoOutputRouter.update(
            playerView = playerViewRef,
            inputSurface = validInput,
            shouldBindDirectPlayerView = hostLifecycleStarted,
            shouldUseEnhancement = shouldRenderEnhancementPipeline
        )
        if (restoreOutput && hostLifecycleStarted && sharedSurfaceVisible && !features.isAudioOnly &&
            videoOutputRouter.restoreActiveOutput()
        ) {
            restoreOutput = false
        }
    }

    val seekHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK)
    val playerGestureHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES)
    val latestSeekHaptic by rememberUpdatedState(seekHaptic)
    val seekHaptics = remember(exoPlayer, epId, cid) { SeekTickHapticPolicy() }

    // 手势状态
    var gestureMode by remember { mutableStateOf(BangumiGestureMode.None) }
    var gestureValue by remember { mutableFloatStateOf(0f) }
    var startVolumeStep by remember { mutableIntStateOf(0) }
    var totalVolumeDragDistanceY by remember { mutableFloatStateOf(0f) }
    var seekPreviewPosition by remember { mutableLongStateOf(0L) }
    // 横滑快进的起点在拖动开始时定格：拖动期间播放继续推进，目标不随播飘移。
    var seekGestureStartPosition by remember { mutableLongStateOf(0L) }
    val longPressSpeed = playerInteractionSettings.longPressSpeed
    val speedGestureEnabled = hostLifecycleStarted && sharedSurfaceVisible && !features.isInPipMode && !isScreenLocked
    var longPressActive by remember(exoPlayer) { mutableStateOf(false) }
    var speedHintDismissed by remember(exoPlayer) { mutableStateOf(false) }
    // 退场动画保留本次长按的倍速，避免松手时短暂显示恢复后的速度。
    var speedHintValue by remember(exoPlayer) { mutableFloatStateOf(longPressSpeed) }

    // 亮度状态
    var currentBrightness by remember {
        mutableFloatStateOf(
            try {
                android.provider.Settings.System.getInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS) / 255f
            } catch (e: Exception) { 0.5f }
        )
    }

    // 播放器状态
    var isPlaying by remember { mutableStateOf(exoPlayer.isPlaying) }
    var duration by remember { mutableLongStateOf(1L) }

    val bangumiPlaybackWorkActive =
        com.android.purebilibili.core.player.rememberVisiblePlaybackWorkActive() && !features.isInPipMode
    LaunchedEffect(exoPlayer, bangumiPlaybackWorkActive) {
        if (!bangumiPlaybackWorkActive) return@LaunchedEffect
        while (true) {
            isPlaying = exoPlayer.isPlaying
            duration = exoPlayer.duration.coerceAtLeast(1L)
            kotlinx.coroutines.delay(200)
        }
    }

    val pageBackdropCapture = remember { PlayerPageBackdropCapture() }
    PlayerPageBackdropCaptureEffect(
        capture = pageBackdropCapture,
        glassSupported = pageGlassSupported,
        visualWorkActive = rememberVisualWorkActive(),
        miniMode = false,
        overlaysSuppressed = !sharedSurfaceVisible,
        requestCapture = { showControls || !isPlaying || longPressActive || gestureMode != BangumiGestureMode.None },
        hasTextureView = { playerViewRef?.videoSurfaceView is TextureView },
    )

    BoxWithConstraints(
        modifier = modifier
            .background(Color.Black)
            .pointerInput(speedGestureEnabled, longPressSpeed, requestedAudioQuality, exoPlayer, epId, cid) {
                if (!speedGestureEnabled) return@pointerInput
                var original: androidx.media3.common.PlaybackParameters? = null
                fun finishLongPress() {
                    val parameters = original ?: return
                    original = null
                    longPressActive = false
                    exoPlayer.playbackParameters = parameters
                }
                try {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            original = exoPlayer.playbackParameters
                            exoPlayer.playbackParameters = resolveLongPressPlaybackParameters(
                                requestedSpeed = longPressSpeed,
                                currentAudioQuality = requestedAudioQuality
                            )
                            speedHintValue = exoPlayer.playbackParameters.speed
                            speedHintDismissed = false
                            longPressActive = true
                            playerGestureHaptic(HapticType.MEDIUM)
                        },
                        onDragEnd = { finishLongPress() },
                        onDragCancel = { finishLongPress() },
                        onDrag = { change, _ -> change.consume() }
                    )
                } finally {
                    finishLongPress()
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        showControls = !showControls
                    },
                    onDoubleTap = {
                        if (isScreenLocked) return@detectTapGestures
                        togglePlayerPlaybackFromUserAction(exoPlayer)
                        playerGestureHaptic(HapticType.LIGHT)
                    }
                )
            }
            .then(
                Modifier.pointerInput(isFullscreen, isScreenLocked, playerInteractionSettings, exoPlayer) {
                    val screenWidth = size.width.toFloat()
                    val screenHeight = size.height.toFloat()
                    val minDragThreshold = 20.dp.toPx()
                    val boundaryPadding = 16.dp.toPx()
                    var dragStartX = 0f
                    var totalDragDistanceX = 0f
                    var totalDragDistanceY = 0f

                    detectEdgeSafeDragGestures(
                        shouldIgnoreStart = { downOffset ->
                            val exclusions = resolveVideoPlayerGestureVerticalExclusions(
                                containerHeightPx = screenHeight,
                                isFullscreen = isFullscreen,
                                controlsVisible = showControls,
                                requestedBottomControlsExclusionPx = 0f,
                                inlineTopExclusionPx = INLINE_PLAYER_TOP_GESTURE_EXCLUSION_DP.dp.toPx(),
                                inlineBottomExclusionPx = INLINE_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP.dp.toPx(),
                                fullscreenEdgeExclusionPx = FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP.dp.toPx(),
                                fullscreenBottomExclusionPx = FULLSCREEN_PLAYER_BOTTOM_GESTURE_EXCLUSION_DP.dp.toPx(),
                            )
                            shouldIgnoreVideoPlayerDragStart(
                                offsetY = downOffset.y,
                                containerHeightPx = screenHeight,
                                topGestureExclusionPx = exclusions.topPx,
                                bottomGestureExclusionPx = exclusions.bottomPx,
                            ) || shouldIgnoreVideoPlayerHorizontalEdgeDragStart(
                                offsetX = downOffset.x,
                                containerWidthPx = screenWidth,
                                isFullscreen = isFullscreen,
                                edgeGestureExclusionPx = FULLSCREEN_PLAYER_EDGE_GESTURE_EXCLUSION_DP.dp.toPx(),
                            )
                        },
                        onDragStart = { position ->
                            showControls = true
                            dragStartX = position.x
                            totalDragDistanceX = 0f
                            totalDragDistanceY = 0f
                            totalVolumeDragDistanceY = 0f
                            seekPreviewPosition = exoPlayer.currentPosition
                            seekGestureStartPosition = seekPreviewPosition
                            gestureMode = BangumiGestureMode.None
                        },
                        onDragEnd = {
                            seekHaptics.finish()
                            if (gestureMode == BangumiGestureMode.Seek) {
                                com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction(
                                    exoPlayer, seekPreviewPosition
                                )
                                danmakuManager.seekTo(seekPreviewPosition)
                            }
                            if (!isScreenLocked && gestureMode == BangumiGestureMode.SwipeToFullscreen &&
                                shouldTriggerFullscreenBySwipe(
                                    isFullscreen = isFullscreen,
                                    reverseGesture = playerInteractionSettings.fullscreenGestureReverse,
                                    totalDragDistanceY = totalDragDistanceY,
                                    thresholdPx = 50.dp.toPx()
                                )
                            ) {
                                latestOnToggleFullscreen()
                            }
                            gestureMode = BangumiGestureMode.None
                        },
                        onDragCancel = {
                            seekHaptics.finish()
                            gestureMode = BangumiGestureMode.None
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (isScreenLocked) return@detectEdgeSafeDragGestures
                            totalDragDistanceX += dragAmount.x
                            totalDragDistanceY += dragAmount.y

                            if (gestureMode == BangumiGestureMode.None) {
                                if (kotlin.math.hypot(totalDragDistanceX, totalDragDistanceY) < minDragThreshold) {
                                    return@detectEdgeSafeDragGestures
                                }
                                gestureMode = if (kotlin.math.abs(totalDragDistanceX) > kotlin.math.abs(totalDragDistanceY)) {
                                    if (seekHaptics.start(seekGestureStartPosition, duration, SystemClock.uptimeMillis())) {
                                        latestSeekHaptic(HapticType.LIGHT)
                                    }
                                    BangumiGestureMode.Seek
                                } else if (kotlin.math.abs(totalDragDistanceY) > kotlin.math.abs(totalDragDistanceX)) {
                                    when (resolveVerticalGestureMode(
                                        isFullscreen = isFullscreen,
                                        isSwipeUp = totalDragDistanceY < -minDragThreshold,
                                        startX = dragStartX,
                                        leftZoneEnd = (screenWidth / 3f - boundaryPadding).coerceAtLeast(0f),
                                        rightZoneStart = (screenWidth * 2f / 3f + boundaryPadding).coerceAtMost(screenWidth),
                                        portraitSwipeToFullscreenEnabled = playerInteractionSettings.portraitSwipeToFullscreenEnabled,
                                        centerSwipeToFullscreenEnabled = playerInteractionSettings.centerSwipeToFullscreenEnabled,
                                        slideVolumeBrightnessEnabled = playerInteractionSettings.slideVolumeBrightnessEnabled
                                    )) {
                                        VideoGestureMode.Brightness -> {
                                            gestureValue = currentBrightness
                                            BangumiGestureMode.Brightness
                                        }
                                        VideoGestureMode.Volume -> {
                                            startVolumeStep = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                            gestureValue = if (maxVolume > 0) startVolumeStep.toFloat() / maxVolume.toFloat() else 0f
                                            BangumiGestureMode.Volume
                                        }
                                        VideoGestureMode.SwipeToFullscreen -> BangumiGestureMode.SwipeToFullscreen
                                        else -> BangumiGestureMode.None
                                    }
                                } else {
                                    BangumiGestureMode.None
                                }
                            }

                            when (gestureMode) {
                                BangumiGestureMode.Brightness -> {
                                    gestureValue = (gestureValue - dragAmount.y / screenHeight).coerceIn(0f, 1f)
                                    currentBrightness = gestureValue
                                    (context as? Activity)?.window?.let { window ->
                                        val params = window.attributes
                                        params.screenBrightness = gestureValue
                                        window.attributes = params
                                    }
                                }
                                BangumiGestureMode.Volume -> {
                                    totalVolumeDragDistanceY += dragAmount.y
                                    val newVolumeStep = resolveSystemStreamVolumeFromGesture(
                                        startVolumeStep = startVolumeStep,
                                        maxVolumeStep = maxVolume,
                                        totalDragDistanceY = totalVolumeDragDistanceY,
                                        screenHeightPx = screenHeight,
                                        gestureSensitivity = 1.0f
                                    )
                                    audioManager.setStreamVolume(
                                        AudioManager.STREAM_MUSIC,
                                        newVolumeStep,
                                        0
                                    )
                                    gestureValue = if (maxVolume > 0) {
                                        newVolumeStep.toFloat() / maxVolume.toFloat()
                                    } else {
                                        0f
                                    }
                                }
                                BangumiGestureMode.Seek -> {
                                    // 详情页与全屏共用按时长和灵敏度计算的横滑进度。
                                    val seekDelta = com.android.purebilibili.feature.video.ui.section
                                        .resolveHorizontalSeekDeltaMs(
                                            totalDragDistanceX = totalDragDistanceX,
                                            containerWidthPx = screenWidth,
                                            gestureSensitivity = playerInteractionSettings.gestureSensitivity,
                                            durationMs = duration,
                                        )
                                    if (seekDelta != null) {
                                        seekPreviewPosition = (seekGestureStartPosition + seekDelta).coerceIn(0L, duration)
                                        if (seekHaptics.update(seekPreviewPosition, SystemClock.uptimeMillis())) {
                                            latestSeekHaptic(HapticType.GESTURE_STEP)
                                        }
                                    }
                                }
                                else -> {}
                            }
                        }
                    )
                }
            )
    ) {
        val bangumiAdaptiveInfo = LocalAppWindowAdaptiveInfo.current
        val bangumiTabletopFullscreen = isFullscreen && !features.isInPipMode &&
            bangumiAdaptiveInfo.posture == AppFoldPosture.Tabletop
        val bangumiTabletopUpperModifier = remember(bangumiTabletopFullscreen, bangumiAdaptiveInfo) {
            Modifier.tabletopUpperViewportLayout(
                enabled = bangumiTabletopFullscreen,
                adaptiveInfo = bangumiAdaptiveInfo,
            )
        }
        BoxWithConstraints(
            modifier = bangumiTabletopUpperModifier
                .fillMaxSize()
                .then(pageBackdropCapture.videoModifier)
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            val density = LocalDensity.current
            val playerFrameViewport = remember(
                maxWidth,
                maxHeight,
                currentAspectRatio,
                density
            ) {
                with(density) {
                    resolveVideoViewportLayout(
                        containerWidth = maxWidth.roundToPx(),
                        containerHeight = maxHeight.roundToPx(),
                        aspectRatio = currentAspectRatio
                    )
                }
            }
            com.android.purebilibili.core.ui.foldable.ReportActiveFoldableSurfaceView(
                active = !useTextureSurface || shouldRenderEnhancementPipeline,
            )
            // 镜像直出使用 TextureView；HDR 保留 SurfaceView 输出。
            key(useTextureSurface) {
                AndroidView(
                    factory = { ctx ->
                        android.util.Log.w("BangumiPlayer", "🎬 PlayerView FACTORY: creating new view, player=${exoPlayer.hashCode()}, isFullscreen=$isFullscreen")
                        val baseView = if (useTextureSurface) {
                            android.view.LayoutInflater.from(ctx).inflate(
                                com.android.purebilibili.R.layout.view_player_texture, null, false
                            ) as PlayerView
                        } else PlayerView(ctx)
                        baseView.apply {
                            playerViewRef = this
                            // 普通直出必须显式绑定 player，否则未启用 Enhancement 时无视频输出
                            //（只有音频）。Enhancement 启用后由 VideoOutputRouter 主动解除本绑定并接管 surface。
                            if (!enhancementSurfaceReady) player = exoPlayer
                            useController = false
                            keepScreenOn = keepPlaybackAwake
                            resizeMode = currentAspectRatio.playerResizeMode
                            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                            setBackgroundColor(android.graphics.Color.BLACK)
                        }
                    },
                    onReset = null,
                    onRelease = { view ->
                        if (playerViewRef === view) playerViewRef = null
                        view.player = null
                    },
                    update = { view ->
                        playerViewRef = view
                        view.keepScreenOn = keepPlaybackAwake
                        view.resizeMode = currentAspectRatio.playerResizeMode
                        view.visibility = if (enhancementFrameVisible || !sharedSurfaceVisible) View.INVISIBLE else View.VISIBLE
                        view.alpha = if (sharedSurfaceVisible) 1f else 0f
                        view.videoSurfaceView?.alpha = if (sharedSurfaceVisible) 1f else 0f
                        // MediaSource/Player 变化后确保直出绑定仍与播放器同步；
                        // Enhancement 接管期间不抢回绑定，避免与路由争抢 Surface。
                        if (view.player !== exoPlayer && !shouldRenderEnhancementPipeline) {
                            view.player = exoPlayer
                        }
                    },
                    modifier = with(density) {
                        Modifier.requiredSize(
                            width = playerFrameViewport.width.toDp(),
                            height = playerFrameViewport.height.toDp()
                        ).graphicsLayer {
                            scaleX = if (useTextureSurface && features.isFlippedHorizontal) -1f else 1f
                            scaleY = if (useTextureSurface && features.isFlippedVertical) -1f else 1f
                        }
                    }
                )
            }

            if (shouldRenderEnhancementPipeline) {
                AndroidView(
                    factory = { ctx ->
                        VideoEnhancementGLSurfaceView(ctx, initialConfig = enhancementConfig).apply {
                            updateConfig(enhancementConfig)
                            updateInputSize(videoSizeState.first, videoSizeState.second)
                            updateFlip(features.isFlippedHorizontal, features.isFlippedVertical)
                            updateDisplayScaleMode(currentAspectRatio.toVideoEnhancementDisplayScaleMode())
                            visibility = View.VISIBLE
                        }
                    },
                    onReset = null,
                    onRelease = { surfaceView ->
                        if (enhancementSurfaceViewRef === surfaceView) {
                            enhancementSurfaceViewRef = null
                            enhancementInputSurface = null
                            enhancementDisplayedFirstFrame = false
                        }
                    },
                    update = { surfaceView ->
                        enhancementSurfaceViewRef = surfaceView
                        surfaceView.onInputSurfaceChanged = input@{ surface ->
                            if (enhancementSurfaceViewRef !== surfaceView) return@input
                            enhancementInputSurface = surface
                            if (surface == null) enhancementDisplayedFirstFrame = false
                        }
                        surfaceView.onFirstFrameRendered = {
                            if (enhancementSurfaceViewRef === surfaceView) enhancementDisplayedFirstFrame = true
                        }
                        surfaceView.onPipelineError = failure@{ error ->
                            if (enhancementSurfaceViewRef !== surfaceView) return@failure
                            Logger.e("BangumiPlayer", "Enhancement 管线不可用，已回退原始视频输出", error)
                            enhancementPipelineFailed = true
                            enhancementInputSurface = null
                        }
                        surfaceView.updateConfig(enhancementConfig)
                        surfaceView.updateInputSize(videoSizeState.first, videoSizeState.second)
                        surfaceView.updateFlip(features.isFlippedHorizontal, features.isFlippedVertical)
                        surfaceView.updateDisplayScaleMode(currentAspectRatio.toVideoEnhancementDisplayScaleMode())
                        surfaceView.visibility = if (sharedSurfaceVisible) View.VISIBLE else View.INVISIBLE
                        surfaceView.alpha = if (sharedSurfaceVisible) 1f else 0f
                    },
                    modifier = with(density) {
                        Modifier.requiredSize(
                            width = playerFrameViewport.width.toDp(),
                            height = playerFrameViewport.height.toDp()
                        )
                    }
                )
            }
        }

        BangumiPlaybackCover(
            coverUrl = coverUrl,
            visible = !features.isInPipMode && (features.isAudioOnly || !videoFrameVisible),
            fadeOnReveal = useTextureSurface && videoFrameVisible && !features.isAudioOnly,
            isFullscreen = isFullscreen,
            showPlayButton = waitingForManualStart && sharedSurfaceVisible && !features.isInPipMode,
            onPlay = { playPlayerFromUserAction(exoPlayer) },
            statusBarBackdrop = statusBarBackdrop?.takeIf { it.enabled && it.targetCid == cid },
            modifier = bangumiTabletopUpperModifier.fillMaxSize().then(pageBackdropCapture.coverModifier),
        )
        if (danmakuEnabled && !features.isAudioOnly && !features.isInPipMode) {
            BangumiDanmakuLayer(
                manager = danmakuManager,
                player = exoPlayer,
                isPlaying = isPlaying,
                isFullscreen = isFullscreen,
                surfaceVisible = videoFrameVisible,
                videoSurfaceView = playerViewRef?.videoSurfaceView,
                useTextureVideoSurface = useTextureSurface,
                enhancementActive = shouldRenderEnhancementPipeline,
                pageGlassSupported = pageGlassSupported,
                modifier = bangumiTabletopUpperModifier
                    .fillMaxSize()
                    .then(pageBackdropCapture.danmakuModifier)
                    .padding(top = danmakuTopInset),
            )
        }

        // 详情页与全屏都显示当前手势反馈；悬停态锚定在上半屏避免压在水平折痕上。
        val showGestureIndicator = gestureMode != BangumiGestureMode.None
        val readyPageBackdrop = if (playerViewRef?.videoSurfaceView is TextureView) {
            pageBackdropCapture.readyBackdrop
        } else {
            null
        }
        Box(modifier = bangumiTabletopUpperModifier.fillMaxSize()) {
            GestureLevelOverlayHost(
                visible = gestureMode == BangumiGestureMode.Brightness || gestureMode == BangumiGestureMode.Volume,
                mode = if (gestureMode == BangumiGestureMode.Brightness) VideoGestureMode.Brightness else VideoGestureMode.Volume,
                percent = if (gestureMode == BangumiGestureMode.Brightness) currentBrightness else gestureValue,
                compact = !isFullscreen || bangumiTabletopFullscreen,
                glassBackdrop = readyPageBackdrop,
            )
        }
        if (showGestureIndicator && gestureMode == BangumiGestureMode.Seek) {
            // 与普通视频一致：预览气泡展示目标时间与相对起点的时间增量；
            // 无缩略图时使用简版气泡，同样带增量文本。
            if (videoshotData?.isValid == true) {
                com.android.purebilibili.feature.video.ui.components.SeekPreviewBubble(
                    videoshotData = videoshotData,
                    targetPositionMs = seekPreviewPosition,
                    currentPositionMs = seekGestureStartPosition,
                    durationMs = duration,
                    offsetX = 0f,
                    containerWidth = 0f,
                    placement = com.android.purebilibili.feature.video.ui.components.SeekPreviewBubblePlacement.Centered,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                com.android.purebilibili.feature.video.ui.components.SeekPreviewBubbleSimple(
                    targetPositionMs = seekPreviewPosition,
                    currentPositionMs = seekGestureStartPosition,
                    offsetX = 0f,
                    containerWidth = 0f,
                    placement = com.android.purebilibili.feature.video.ui.components.SeekPreviewBubblePlacement.Centered,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }

        val nextEpLabel = stringResource(R.string.w12_next_ep)
        NextWatchOverlay(
            player = exoPlayer,
            mediaKey = "bangumi:$epId:$cid",
            eligible = !features.isInPipMode && !showControls && !isScreenLocked && !showGestureIndicator &&
                exoPlayer.repeatMode != androidx.media3.common.Player.REPEAT_MODE_ONE,
            resolve = {
                pages.getOrNull(currentPageIndex + 1)?.let { next ->
                    com.android.purebilibili.feature.video.playback.next.NextWatchSuggestion(
                        bvid, cid, bvid, next.cid, next.part, coverUrl, nextEpLabel, pageIndex = currentPageIndex + 1
                    )
                }
            },
            play = { target ->
                val index = target.pageIndex
                if (index != null && target.sourceCid == cid && target.sourceBvid == bvid && index == currentPageIndex + 1 &&
                    pages.getOrNull(index)?.cid == target.cid) {
                    onPageSelect(index)
                    true
                } else false
            },
            fallbackFromCountdown = true,
        )

        if (!features.isInPipMode && !features.isAudioOnly && videoFrameVisible) {
            Box(Modifier.fillMaxSize().then(pageBackdropCapture.subtitlesModifier)) {
                BangumiSubtitleOverlay(exoPlayer, features.subtitle, showControls, isFullscreen, playerViewRef?.height ?: 0)
            }
        }
        val bangumiDensity = LocalDensity.current
        val bangumiTabletopOverlayHeightDp = if (bangumiTabletopFullscreen) {
            com.android.purebilibili.core.util.resolvePlayerTabletopLayoutPolicy(
                foldPosture = bangumiAdaptiveInfo.posture,
                hingeOrientation = bangumiAdaptiveInfo.foldingFeature.hingeOrientation,
                hingeTopPx = bangumiAdaptiveInfo.foldingFeature.hingeBounds?.top,
                windowWidthPx = constraints.maxWidth,
                windowHeightPx = constraints.maxHeight,
                density = bangumiDensity.density,
            ).videoHostHeightDp?.dp
        } else null
        CompositionLocalProvider(
            com.android.purebilibili.core.util.LocalTabletopVideoHostHeightDp provides bangumiTabletopOverlayHeightDp,
            com.android.purebilibili.feature.video.ui.overlay.LocalPlayerLevelGestureActive provides
                (gestureMode == BangumiGestureMode.Brightness || gestureMode == BangumiGestureMode.Volume),
            LocalPlayerPageBackdrop provides readyPageBackdrop,
        ) {
        val captureAndShareScreenshot = com.android.purebilibili.feature.video.ui.components.rememberVideoScreenshotAction()
        BangumiPlayerOverlayHost(
            gestureSeekPositionProvider = {
                seekPreviewPosition.takeIf { gestureMode == BangumiGestureMode.Seek }
            },
            viewportWidthDp = maxWidth.value.toInt(),
            player = exoPlayer,
            danmakuManager = danmakuManager,
            features = features.copy(
                isFlippedHorizontal = features.isFlippedHorizontal && !requiresHdrSurface,
                isFlippedVertical = features.isFlippedVertical && !requiresHdrSurface,
                onFlipHorizontal = {
                    if (requiresHdrSurface) onShowMessage(context.getString(R.string.w12_pgm_hdr_mirror_unsupported))
                    else features.onFlipHorizontal()
                },
                onFlipVertical = {
                    if (requiresHdrSurface) onShowMessage(context.getString(R.string.w12_pgm_hdr_flip_unsupported))
                    else features.onFlipVertical()
                },
            ),
            seasonId = seasonId,
            epId = epId,
            title = title,
            subtitle = subtitle,
            bvid = bvid,
            aid = aid,
            cid = cid,
            videoshotData = videoshotData,
            coverUrl = coverUrl,
            currentVideoUrl = currentVideoUrl,
            currentAudioUrl = currentAudioUrl,
            debugInfo = debugInfo,
            isVisible = showControls && !waitingForManualStart &&
                gestureMode == BangumiGestureMode.None && !features.isInPipMode,
            onToggleVisible = { showControls = !showControls },
            isFullscreen = isFullscreen,
            isScreenLocked = isScreenLocked,
            onLockToggle = { isScreenLocked = !isScreenLocked },
            currentQuality = currentQuality,
            acceptQuality = acceptQuality,
            acceptDescription = acceptDescription,
            isLoggedIn = isLoggedIn,
            isVip = isVip,
            onQualityChange = onQualityChange,
            requestedAudioQuality = requestedAudioQuality,
            selectedAudioQuality = selectedAudioQuality,
            availableAudioQualities = availableAudioQualities,
            onAudioQualityChange = onAudioQualityChange,
            onPlaybackSpeedChange = onSpeedChange,
            onBack = onBack,
            onToggleFullscreen = onToggleFullscreen,
            danmakuEnabled = danmakuEnabled,
            onDanmakuToggle = onDanmakuToggle,
            danmakuOpacity = danmakuOpacity,
            danmakuFontScale = danmakuFontScale,
            danmakuSpeed = danmakuSpeed,
            danmakuDisplayArea = danmakuDisplayArea,
            danmakuMergeDuplicates = danmakuMergeDuplicates,
            danmakuDuplicateMergeWindowMs = danmakuDuplicateMergeWindowMs,
            danmakuDuplicateMergeCountThreshold = danmakuDuplicateMergeCountThreshold,
            onDanmakuOpacityChange = onDanmakuOpacityChange,
            onDanmakuFontScaleChange = onDanmakuFontScaleChange,
            onDanmakuSpeedChange = onDanmakuSpeedChange,
            onDanmakuDisplayAreaChange = onDanmakuDisplayAreaChange,
            onDanmakuMergeDuplicatesChange = onDanmakuMergeDuplicatesChange,
            onDanmakuDuplicateMergeWindowMsChange = onDanmakuDuplicateMergeWindowMsChange,
            onDanmakuDuplicateMergeCountThresholdChange = onDanmakuDuplicateMergeCountThresholdChange,
            currentAspectRatio = currentAspectRatio,
            onAspectRatioChange = { currentAspectRatio = it },
            pages = pages,
            currentPageIndex = currentPageIndex,
            onPageSelect = onPageSelect,
            isLiked = isLiked,
            likeStatusKnown = likeStatusKnown,
            coinCount = coinCount,
            onToggleLike = onToggleLike,
            onCoin = onCoin,
            onCaptureScreenshot = {
                val playerView = playerViewRef
                if (playerView == null) {
                    onShowMessage(context.getString(R.string.w12_screenshot_failed_retry))
                    return@BangumiPlayerOverlayHost
                }
                captureAndShareScreenshot(playerView, exoPlayer.videoSize.width, exoPlayer.videoSize.height,
                    subtitle.ifBlank { title.ifBlank { "bangumi" } })
            },
            onReloadVideo = onReloadVideo,
            enhancementEnabled = videoEnhancementEnabled,
            enhancementAvailable = enhancementGlesAvailable,
            enhancementBypassReason = enhancementBypassReason,
            videoEnhancementAlgorithm = enhancementConfig.algorithm,
            onEnhancementToggle = { enabled ->
                enhancementPipelineFailed = false
                videoEnhancementSessionOverride = enabled
                scope.launch {
                    if (enabled && enhancementPluginInfo?.enabled != true) {
                        PluginManager.setEnabled(BuiltinPluginIds.VIDEO_ENHANCEMENT, true)
                    }
                    enhancementPlugin?.rememberCurrentVideoEnabled(enabled)
                }
            },
            onVideoEnhancementAlgorithmChange = { algorithm ->
                enhancementPlugin?.setAlgorithm(algorithm)
            },
            onShowMessage = onShowMessage
        )

        if (!features.isInPipMode) {
            val decoderContext = androidx.compose.ui.platform.LocalContext.current
            val decoderState by remember(exoPlayer) {
                com.android.purebilibili.core.player.VideoDecoderDiagnostics.observe(exoPlayer)
            }.collectAsStateWithLifecycle()
            val effectiveBangumiDebugInfo = remember(decoderContext, debugInfo, decoderState) {
                debugInfo.copy(
                    videoDecoder = decoderState.decoderName.ifBlank { debugInfo.videoDecoder },
                    videoDecoderType = decoderState.kind.localizedLabel(decoderContext),
                    videoDecoderPreference = decoderState.preference,
                    videoDecoderFallbackReason = decoderState.fallbackReason,
                    videoDecoderDropWarning = decoderState.dropRateWarning,
                )
            }
            var bangumiSoftwareOverloadVisible by remember(seasonId, epId, cid) { mutableStateOf(false) }
            val bangumiBannerTopPadding = if (isFullscreen) 56.dp else 44.dp
            val bangumiUseGlass = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.playerGlassEnabled &&
                com.android.purebilibili.feature.video.ui.overlay.LocalPlayerPageBackdrop.current != null
            com.android.purebilibili.feature.video.ui.overlay.SoftwareDecodeOverloadOverlayHost(
                bvid = bvid.ifBlank { "bangumi:$seasonId:$epId" },
                cid = cid.takeIf { it > 0L } ?: epId,
                debugInfo = effectiveBangumiDebugInfo,
                currentQuality = currentQuality,
                qualityIds = acceptQuality,
                qualityLabels = acceptDescription,
                switchableQualityIds = emptyList(),
                isScreenLocked = isScreenLocked,
                suppressTransientOverlays = false,
                onQualitySelected = { index ->
                    acceptQuality.getOrNull(index)?.let(onQualityChange)
                },
                onReloadVideo = onReloadVideo,
                useGlass = bangumiUseGlass,
                onVisibilityChanged = { bangumiSoftwareOverloadVisible = it },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = bangumiBannerTopPadding, start = 12.dp, end = 12.dp),
            )
            com.android.purebilibili.feature.video.ui.overlay.WeakNetworkDegradeOverlayHost(
                player = exoPlayer,
                mediaKey = "bangumi:$seasonId:$epId:$cid",
                currentQuality = currentQuality,
                qualityIds = acceptQuality,
                qualityLabels = acceptDescription,
                isScreenLocked = isScreenLocked,
                suppressedByHigherPriorityBanner = bangumiSoftwareOverloadVisible,
                isBufferingSuppressed = gestureMode == BangumiGestureMode.Seek,
                onSelectLowerQuality = { target -> onQualityChange(target.qualityId) },
                useGlass = bangumiUseGlass,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = bangumiBannerTopPadding, start = 12.dp, end = 12.dp),
            )
        }

        Box(modifier = bangumiTabletopUpperModifier.fillMaxSize()) {
            PlayerLongPressSpeedHint(
                visible = shouldShowLongPressSpeedFeedback(
                    isLongPressing = longPressActive,
                    isPlaybackSurfaceActive = speedGestureEnabled,
                    hintDismissed = speedHintDismissed,
                    hintHidden = playerInteractionSettings.longPressSpeedHintHidden,
                ),
                longPressSpeedLocked = false,
                effectiveLongPressSpeed = speedHintValue,
                longPressSpeedHintScale = playerInteractionSettings.longPressSpeedHintScale,
                longPressSpeedHintAlpha = playerInteractionSettings.longPressSpeedHintAlpha,
                longPressSpeedHintCloseEnabled = playerInteractionSettings.longPressSpeedHintCloseEnabled,
                gestureMotionSpec = remember { resolveVideoGestureMotionSpec() },
                onDismiss = { speedHintDismissed = true },
                modifier = Modifier.align(Alignment.TopCenter).padding(
                    top = if (isFullscreen) statusBarsInsetTopDp.dp + 16.dp else topControlsPaddingTop + 8.dp
                ),
            )
        }
        }
        // 空降助手跳过按钮 (位置调整到进度条上方)
        SponsorSkipButton(
            segment = sponsorSegment,
            visible = showSponsorSkipButton,
            onSkip = onSponsorSkip,
            onDismiss = onSponsorDismiss,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 60.dp, end = 16.dp)  //  向上偏移避免与进度条重叠
        )
    }
}

@Composable
private fun BangumiPlaybackCover(
    coverUrl: String,
    visible: Boolean,
    fadeOnReveal: Boolean,
    isFullscreen: Boolean,
    showPlayButton: Boolean,
    onPlay: () -> Unit,
    statusBarBackdrop: InlineVideoStatusBarState?,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = !LocalComponentMotionEnabled.current ||
        com.android.purebilibili.core.ui.LocalSystemReduceMotion.current
    val revealDuration = resolveVideoPlayerRevealMotionSpec(reducedMotion).surfaceRevealDurationMillis
    val coverAlpha = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (!visible && fadeOnReveal) continuityTween(revealDuration) else snap(),
        label = "bangumiCoverAlpha",
    )
    Box(modifier.graphicsLayer { alpha = coverAlpha.value }) {
        // 保留已加载的封面，返回手势再次隐藏播放面时可以立即显示。
        PageAwareAsyncImage(
            model = remember(coverUrl) { FormatUtils.resolveVideoCoverUrl(coverUrl, useLowQuality = false) },
            contentDescription = null,
            colorFilter = rememberContentImageDimFilter(),
            contentScale = if (isFullscreen) ContentScale.Fit else ContentScale.Crop,
            onSuccess = { success ->
                if (statusBarBackdrop != null) {
                    val bitmap = (success.result.image as? BitmapImage)?.bitmap
                    if (bitmap != null) statusBarBackdrop.coverImage.value = InlineStatusBarImage(bitmap.asImageBitmap())
                }
            },
            modifier = Modifier.matchParentSize().background(Color.Black),
        )
        if (showPlayButton) {
            ManualStartCoverPlayButton(onPlay = onPlay)
        }
    }
}

@Composable
private fun BangumiDanmakuLayer(
    manager: DanmakuManager,
    player: ExoPlayer,
    isPlaying: Boolean,
    isFullscreen: Boolean,
    surfaceVisible: Boolean,
    videoSurfaceView: View?,
    useTextureVideoSurface: Boolean,
    enhancementActive: Boolean,
    pageGlassSupported: Boolean,
    modifier: Modifier = Modifier,
) {
    val renderWorkActive = rememberDanmakuRenderWorkActive(isInPipMode = false)
    val renderingPaused = !surfaceVisible || !renderWorkActive
    val useIndependentSurface = shouldUseIndependentDanmakuSurface(
        useTextureVideoSurface = useTextureVideoSurface,
        enhancementActive = enhancementActive,
        capturePlayerPage = pageGlassSupported,
        isInPipMode = false,
    )
    val targetFrameRateHz = rememberPlayerDanmakuTargetFrameRateHz(
        player = player,
        isPlaying = isPlaying && !renderingPaused,
        videoSurfaceView = videoSurfaceView,
    )
    val viewportModifier = if (pageGlassSupported) modifier.graphicsLayer() else modifier
    DanmakuViewportHost(viewportModifier) { viewport ->
        VideoDanmakuRenderSurface(
            manager = manager,
            viewport = viewport,
            useFullscreenTextSize = isFullscreen,
            renderingPaused = renderingPaused,
            useIndependentSurface = useIndependentSurface,
            surfaceVisible = surfaceVisible,
            targetFrameRateHz = targetFrameRateHz,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * 可拖动的迷你进度条（竖屏模式） - 紧凑样式
 */
@Composable
fun BangumiMiniProgressBar(
    player: ExoPlayer,
    modifier: Modifier = Modifier
) {
    var progress by remember { mutableFloatStateOf(0f) }
    var bufferedProgress by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }

    // 定期更新进度
    LaunchedEffect(player) {
        while (true) {
            if (player.duration > 0 && !isDragging) {
                progress = player.currentPosition.toFloat() / player.duration
                bufferedProgress = player.bufferedPosition.toFloat() / player.duration
            }
            kotlinx.coroutines.delay(200)
        }
    }

    Box(
        modifier = modifier
            .height(12.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                    val seekPosition = (fraction * player.duration).toLong()
                    player.seekTo(seekPosition)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragProgress = (offset.x / size.width).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        val seekPosition = (dragProgress * player.duration).toLong()
                        player.seekTo(seekPosition)
                        isDragging = false
                    },
                    onDragCancel = { isDragging = false },
                    onDrag = { _, dragAmount ->
                        dragProgress = (dragProgress + dragAmount.x / size.width).coerceIn(0f, 1f)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // 进度条容器 - 实际显示的细条
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(MediaContrastPalette.Track)
        ) {
            // 缓冲进度
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(bufferedProgress.coerceIn(0f, 1f))
                    .background(Color.White.copy(alpha = 0.3f))
            )
            // 播放进度
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((if (isDragging) dragProgress else progress).coerceIn(0f, 1f))
                    .background(AppContentColors.accent())
            )
        }
    }
}

/**
 * 番剧画质选择菜单
 */
@Composable
fun BangumiQualityMenu(
    qualities: List<String>,
    qualityIds: List<Int>,
    currentQualityId: Int,
    onQualitySelected: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val vipTag = stringResource(R.string.w12_vip)
    fun getQualityTag(qn: Int): String? {
        return when (qn) {
            127, 126, 125, 120, 116, 112 -> vipTag
            else -> null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        AppSurface(
            modifier = Modifier
                .widthIn(min = 200.dp, max = 280.dp)
                .clip(AppShapes.container(ContainerLevel.Card))
                .clickable(enabled = false) {},
            color = AppSurfaceTokens.cardContainer(),
            shape = AppShapes.container(ContainerLevel.Card),
            tonalElevation = 8.dp
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                AppText(
                    text = stringResource(R.string.w12_quality_select),
                    color = AppContentColors.primaryText(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
                AppHorizontalDivider(color = AppSurfaceTokens.divider())

                qualities.forEachIndexed { index, quality ->
                    val qn = qualityIds.getOrNull(index) ?: 0
                    val isSelected = qn == currentQualityId
                    val tag = getQualityTag(qn)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onQualitySelected(qn) }
                            .background(if (isSelected) AppContentColors.accent().copy(alpha = 0.15f) else Color.Transparent)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppText(
                            text = quality,
                            color = if (isSelected) AppContentColors.link() else AppContentColors.primaryText(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )

                        if (tag != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            AppSurface(
                                color = AppContentColors.accent(),
                                shape = AppShapes.container(ContainerLevel.Tag)
                            ) {
                                AppText(
                                    text = tag,
                                    color = AppContentColors.onAccent(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        if (isSelected) {
                            AppIcon(
                                Icons.Outlined.Check,
                                contentDescription = null,
                                tint = AppContentColors.accent(),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 *  [优化] 细进度条组件 - 参考普通视频播放器的 VideoProgressBar 样式
 * 3dp 高度的细进度条，带圆角和可拖动的圆点滑块
 */
@Composable
fun BangumiSlimProgressBar(
    progress: Float,
    onProgressChange: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }
    var tempProgress by remember { mutableFloatStateOf(progress) }
    val primaryColor = AppContentColors.accent()

    // 同步外部进度
    LaunchedEffect(progress) {
        if (!isDragging) {
            tempProgress = progress
        }
    }

    val displayProgress = if (isDragging) tempProgress else progress

    Box(
        modifier = modifier
            .height(48.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val newProgress = (offset.x / size.width).coerceIn(0f, 1f)
                    onProgressChange(newProgress)
                    onSeekFinished()
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        tempProgress = (offset.x / size.width).coerceIn(0f, 1f)
                        onProgressChange(tempProgress)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        tempProgress = (change.position.x / size.width).coerceIn(0f, 1f)
                        onProgressChange(tempProgress)
                    },
                    onDragEnd = {
                        isDragging = false
                        onSeekFinished()
                    },
                    onDragCancel = {
                        isDragging = false
                        tempProgress = progress
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // 背景轨道
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(Color.White.copy(alpha = 0.3f), AppShapes.container(ContainerLevel.Micro))
        )

        // 当前进度
        Box(
            modifier = Modifier
                .fillMaxWidth(displayProgress.coerceIn(0f, 1f))
                .height(3.dp)
                .background(primaryColor, AppShapes.container(ContainerLevel.Micro))
        )

        // 滑块（圆点）- 拖动时放大
        Box(
            modifier = Modifier
                .fillMaxWidth(displayProgress.coerceIn(0f, 1f))
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(if (isDragging) 16.dp else 12.dp)
                    .offset { IntOffset(x = (if (isDragging) 8.dp else 6.dp).roundToPx(), y = 0) }
                    .background(primaryColor, androidx.compose.foundation.shape.CircleShape)
            )
        }
    }
}
