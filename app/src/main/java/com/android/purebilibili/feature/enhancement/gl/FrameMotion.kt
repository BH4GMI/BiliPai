package com.android.purebilibili.feature.enhancement.gl

import android.opengl.GLES30
import kotlin.math.abs

/** 画面与参考帧相比的变化程度，决定这一帧要不要完整跑一遍增强计算。 */
internal enum class FrameMotion { STILL, MICRO, ACTIVE }

/** 需要重算的归一化区域，y 轴与 GL 像素坐标一致（从下往上）。 */
internal data class DirtyRegion(
    val minU: Float,
    val minV: Float,
    val maxU: Float,
    val maxV: Float,
) {
    val areaRatio: Float
        get() = ((maxU - minU).coerceAtLeast(0f) * (maxV - minV).coerceAtLeast(0f)).coerceIn(0f, 1f)
}

/**
 * 解析原生 `inferItm` 返回的「跳过推理」编码（返回值为负数时）：
 * bit63 为跳过标志，bit1~2 运动等级，bit3~7 左列，bit8~12 下边行，bit13~17 右列（不含），
 * bit18~22 上边行（不含）。
 */
internal fun decodeItmInferSkip(result: Long): Pair<FrameMotion, DirtyRegion?> {
    val motion = ((result ushr 1) and 0x3L).toInt()
    if (motion == 0) return FrameMotion.STILL to null
    val minCol = ((result ushr 3) and 0x1FL).toInt()
    val minRow = ((result ushr 8) and 0x1FL).toInt()
    val maxCol = ((result ushr 13) and 0x1FL).toInt()
    val maxRow = ((result ushr 18) and 0x1FL).toInt()
    val level = if (motion == 1) FrameMotion.MICRO else FrameMotion.ACTIVE
    if (maxCol <= minCol || maxRow <= minRow) return level to null
    return level to DirtyRegion(
        minU = minCol / ITM_GRID_COLS.toFloat(),
        minV = minRow / ITM_GRID_ROWS.toFloat(),
        maxU = maxCol / ITM_GRID_COLS.toFloat(),
        maxV = maxRow / ITM_GRID_ROWS.toFloat(),
    )
}

internal const val ITM_GRID_COLS = 16
internal const val ITM_GRID_ROWS = 9

/**
 * 只开超分（没有 NPU HDR 提供读回数据）时用的轻量运动检测：
 * 把源帧缩到 128×72 读回 CPU 做 16×9 分块差分。
 * 与 NPU HDR 链共用「双 PBO 乒乓」结构，一帧的读回永远不阻塞 GL 线程。
 */
internal class FrameMotionDetector {
    private val pool = FboManager()
    private var program = 0
    private var positionAttr = -1
    private var target: FboTarget? = null
    private val buffers = IntArray(2)
    private val fences = LongArray(2)
    private var readSlot = 0
    private val current = ByteArray(THUMB_WIDTH * THUMB_HEIGHT * 4)
    private val previous = ByteArray(THUMB_WIDTH * THUMB_HEIGHT * 4)
    private var hasPrevious = false
    private var stillStreak = 0
    private var pboSource: FboTarget? = null
    private var readySource: FboTarget? = null

    var frameMotion: FrameMotion = FrameMotion.ACTIVE
        private set
    var dirtyRegion: DirtyRegion? = null
        private set

    /** 正在读回 / 正在显示的源帧纹理不能被 FBO 复用。 */
    val protectedTextures: Set<Int>
        get() = buildSet {
            pboSource?.let { add(it.texture) }
            readySource?.let { add(it.texture) }
        }

