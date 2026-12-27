#version 150
#moj_import <fog.glsl>
#moj_import <taczfixes:barrel_heat.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler3;
uniform sampler2D Sampler4;
uniform sampler2D Sampler5;
uniform sampler2D Sampler6;
uniform sampler2D Sampler7;
uniform sampler2D LaserScopeMask;
uniform sampler2D GunOpacityMask;
uniform int OpacityPass;
uniform int PlainLighting;
uniform int ClipLaserToScope;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform mat4 ProjMat;
uniform mat4 SceneSkyProjMat;
uniform int HasNormal;
uniform int HasSpecular;
uniform int FallbackMaterial;
uniform vec4 MaterialProfile;
uniform int EmissionPass;
uniform int GlareDepthTest;
uniform float ReflectionStrength;
uniform float GlareStrength;
uniform float EmissionStrength;
uniform float DefaultRoughness;
uniform float DefaultMetal;
uniform float DefaultReflection;
uniform float EnvStrength;
uniform float Anisotropy;
// 视觉效果配置的金属度/粗糙度增幅: 最终值 = 原值 × (1 + 增幅), 1.0 即 +100%。
uniform float MetalnessBoost;
uniform float RoughnessBoost;
uniform float WetDetail;
uniform float SSRStrength;
// SSR 射线步数(CPU 传 pbr_ssr_steps, 0 = 本帧不跑 SSR)。循环上限用 uniform, 低配可调低。
uniform int SSRSteps;
uniform float SSRMaxDistance;
uniform float SSRHitThickness;
// 主渲染目标尺寸, 用于把 gl_FragCoord 换算成屏幕 UV, 避免每像素调用 textureSize。
uniform vec2 ScreenSize;
uniform float Time;
// 动态迷彩: 由 PbrRenderer 按当前渲染物品的 NBT 逐次绘制写入。
//   CamoIndex    = 当前迷彩序号(0=无), 对应生成程序里的 dispatch 分支
//   CamoStrength = 该迷彩定义的混合强度(0..1)
//   CamoEmissive = 该迷彩定义的自发光倾向(0..1), 亮带同时进泛光
uniform int CamoIndex;
uniform float CamoStrength;
uniform float CamoEmissive;
uniform int CosmeticId;
uniform vec3 CameraPos;
uniform vec3 ViewRotX;
uniform vec3 ViewRotY;
uniform vec3 ViewRotZ;
uniform vec3 CelestialDirection;
uniform vec3 CelestialColor;
uniform vec3 SkyZenith;
uniform vec3 SkyHorizon;
uniform vec3 SunHorizon;
uniform vec2 SunAzimuth;
uniform float SkyAmbient;
uniform float CelestialVisibility;
uniform float SunOcclusion;
uniform float LocalSkyExposure;
uniform float Wetness;
// 1 = 该物体露天接触雨水(或手持/水下), 0 = 被遮挡。由 CPU 用原版 isRainingAt 判定后传入。
uniform float WetSurface;
uniform vec3 LocalLightPos1;
uniform vec3 LocalLightColor1;
uniform float LocalLightStrength1;
uniform vec3 LocalLightPos2;
uniform vec3 LocalLightColor2;
uniform float LocalLightStrength2;
uniform vec3 LocalLightPos3;
uniform vec3 LocalLightColor3;
uniform float LocalLightStrength3;
uniform vec3 LocalLightPos4;
uniform vec3 LocalLightColor4;
uniform float LocalLightStrength4;

in float vertexDistance;
in vec4 vertexColor;
in vec4 rawVertexColor;
in vec4 lightMapColor;
in vec4 overlayColor;
in vec2 texCoord0;
uniform int ChallengeCamo;
in vec3 finishPosition;
in float skyExposure;
in vec3 viewPosition;
in vec3 viewNormal;
flat in int illuminatedGroup;
flat in float barrelHeat;
out vec4 fragColor;
out vec4 fragEmission;
out vec4 fragEmissionDepth;

// 相机朝向(世界->视角空间), 由 CPU 传入。不能从 ModelViewMat 提取:
// 手持枪械的 ModelViewMat 还包含枪械模型自身的旋转, 会让光照方向整体偏转。
mat3 worldToView() { return mat3(ViewRotX, ViewRotY, ViewRotZ); }
vec3 fragWorldPos() { return CameraPos + transpose(worldToView()) * viewPosition; }

// 表面实际接触到的雨水: 由 CPU 在渲染提交时用原版降雨判定(高度图/群系)算好, 不靠光照等级估。
// 手持物由 CPU 直接把 WetSurface 设为 1, 表示按玩家自己的淋雨/入水状态整片湿润。
float surfaceRainGate() { return clamp(WetSurface, 0.0, 1.0); }
float surfaceWetness() { return clamp(Wetness, 0.0, 1.0) * surfaceRainGate(); }
float surfaceWetDetail() { return clamp(WetDetail, 0.0, 1.0) * surfaceRainGate(); }

vec3 safeNormalize(vec3 v) { return v * inversesqrt(max(dot(v, v), 1e-8)); }

// Approximate the angular radius of a local emitter at the shaded surface.
float localLightExtent(vec3 offset) {
    const float radius = 0.35;
    float distanceSq = dot(offset, offset);
    float apparentSize = radius * inversesqrt(distanceSq + radius * radius);
    return min(apparentSize, 0.65) * (1.0 - smoothstep(4.0, 36.0, distanceSq));
}

// The depth attachment is always unblended. Its alpha identifies the complete gun silhouette.
vec4 taczfixesPackDepth(float depth) {
    float d = clamp(depth, 0.0, 1.0) * 255.0;
    float b0 = floor(d);
    d = (d - b0) * 255.0;
    float b1 = floor(d);
    float b2 = floor((d - b1) * 255.0);
    return vec4(b0, b1, b2, float(CosmeticId)) / 255.0;
}

// 法线贴图: 切线基由 UV 导数构造。导数值由 main() 算一次后传入(mappedNormal 与
// tangentBasis 原本各自再算一遍 dFdx/dFdy, 这里去重)。
vec3 mappedNormal(vec3 n, vec2 xy, vec3 dp1, vec3 dp2, vec2 duv1, vec2 duv2) {
    vec3 p2 = cross(dp2, n), p1 = cross(n, dp1);
    vec3 t = p2 * duv1.x + p1 * duv2.x;
    vec3 b = p2 * duv1.y + p1 * duv2.y;
    float scale = inversesqrt(max(max(dot(t, t), dot(b, b)), 1e-12));
    vec3 tangentNormal = vec3(xy, sqrt(max(1.0 - dot(xy, xy), 0.0)));
    return safeNormalize(mat3(t * scale, b * scale, n) * tangentNormal);
}

