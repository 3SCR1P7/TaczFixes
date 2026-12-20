#version 150
#moj_import <taczfixes:gun_effects.glsl>

in vec3 Position;
uniform sampler2D OutlineDepth;
uniform sampler2D SceneDepth;
flat out ivec2 sourcePixel;
flat out float sourceDepth;
flat out vec2 center;
flat out vec2 rotation;
flat out int styleId;
flat out int shape;
flat out float glyphSeed;
flat out float fade;

float particleHash(vec2 cell) {
    vec3 p = fract(cell.xyx * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

void main() {
    // Rejected candidates collapse outside the clip volume.
    gl_Position = vec4(2.0, 2.0, 0.0, 1.0);
    ivec2 size = textureSize(OutlineDepth, 0);
    ivec2 grid = (size + 31) / 32;
    // Reverse traversal keeps the original horizontal-first priority for overlapping sprites.
    int index = 2 * grid.x * grid.y - 1 - gl_InstanceID;
    int axis = index / (grid.x * grid.y);
    int segment = index % grid[axis];
    int laneIndex = (index / grid[axis]) % grid[1 - axis];
    int lane = laneIndex * 32 + 16;
    if (lane >= size[1 - axis] + 4) return;

    vec2 key = vec2(segment, laneIndex + axis * 997);
    float cycle = CosmeticTime + particleHash(key + 13.0);
    float age = fract(cycle);
    vec2 seed = key + vec2(mod(floor(cycle), 60.0) * 73.0, 71.0);
    float shift = (particleHash(seed + 31.0) - 0.5) * 8.0;
    ivec2 along = axis == 0 ? ivec2(1, 0) : ivec2(0, 1);
    ivec2 across = along.yx;
    ivec2 a = along * (segment * 32) + across * int(floor(float(lane) + shift));
    ivec2 b = a + along * 32;
    int first = styleAt(OutlineDepth, a);
    int last = styleAt(OutlineDepth, b);
    if ((first == 0) == (last == 0)) return;
    int id = max(first, last);
    ivec4 settings = gunSettings(id);
    if (settings.w == 0 || particleHash(seed) >= float(settings.w) * 0.01) return;

    ivec2 direction = first != 0 ? along : -along;
    ivec2 origin = first != 0 ? a : b;
    for (int distance = 16; distance > 0; distance /= 2) {
        ivec2 probe = origin + direction * distance;
        if (styleAt(OutlineDepth, probe) == id) origin = probe;
    }
    if (any(greaterThanEqual(origin, size))) return;
    if (!openEdge(OutlineDepth, origin + direction, direction, id)) return;
    if (HasScopeMask != 0 && texelFetch(ScopeMask, origin, 0).r > 0.5) return;
    float depth = unpackDepth(texelFetch(OutlineDepth, origin, 0));
    if (depth <= 0.0 || depth > texelFetch(SceneDepth, origin, 0).r + 0.000001) return;

    ivec4 motion = gunMotion(id);
    float sideways = (particleHash(seed + 19.0) - 0.5) * 1.28;
    float travel = age * mix(14.0, 27.5, particleHash(seed + 47.0)) * float(motion.z) * 0.01;
    center = vec2(origin) + 0.5 + vec2(direction) * (1.0 + sqrt(1.0 - sideways * sideways) * travel)
            + vec2(across) * sideways * travel;
    float angle = motion.w == 0 ? 0.0 : particleHash(seed + 83.0) * 6.2831853;
    rotation = vec2(cos(angle), sin(angle));
    shape = settings.z;
    glyphSeed = particleHash(seed + 53.0);
    fade = smoothstep(0.0, 0.1, age) * (1.0 - smoothstep(0.55, 1.0, age));
    sourcePixel = origin;
    sourceDepth = depth;
    styleId = id;
    vec2 position = center + Position.xy * 8.0;
    gl_Position = vec4(position * 2.0 / vec2(size) - 1.0, 0.0, 1.0);
}
