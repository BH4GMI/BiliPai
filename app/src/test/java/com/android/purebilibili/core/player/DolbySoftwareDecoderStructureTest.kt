package com.android.purebilibili.core.player

import com.android.purebilibili.testutil.SourceTextAssertions
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DolbySoftwareDecoderStructureTest {

    @Test
    fun `all independent players enable platform first ffmpeg fallback`() {
        // renderer 配置已上移到播放器工厂层（各页面只调用工厂），因此检查清单
        // 换成真正构造 ExoPlayer 的地方：每个构造点都必须启用
        // EXTENSION_RENDERER_MODE_ON（平台优先 + 软件解码兜底），且不能改成 PREFER。
        val rendererOwners = listOf(
            "app/src/main/java/com/android/purebilibili/feature/video/state/VideoDetailPlayerFactory.kt",
            "app/src/main/java/com/android/purebilibili/feature/bangumi/BangumiPlayerFactory.kt",
            "app/src/main/java/com/android/purebilibili/feature/video/ui/pager/PortraitVideoPager.kt",
            "app/src/main/java/com/android/purebilibili/feature/video/player/MiniPlayerManager.kt",
            "app/src/main/java/com/android/purebilibili/feature/audio/player/BackgroundAudioService.kt",
            "app/src/main/java/com/android/purebilibili/feature/download/OfflineVideoPlayerScreen.kt",
            "core-player/src/main/java/com/android/purebilibili/core/player/SharedPlaybackSession.kt",
        )

        rendererOwners.forEach { path ->
            val source = SourceTextAssertions.read(path)
            assertTrue(source.contains("EXTENSION_RENDERER_MODE_ON"), "$path 必须启用软件解码兜底")
            assertFalse(source.contains("EXTENSION_RENDERER_MODE_PREFER"), "$path 不能改成 PREFER")
        }

        // 页面层仍然委托给这两个工厂，避免出现绕过 renderer 配置的第二条构造路径。
        val videoPlayerState = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/video/state/VideoPlayerState.kt"
        )
        val bangumiScreen = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/bangumi/BangumiPlayerScreen.kt"
        )
        assertTrue(videoPlayerState.contains("createVideoDetailPlayer("))
        assertTrue(bangumiScreen.contains("buildBangumiPlayer("))
    }

    @Test
    fun `app packages the arm64 eac3 decoder module`() {
        val settings = loadRepositoryFile("settings.gradle.kts")
        val appBuild = loadRepositoryFile("app/build.gradle.kts")
        val decoderReadme = loadRepositoryFile("dolby-ffmpeg-decoder/README.md")
        val nativeLibrary = locateRepositoryFile(
            "dolby-ffmpeg-decoder/src/main/jniLibs/arm64-v8a/libffmpegJNI.so"
        )

        assertTrue(settings.contains("include(\":dolby-ffmpeg-decoder\")"))
        assertTrue(appBuild.contains("implementation(project(\":dolby-ffmpeg-decoder\"))"))
        assertTrue(decoderReadme.contains("只显式启用 `eac3`"))
        assertTrue(nativeLibrary.length() > 0L)
    }

    @Test
    fun `software decoder capability changes dolby presentation only when platform decoder is absent`() {
        val mediaUtils = loadRepositoryFile(
            "app/src/main/java/com/android/purebilibili/core/util/MediaUtils.kt"
        )
        val audioPolicy = loadRepositoryFile(
            "app/src/main/java/com/android/purebilibili/feature/video/playback/audio/AudioStreamSelectionPolicy.kt"
        )

        assertTrue(mediaUtils.contains("FfmpegLibrary.supportsFormat(MimeTypes.AUDIO_E_AC3)"))
        assertTrue(
            mediaUtils.contains(
                "!isPlatformDolbyAudioDecoderSupported() && isDolbySoftwareAudioDecoderSupported()"
            )
        )
        assertTrue(audioPolicy.contains("\"杜比音频\" else \"杜比全景声\""))
    }

    private fun loadRepositoryFile(relativePath: String): String {
        return SourceTextAssertions.read(relativePath)
    }

    private fun locateRepositoryFile(relativePath: String): File {
        val target = SourceTextAssertions.file(relativePath)
        require(target.exists()) {
            "Cannot locate $relativePath from ${File(".").absolutePath}"
        }
        return target
    }
}
