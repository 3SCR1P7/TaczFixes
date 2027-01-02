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

// The four ranging lines close on a shared world-space point at six ticks.
vec4 orbitalVerdict(vec2 p) {
    const vec3 ice = vec3(0.16, 0.73, 1.0);
    const vec3 whiteGold = vec3(1.0, 0.89, 0.65);
    float t = max(Age - 0.15, 0.0);
    float flash = smoothstep(0.115, 0.15, Age) * exp(-11.0 * t);
    if (layer == 0) {
        float radius = length(p);
        float angle = atan(p.y, p.x + 0.00001);
        float lock = 1.0 - smoothstep(0.15, 0.24, Age);
        float radiusLock = mix(0.52, 0.19, smoothstep(0.0, 0.15, Age));
        float reticle = glow(radius - radiusLock, 0.007 + aa) * smoothstep(-0.64, -0.48, cos(4.0 * angle - 7.0 * Age));
        float ring = 0.052 + 0.81 * (1.0 - exp(-5.5 * t));
        float wave = (glow(radius - ring, 0.017 + aa) + 0.46 * glow(radius - ring * 0.88, 0.009 + aa))
                   * smoothstep(0.15, 0.19, Age) * (1.0 - smoothstep(0.23, 0.90, Age));
        float energy = 1.34 * wave + 1.15 * reticle * lock;
        return vec4(ice * energy + whiteGold * (flash * glow(radius, 0.28)), 0.55 * energy);
    }
    if (layer <= 5) {
        float y = 0.5 * (p.y + 1.0);
        float fade = 1.0 - smoothstep(0.48, 1.0, y);
        float beam = glow(p.x, 0.29) + 0.74 * glow(p.x, 0.062);
        if (layer > 1) {
            float ray = beam * fade * (1.0 - smoothstep(0.15, 0.23, Age));
            return vec4(ice * ray, 0.52 * ray);
        }
        float drop = smoothstep(0.107, 0.15, Age);
        float power = smoothstep(0.87, 1.0, y + drop) * (1.0 - smoothstep(0.2, 0.58, Age));
        float core = glow(p.x, 0.145) * (1.8 + 1.6 * flash);
        float afterglow = glow(abs(p.x) - 0.39, 0.035) * (0.23 + 0.21 * cos(y * 57.0 + t * 65.0));
        vec3 color = whiteGold * core + ice * (beam + afterglow);
        return vec4(color, min(0.95, beam + core)) * (power * fade);
    }
    if (layer == 6) {
        float flare = glow(p.y, 0.038) * glow(p.x, 0.56) + glow(length(p), 0.28);
        return vec4(whiteGold * 1.45 + ice * 0.58, 0.6) * (flash * flare);
    }
    float mote = glow(length(p), 0.35) * (1.0 - spark.z);
    return vec4(mix(ice, whiteGold, spark.x) * 1.63, 0.61) * mote;
}

