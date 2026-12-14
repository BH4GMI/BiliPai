package com.android.purebilibili.feature.enhancement.gl

import android.content.Context
import android.opengl.GLES31.*
import android.util.Log
import com.android.purebilibili.plugin.sdk.VideoEnhancementAlgorithm
import java.nio.ByteBuffer
import kotlin.math.ceil
import kotlin.math.floor

/** Original and interpolated frames share the same immutable compute textures. */
internal class SpatialUpscaler(context: Context) {
    private val assets = context.assets
    private val textures = IntArray(4)
    private val fences = LongArray(2)
    private var nextOutput = 0
    // 局部重算直接覆写最新输出槽，避免另一块旧槽出现撕裂。
    private var lastOutputIndex = -1
    private val offsetLocations = ArrayList<Int>()
    private val limitLocations = ArrayList<Int>()
    private var lastFullLogNs = 0L
    private val programs = ArrayList<Int>()
    private var algorithm: VideoEnhancementAlgorithm? = null
    private var sourceWidth = 0
    private var sourceHeight = 0
    private var outputs = emptyList<FboTarget>()

    private fun compile(name: String): Int {
        val source = assets.open("upscale/$name.comp").bufferedReader().use { it.readText() }
        val shader = glCreateShader(GL_COMPUTE_SHADER)
        val status = IntArray(1)
        try {
            glShaderSource(shader, source)
            glCompileShader(shader)
            glGetShaderiv(shader, GL_COMPILE_STATUS, status, 0)
            check(status[0] != 0) { "$name: ${glGetShaderInfoLog(shader)}" }
            val program = glCreateProgram()
            programs.add(program)
            glAttachShader(program, shader)
            glLinkProgram(program)
            glGetProgramiv(program, GL_LINK_STATUS, status, 0)
            check(status[0] != 0) { "$name: ${glGetProgramInfoLog(program)}" }
            offsetLocations.add(glGetUniformLocation(program, "uOffset"))
            limitLocations.add(glGetUniformLocation(program, "uLimit"))
            return program
        } finally {
            glDeleteShader(shader)
        }
    }

    private fun allocate(index: Int, width: Int, height: Int, format: Int) {
        glBindTexture(GL_TEXTURE_2D, textures[index])
        glTexStorage2D(GL_TEXTURE_2D, 1, format, width, height)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
    }

