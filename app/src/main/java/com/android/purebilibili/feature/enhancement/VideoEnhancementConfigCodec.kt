package com.android.purebilibili.feature.enhancement

import com.android.purebilibili.plugin.sdk.VideoEnhancementAlgorithm
import com.android.purebilibili.plugin.sdk.VideoEnhancementConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private val videoEnhancementJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

internal fun encodeVideoEnhancementConfig(config: VideoEnhancementConfig): String {
    return videoEnhancementJson.encodeToString(VideoEnhancementConfig.serializer(), config)
}

/**
 * 历史配置里可能还留着已经下线的算法名（ANIME4K / FSR_1_0）或锐化参数。
 * 这里逐字段读取，遇到未知算法就回落到 CuNNy，绝不因为旧 JSON 抛异常。
 */
internal fun decodeVideoEnhancementConfig(raw: String): VideoEnhancementConfig {
    val fallback = VideoEnhancementConfig()
    val element = runCatching { videoEnhancementJson.parseToJsonElement(raw) }.getOrNull() ?: return fallback
    val obj = runCatching { element.jsonObject }.getOrNull() ?: return fallback
    fun rawValue(key: String): String? = runCatching { obj[key]?.jsonPrimitive?.content }.getOrNull()

    val algorithm = VideoEnhancementAlgorithm.entries
        .firstOrNull { it.name == rawValue("algorithm") } ?: VideoEnhancementAlgorithm.CUNNY_2X8
    fun flag(key: String, default: Boolean): Boolean = when (rawValue(key)) {
        "true" -> true
        "false" -> false
        else -> default
    }
    return VideoEnhancementConfig(
        algorithm = algorithm,
        rememberAcrossVideos = flag("rememberAcrossVideos", fallback.rememberAcrossVideos),
        rememberedEnabled = flag("rememberedEnabled", fallback.rememberedEnabled),
    )
}