vec4 sodaSplash(vec2 p) {
    const vec3 cherry = vec3(1.0, 0.12, 0.46);
    const vec3 frost = vec3(0.35, 0.86, 1.0);
    float pop = max(0.0, Age - 0.125);
    if (layer >= 2 && layer < 34) {
        float angle = p.x;
        float spikes = pow(0.5 + 0.5 * cos(11.0 * angle + 0.86 * sin(5.0 * angle)), 3.0);
        float crest = 0.41 + 0.12 * sin(7.0 * angle) + 0.43 * spikes;
        float d = p.y - crest;
        float lip = glow(d, 0.024 + 0.58 * aa);
        float foam = glow(d + 0.072, 0.013 + 0.34 * aa) * smoothstep(-0.65, 0.71, cos(39.0 * angle));
        float flow = smoothstep(0.2, 1.0, sin(angle * 21.0 + p.y * 1.7 + 3.0 * pop));
        float body = fillShape(d) * (0.16 + 0.25 * flow + 0.23 * p.y);
        float fade = smoothstep(0.0, 0.039, pop) * (1.0 - smoothstep(0.17, 0.47, pop));
        vec3 liquid = mix(cherry, vec3(0.56, 0.21, 1.0), flow);
        return vec4(liquid * body + vec3(1.0, 0.77, 0.92) * (lip + foam * 0.64),
                    min(1.0, body + 0.82 * lip + 0.57 * foam)) * fade;
    }
    float r = length(p);
    if (r > 1.0) discard;
    if (layer == 0) {
        float front = 0.06 + 0.81 * (1.0 - exp(-5.6 * pop));
        float a = glow(r - front, 0.009 + aa);
        float b = glow(r - front * 0.79, 0.022 + aa);
        float wave = smoothstep(0.0, 0.036, pop) * (1.0 - smoothstep(0.22, 0.68, pop));
        return vec4(cherry * a + frost * b * 0.69, min(1.0, 0.74 * a + 0.56 * b)) * wave;
    }
    bool core = layer == 1;
    float hue = 0.5 + 0.5 * cos(4.6 * p.y + 2.2 * p.x - 7.0 * Age + spark.x * 6.28);
    vec3 film = mix(cherry, frost, hue);
    float rim = glow(r - 0.81, (core ? 0.021 : 0.067) + aa);
    float gleam = smoothstep(0.43, 0.94, p.y - p.x) * glow(r - 0.64, 0.046 + aa);
    float spot = fillShape(length(p - vec2(-0.25, 0.36)) - 0.12);
    float body = fillShape(r - 0.80) * (0.085 + r * r * 0.24);
    if (!core && layer < 70) {
        body = fillShape(r - 0.81) * 0.86;
        film = mix(cherry, vec3(1.0, 0.59, 0.85), hue);
    }
    float white = gleam + spot;
    if (core) {
        float flash = smoothstep(0.096, 0.125, Age) * exp(-23.0 * pop);
        float ray = glow(p.y, 0.035) * glow(p.x, 0.62) + glow(p.x, 0.047) * glow(p.y, 0.51);
        white += flash * (1.4 * ray + glow(r, 0.28));
        rim += flash * glow(r - 0.62, 0.044);
    } else if (layer >= 70) {
        float twinkle = smoothstep(0.55, 0.73, spark.z);
        white += twinkle * fillShape(r + 5.5 * min(abs(p.x), abs(p.y)) - 0.90);
        rim *= 1.0 - twinkle;
        body *= 1.0 - twinkle;
    }
    float fade = core ? 1.0 - smoothstep(0.0, 0.17, pop) : 1.0 - smoothstep(0.69, 1.0, spark.z);
    return vec4(film * (body + 1.22 * rim) + vec3(1.0, 0.91, 1.0) * white,
                min(1.0, body + 0.86 * rim + white)) * fade;
}

