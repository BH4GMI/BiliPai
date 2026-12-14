#include "CunnyGraph.h"
#include "HdrTvNetGraph.h"
#include <GLES3/gl3.h>
#include <jni.h>
#include <memory>
#include <chrono>
#include <algorithm>
#include <cstdlib>
#include <cstring>
#if defined(__ARM_NEON)
#include <arm_neon.h>
#endif

namespace {
constexpr auto vertex = R"(#version 300 es
void main() {
    gl_Position = vec4(gl_VertexID == 1 ? 3.0 : -1.0, gl_VertexID == 2 ? 3.0 : -1.0, 0, 1);
})";

// RGBA8 readback is portable. Pack two FP16 pixels per texel in little-endian order.
constexpr auto packLuma = R"(#version 300 es
precision highp float;
precision highp int;
uniform sampler2D prev;
out vec4 color;
float luma(ivec2 p) {
    ivec2 pixel = clamp(p - 4, ivec2(0), textureSize(prev,0)-1);
    return dot(texelFetch(prev,pixel,0).rgb,vec3(0.2126,0.7152,0.0722));
}
void main() {
    ivec2 p = ivec2(gl_FragCoord.xy)*ivec2(2,1);
    uint bits = packHalf2x16(vec2(luma(p),luma(p+ivec2(1,0))));
    color = vec4((uvec4(bits) >> uvec4(0,8,16,24)) & 255u)/255.0;
})";

constexpr auto upscale = R"(#version 300 es
precision highp float;
precision highp int;
uniform highp sampler2D prev;
uniform highp sampler2D residual;
out vec4 color;
void main() {
    ivec2 p = ivec2(gl_FragCoord.xy);
    vec4 values = texelFetch(residual,p/2+4,0);
    float detail = tanh(values[2*(p.y%2)+p.x%2]);
    vec2 uv = gl_FragCoord.xy / (2.0*vec2(textureSize(prev,0)));
    color = vec4(clamp(texture(prev,uv).rgb + detail,0.0,1.0),1.0);
})";

constexpr auto downsampleItm = R"(#version 300 es
precision highp float;
uniform sampler2D prev;
uniform vec2 invSize;
out vec4 color;
void main() {
    vec2 uv = gl_FragCoord.xy * invSize;
    color = vec4(clamp(texture(prev, uv).rgb, 0.0, 1.0), 1.0);
})";

GLuint program(const char* fragment) {
    GLuint result = glCreateProgram();
    for (GLenum type : {GL_VERTEX_SHADER, GL_FRAGMENT_SHADER}) {
        GLuint shader = glCreateShader(type);
        const char* source = type == GL_VERTEX_SHADER ? vertex : fragment;
        glShaderSource(shader, 1, &source, nullptr);
        glCompileShader(shader);
        glAttachShader(result, shader);
        glDeleteShader(shader);
    }
    glLinkProgram(result);
    GLint linked = 0;
    glGetProgramiv(result, GL_LINK_STATUS, &linked);
    if (!linked) {
        char message[512]{};
        glGetProgramInfoLog(result, sizeof(message), nullptr, message);
        glDeleteProgram(result);
        throw std::runtime_error(message);
    }
    glUseProgram(result);
    glUniform1i(glGetUniformLocation(result, "prev"), 0);
    glUniform1i(glGetUniformLocation(result, "residual"), 2);
    return result;
}

struct Pipeline {
    NpuSession session;
    int width = 0, height = 0;
    struct Readback {
        GLuint buffer = 0;
        GLsync fence = nullptr;

        void release() {
            if (fence) glDeleteSync(fence);
            if (buffer) glDeleteBuffers(1, &buffer);
            fence = nullptr;
            buffer = 0;
        }
    };
    std::vector<Readback> readbacks;
    // 双缓冲读回：本帧读上一帧的 PBO，同时把本帧写进另一块，避免等 GPU 完成。
    int readSlot = 0;
    GLuint inputProgram = 0, outputProgram = 0, residual = 0;
    bool itm = false;
    // GL 线程只做一次 RGBA8 拷贝，取样与 FP16 转换放到 HTP 工作线程。
    std::vector<uint8_t> stagingRgba;
    // QNN 输出的 LUT 是 RGB 紧排，补成 RGBA 后 GL 能按 8 字节像素直传，不再由驱动重排。
    std::vector<uint16_t> lutRgba;
    static constexpr int LUT_DIM = 17;
    // 帧间差分网格：16×9 块足以分辨「整帧静止」「嘴部/字幕微动」「大范围运动」。
    static constexpr int GRID_COLS = 16;
    static constexpr int GRID_ROWS = 9;
    // 上一次真正跑完 NPU 推理的帧，用来发现慢推镜头/缓慢淡入这类累积变化。
    std::vector<uint8_t> hdrRefRgba;
    // 上一次读回的帧，用来给出超分局部重算需要的精确脏矩形。
    std::vector<uint8_t> prevRgba;
    bool hasHdrRef = false;
    bool hasPrev = false;
    // 微动帧每 MICRO_INFER_STRIDE 帧才真正推理一次，其余帧复用上一次的 LUT。
    static constexpr int MICRO_INFER_STRIDE = 4;
    int microSkipCount = 0;

