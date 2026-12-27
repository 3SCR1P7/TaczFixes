#version 150
#moj_import <taczfixes:gun_effects.glsl>
#moj_import <taczfixes:particle_cycle.glsl>

uniform sampler2D OutlineDepth;
uniform sampler2D SceneDepth;
uniform float PreviousTime;
out vec4 fragColor;

void main() {
    ivec2 slot = ivec2(gl_FragCoord.xy);
    ivec2 size = textureSize(OutlineDepth, 0);
    ivec2 grid = (size + 31) / 32;
    int index = slot.y * grid.x + slot.x;
    float phase = particlePhase(index);
    float cycle = CosmeticTime + phase;
    // Empty slots also stay empty until the next birth. Moving the outline
    // across a probe must never introduce a particle halfway through its life.
    fragColor = vec4(0.0);
    if (PreviousTime < 0.0) {
        if (fract(cycle) > 0.016) return;
    } else if (mod(floor(PreviousTime + phase), 300.0) == mod(floor(cycle), 300.0)) {
        fragColor = texelFetch(ParticleState, slot, 0);
        return;
    }
    vec2 seed = particleSeed(index, cycle);
    int axis = index / (grid.x * grid.y);
    int segment = index % grid[axis];
    int laneIndex = (index / grid[axis]) % grid[1 - axis];
    int lane = laneIndex * 32 + 16;
    if (lane >= size[1 - axis] + 4) return;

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

    // XY = birth pixel, Z = visibility depth, signed W = style and outward direction.
    fragColor = vec4(vec2(origin), depth, float(id * direction[axis]));
}
