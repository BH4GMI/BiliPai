package com.android.purebilibili.feature.video.danmaku

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertTrue

class FaceOcclusionModelRemovalPolicyTest {

    /** 端侧 OCR 有意引入 ML Kit 文字识别，不属于人脸遮挡模型。 */
    private val allowedMlKitPaths = listOf(
        "feature/video/ocr/",
    )

    @Test
    fun `video feature does not ship mlkit face model code`() {
        val buildText = SourceTextAssertions.read("app/build.gradle.kts")
        val videoSourceRoot = SourceTextAssertions.file(
            "app/src/main/java/com/android/purebilibili/feature/video"
        )

        val offenders = mutableListOf<String>()
        listOf(
            "play-services-mlkit-face-detection",
            "com.google.mlkit.vision.face",
            "FaceDetection",
            "ModuleInstall",
        ).forEach { symbol ->
            if (buildText.contains(symbol)) {
                offenders += "app/build.gradle.kts: face-detection symbol is still present: $symbol"
            }
        }

        videoSourceRoot
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filterNot { file ->
                val normalized = file.invariantSeparatorsPath
                allowedMlKitPaths.any { normalized.contains(it) }
            }
            .forEach { file ->
                file.readLines().forEachIndexed { index, line ->
                    if (
                        line.contains("com.google.mlkit") ||
                        line.contains("ModuleInstall") ||
                        line.contains("FaceDetection")
                    ) {
                        offenders += "${file.path}:${index + 1}: ${line.trim()}"
                    }
                }
            }

        assertTrue(
            offenders.isEmpty(),
            "ML Kit face model code should not be present:\n" + offenders.joinToString("\n")
        )
    }
}
