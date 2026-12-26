#version 150

uniform sampler2D Sampler0;
uniform float Age;
uniform int Effect;
in vec2 local;
in vec3 modelPosition;
in vec3 viewPosition;
in float detail;
flat in int layer;
flat in vec3 spark;
flat in vec4 screen;
flat in float blastTime;
out vec4 fragColor;

const vec3 gold = vec3(1.0, 0.64, 0.19);
const vec3 aqua = vec3(0.20, 0.72, 1.0);
const vec3 soul = vec3(0.035, 0.94, 0.85);
const vec3 ember = vec3(1.0, 0.16, 0.022);
const vec3 violet = vec3(0.51, 0.23, 0.99);
float aa;

mat2 turn(float a) {
    return mat2(cos(a), sin(a), -sin(a), cos(a));
}

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(vec3(i, 0)), hash(vec3(i + vec2(1, 0), 0)), f.x),
               mix(hash(vec3(i + vec2(0, 1), 0)), hash(vec3(i + vec2(1, 1), 0)), f.x), f.y);
}

float turbulence(vec2 p) {
    mat2 spin = mat2(1.68, 1.23, -1.23, 1.68);
    vec2 q = spin * p + 5.74;
    return 0.55 * noise(p) + 0.29 * noise(q) + 0.16 * noise(spin * q);
}

float fillShape(float d) { return 1.0 - smoothstep(-aa, aa, d); }
float glow(float d, float size) { return exp(-abs(d) / size); }
vec3 spectrum(float x) { return 0.53 + 0.47 * cos(6.283185 * (vec3(0.0, 0.667, 0.333) + x)); }
vec3 tint() {
    if (Effect == 1) return violet;
    if (Effect == 2) return ember;
    if (Effect == 3) return soul;
    if (Effect == 4) return aqua;
    return gold;
}

// A cool skylight, dark ground and narrow strip reflections pick out machined facets.
vec3 steelLight(vec3 r) {
    float sky = smoothstep(-0.26, 0.12, r.y);
    float key = glow(r.x + 0.51 + 0.26 * r.y, 0.12);
    float edge = glow(r.x - 0.79 + 0.09 * r.y, 0.075);
    float horizon = glow(r.y + 0.34 - 0.14 * r.x, 0.13);
    vec3 env = mix(vec3(0.19, 0.16, 0.14), vec3(0.65, 0.74, 0.87), sky);
    env *= 0.41 + 0.59 * smoothstep(-0.11, 0.32, abs(r.y));
    return env + vec3(1.0, 0.98, 0.92) * (1.53 * key + 0.75 * horizon) + vec3(0.85, 0.92, 1.0) * (1.46 * edge);
}

