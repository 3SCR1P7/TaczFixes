#version 150
#ifdef GL_ARB_explicit_attrib_location
#extension GL_ARB_explicit_attrib_location : enable
#define TACZ_TARGET(index) layout(location = index)
#else
#define TACZ_TARGET(index)
#endif
// 半分辨率场景捕获: 采样主目标的颜色与深度纹理, 写到两张半分辨率目标。
// 颜色供 SSR 采样，alpha 标记天空；深度按 16 位打包到 RG，供射线步进比较。
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
// 0: 普通场景采集，1: 记录绘云前的天空区域，2: 使用该区域采集画完云的场景。
uniform int SkyCaptureMode;
in vec2 texCoord;
TACZ_TARGET(0) out vec4 colorOut;
TACZ_TARGET(1) out vec4 depthOut;
void main() {
    ivec2 sourceSize = textureSize(Sampler0, 0);
    ivec2 lastPixel = sourceSize - ivec2(1);
    ivec2 firstPixel = clamp(ivec2(floor(texCoord * vec2(sourceSize) - vec2(1.0))),
            ivec2(0), lastPixel);
    ivec2 pixel0 = firstPixel;
    ivec2 pixel1 = clamp(firstPixel + ivec2(1, 0), ivec2(0), lastPixel);
    ivec2 pixel2 = clamp(firstPixel + ivec2(0, 1), ivec2(0), lastPixel);
    ivec2 pixel3 = clamp(firstPixel + ivec2(1, 1), ivec2(0), lastPixel);
    float depth0 = texelFetch(Sampler1, pixel0, 0).r;
    float depth1 = texelFetch(Sampler1, pixel1, 0).r;
    float depth2 = texelFetch(Sampler1, pixel2, 0).r;
    float depth3 = texelFetch(Sampler1, pixel3, 0).r;
    // Before clouds only the nearest depth matters, not its source pixel.
    if (SkyCaptureMode == 1) {
        float nearest = min(min(depth0, depth1), min(depth2, depth3));
        colorOut = vec4(float(nearest >= 1.0), 0.0, 0.0, 1.0);
        depthOut = vec4(0.0);
        return;
    }
    ivec2 nearestPixel = pixel0;
    float d = depth0;
    if (depth1 < d) {
        nearestPixel = pixel1;
        d = depth1;
    }
    if (depth2 < d) {
        nearestPixel = pixel2;
        d = depth2;
    }
    if (depth3 < d) {
        nearestPixel = pixel3;
        d = depth3;
    }
    // 先记录整个 2×2 区域是否都没有世界几何，再从绘云后的画面读取同一区域的颜色。
    bool skyRegion = d >= 1.0;
    if (SkyCaptureMode == 2) {
        skyRegion = texelFetch(Sampler2, ivec2(gl_FragCoord.xy), 0).r > 0.5;
    }
    if (skyRegion) {
        vec3 sky = texelFetch(Sampler0, pixel0, 0).rgb + texelFetch(Sampler0, pixel1, 0).rgb
                + texelFetch(Sampler0, pixel2, 0).rgb + texelFetch(Sampler0, pixel3, 0).rgb;
        colorOut = vec4(sky * 0.25, 1.0);
        d = 1.0;
    } else {
        colorOut = vec4(texelFetch(Sampler0, nearestPixel, 0).rgb, 0.0);
    }
    d = clamp(d, 0.0, 1.0);
    float scaled = d * 255.0;
    float hi = floor(scaled);
    float lo = scaled - hi;
    depthOut = vec4(hi / 255.0, lo, 0.0, 1.0);
}