// Deep blue underpainting with short curved strokes, then the moon and its brass orbit.
vec4 moonrise(vec2 p, float r, float flash) {
    float release = smoothstep(0.49, 0.69, Age);
    float radius = 0.316 + 0.039 * flash - 0.31 * release;
    float d = r - radius;
    float angle = atan(p.y, p.x + 0.00001);
    vec2 swirl = turn(3.7 * r - 2.15 * Age) * p;
    float flow = sin(3.0 * angle + 10.0 * r - 5.9 * Age);
    float clouds = turbulence(3.8 * swirl + 1.42);
    float lane = r + 0.093 * flow + 0.18 * (clouds - 0.5);
    float paint = noise(vec2(lane * 68.0, swirl.y * 18.0));
    float brush = smoothstep(0.32, 0.78, paint) * smoothstep(0.15, 0.8, clouds);
    float fog = 1.0 - smoothstep(0.44, 0.89, lane);
    vec3 blue = mix(vec3(0.014, 0.034, 0.16), vec3(0.055, 0.24, 0.67), clouds);
    vec3 color = blue + vec3(0.23, 0.61, 0.82) * brush;
    color += vec3(0.07, 0.19, 0.36) * smoothstep(0.14, 0.84, flow);
    color += vec3(1.0, 0.68, 0.19) * smoothstep(0.69, 0.91, paint) * smoothstep(0.38, 0.92, flow);
    float alpha = 0.91 * fog;
    color *= alpha;

    vec3 warm = vec3(1.0, 0.59, 0.31);
    float disk = fillShape(d);
    if (disk > 0.0) {
        vec2 q = p / radius;
        vec3 normal = vec3(q, sqrt(max(0.0, 1.0 - dot(q, q))));
        vec2 rock = turn(-0.21 * Age) * (normal.xy + normal.z * vec2(0.67, -0.36));
        float relief = turbulence(4.7 * rock + 8.4) - 0.5;
        float sunlight = dot(normal, vec3(0.88, 0.30, 0.27)) + 0.24 * relief;
        vec3 body = mix(vec3(0.34, 0.12, 0.19), vec3(1.0, 0.61, 0.28), smoothstep(-0.23, 0.31, sunlight));
        body += 0.31 * relief + vec3(0.21, 0.22, 0.18) * max(0.0, sunlight);
        body += vec3(0.71, 0.45, 0.31) * pow(1.0 - normal.z, 2.5);
        color = mix(color, body, disk);
        alpha = mix(alpha, 1.0, disk);
    }
    color += warm * 0.67 * glow(d, 0.073) + vec3(1.0, 0.91, 0.73) * glow(d, 0.006 + aa);
    vec2 orbit = turn(0.34 + 0.16 * sin(Age * 6.28)) * p;
    orbit.y *= 2.9;
    float band = length(orbit);
    float arc = atan(orbit.y, orbit.x + 0.00001);
    float front = 1.0 - disk * smoothstep(-0.03, 0.03, orbit.y);
    float brass = glow(band - 0.56, 0.007 + aa) + glow(band - 0.622, 0.004 + aa)
                * smoothstep(-0.64, -0.37, sin(3.0 * arc - 8.0 * Age));
    float glint = pow(max(0.0, cos(arc - 9.0 * Age)), 16.0);
    color += front * vec3(1.0, 0.75, 0.31) * brass * (0.83 + 1.55 * glint);
    float rays = glow(p.y, 0.013) * glow(p.x, 0.58) + glow(p.x, 0.018) * glow(p.y, 0.21);
    color += vec3(1.0, 0.84, 0.54) * flash * (2.1 * rays + 1.9 * glow(r, 0.34));
    return vec4(color, alpha) * (1.0 - release);
}

vec4 starryNight(vec2 p) {
    float r = length(p);
    if (r > 1.0) discard;
    float flash = smoothstep(0.43, 0.5, Age) * exp(-17.0 * max(0.0, Age - 0.5));
    if (layer == 0) {
        float angle = atan(p.y, p.x + 0.00001);
        float spiral = 3.0 * angle + 15.0 * r - 8.4 * Age;
        float wave = r - 0.89 * (1.0 - exp(-8.0 * Age));
        float field = smoothstep(0.02, 0.24, r) * (1.0 - smoothstep(0.42, 0.92, r));
        float flecks = noise(vec2(29.0 * r, 3.8 * sin(angle)));
        vec3 ink = mix(vec3(0.065, 0.13, 0.52), aqua, flecks * smoothstep(0.15, 0.93, cos(spiral)));
        vec3 shine = gold * (glow(wave, 0.009 + aa) + field * pow(max(0.0, sin(spiral)), 13.0) * flecks);
        return vec4(ink * field + shine * (0.55 + flash), 0.58 * field) * (1.0 - smoothstep(0.44, 0.88, Age));
    }
    if (layer == 1) return moonrise(p, r, flash) * (1.0 - smoothstep(0.85, 1.0, r));
    float seed = spark.x;
    vec3 color = mix(vec3(0.26, 0.68, 1.0), vec3(1.0, 0.76, 0.24), smoothstep(0.39, 0.52, spark.y));
    float fade = 1.0 - smoothstep(0.64, 1.0, spark.z);
    if (layer < 32) {
        float paint = noise(vec2(p.x * 4.0, p.y * 13.0 + 97.0 * seed));
        float stroke = fillShape(r + 0.37 * abs(p.y) - 0.64 - 0.29 * paint);
        return vec4(color * (0.42 + 0.93 * paint + flash), 0.82) * stroke * fade;
    }
    p = turn(0.45 * seed + spark.z * 1.3) * p;
    float light = 0.47 + 0.53 * pow(0.5 + 0.5 * cos(21.0 * Age + seed * 73.0), 3.0);
    float star = fillShape(r + 4.9 * min(abs(p.x), abs(p.y)) - 0.84);
    float haze = glow(r, 0.30) * (1.0 - r);
    return vec4(color * (0.99 * star + 1.36 * haze) + 0.76 * star, star) * (light + flash) * fade;
}