vec3 finish(int surface) {
    vec3 p = modelPosition;
    vec3 eye = normalize(-viewPosition);
    vec3 n = normalize(cross(dFdx(viewPosition), dFdy(viewPosition)));
    vec3 r = reflect(-eye, n);
    float light = clamp(dot(n, vec3(-0.48, 0.78, 0.41)), 0.0, 1.0);
    float rim = pow(1.0 - clamp(dot(eye, n), 0.0, 1.0), 2.4);
    float chip = hash(floor(p * 63.0));
    float grain = hash(floor(p * vec3(86.0, 192.0, 86.0)));
    float textureWeight = 1.0 - smoothstep(0.012, 0.038, length(fwidth(p)));
    float wear = mix(1.0, 0.90 + 0.14 * chip + 0.1 * grain, textureWeight);
    vec3 reflected = steelLight(r);
    float pulse = pow(0.5 + 0.5 * cos(Age * 30.0), 3.0);
    vec3 color;
    if (surface == 1) {
        color = vec3(0.13, 0.21, 0.29) + reflected * vec3(0.54, 0.66, 0.77) + aqua * rim * 0.48;
    } else if (surface == 2) {
        color = vec3(0.24, 0.098, 0.013) + reflected * vec3(1.12, 0.79, 0.25);
        color += vec3(0.42, 0.35, 0.33) * pow(max(0.0, reflected.r - 0.69), 2.0);
        if (Effect == 5) {
            float sweep = p.x - p.y * 0.53 + 1.29 - Age * 3.4;
            vec3 prism = spectrum(r.x * 0.38 + p.y * 0.61 + Age * 1.9);
            color += prism * (rim * 0.81 + 1.12 * glow(sweep, 0.092)) + 0.53 * glow(sweep, 0.026);
            color *= 0.73 + 0.33 * light;
        }
    } else if (surface == 3) {
        color = vec3(0.027, 0.039, 0.057) + reflected * (0.066 + 0.21 * rim);
        if (Effect == 2) color += ember * (0.04 + chip * 0.61) * smoothstep(0.68, 1.0, chip);
        if (Effect == 3) color += soul * 0.19 * glow(length(p.xy + vec2(0, 0.13)), 0.24);
    } else if (surface == 4) {
        color = vec3(0.014, 0.064, 0.17) + reflected * vec3(0.086, 0.22, 0.33) + rim * 0.42 * aqua;
        color += 0.22 * aqua * glow(p.x, 0.058);
    } else if (surface == 5) {
        color = Effect == 3 ? soul * (0.63 + pulse) + vec3(0.13 + 0.54 * pulse) : vec3(0.51, 1.1, 1.4);
    } else if (surface == 6) {
        color = vec3(0.74, 0.71, 0.57) * (0.35 + 0.65 * light) + 0.067 * reflected;
        color += soul * (0.23 + pulse * 0.65) * glow(p.x, 0.165);
    } else if (surface == 7) {
        color = mix(vec3(0.032, 0.049, 0.097), vec3(0.05, 0.203, 0.213), 0.59 * light + chip * 0.37);
        color += 0.077 * reflected + soul * (0.16 + pulse * 0.53) * rim;
        float fleck = hash(floor(p * 23.0));
        color += soul * smoothstep(0.91, 1.0, 0.68 * chip + 0.32 * fleck) * (0.59 + pulse);
    } else if (surface == 8) {
        color = mix(vec3(0.36, 0.006, 0.038), vec3(0.91, 0.054, 0.047), light);
        color += vec3(0.46, 0.092, 0.056) * (rim + glow(detail - 0.6, 0.16));
        color += ember * glow(detail, 0.17) + gold * 0.85 * glow(detail - 1.0, 0.087);
    } else if (surface == 9) {
        color = mix(vec3(0.27, 0.019, 0.012), vec3(1.0, 0.35, 0.11), smoothstep(-0.32, 0.47, p.y));
    } else {
        color = vec3(1.54, 0.82, 0.39);
    }
    // Erode in local texels, so fragments stay attached when the camera moves.
    float exit = smoothstep(0.72, 0.984, Age);
    float breakup = 0.24 * hash(floor(p * 26.0)) + chip * 0.075
                  + 0.685 * smoothstep(-0.87, 0.87, p.y) - exit;
    if (breakup <= 0.0) discard;
    color += tint() * smoothstep(0.0, 0.18, exit) * glow(breakup, 0.045);
    return color * wear;
}

vec4 ground(vec2 p, float t) {
    float r = length(p);
    float cloud = turbulence(p * 5.2 + 0.82 * t);
    float wave = r + 0.113 * (cloud - 0.5) - 0.13 - 0.78 * (1.0 - exp(-5.2 * t));
    float impact = glow(wave, 0.041) * (1.0 - smoothstep(0.06, 0.38, t));
    float stain = (1.0 - smoothstep(0.0, 0.8, r + 0.2 * (cloud - 0.5)));
    float energy = 0.15 * stain + 0.82 * impact;
    if (Effect == 1 && blastTime >= 0.0) {
        float front = 0.94 * (1.0 - pow(1.0 - blastTime, 2.8));
        float wake = glow(r - front + 0.086 * (cloud - 0.5), 0.032 + aa);
        energy += 1.68 * wake * (1.0 - blastTime) + 0.92 * stain * exp(-4.5 * blastTime);
    } else if (Effect == 4) {
        float wake = r + 0.12 * cloud - t * 1.38;
        energy += (glow(wake, 0.028) + 0.38 * glow(wake + 0.095, 0.018)) * (1.0 - r);
    } else if (Effect == 3) {
        float beat = fract(t * 4.77);
        energy += glow(r - beat + cloud * 0.07, 0.041) * (1.0 - beat) * 0.43;
    } else if (Effect == 2) {
        energy += glow(cloud - 0.51, 0.044) * stain * 1.52;
    }
    return vec4(tint() * energy * (0.38 + cloud), 0.51 * stain);
}

