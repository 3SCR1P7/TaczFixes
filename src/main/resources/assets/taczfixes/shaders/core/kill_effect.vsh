#version 150

in vec3 Position;
in vec2 UV0;
uniform mat4 Projection;
uniform mat4 View;
uniform vec3 Origin;
uniform float Scale;
uniform float Age;
uniform int Effect;

out vec2 local;
out vec3 modelPosition;
out vec3 viewPosition;
out float detail;
flat out int layer;
flat out vec3 spark;
flat out vec4 screen;
flat out float blastTime;

float random(float seed) {
    return fract(sin(seed * 87.31) * 1731.291);
}

mat2 turn(float a) {
    return mat2(cos(a), sin(a), -sin(a), cos(a));
}

float easeOut(float t) {
    return 1.0 - pow(1.0 - clamp(t, 0.0, 1.0), 3.0);
}

// Each object has its own deployment, with the impact timed to the spray around it.
vec3 animateModel(float rise, float release, float height) {
    vec3 p = Position;
    float yaw = 0.0;
    if (Effect == 2) {
        float open = smoothstep(0.06, 0.39, Age + 0.054 * p.z);
        float bloom = smoothstep(-0.31, 0.05, p.y);
        p.xz *= mix(1.0, 0.32 + 0.68 * open, bloom);
        p.y -= 0.20 * (1.0 - open) * bloom;
        if (layer == -8) p.y += detail * detail * (0.13 * (1.0 - open) + 0.042 * sin(12.0 * Age + p.x * 6.0));
        yaw = -0.56 + 1.08 * Age;
    } else if (Effect == 3) {
        float beat = pow(0.5 + 0.5 * cos(30.0 * Age), 4.0);
        float unfold = smoothstep(0.07, 0.24, Age);
        p.x *= 0.64 + 0.36 * unfold + 0.029 * beat;
        p.y += (0.06 * beat - 0.16 * (1.0 - unfold)) * smoothstep(0.12, 0.7, p.y);
        yaw = 0.21 * sin(7.0 * Age);
    } else if (Effect == 4) {
        p.xy = turn(-0.115 + 0.45 * (1.0 - rise)) * p.xy;
        yaw = 0.35 * sin(Age * 5.8) - 1.44 * (1.0 - rise);
    } else {
        yaw = -1.5 * (1.0 - rise) + 0.35 * sin(5.2 * Age - 1.55);
        p.xy = turn(0.23 * (1.0 - rise)) * p.xy;
    }
    p.xz = turn(yaw) * p.xz;
    // Keep the silhouette legible from steep angles while preserving vertical world motion.
    float tilt = atan(Origin.y + height * Scale, max(0.01, length(Origin.xz)));
    p.yz = turn(tilt * 0.77 + (Effect == 5 ? 0.09 : 0.0)) * p.yz;
    vec2 facing = length(Origin.xz) > 0.001 ? normalize(-Origin.xz) : vec2(0.0, 1.0);
    p.xz = mat2(facing.y, -facing.x, facing.x, facing.y) * p.xz;
    return p * (1.82 * (0.29 + 0.71 * rise) * (1.0 - 0.11 * release));
}