    fun render(
        input: FboTarget,
        outputWidth: Int,
        outputHeight: Int,
        mode: VideoEnhancementAlgorithm,
        dirtyRegion: DirtyRegion? = null,
    ): FboTarget? {
        val cnn = mode == VideoEnhancementAlgorithm.CUNNY_2X8
        // 小视口也执行选中的重建算法，最终显示阶段再按视口采样。
        val scale = if (cnn) 2.0 else minOf(outputWidth.toDouble() / input.width,
            outputHeight.toDouble() / input.height).coerceIn(1.125, 2.0)
        val width = if (cnn) input.width * 2 else ceil(input.width * scale).toInt()
        val height = if (cnn) input.height * 2 else ceil(input.height * scale).toInt()
        if (algorithm != mode) {
            release()
            if (cnn) repeat(4) { compile("cunny$it") } else compile("ravu")
            algorithm = mode
        }
        logDecision(mode, input.width, input.height, outputWidth, outputHeight, scale)
        if (sourceWidth != input.width || sourceHeight != input.height ||
            outputs.firstOrNull()?.width != width || outputs.firstOrNull()?.height != height
        ) {
            resetQueue()
            glDeleteTextures(textures.size, textures, 0)
            glGenTextures(textures.size, textures, 0)
            if (cnn) {
                allocate(0, width, input.height, GL_RGBA16F)
                allocate(1, width, input.height, GL_RGBA16F)
            } else {
                allocate(0, 18, 2592, GL_RGBA16F)
                val bytes = assets.open("upscale/ravu.lut").use { it.readBytes() }
                val lut = ByteBuffer.allocateDirect(bytes.size).apply { put(bytes); rewind() }
                glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, 18, 2592, GL_RGBA, GL_HALF_FLOAT, lut)
            }
            outputs = List(fences.size) { slot ->
                allocate(2 + slot, width, height, GL_RGBA8)
                FboTarget(0, textures[2 + slot], width, height, FboPrecision.RGBA8)
            }
            sourceWidth = input.width
            sourceHeight = input.height
        }
        // 同一 GL 命令流按序执行。局部重算只覆盖变化的块（含感受野 halo），静止背景沿用上一帧超分结果。
        val partial = dirtyRegion != null && dirtyRegion.areaRatio <= PARTIAL_MAX_AREA &&
            lastOutputIndex in outputs.indices
        val slot = if (partial) lastOutputIndex else nextOutput
        val fence = fences[slot]
        if (fence != 0L) {
            val state = glClientWaitSync(fence, 0, 0L)
            if (state == GL_TIMEOUT_EXPIRED) {
                val now = System.nanoTime()
                if (now - lastFullLogNs >= 1_000_000_000L) {
                    Log.i("SpatialUpscaler", "$mode output queue full, reusing enhanced frame")
                    lastFullLogNs = now
                }
                return null
            }
            check(state != GL_WAIT_FAILED) { "Upscale fence failed: ${glGetError()}" }
            glDeleteSync(fence)
            fences[slot] = 0L
        }
        val output = outputs[slot]
        val regions = resolveRegions(input, width, height, cnn, if (partial) dirtyRegion else null)
        if (regions.all { it.x1 <= it.x0 || it.y1 <= it.y0 }) return output
        glActiveTexture(GL_TEXTURE0)
        glBindTexture(GL_TEXTURE_2D, input.texture)
        glActiveTexture(GL_TEXTURE1)
        for (index in programs.indices) {
            val last = index == programs.lastIndex
            val read = if (cnn && index > 0) textures[(index-1) % 2] else if (cnn) 0 else textures[0]
            val write = if (last) output.texture else textures[index % 2]
            val region = regions[index]
            if (region.x1 <= region.x0 || region.y1 <= region.y0) continue
            glBindTexture(GL_TEXTURE_2D, read)
            glUseProgram(programs[index])
            glBindImageTexture(0, write, 0, false, 0, GL_WRITE_ONLY, if (last) GL_RGBA8 else GL_RGBA16F)
            if (offsetLocations[index] >= 0) glUniform2i(offsetLocations[index], region.x0, region.y0)
            if (limitLocations[index] >= 0) glUniform2i(limitLocations[index], region.x1, region.y1)
            glDispatchCompute(
                (region.x1 - region.x0 + 7) / 8,
                (region.y1 - region.y0 + 7) / 8,
                1,
            )
            glMemoryBarrier(GL_TEXTURE_FETCH_BARRIER_BIT or GL_SHADER_IMAGE_ACCESS_BARRIER_BIT)
        }
        glActiveTexture(GL_TEXTURE0)
        val error = glGetError()
        check(error == GL_NO_ERROR) { "Upscale GL error: $error" }
        fences[slot] = glFenceSync(GL_SYNC_GPU_COMMANDS_COMPLETE, 0)
        check(fences[slot] != 0L) { "Upscale fence allocation failed" }
        if (!partial) {
            lastOutputIndex = slot
            nextOutput = (nextOutput + 1) % fences.size
        }
        return output
    }

    private data class PassRange(val x0: Int, val y0: Int, val x1: Int, val y1: Int)

    /**
     * 局部重算的逐 pass 范围。CuNNy 每层只采上一层 ±1 像素，所以最早一层要向外扩 3 像素；
     * RAVU 单 pass 采样 ±2 输入像素，按输出像素留 4 像素余量。
     */
    private fun resolveRegions(
        input: FboTarget,
        width: Int,
        height: Int,
        cnn: Boolean,
        dirtyRegion: DirtyRegion?,
    ): List<PassRange> {
        if (dirtyRegion == null) {
            val fullW = if (cnn) input.width else width
            val fullH = if (cnn) input.height else height
            val full = PassRange(0, 0, fullW, fullH)
            return List(programs.size) { full }
        }
        if (cnn) {
            val tx0 = floor(dirtyRegion.minU * input.width).toInt().coerceIn(0, input.width)
            val ty0 = floor(dirtyRegion.minV * input.height).toInt().coerceIn(0, input.height)
            val tx1 = ceil(dirtyRegion.maxU * input.width).toInt().coerceIn(0, input.width)
            val ty1 = ceil(dirtyRegion.maxV * input.height).toInt().coerceIn(0, input.height)
            return List(programs.size) { index ->
                val pad = programs.lastIndex - index
                PassRange(
                    x0 = (tx0 - pad).coerceAtLeast(0),
                    y0 = (ty0 - pad).coerceAtLeast(0),
                    x1 = (tx1 + pad).coerceAtMost(input.width),
                    y1 = (ty1 + pad).coerceAtMost(input.height),
                )
            }
        }
        val region = PassRange(
            x0 = (floor(dirtyRegion.minU * width).toInt() - 4).coerceAtLeast(0),
            y0 = (floor(dirtyRegion.minV * height).toInt() - 4).coerceAtLeast(0),
            x1 = (ceil(dirtyRegion.maxU * width).toInt() + 4).coerceAtMost(width),
            y1 = (ceil(dirtyRegion.maxV * height).toInt() + 4).coerceAtMost(height),
        )
        return List(programs.size) { region }
    }

    fun resetQueue() {
        fences.forEach { if (it != 0L) glDeleteSync(it) }
        fences.fill(0L)
        nextOutput = 0
        lastOutputIndex = -1
    }

    fun release(glAlive: Boolean = true) {
        if (glAlive) {
            resetQueue()
            programs.forEach { glDeleteProgram(it) }
            glDeleteTextures(textures.size, textures, 0)
        } else {
            fences.fill(0L)
            nextOutput = 0
            lastOutputIndex = -1
        }
        programs.clear()
        offsetLocations.clear()
        limitLocations.clear()
        textures.fill(0)
        outputs = emptyList()
        lastFullLogNs = 0L
        algorithm = null
        loggedDecision = null
    }

    private var loggedDecision: String? = null

    /** 仅记录实际运行的模型与缩放比例变化。 */
    private fun logDecision(
        mode: VideoEnhancementAlgorithm,
        width: Int,
        height: Int,
        outputWidth: Int,
        outputHeight: Int,
        scale: Double,
    ) {
        val key = "$mode ${width}x$height -> ${outputWidth}x$outputHeight scale=$scale"
        if (key == loggedDecision) return
        loggedDecision = key
        Log.i("SpatialUpscaler", key)
    }
}

/** 局部重算的最大面积占比，超过这个比例全帧重算反而更划算。 */
private const val PARTIAL_MAX_AREA = 0.45f

internal fun shouldRunSpatial(width: Int, height: Int): Boolean =
    maxOf(width, height) <= 1920 && minOf(width, height) <= 1080