vec4 particle(vec2 p) {
    float seed = spark.x, t = spark.z;
    float d = length(p);
    float twinkle = pow(0.5 + 0.5 * sin(24.0 * t + 73.0 * seed), 4.0);
    vec3 color = tint();
    if (layer < 17) {
        float density = turbulence(2.5 * p + vec2(seed * 97.0, -1.6 * t));
        float smoke = smoothstep(0.17, 0.81, density - 0.36 * d) * (1.0 - smoothstep(0.46, 0.91, d));
        float hot = 0.078 + 0.19 * density;
        if (Effect == 1 && blastTime >= 0.0) {
            return vec4(mix(vec3(1.0, 0.84, 1.0), violet, t) * 0.57, 0.11) * smoke * (1.0 - t);
        }
        if (Effect == 1) hot *= 0.39;
        if (Effect == 2) hot += 0.27 * (1.0 - t);
        if (Effect == 4) color = mix(color, vec3(1.0), 0.46);
        return vec4(color * hot, 0.42) * smoke * (1.0 - 0.52 * t);
    }
    if (Effect == 5) color = mix(gold, spectrum(seed + 0.56 * t), 0.32 + 0.68 * twinkle);
    if (Effect == 1 && blastTime >= 0.0) color = mix(vec3(1.0, 0.87, 1.0), violet, smoothstep(0.0, 0.64, t));
    if (spark.y < 0.54) {
        float streak = (1.0 - smoothstep(0.02, 0.93, abs(p.x))) * glow(p.y, 0.17 + aa * 0.5);
        return vec4((color * 1.3 + vec3(0.32 + twinkle)) * streak, 0.33 * streak);
    }
    p = turn(seed * 6.28 + 4.0 * t) * p;
    p.x *= 1.0 / max(0.15, abs(cos(11.0 * t + seed * 9.0)));
    float cut = max(max(abs(p.x) - 0.39, abs(p.y) - 0.6), p.x + p.y * 0.42 - 0.41);
    if (Effect == 2) {
        p.x += 0.62 * p.y * p.y;
        cut = length(p * vec2(2.9, 1.13)) - 0.84;
    }
    float mask = fillShape(cut);
    vec3 shade = color * (0.25 + 0.56 * twinkle + 0.68 * smoothstep(-0.3, 0.38, p.x));
    if (Effect == 4) shade += vec3(0.29, 0.31, 0.34);
    if ((Effect == 1 && blastTime < 0.0) || Effect == 3) shade *= 0.53;
    return vec4(shade * mask + color * (0.41 * glow(cut, 0.064) + 0.22 * glow(d, 0.42)), mask);
}