// Fold into one of six branches, with a pair of barbs on each side of the main vein.
float snowflake(vec2 p, float width) {
    float angle = atan(p.y, p.x + 0.00001);
    float wedge = abs(mod(angle + 0.523599, 1.047198) - 0.523599);
    vec2 q = vec2(cos(wedge), sin(wedge)) * length(p);
    float stem = max(q.y - width, q.x - 0.88);
    float barb = min(abs(q.x - q.y - 0.27), abs(q.x - q.y - 0.51));
    return fillShape(min(stem, max(barb - width, q.y - 0.18)));
}

// Opaque depth-writing facets with internal striations and a travelling fracture.
vec3 glacier() {
    vec3 p = modelPosition;
    vec3 n = normalize(cross(dFdx(viewPosition), dFdy(viewPosition)));
    vec3 eye = normalize(-viewPosition);
    float shade = 0.5 + 0.5 * dot(n, vec3(-0.54, 0.78, 0.31));
    float rim = pow(1.0 - clamp(dot(n, eye), 0.0, 1.0), 2.0);
    vec2 plane = vec2(p.x + 0.57 * p.z, p.y * 3.8);
    float veins = turbulence(plane * 2.7 + 4.5);
    float fault = abs(veins - 0.49);
    float edge = detail < 0.0 ? 0.36 : glow(min(detail, 1.0 - detail), 0.047);
    float light = clamp(0.61 * shade + 0.53 * p.y + 0.24 * veins, 0.0, 1.0);
    vec3 ice = mix(vec3(0.007, 0.074, 0.21), vec3(0.13, 0.77, 0.98), light * light);
    ice += vec3(0.45, 0.81, 0.94) * (0.32 * rim + 0.17 * veins + 0.36 * edge);
    ice += vec3(0.68, 0.87, 0.97) * pow(max(0.0, reflect(-eye, n).y), 9.0);
    float pulse = smoothstep(0.23, 0.40, Age) * exp(-14.0 * max(0.0, Age - 0.40));
    float crack = glow(fault, 0.018) * smoothstep(p.y - 0.32, p.y + 0.03, (Age - 0.16) * 4.6);
    float frost = smoothstep(0.58, 1.02, p.y + 0.31 * (veins - 0.5));
    ice += vec3(0.68, 0.93, 1.0) * (0.46 * frost + crack * (0.19 + pulse) + pulse * (0.21 + 0.52 * edge));
    return ice;
}

