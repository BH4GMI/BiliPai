package com.android.purebilibili.feature.enhancement.gl

enum class VideoEnhancementDisplayScaleMode {
    FIT,
    CROP,
    STRETCH
}

data class VideoEnhancementDisplayTransform(
    val scaleX: Float,
    val scaleY: Float
)

fun resolveVideoEnhancementDisplayTransform(
    outputWidth: Int,
    outputHeight: Int,
    sourceWidth: Int,
    sourceHeight: Int,
    scaleMode: VideoEnhancementDisplayScaleMode
): VideoEnhancementDisplayTransform {
    if (
        scaleMode == VideoEnhancementDisplayScaleMode.STRETCH ||
        outputWidth <= 0 ||
        outputHeight <= 0 ||
        sourceWidth <= 0 ||
        sourceHeight <= 0
    ) {
        return VideoEnhancementDisplayTransform(scaleX = 1f, scaleY = 1f)
    }

    val outputAspectRatio = outputWidth.toFloat() / outputHeight.toFloat()
    val sourceAspectRatio = sourceWidth.toFloat() / sourceHeight.toFloat()
    if (
        !outputAspectRatio.isFinite() ||
        outputAspectRatio <= 0f ||
        !sourceAspectRatio.isFinite() ||
        sourceAspectRatio <= 0f
    ) {
        return VideoEnhancementDisplayTransform(scaleX = 1f, scaleY = 1f)
    }

    val outputIsWider = outputAspectRatio > sourceAspectRatio
    return when (scaleMode) {
        VideoEnhancementDisplayScaleMode.FIT -> {
            if (outputIsWider) {
                VideoEnhancementDisplayTransform(
                    scaleX = sourceAspectRatio / outputAspectRatio,
                    scaleY = 1f
                )
            } else {
                VideoEnhancementDisplayTransform(
                    scaleX = 1f,
                    scaleY = outputAspectRatio / sourceAspectRatio
                )
            }
        }
        VideoEnhancementDisplayScaleMode.CROP -> {
            if (outputIsWider) {
                VideoEnhancementDisplayTransform(
                    scaleX = 1f,
                    scaleY = outputAspectRatio / sourceAspectRatio
                )
            } else {
                VideoEnhancementDisplayTransform(
                    scaleX = sourceAspectRatio / outputAspectRatio,
                    scaleY = 1f
                )
            }
        }
        VideoEnhancementDisplayScaleMode.STRETCH -> {
            VideoEnhancementDisplayTransform(scaleX = 1f, scaleY = 1f)
        }
    }
}
