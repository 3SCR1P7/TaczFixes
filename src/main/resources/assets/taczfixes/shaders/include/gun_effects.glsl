uniform sampler2D CosmeticPalette;
uniform sampler2D CosmeticLetters;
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

float particleHash(vec2 cell) {
    vec3 p = fract(cell.xyx * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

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

// A particle may cross lane boundaries. At 200% it travels up to 55 pixels,
// with a lateral component below 36 px (plus 4 px jitter and 8 px glyph radius).
vec4 edgeParticle(sampler2D depthMap, sampler2D scene, vec2 position, out float depth) {
    depth = 0.0;
    ivec2 size = textureSize(depthMap, 0);
    for (int axis = 0; axis < 2; ++axis) {
        ivec2 along = axis == 0 ? ivec2(1, 0) : ivec2(0, 1);
        ivec2 across = along.yx;
        vec2 local = axis == 0 ? position : position.yx;
        ivec2 cell = ivec2(floor(local / 32.0));
        for (int laneIndex = cell.y - 1; laneIndex <= cell.y + 1; ++laneIndex) {
            float lane = float(laneIndex * 32 + 16);
            if (lane >= float(size[1 - axis]) + 4.0 || lane < 0.0) continue;
            for (int segment = cell.x - 2; segment <= cell.x + 2; ++segment) {
                int start = segment * 32;
                if (start < 0 || start >= size[axis]) continue;
                vec2 key = vec2(segment, laneIndex + axis * 997);
                float cycle = CosmeticTime + particleHash(key + 13.0);
                float age = fract(cycle);
                if (abs(local.y - lane) >= 12.0 + 36.0 * age
                        || abs(local.x - float(start + 16)) > 25.0 + 55.0 * age) continue;
                // Keep the velocity fixed for this emission, including across the 60 s timer wrap.
                vec2 seed = key + vec2(mod(floor(cycle), 60.0) * 73.0, 71.0);
                float shift = (particleHash(seed + 31.0) - 0.5) * 8.0;
                float lateral = floor(lane + shift) + 0.5;
                float sideways = (particleHash(seed + 19.0) - 0.5) * 1.28;
                float distanceAtBaseSpeed = age * mix(14.0, 27.5, particleHash(seed + 47.0));
                float maxDrift = sideways * distanceAtBaseSpeed * 2.0;
                float offset = local.y - lateral;
                if (abs(offset - clamp(offset, min(0.0, maxDrift), max(0.0, maxDrift))) >= 8.0) continue;
                ivec2 a = along * start + across * int(lateral);
                ivec2 b = a + along * 32;
                int first = styleAt(depthMap, a);
                int last = styleAt(depthMap, b);
                if ((first == 0) == (last == 0)) continue;
                int id = max(first, last);
                ivec4 settings = gunSettings(id);
                if (settings.w == 0 || particleHash(seed) >= float(settings.w) * 0.01) continue;
                ivec4 motion = gunMotion(id);
                float speed = float(motion.z) * 0.01;
                float drift = sideways * distanceAtBaseSpeed * speed;
                if (abs(offset - drift) >= 8.0) continue;
                float travel = 1.0 + sqrt(1.0 - sideways * sideways) * distanceAtBaseSpeed * speed;
                float center = float(start + 16) + (first != 0 ? travel : -travel);
                if (abs(local.x - center) > 25.0) continue;
                ivec2 direction = first != 0 ? along : -along;
                ivec2 origin = first != 0 ? a : b;
                for (int distance = 16; distance > 0; distance /= 2) {
                    ivec2 probe = origin + direction * distance;
                    if (styleAt(depthMap, probe) == id) origin = probe;
                }
                vec2 d = position - (vec2(origin) + 0.5 + vec2(direction) * travel + vec2(across) * drift);
                if (any(greaterThanEqual(abs(d), vec2(8.0)))) continue;
                if (any(lessThan(origin, ivec2(0))) || any(greaterThanEqual(origin, size))) continue;
                if (!openEdge(depthMap, origin + direction, direction, id)) continue;
                if (HasScopeMask != 0 && texelFetch(ScopeMask, origin, 0).r > 0.5) continue;
                float sourceDepth = unpackDepth(texelFetch(depthMap, origin, 0));
                if (sourceDepth <= 0.0 || sourceDepth > texelFetch(scene, origin, 0).r + 0.000001) continue;
                if (motion.w != 0) {
                    float angle = particleHash(seed + 83.0) * 6.2831853;
                    float c = cos(angle);
                    float s = sin(angle);
                    d = mat2(c, s, -s, c) * d;
                    // Keep rotated letters inside their own atlas cell.
                    if (any(greaterThanEqual(abs(d), vec2(8.0)))) continue;
                }
                float alpha = particleShape(d, settings.z, particleHash(seed + 53.0));
                alpha *= smoothstep(0.0, 0.1, age) * (1.0 - smoothstep(0.55, 1.0, age));
                if (alpha <= 0.0) continue;
                depth = sourceDepth;
                vec3 color = gunColor(id, settings.y, motion, vec2(origin) + 0.5, vec2(size)).rgb;
                return vec4(color * 1.3 * alpha, alpha);
            }
        }
    }
    return vec4(0.0);
}