vec3 metalF0(float code, vec3 albedo) {
    if (code < 230.5) return vec3(0.56, 0.57, 0.58); // iron
    if (code < 231.5) return vec3(1.00, 0.77, 0.34); // gold
    if (code < 232.5) return vec3(0.91, 0.92, 0.92); // aluminium
    if (code < 233.5) return vec3(0.55, 0.56, 0.55); // chrome
    if (code < 234.5) return vec3(0.66, 0.61, 0.53); // copper alloy
    if (code < 235.5) return vec3(0.95, 0.64, 0.54); // copper
    if (code < 236.5) return vec3(0.67, 0.64, 0.59); // platinum
    if (code < 237.5) return vec3(0.95, 0.93, 0.88); // silver
    return albedo;
}

// 由 UV 导数构造切线基, 供各向异性高光使用(拉丝金属沿 U 方向拉长)。导数由 main() 传入。
void tangentBasis(vec3 n, vec3 dp1, vec3 dp2, vec2 duv1, vec2 duv2, out vec3 t, out vec3 b) {
    vec3 tRaw = dp1 * duv2.y - dp2 * duv1.y;
    float len = length(tRaw);
    if (len < 1e-6) {
        vec3 fallback = abs(n.y) > 0.99 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 1.0, 0.0);
        t = safeNormalize(cross(fallback, n));
    } else {
        t = tRaw / len;
    }
    b = safeNormalize(cross(n, t));
    t = safeNormalize(cross(b, n));
}

// 各向异性 GGX 直接高光。aniso 为 0 时退化为普通 GGX。
// wrap > 0 时对 n·l 做包裹, 让侧对光源的面也能分到一部分高光(游戏化处理)。
vec3 specGGX(vec3 n, vec3 v, vec3 t, vec3 b, vec3 l, vec3 lightColor, float intensity,
             vec3 f0, float roughness, float aniso, float wrap) {
    float nl = max((dot(n, l) + wrap) / (1.0 + wrap), 0.0);
    if (nl <= 0.0) return vec3(0.0);
    float nv = max(dot(n, v), 0.001);
    vec3 h = safeNormalize(v + l);
    float nh = max(dot(n, h), 0.0);
    float vh = max(dot(v, h), 0.0);
    float a = max(roughness * roughness, 1e-4);
    float at = max(a * (1.0 + aniso), 1e-3);
    float ab = max(a * (1.0 - aniso), 1e-3);
    float ht = dot(t, h) / at;
    float hb = dot(b, h) / ab;
    float denom = ht * ht + hb * hb + nh * nh;
    float d = 1.0 / max(3.14159265 * at * ab * denom * denom, 1e-6);
    float rp1 = roughness + 1.0;
    float k = rp1 * rp1 * 0.125;
    float g = nv / (nv * (1.0 - k) + k) * nl / (nl * (1.0 - k) + k);
    float fv = 1.0 - vh;
    float fv2 = fv * fv;
    vec3 f = f0 + (1.0 - f0) * (fv2 * fv2 * fv);
    return f * d * g / max(4.0 * nv, 0.001) * lightColor * intensity;
}

// 环境色: 地平线用当前维度雾色(自动含天气/群系), 天顶用真实天空色, 向下取雾色压暗的地面回弹。
vec3 skyEnvironment(vec3 dirWorld) {
    vec3 horizon = mix(FogColor.rgb, SkyHorizon, 0.30);
    vec3 ground = FogColor.rgb * 0.32 + vec3(0.020, 0.018, 0.015);
    vec3 col = dirWorld.y >= 0.0
            ? mix(horizon, SkyZenith, pow(clamp(dirWorld.y, 0.0, 1.0), 0.72))
            : mix(horizon, ground, pow(clamp(-dirWorld.y, 0.0, 1.0), 0.55));
    vec3 flatDir = safeNormalize(vec3(dirWorld.x, 0.0, dirWorld.z) + vec3(1e-5));
    vec3 sunFlat = safeNormalize(vec3(SunAzimuth.x, 0.0, SunAzimuth.y));
    float sunSide = clamp(dot(flatDir, sunFlat) * 0.5 + 0.5, 0.0, 1.0);
    float horizonBand = exp(-abs(dirWorld.y) * 3.5);
    col += SunHorizon * horizonBand * (0.30 + 0.70 * pow(sunSide, 2.5));
    // 室内/洞穴按天空可见度压暗(火把色由局部光项补)。
    col = mix(col * 0.22, col, clamp(LocalSkyExposure * 0.85 + 0.15, 0.0, 1.0));
    return col;
}

// SSR 场景深度以 16 位(RG 两通道)打包进半分辨率场景纹理, 这里还原成 0..1 深度。
float sampleSceneDepth(vec2 uv) {
    vec4 s = texture(Sampler7, uv);
    return s.r + s.g * (1.0 / 255.0);
}

float screenEdgeFade(vec2 uv) {
    vec2 edge = smoothstep(vec2(0.0), vec2(0.05), min(uv, 1.0 - uv));
    return edge.x * edge.y;
}

// 天空在无穷远。用场景的投影矩阵投影反射方向，避免手持模型的 FOV 影响天空采样。
vec4 screenSkyReflection(vec3 direction, float roughness) {
    vec4 clip = SceneSkyProjMat * vec4(direction, 0.0);
    if (clip.w <= 0.05 || abs(ProjMat[2][3]) < 0.5) return vec4(0.0);
    vec2 uv = clip.xy / clip.w * 0.5 + 0.5;
    float edge = screenEdgeFade(uv);
    if (edge <= 0.0) return vec4(0.0);

    vec4 center = texture(Sampler6, uv);
    // 线性过滤后的 alpha 表示天空占比，排除混入几何颜色的采样。
    float visibility = smoothstep(0.97, 1.0, center.a);
    if (visibility <= 0.0) return vec4(0.0);

    vec2 radius = 0.55 * (0.001 + 0.034 * roughness * roughness)
            * abs(vec2(SceneSkyProjMat[0][0], SceneSkyProjMat[1][1])) / clip.w;
    vec3 color = center.rgb * 0.40;
    float totalWeight = 0.40;
    for (int i = 0; i < 4; i++) {
        vec2 axis = i < 2 ? vec2(radius.x, 0.0) : vec2(0.0, radius.y);
        vec2 offset = (i % 2 == 0) ? axis : -axis;
        vec2 sampleUv = uv + offset;
        vec4 sampleColor = texture(Sampler6, sampleUv);
        float weight = 0.15 * smoothstep(0.97, 1.0, sampleColor.a) * screenEdgeFade(sampleUv);
        color += sampleColor.rgb * weight;
        totalWeight += weight;
    }
    return vec4(color / totalWeight, visibility * edge * totalWeight);
}

