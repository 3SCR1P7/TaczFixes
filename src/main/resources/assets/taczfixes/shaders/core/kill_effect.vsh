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

void main() {
    layer = int(UV0.x);
    local = Position.xy;
    modelPosition = Position;
    detail = UV0.y;
    screen = vec4(0.0);
    spark = vec3(0.0);
    // Share the exact instant of the implosion across the disk, ground and particle passes.
    blastTime = (Age - 0.76) / 0.24;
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