// The targeting beams stand in world space while the flash and sparks face the viewer.
vec4 orbitalPosition() {
    if (layer == 0) {
        vec3 ground = vec3(local.x * 2.7, 0.045, local.y * 2.7);
        return Projection * View * vec4(Origin + ground * Scale, 1.0);
    }
    if (layer <= 5) {
        bool strike = layer == 1;
        float angle = 1.570796 * float(layer) + 0.4 + 1.7 * Age;
        vec2 dir = vec2(cos(angle), sin(angle));
        float close = 1.0 - smoothstep(0.0, 0.15, Age);
        vec3 foot = strike ? vec3(0.0) : vec3(dir.x * close, 0.58, dir.y * close);
        vec3 sky = strike ? vec3(0.0, 18.0, 0.0) : vec3(dir.x * 2.8, 8.0, dir.y * 2.8);
        float power = strike ? smoothstep(0.106, 0.15, Age) * (1.0 - smoothstep(0.24, 0.58, Age))
                             : 1.0 - smoothstep(0.15, 0.23, Age);
        vec3 right = cross(sky - foot, Origin + foot * Scale);
        right = dot(right, right) > 0.000001 ? normalize(right) : vec3(1.0, 0.0, 0.0);
        float clearance = length(Origin.xz) / max(0.001, Scale);
        float width = power * min(strike ? 0.72 : 0.12, 0.36 * clearance);
        vec3 beam = mix(foot, sky, local.y * 0.5 + 0.5) + right * (local.x * width);
        return Projection * View * vec4(Origin + beam * Scale, 1.0);
    }
    vec3 offset;
    vec2 size;
    if (layer == 6) {
        offset = vec3(0.0, 0.68, 0.0);
        size = vec2(1.76, 1.10) * smoothstep(0.12, 0.15, Age) * (1.0 - smoothstep(0.17, 0.42, Age));
    } else {
        float id = float(layer);
        float seed = random(id);
        float speed = random(id + 43.0);
        float delay = random(id + 131.0);
        float t = clamp((Age - 0.15 - 0.095 * delay) / (0.42 + 0.21 * seed), 0.0, 1.0);
        float travel = easeOut(t);
        float angle = 2.39996 * id + 0.51 * seed;
        float radius = (0.36 + 1.64 * speed) * travel;
        float lift = 0.13 + (1.8 + 1.2 * speed) * travel - 2.3 * t * t;
        offset = vec3(cos(angle) * radius, max(0.055, lift), sin(angle) * radius);
        float fade = smoothstep(0.0, 0.065, t) * (1.0 - smoothstep(0.54, 1.0, t));
        size = (0.049 + 0.048 * seed) * vec2(0.52, 2.1 - t) * fade;
        spark = vec3(seed, speed, t);
    }
    vec4 center = View * vec4(Origin + offset * Scale, 1.0);
    size *= min(Scale, 0.24 * max(0.0, -center.z) / max(0.001, size.y * Projection[1].y));
    return Projection * (center + vec4(Position.xy * size, 0.0, 0.0));
}

// A five-tick pressure build, followed by a hollow crown and two speeds of spray.
vec4 sodaPosition() {
    float pop = max(Age - 0.125, 0.0);
    if (layer == 0) {
        vec3 ground = vec3(local.x * 2.68, 0.044, local.y * 2.68);
        return Projection * View * vec4(Origin + ground * Scale, 1.0);
    }
    if (layer >= 2 && layer < 34) {
        // Adjacent billboards supply shared edge positions around the splash.
        float a = (float(layer - 2) + 0.5 * (local.x + 1.0)) * (6.2831853 / 32.0);
        float height = 0.5 * (local.y + 1.0);
        float life = clamp(pop * 2.05, 0.0, 1.0);
        float spread = easeOut(life);
        float radius = 0.17 + spread * (1.16 + 0.84 * height);
        float rise = 2.14 * sin(3.141593 * life) * (1.0 - 0.42 * life);
        vec3 point = vec3(cos(a) * radius, 0.07 + height * rise, sin(a) * radius);
        local = vec2(a, height);
        return Projection * View * vec4(Origin + point * Scale, 1.0);
    }
    vec3 offset;
    float size;
    if (layer == 1) {
        float rise = easeOut(Age * 8.0);
        offset = vec3(0.0, 0.52 + rise * 0.41, 0.0);
        size = (0.16 + 0.88 * rise + 1.23 * easeOut(pop * 6.0)) * (1.0 - smoothstep(0.09, 0.22, pop));
    } else {
        float id = float(layer);
        float seed = random(id);
        float spray = random(id + 71.0);
        bool airy = layer >= 70;
        float delay = random(id + 139.0) * (airy ? 0.21 : 0.07);
        float t = clamp((pop - delay) / (airy ? 0.61 : 0.39 + 0.23 * seed), 0.0, 1.0);
        float a = id * 2.399963 + 0.23 * seed;
        float radius = (0.46 + 1.85 * spray) * easeOut(t);
        float height = 0.86 * (1.0 - t) + (1.2 + 1.65 * seed) * 4.0 * t * (1.0 - t);
        if (airy) {
            radius *= 0.78;
            a += 0.7 * t;
            height = 0.49 + (1.87 + 1.58 * seed) * t;
        }
        offset = vec3(cos(a) * radius, height, sin(a) * radius);
        size = (airy ? 0.085 + 0.14 * spray : 0.047 + 0.065 * seed);
        size *= smoothstep(0.0, 0.08, t) * (1.0 - smoothstep(0.74, 1.0, t));
        spark = vec3(seed, spray, t);
    }
    vec4 center = View * vec4(Origin + offset * Scale, 1.0);
    float cap = layer == 1 ? 0.42 : 0.12;
    size = min(size * Scale, cap * max(0.0, -center.z) / max(Projection[1].y, 0.001));
    return Projection * (center + vec4(Position.xy * size, 0.0, 0.0));
}