// 几何反射仅采用通过深度验证的命中。
vec4 screenSpaceReflection(vec3 n, vec3 direction, int steps, float roughness) {
    vec4 result = vec4(0.0);
    float front = -direction.z;
    if (front <= 0.05) return result;
    vec3 pos = viewPosition + n * 0.05;
    vec3 previousFrontPos = pos;
    bool hasPreviousFrontPos = false;
    float stepLen = max(length(viewPosition) * 0.015, 0.2);
    float travelled = 0.05;
    for (int i = 0; i < steps; i++) {
        vec3 stepStartPos = pos;
        pos += direction * stepLen;
        travelled += stepLen;
        if (travelled > SSRMaxDistance) break;
        stepLen *= 1.24;
        vec4 clip = ProjMat * vec4(pos, 1.0);
        if (clip.w <= 0.0) break;
        vec2 uv = clip.xy / clip.w * 0.5 + 0.5;
        if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) break;
        float sceneDepth = sampleSceneDepth(uv);
        float candidateDepth = clip.z / clip.w * 0.5 + 0.5;
        if (candidateDepth >= 1.0) break;
        float thickness = candidateDepth - sceneDepth;
        if (thickness <= 0.0015) {
            previousFrontPos = pos;
            hasPreviousFrontPos = true;
            continue;
        }
        if (thickness < max(0.005, SSRHitThickness)) {
            vec3 lowPos = hasPreviousFrontPos ? previousFrontPos : stepStartPos;
            vec3 highPos = pos;
            vec2 hitUv = uv;
            float hitSceneDepth = sceneDepth;
            float hitThickness = thickness;
            for (int refine = 0; refine < 4; refine++) {
                vec3 midPos = (lowPos + highPos) * 0.5;
                vec4 midClip = ProjMat * vec4(midPos, 1.0);
                if (midClip.w <= 0.0) break;
                vec2 midUv = midClip.xy / midClip.w * 0.5 + 0.5;
                if (midUv.x < 0.0 || midUv.x > 1.0 || midUv.y < 0.0 || midUv.y > 1.0) break;
                float midSceneDepth = sampleSceneDepth(midUv);
                float midCandidateDepth = midClip.z / midClip.w * 0.5 + 0.5;
                float midThickness = midCandidateDepth - midSceneDepth;
                if (midThickness > 0.0015) {
                    highPos = midPos;
                    hitUv = midUv;
                    hitSceneDepth = midSceneDepth;
                    hitThickness = midThickness;
                } else {
                    lowPos = midPos;
                }
            }
            float confidence = screenEdgeFade(hitUv) * (1.0 - smoothstep(0.012, max(0.012, SSRHitThickness * 0.84), hitThickness));
            if (confidence > 0.001) {
                vec3 hitColor = texture(Sampler6, hitUv).rgb;
                // Rough surfaces need a small neighborhood gather. Smooth metal keeps the
                // single hit sample, avoiding four extra color and depth reads per fragment.
                if (roughness > 0.28) {
                    float blurRadius = 0.55 * (0.75 + roughness * roughness * 8.0);
                    vec2 texel = 2.0 / max(ScreenSize, vec2(1.0));
                    float depthTolerance = mix(0.008, 0.060, roughness);
                    vec2 offsetX = vec2(texel.x * blurRadius, 0.0);
                    vec2 offsetY = vec2(0.0, texel.y * blurRadius);
                    vec2 sampleUv0 = clamp(hitUv + offsetX, vec2(0.001), vec2(0.999));
                    vec2 sampleUv1 = clamp(hitUv - offsetX, vec2(0.001), vec2(0.999));
                    float weight0 = exp(-abs(sampleSceneDepth(sampleUv0) - hitSceneDepth) / depthTolerance);
                    float weight1 = exp(-abs(sampleSceneDepth(sampleUv1) - hitSceneDepth) / depthTolerance);
                    float totalWeight = 0.30 + 0.175 * (weight0 + weight1);
                    hitColor = (hitColor * 0.30
                            + texture(Sampler6, sampleUv0).rgb * (0.175 * weight0)
                            + texture(Sampler6, sampleUv1).rgb * (0.175 * weight1)) / totalWeight;
                    if (roughness > 0.58) {
                        vec2 sampleUv2 = clamp(hitUv + offsetY, vec2(0.001), vec2(0.999));
                        vec2 sampleUv3 = clamp(hitUv - offsetY, vec2(0.001), vec2(0.999));
                        float weight2 = exp(-abs(sampleSceneDepth(sampleUv2) - hitSceneDepth) / depthTolerance);
                        float weight3 = exp(-abs(sampleSceneDepth(sampleUv3) - hitSceneDepth) / depthTolerance);
                        float expandedWeight = totalWeight + 0.175 * (weight2 + weight3);
                        hitColor = (hitColor * totalWeight
                                + texture(Sampler6, sampleUv2).rgb * (0.175 * weight2)
                                + texture(Sampler6, sampleUv3).rgb * (0.175 * weight3)) / expandedWeight;
                    }
                }
                return vec4(hitColor, confidence);
            }
        }
    }
    return result;
}

vec3 localAmbientSum() {
    return LocalLightColor1 * LocalLightStrength1 + LocalLightColor2 * LocalLightStrength2
            + LocalLightColor3 * LocalLightStrength3 + LocalLightColor4 * LocalLightStrength4;
}