vec4 iceAge(vec2 p) {
    float r = length(p);
    if (r > 1.0) discard;
    float shatter = max(Age - 0.40, 0.0);
    float flash = smoothstep(0.34, 0.40, Age) * exp(-19.0 * shatter);
    vec3 frost = vec3(0.66, 0.94, 1.0);
    if (layer == 0) {
        float grain = turbulence(7.4 * p);
        float front = 0.09 + 0.83 * (1.0 - exp(-8.1 * Age)) + 0.13 * (grain - 0.5);
        float field = fillShape(r - front) * (1.0 - smoothstep(0.63, 0.98, r));
        float veins = glow(grain - 0.49, 0.036);
        float flake = snowflake(p, 0.013);
        float crack = glow(r - front, 0.018 + aa) + glow(r - 0.12 - 2.5 * shatter, 0.027) * flash;
        vec3 color = vec3(0.06, 0.28, 0.48) + frost * (0.19 * grain + 0.46 * veins + 0.73 * flake);
        return vec4(color * field + frost * crack, 0.75 * field) * (1.0 - smoothstep(0.59, 0.98, Age));
    }
    if (layer == 1) {
        float flare = glow(p.y, 0.026) * glow(p.x, 0.58) + glow(r, 0.31);
        float wave = glow(r - 0.14 - 2.33 * shatter, 0.033 + aa) * smoothstep(0.0, 0.04, shatter);
        float sigil = snowflake(turn(0.19 + shatter) * p, 0.019);
        float light = flash * (flare * 1.77 + sigil) + 0.73 * wave + 0.18 * glow(r, 0.52);
        return vec4(frost * light, 0.39 * light) * (1.0 - smoothstep(0.53, 0.83, Age)) * (1.0 - r * r);
    }
    float t = spark.z;
    float fade = 1.0 - smoothstep(0.54, 1.0, t);
    if (layer < 14) {
        float mist = turbulence(2.6 * p + vec2(37.0 * spark.x, -1.7 * t));
        float fog = smoothstep(0.16, 0.87, mist - 0.34 * r) * (1.0 - r * r);
        return vec4(frost * (0.63 + flash), 0.62) * fog * fade;
    }
    p = turn(6.28 * spark.x + t * (layer < 54 ? 8.3 : 1.72)) * p;
    if (layer < 54) {
        float edge = 2.4 * abs(p.x) + abs(p.y) - 0.88;
        vec3 shard = mix(aqua, frost, step(p.x, 0.0)) + 0.53 * glow(edge, 0.11);
        return vec4(shard, 0.96) * fillShape(edge) * fade;
    }
    float snow = snowflake(p, 0.057);
    float glint = glow(r, 0.31) * (1.0 - r);
    return vec4(frost * (snow + glint), snow) * fade;
}

// Match the gun's reactor as the circuit heats from yellow to red.
vec3 reactorLight() {
    return mix(vec3(1.0, 0.81, 0.064), vec3(1.0, 0.125, 0.024), smoothstep(0.18, 0.57, Age));
}

vec3 obsidianMetal() {
    vec3 n = normalize(cross(dFdx(viewPosition), dFdy(viewPosition)));
    vec3 eye = normalize(-viewPosition);
    vec3 reflection = steelLight(reflect(-eye, n));
    float rim = 1.0 - clamp(dot(n, eye), 0.0, 1.0);
    vec3 metal = vec3(0.038, 0.039, 0.058) + reflection * (0.13 + 0.39 * rim * rim);
    vec3 brass = vec3(0.19, 0.07, 0.01) + vec3(1.04, 0.68, 0.21) * reflection;
    vec3 light = reactorLight();
    if (layer < -8) {
        float glint = smoothstep(0.28, 0.85, modelPosition.y);
        return mix(metal, brass, glint) + light * (0.46 * rim + glint + exp(-13.0 * abs(Age - 0.60)));
    }
    float x = abs(modelPosition.x), y = modelPosition.y;
    float bevel = 1.0 - smoothstep(0.012, 0.046, abs(modelPosition.z));
    float circuit = x - 0.046 - clamp(0.37 - y, 0.0, 0.055) + 0.097 * max(0.0, y - 0.47);
    float width = clamp(fwidth(circuit), 0.002, 0.04);
    float trace = glow(circuit, 0.007 + width) * smoothstep(0.08, 0.22, y);
    float pulse = glow(y - fract(0.14 - Age * 2.8), 0.12);
    float joint = glow(y - 0.47 + 0.53 * x, 0.014 + width);
    float power = 0.37 + 0.93 * smoothstep(0.24, 0.54, Age);
    metal = mix(metal, brass, 0.67 * bevel + 0.22 * joint);
    return metal + light * (trace * (0.71 + pulse) + 0.28 * joint + 0.23 * rim + glow(y, 0.13)) * power;
}