// A camera-facing plane with world-space travel and a limit on its apparent size up close.
vec4 sprite(vec3 center, vec2 extent, vec2 axis, float cap) {
    vec4 eye = View * vec4(center, 1.0);
    float radius = max(extent.x, extent.y);
    extent *= min(1.0, cap * max(0.0, -eye.z) / max(0.001, radius * Projection[1].y));
    vec2 delta = mat2(axis, -axis.y, axis.x) * (Position.xy * extent);
    return Projection * (eye + vec4(delta, 0.0, 0.0));
}

vec4 starryPosition() {
    if (layer == 0) {
        vec3 ground = vec3(local.x * 2.55, 0.043, local.y * 2.55);
        return Projection * View * vec4(Origin + ground * Scale, 1.0);
    }
    float rise = easeOut(Age / 0.32);
    float burst = max(Age - 0.5, 0.0);
    float height = 0.53 + rise * 1.19 + 0.48 * Age;
    vec3 moon = Origin + vec3(0.0, height * Scale, 0.0);
    if (layer == 1) {
        float size = (0.37 + 1.48 * rise + 0.49 * easeOut(burst * 4.0)) * Scale;
        return sprite(moon, vec2(size), vec2(1.0, 0.0), 0.65);
    }

    // The thick strokes trace two ascending spirals. At the chime each star leaves its orbit.
    float id = float(layer);
    float seed = random(id);
    float scatter = random(id + 83.0);
    float phase = random(id + 139.0);
    bool stroke = layer < 32;
    float t = clamp((Age - phase * 0.20) / 0.32, 0.0, 1.0);
    float flight = clamp(burst / (0.32 + 0.18 * seed), 0.0, 1.0);
    float a = id * 2.399963 + (3.3 + 2.7 * scatter) * (Age - burst) + 1.45 * easeOut(flight);
    float radius = (0.80 + 0.78 * scatter) * easeOut(t) + (0.34 + 0.81 * phase) * easeOut(flight);
    float slope = stroke ? 0.28 * cos(2.0 * a + Age * 5.0) : (phase - 0.5) * 1.35;
    float y = radius * (slope + 0.24 * cos(a)) + (0.23 + seed) * easeOut(flight) - 1.40 * flight * flight;
    vec3 point = vec3(cos(a) * radius, y, sin(a) * radius);
    point.y -= (1.0 - easeOut(t)) * (height - 0.18);
    vec2 axis = vec2(1.0, 0.0);
    float fade = smoothstep(0.0, 0.3, t) * (1.0 - smoothstep(0.5, 1.0, flight));
    vec2 extent = vec2(0.048 + 0.13 * seed * seed);
    if (stroke) {
        vec3 tangent = vec3(-sin(a), -0.56 * sin(2.0 * a + Age * 5.0) - 0.24 * sin(a), cos(a));
        vec2 projected = (mat3(View) * tangent).xy;
        if (length(projected) > 0.001) axis = normalize(projected);
        extent = vec2((0.21 + 0.34 * seed) * length(projected), 0.031 + 0.026 * phase);
    }
    spark = vec3(seed, scatter, flight);
    return sprite(moon + point * Scale, extent * (Scale * fade), axis, 0.19);
}