    using Clock = std::chrono::steady_clock;

    static jlong micros(Clock::time_point started) {
        return std::chrono::duration_cast<std::chrono::microseconds>(Clock::now() - started).count();
    }

    void init() {
        if (itm) {
            inputProgram = program(downsampleItm);
            readbacks.resize(2);
            readSlot = 0;
            stagingRgba.resize(static_cast<size_t>(width) * height * 4);
            lutRgba.assign(static_cast<size_t>(LUT_DIM) * LUT_DIM * LUT_DIM * 4u, 0);
            hdrRefRgba.resize(static_cast<size_t>(width) * height * 4);
            prevRgba.resize(static_cast<size_t>(width) * height * 4);
            hasHdrRef = false;
            hasPrev = false;
            microSkipCount = 0;
            check(glGetError(), "GL itm init");
            return;
        }
        inputProgram = program(packLuma);
        outputProgram = program(upscale);
        glGenTextures(1, &residual);
        glBindTexture(GL_TEXTURE_2D, residual);
        glTexStorage2D(GL_TEXTURE_2D, 1, GL_RGBA16F, width, height);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        check(glGetError(), "GL init");
    }

    jlong infer() {
        const auto started = Clock::now();
        session.execute();
        return micros(started);
    }

    // RGBA8 -> RGB FP16 (1/255)，在 HTP 工作线程执行，避免占用 GL 线程。
    static void toFp16(const uint8_t* rgba, __fp16* dst, size_t pixels) {
        size_t i = 0;
#if defined(__ARM_NEON) && defined(__ARM_FEATURE_FP16_VECTOR_ARITHMETIC)
        const float16x8_t scale = vdupq_n_f16(static_cast<__fp16>(1.0f / 255.0f));
        for (; i + 8 <= pixels; i += 8) {
            const uint8x8x4_t px = vld4_u8(rgba + i * 4);
            float16x8x3_t out;
            out.val[0] = vmulq_f16(vcvtq_f16_u16(vmovl_u8(px.val[0])), scale);
            out.val[1] = vmulq_f16(vcvtq_f16_u16(vmovl_u8(px.val[1])), scale);
            out.val[2] = vmulq_f16(vcvtq_f16_u16(vmovl_u8(px.val[2])), scale);
            vst3q_f16(dst + i * 3, out);
        }
#endif
        constexpr float inv255 = 1.0f / 255.0f;
        for (; i < pixels; ++i) {
            dst[i * 3 + 0] = static_cast<__fp16>(rgba[i * 4 + 0] * inv255);
            dst[i * 3 + 1] = static_cast<__fp16>(rgba[i * 4 + 1] * inv255);
            dst[i * 3 + 2] = static_cast<__fp16>(rgba[i * 4 + 2] * inv255);
        }
    }

    // 负数返回值表示本帧跳过 NPU 推理：bit63=1，bit1~2 motion，bit3~7 左列，
    // bit8~12 上边行，bit13~17 右列（不含），bit18~22 下边行（不含）。
    // 正数是推理微秒数，两者永不冲突。
    static jlong skipResult(int motion, int minCol, int minRow, int maxColExcl, int maxRowExcl) {
        return static_cast<jlong>((1ULL << 63)
            | (static_cast<uint64_t>(motion & 3) << 1)
            | (static_cast<uint64_t>(minCol & 31) << 3)
            | (static_cast<uint64_t>(minRow & 31) << 8)
            | (static_cast<uint64_t>(maxColExcl & 31) << 13)
            | (static_cast<uint64_t>(maxRowExcl & 31) << 18));
    }