vec4 obsidianStars(vec2 p) {
    float r = length(p);
    if (r > 1.0) discard;
    float burst = max(Age - 0.60, 0.0);
    float flash = smoothstep(0.52, 0.60, Age) * exp(-16.0 * burst);
    vec3 light = reactorLight();
    vec3 white = vec3(1.0, 0.88, 0.61);
    if (layer == 0) {
        float a = atan(p.y, p.x + 0.00001);
        float wedge = abs(mod(a + 0.392699, 0.785398) - 0.392699);
        vec2 q = vec2(cos(wedge), sin(wedge)) * r;
        float path = q.y - 0.047 - clamp(q.x - 0.34, 0.0, 0.115);
        float wire = glow(path, 0.006 + aa) + 0.47 * glow(path - 0.041, 0.004 + aa);
        float pad = glow(length(q - vec2(0.74, 0.162)) - 0.033, 0.007 + aa);
        float rings = glow(r - 0.22, 0.009 + aa) + 0.72 * glow(r - 0.60, 0.006 + aa);
        float charge = 0.54 + 1.8 * glow(r - fract(1.0 - Age * 3.32), 0.087);
        float activeWire = wire * (1.0 - smoothstep(0.69, 0.75, q.x)) + pad + rings;
        float mask = smoothstep(0.0, 0.12, Age - 0.17 * r) * (1.0 - smoothstep(0.49, 0.64, Age));
        float wave = glow(r - 0.94 * (1.0 - exp(-8.1 * burst)), 0.027 + aa);
        float energy = activeWire * mask * charge + wave * flash * 1.61;
        return vec4(light * energy, min(0.80, 0.48 * energy + 0.31 * mask * (1.0 - r)));
    }
    if (layer == 1) {
        float a = atan(p.y, p.x + 0.00001);
        float spikes = pow(max(0.0, cos(8.0 * a)), 9.0);
        float flare = glow(p.y, 0.012 + aa) * glow(p.x, 0.49) + glow(p.x, 0.014 + aa) * glow(p.y, 0.29);
        float vignette = 1.0 - smoothstep(0.70, 0.99, r);
        if (Age < 0.60) {
            float arc = smoothstep(-0.74, -0.29, cos(8.0 * a - 4.3 * Age));
            float marks = smoothstep(0.26, 0.52, cos(48.0 * a + 8.0 * Age));
            float dial = arc * glow(r - 0.456, 0.004 + aa) + marks * glow(r - 0.49, 0.013 + aa);
            float band = glow(r - 0.175, 0.006 + aa) + 0.5 * glow(r - 0.217, 0.004 + aa);
            float star = fillShape(r + 3.1 * min(abs(p.x), abs(p.y)) - 0.245);
            float heat = glow(r, 0.215) + 0.58 * glow(r - 0.18, 0.057);
            vec3 color = light * (0.86 * dial + band + heat + 0.27 * spikes * glow(r, 0.46));
            color += white * (star + 0.70 * flare + glow(r, 0.052) + flash * (heat + flare));
            float alpha = min(1.0, 0.93 * fillShape(r - 0.176) + 0.54 * dial + 0.47 * heat);
            return vec4(color, alpha) * vignette;
        }
        float wave = r - 0.25 - burst * 1.91;
        float ring = glow(wave, 0.012 + aa) + 0.45 * glow(wave + 0.09, 0.028);
        float rays = 0.18 + 1.77 * spikes + 0.82 * pow(max(0.0, cos(a * 31.0)), 4.0);
        vec3 color = white * (3.4 * flare + 4.5 * glow(r, 0.22)) * flash;
        color += (light * rays * glow(r, 0.38) * 2.0 + gold * ring) * exp(-6.3 * burst);
        return vec4(color, 0.34 * flash * glow(r, 0.34)) * vignette;
    }
    float twinkle = 0.62 + 0.38 * cos(29.0 * Age + spark.x * 17.0);
    float star = layer < 52 ? glow(p.y, 0.22) * (1.0 - r)
                            : fillShape(r + 4.2 * min(abs(p.x), abs(p.y)) - 0.86);
    vec3 tint = mix(light, white, spark.y * 0.72);
    return vec4(tint * (1.52 * star + 0.50 * glow(r, 0.32)), 0.67 * star) * (twinkle + flash) * (1.0 - spark.z);
}