// Each spire grows as a unit. Only after the crack reaches its tip do the three
// pieces rotate independently, around their own centers rather than the root.
vec3 icePiece(float shatter) {
    int index = -layer - 1;
    float id = float(index / 3);
    int part = index % 3;
    bool core = id == 0.0;
    bool outer = id >= 6.0;
    float seed = random(id + 51.0);
    float angle = id * 2.399963 + 0.43 * seed;
    vec2 direction = vec2(cos(angle), sin(angle));
    float root = core ? 0.0 : (outer ? 0.87 : 0.39);
    float lean = core ? 0.11 : (outer ? 1.04 : 0.53) + 0.28 * seed;
    float height = core ? 2.97 : (outer ? 0.72 : 1.55) + 0.79 * random(id + 9.0);
    float radius = core ? 0.51 : (outer ? 0.17 : 0.29) + 0.125 * seed;
    float growth = easeOut((Age - 0.086 * root - 0.043 * seed) / 0.22);
    vec3 axis = vec3(direction.x * lean, height, direction.y * lean);
    vec3 p = axis * Position.y;
    p.xz += turn(angle + 2.6 * seed) * Position.xz * radius;
    if (shatter > 0.0) {
        float speed = random(float(index) + 23.0);
        float t = clamp(shatter / (0.36 + 0.19 * speed), 0.0, 1.0);
        vec3 pivot = axis * (part == 0 ? 0.16 : part == 1 ? 0.52 : 0.84);
        p -= pivot;
        p.xy = turn((speed - 0.5) * 11.0 * t) * p.xy;
        p.yz = turn((seed - 0.5) * 9.0 * t) * p.yz;
        p = pivot + p * (1.0 - smoothstep(0.02, 0.91, t));
        p.xz += turn(2.8 * (speed - 0.5)) * direction * (1.48 - 0.96 * root) * easeOut(t);
        p.y += (1.83 + 1.49 * speed) * t - 4.28 * t * t;
    }
    p.xz = p.xz * growth + direction * root;
    p.y *= growth;
    return p;
}

vec4 icePosition() {
    float shatter = max(Age - 0.40, 0.0);
    float scale = min(Scale, 0.49 * length(Origin));
    if (layer < 0) {
        viewPosition = (View * vec4(Origin + icePiece(shatter) * scale, 1.0)).xyz;
        return Projection * vec4(viewPosition, 1.0);
    }
    if (layer == 0) {
        vec3 ground = vec3(local.x * 2.67, 0.043, local.y * 2.67);
        return Projection * View * vec4(Origin + ground * scale, 1.0);
    }
    if (layer == 1) {
        float size = 1.35 + 1.21 * easeOut(shatter * 5.0);
        return sprite(Origin + vec3(0, 1.32 * scale, 0), vec2(scale * size), vec2(1, 0), 0.67);
    }
    float id = float(layer);
    float seed = random(id + 6.0);
    float speed = random(id + 88.0);
    float phase = random(id + 153.0);
    float angle = id * 2.399963 + 0.36 * seed;
    float t, radius, lift, size;
    if (layer < 14) {
        t = clamp((Age - 0.19 * seed) / 0.79, 0.0, 1.0);
        radius = 0.25 + speed * 0.95 + easeOut(shatter * 3.3);
        lift = 0.10 + 0.72 * t * phase;
        size = (0.45 + 0.58 * t) * (0.64 + 0.43 * phase);
    } else if (layer < 54) {
        t = clamp((shatter - 0.055 * phase) / (0.39 + 0.19 * seed), 0.0, 1.0);
        radius = (0.7 + 1.87 * speed) * easeOut(t);
        lift = 0.47 + 1.54 * phase + (2.46 + 2.93 * seed) * t - 7.32 * t * t;
        size = (0.071 + 0.125 * seed) * smoothstep(-0.03, 0.17, lift);
    } else {
        t = clamp((Age - 0.44 * phase) / (0.53 + 0.23 * seed), 0.0, 1.0);
        radius = 0.26 + 1.18 * speed + easeOut(shatter * 2.6);
        angle += 0.76 * sin(4.7 * t + seed);
        lift = 0.36 + (1.15 + 1.94 * seed) * sin(3.141593 * t);
        size = 0.049 + 0.099 * phase;
    }
    vec3 offset = vec3(cos(angle) * radius, lift, sin(angle) * radius);
    size *= smoothstep(0.0, 0.092, t) * (1.0 - smoothstep(0.59, 1.0, t));
    spark = vec3(seed, speed, t);
    return sprite(Origin + offset * scale, vec2(size * scale), vec2(1, 0), 0.22);
}

