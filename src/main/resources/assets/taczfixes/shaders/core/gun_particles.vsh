#version 150
#moj_import <taczfixes:gun_effects.glsl>
#moj_import <taczfixes:particle_cycle.glsl>

in vec3 Position;
uniform sampler2D OutlineDepth;
flat out int particleIndex;
flat out float sourceDepth;
flat out vec2 center;
flat out vec2 rotation;
flat out int shape;
flat out float glyphSeed;
flat out float fade;

void main() {
    gl_Position = vec4(2.0, 2.0, 0.0, 1.0);
    ivec2 grid = textureSize(ParticleState, 0);
    int index = grid.x * grid.y - 1 - gl_InstanceID;
    ivec2 slot = ivec2(index % grid.x, index / grid.x);
    vec4 state = texelFetch(ParticleState, slot, 0);
    if (state.w == 0.0) return;

    int id = int(abs(state.w));
    ivec2 along = slot.y < grid.y / 2 ? ivec2(1, 0) : ivec2(0, 1);
    ivec2 direction = along * int(sign(state.w));
    ivec2 across = along.yx;
    float cycle = CosmeticTime + particlePhase(index);
    float age = fract(cycle);
    vec2 seed = particleSeed(index, cycle);
    ivec2 size = textureSize(OutlineDepth, 0);
    ivec4 settings = gunSettings(id);
    ivec4 motion = gunMotion(id);
    float sideways = (particleHash(seed + 19.0) - 0.5) * 1.28;
    float travel = age * mix(14.0, 27.5, particleHash(seed + 47.0)) * float(motion.z) * 0.01;
    center = state.xy + 0.5 + vec2(direction) * (1.0 + sqrt(1.0 - sideways * sideways) * travel)
            + vec2(across) * sideways * travel;
    float angle = motion.w == 0 ? 0.0 : particleHash(seed + 83.0) * 6.2831853;
    rotation = vec2(cos(angle), sin(angle));
    shape = settings.z;
    glyphSeed = particleHash(seed + 53.0);
    fade = smoothstep(0.0, 0.1, age) * (1.0 - smoothstep(0.55, 1.0, age));
    particleIndex = index;
    sourceDepth = state.z;
    vec2 position = center + Position.xy * 8.0;
    gl_Position = vec4(position * 2.0 / vec2(size) - 1.0, 0.0, 1.0);
}