    jlong inferItm(jboolean force) {
        // 帧间差分在 HTP 工作线程完成，GL 线程不再参与任何像素比较。
        const jlong analysis = analyzeItmMotion();
        const int motion = static_cast<int>((analysis >> 1) & 3);
        const int minCol = static_cast<int>((analysis >> 3) & 31);
        const int minRow = static_cast<int>((analysis >> 8) & 31);
        const int maxCol = static_cast<int>((analysis >> 13) & 31);
        const int maxRow = static_cast<int>((analysis >> 18) & 31);
        // 静止帧：画面没变，沿用上一次的 LUT，不推理也不刷新参考帧。
        if (!force && motion == 0 && hasHdrRef) {
            return skipResult(0, minCol, minRow, maxCol, maxRow);
        }
        // 微动帧（嘴部/字幕小幅变化）：按步长降频推理，保证累积变化能被追上。
        if (!force && motion == 1 && hasHdrRef && microSkipCount < MICRO_INFER_STRIDE - 1) {
            ++microSkipCount;
            return skipResult(1, minCol, minRow, maxCol, maxRow);
        }
        microSkipCount = 0;
        // 只有真正推理的帧才成为 HDR 参考帧，被跳过的帧不刷新它。
        std::memcpy(hdrRefRgba.data(), stagingRgba.data(), stagingRgba.size());
        hasHdrRef = true;
        toFp16(stagingRgba.data(), reinterpret_cast<__fp16*>(session.buffers[0]),
               static_cast<size_t>(width) * height);
        const auto started = Clock::now();
        session.execute();
        const jlong elapsed = micros(started);
        const auto* lut = reinterpret_cast<const uint16_t*>(session.buffers[1]);
        const size_t pixels = static_cast<size_t>(LUT_DIM) * LUT_DIM * LUT_DIM;
        for (size_t i = 0; i < pixels; ++i) {
            lutRgba[i * 4 + 0] = lut[i * 3 + 0];
            lutRgba[i * 4 + 1] = lut[i * 3 + 1];
            lutRgba[i * 4 + 2] = lut[i * 3 + 2];
        }
        return elapsed;
    }