// The blades open in the viewer's plane. Loose chips orbit in world space, then
// leave the core on ballistic arcs at the same instant as the starburst.
vec4 obsidianPosition() {
    float scale = min(Scale, 0.265 * length(Origin));
    if (layer == 0) {
        vec3 ground = vec3(local.x * 2.64, 0.045, local.y * 2.64);
        return Projection * View * vec4(Origin + ground * scale, 1.0);
    }
    float rise = easeOut(Age / 0.28);
    float fold = smoothstep(0.45, 0.60, Age);
    float burst = max(Age - 0.60, 0.0);
    float height = 0.42 + 1.29 * rise - 0.21 * fold;
    vec3 core = Origin + vec3(0.0, height * scale, 0.0);
    if (layer < 0 && layer >= -8) {
        float blade = float(-layer - 1);
        float shortBlade = mod(blade, 2.0);
        float open = easeOut((Age - 0.065 * shortBlade) / 0.28);
        float angle = 0.785398 * blade - 1.26 * (1.0 - open) + 0.64 * (Age - 0.32) + 1.04 * fold;
        vec3 p = Position;
        p.y *= 1.04 - 0.38 * shortBlade;
        p.xz = turn((1.0 - open + fold) * 1.46) * p.xz;
        p.y += 0.34 + 0.061 * sin(18.0 * Age + shortBlade * 3.14);
        p.xy = turn(angle) * p.xy;
        p.yz = turn(0.21 * sin(8.0 * Age)) * p.yz;
        viewPosition = (View * vec4(core, 1.0)).xyz + p * (scale * open * (1.0 - fold));
        return Projection * vec4(viewPosition, 1.0);
    }
    if (layer == 1) {
        float size = (0.25 + 1.79 * rise - 1.66 * fold + 2.56 * easeOut(burst / 0.25)) * scale;
        return sprite(core, vec2(size), vec2(1, 0), 0.72);
    }

    float id = float(abs(layer)) + (layer < 0 ? 98.0 : 0.0);
    float seed = random(id);
    float speed = random(id + 81.0);
    float phase = random(id + 133.0);
    float t = clamp(burst / (0.23 + 0.17 * seed), 0.0, 1.0);
    float windup = easeOut((Age - 0.17 * phase) / 0.32);
    float angle = 2.39996 * id + (3.4 + 2.2 * phase) * min(Age, 0.60) + 1.71 * fold;
    float radius = (0.84 + 1.38 * speed) * windup * (1.0 - fold) + (0.68 + 1.88 * speed) * easeOut(t);
    float lift = (phase - 0.5) * 2.85 * windup * (1.0 - fold) + (5.5 * phase - 1.3) * t - 2.28 * t * t;
    vec3 offset = vec3(cos(angle) * radius, max(0.06 - height, lift), sin(angle) * radius);
    float size = windup * (1.0 - smoothstep(0.50, 1.0, t));
    if (layer < 0) {
        vec3 shard = Position;
        shard.xy = turn(phase * 9.0 + 5.0 * Age + 8.0 * t) * shard.xy;
        shard.xz = turn(angle - 7.0 * t) * shard.xz;
        float spread = 1.0 - fold + smoothstep(0.055, 0.27, t);
        offset += shard * (0.105 + 0.21 * seed) * size * spread;
        viewPosition = (View * vec4(core + offset * scale, 1.0)).xyz;
        return Projection * vec4(viewPosition, 1.0);
    }
    vec3 motion = burst > 0.0 ? offset : vec3(-sin(angle), 0.0, cos(angle));
    vec2 axis = (mat3(View) * motion).xy;
    axis = length(axis) < 0.001 ? vec2(1, 0) : normalize(axis);
    spark = vec3(seed, speed, t);
    vec2 extent = layer < 52 ? vec2(0.12 + 0.24 * speed, 0.029) : vec2(0.056 + 0.11 * phase);
    size *= 1.0 - fold + smoothstep(0.0, 0.09, t);
    return sprite(core + offset * scale, extent * (scale * size), axis, 0.14);
}

