#version 150

uniform vec4 Mist;
in vec2 uv;
flat in vec3 vapor;
out vec4 fragColor;

float hash(vec2 p) {
    vec3 v = fract(p.xyx * vec3(0.1031, 0.1030, 0.0973));
    v += dot(v, v.yzx + 33.33);
    return fract((v.x + v.y) * v.z);
}

float field(vec2 p) {
    vec2 cell = floor(p);
    vec2 f = fract(p);
    f *= f * (3.0 - 2.0 * f);
    return mix(mix(hash(cell), hash(cell + vec2(1, 0)), f.x),
               mix(hash(cell + vec2(0, 1)), hash(cell + vec2(1, 1)), f.x), f.y);
}

void main() {
    float edge = max(0.0, 1.0 - dot(uv, uv));
    vec2 p = uv * vec2(1.85, 1.32) + 19.0 * vapor.x;
    vec2 flow = vec2(0.68, 0.95) * vapor.y;
    float curl = field(p + flow);
    p.y += 0.76 * (curl - 0.5);
    float density = 0.52 * curl + 0.32 * field(p * vec2(1.8, 3.1) - flow)
                  + 0.16 * field(p * vec2(4.1, 6.2) + flow);
    float opacity = 0.18 * vapor.z * edge * edge * smoothstep(0.12, 0.80, density);
    vec3 tint = mix(vec3(0.33, 0.46, 0.56), vec3(0.84, 0.94, 0.99), Mist.z);
    fragColor = vec4(tint, opacity);
}
