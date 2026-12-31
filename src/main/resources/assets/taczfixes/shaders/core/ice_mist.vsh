#version 150

in vec3 Position;
uniform mat4 GunToView;
uniform mat4 Projection;
uniform vec4 Barrel;
uniform vec4 Mist; // clock, visibility, daylight, activity
out vec2 uv;
flat out vec3 vapor;

void main() {
    float id = Position.z;
    float seed = fract(0.618034 * id + 0.27);
    float age = fract(Mist.x * (21.0 + mod(id, 5.0)) + seed);
    float side = 2.0 * mod(id, 2.0) - 1.0;
    float along = fract(0.3618 * id + 0.08);
    float z = mix(Barrel.x * 0.88, Barrel.y, along) - 0.82 * age;
    float x = side * (Barrel.w * (0.76 + 0.24 * along) + 0.18 + 0.85 * age);
    float y = Barrel.z * z / Barrel.x - 0.64 + 0.38 * sin(7.1 * id);
    vec3 center = (GunToView * vec4(x, y, z, 1.0)).xyz;
    float unit = length(GunToView[0].xyz);
    // Cold air spills down from the metal even when the weapon is tilted.
    center.y -= unit * (0.38 + age * (1.62 + 1.50 * age + 0.48 * Mist.w));
    center.x += unit * 0.29 * sin(5.3 * age + 3.7 * id);
    float fade = smoothstep(0.0, 0.28, age) * (1.0 - smoothstep(0.50, 1.0, age));
    fade *= smoothstep(3.0, 8.0, -center.z / max(unit, 0.000001));
    uv = Position.xy;
    vapor = vec3(seed, age, fade * Mist.y * (1.0 + 0.73 * Mist.w));
    center.xy += unit * uv * vec2(1.95 + 1.32 * age, 1.0 + 0.96 * age) * (1.0 + 0.14 * Mist.w);
    gl_Position = Projection * vec4(center, 1.0);
}
