package com.android.purebilibili.feature.enhancement.gl

internal enum class ItmHdrResolutionMode(
    val id: String,
    val label: String,
    val width: Int,
    val height: Int,
) {
    AUTO("auto", "自动满载", 0, 0),
    R1280_720("1280x720", "1280×720", 1280, 720),
    R1088_616("1088x616", "1088×616", 1088, 616),
    R960_544("960x544", "960×544", 960, 544),
    R864_488("864x488", "864×488", 864, 488),
    R768_432("768x432", "768×432", 768, 432),
    R640_360("640x360", "640×360", 640, 360),
    R480_272("480x272", "480×272", 480, 272);

    companion object {
        fun fromId(id: String?): ItmHdrResolutionMode =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

internal data class ItmHdrConfig(
    val resolutionMode: ItmHdrResolutionMode = ItmHdrResolutionMode.AUTO,
    val strength: Float = 1.0f,
    val localStrength: Float = 1.0f,
    val saturation: Float = 1.0f,
    val highlightBoost: Float = 0.0f,
)