    fun update(source: FboTarget, newFrame: Boolean): FboTarget {
        if (!newFrame) return readySource ?: source
        ensureResources()
        val slot = readSlot
        val fence = fences[slot]
        if (fence != 0L) {
            val state = GLES30.glClientWaitSync(fence, 0, 0L)
            if (state == GLES30.GL_TIMEOUT_EXPIRED) return readySource ?: source
            GLES30.glDeleteSync(fence)
            fences[slot] = 0L
            val collected = pboSource
            GLES30.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, buffers[slot])
            val mapped = GLES30.glMapBufferRange(
                GLES30.GL_PIXEL_PACK_BUFFER,
                0,
                current.size,
                GLES30.GL_MAP_READ_BIT,
            ) as? java.nio.ByteBuffer
            if (mapped != null) {
                mapped.position(0)
                mapped.get(current)
                GLES30.glUnmapBuffer(GLES30.GL_PIXEL_PACK_BUFFER)
                analyze()
                if (frameMotion != FrameMotion.STILL && collected != null) readySource = collected
            }
            GLES30.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, 0)
        }

        val thumb = target ?: return readySource ?: source
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, thumb.framebuffer)
        GLES30.glViewport(0, 0, THUMB_WIDTH, THUMB_HEIGHT)
        GLES30.glUseProgram(program)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, source.texture)
        GLES30.glVertexAttribPointer(positionAttr, 2, GLES30.GL_FLOAT, false, 0, QUAD)
        GLES30.glEnableVertexAttribArray(positionAttr)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glDisableVertexAttribArray(positionAttr)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)

        val next = readSlot xor 1
        if (buffers[next] == 0) {
            val ids = IntArray(1)
            GLES30.glGenBuffers(1, ids, 0)
            buffers[next] = ids[0]
            GLES30.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, ids[0])
            GLES30.glBufferData(GLES30.GL_PIXEL_PACK_BUFFER, current.size, null, GLES30.GL_STREAM_READ)
        } else {
            GLES30.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, buffers[next])
        }
        GLES30.glReadPixels(
            0,
            0,
            THUMB_WIDTH,
            THUMB_HEIGHT,
            GLES30.GL_RGBA,
            GLES30.GL_UNSIGNED_BYTE,
            0,
        )
        GLES30.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, 0)
        fences[next] = GLES30.glFenceSync(GLES30.GL_SYNC_GPU_COMMANDS_COMPLETE, 0)
        GLES30.glFlush()
        pboSource = source
        readSlot = next
        return readySource ?: source
    }

    fun clearFrameRefs() {
        pboSource = null
        readySource = null
        hasPrevious = false
        stillStreak = 0
        frameMotion = FrameMotion.ACTIVE
        dirtyRegion = null
    }

    fun release(glAlive: Boolean = true) {
        if (glAlive) {
            fences.forEach { if (it != 0L) GLES30.glDeleteSync(it) }
            if (buffers.any { it != 0 }) GLES30.glDeleteBuffers(buffers.size, buffers, 0)
            if (program != 0) GLES30.glDeleteProgram(program)
            pool.release()
        } else {
            pool.abandon()
        }
        fences.fill(0L)
        buffers.fill(0)
        program = 0
        positionAttr = -1
        target = null
        readSlot = 0
        clearFrameRefs()
    }

    private fun ensureResources() {
        if (program == 0) {
            program = compileProgram()
            positionAttr = GLES30.glGetAttribLocation(program, "aPosition")
            GLES30.glUseProgram(program)
            GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uTexture"), 0)
        }
        if (target == null) target = pool.obtain(THUMB_WIDTH, THUMB_HEIGHT, FboPrecision.RGBA8)
    }

    private fun compileProgram(): Int {
        val program = GLES30.glCreateProgram()
        for ((type, source) in listOf(
            GLES30.GL_VERTEX_SHADER to VERTEX_SHADER,
            GLES30.GL_FRAGMENT_SHADER to FRAGMENT_SHADER,
        )) {
            val shader = GLES30.glCreateShader(type)
            GLES30.glShaderSource(shader, source)
            GLES30.glCompileShader(shader)
            val status = IntArray(1)
            GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
            check(status[0] != 0) { "帧差分着色器编译失败：${GLES30.glGetShaderInfoLog(shader)}" }
            GLES30.glAttachShader(program, shader)
            GLES30.glDeleteShader(shader)
        }
        GLES30.glLinkProgram(program)
        val linked = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, linked, 0)
        check(linked[0] != 0) { "帧差分着色器链接失败：${GLES30.glGetProgramInfoLog(program)}" }
        return program
    }

    /** 与上一帧对比：整帧几乎不动就跳过超分，只动了一小块就让超分局部重算。 */
    private fun analyze() {
        if (!hasPrevious) {
            current.copyInto(previous)
            hasPrevious = true
            return
        }
        var minCol = ITM_GRID_COLS
        var minRow = ITM_GRID_ROWS
        var maxCol = 0
        var maxRow = 0
        var changed = 0
        var total = 0f
        var maxBlock = 0f
        for (row in 0 until ITM_GRID_ROWS) {
            for (col in 0 until ITM_GRID_COLS) {
                var sum = 0
                var count = 0
                for (y in row * BLOCK_H until (row + 1) * BLOCK_H) {
                    var index = (y * THUMB_WIDTH + col * BLOCK_W) * 4
                    repeat(BLOCK_W) {
                        sum += abs((current[index].toInt() and 0xFF) - (previous[index].toInt() and 0xFF)) +
                            abs((current[index + 1].toInt() and 0xFF) - (previous[index + 1].toInt() and 0xFF)) +
                            abs((current[index + 2].toInt() and 0xFF) - (previous[index + 2].toInt() and 0xFF))
                        index += 4
                    }
                    count += BLOCK_W
                }
                val diff = sum / (3f * count)
                total += diff
                if (diff > maxBlock) maxBlock = diff
                if (diff >= BLOCK_CHANGED_THRESHOLD) {
                    changed++
                    if (col < minCol) minCol = col
                    if (row < minRow) minRow = row
                    if (col + 1 > maxCol) maxCol = col + 1
                    if (row + 1 > maxRow) maxRow = row + 1
                }
            }
        }
        current.copyInto(previous)
        val mean = total / (ITM_GRID_COLS * ITM_GRID_ROWS)
        when {
            changed == 0 && mean < STILL_MEAN_THRESHOLD -> {
                // 长时间完全静止也要周期性重算一次，避免极慢的淡入淡出被当成静止冻住。
                stillStreak++
                if (stillStreak >= STILL_REFRESH_FRAMES) {
                    stillStreak = 0
                    frameMotion = FrameMotion.ACTIVE
                    dirtyRegion = null
                } else {
                    frameMotion = FrameMotion.STILL
                    dirtyRegion = null
                }
            }
            changed <= MICRO_BLOCK_LIMIT && mean < MICRO_MEAN_THRESHOLD && maxBlock < MICRO_BLOCK_MAX -> {
                stillStreak = 0
                frameMotion = FrameMotion.MICRO
                dirtyRegion = DirtyRegion(
                    minU = minCol / ITM_GRID_COLS.toFloat(),
                    minV = minRow / ITM_GRID_ROWS.toFloat(),
                    maxU = maxCol / ITM_GRID_COLS.toFloat(),
                    maxV = maxRow / ITM_GRID_ROWS.toFloat(),
                )
            }
            else -> {
                stillStreak = 0
                frameMotion = FrameMotion.ACTIVE
                dirtyRegion = null
            }
        }
    }

    private companion object {
        const val THUMB_WIDTH = 128
        const val THUMB_HEIGHT = 72
        const val BLOCK_W = THUMB_WIDTH / ITM_GRID_COLS
        const val BLOCK_H = THUMB_HEIGHT / ITM_GRID_ROWS
        const val BLOCK_CHANGED_THRESHOLD = 3.0f
        const val STILL_MEAN_THRESHOLD = 1.2f
        const val MICRO_BLOCK_LIMIT = 12
        const val MICRO_MEAN_THRESHOLD = 6.0f
        const val MICRO_BLOCK_MAX = 40.0f
        const val STILL_REFRESH_FRAMES = 48

        val QUAD = java.nio.ByteBuffer
            .allocateDirect(4 * 2 * Float.SIZE_BYTES)
            .order(java.nio.ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
                position(0)
            }

        const val VERTEX_SHADER = """#version 300 es
            in vec2 aPosition;
            out vec2 vTexCoord;
            void main() {
                vTexCoord = aPosition * 0.5 + 0.5;
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """

        const val FRAGMENT_SHADER = """#version 300 es
            precision highp float;
            uniform sampler2D uTexture;
            in vec2 vTexCoord;
            out vec4 outColor;
            void main() {
                outColor = vec4(texture(uTexture, vTexCoord).rgb, 1.0);
            }
        """
    }
}