// Each aircraft passes to one side of the impact point. Sample the same banked
// frame at earlier times for both engine trails, independent of the frame rate.
mat3 flightFrame(float plane, float t, out vec3 center) {
    mat2 bearing = turn(0.19 + plane * 2.094395);
    center = vec3(7.2 * t, 1.57 + 0.175 * plane + 11.0 * t * t, 1.06 + 1.4 * t * t);
    center.xz = bearing * center.xz;
    vec3 forward = vec3(7.2, 22.0 * t, 2.8 * t);
    forward.xz = bearing * forward.xz;
    forward = normalize(forward);
    vec3 right = normalize(cross(forward, vec3(0, 1, 0)));
    vec3 up = cross(right, forward);
    mat2 bank = turn(0.38 + 0.58 * sin(6.7 * t));
    return mat3(right * bank[0].x + up * bank[0].y, right * bank[1].x + up * bank[1].y, -forward);
}

vec4 fleetPosition() {
    float scale = min(Scale, 0.235 * length(Origin));
    vec3 impact = vec3(0.0, 0.56, 0.0);
    if (layer == 0) {
        vec3 ground = vec3(local.x * 2.83, 0.045, local.y * 2.83);
        return Projection * View * vec4(Origin + ground * scale, 1.0);
    }
    if (layer == 1) {
        float size = 0.55 + 1.98 * easeOut((Age - 0.36) / 0.24);
        return sprite(Origin + impact * scale, vec2(size * scale), vec2(1, 0), 0.57);
    }
    if (layer < 50) {
        // 2..4 jump rings, 5..7 gunfire, 8..13 nozzles, 14..49 six segments per nozzle.
        int engine = layer < 14 ? layer - 8 : (layer - 14) / 6;
        int index = layer < 0 ? -layer - 1 : layer < 8 ? (layer - 2) % 3 : engine / 2;
        float plane = float(index);
        float t = Age - 0.42 - 0.04 * plane;
        float trail = layer < 14 ? 0.0 : (float((layer - 14) % 6) + 0.5 * (local.y + 1.0)) / 6.0;
        float sampleTime = layer >= 2 && layer < 5 ? -0.37 : t - trail * 0.16;
        vec3 center;
        mat3 frame = flightFrame(plane, sampleTime, center);
        vec3 point;
        spark.x = t;
        if (layer < 0) {
            local = vec2(2.0 * (float(layer) - UV0.x), UV0.y);
            point = center + frame * (Position * 0.37);
        } else if (layer < 5) {
            float open = easeOut((t + 0.42) / 0.075) * (1.0 - smoothstep(-0.31, -0.16, t));
            point = center + frame * vec3(local * (1.49 * open), 0.0);
        } else if (layer < 8) {
            vec3 muzzle = center + frame * vec3(0.0, -0.11, -0.35);
            vec3 side = cross(muzzle - impact, Origin + impact * scale);
            float beam = smoothstep(-0.19, -0.15, t) * (1.0 - smoothstep(-0.057, 0.005, t));
            detail = beam;
            point = mix(impact, muzzle, 0.5 * (local.y + 1.0));
            point += side / max(length(side), 0.001) * (0.094 * beam * local.x);
        } else {
            float side = engine % 2 == 0 ? -1.0 : 1.0;
            point = center + frame * (vec3(side * 0.31244, 0.009, 1.63) * 0.37);
            float burn = smoothstep(-0.314, -0.258, sampleTime) * (1.0 - smoothstep(0.28, 0.384, t));
            detail = burn;
            if (layer < 14) return sprite(Origin + point * scale, vec2(0.15 * scale * burn), vec2(1, 0), 0.12);
            vec3 across = cross(frame[2], Origin + point * scale);
            point += across / max(length(across), 0.001) * (0.067 * burn * (1.0 - 0.79 * trail) * local.x);
            local.y = trail;
        }
        viewPosition = (View * vec4(Origin + point * scale, 1.0)).xyz;
        return Projection * vec4(viewPosition, 1.0);
    }
    float id = float(layer);
    float seed = random(id);
    float speed = random(id + 48.0);
    float angle = 2.39996 * id;
    float t = clamp((Age - 0.37 - 0.078 * random(id + 91.0)) / (0.33 + 0.21 * seed), 0.0, 1.0);
    float radius = (0.52 + 1.88 * speed) * easeOut(t);
    float lift = (3.4 + 4.3 * seed) * t - 7.8 * t * t;
    vec3 offset = vec3(cos(angle) * radius, max(-0.49, lift), sin(angle) * radius);
    vec3 velocity = vec3(cos(angle) * (1.0 - t), 0.65 + seed - 3.2 * t, sin(angle) * (1.0 - t));
    vec2 axis = (mat3(View) * velocity).xy;
    axis = length(axis) < 0.001 ? vec2(1, 0) : normalize(axis);
    float size = smoothstep(0.0, 0.069, t) * (1.0 - smoothstep(0.49, 1.0, t));
    spark = vec3(seed, speed, t);
    vec2 extent = vec2(0.09 + 0.26 * speed * (1.0 - t), 0.036 + 0.025 * seed);
    return sprite(Origin + (impact + offset) * scale, extent * (scale * size), axis, 0.15);
}

