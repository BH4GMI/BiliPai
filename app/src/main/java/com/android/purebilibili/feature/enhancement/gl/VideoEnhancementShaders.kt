package com.android.purebilibili.feature.enhancement.gl

/** GLES 3.0 输入转换和最终显示 shader，CNN pass 从 assets 动态适配。 */
internal object VideoEnhancementShaders {
    const val VERTEX = """
        #version 300 es
        in vec2 aPosition;
        in vec2 aTexCoord;
        uniform mat4 uTexMatrix;
        uniform vec2 uFlip;
        uniform vec2 uPositionScale;
        out vec2 vTexCoord;
        void main() {
            vec2 texCoord = aTexCoord;
            if (uFlip.x > 0.5) texCoord.x = 1.0 - texCoord.x;
            if (uFlip.y > 0.5) texCoord.y = 1.0 - texCoord.y;
            vTexCoord = (uTexMatrix * vec4(texCoord, 0.0, 1.0)).xy;
            gl_Position = vec4(aPosition * uPositionScale, 0.0, 1.0);
        }
    """

    const val EXTERNAL_COPY = """
        #version 300 es
        #extension GL_OES_EGL_image_external_essl3 : require
        precision highp float;
        uniform samplerExternalOES uTexture;
        in vec2 vTexCoord;
        out vec4 outColor;
        void main() {
            outColor = texture(uTexture, vTexCoord);
        }
    """

    const val DISPLAY_COPY = """
        #version 300 es
        precision highp float;
        uniform highp sampler2D uTexture;
        uniform bool uSharpen;
        uniform int uHdrMode;
        uniform float uHdrBlend;
        uniform float uHdrStrength;
        uniform float uLocalStrength;
        uniform float uHdrSaturation;
        uniform float uHighlightBoost;
        uniform highp sampler3D uLut3d;
        uniform highp sampler2D uDelta2d;
        in vec2 vTexCoord;
        out vec4 outColor;

        float ditherNoise(vec2 pos) {
            vec3 p3 = fract(vec3(pos.xyx) * 0.1031);
            p3 += dot(p3, p3.yzx + 33.33);
            return fract((p3.x + p3.y) * p3.z);
        }

        vec3 sdrToPqDirect(vec3 sdr) {
            vec3 lin709 = pow(max(sdr, vec3(0.0)), vec3(2.2));
            const mat3 REC709_TO_REC2020 = mat3(
                0.627404, 0.069097, 0.016391,
                0.329283, 0.919540, 0.088013,
                0.043313, 0.011362, 0.895595
            );
            vec3 lin2020 = max(REC709_TO_REC2020 * lin709, vec3(0.0)) * 0.0203;
            const float m1 = 0.1593017578125;
            const float m2 = 78.84375;
            const float c1 = 0.8359375;
            const float c2 = 18.8515625;
            const float c3 = 18.6875;
            vec3 ym = pow(lin2020, vec3(m1));
            return pow((c1 + c2 * ym) / (1.0 + c3 * ym), vec3(m2));
        }

        void main() {
            vec4 center = texture(uTexture, vTexCoord);
            outColor = center;
            if (uSharpen) {
                // 超分结果常被缩回屏幕尺寸。以显示像素为基准取邻域，避免只采到同一条插值边。
                vec2 stepUV = max(fwidth(vTexCoord) * 1.25, 1.0 / vec2(textureSize(uTexture, 0)));
                vec2 dx = vec2(stepUV.x, 0.0);
                vec2 dy = vec2(0.0, stepUV.y);
                const vec3 y = vec3(0.2126, 0.7152, 0.0722);
                float luma = dot(center.rgb, y);
                float left = dot(texture(uTexture, vTexCoord - dx).rgb, y);
                float right = dot(texture(uTexture, vTexCoord + dx).rgb, y);
                float top = dot(texture(uTexture, vTexCoord - dy).rgb, y);
                float bottom = dot(texture(uTexture, vTexCoord + dy).rgb, y);
                float lo = min(luma, min(min(left, right), min(top, bottom)));
                float hi = max(luma, max(max(left, right), max(top, bottom)));
                float contrast = hi - lo;
                float detail = luma - 0.25 * (left + right + top + bottom);
                // 平坦区抑制压缩噪点，高反差字幕和线条逐渐减弱增益，限制亮暗两侧的过冲。
                float gain = 1.65 * smoothstep(0.008, 0.045, contrast)
                             * (1.0 - 0.85 * smoothstep(0.20, 0.65, contrast));
                float margin = min(0.035, contrast * 0.28);
                float delta = clamp(detail * gain, max(-0.075, lo - luma - margin),
                                                   min(0.075, hi - luma + margin));
                outColor.rgb = clamp(center.rgb + delta, 0.0, 1.0);
            }
            if (uHdrMode > 0) {
                vec3 sdr = clamp(outColor.rgb, 0.0, 1.0);
                vec3 pq = sdrToPqDirect(sdr);
                if (uHdrMode == 2 && uHdrBlend > 0.0) {
                    vec3 lutCoord = (0.5 + 16.0 * sdr) / 17.0;
                    vec3 agcm = texture(uLut3d, lutCoord).rgb;
                    vec3 leDelta = texture(uDelta2d, vTexCoord).rgb * uLocalStrength;
                    vec3 hdrNet = clamp(agcm + leDelta, 0.0, 1.0);
                    float mixFactor = clamp(uHdrBlend * uHdrStrength, 0.0, 1.5);
                    pq = clamp(mix(pq, hdrNet, mixFactor), 0.0, 1.0);
                    float pqLuma = dot(pq, vec3(0.2627, 0.6780, 0.0593));
                    pq = clamp(mix(vec3(pqLuma), pq, uHdrSaturation), 0.0, 1.0);
                    float boost = smoothstep(0.50, 0.95, pqLuma) * uHighlightBoost;
                    pq = clamp(pq + vec3(boost), 0.0, 1.0);
                }
                float n1 = ditherNoise(gl_FragCoord.xy);
                float n2 = ditherNoise(gl_FragCoord.xy + vec2(17.0, 31.0));
                pq += (n1 - n2) * (0.5 / 1023.0);
                outColor.rgb = clamp(pq, 0.0, 1.0);
            }
        }
    """
}
