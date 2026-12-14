package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import com.android.purebilibili.feature.enhancement.VideoEnhancementBypassReason
import com.android.purebilibili.feature.enhancement.npu.NpuEnhancementNative
import com.android.purebilibili.feature.enhancement.shouldConfirmRememberAcrossVideosChange
import com.android.purebilibili.feature.settings.SettingsIconRole
import com.android.purebilibili.feature.settings.SettingsItemAnchor
import com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon
import com.android.purebilibili.plugin.sdk.VideoEnhancementAlgorithm
import com.android.purebilibili.plugin.sdk.VideoEnhancementConfig
import com.android.purebilibili.plugin.sdk.VideoEnhancementPluginApi
import kotlinx.coroutines.launch

@Composable
internal fun VideoEnhancementAlgorithmOptions(
    algorithm: VideoEnhancementAlgorithm,
    onAlgorithmChange: (VideoEnhancementAlgorithm) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        VideoEnhancementAlgorithm.entries.forEach { value ->
            AppFilterChip(
                selected = algorithm == value,
                onClick = { onAlgorithmChange(value) },
                label = {
                    AppText(
                        when (value) {
                            VideoEnhancementAlgorithm.CUNNY_2X8 -> stringResource(R.string.cunny_label)
                            VideoEnhancementAlgorithm.RAVU_ZOOM_R2 -> stringResource(R.string.ravu_label)
                        }
                    )
                }
            )
        }
    }
}

/**
 * 统一的画质增强设置内容：
 * -「设置 → 播放器与画质 → 画质增强」传入 showPluginToggle = true；
 * -「插件管理 → 画质增强」传入 showPluginToggle = false（顶部已有插件总开关）。
 * 非 NPU 设备不显示任何 NPU / SDR 转 HDR 入口。
 */
