#version 150
#ifdef GL_ARB_explicit_attrib_location
#extension GL_ARB_explicit_attrib_location : enable
#define TACZ_TARGET(index) layout(location = index)
#else
#define TACZ_TARGET(index)
#endif
#moj_import <fog.glsl>
#moj_import <taczfixes:barrel_heat.glsl>

uniform sampler2D Sampler0;
// During a pack replay these are the resolved world color and depth, not the vanilla light maps.
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform int PackPass;
uniform int PbrLighting;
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
// 基础粗糙度、金属度（负值按底色推导）、反射增益、各向异性。
uniform vec4 MaterialProfile;
uniform int EmissionPass;
uniform int GlareDepthTest;
uniform float GlareStrength;
uniform float EmissionStrength;
uniform float DefaultMetal;
uniform float EnvStrength;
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
//   CamoIndex    = 当前片段编号(0=无)，同源涂装共用一个分支
//   CamoStrength = 该迷彩定义的混合强度(0..1)
//   CamoEmissive = 该迷彩定义的自发光倾向(0..1), 亮带同时进泛光
#ifdef TACZFIXES_CAMO
uniform int CamoIndex;
uniform float CamoStrength;
uniform float CamoEmissive;
#else
const int CamoIndex = 0;
const float CamoStrength = 0.0;
const float CamoEmissive = 0.0;
#endif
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
#ifdef TACZFIXES_CAMO
uniform int ChallengeCamo;
uniform vec4 FinishPlacement;
#else
const int ChallengeCamo = 0;
const vec4 FinishPlacement = vec4(0.0);
#endif
in vec3 finishPosition;
in vec3 decalPosition;
flat in int decalFace;
#ifdef TACZFIXES_CAMO
uniform int DecalCount;
#else
const int DecalCount = 0;
#endif
uniform sampler2D DecalAtlas;
uniform mat4 DecalFrame0, DecalFrame1, DecalFrame2, DecalFrame3;
uniform vec4 DecalRect0, DecalRect1, DecalRect2, DecalRect3;
in float skyExposure;
in vec3 viewPosition;
in vec3 viewNormal;
flat in int illuminatedGroup;
flat in float barrelHeat;
TACZ_TARGET(0) out vec4 fragColor;
TACZ_TARGET(1) out vec4 fragEmission;
TACZ_TARGET(2) out vec4 fragEmissionDepth;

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
float localLightExtent(float distanceSq) {
    const float radius = 0.35;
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

// 同一光源的直射高光、宽高光和眩光共用半程向量和菲涅耳项。
struct Surface {
    vec3 n;
    vec3 v;
    vec3 f0;
    float nv;
    float aniso;
    vec3 tangent;
    vec3 bitangent;
};

vec3 halfFresnel(Surface surface, vec3 h) {
    float f = 1.0 - max(dot(surface.v, h), 0.0);
    float f2 = f * f;
    return surface.f0 + (1.0 - surface.f0) * (f2 * f2 * f);
}

// Smith 遮蔽项中 nv 与分母的 nv 抵消。
float visibilityGGX(float nv, float nl, float roughness) {
    float r = roughness + 1.0;
    float k = r * r * 0.125;
    return 0.25 * nl / ((nv * (1.0 - k) + k) * (nl * (1.0 - k) + k));
}

float directGGX(Surface surface, vec3 h, float nh, float nl, float roughness) {
    float a = max(roughness * roughness, 1e-4);
    float d;
    if (surface.aniso > 0.001) {
        float at = max(a * (1.0 + surface.aniso), 1e-3);
        float ab = max(a * (1.0 - surface.aniso), 1e-3);
        float ht = dot(surface.tangent, h) / at;
        float hb = dot(surface.bitangent, h) / ab;
        float denom = ht * ht + hb * hb + nh * nh;
        d = 1.0 / max(3.14159265 * at * ab * denom * denom, 1e-6);
    } else {
        float a2 = max(a * a, 1e-6);
        float denom = (1.0 - nh * nh) + nh * nh * a2;
        d = a2 / max(3.14159265 * denom * denom, 1e-6 * a2);
    }
    return d * visibilityGGX(surface.nv, nl, roughness);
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
    // A hand can use a different projection (and depth range) from the world it reflects.
    mat4 sceneProjection = abs(SceneSkyProjMat[2][3]) > 0.5 ? SceneSkyProjMat : ProjMat;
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
        vec4 clip = sceneProjection * vec4(pos, 1.0);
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
                vec4 midClip = sceneProjection * vec4(midPos, 1.0);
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

const float AREA_FACTOR = 0.35;

struct LocalHighlights {
    vec3 direct;
    vec3 glare;
    float disk;
    float halo;
};

// 位置已由 CPU 变换到视角空间。每个活跃光源只需一次距离与方向计算。
float addLocalLight(inout LocalHighlights lights, Surface surface, vec3 position,
                    vec3 color, float strength, vec3 reflected, float roughnessSq,
                    float spreadSq, float haloExp) {
    vec3 offset = position - viewPosition;
    float distanceSq = dot(offset, offset);
    vec3 l = offset * inversesqrt(max(distanceSq, 1e-8));
    float nl = max(dot(surface.n, l), 0.0);
    vec3 radiance = color * strength;
    if (GlareStrength > 0.0) lights.glare += radiance * nl;
    if (EmissionPass != 0) return nl;

    float extent = localLightExtent(distanceSq);
    vec3 h = safeNormalize(surface.v + l);
    float nh = max(dot(surface.n, h), 0.0);
    float wide = pow(nh, mix(48.0, 4.0, AREA_FACTOR + 0.65 * extent));
    vec3 highlight = vec3(wide * (0.05 * AREA_FACTOR));
    if (nl > 0.0) {
        float roughness = sqrt(roughnessSq + 0.35 * extent);
        highlight += halfFresnel(surface, h) * (0.30 * directGGX(surface, h, nh, nl, roughness));
    }
    lights.direct += radiance * highlight;
    float alignment = dot(reflected, l);
    float width = sqrt(spreadSq + extent * extent);
    lights.disk += smoothstep(cos(width), cos(width * 0.35), alignment) * strength;
    lights.halo += pow(max(alignment, 0.0), haloExp * (1.15 - extent)) * strength;
    return nl;
}

vec3 tintGlare(vec3 sum, vec3 albedo, float wet) {
    vec3 result = sum * mix(1.6, 0.45, wet);
    vec3 tint = albedo / max(dot(albedo, vec3(0.299, 0.587, 0.114)), 0.1);
    result *= mix(vec3(1.0), clamp(tint, vec3(0.0), vec3(3.0)), 0.6);
    return result / (1.0 + result * 0.35);
}

// ===== 动态迷彩拼接区(枪包数据驱动)=====
// CamoShaderBuilder 会把下面两个标记之间的内容整段替换成:
//   每条枪包迷彩的片段(#define 重命名) + taczfixesCamoDispatch()
//   片段里用到的工具函数由枪包自己提供, 本模组不再内置。
// 没有任何迷彩时保留这个空实现: 原版 gun_pbr 程序照样能编译, dispatch 永远返回 0。
#ifdef TACZFIXES_CAMO
// Codes 1..6 denote axis faces, 7..12 their inclined counterparts. Keep the
// authored orientation when screen derivatives reverse on mirrored guns.
vec3 modelSurfaceNormal() {
    int axis = ((decalFace - 1) % 6) / 2;
    vec3 face = vec3(0.0);
    face[axis] = (decalFace & 1) == 1 ? 1.0 : -1.0;
    if (decalFace > 6) {
        vec3 plane = cross(dFdx(decalPosition), dFdy(decalPosition));
        if (dot(plane, plane) > 1e-24) {
            face = normalize(plane) * (dot(plane, face) < 0.0 ? -1.0 : 1.0);
        }
    }
    return face;
}

// Unfold around the intersection with the receiver's median plane (x = 0).
// A rear plate maps to (z - x, y), the top to (z, y + x). On a bevel the
// same rotation preserves both tangent lengths and their angle. Flip the
// negative X side to keep the denominator away from the opposite pole.
vec2 finishSlope(vec3 face) {
    if (decalFace == 8) face = -face;
    return -face.zy / (1.0 + face.x);
}

#define TACZFIXES_SCENE_LIGHTS
//<<<TACZFIXES_CAMO_API>>>
uniform vec3 CamoCombat;
uniform vec2 CamoHandling;
struct TaczfixesCamoEvents {
    float kill;
    float streak;
    float fire;
    float reload;
    float inspect;
};
TaczfixesCamoEvents taczfixesEvents;
// Per-fragment defaults. A definition can supply either value, then its shader can override it.
float taczfixesMetallic = -1.0;
float taczfixesRoughness = -1.0;
//<<<TACZFIXES_CAMO_BEGIN>>>
vec4 taczfixesCamoDispatch(vec2 uv, float t) { return vec4(0.0); }
//<<<TACZFIXES_CAMO_END>>>
#else
float taczfixesMetallic = -1.0;
float taczfixesRoughness = -1.0;
#endif

vec3 applyScreenReflection(vec3 indirect, vec3 n, vec3 reflectedSsr, float roughness,
                           float metallic, float envLocalBright, float gain, out float capturedSky) {
    float ssrBright = smoothstep(0.04, 0.85, envLocalBright);
    float ssrStrength = SSRStrength * 1.5;
    float geometrySsrQuality = 1.0 - smoothstep(0.35, 0.82, roughness);
    float geometrySsrStrength = ssrStrength * mix(0.30, 1.30, ssrBright) * geometrySsrQuality;
    float roughnessStepScale = mix(0.35, 1.0, geometrySsrQuality);
    int ssrSteps = int(clamp(float(SSRSteps) * mix(0.35, 1.5, ssrBright) * roughnessStepScale,
            4.0, 64.0));
    // 非金属像素的 SSR 权重恒为 0, 直接跳过整条射线步进(原实现每像素最多 24 次深度采样)。
    capturedSky = 0.0;
    if (metallic > 0.0 && SSRStrength > 0.001 && gain > 0.0) {
        vec4 ssr = vec4(0.0);
        if (geometrySsrQuality > 0.001) {
            ssr = screenSpaceReflection(n, reflectedSsr, ssrSteps, roughness);
        }
        float materialWeight = (1.0 - 0.55 * roughness) * metallic;
        float reflectionGainSsr = gain * 0.85;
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

    return indirect;
}

// The shader pack has already lit the gun. Keep that light, including colored shadows,
// and change only the pigment and the contributions from this mod.
vec3 packPigment(vec3 scene, vec3 albedo, vec3 pigment, float coverage, float lightFloor) {
    const vec3 luma = vec3(0.2126, 0.7152, 0.0722);
    float brightness = dot(scene, luma);
    float light = clamp(brightness / max(dot(albedo, luma), 0.08), 0.0, 2.5);
    vec3 tint = clamp(scene / max(brightness, 0.04), vec3(0.45), vec3(1.8));
    vec3 lighting = light * mix(vec3(1.0), tint, 0.32);
    lighting += min(0.8, CamoEmissive) * max(0.0, 1.0 - light);
    return mix(scene, pigment * max(lighting, vec3(lightFloor)), coverage);
}

// On the soda lacquer the specular return passes through the same film as the pigment.
// Compress the three channels together so a bright reflection keeps its colour.
vec3 mapGunReflection(vec3 reflection, vec3 pigment) {
    vec3 mapped = reflection / (1.0 + reflection);
#ifdef TACZFIXES_REACTIVE_FINISH
    if (rfCandyCoat > 0.0) {
        float peak = max(reflection.r, max(reflection.g, reflection.b));
        vec3 coated = reflection * (0.16 + 0.84 * pigment) / (1.0 + 1.65 * peak);
        return mix(mapped, coated, rfCandyCoat);
    }
#endif
    return mapped;
}

void writeSurface(vec3 color, float alpha, vec3 glow, float fog, float depth) {
#ifdef TACZFIXES_REACTIVE_FINISH
    // A single luminous moon spans the receiver's differently lit facets.
    color = mix(color, rfMoonLight.rgb, rfMoonLight.a);
    if (rfCandyCoat > 0.0) {
        // Leave headroom for the additive bloom pass, including shader-pack replay.
        float peak = max(color.r, max(color.g, color.b));
        float excess = max(0.0, peak - 0.70);
        float limited = 0.70 + 0.19 * excess / (0.19 + excess);
        color *= mix(1.0, limited / max(peak, 0.70), rfCandyCoat);
    }
#endif
    if (PackPass != 0) {
        float opacity = alpha * fog;
        fragColor = vec4(color * opacity, opacity);
    } else {
        fragColor = linear_fog(vec4(color, alpha), vertexDistance, FogStart, FogEnd, FogColor);
    }
    fragEmission = vec4(glow * fog, 1.0);
    fragEmissionDepth = taczfixesPackDepth(depth);
}

// Project in rest space, before lighting, directly onto the existing surface fragments.
// Unfold a neighboring face about the intersection of its plane with the placement plane.
// At a right angle, a millimeter on the side consumes a millimeter of the same artwork.
#ifdef TACZFIXES_CAMO
void applyDecal(sampler2D image, vec4 rect, mat4 frame, vec3 face, inout vec3 pigment, inout vec3 scene,
                inout vec3 glow, inout vec3 fill) {
    vec3 delta = decalPosition - frame[0].xyz;
    float alignment = clamp(dot(face, frame[3].xyz), -1.0, 1.0);
    // A bevel can turn beyond 90 degrees. Reject opposing surfaces, not the entire
    // far half of the fold. Keep the projection shallow on separate parallel plates.
    if (alignment < -0.7072) return;
    float depth = dot(delta, frame[3].xyz);
    float radius = frame[2].w;
    float reach = radius * sqrt(max(0.0, 1.0 - alignment * alignment));
    if (abs(depth) > reach + min(0.18, radius * 0.18) + 0.03) return;
    delta -= face * (depth / (1.0 + alignment));
    vec2 local = vec2(dot(delta, frame[1].xyz), dot(delta, frame[2].xyz));
    if (any(greaterThan(abs(local), vec2(0.5)))) return;
    vec2 border = 0.5 / vec2(textureSize(image, 0));
    vec2 localUv = clamp(local + 0.5, border / max(rect.zw, vec2(0.000001)),
            1.0 - border / max(rect.zw, vec2(0.000001)));
    vec4 ink = textureLod(image, rect.xy + localUv * rect.zw, 0.0);
    float opacity = ink.a * frame[0].w;
#ifdef TACZFIXES_REACTIVE_FINISH
    rfCandyCoat *= 1.0 - opacity;
    rfIceCoverage *= 1.0 - opacity;
    rfMoonLight.a *= 1.0 - opacity;
#endif
    float emission = frame[1].w;
    if (PackPass != 0) {
        scene = packPigment(scene, pigment, ink.rgb, opacity, 0.0);
        scene = mix(scene, ink.rgb, opacity * emission);
    }
    pigment = mix(pigment, ink.rgb, opacity);
    glow = mix(glow, ink.rgb * emission * 1.6, opacity);
    fill = mix(fill, ink.rgb * vertexColor.rgb * max(vec3(emission) - lightMapColor.rgb, vec3(0.0)), opacity);
}
#endif

void main() {
    float surfaceDepth = gl_FragCoord.z;
    if (PackPass != 0) {
        float scene = texelFetch(Sampler2, ivec2(gl_FragCoord.xy), 0).r;
        float tolerance = min(0.0001, 0.000001 + fwidth(gl_FragCoord.z));
        if (surfaceDepth > scene + tolerance) discard;
        surfaceDepth = min(scene, surfaceDepth);
        if (PackPass == 2) {
            // The beam itself is already visible in the resolved scene.
            vec4 beam = texture(Sampler0, texCoord0) * rawVertexColor;
            if (beam.a < 0.01) discard;
            fragColor = vec4(0.0);
            fragEmission = vec4(beam.rgb * beam.a * EmissionStrength, 1.0);
            fragEmissionDepth = taczfixesPackDepth(surfaceDepth);
            return;
        }
    }
    if (ClipLaserToScope != 0 && texelFetch(LaserScopeMask, ivec2(gl_FragCoord.xy), 0).r > 0.5) {
        discard;
    }
#ifdef TACZFIXES_REACTIVE_FINISH
    rfViewPosition = viewPosition;
    rfViewNormal = viewNormal;
    if (decalFace < 0) {
        if (OpacityPass > 1) discard;
        float retract = clamp(1.0 - rawVertexColor.a, 0.0, 1.0);
        vec4 sprite = reactiveOrnament(texCoord0, ivec2(finishPosition.xy + 0.5), Time, retract);
        sprite.a *= 1.0 - smoothstep(0.68, 1.0, retract);
        if (sprite.a < 0.14) discard;
        float fade = PackPass != 0 ? 1.0 : 1.0 - smoothstep(FogStart, max(FogStart + 0.001, FogEnd), vertexDistance);
        vec4 glow = vec4(sprite.rgb * sprite.a * fade * rfOrnamentEmission, 1.0);
        vec4 depth = taczfixesPackDepth(surfaceDepth);
        if (EmissionPass != 0) {
            fragColor = glow;
            fragEmission = depth;
        } else {
            fragColor = PackPass != 0 ? vec4(sprite.rgb * sprite.a * fade, sprite.a * fade)
                    : linear_fog(sprite, vertexDistance, FogStart, FogEnd, FogColor);
            fragEmission = glow;
            fragEmissionDepth = depth;
        }
        return;
    }
#endif
    vec4 base = texture(Sampler0, texCoord0);
    float alpha = base.a * vertexColor.a * (PackPass != 0 ? 1.0 : ColorModulator.a);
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
    vec3 packColor = vec3(0.0);
    if (PackPass != 0) packColor = texelFetch(Sampler1, ivec2(gl_FragCoord.xy), 0).rgb;
    vec3 camoGlow = vec3(0.0);
    vec3 camoFill = vec3(0.0);
    float finishPolish = 0.0;
    float camoCoverage = 0.0;
#ifdef TACZFIXES_CAMO
#ifdef TACZFIXES_CRYSTAL_INLAY
    float finishMetal = 0.0;
#endif
    bool projected = decalFace > 0;
    vec3 face = vec3(0.0);
    vec2 modelUV = vec2(-1024.0);
    if (projected) {
        face = modelSurfaceNormal();
        // Keep the whole side-facing family on one chart. Small side bevels used
        // to derive a new slope from every local normal, which made the artwork
        // jump at each ridge. Top and end faces still unfold from their own planes.
        vec2 slope = FinishPlacement.w > 0.0 ? vec2(0.18, 0.15) : vec2(0.36, 0.68);
        bool sideSurface = decalFace <= 2 || decalFace == 7 || decalFace == 8;
        if (!sideSurface) slope = finishSlope(face);
        modelUV = finishPosition.zy + finishPosition.x * slope;
    }
    bool reward = ChallengeCamo == 1 || ChallengeCamo == 3;
    float lum = 0.0;
    vec4 paint = vec4(0.0);
    if (CamoIndex > 0) {
        lum = dot(base.rgb, vec3(0.2126, 0.7152, 0.0722));
        vec2 camoUV = modelUV;
        if (!reward) {
            taczfixesEvents = TaczfixesCamoEvents(CamoCombat.x, CamoCombat.y, CamoCombat.z, CamoHandling.x, CamoHandling.y);
            lum = clamp(lum, 0.0, 1.0);
            if (ChallengeCamo != 2 || !projected) {
                camoUV = texCoord0 + (lum - 0.5) * 0.030 * vec2(1.0, 0.55);
            }
        }
        // Keep one call site for the entire shader library, including pack-defined finishes.
        paint = taczfixesCamoDispatch(camoUV, Time);
    }
    if (reward) {
        // Reward shaders return paint RGB and a separate, narrow luminous detail mask.
        float chroma = max(base.r, max(base.g, base.b)) - min(base.r, min(base.g, base.b));
        float coverage = smoothstep(0.018, 0.13, lum) * (1.0 - smoothstep(0.55, 0.86, lum));
        coverage *= 1.0 - 0.82 * smoothstep(0.16, 0.48, chroma);
        coverage *= CamoStrength * smoothstep(0.60, 0.98, base.a) * (1.0 - float(illuminatedGroup));
        if (!projected) coverage *= 0.46;
        vec3 finish = paint.rgb * (0.51 + 1.12 * lum) + (base.rgb - vec3(lum)) * 0.18;
        float iceLight = 0.0;
#ifdef TACZFIXES_REACTIVE_FINISH
        if (rfCandyCoat > 0.0) {
            // Keep black hardware and engravings visible below the translucent dye.
            coverage *= smoothstep(0.045, 0.16, lum);
            finish = paint.rgb * (0.77 + 0.72 * lum) + (base.rgb - vec3(lum)) * 0.13;
            camoCoverage = coverage;
            rfCandyCoat = smoothstep(0.0, 0.88, coverage) * (1.0 - barrelHeat * barrelHeat);
        } else if (ChallengeCamo == 3 && projected && !rfModelCoat) {
            coverage *= smoothstep(0.038, 0.112, lum);
            rfIceCoverage = coverage;
            iceLight = 0.84 + 0.10 * paint.a;
            finish = paint.rgb * (0.78 + 0.68 * lum) + (base.rgb - vec3(lum)) * 0.12;
            camoCoverage = coverage;
        } else if (rfModelCoat && projected) {
            // Black Obsidian Stars is a full receiver re-shell. Its dark plates must
            // still cover black polymer, timber and muzzle/stock parts of the source gun.
            coverage = CamoStrength * smoothstep(0.52, 0.98, base.a);
            finish = paint.rgb * (0.82 + 0.40 * lum) + 0.045 * (base.rgb - vec3(lum));
            camoCoverage = coverage;
        } else if (rfNightCoat) {
            // The sky is seen through the receiver. Keep just enough relief to read the hardware.
            coverage = CamoStrength * smoothstep(0.016, 0.095, lum) * (1.0 - smoothstep(0.68, 0.94, lum))
                     * smoothstep(0.60, 0.98, base.a) * (1.0 - float(illuminatedGroup));
            rfMoonLight.a *= CamoStrength * smoothstep(0.60, 0.98, base.a) * (1.0 - float(illuminatedGroup));
            coverage = max(coverage, rfMoonLight.a);
            finish = paint.rgb * mix(0.95 + 0.24 * lum, 0.82 + 0.69 * lum, FinishDynamics.x);
            camoCoverage = coverage;
        }
#endif
        finish = clamp(finish, 0.0, 1.0);
        if (PackPass != 0) packColor = packPigment(packColor, base.rgb, finish, coverage, iceLight);
        base.rgb = mix(base.rgb, finish, coverage);
        // Ice scatters light through its volume. Keep some face shading, but don't
        // darken the internal light a second time or send it to the bloom buffer.
        vec3 minimumLight = vertexColor.rgb * min(0.88, CamoEmissive * (0.86 + 0.88 * paint.a));
        if (iceLight > 0.0) minimumLight = mix(rawVertexColor.rgb, vertexColor.rgb, 0.28) * iceLight;
        camoFill = finish * coverage * max(minimumLight - vertexColor.rgb * lightMapColor.rgb, vec3(0.0));
        finishPolish = coverage * paint.a;
#ifdef TACZFIXES_CRYSTAL_INLAY
        finishMetal = coverage * rfAlloy;
#endif
        camoGlow = paint.rgb * finishPolish * CamoEmissive;
    } else if (CamoIndex > 0) {
        float camoW = clamp(paint.a * CamoStrength, 0.0, 1.0);
        if (camoW > 0.002) {
            camoCoverage = camoW;
            // 与参考实现同款明暗模板: 暗部保底 0.45、亮部可到 1.35
            float camoShape = 0.45 + 0.90 * pow(lum, 0.86);
            vec3 pigment = paint.rgb * camoShape;
            if (PackPass != 0) packColor = packPigment(packColor, base.rgb, pigment, camoW, 0.0);
            base.rgb = mix(base.rgb, pigment, camoW);
            // 只有"亮带"才发光(亮带扫到哪亮到哪)
            float camoEmi = smoothstep(0.42, 1.05, max(paint.r, max(paint.g, paint.b)));
            camoGlow = paint.rgb * camoW * CamoEmissive * camoEmi;
        }
    }
    if (DecalCount > 0 && projected) {
        applyDecal(DecalAtlas, DecalRect0, DecalFrame0, face, base.rgb, packColor, camoGlow, camoFill);
        if (DecalCount > 1) applyDecal(DecalAtlas, DecalRect1, DecalFrame1, face, base.rgb, packColor, camoGlow, camoFill);
        if (DecalCount > 2) applyDecal(DecalAtlas, DecalRect2, DecalFrame2, face, base.rgb, packColor, camoGlow, camoFill);
        if (DecalCount > 3) applyDecal(DecalAtlas, DecalRect3, DecalFrame3, face, base.rgb, packColor, camoGlow, camoFill);
    }
#endif
    vec4 specular = HasSpecular != 0 ? texture(Sampler3, texCoord0) : vec4(0.0, 0.0, 0.0, 1.0);
    float emission = max(float(illuminatedGroup),
            specular.a < 254.5 / 255.0 ? specular.a * (255.0 / 254.0) : 0.0);
    vec3 tint = rawVertexColor.rgb * (PackPass != 0 ? vec3(1.0) : ColorModulator.rgb);
    vec3 glow = (base.rgb * emission * EmissionStrength + camoGlow) * tint;
    float heatGlow = barrelHeat * barrelHeat;
    vec3 barrelGlow = barrelRadiance(heatGlow);
    glow += barrelGlow * alpha;
    // Iris has already resolved fog and may have reset vanilla fog uniforms by now.
    float fog = PackPass != 0 ? 1.0 : 1.0 - smoothstep(FogStart, max(FogEnd, FogStart + 0.001), vertexDistance);

    // Paint, emission and heat need neither a material model nor a scene reflection.
    vec3 diffuse = PackPass != 0 ? packColor
            : (base.rgb * lightMapColor.rgb * vertexColor.rgb + camoFill) * ColorModulator.rgb;
    if (PackPass == 0) {
        diffuse = mix(overlayColor.rgb, diffuse, overlayColor.a);
        diffuse = mix(diffuse, base.rgb * rawVertexColor.rgb * ColorModulator.rgb,
                clamp(emission * EmissionStrength, 0.0, 1.0));
    }
    vec3 directGlow = glow * 0.25 + barrelGlow * alpha * 0.65;
    float localStrength = LocalLightStrength1 + LocalLightStrength2 + LocalLightStrength3 + LocalLightStrength4;
    bool hasLocal = localStrength > 0.0;
    float sunVisibility = CelestialVisibility * SunOcclusion;
    bool hasLight = hasLocal || (sunVisibility > 0.0 && LocalSkyExposure > 0.0);
    bool emissionOnly = EmissionPass != 0 && (GlareStrength <= 0.0 || !hasLight);
    if (emissionOnly || (PbrLighting == 0 && (EmissionPass != 0 || SSRStrength <= 0.001))) {
        if (EmissionPass != 0) {
            if (GlareDepthTest != 0 && surfaceDepth > texture(Sampler5, gl_FragCoord.xy / ScreenSize).r + 0.000001) discard;
            fragColor = vec4(glow * fog, alpha);
            fragEmission = taczfixesPackDepth(surfaceDepth);
        } else {
            writeSurface(diffuse + directGlow, alpha, glow, fog, surfaceDepth);
        }
        return;
    }
    mat3 w2v = worldToView();
    // 导数只能在整批一致的分支中求值。是否构造切线基则由每个像素的金属度决定。
    bool needAniso = PbrLighting != 0 && EmissionPass == 0 && hasLight && MaterialProfile.w > 0.001;
    vec3 dp1 = vec3(0.0), dp2 = vec3(0.0);
    vec2 duv1 = vec2(0.0), duv2 = vec2(0.0);
    if (HasNormal != 0 || needAniso) {
        dp1 = dFdx(viewPosition);
        dp2 = dFdy(viewPosition);
        duv1 = dFdx(texCoord0);
        duv2 = dFdy(texCoord0);
    }
    vec3 n = safeNormalize(viewNormal);
    float ao = 1.0;
    if (HasNormal != 0) {
        vec3 normalMap = texture(Sampler4, texCoord0).rgb;
        n = mappedNormal(n, normalMap.rg * 2.0 - 1.0, dp1, dp2, duv1, duv2);
        ao = normalMap.b;
    }
#ifdef TACZFIXES_REACTIVE_FINISH
    if (rfIceCoverage > 0.0) n = safeNormalize(n + rfIceNormalDelta * rfIceCoverage);
#endif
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

    float wetShade = mix(1.0, 0.7, wet);
#ifdef TACZFIXES_REACTIVE_FINISH
    wetShade = mix(wetShade, 1.0, rfIceCoverage);
#endif
    vec3 wetBase = base.rgb * wetShade;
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
    } else {
        roughness = MaterialProfile.x;
        metallic = MaterialProfile.y;
        if (metallic < 0.0) metallic = clamp(DefaultMetal * smoothstep(0.05, 0.55, baseLuma), 0.0, 1.0);
        f0 = mix(vec3(0.04), linearBase, metallic);
    }
    roughness = mix(roughness, min(roughness, 0.24), finishPolish);
#ifdef TACZFIXES_CRYSTAL_INLAY
    if (finishMetal > 0.0) {
        roughness = mix(roughness, 0.27, finishMetal);
        metallic = mix(metallic, 0.82, finishMetal);
        f0 = mix(f0, vec3(0.47, 0.56, 0.64), finishMetal);
    }
#endif
#ifdef TACZFIXES_CAMO
    if (taczfixesMetallic >= 0.0) {
        float metal = min(taczfixesMetallic, 1.0);
        metallic = mix(metallic, metal, camoCoverage);
        vec3 coating = mix(vec3(0.04), linearBase, metal);
#ifdef TACZFIXES_REACTIVE_FINISH
        // Normal-incidence reflectance of the clear ice film, IOR 1.31.
        coating = mix(coating, vec3(0.018), rfIceCoverage);
#endif
        f0 = mix(f0, coating, camoCoverage);
    }
    if (taczfixesRoughness >= 0.0) {
        roughness = mix(roughness, clamp(taczfixesRoughness, 0.045, 1.0), camoCoverage);
    }
#endif
    roughness = mix(roughness, max(roughness * 0.25, 0.05), wet);
    // 视觉增幅: 对最终材质值统一生效(金属度/粗糙度)。
    metallic = clamp(metallic * (1.0 + clamp(MetalnessBoost, -1.0, 1.0)), 0.0, 1.0);
    roughness = clamp(roughness * (1.0 + clamp(RoughnessBoost, -1.0, 1.0)), 0.045, 1.0);
    float reflectionGain = MaterialProfile.z;
    float exposure = min(skyExposure, LocalSkyExposure);
    float ndv = clamp(dot(n, v), 0.001, 1.0);
    float gloss = clamp(1.0 - roughness * 0.9, 0.0, 1.0);
    float baseRefl = min(1.0, gloss * 2.0);
    float chrome = clamp(gloss * 2.0 - 1.0, 0.0, 1.0) * clamp(metallic, 0.0, 1.0);
    float ndvF = 1.0 - ndv;
    float ndvF2 = ndvF * ndvF;
    float fresnelPower = ndvF2 * ndvF2 * ndvF;
    vec3 fresnelColor = f0 + (1.0 - f0) * fresnelPower;
    float fres = dot(fresnelColor, vec3(0.2126, 0.7152, 0.0722));
    float surfaceGain = baseRefl + 0.45 * chrome;
    float kRefl = surfaceGain * EnvStrength * reflectionGain;
    // SSR has its own gain. Setting the PBR environment or highlight strength to zero must not mute it.
    float sceneGain = fres * surfaceGain * ao * (hasSpecular ? 0.5 : 0.35);
    // 高金属度整体收一点; 非金属(木头/塑料)大幅压掉光源反光, 避免被照亮发白。
    float metalAtten = mix(1.0, 0.62, clamp(metallic, 0.0, 1.0));
    float dielectricAtten = mix(0.30, 1.0, clamp(metallic, 0.0, 1.0));

    // 环境反射: 地平线用雾色, 天顶用真实天空色, 向下取地面回弹。
    vec3 reflectedView = reflect(-v, n);
    vec3 reflectedWorld = transpose(w2v) * reflectedView;
    vec3 reflectedSsr = reflectedView;
    if (barrelHeat > 0.0 && SSRStrength > 0.001) {
        vec2 heatWave = sin(fragWorldPos().xy * vec2(34.0, 52.0) + Time * vec2(9.0, -12.0));
        reflectedSsr = safeNormalize(reflectedView + vec3(heatWave * (heatGlow * 0.004), 0.0));
    }
    if (PbrLighting == 0) {
        float sky;
        float brightness = clamp(exposure * 0.8 + dot(localAmbientSum(), vec3(0.1333)), 0.0, 1.0);
        vec3 reflected = applyScreenReflection(vec3(0.0), n, reflectedSsr, roughness, metallic,
                brightness, sceneGain, sky) * metalAtten;
        vec3 color = diffuse + mapGunReflection(reflected, base.rgb) * (1.0 - diffuse);
        writeSurface(color + directGlow, alpha, glow, fog, surfaceDepth);
        return;
    }
    float aniso = needAniso ? MaterialProfile.w * metallic : 0.0;
    Surface surface = Surface(n, v, f0, ndv, aniso, vec3(0.0), vec3(0.0));
    if (aniso > 0.001) {
        tangentBasis(n, dp1, dp2, duv1, duv2, surface.tangent, surface.bitangent);
    }
    vec3 l = safeNormalize(w2v * CelestialDirection);
    float nl = max(dot(n, l), 0.0);
    float sunBehind = smoothstep(0.05, 0.75, l.z);
    float sunPower = exposure * exposure * sunVisibility;
    bool hasGlare = GlareStrength > 0.0 && (hasLocal || sunPower > 0.0);
    float gr = clamp(max(roughness, 0.12) * 1.75, 0.05, 1.0);
    vec3 celestialDirect = vec3(0.0);
    vec3 glare = vec3(0.0);
    if (sunPower > 0.0 && (EmissionPass == 0 || hasGlare)) {
        vec3 h = safeNormalize(v + l);
        float nh = max(dot(n, h), 0.0);
        vec3 sunlight = halfFresnel(surface, h) * CelestialColor * sunPower;
        if (EmissionPass == 0) {
            float wide = smoothstep(-0.30, 0.22, nl) * pow(nh, mix(32.0, 5.0, AREA_FACTOR));
            float direct = nl > 0.0 ? directGGX(surface, h, nh, nl, roughness) : 0.0;
            celestialDirect = sunlight * (direct + wide * (0.65 * AREA_FACTOR));
        }
        if (hasGlare && nl > 0.0) {
            float gr2 = gr * gr;
            float a2 = gr2 * gr2;
            float denom = nh * nh * (a2 - 1.0) + 1.0;
            float d = a2 / max(3.14159265 * denom * denom, 1e-6);
            glare = sunlight * (d * visibilityGGX(ndv, nl, gr) * mix(1.0, 0.35, gr));
        }
    }

    LocalHighlights lights = LocalHighlights(vec3(0.0), vec3(0.0), 0.0, 0.0);
    float firstFacing = 0.0;
    if (hasLocal) {
        float localRough = mix(roughness, 0.22, 0.55);
        float spread = radians(4.0 + roughness * 32.0) * (1.0 - 0.40 * chrome * (1.0 - roughness));
        float haloExp = mix(60.0, 11.0, baseRefl);
        if (LocalLightStrength1 > 0.0) {
            firstFacing = addLocalLight(lights, surface, LocalLightPos1, LocalLightColor1, LocalLightStrength1,
                    reflectedView, localRough * localRough, spread * spread, haloExp);
        }
        if (LocalLightStrength2 > 0.0) {
            addLocalLight(lights, surface, LocalLightPos2, LocalLightColor2, LocalLightStrength2,
                    reflectedView, localRough * localRough, spread * spread, haloExp);
        }
        if (LocalLightStrength3 > 0.0) {
            addLocalLight(lights, surface, LocalLightPos3, LocalLightColor3, LocalLightStrength3,
                    reflectedView, localRough * localRough, spread * spread, haloExp);
        }
        if (LocalLightStrength4 > 0.0) {
            addLocalLight(lights, surface, LocalLightPos4, LocalLightColor4, LocalLightStrength4,
                    reflectedView, localRough * localRough, spread * spread, haloExp);
        }
    }
    if (hasGlare) {
        glare = tintGlare(glare + lights.glare * (gr * 0.22), linearBase, wet)
                * (GlareStrength * 0.25) * mix(1.0, 0.2, sunBehind);
#ifdef TACZFIXES_REACTIVE_FINISH
        if (rfCandyCoat > 0.0) {
            float peak = max(glare.r, max(glare.g, glare.b));
            glare = mix(glare, glare * base.rgb / (1.0 + 11.0 * peak), rfCandyCoat);
        }
#endif
    }
    if (EmissionPass != 0) {
        if (GlareDepthTest != 0 && gl_FragCoord.z > texture(Sampler5, gl_FragCoord.xy / ScreenSize).r + 0.000001) discard;
        fragColor = vec4((glow + glare) * fog, alpha);
        fragEmission = taczfixesPackDepth(gl_FragCoord.z);
        return;
    }

    vec3 lightTint = localAmbientSum();
    float torchSum = clamp(localStrength, 0.0, 1.5);
    vec3 torchCol = torchSum > 0.01 ? lightTint / max(torchSum, 1e-3) : vec3(1.0, 0.55, 0.22);
    vec3 environment = skyEnvironment(reflectedWorld);
    // 局部光"光探针": 近火把时环境反射整体抬亮偏暖。镜像高光点滑出模型轮廓后,
    // 表面仍应有一层宽反光(DGS 的 envL = max(skyL, 0.55 * torch) 做法)。
    float envLum = dot(environment, vec3(0.2126, 0.7152, 0.0722));
    vec3 envHue = clamp(environment / max(envLum, 1e-3), vec3(0.0), vec3(1.6));
    float liftedLum = max(envLum, 0.25 * torchSum);
    environment = mix(environment, liftedLum * mix(envHue, torchCol, 0.55), 0.22);
    environment += lightTint * 0.03;
    vec3 envTint = mix(min(linearBase * 1.3, vec3(0.8)), min(f0 * 2.0, vec3(0.9)), metallic)
            * (0.15 + 0.85 * baseLuma);
    float litFacing = max(nl * sunVisibility, firstFacing * LocalLightStrength1);
    float envFace = mix(0.55, 1.0, smoothstep(0.0, 0.4, litFacing));
    float envTorchBright = clamp(torchSum, 0.0, 1.0);
    float envLocalBright = clamp(exposure * 0.80 + envTorchBright * 0.40, 0.0, 1.0);
    // 环境反射固定 1.0 倍(不再随亮度增强), 亮度只用于下面的 SSR 自适应。
    vec3 indirect = environment * envTint * fres * kRefl * mix(0.55, 1.0, envFace) * ao;
    // SSR 自适应: 步数暗处 ×0.35、亮处 ×1.5; 强度越亮越高、越暗越低。
    float capturedSky = 0.0;
    if (SSRStrength > 0.001) {
        indirect = applyScreenReflection(indirect, n, reflectedSsr, roughness, metallic,
                envLocalBright, sceneGain, capturedSky);
    }

    float specAmt = baseRefl + 2.2 * chrome * chrome;
    float sunAlignment = dot(reflectedView, l);
    // 日/月是大面积光源, 用更宽的盘和更低的环指数; 侧对时也能看到反光。
    float spreadC = radians(6.0 + roughness * 40.0) * (1.0 - 0.35 * chrome * (1.0 - roughness));
    float haloExpC = mix(40.0, 8.0, clamp(baseRefl, 0.0, 1.0));
    float diskC = 0.0;
    float haloC = 0.0;
    if (sunVisibility > 0.0) {
        // 已映出实际日月时淡出近似光盘，保留光源照明和柔光环。
        diskC = smoothstep(cos(spreadC), cos(spreadC * 0.40), sunAlignment)
                * sunVisibility * (1.0 - capturedSky);
        haloC = pow(max(sunAlignment, 0.0), haloExpC) * sunVisibility;
    }
    vec3 diskTerm = (CelestialColor * diskC * 0.75 + lightTint * lights.disk * 0.16)
            * specAmt * kRefl * (0.5 + 0.5 * fres);
    vec3 haloTerm = (CelestialColor * haloC + lightTint * lights.halo * 0.45)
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
            + lights.direct * ao
            + indirect + diskTerm + haloTerm + sheenTerm + celestialSheen) * metalAtten;
    reflection *= mix(1.0, 0.55, sunBehind);
    // 眩光: 主通道只加 0.35 倍作为清晰核心; 完整眩光值写进第二颜色附件, 由泛光链路模糊成外圈光晕。
    if (hasGlare) {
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
    reflection = mapGunReflection(reflection, base.rgb);

    vec3 color;
    if (PackPass != 0) {
        color = packColor * wetShade;
        color += reflection * (1.0 - color);
    } else {
        color = (wetBase * lightMapColor.rgb * vertexColor.rgb + camoFill * wetShade) * ColorModulator.rgb;
        color += reflection * (1.0 - color);
        float sunDiffuse = max(nl, 0.0) * exposure * sunVisibility;
        color += CelestialColor * sunDiffuse * wetBase * 0.30 * ao;
        color += CelestialColor * wetBase * SkyAmbient * exposure * 0.12 * ao;
        color += lightTint * wetBase * 0.02 * ao;
        color = mix(overlayColor.rgb, color, overlayColor.a);
        color = mix(color, base.rgb * rawVertexColor.rgb * ColorModulator.rgb,
                clamp(emission * EmissionStrength, 0.0, 1.0));
    }
    color += directGlow;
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
    writeSurface(color, alpha, glow + glare, fog, surfaceDepth);
}
