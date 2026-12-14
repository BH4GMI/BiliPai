package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.BuiltinPlugin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.plugin.PluginStore
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.feature.enhancement.decodeVideoEnhancementConfig
import com.android.purebilibili.feature.enhancement.encodeVideoEnhancementConfig
import com.android.purebilibili.feature.enhancement.resolveConfigAfterRememberAcrossVideosChange
import com.android.purebilibili.feature.enhancement.resolveConfigAfterVideoEnhancementToggle
import com.android.purebilibili.feature.enhancement.npu.NpuEnhancementNative
import com.android.purebilibili.feature.video.ui.components.VideoEnhancementSettingsSection
import com.android.purebilibili.plugin.sdk.PluginCapabilityManifest
import com.android.purebilibili.plugin.sdk.VideoEnhancementAlgorithm
import com.android.purebilibili.plugin.sdk.VideoEnhancementConfig
import com.android.purebilibili.plugin.sdk.VideoEnhancementPluginApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

private const val TAG = "VideoEnhancementPlugin"

/**
 * 画质增强是内置插件：插件层负责配置和可见性，播放器输出仍由 VideoOutputRouter 管理。
 */
class VideoEnhancementPlugin : BuiltinPlugin, VideoEnhancementPluginApi {

    override val id: String = BuiltinPluginIds.VIDEO_ENHANCEMENT
    override val name: String get() = localizedString(R.string.w15_a4k_plugin_name, "画质增强")
    override val description: String
        get() = if (NetworkModule.appContext?.let(NpuEnhancementNative::anyAvailable) == true) {
            localizedString(
                R.string.w15_a4k_plugin_desc_npu,
                "CuNNy 2×8、RAVU Zoom R2 与 NPU SDR 转 HDR，可单独开启，也可叠加使用。"
            )
        } else {
            localizedString(R.string.w15_a4k_plugin_desc, "提供 CuNNy 2×8 与 RAVU Zoom R2 实时超分")
        }
    override val version: String = "0.5.0"
    override val author: String get() = localizedString(R.string.w15_author_bilipai, "BiliPai项目组")
    override val icon: ImageVector = Icons.Outlined.HighQuality
    override val capabilityManifest: PluginCapabilityManifest = PluginCapabilityManifest(
        pluginId = id,
        displayName = name,
        version = version,
        apiVersion = 1,
        entryClassName = VideoEnhancementPlugin::class.java.name,
        capabilities = emptySet()
    )

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val configSaveMutex = Mutex()
    private var config = VideoEnhancementConfig()
    private val configLoadGuard = com.android.purebilibili.feature.enhancement.VideoEnhancementConfigLoadGuard()
    private val _configState = MutableStateFlow(config)
    override val configState: StateFlow<VideoEnhancementConfig> = _configState.asStateFlow()

    override suspend fun onEnable() {
        loadConfig()
        Logger.d(TAG, "画质增强插件已启用")
    }

    override fun setAlgorithm(algorithm: VideoEnhancementAlgorithm) {
        updateConfig(config.copy(algorithm = algorithm))
    }

    override fun setRememberAcrossVideos(enabled: Boolean, currentVideoEnabled: Boolean) {
        updateConfig(
            resolveConfigAfterRememberAcrossVideosChange(
                config = config,
                rememberAcrossVideos = enabled,
                currentVideoEnabled = currentVideoEnabled
            )
        )
    }

    override fun rememberCurrentVideoEnabled(enabled: Boolean) {
        updateConfig(resolveConfigAfterVideoEnhancementToggle(config, enabled))
    }

    private fun updateConfig(value: VideoEnhancementConfig) {
        if (config == value) return
        configLoadGuard.markLocalChange()
        config = value
        _configState.value = value
        ioScope.launch {
            runCatching {
                configSaveMutex.withLock {
                    // Persist the latest snapshot in write order, not a stale queued setter value.
                    PluginStore.setConfigJson(
                        context = PluginManager.getContext(),
                        pluginId = id,
                        configJson = encodeVideoEnhancementConfig(_configState.value)
                    )
                }
            }.onFailure { error ->
                Logger.e(TAG, "保存画质增强配置失败", error)
            }
        }
    }

    private suspend fun loadConfig() {
        val loadedConfig = runCatching {
            val raw = PluginStore.getConfigJson(PluginManager.getContext(), id)
            if (raw.isNullOrBlank()) {
                VideoEnhancementConfig()
            } else {
                decodeVideoEnhancementConfig(raw)
            }
        }.onFailure { error ->
            Logger.e(TAG, "读取画质增强配置失败", error)
        }.getOrDefault(VideoEnhancementConfig())
        if (!configLoadGuard.shouldApplyLoadedConfig()) {
            Logger.d(TAG, "保留本次进程中刚修改的画质增强配置")
            return
        }
        config = loadedConfig
        _configState.value = config
    }

    @Composable
    override fun SettingsContent() {
        // 插件页顶部已有插件总开关，这里只渲染具体增强项。
        VideoEnhancementSettingsSection(showPluginToggle = false)
    }
}
