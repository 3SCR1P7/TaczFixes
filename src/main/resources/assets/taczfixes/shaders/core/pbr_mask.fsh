#version 150
#moj_import <taczfixes:gun_effects.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform int StrictDepth;
in vec2 texCoord;
out vec4 fragColor;

bool visibleDepth(float depth, float scene) {
    return depth > 0.0 && depth <= scene + 0.000001;
}

vec4 bloomSource(vec3 color, float depth) {
    if (StrictDepth == 0) return vec4(color, depth);
    // Preserve the brightness-weighted proximity used for world occlusion.
    float proximity = sqrt(sqrt(max(1.0 - depth, 0.0)));
    return vec4(color, proximity * dot(color, vec3(1.0 / 3.0)));
}

vec4 visibleEmission(ivec2 pixel) {
    vec4 data = texelFetch(Sampler1, pixel, 0);
    float depth = unpackDepth(data);
    if (!visibleDepth(depth, texelFetch(Sampler2, pixel, 0).r)) return vec4(0.0);
    if (HasScopeMask != 0 && texelFetch(ScopeMask, pixel, 0).r > 0.5) return vec4(0.0);
    vec3 color = texelFetch(Sampler0, pixel, 0).rgb;
    if (HasCosmetics != 0) {
        color += gunOutline(Sampler1, pixel, data).rgb * 0.65;
    }
    return bloomSource(color, depth);
}

void main() {
    if (HasScopeMask != 0 && texture(ScopeMask, texCoord).r > 0.5) {
        fragColor = vec4(0.0);
        return;
    }
    if (StrictDepth == 0 && HasCosmetics == 0) {
        float depth = unpackDepth(texture(Sampler1, texCoord));
        fragColor = visibleDepth(depth, texture(Sampler2, texCoord).r)
                ? vec4(texture(Sampler0, texCoord).rgb, depth) : vec4(0.0);
        return;
    }
    // Test edges and visibility before downsampling. Never interpolate style ids.
    ivec2 size = textureSize(Sampler1, 0);
    vec2 position = texCoord * vec2(size);
    vec2 pixel = position - 0.5;
    ivec2 origin = ivec2(floor(pixel));
    vec2 weights = fract(pixel);
    ivec2 end = size - 1;
    vec4 bottom = mix(visibleEmission(clamp(origin, ivec2(0), end)),
                      visibleEmission(clamp(origin + ivec2(1, 0), ivec2(0), end)), weights.x);
    vec4 top = mix(visibleEmission(clamp(origin + ivec2(0, 1), ivec2(0), end)),
                   visibleEmission(clamp(origin + ivec2(1, 1), ivec2(0), end)), weights.x);
    fragColor = mix(bottom, top, weights.y);
    if (CosmeticParticles != 0 && styleAt(Sampler1, ivec2(position)) == 0) {
        float depth;
        vec4 particle = edgeParticle(Sampler1, Sampler2, position, depth);
        if (particle.a > 0.0 && visibleDepth(depth, texture(Sampler2, texCoord).r)) {
            vec4 glow = bloomSource(particle.rgb * 0.65, depth);
            fragColor.rgb += glow.rgb;
            fragColor.a = StrictDepth != 0 ? fragColor.a + glow.a : max(fragColor.a, glow.a);
        }
    }
}