@Composable
internal fun VideoEnhancementSettingsSection(
    showPluginToggle: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val plugins by PluginManager.pluginsFlow.collectAsStateWithLifecycle()
    val pluginInfo = plugins.firstOrNull { it.plugin.id == BuiltinPluginIds.VIDEO_ENHANCEMENT }
    val plugin = PluginManager.getPlugin(VideoEnhancementPluginApi::class)
    val configSnapshot = if (plugin != null) {
        plugin.configState.collectAsStateWithLifecycle().value
    } else {
        VideoEnhancementConfig()
    }
    val pluginEnabled = pluginInfo?.enabled == true
    val hasItm = remember(context) { NpuEnhancementNative.itmAvailable(context) }
    var showRememberWarning by remember { mutableStateOf(false) }

    val qualityIcon = rememberSettingsSemanticIcon(SettingsIconRole.AUTO_HIGHEST_QUALITY)
    val rememberIcon = rememberSettingsSemanticIcon(SettingsIconRole.REMEMBER_FILTER_STATE)

    Column(modifier = modifier.fillMaxWidth()) {
        if (showPluginToggle) {
            SettingsItemAnchor("playback.video_enhancement_enabled") {
                AppSwitchPreference(
                    icon = qualityIcon,
                    title = stringResource(R.string.enhancement_upscale_title),
                    subtitle = stringResource(R.string.enhancement_upscale_sub),
                    checked = pluginEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch { PluginManager.setEnabled(BuiltinPluginIds.VIDEO_ENHANCEMENT, enabled) }
                    },
                    iconTint = AppContentColors.secondaryText(),
                )
            }
        }
        if (!showPluginToggle || pluginEnabled) {
            if (showPluginToggle) AppPreferenceDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(
                    stringResource(R.string.w15_a4k_algo),
                    style = MaterialTheme.typography.titleSmall,
                )
                VideoEnhancementAlgorithmOptions(
                    algorithm = configSnapshot.algorithm,
                    onAlgorithmChange = { algo -> plugin?.setAlgorithm(algo) },
                )
                AppText(
                    text = stringResource(R.string.w15_a4k_bypass_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            AppPreferenceDivider()
            AppSwitchPreference(
                icon = rememberIcon,
                title = stringResource(R.string.w15_a4k_remember_toggle),
                subtitle = if (configSnapshot.rememberAcrossVideos) {
                    stringResource(R.string.w15_a4k_remember_on_sub)
                } else {
                    stringResource(R.string.w15_a4k_remember_off_sub)
                },
                checked = configSnapshot.rememberAcrossVideos,
                onCheckedChange = { requestedValue ->
                    if (
                        shouldConfirmRememberAcrossVideosChange(
                            currentValue = configSnapshot.rememberAcrossVideos,
                            requestedValue = requestedValue,
                        )
                    ) {
                        showRememberWarning = true
                    } else {
                        plugin?.setRememberAcrossVideos(
                            enabled = requestedValue,
                            currentVideoEnabled = false,
                        )
                    }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }

        if (hasItm) {
            AppPreferenceDivider()
            val itmEnabled by remember(context) { SettingsManager.getItmHdrEnabled(context) }
                .collectAsStateWithLifecycle(initialValue = false)
            SettingsItemAnchor("playback.itm_hdr_enabled") {
                AppSwitchPreference(
                    icon = qualityIcon,
                    title = stringResource(R.string.itm_hdr_title),
                    subtitle = stringResource(R.string.itm_hdr_hint),
                    checked = itmEnabled,
                    onCheckedChange = { scope.launch { SettingsManager.setItmHdrEnabled(context, it) } },
                    iconTint = AppContentColors.secondaryText(),
                )
            }
            if (itmEnabled) {
                ItmHdrTuningSection(icon = qualityIcon)
            }
        }
    }

    if (showRememberWarning) {
        AppAlertDialog(
            onDismissRequest = { showRememberWarning = false },
            title = { AppText(stringResource(R.string.w15_a4k_remember_dialog_title)) },
            text = { AppText(stringResource(R.string.w15_a4k_remember_dialog_body)) },
            confirmButton = {
                AppTextButton(
                    onClick = {
                        plugin?.setRememberAcrossVideos(
                            enabled = true,
                            currentVideoEnabled = false,
                        )
                        showRememberWarning = false
                    }
                ) {
                    AppText(stringResource(R.string.w15_a4k_enable_memory))
                }
            },
            dismissButton = {
                AppTextButton(onClick = { showRememberWarning = false }) {
                    AppText(stringResource(R.string.w15_cancel))
                }
            }
        )
    }
}

internal fun resolveVideoEnhancementSettingsSubtitle(
    enabled: Boolean,
    available: Boolean,
    bypassReason: VideoEnhancementBypassReason,
    context: android.content.Context? = com.android.purebilibili.core.network.NetworkModule.appContext,
): String {
    fun s(id: Int, fb: String) = context?.getString(id) ?: fb
    if (!available) return s(R.string.w10v_gles3_unsupported, "当前设备不支持 OpenGL ES 3.0")
    if (!enabled) return s(R.string.w10v_off, "关闭")
    return when (bypassReason) {
        VideoEnhancementBypassReason.NONE -> s(R.string.w10v_enabled, "已启用")
        VideoEnhancementBypassReason.HDR_OR_DOLBY_VISION -> s(R.string.w10v_bypass_hdr, "HDR / 杜比视界使用原始输出")
        VideoEnhancementBypassReason.PICTURE_IN_PICTURE -> s(R.string.w10v_bypass_pip, "小窗模式使用原始输出")
        VideoEnhancementBypassReason.AUDIO_ONLY -> s(R.string.w10v_bypass_audio_only, "音频模式使用原始输出")
        VideoEnhancementBypassReason.HOST_NOT_STARTED -> s(R.string.w10v_bypass_background, "后台时使用原始输出")
        VideoEnhancementBypassReason.GL_UNAVAILABLE -> s(R.string.w10v_bypass_gl_unavailable, "渲染管线不可用")
        VideoEnhancementBypassReason.DISABLED -> s(R.string.w10v_off, "关闭")
    }
}
