#version 150
// 可见性遮罩: 用发光像素自己的深度和最终场景深度比较, 把被后画的前景(比如第一人称手臂)挡住的部分去掉。
// 深度是 24 位打包在 RGB 里, alpha 恒为 1(混合时不破坏深度数据)。
// 输出 alpha = 该像素光源的窗口深度(0 = 该处没有(可见的)发光)。模糊 pass 会把 alpha 一起按高斯
// 加权平均, 合成时再用它判断"这个光晕落在的前景是不是比光源更近"。
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform sampler2D ScopeMask;
uniform int HasScopeMask;
uniform int StrictDepth;
in vec2 texCoord;
out vec4 fragColor;
float unpackDepth(vec4 enc) {
    return dot(enc.rgb, vec3(1.0, 1.0 / 255.0, 1.0 / 65025.0));
}
vec4 visibleWorldEmission(ivec2 pixel) {
    vec3 color = texelFetch(Sampler0, pixel, 0).rgb;
    float depth = unpackDepth(texelFetch(Sampler1, pixel, 0));
    float scene = texelFetch(Sampler2, pixel, 0).r;
    if (depth <= 0.0 || depth > scene + 0.000001) {
        return vec4(0.0);
    }
    // Expand depth precision near the far plane, where most world geometry lies.
    float proximity = sqrt(sqrt(max(1.0 - depth, 0.0)));
    return vec4(color, proximity * dot(color, vec3(1.0 / 3.0)));
}
void main() {
    if (StrictDepth != 0) {
        ivec2 size = textureSize(Sampler0, 0);
        vec2 pixel = texCoord * vec2(size) - 0.5;
        ivec2 origin = ivec2(floor(pixel));
        vec2 weights = fract(pixel);
        ivec2 end = size - 1;
        vec4 bottom = mix(visibleWorldEmission(clamp(origin, ivec2(0), end)),
                          visibleWorldEmission(clamp(origin + ivec2(1, 0), ivec2(0), end)), weights.x);
        vec4 top = mix(visibleWorldEmission(clamp(origin + ivec2(0, 1), ivec2(0), end)),
                       visibleWorldEmission(clamp(origin + ivec2(1, 1), ivec2(0), end)), weights.x);
        fragColor = mix(bottom, top, weights.y);
        return;
    }
    if (HasScopeMask != 0 && texture(ScopeMask, texCoord).r > 0.5) {
        fragColor = vec4(0.0);
        return;
    }
    vec4 emission = texture(Sampler0, texCoord);
    float emissionDepth = unpackDepth(texture(Sampler1, texCoord));
    float sceneDepth = texture(Sampler2, texCoord).r;
    // 深度为 0 = 该像素的光源深度不可信(没写进来): 宁可丢掉这处泛光, 也不能让它漏过前景。
    bool visible = emissionDepth > 0.0 && emissionDepth <= sceneDepth + 0.000001;
    fragColor = vec4(visible ? emission.rgb : vec3(0.0), visible ? emissionDepth : 0.0);
}