const vec3 ion = vec3(0.066, 0.71, 1.0);
const vec3 sunrise = vec3(1.0, 0.41, 0.078);

vec3 strikeFighter() {
    float t = spark.x;
    float built = smoothstep(-0.42, -0.25, t) * (1.0 - smoothstep(0.285, 0.435, t));
    float scan = built * 1.45 - 0.54 - modelPosition.z / 4.2;
    vec2 uv = vec2(local.x, local.y * 0.5);
    vec3 paint = texture(Sampler0, uv).rgb;
    vec3 lights = texture(Sampler0, uv + vec2(0, 0.5)).rgb;
    vec3 n = normalize(cross(dFdx(viewPosition), dFdy(viewPosition)));
    float edge = 1.0 - clamp(dot(n, normalize(-viewPosition)), 0.0, 1.0);
    vec2 cells = modelPosition.xz * vec2(2.0, 2.4);
    vec2 grid = abs(fract(cells + 0.5) - 0.5) / max(fwidth(cells), vec2(0.055));
    if (scan <= 0.0) discard;
    float wire = 1.0 - smoothstep(0.0, 0.83, min(grid.x, grid.y));
    vec3 hologram = vec3(0.015, 0.16, 0.51) + ion * (wire + edge * edge) + glow(scan - 0.055, 0.042);
    float key = max(0.0, dot(n, vec3(-0.47, 0.72, 0.51)));
    vec3 hull = paint * (0.64 + 0.43 * key) + lights * 1.29 + ion * 0.32 * edge * edge;
    hull += sunrise * (0.58 * glow(t + 0.06, 0.094)) * max(0.0, -n.y);
    return mix(hologram, hull, smoothstep(0.12, 0.37, scan));
}

