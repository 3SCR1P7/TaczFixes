#version 150
#moj_import <taczfixes:barrel_heat.glsl>
#moj_import <taczfixes:gun_effects.glsl>
// 窄光晕 + 宽光晕合成到主目标(一次全屏 pass)。
// 遮挡: 模糊链把每个像素的光源深度留在 alpha 里, 这里和场景深度比较, 前景(手臂等)比光源近时
// 光晕就衰减掉 —— 只在模糊前按光源像素剔除是不够的, 光晕本身会从旁边漏到前景上。
uniform sampler2D Sampler0;
uniform sampler2D Wide;
uniform sampler2D SceneDepth;
uniform sampler2D NarrowDepth;
uniform sampler2D WideDepth;
uniform sampler2D OutlineDepth;
uniform sampler2D HeatMask;
uniform int HasHeat;
uniform float Strength;
uniform float WideStrength;
uniform int ReticleOnly;
uniform int HasSeparateDepth;
uniform int StrictDepth;
// 发光包围盒裁剪: ScissorRect = (x0, y0, x1, y1) 像素(左下原点), ScissorFade 边缘淡出宽度。
uniform vec4 ScissorRect;
uniform float ScissorFade;
uniform int HasScissor;
in vec2 texCoord;
out vec4 fragColor;

// blurDepth 为模糊后的光源窗口深度(0 表示附近没有光源)。场景比光源近就判定被遮挡。
float occlusion(float sceneDepth, float blurDepth) {
    if (blurDepth <= 0.0) {
        return 1.0;
    }
    return smoothstep(-0.06, -0.01, sceneDepth - blurDepth);
}

float worldOcclusion(float sceneDepth, vec4 bloom) {
    float light = dot(bloom.rgb, vec3(1.0 / 3.0));
    if (light <= 0.0) {
        return 0.0;
    }
    float sourceProximity = bloom.a / light;
    float sceneProximity = sqrt(sqrt(max(1.0 - sceneDepth, 0.0)));
    return smoothstep(-0.0015, -0.0005, sourceProximity - sceneProximity);
}

void main() {
    bool insideScope = HasScopeMask != 0 && texelFetch(ScopeMask, ivec2(gl_FragCoord.xy), 0).r > 0.5;
    if (insideScope != (ReticleOnly != 0)) {
        discard;
    }
    // Match the direct heat contributions of gun_pbr (0.25 + 0.65) at full resolution.
    vec3 heat = vec3(0.0);
    if (HasHeat != 0) {
        heat = barrelRadiance(texelFetch(HeatMask, ivec2(gl_FragCoord.xy), 0).a) * 0.90;
        if (Strength == 0.0) {
            fragColor = vec4(heat, 0.0);
            return;
        }
    }
    float sceneDepth = texture(SceneDepth, texCoord).r;
    vec4 narrow = texture(Sampler0, texCoord);
    // Temporal smoothing keeps only color. Otherwise the blur texture already carries depth.
    float narrowDepth = HasSeparateDepth != 0 ? texture(NarrowDepth, texCoord).a : narrow.a;
    float narrowVisibility = ReticleOnly != 0 ? 1.0
            : StrictDepth != 0 ? worldOcclusion(sceneDepth, narrow) : occlusion(sceneDepth, narrowDepth);
    vec3 color = narrow.rgb * Strength * narrowVisibility;
    // 没开宽泛光层时连采样都省掉。
    if (WideStrength > 0.0) {
        vec4 wide = texture(Wide, texCoord);
        float wideDepth = HasSeparateDepth != 0 ? texture(WideDepth, texCoord).a : wide.a;
        float wideVisibility = ReticleOnly != 0 ? 1.0
                : StrictDepth != 0 ? worldOcclusion(sceneDepth, wide) : occlusion(sceneDepth, wideDepth);
        color += wide.rgb * WideStrength * wideVisibility;
    }
    color = color * 1.6 + heat;
    // 在裁剪矩形边缘做平滑淡出, 避免硬切出一条跳动的亮线。
    if (HasScissor != 0) {
        float edge = min(min(gl_FragCoord.x - ScissorRect.x, ScissorRect.z - gl_FragCoord.x),
                         min(gl_FragCoord.y - ScissorRect.y, ScissorRect.w - gl_FragCoord.y));
        float fade = clamp(edge / max(ScissorFade, 1.0), 0.0, 1.0);
        color *= fade * fade * (3.0 - 2.0 * fade);
    }
    // Sharp effects use premultiplied coverage. Bloom alone stays additive.
    if (HasCosmetics != 0 && ReticleOnly == 0) {
        ivec2 pixel = ivec2(gl_FragCoord.xy);
        vec4 data = texelFetch(OutlineDepth, pixel, 0);
        float depth = unpackDepth(data);
        if (CosmeticParticles != 0 && gunStyle(data) == 0) {
            float particleDepth;
            vec4 particle = readParticle(pixel, textureSize(OutlineDepth, 0), particleDepth);
            if (particle.a > 0.0) {
                fragColor = vec4(particle.rgb + color, particle.a);
                return;
            }
        } else if (depth > 0.0 && depth <= sceneDepth + 0.000001) {
            vec4 line = gunOutline(OutlineDepth, pixel, data);
            if (line.a > 0.0) {
                fragColor = line;
                return;
            }
        }
    }
    if (max(color.r, max(color.g, color.b)) <= 0.0001) {
        discard;
    }
    fragColor = vec4(color, 0.0);
}