// 眩光: 比主反光更宽的高光叶, 写入泛光目标后由泛光链路模糊成光晕。
// 光源的视角空间方向由 main() 预先算好传入, 避免这里重复求逆/归一化。
vec3 glareHighlight(vec3 n, vec3 v, float roughness, vec3 f0, vec3 albedo,
                    vec3 lCelV, vec3 l1v, vec3 l2v, vec3 l3v, vec3 l4v) {
    float nv = max(dot(n, v), 0.001);
    float glareRoughness = max(roughness, 0.12);
    float wet = surfaceWetness();
    float weatherGain = mix(1.6, 0.45, wet);
    float gr = clamp(glareRoughness * 1.75, 0.05, 1.0);
    float gr2 = gr * gr;
    float a2 = gr2 * gr2;
    float grp1 = gr + 1.0;
    float k = grp1 * grp1 * 0.125;
    float exposure = min(skyExposure, LocalSkyExposure);
    vec3 sum = vec3(0.0);
    vec3 l = lCelV;
    vec3 h = safeNormalize(v + l);
    float nl = max(dot(n, l), 0.0);
    float nh = max(dot(n, h), 0.0);
    float vh = max(dot(v, h), 0.0);
    float ggxDenom = nh * nh * (a2 - 1.0) + 1.0;
    float d = a2 / max(3.14159265 * ggxDenom * ggxDenom, 1e-6);
    float g = nv / (nv * (1.0 - k) + k) * nl / (nl * (1.0 - k) + k);
    float fv = 1.0 - vh;
    float fv2 = fv * fv;
    vec3 f = f0 + (1.0 - f0) * (fv2 * fv2 * fv);
    sum += f * d * g / max(4.0 * nv, 0.001) * mix(0.35, 1.0, 1.0 - gr)
            * CelestialColor * exposure * exposure * CelestialVisibility * SunOcclusion;
    // 局部光: 强度为 0 的槽位整项为 0, 直接跳过(均匀分支, 同一 draw 内全部像素一致)。
    vec3 localSum = vec3(0.0);
    if (LocalLightStrength1 > 0.0) localSum += LocalLightColor1 * LocalLightStrength1 * max(dot(n, l1v), 0.0);
    if (LocalLightStrength2 > 0.0) localSum += LocalLightColor2 * LocalLightStrength2 * max(dot(n, l2v), 0.0);
    if (LocalLightStrength3 > 0.0) localSum += LocalLightColor3 * LocalLightStrength3 * max(dot(n, l3v), 0.0);
    if (LocalLightStrength4 > 0.0) localSum += LocalLightColor4 * LocalLightStrength4 * max(dot(n, l4v), 0.0);
    sum += localSum * gr * 0.22;
    vec3 result = sum * weatherGain;
    vec3 tint = albedo / max(dot(albedo, vec3(0.299, 0.587, 0.114)), 0.1);
    result *= mix(vec3(1.0), clamp(tint, vec3(0.0), vec3(3.0)), 0.6);
    return result / (1.0 + result * 0.35);
}

// ===== 动态迷彩拼接区(枪包数据驱动)=====
// CamoShaderBuilder 会把下面两个标记之间的内容整段替换成:
//   每条枪包迷彩的片段(#define 重命名) + taczfixesCamoDispatch()
//   片段里用到的工具函数由枪包自己提供, 本模组不再内置。
// 没有任何迷彩时保留这个空实现: 原版 gun_pbr 程序照样能编译, dispatch 永远返回 0。
//<<<TACZFIXES_CAMO_BEGIN>>>
vec4 taczfixesCamoDispatch(vec2 uv, float t) { return vec4(0.0); }
//<<<TACZFIXES_CAMO_END>>>