    // CuNNy: luminance packing for the HTP graph, readback straight into the shared buffer.
    jlong packCunny(int sourceTex, int packedFbo) {
        const int w = width / 2, h = height;
        const auto started = Clock::now();
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, sourceTex);
        glBindFramebuffer(GL_FRAMEBUFFER, packedFbo);
        glViewport(0, 0, w, h);
        glUseProgram(inputProgram);
        const bool dither = glIsEnabled(GL_DITHER);
        if (dither) glDisable(GL_DITHER);
        glDrawArrays(GL_TRIANGLES, 0, 3);
        if (dither) glEnable(GL_DITHER);
        glReadPixels(0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, session.buffers[0]);
        glActiveTexture(GL_TEXTURE0);
        check(glGetError(), "packCunny");
        return micros(started);
    }

    jlong composeCunny(int sourceTex, int target, int outputWidth, int outputHeight) {
        const auto started = Clock::now();
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, sourceTex);
        glActiveTexture(GL_TEXTURE2);
        glBindTexture(GL_TEXTURE_2D, residual);
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, width, height,
                        GL_RGBA, GL_HALF_FLOAT, session.buffers[1]);
        glBindFramebuffer(GL_FRAMEBUFFER, target);
        glViewport(0, 0, outputWidth, outputHeight);
        glUseProgram(outputProgram);
        glDrawArrays(GL_TRIANGLES, 0, 3);
        glActiveTexture(GL_TEXTURE0);
        check(glGetError(), "composeCunny");
        return micros(started);
    }

    // 采样步进 2 像素的块内平均 RGB 绝对差（0~255）。stagingRgba 的 alpha 恒为 255，
    // 所以 4 字节 RGBA 直接相减时 alpha 不会引入误差。
    static float blockDiff(const uint8_t* a, const uint8_t* b, int stride,
                           int x0, int y0, int x1, int y1) {
        uint32_t sum = 0;
        int count = 0;
        for (int y = y0; y < y1; y += 4) {
            const uint8_t* ra = a + static_cast<size_t>(y) * stride;
            const uint8_t* rb = b + static_cast<size_t>(y) * stride;
            int x = x0;
#if defined(__ARM_NEON)
            for (; x + 4 <= x1; x += 4) {
                const uint8x16_t diff = vabdq_u8(vld1q_u8(ra + x * 4), vld1q_u8(rb + x * 4));
                sum += vaddlvq_u16(vpaddlq_u8(diff));
                count += 4;
            }
#endif
            for (; x < x1; ++x) {
                const uint8_t* pa = ra + x * 4;
                const uint8_t* pb = rb + x * 4;
                for (int c = 0; c < 3; ++c) {
                    sum += static_cast<uint32_t>(std::abs(pa[c] - pb[c]));
                }
                count += 1;
            }
        }
        if (count == 0) return 0.0f;
        return static_cast<float>(sum) / (3.0f * static_cast<float>(count));
    }

    // bit0 = collected，bit1~2 = motion（0 静止 / 1 微动 / 2 运动），
    // bit3~7 脏区左列，bit8~12 上边行，bit13~17 右列（不含），bit18~22 下边行（不含），
    // bit23~30 本帧变化块数（超分保守调整用）。
    static jlong packMotion(int motion, int minCol, int minRow, int maxColExcl, int maxRowExcl,
                            int changedBlocks) {
        return 1L
            | (static_cast<jlong>(motion & 3) << 1)
            | (static_cast<jlong>(minCol & 31) << 3)
            | (static_cast<jlong>(minRow & 31) << 8)
            | (static_cast<jlong>(maxColExcl & 31) << 13)
            | (static_cast<jlong>(maxRowExcl & 31) << 18)
            | (static_cast<jlong>(changedBlocks & 0xFF) << 23);
    }

    // 同时与「上次推理的参考帧」和「上一帧」做差分：
    // 参考帧负责发现缓慢累积变化，上一帧负责给出超分需要重算的局部范围。
    jlong analyzeItmMotion() {
        if (!hasHdrRef || !hasPrev) {
            std::memcpy(prevRgba.data(), stagingRgba.data(), stagingRgba.size());
            hasPrev = true;
            return packMotion(2, 0, 0, GRID_COLS, GRID_ROWS, GRID_COLS * GRID_ROWS);
        }
        const int stride = width * 4;
        const uint8_t* cur = stagingRgba.data();
        float totalHdr = 0.0f;
        int totalWeight = 0;
        float maxHdrBlock = 0.0f;
        int hdrChanged = 0;
        int stepChanged = 0;
        int hMinCol = GRID_COLS, hMinRow = GRID_ROWS, hMaxCol = 0, hMaxRow = 0;
        int sMinCol = GRID_COLS, sMinRow = GRID_ROWS, sMaxCol = 0, sMaxRow = 0;
        for (int row = 0; row < GRID_ROWS; ++row) {
            const int y0 = row * height / GRID_ROWS;
            const int y1 = (row + 1) * height / GRID_ROWS;
            for (int col = 0; col < GRID_COLS; ++col) {
                const int x0 = col * width / GRID_COLS;
                const int x1 = (col + 1) * width / GRID_COLS;
                const int weight = (x1 - x0) * ((y1 - y0 + 1) / 4);
                const float hdrDiff = blockDiff(cur, hdrRefRgba.data(), stride, x0, y0, x1, y1);
                const float stepDiff = blockDiff(cur, prevRgba.data(), stride, x0, y0, x1, y1);
                totalHdr += hdrDiff * static_cast<float>(weight);
                totalWeight += weight;
                if (hdrDiff > maxHdrBlock) maxHdrBlock = hdrDiff;
                if (hdrDiff >= 2.0f) {
                    ++hdrChanged;
                    hMinCol = std::min(hMinCol, col);
                    hMinRow = std::min(hMinRow, row);
                    hMaxCol = std::max(hMaxCol, col + 1);
                    hMaxRow = std::max(hMaxRow, row + 1);
                }
                if (stepDiff >= 1.5f) {
                    ++stepChanged;
                    sMinCol = std::min(sMinCol, col);
                    sMinRow = std::min(sMinRow, row);
                    sMaxCol = std::max(sMaxCol, col + 1);
                    sMaxRow = std::max(sMaxRow, row + 1);
                }
            }
        }
        const float hdrMean = totalWeight > 0 ? totalHdr / static_cast<float>(totalWeight) : 0.0f;
        int motion;
        if (hdrChanged == 0 && hdrMean < 0.8f && stepChanged == 0) {
            motion = 0;
        } else if (hdrChanged <= 22 && hdrMean < 2.5f && maxHdrBlock < 22.0f) {
            motion = 1;
        } else {
            motion = 2;
        }
        int minCol = sMinCol, minRow = sMinRow, maxCol = sMaxCol, maxRow = sMaxRow;
        // 相邻帧几乎没变化但对比参考帧有累积时，用 HDR 变化块定位；仍为空则按全屏处理。
        if (stepChanged == 0 && motion != 0) {
            minCol = hMinCol;
            minRow = hMinRow;
            maxCol = hMaxCol;
            maxRow = hMaxRow;
        }
        if (minCol >= maxCol || minRow >= maxRow) {
            minCol = 0;
            minRow = 0;
            maxCol = GRID_COLS;
            maxRow = GRID_ROWS;
        }
        const int changed = motion == 0 ? 0 : stepChanged > 0 ? stepChanged : hdrChanged;
        std::memcpy(prevRgba.data(), stagingRgba.data(), stagingRgba.size());
        return packMotion(motion, minCol, minRow, maxCol, maxRow, changed);
    }

    // Two-slot async readback: 本帧取上一帧的像素（正是残差图对应的那一帧），
    // 同时把本帧写进另一块 PBO，两个方向都不会等 GPU 完成。
    jlong packItm(int sourceTex, int fbo) {
        auto& read = readbacks.at(readSlot);
        bool collected = false;
        if (read.fence) {
            const GLenum state = glClientWaitSync(read.fence, 0, 0);
            if (state == GL_TIMEOUT_EXPIRED) return 0;
            check(state == GL_WAIT_FAILED, "itm readback wait");
            glDeleteSync(read.fence);
            read.fence = nullptr;
            const size_t rgbaBytes = static_cast<size_t>(width) * height * 4;
            glBindBuffer(GL_PIXEL_PACK_BUFFER, read.buffer);
            const auto* src = static_cast<const uint8_t*>(
                glMapBufferRange(GL_PIXEL_PACK_BUFFER, 0, rgbaBytes, GL_MAP_READ_BIT));
            if (src) {
                std::memcpy(stagingRgba.data(), src, rgbaBytes);
                collected = true;
            }
            const bool unmapped = src && glUnmapBuffer(GL_PIXEL_PACK_BUFFER);
            glBindBuffer(GL_PIXEL_PACK_BUFFER, 0);
            check(!unmapped, "itm readback map");
        }

        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, sourceTex);
        glBindFramebuffer(GL_FRAMEBUFFER, fbo);
        glViewport(0, 0, width, height);
        glUseProgram(inputProgram);
        glUniform2f(glGetUniformLocation(inputProgram, "invSize"), 1.0f / width, 1.0f / height);
        glDrawArrays(GL_TRIANGLES, 0, 3);
        const size_t rgbaBytes = static_cast<size_t>(width) * height * 4;
        auto& next = readbacks.at(readSlot ^ 1);
        if (!next.buffer) {
            glGenBuffers(1, &next.buffer);
            glBindBuffer(GL_PIXEL_PACK_BUFFER, next.buffer);
            glBufferData(GL_PIXEL_PACK_BUFFER, rgbaBytes, nullptr, GL_STREAM_READ);
        } else {
            glBindBuffer(GL_PIXEL_PACK_BUFFER, next.buffer);
        }
        glReadPixels(0, 0, width, height, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
        glBindBuffer(GL_PIXEL_PACK_BUFFER, 0);
        next.fence = glFenceSync(GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
        glFlush();
        readSlot ^= 1;
        check(!next.fence || glGetError(), "packItm");
        return collected ? 1L : 0L;
    }

    jlong uploadItm(int lut3dTex, int delta2dTex) {
        const auto started = Clock::now();
        glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
        glBindTexture(GL_TEXTURE_3D, lut3dTex);
        glTexSubImage3D(GL_TEXTURE_3D, 0, 0, 0, 0, LUT_DIM, LUT_DIM, LUT_DIM,
                        GL_RGBA, GL_HALF_FLOAT, lutRgba.data());
        glBindTexture(GL_TEXTURE_2D, delta2dTex);
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, width, height, GL_RGBA, GL_HALF_FLOAT, session.buffers[2]);
        glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
        check(glGetError(), "uploadItm");
        return micros(started);
    }

    void releaseGl() {
        for (auto& read : readbacks) read.release();
        if (inputProgram) glDeleteProgram(inputProgram);
        if (outputProgram) glDeleteProgram(outputProgram);
        if (residual) glDeleteTextures(1, &residual);
        inputProgram = outputProgram = residual = 0;
    }
};