// The far side of a warped, optically thick disk wraps around the black core.
vec4 singularity(vec2 p) {
    float r = length(p);
    float lens = 1.0 - smoothstep(0.27, 0.96, r);
    vec2 ray = p * (1.0 - 0.12 * lens / max(r * r, 0.034));
    vec3 sky = texture(Sampler0, clamp(screen.xy + screen.zw * ray, vec2(0.002), vec2(0.998))).rgb;
    float horizon = 0.252 + 0.003 * sin(Age * 24.0);
    vec3 color = mix(sky, vec3(0.004, 0.003, 0.009), fillShape(r - horizon));
    vec2 q = turn(-0.21 - 0.07 * sin(Age * 5.2)) * p;
    float angle = atan(q.y, q.x + 0.00001);
    float back = length(q * vec2(0.62, 1.0)) - (0.271 + 0.084 * smoothstep(-0.08, 0.19, q.y));
    float front = (q.y + 0.102 * exp(-q.x * q.x * 6.9)) / (0.76 + abs(q.x));
    float fade = 1.0 - smoothstep(0.34, 0.95, abs(q.x));
    float beam = 1.0 - 0.86 * smoothstep(-0.41, 0.32, q.x);
    float dirt = turbulence(vec2(q.x * 4.0 + 11.0 * Age, front * 54.0 - 1.6 * q.x));
    float stream = turbulence(vec2(angle * 2.3 - 12.0 * Age, back * 72.0));
    float falloff = 0.027 + 0.061 * dirt;
    float disk = glow(front, falloff) * (0.35 + 1.49 * dirt) * fade;
    float arch = glow(back, 0.015 + 0.049 * stream) * (0.15 + 1.53 * stream) * smoothstep(0.247, 0.268, r);
    float ring = glow(r - horizon, 0.006 + aa) + 0.36 * glow(r - horizon, 0.052);
    float luma = (0.53 + beam) * (disk + 0.79 * arch);
    vec3 dust = mix(vec3(0.25, 0.068, 0.59), vec3(0.86, 0.56, 1.0), smoothstep(0.036, 0.9, luma));
    color *= 1.0 - 0.62 * smoothstep(0.0, 0.47, luma);
    color += dust * luma + violet * ring;
    color += vec3(1.0, 0.88, 0.98) * (0.75 * glow(front, 0.009) * fade + 0.72 * glow(r - horizon, 0.002 + aa));
    float compression = smoothstep(-0.48, 0.0, blastTime);
    color += (violet + 0.82) * compression * (disk + ring + 1.44 * compression * glow(r, 0.36));
    float mask = 1.0 - smoothstep(0.57, 0.97, r);
    return vec4(color * mask, mask);
}

// A short white-hot detonation, then a refracting shock front with a turbulent inner edge.
vec4 annihilation(vec2 p) {
    float t = blastTime;
    float r = length(p);
    vec2 dir = p / max(0.001, r);
    float front = 0.045 + 0.91 * (1.0 - pow(1.0 - t, 2.8));
    float distanceToFront = r - front;
    float wave = glow(distanceToFront, 0.038 + aa);
    float compression = (1.0 - t) * wave;
    vec2 bent = p - dir * (0.083 * compression);
    vec2 uv = clamp(screen.xy + screen.zw * bent, vec2(0.002), vec2(0.998));
    vec3 background = texture(Sampler0, uv).rgb;
    float opacity = smoothstep(0.0, 0.54, compression);

    float plasma = turbulence(dir * 5.3 + p * 3.8 - vec2(0.9, 2.2) * t);
    float shell = r - front * (0.53 + 0.56 * plasma);
    float edge = glow(shell, 0.026 + 0.063 * plasma);
    float jets = pow(noise(dir * 28.0 + 8.0), 4.0);
    float rayLength = 0.22 + 0.59 * jets + 0.81 * front;
    float rays = glow(r, 0.21 + jets * 0.51) * (0.22 + 3.9 * jets) * (1.0 - smoothstep(0.33 * rayLength, rayLength, r));
    float flash = exp(-10.0 * t);
    float core = glow(r, 0.089 + 0.25 * t) * exp(-5.5 * t);
    vec2 disk = turn(-0.17) * p;
    float flare = glow(disk.y, 0.009 + 0.02 * flash) * glow(disk.x, 0.52);
    float heat = edge * (0.23 + 1.7 * plasma) * (1.0 - smoothstep(0.03, 0.82, t));
    vec3 white = vec3(1.0, 0.89, 1.0);
    vec3 light = white * (4.8 * core + 1.64 * flare * flash + 0.16 * heat);
    light += mix(vec3(0.27, 0.12, 1.0), vec3(1.0, 0.37, 0.90), plasma) * heat;
    light += (violet + vec3(0.26, 0.19, 0.15)) * (rays * exp(-3.95 * t) + 0.79 * compression);
    light += vec3(0.69, 0.57, 1.0) * glow(distanceToFront, 0.006 + aa) * (1.0 - t);
    return vec4(background * opacity + light, opacity);
}