void main() {
    if (ClipLaserToScope != 0 && texelFetch(LaserScopeMask, ivec2(gl_FragCoord.xy), 0).r > 0.5) {
        discard;
    }
#ifdef TACZFIXES_REACTIVE_FINISH
    if (finishPosition.z > 1.5) {
        if (OpacityPass > 1) discard;
        vec4 sprite = reactiveOrnament(texCoord0, ivec2(finishPosition.xy + 0.5), Time);
        if (sprite.a < 0.14) discard;
        float fade = 1.0 - smoothstep(FogStart, max(FogStart + 0.001, FogEnd), vertexDistance);
        vec4 glow = vec4(sprite.rgb * sprite.a * fade, 1.0);
        vec4 depth = taczfixesPackDepth(gl_FragCoord.z);
        if (EmissionPass != 0) {
            fragColor = glow;
            fragEmission = depth;
        } else {
            fragColor = linear_fog(sprite, vertexDistance, FogStart, FogEnd, FogColor);
            fragEmission = glow;
            fragEmissionDepth = depth;
        }
        return;
    }
#endif
    vec4 base = texture(Sampler0, texCoord0);
    float alpha = base.a * vertexColor.a * ColorModulator.a;
    if (OpacityPass == 0) {
        if (alpha < 0.1) discard;
    } else if (OpacityPass == 1) {
        if (alpha < 0.999) discard;
    } else {
        if (alpha <= 0.0 || alpha >= 0.999) discard;
        if (OpacityPass == 2) {
            fragColor = vec4(alpha, 0.0, 0.0, 1.0);
            return;
        }
        float maximum = texelFetch(GunOpacityMask, ivec2(gl_FragCoord.xy), 0).r;
        // The R8 mask is rounded to the nearest byte. An empty texel cannot occlude this fragment.
        if (alpha + 0.501 / 255.0 < maximum) discard;
    }
    if (PlainLighting != 0) {
        vec4 lit = base * vertexColor * ColorModulator;
        lit.rgb = mix(overlayColor.rgb, lit.rgb, overlayColor.a);
        lit *= lightMapColor;
        fragColor = linear_fog(lit, vertexDistance, FogStart, FogEnd, FogColor);
        return;
    }
    vec3 camoGlow = vec3(0.0);
    vec3 camoFill = vec3(0.0);
    float finishPolish = 0.0;
#ifdef TACZFIXES_CRYSTAL_INLAY
    float finishMetal = 0.0;
#endif
    if (ChallengeCamo != 0) {
        // Reward shaders return paint RGB and a separate, narrow luminous detail mask.
        bool projected = finishPosition.z > 0.5;
        vec4 paint = taczfixesCamoDispatch(projected ? finishPosition.xy : vec2(-1024.0), Time);
        float lum = dot(base.rgb, vec3(0.2126, 0.7152, 0.0722));
        float chroma = max(base.r, max(base.g, base.b)) - min(base.r, min(base.g, base.b));
        float coverage = smoothstep(0.018, 0.13, lum) * (1.0 - smoothstep(0.55, 0.86, lum));
        coverage *= 1.0 - 0.82 * smoothstep(0.16, 0.48, chroma);
        coverage *= CamoStrength * smoothstep(0.60, 0.98, base.a) * (1.0 - float(illuminatedGroup));
        if (!projected) coverage *= 0.46;
        vec3 finish = paint.rgb * (0.51 + 1.12 * lum) + (base.rgb - vec3(lum)) * 0.18;
        finish = clamp(finish, 0.0, 1.0);
        base.rgb = mix(base.rgb, finish, coverage);
        // Lift only the painted contribution when the light map is dim. The luminous
        // strokes retain more light than the pigment, without increasing bloom.
        float minimumLight = min(0.88, CamoEmissive * (0.86 + 0.88 * paint.a));
        camoFill = finish * coverage * max(vec3(minimumLight) - lightMapColor.rgb, vec3(0.0));
        finishPolish = coverage * paint.a;
#ifdef TACZFIXES_CRYSTAL_INLAY
        finishMetal = coverage * rfAlloy;
#endif
        camoGlow = paint.rgb * finishPolish * CamoEmissive;
    } else if (CamoIndex > 0) {
        float camoLum = clamp(dot(base.rgb, vec3(0.2126, 0.7152, 0.0722)), 0.0, 1.0);
        // 贴图明暗同时推动迷彩相位: 凹槽/棱线处的图案被挤到一边, 像刻在金属上而不是盖在表面
        vec2 camoUV = texCoord0 + (camoLum - 0.5) * 0.030 * vec2(1.0, 0.55);
        vec4 camoCol = taczfixesCamoDispatch(camoUV, Time);
        float camoW = clamp(camoCol.a * CamoStrength, 0.0, 1.0);
        if (camoW > 0.002) {
            // 与参考实现同款明暗模板: 暗部保底 0.45、亮部可到 1.35
            float camoShape = 0.45 + 0.90 * pow(camoLum, 0.86);
            base.rgb = mix(base.rgb, camoCol.rgb * camoShape, camoW);
            // 只有"亮带"才发光(亮带扫到哪亮到哪)
            float camoEmi = smoothstep(0.42, 1.05, max(camoCol.r, max(camoCol.g, camoCol.b)));
            camoGlow = camoCol.rgb * camoW * CamoEmissive * camoEmi;
        }
    }
    vec4 specular = HasSpecular != 0 ? texture(Sampler3, texCoord0) : vec4(0.0, 0.0, 0.0, 1.0);
    float emission = max(float(illuminatedGroup),
            specular.a < 254.5 / 255.0 ? specular.a * (255.0 / 254.0) : 0.0);
    vec3 glow = base.rgb * rawVertexColor.rgb * ColorModulator.rgb * emission * EmissionStrength;
    glow += camoGlow * rawVertexColor.rgb * ColorModulator.rgb;
    float heatGlow = barrelHeat * barrelHeat;
    vec3 barrelGlow = barrelRadiance(heatGlow);
    glow += barrelGlow * alpha;
    float fog = 1.0 - smoothstep(FogStart, max(FogEnd, FogStart + 0.001), vertexDistance);

    // 相机旋转、像素世界坐标、UV 导数只算一次; 法线/切线/局部光/眩光共用。
    mat3 w2v = worldToView();
    vec3 wp = CameraPos + transpose(w2v) * viewPosition;
    vec3 dp1 = dFdx(viewPosition), dp2 = dFdy(viewPosition);
    vec2 duv1 = dFdx(texCoord0), duv2 = dFdy(texCoord0);
    vec3 n = safeNormalize(viewNormal);
    float ao = 1.0;
    if (HasNormal != 0) {
        vec3 normalMap = texture(Sampler4, texCoord0).rgb;
        n = mappedNormal(n, normalMap.rg * 2.0 - 1.0, dp1, dp2, duv1, duv2);
        ao = normalMap.b;
    }
    // 湿润水膜: 在法线上叠一层细微波纹, 让雨天的反光有流动感。
    // 波纹细节走 1s 快速包络(涨落远快于潮湿状态), 同样受表面接触雨水量约束。
    float wet = surfaceWetness();
    float wetDetail = surfaceWetDetail();
    if (wetDetail > 0.001) {
        vec2 p = viewPosition.xy * 7.0;
        float ripple = sin(p.x * 1.7 + Time * 2.7) * cos(p.y * 1.3 - Time * 2.1)
                + 0.5 * sin((p.x + p.y) * 2.3 - Time * 3.7);
        float ripple2 = cos(p.y * 1.9 + Time * 3.1) * sin(p.x * 1.1 - Time * 1.9);
        vec3 bump = vec3(ripple, ripple2, 0.0) * (0.05 * wetDetail);
        n = safeNormalize(n + bump);
    }
    vec3 v = safeNormalize(-viewPosition);
    vec3 t;
    vec3 b;
    tangentBasis(n, dp1, dp2, duv1, duv2, t, b);

    vec3 wetBase = base.rgb * mix(1.0, 0.7, wet);
    vec3 linearBase = pow(wetBase, vec3(2.2));
    float baseLuma = clamp(dot(linearBase, vec3(0.299, 0.587, 0.114)), 0.0, 1.0);

    // 材质: 有 _s 图时按 LabPBR 读取, 没有时按底色亮度推导金属度(FallbackMaterial)。
    bool hasSpecular = HasSpecular != 0;
    float roughness;
    float metallic;
    vec3 f0;
    if (hasSpecular) {
        float invR = 1.0 - specular.r;
        roughness = max(invR * invR, 0.045);
        metallic = step(229.5 / 255.0, specular.g);
        f0 = metallic > 0.5 ? metalF0(floor(specular.g * 255.0 + 0.5), linearBase)
                : vec3(min(specular.g, 0.16));
    } else if (FallbackMaterial != 0) {
        roughness = max(MaterialProfile.x >= 0.0 ? MaterialProfile.x : DefaultRoughness, 0.045);
        metallic = MaterialProfile.y >= 0.0 ? clamp(MaterialProfile.y, 0.0, 1.0)
                : clamp(DefaultMetal * smoothstep(0.05, 0.55, baseLuma), 0.0, 1.0);
        f0 = mix(vec3(0.04), linearBase, metallic);
    } else {
        roughness = 0.6;
        metallic = 0.0;
        f0 = vec3(0.04);
    }
    roughness = mix(roughness, min(roughness, 0.24), finishPolish);
#ifdef TACZFIXES_CRYSTAL_INLAY
    if (finishMetal > 0.0) {
        roughness = mix(roughness, 0.27, finishMetal);
        metallic = mix(metallic, 0.82, finishMetal);
        f0 = mix(f0, vec3(0.47, 0.56, 0.64), finishMetal);
    }
#endif
    roughness = mix(roughness, max(roughness * 0.25, 0.05), wet);
    // 视觉增幅: 对最终材质值统一生效(金属度/粗糙度)。
    metallic = clamp(metallic * (1.0 + clamp(MetalnessBoost, -1.0, 1.0)), 0.0, 1.0);
    roughness = clamp(roughness * (1.0 + clamp(RoughnessBoost, -1.0, 1.0)), 0.045, 1.0);
    float aniso = clamp(MaterialProfile.w >= 0.0 ? MaterialProfile.w : Anisotropy, 0.0, 1.0)
            * clamp(metallic, 0.0, 1.0);
    // 配置里的 1.0 对应旧版 0.5 的实际强度, 这里统一折半。
    float reflectionGain = hasSpecular ? ReflectionStrength * 0.5
            : (FallbackMaterial != 0 ? (MaterialProfile.z >= 0.0 ? ReflectionStrength
                    : max(DefaultReflection, ReflectionStrength * 0.25)) : 0.0);
    float exposure = min(skyExposure, LocalSkyExposure);
    float sunVisibility = CelestialVisibility * SunOcclusion;
    // 世界空间与视角空间的局部光方向各算一次, 高光/镜像盘/柔光环/眩光共用。
    vec3 Lw1 = safeNormalize(LocalLightPos1 - wp);
    vec3 Lw2 = safeNormalize(LocalLightPos2 - wp);
    vec3 Lw3 = safeNormalize(LocalLightPos3 - wp);
    vec3 Lw4 = safeNormalize(LocalLightPos4 - wp);
    vec3 lCelV = safeNormalize(w2v * CelestialDirection);
    vec3 l1v = safeNormalize(w2v * Lw1);
    vec3 l2v = safeNormalize(w2v * Lw2);
    vec3 l3v = safeNormalize(w2v * Lw3);
    vec3 l4v = safeNormalize(w2v * Lw4);
    float s1 = LocalLightStrength1;
    float s2 = LocalLightStrength2;
    float s3 = LocalLightStrength3;
    float s4 = LocalLightStrength4;
    bool hasGlare = GlareStrength > 0.0
            && (s1 + s2 + s3 + s4 > 0.0 || (sunVisibility > 0.0 && exposure > 0.0));

    if (EmissionPass != 0) {
        float sunBehindView = smoothstep(0.05, 0.75, lCelV.z);
        float backDim = mix(1.0, 0.2, sunBehindView);
        vec3 glare = vec3(0.0);
        // 没有太阳/月亮也点燃不起任何局部光时, 眩光恒为 0: 跳过整段高光叶计算。
        if (hasGlare) {
            glare = glareHighlight(n, v, roughness, f0, linearBase, lCelV, l1v, l2v, l3v, l4v)
                    * (GlareStrength * 0.25) * backDim;
        }
        if (GlareDepthTest != 0) {
            float sceneDepth = texture(Sampler5, gl_FragCoord.xy / ScreenSize).r;
            if (gl_FragCoord.z > sceneDepth + 0.000001) discard;
        }
        fragColor = vec4((glow + glare) * fog, alpha);
        fragEmission = taczfixesPackDepth(gl_FragCoord.z);
        return;
    }

    // 太阳/月亮的直射高光(各向异性 GGX + 宽反光叶)。
    vec3 l = lCelV;
    vec3 celestialDirect = vec3(0.0);
    float areaT = 0.35;
    float nl = max(dot(n, l), 0.0);
    // 太阳/月亮完全照不到(洞穴/被天花板挡住)时这一整块为 0: 跳过两次高光叶计算。
    if (sunVisibility > 0.0 && exposure > 0.0) {
        vec3 hCelestial = safeNormalize(v + l);
        float nh = max(dot(n, hCelestial), 0.0);
        float celVh = max(dot(v, hCelestial), 0.0);
        float celFv = 1.0 - celVh;
        float celFv2 = celFv * celFv;
        vec3 fresnel = f0 + (1.0 - f0) * (celFv2 * celFv2 * celFv);
        // 大范围高光叶: 侧对太阳/月亮时可见面上仍要能看到明确的高光斑, 而不是只有柔和环境反光。
        float nlWide = smoothstep(-0.30, 0.22, nl);
        celestialDirect = specGGX(n, v, t, b, l, CelestialColor,
                exposure * exposure * sunVisibility, f0, roughness, aniso, 0.0);
        celestialDirect += fresnel * nlWide * pow(nh, mix(32.0, 5.0, areaT))
                * CelestialColor * exposure * exposure * sunVisibility * (0.65 * areaT);
    }

    // 多光源局部高光(火把/灯笼/枪口闪光/镭射等, 最多 4 条)。
    // 局部光用较宽的叶 + wrap, 否则低多边形枪械的大平面在光源侧对时完全看不到反光。
    // 强度为 0 的槽位整项为 0, 用 uniform 分支跳过(同一次 draw 内所有像素走同一分支)。
    vec3 localDirect = vec3(0.0);
    vec3 localWide = vec3(0.0);
    float localRough = mix(roughness, 0.22, 0.55);
    vec4 extent = vec4(0.0);
    if (s1 > 0.0) {
        extent.x = localLightExtent(LocalLightPos1 - wp);
        float sourceRough = sqrt(localRough * localRough + 0.35 * extent.x);
        localDirect += specGGX(n, v, t, b, l1v, LocalLightColor1, s1 * 0.30, f0, sourceRough, aniso, 0.0);
        localWide += LocalLightColor1 * s1 * 0.05
                * pow(max(dot(n, safeNormalize(v + l1v)), 0.0), mix(48.0, 4.0, areaT + 0.65 * extent.x));
    }
    if (s2 > 0.0) {
        extent.y = localLightExtent(LocalLightPos2 - wp);
        float sourceRough = sqrt(localRough * localRough + 0.35 * extent.y);
        localDirect += specGGX(n, v, t, b, l2v, LocalLightColor2, s2 * 0.30, f0, sourceRough, aniso, 0.0);
        localWide += LocalLightColor2 * s2 * 0.05
                * pow(max(dot(n, safeNormalize(v + l2v)), 0.0), mix(48.0, 4.0, areaT + 0.65 * extent.y));
    }
    if (s3 > 0.0) {
        extent.z = localLightExtent(LocalLightPos3 - wp);
        float sourceRough = sqrt(localRough * localRough + 0.35 * extent.z);
        localDirect += specGGX(n, v, t, b, l3v, LocalLightColor3, s3 * 0.30, f0, sourceRough, aniso, 0.0);
        localWide += LocalLightColor3 * s3 * 0.05
                * pow(max(dot(n, safeNormalize(v + l3v)), 0.0), mix(48.0, 4.0, areaT + 0.65 * extent.z));
    }
    if (s4 > 0.0) {
        extent.w = localLightExtent(LocalLightPos4 - wp);
        float sourceRough = sqrt(localRough * localRough + 0.35 * extent.w);
        localDirect += specGGX(n, v, t, b, l4v, LocalLightColor4, s4 * 0.30, f0, sourceRough, aniso, 0.0);
        localWide += LocalLightColor4 * s4 * 0.05
                * pow(max(dot(n, safeNormalize(v + l4v)), 0.0), mix(48.0, 4.0, areaT + 0.65 * extent.w));
    }
    localWide *= areaT;

    // 反光基础参数: gloss/chrome 是"美术观感"的金属度, fres 控制掠射增强。
    float ndv = clamp(dot(n, v), 0.001, 1.0);
    float gloss = clamp(1.0 - roughness * 0.9, 0.0, 1.0);
    float baseRefl = min(1.0, gloss * 2.0);
    float chrome = clamp(gloss * 2.0 - 1.0, 0.0, 1.0) * clamp(metallic, 0.0, 1.0);
    float ndvF = 1.0 - ndv;
    float ndvF2 = ndvF * ndvF;
    float fresnelPower = ndvF2 * ndvF2 * ndvF;
    vec3 fresnelColor = f0 + (1.0 - f0) * fresnelPower;
    float fres = dot(fresnelColor, vec3(0.2126, 0.7152, 0.0722));
    float kRefl = (baseRefl + 0.45 * chrome) * EnvStrength * reflectionGain;
    // 高金属度整体收一点; 非金属(木头/塑料)大幅压掉光源反光, 避免被照亮发白。
    float metalAtten = mix(1.0, 0.62, clamp(metallic, 0.0, 1.0));
    float dielectricAtten = mix(0.30, 1.0, clamp(metallic, 0.0, 1.0));

    // 环境反射: 地平线用雾色, 天顶用真实天空色, 向下取地面回弹。
    vec3 reflectedView = reflect(-v, n);
    vec3 reflectedWorld = transpose(w2v) * reflectedView;
    vec3 reflectedSsr = reflectedView;
    if (barrelHeat > 0.0) {
        vec2 heatWave = sin(wp.xy * vec2(34.0, 52.0) + Time * vec2(9.0, -12.0));
        reflectedSsr = safeNormalize(reflectedView + vec3(heatWave * (heatGlow * 0.004), 0.0));
    }
    vec3 lightTint = LocalLightColor1 * s1 + LocalLightColor2 * s2
            + LocalLightColor3 * s3 + LocalLightColor4 * s4;
    float torchSum = clamp(s1 + s2 + s3 + s4, 0.0, 1.5);
    vec3 torchCol = torchSum > 0.01 ? lightTint / max(torchSum, 1e-3) : vec3(1.0, 0.55, 0.22);
    vec3 environment = skyEnvironment(reflectedWorld);
    // 局部光"光探针": 近火把时环境反射整体抬亮偏暖。镜像高光点滑出模型轮廓后,
    // 表面仍应有一层宽反光(DGS 的 envL = max(skyL, 0.55 * torch) 做法)。
    float envLum = dot(environment, vec3(0.2126, 0.7152, 0.0722));
    vec3 envHue = clamp(environment / max(envLum, 1e-3), vec3(0.0), vec3(1.6));
    float liftedLum = max(envLum, 0.25 * torchSum);
    environment = mix(environment, liftedLum * mix(envHue, torchCol, 0.55), 0.22);
    environment += localAmbientSum() * 0.03;
    vec3 envTint = mix(min(linearBase * 1.3, vec3(0.8)), min(f0 * 2.0, vec3(0.9)), metallic)
            * (0.15 + 0.85 * baseLuma);
    float litFacing = max(nl * sunVisibility, dot(n, l1v) * s1);
    float envFace = mix(0.55, 1.0, smoothstep(0.0, 0.4, litFacing));
    float envTorchBright = clamp(torchSum, 0.0, 1.0);
    float envLocalBright = clamp(exposure * 0.80 + envTorchBright * 0.40, 0.0, 1.0);
    // 环境反射固定 1.0 倍(不再随亮度增强), 亮度只用于下面的 SSR 自适应。
    vec3 indirect = environment * envTint * fres * kRefl * mix(0.55, 1.0, envFace) * ao;
    // SSR 自适应: 步数暗处 ×0.35、亮处 ×1.5; 强度越亮越高、越暗越低。
    float ssrBright = smoothstep(0.04, 0.85, envLocalBright);
    float ssrStrength = SSRStrength * 1.5;
    float geometrySsrQuality = 1.0 - smoothstep(0.35, 0.82, roughness);
    float geometrySsrStrength = ssrStrength * mix(0.30, 1.30, ssrBright) * geometrySsrQuality;
    float roughnessStepScale = mix(0.35, 1.0, geometrySsrQuality);
    int ssrSteps = int(clamp(float(SSRSteps) * mix(0.35, 1.5, ssrBright) * roughnessStepScale,
            4.0, 64.0));
    // 非金属像素的 SSR 权重恒为 0, 直接跳过整条射线步进(原实现每像素最多 24 次深度采样)。
    float capturedSky = 0.0;
    if (metallic > 0.0 && SSRStrength > 0.001 && kRefl > 0.0) {
        vec4 ssr = vec4(0.0);
        if (geometrySsrQuality > 0.001) {
            ssr = screenSpaceReflection(n, reflectedSsr, ssrSteps, roughness);
        }
        float materialWeight = (1.0 - 0.55 * roughness) * metallic;
        float reflectionGainSsr = fres * kRefl * ao * 0.85;
        float skyVisibility = smoothstep(0.02, 0.65, LocalSkyExposure)
                * (1.0 - smoothstep(0.10, 0.85, ssr.a));
        if (skyVisibility > 0.001) {
            vec4 sky = screenSkyReflection(reflectedSsr, roughness);
            // 让夜间月相遵循实际天空亮度，不再叠加几何 SSR 的暗处衰减。
            capturedSky = sky.a * skyVisibility;
            float skyWeight = min(ssrStrength * materialWeight, 0.95) * capturedSky;
            indirect = mix(indirect, sky.rgb * reflectionGainSsr, skyWeight);
            capturedSky *= clamp(ssrStrength * materialWeight, 0.0, 1.0);
        }
        float ssrWeight = min(geometrySsrStrength * materialWeight * ssr.a, mix(0.27, 0.525, ssrBright));
        indirect = mix(indirect, ssr.rgb * reflectionGainSsr, ssrWeight);
    }

    // 光源镜像盘 + 柔光环: 反射方向对准光源时出现点状反光(太阳/月亮/火把/枪口闪光)。
    float spread = radians(4.0 + roughness * 32.0) * (1.0 - 0.40 * chrome * (1.0 - roughness));
    float haloExp = mix(60.0, 11.0, clamp(baseRefl, 0.0, 1.0));
    float specAmt = baseRefl + 2.2 * chrome * chrome;
    vec3 Lc = safeNormalize(CelestialDirection);
    // 日/月是大面积光源, 用更宽的盘和更低的环指数; 侧对时也能看到反光。
    float spreadC = radians(6.0 + roughness * 40.0) * (1.0 - 0.35 * chrome * (1.0 - roughness));
    float haloExpC = mix(40.0, 8.0, clamp(baseRefl, 0.0, 1.0));
    float diskC = 0.0;
    float haloC = 0.0;
    if (sunVisibility > 0.0) {
        // 已映出实际日月时淡出近似光盘，保留光源照明和柔光环。
        diskC = smoothstep(cos(spreadC), cos(spreadC * 0.40), dot(reflectedWorld, Lc))
                * sunVisibility * (1.0 - capturedSky);
        haloC = pow(max(dot(reflectedWorld, Lc), 0.0), haloExpC) * sunVisibility;
    }
    float diskL = 0.0;
    float haloL = 0.0;
    if (s1 > 0.0) {
        float width = sqrt(spread * spread + extent.x * extent.x);
        diskL += smoothstep(cos(width), cos(width * 0.35), dot(reflectedWorld, Lw1)) * s1;
        haloL += pow(max(dot(reflectedWorld, Lw1), 0.0), haloExp * (1.15 - extent.x)) * s1;
    }
    if (s2 > 0.0) {
        float width = sqrt(spread * spread + extent.y * extent.y);
        diskL += smoothstep(cos(width), cos(width * 0.35), dot(reflectedWorld, Lw2)) * s2;
        haloL += pow(max(dot(reflectedWorld, Lw2), 0.0), haloExp * (1.15 - extent.y)) * s2;
    }
    if (s3 > 0.0) {
        float width = sqrt(spread * spread + extent.z * extent.z);
        diskL += smoothstep(cos(width), cos(width * 0.35), dot(reflectedWorld, Lw3)) * s3;
        haloL += pow(max(dot(reflectedWorld, Lw3), 0.0), haloExp * (1.15 - extent.z)) * s3;
    }
    if (s4 > 0.0) {
        float width = sqrt(spread * spread + extent.w * extent.w);
        diskL += smoothstep(cos(width), cos(width * 0.35), dot(reflectedWorld, Lw4)) * s4;
        haloL += pow(max(dot(reflectedWorld, Lw4), 0.0), haloExp * (1.15 - extent.w)) * s4;
    }
    vec3 diskTerm = (CelestialColor * diskC * 0.75 + lightTint * diskL * 0.16)
            * specAmt * kRefl * (0.5 + 0.5 * fres);
    vec3 haloTerm = (CelestialColor * haloC + lightTint * haloL * 0.45)
            * (0.025 + 0.05 * baseRefl) * specAmt * kRefl * (0.4 + 0.6 * fres) * dielectricAtten;
    // 近处火把的暖色缎光(宽反光, 与点状镜像高光互补)。
    vec3 sheenTerm = torchCol * (0.01 + 0.05 * fres) * kRefl * torchSum * dielectricAtten;
    // 日/月的广域反光: 让侧对太阳/月亮时枪身也有可见的宽反光。
    vec3 celestialSheen = vec3(0.0);
    if (sunVisibility > 0.0 && exposure > 0.0) {
        celestialSheen = CelestialColor * sunVisibility * exposure * exposure
                * (0.015 + 0.05 * fres) * kRefl * 0.45;
    }

    vec3 reflection = (celestialDirect * ao * reflectionGain
            + localDirect * ao + localWide * ao
            + indirect + diskTerm + haloTerm + sheenTerm + celestialSheen) * metalAtten;
    float sunBehind = smoothstep(0.05, 0.75, l.z);
    reflection *= mix(1.0, 0.55, sunBehind);
    // 眩光: 主通道只加 0.35 倍作为清晰核心; 完整眩光值写进第二颜色附件, 由泛光链路模糊成外圈光晕。
    vec3 glare = vec3(0.0);
    if (hasGlare) {
        glare = glareHighlight(n, v, roughness, f0, linearBase, lCelV, l1v, l2v, l3v, l4v)
                * (GlareStrength * 0.25) * mix(1.0, 0.2, sunBehind);
        vec3 glareCore = glare * 0.25;
        if (GlareDepthTest != 0) {
            float glareSceneDepth = texture(Sampler5, gl_FragCoord.xy / ScreenSize).r;
            glareCore *= step(gl_FragCoord.z, glareSceneDepth + 0.000001);
        }
        reflection += glareCore;
    }
    // 高光轻微外扩(类似过曝), 提升"闪"的读感。
    float reflLum = dot(reflection, vec3(0.2126, 0.7152, 0.0722));
    float over = smoothstep(0.55, 1.30, reflLum) * clamp(baseRefl * 0.45 + chrome * 0.85, 0.0, 1.0);
    reflection += (reflection * 0.20 + envTint * 0.03) * over;
    reflection = reflection / (1.0 + reflection);

    vec3 color = (wetBase * lightMapColor.rgb + camoFill * mix(1.0, 0.7, wet))
               * vertexColor.rgb * ColorModulator.rgb;
    color += reflection * (1.0 - color);
    float sunDiffuse = max(nl, 0.0) * exposure * sunVisibility;
    color += CelestialColor * sunDiffuse * wetBase * 0.30 * ao;
    color += CelestialColor * wetBase * SkyAmbient * exposure * 0.12 * ao;
    color += localAmbientSum() * wetBase * 0.02 * ao;
    color = mix(overlayColor.rgb, color, overlayColor.a);
    color = mix(color, base.rgb * rawVertexColor.rgb * ColorModulator.rgb, clamp(emission * EmissionStrength, 0.0, 1.0));
    color += glow * 0.25;
    color += barrelGlow * alpha * 0.65;
    // 过曝守卫: 高光接近死白时按 knee/ceil 压缩, 防止整个面糊成纯白。
    if (emission <= 0.01 && reflectionGain > 0.001) {
        float hiMax = max(color.r, max(color.g, color.b));
        const float GUARD_KNEE = 0.90;
        const float GUARD_CEIL = 1.25;
        if (hiMax > GUARD_KNEE) {
            float gx = (hiMax - GUARD_KNEE) / (GUARD_CEIL - GUARD_KNEE);
            float lim = GUARD_KNEE + (GUARD_CEIL - GUARD_KNEE) * (gx / (1.0 + gx));
            color *= lim / hiMax;
        }
    }
    // MRT: 第二颜色附件 = 泛光光源(自发光 + 眩光), 与主颜色同一次绘制写出, 不用再画一遍几何。
    fragEmission = vec4((glow + glare) * fog, 1.0);
    fragEmissionDepth = taczfixesPackDepth(gl_FragCoord.z);
    fragColor = linear_fog(vec4(color, alpha), vertexDistance, FogStart, FogEnd, FogColor);
}
