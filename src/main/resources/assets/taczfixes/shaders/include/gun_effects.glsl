uniform sampler2D CosmeticPalette;
uniform sampler2D ParticleLayer;
uniform sampler2D ParticleState;
uniform sampler2D ScopeMask;
uniform int HasScopeMask;
uniform int HasCosmetics;
uniform int CosmeticParticles;
uniform float CosmeticTime;

float unpackDepth(vec4 data) {
    return dot(data.rgb, vec3(1.0, 1.0 / 255.0, 1.0 / 65025.0));
}

int gunStyle(vec4 data) {
    return int(round(data.a * 255.0));
}

// Color rows are followed by two rows of per-style settings.
ivec4 gunSettings(int id) {
    int row = textureSize(CosmeticPalette, 0).y - 2;
    return ivec4(round(texelFetch(CosmeticPalette, ivec2(id, row), 0) * 255.0));
}

// Angle, scroll speed (zero for static), drift speed, random orientation.
ivec4 gunMotion(int id) {
    int row = textureSize(CosmeticPalette, 0).y - 1;
    return ivec4(round(texelFetch(CosmeticPalette, ivec2(id, row), 0) * 255.0));
}

vec4 gunColor(int id, int count, ivec4 motion, vec2 pixel, vec2 size) {
    if (count <= 1) return texelFetch(CosmeticPalette, ivec2(id, 0), 0);
    float angle = radians(float(motion.x));
    vec2 axis = max(vec2(cos(angle), sin(angle)), vec2(0.0));
    float position = dot(vec2(pixel.x, size.y - pixel.y), axis) / dot(size, axis);
    float index = clamp(position, 0.0, 1.0) * float(count - 1);
    if (motion.y > 0) {
        index = fract(2.0 * position - CosmeticTime * float(motion.y) / 300.0) * float(count);
    }
    int first = min(int(index), count - 1);
    int next = first + 1 == count ? 0 : first + 1;
    float blend = fract(index);
    if (motion.y > 0) blend = 0.5 - 0.5 * cos(3.14159265 * blend);
    return mix(texelFetch(CosmeticPalette, ivec2(id, first), 0),
               texelFetch(CosmeticPalette, ivec2(id, next), 0), blend);
}

int styleAt(sampler2D depthMap, ivec2 pixel) {
    return gunStyle(texelFetch(depthMap, clamp(pixel, ivec2(0), textureSize(depthMap, 0) - 1), 0));
}

// A crack between faces may leave single uncovered texels. Require a patch of
// background beyond the edge, including both sides of the outward direction.
bool openEdge(sampler2D depthMap, ivec2 outside, ivec2 stepOut, int id) {
    if (styleAt(depthMap, outside) == id) return false;
    ivec2 tangent = ivec2(-stepOut.y, stepOut.x);
    ivec2 next = outside + stepOut;
    return styleAt(depthMap, next) != id
        && styleAt(depthMap, next + tangent) != id
        && styleAt(depthMap, next - tangent) != id
        && styleAt(depthMap, next + stepOut) != id;
}

// The body and mounted parts share one id. Changes in light, texture or depth are not edges.
bool gunEdge(sampler2D depthMap, ivec2 pixel, int id, int width) {
    int diagonal = int(round(float(width) * 0.70710678));
    ivec2 offsets[4] = ivec2[4](ivec2(width, 0), ivec2(0, width),
            ivec2(diagonal, diagonal), ivec2(diagonal, -diagonal));
    for (int i = 0; i < 4; ++i) {
        ivec2 direction = sign(offsets[i]);
        if (openEdge(depthMap, pixel + offsets[i], direction, id)
                || openEdge(depthMap, pixel - offsets[i], -direction, id)) {
            return true;
        }
    }
    return false;
}

vec4 gunOutline(sampler2D depthMap, ivec2 pixel, vec4 data) {
    int id = gunStyle(data);
    if (id == 0) return vec4(0.0);
    ivec4 settings = gunSettings(id);
    if (settings.x == 0 || !gunEdge(depthMap, pixel, id, settings.x)) return vec4(0.0);
    vec4 color = gunColor(id, settings.y, gunMotion(id), vec2(pixel) + 0.5, vec2(textureSize(depthMap, 0)));
    float brightness = round(color.a * 255.0) * 0.01;
    return vec4(color.rgb * brightness, min(brightness, 1.0));
}

// The sprite layer stores a 24-bit slot index and coverage. Both passes use
// the original depth and gradient position, even after the gun has moved away.
vec4 readParticle(ivec2 pixel, ivec2 size, out float depth) {
    vec4 layer = texelFetch(ParticleLayer, pixel, 0);
    depth = 0.0;
    if (layer.a == 0.0) return vec4(0.0);
    ivec3 bytes = ivec3(round(layer.rgb * 255.0));
    int index = bytes.x + (bytes.y << 8) + (bytes.z << 16);
    int width = textureSize(ParticleState, 0).x;
    vec4 state = texelFetch(ParticleState, ivec2(index % width, index / width), 0);
    depth = state.z;
    int id = int(abs(state.w));
    vec3 color = gunColor(id, gunSettings(id).y, gunMotion(id), state.xy + 0.5, vec2(size)).rgb;
    return vec4(color * 1.3 * layer.a, layer.a);
}