vec4 atmosphere(vec2 p, float t) {
    float r = length(p);
    float smoke = turbulence(p * 3.6 + vec2(0.0, -1.7 * Age));
    float mist = (1.0 - smoothstep(0.18, 0.84, r + 0.43 * (smoke - 0.5)));
    float burst = (1.0 - smoothstep(0.012, 0.215, t)) * glow(r, 0.32) * mist;
    vec3 light = tint() * (0.22 + 0.23 * smoke) * mist;
    if (Effect == 2) {
        float h = p.y + 0.73;
        float fuel = turbulence(vec2(p.x * 7.4 + smoke * 1.63, h * 2.45 - 6.71 * Age));
        float heat = 1.28 * fuel - 0.54 * h - 0.72 * abs(p.x);
        float edge = smoothstep(-0.13, 0.12, h) * (1.0 - smoothstep(0.23, 1.44, h));
        light += edge * (ember * 0.85 * smoothstep(0.045, 0.42, heat) + gold * smoothstep(0.41, 0.82, heat));
        light += vec3(0.89, 0.023, 0.006) * mist * 0.26;
    } else if (Effect == 3) {
        float beat = pow(0.5 + 0.5 * cos(Age * 30.0), 4.0);
        float wave = fract(t * 4.77);
        light *= vec3(0.19, 0.83, 0.97) * (0.38 + beat);
        light += aqua * glow(r - wave, 0.04) * (1.0 - wave) * 0.47;
        light += soul * glow(length(vec2(abs(p.x) - 0.47, p.y - 0.48)), 0.14) * (0.53 + beat);
    } else if (Effect == 4) {
        float h = p.y + 0.61;
        float crest = turbulence(vec2(p.x * 5.46, p.y * 3.02 - 5.41 * t));
        float water = abs(p.x) - 0.13 - 0.78 * h * h - 0.14 * (crest - 0.5);
        float spray = (1.0 - smoothstep(0.037, 0.42, abs(water))) * smoothstep(-0.18, 0.08, h);
        light += (aqua * crest + vec3(0.73, 0.89, 1.0) * glow(water, 0.033) * crest) * spray * (1.0 - smoothstep(0.32, 0.94, h));
        light += aqua * glow(p.x + p.y * 0.1, 0.037) * (0.37 + burst);
    } else {
        float shine = glow(p.y - 0.28, 0.01) * glow(p.x, 0.45);
        light += spectrum(p.x * 0.48 + Age) * (0.41 * mist + 0.54 * shine) * (0.52 + 0.41 * sin(16.0 * Age));
        light += gold * 0.2 * mist;
    }
    return vec4(light + burst * (tint() + 0.67), 0.47 * mist);
}

void main() {
    if (layer < 0) {
        fragColor = vec4(finish(-layer), 1.0);
        return;
    }
    aa = clamp(0.60 * max(length(dFdx(local)), length(dFdy(local))), 0.0015, 0.16);
    float r = length(local);
    if (r > 1.0) discard;
    float t = Effect == 4 ? Age - 0.155 : Age;
    vec4 result;
    if (layer == 0) result = ground(local, t);
    else if (layer > 1) result = particle(local);
    else if (Effect == 1) result = blastTime >= 0.0 ? annihilation(local) : singularity(local);
    else result = atmosphere(local, t);
    float fadeStart = Effect == 1 ? 0.91 : 0.73;
    float life = smoothstep(0.0, 0.041, t) * (1.0 - smoothstep(fadeStart, 1.0, Age));
    fragColor = result * life * (1.0 - smoothstep(0.91, 1.0, r));
}
