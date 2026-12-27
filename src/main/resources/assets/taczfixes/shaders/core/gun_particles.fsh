#version 150
uniform sampler2D CosmeticLetters;
uniform sampler2D OutlineDepth;
uniform sampler2D SceneDepth;
uniform sampler2D ScopeMask;
uniform int HasScopeMask;
flat in int particleIndex;
flat in float sourceDepth;
flat in vec2 center;
flat in vec2 rotation;
flat in int shape;
flat in float glyphSeed;
flat in float fade;
out vec4 fragColor;
float particleShape(vec2 d, int shape, float seed) {
    if (shape == 0) {
        int code = 65 + int(floor(seed * 26.0));
        vec2 glyph = vec2(code % 16, code / 16);
        vec2 uv = (glyph + 0.5 + vec2(d.x, -d.y) / 16.0) / 16.0;
        return textureLod(CosmeticLetters, uv, 0.0).a;
    }
    if (shape == 1) {
        vec2 a = abs(d);
        float star = a.x + a.y + 0.85 * a.x * a.y;
        return 1.0 - smoothstep(5.5, 7.5, star);
    }
    float triangle = max(abs(d.x) * 0.8660254 + d.y * 0.5, -d.y);
    return 1.0 - smoothstep(0.55, 1.45, abs(triangle - 3.1));
}

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    if (texelFetch(OutlineDepth, pixel, 0).a > 0.0) discard;
    if (HasScopeMask != 0 && texelFetch(ScopeMask, pixel, 0).r > 0.5) discard;
    if (sourceDepth > texelFetch(SceneDepth, pixel, 0).r + 0.000001) discard;
    vec2 d = gl_FragCoord.xy - center;
    d = mat2(rotation.x, rotation.y, -rotation.y, rotation.x) * d;
    if (any(greaterThanEqual(abs(d), vec2(8.0)))) discard;
    float alpha = particleShape(d, shape, glyphSeed) * fade;
    if (alpha < 0.5 / 255.0) discard;
    ivec3 bytes = ivec3(particleIndex, particleIndex >> 8, particleIndex >> 16) & 255;
    fragColor = vec4(vec3(bytes) / 255.0, alpha);
}