vec4 fleetStrike(vec2 p) {
    float t = spark.x;
    if (layer >= 5 && layer < 8) {
        float pulse = 0.76 + 0.24 * cos(89.0 * t + 4.0 * p.y);
        float beam = glow(p.x, 0.34) * pulse;
        return vec4(ion * beam * 1.6 + vec3(0.8, 0.96, 1.0) * glow(p.x, 0.107), 0.75 * beam) * detail;
    }
    if (layer >= 14 && layer < 50) {
        float wake = glow(p.x, 0.45) * (1.0 - p.y) * detail;
        return vec4(mix(ion, vec3(0.12, 0.27, 1.0), p.y) + 0.60 * glow(p.x, 0.18), 0.72) * wake;
    }
    float r = length(p);
    if (r > 1.0) discard;
    if (layer >= 8 && layer < 14) {
        return vec4(ion * 1.22 + 1.46 * glow(r, 0.23), 0.71) * glow(r, 0.37) * (1.0 - r) * detail;
    }
    if (layer >= 50) {
        float trail = glow(p.y, 0.23) * (1.0 - r) * (1.0 - spark.z);
        vec3 color = mix(sunrise, ion, step(0.68, spark.y));
        return vec4(color * 1.52 + 0.69 * trail, 0.66) * trail;
    }

    float angle = atan(p.y, p.x + 0.00001);
    float burst = max(Age - 0.40, 0.0);
    float flash = smoothstep(0.32, 0.40, Age) * exp(-12.0 * burst);
    if (layer == 0) {
        float lock = 1.0 - smoothstep(0.34, 0.46, Age);
        float radius = 0.72 - 0.48 * smoothstep(0.0, 0.36, Age);
        float sweep = cos(3.0 * angle - Age * 7.0);
        float arcs = glow(r - radius, 0.009 + aa) * smoothstep(-0.77, -0.54, sweep);
        float arrow = abs(r - radius - 0.048 - 0.28 * sqrt(max(0.0, 1.0 - sweep)));
        float chevrons = glow(arrow, 0.014 + aa) * smoothstep(0.72, 0.83, sweep);
        float mark = glow(r - 0.52, 0.013 + aa) * smoothstep(0.42, 0.79, cos(48.0 * angle));
        float wave = r - 0.91 * (1.0 - exp(-6.0 * burst));
        float front = (glow(wave, 0.034 + aa) + 0.64 * glow(wave + 0.074, 0.009 + aa)) * exp(-3.9 * burst);
        vec3 color = lock * (ion * (arcs + mark) + sunrise * chevrons) + (sunrise + 0.49 * flash) * front;
        return vec4(color, min(0.9, 0.72 * (front + lock * (arcs + chevrons + mark))));
    }
    if (layer == 1) {
        float glowTime = smoothstep(0.22, 0.39, Age) * exp(-5.3 * burst);
        float noiseField = turbulence(p * 4.6 - vec2(0.0, 3.9 * burst));
        float plasma = glow(r - 0.36 + 0.34 * (noiseField - 0.5), 0.11) * noiseField;
        float horizon = glow(p.y + 0.17 * p.x * p.x, 0.018 + aa) * glow(p.x, 0.62);
        vec3 fire = sunrise * (3.7 * plasma + 1.16 * glow(r, 0.44)) * glowTime;
        fire += vec3(1.0, 0.91, 0.71) * (horizon + 2.5 * glow(r, 0.28)) * flash;
        fire += ion * (0.46 * glow(r, 0.34) + 0.75 * horizon) * glowTime;
        return vec4(fire, min(0.83, (plasma + 0.67 * glow(r, 0.37)) * glowTime)) * (1.0 - smoothstep(0.71, 1.0, r));
    }
    float arc = smoothstep(-0.50, -0.29, cos(6.0 * angle - 12.0 * t));
    float marks = smoothstep(0.29, 0.51, cos(32.0 * angle + 5.3 * t));
    float gate = glow(r - 0.63, 0.016 + aa) + arc * glow(r - 0.74, 0.023 + aa);
    float ripples = 0.5 + 0.5 * cos(r * 45.0 - 57.0 * t);
    float portal = fillShape(r - 0.63) * (0.22 + 0.19 * ripples + 0.47 * r);
    float ticks = marks * glow(r - 0.84, 0.028 + aa);
    vec3 gateLight = vec3(0.05, 0.31, 0.69) * portal + (ion + 0.33) * gate + sunrise * ticks;
    return vec4(gateLight, min(1.0, portal + 0.71 * gate + ticks)) * (1.0 - smoothstep(-0.32, -0.16, t));
}

void main() {
    if (layer < 0) {
        vec3 color;
        if (Effect == 11) color = strikeFighter();
        else if (Effect == 10) color = obsidianMetal();
        else if (Effect == 9) color = glacier();
        else color = finish(-layer);
        fragColor = vec4(color, 1.0);
        return;
    }
    aa = clamp(0.60 * max(length(dFdx(local)), length(dFdy(local))), 0.0015, 0.16);
    if (Effect >= 8) {
        vec4 color;
        if (Effect == 11) color = fleetStrike(local);
        else if (Effect == 10) color = obsidianStars(local);
        else if (Effect == 9) color = iceAge(local);
        else color = starryNight(local);
        fragColor = color * smoothstep(0.0, 0.036, Age) * (1.0 - smoothstep(0.84, 1.0, Age));
        return;
    }
    if (Effect == 7) {
        fragColor = sodaSplash(local) * smoothstep(0.0, 0.035, Age) * (1.0 - smoothstep(0.85, 1.0, Age));
        return;
    }
    if (Effect == 6) {
        vec4 color = orbitalVerdict(local);
        fragColor = color * smoothstep(0.0, 0.03, Age) * (1.0 - smoothstep(0.69, 1.0, Age));
        return;
    }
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