template <typename F>
jlong runNpu(JNIEnv* env, jlong handle, F operation) {
    try {
        return operation(*reinterpret_cast<Pipeline*>(handle));
    } catch (const std::exception& e) {
        env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), e.what());
        return 0;
    }
}

jlong openPipeline(JNIEnv* env, jstring dir, jbyteArray data, jint width, jint height, bool itm) {
    const char* path = env->GetStringUTFChars(dir, nullptr);
    if (!path) return 0;
    setenv("ADSP_LIBRARY_PATH", path, 1);
    // 缓存的 context binary 就放在同一个 code_cache 目录，路径要先拷成 std::string 再释放。
    const std::string cacheDir(path);
    env->ReleaseStringUTFChars(dir, path);
    try {
        auto pipeline = std::make_unique<Pipeline>();
        std::vector<char> model(env->GetArrayLength(data));
        env->GetByteArrayRegion(data, 0, model.size(), reinterpret_cast<jbyte*>(model.data()));
        check(width < 1 || height < 1 || width > 1928 || height > 1928, "model shape");
        pipeline->itm = itm;
        pipeline->width = width;
        pipeline->height = height;
        pipeline->session.init(std::move(model), width, height,
                               itm ? NpuSession::Mode::HDRTVNET : NpuSession::Mode::CUNNY, cacheDir);
        return reinterpret_cast<jlong>(pipeline.release());
    } catch (const std::exception& e) {
        env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), e.what());
        return 0;
    }
}
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_android_purebilibili_feature_enhancement_npu_NpuEnhancementNative_openCunny(
        JNIEnv* env, jobject, jstring dir, jbyteArray data, jint width, jint height) {
    return openPipeline(env, dir, data, width, height, false);
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_android_purebilibili_feature_enhancement_npu_NpuEnhancementNative_openItm(
        JNIEnv* env, jobject, jstring dir, jbyteArray data, jint width, jint height) {
    return openPipeline(env, dir, data, width, height, true);
}

extern "C" JNIEXPORT void JNICALL
Java_com_android_purebilibili_feature_enhancement_npu_NpuEnhancementNative_prepareGl(
        JNIEnv* env, jobject, jlong handle) {
    runNpu(env, handle, [](Pipeline& pipeline) { pipeline.init(); return 0; });
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_android_purebilibili_feature_enhancement_npu_NpuEnhancementNative_packCunny(
        JNIEnv* env, jobject, jlong handle, jint sourceTex, jint packedFbo) {
    return runNpu(env, handle, [&](Pipeline& pipeline) {
        return pipeline.packCunny(sourceTex, packedFbo);
    });
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_android_purebilibili_feature_enhancement_npu_NpuEnhancementNative_inferCunny(
        JNIEnv* env, jobject, jlong handle) {
    return runNpu(env, handle, [](Pipeline& pipeline) { return pipeline.infer(); });
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_android_purebilibili_feature_enhancement_npu_NpuEnhancementNative_composeCunny(
        JNIEnv* env, jobject, jlong handle, jint sourceTex, jint target, jint width, jint height) {
    return runNpu(env, handle, [&](Pipeline& pipeline) {
        return pipeline.composeCunny(sourceTex, target, width, height);
    });
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_android_purebilibili_feature_enhancement_npu_NpuEnhancementNative_packItm(
        JNIEnv* env, jobject, jlong handle, jint sourceTex, jint fbo) {
    return runNpu(env, handle, [&](Pipeline& pipeline) {
        return pipeline.packItm(sourceTex, fbo);
    });
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_android_purebilibili_feature_enhancement_npu_NpuEnhancementNative_inferItm(
        JNIEnv* env, jobject, jlong handle, jboolean force) {
    return runNpu(env, handle, [&](Pipeline& pipeline) { return pipeline.inferItm(force); });
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_android_purebilibili_feature_enhancement_npu_NpuEnhancementNative_uploadItm(
        JNIEnv* env, jobject, jlong handle, jint lut3dTex, jint delta2dTex) {
    return runNpu(env, handle, [&](Pipeline& pipeline) {
        return pipeline.uploadItm(lut3dTex, delta2dTex);
    });
}

extern "C" JNIEXPORT void JNICALL
Java_com_android_purebilibili_feature_enhancement_npu_NpuEnhancementNative_releaseGl(
        JNIEnv*, jobject, jlong handle) {
    reinterpret_cast<Pipeline*>(handle)->releaseGl();
}

extern "C" JNIEXPORT void JNICALL
Java_com_android_purebilibili_feature_enhancement_npu_NpuEnhancementNative_close(
        JNIEnv*, jobject, jlong handle) {
    delete reinterpret_cast<Pipeline*>(handle);
}