void main() {
    layer = int(UV0.x);
    local = Position.xy;
    modelPosition = Position;
    detail = UV0.y;
    screen = vec4(0.0);
    spark = vec3(0.0);
    // Share the exact instant of the implosion across the disk, ground and particle passes.
    blastTime = (Age - 0.76) / 0.24;
    if (Effect == 10 || Effect == 11) {
        viewPosition = vec3(0.0);
        gl_Position = Effect == 10 ? obsidianPosition() : fleetPosition();
        return;
    }
    if (Effect == 8 || Effect == 9) {
        viewPosition = vec3(0.0);
        gl_Position = Effect == 8 ? starryPosition() : icePosition();
        return;
    }
    if (Effect == 7) {
        viewPosition = vec3(0.0);
        gl_Position = sodaPosition();
        return;
    }
    if (Effect == 6) {
        viewPosition = vec3(0.0);
        gl_Position = orbitalPosition();
        return;
    }
    bool blast = Effect == 1 && blastTime >= 0.0;
    float collapse = smoothstep(-0.52, 0.0, blastTime);
    float impact = Effect == 4 ? 0.155 : 0.0;
    float time = max(Age - impact, 0.0);
    float rise = easeOut(Age / 0.23);
    float release = smoothstep(0.73, 1.0, Age);
    float height = 1.53 + 0.06 * sin((blast ? 0.76 : Age) * 7.0);
    if (Effect == 4) height += 2.5 * (1.0 - smoothstep(0.0, impact, Age));
    else height += (Effect == 1 ? 0.0 : 0.24 * release) - (1.0 - rise) * 0.88;
    if (Effect == 5) height += 0.16 * sin(3.141593 * rise);
    vec3 offset = vec3(0.0, height, 0.0);
    vec3 toCenter = Origin + offset * Scale;
    float distanceToCenter = length(toCenter);
    // Keep the entire model in front of the near plane on a point-blank kill.
    float modelScale = min(Scale, 0.42 * distanceToCenter / max(1.0, Projection[1].y));
    if (layer < 0) {
        vec3 point = toCenter + animateModel(rise, release, height) * modelScale;
        viewPosition = (View * vec4(point, 1.0)).xyz;
        gl_Position = Projection * vec4(viewPosition, 1.0);
        return;
    }

    vec2 halfSize = vec2(2.22 * (0.14 + 0.86 * rise));
    vec2 axis = vec2(1.0, 0.0);
    if (layer == 0) {
        offset = vec3(local.x, 0.0, local.y) * (2.68 * easeOut(time * 5.0)) + vec3(0.0, 0.04, 0.0);
        halfSize = vec2(0.0);
    } else if (layer == 1) {
        if (Effect == 1) halfSize = blast ? vec2(3.18) : halfSize * (1.0 - 0.87 * collapse);
    } else {
        float id = float(layer);
        float seed = random(id);
        float noise = random(id + 211.0);
        float phase = random(id + 74.0);
        bool plume = layer < 17;
        float delay = phase * (plume ? 0.22 : 0.32);
        if (Effect == 4) delay *= 0.46;
        float t = clamp((time - delay) / (0.42 + 0.28 * seed), 0.0, 1.0);
        float angle = id * 2.399963 + phase * 0.62;
        float radius = (0.34 + 1.84 * noise) * easeOut(t);
        float lift = 0.0;
        float size = 0.034 + seed * 0.073;
        vec3 velocity = vec3(0.0);
        if (blast) {
            // Reuse the orbiting debris as shrapnel. Most fragments follow the disk plane.
            t = clamp((blastTime - phase * 0.07) / (0.58 + 0.35 * seed), 0.0, 1.0);
            float slope = (phase - 0.5) * (noise < 0.36 ? 2.8 : 0.58) + 0.21 * cos(angle);
            float travel = (1.26 + 2.27 * noise) * (1.0 - pow(1.0 - t, 2.4));
            radius = travel * inversesqrt(1.0 + slope * slope);
            lift = height + slope * radius - 0.32 * t * t;
            velocity = vec3(cos(angle), slope - 0.25 * t, sin(angle)) * (3.0 - 2.6 * t);
        } else if (Effect == 1) {
            angle += t * (4.0 + 5.0 * t) + 2.5 * collapse;
            radius = ((1.0 - t) * (2.45 + noise) + 0.39) * (1.0 - collapse);
            lift = height + (seed - 0.5) * 1.82 * (1.0 - t) * (1.0 - collapse) + 0.21 * radius * cos(angle);
            velocity = vec3(-sin(angle), -0.21 * sin(angle), cos(angle));
        } else if (plume) {
            radius *= 0.8;
            lift = 0.04 + (0.34 + 1.52 * seed) * t;
            if (Effect == 4) lift *= 0.68;
        } else if (Effect == 2) {
            angle += 1.9 * t;
            lift = 0.07 + (2.65 + 1.59 * phase) * easeOut(0.63 * t);
            radius += 0.22 * sin(9.0 * t + angle);
            velocity = vec3(cos(angle) * noise, 1.4, sin(angle) * noise);
        } else if (Effect == 3) {
            angle += 1.6 * t;
            lift = 0.06 + (2.87 + seed) * t;
            radius *= 0.91 + 0.1 * sin(t * 19.0);
            velocity = vec3(-sin(angle), 2.4, cos(angle));
        } else {
            float h = 0.42 + 2.55 * phase;
            if (Effect == 4) {
                lift = 0.08 + h * 4.0 * t * (1.0 - t);
                radius = (0.7 + 2.04 * noise) * easeOut(t * 0.68);
            } else {
                lift = height + 0.19 + h * 2.7 * t - (h * 2.7 + 1.76) * t * t;
                radius *= 1.1;
            }
            velocity = vec3(cos(angle) * (1.1 + noise), h * (1.0 - 2.0 * t) * 3.1, sin(angle) * (1.1 + noise));
        }
        offset = vec3(cos(angle) * radius, lift, sin(angle) * radius);
        float envelope = smoothstep(0.0, 0.07, t) * (1.0 - smoothstep(0.63, 1.0, t));
        if (Effect == 1 && !blast) envelope *= 1.0 - collapse;
        spark = vec3(seed, noise, t);
        if (plume) {
            halfSize = vec2((0.49 + 0.41 * seed) * (0.41 + t) * envelope);
        } else if (noise < 0.54) {
            vec2 projected = (mat3(View) * velocity).xy;
            if (length(projected) > 0.001) axis = normalize(projected);
            halfSize = vec2(0.043 + 0.072 * min(2.15, length(projected)), 0.029) * envelope;
            if (blast) halfSize *= vec2(1.8, 1.3);
        } else {
            halfSize = vec2(size * envelope);
        }
    }
    vec4 center = View * vec4(Origin + offset * Scale, 1.0);
    // Put the light and smoke behind the solid parts, including the back of the cup.
    if (layer == 1 && Effect != 1) {
        center.xyz *= 1.0 + 0.88 * modelScale / max(distanceToCenter, 0.001);
        halfSize *= modelScale / Scale;
    }
    viewPosition = center.xyz;
    vec4 clip = Projection * center;
    float cap = layer == 1 ? 0.89 : 0.34;
    vec2 size = halfSize * Scale;
    size *= min(1.0, cap * max(0.0, clip.w) / max(0.001, size.y * Projection[1].y));
    vec2 projection = vec2(Projection[0].x, Projection[1].y);
    screen = vec4(clip.xy, size * projection) * (0.5 / max(0.01, clip.w));
    screen.xy += 0.5;
    vec2 delta = mat2(axis, -axis.y, axis.x) * (local * size);
    gl_Position = clip + vec4(delta * projection, 0.0, 0.0);
}
