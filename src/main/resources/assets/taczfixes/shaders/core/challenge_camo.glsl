// Coordinates are in rest-pose Bedrock pixels. Alpha controls polish and emission only.
float masteryLine(float distanceToLine, float width, float aa) {
    return 1.0 - smoothstep(width - aa, width + aa, abs(distanceToLine));
}

float masterySeed(vec2 tile) {
    vec3 p = fract(tile.xyx * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

// Card-local coordinates, with positive Y pointing down the face.
float masterySuit(vec2 q, int suit) {
    if (suit == 1) return abs(q.x) + 0.72 * abs(q.y) - 0.72;
    if (suit == 3) {
        float crown = length(q + vec2(0.0, 0.48)) - 0.43;
        float lobes = length(vec2(abs(q.x) - 0.40, q.y - 0.10)) - 0.44;
        float stem = max(abs(q.x) - 0.12 - 0.27 * q.y, abs(q.y - 0.46) - 0.45);
        return min(min(crown, lobes), stem);
    }
    bool spade = suit == 2;
    float y = spade ? -q.y - 0.13 : q.y;
    float lobes = length(vec2(abs(q.x) - 0.40, y + 0.32)) - 0.48;
    // Meet the lobes at their tangent so the point has no ledge on either side.
    float tip = max(abs(q.x) + 0.79 * y - 0.759, -y - 0.022);
    float heart = min(lobes, tip);
    if (!spade) return heart;
    float stem = max(abs(q.x) - 0.07 - 0.30 * q.y, abs(q.y - 0.53) - 0.38);
    return min(heart, stem);
}

// Roll the advancing edge over itself. The rotation reaches zero before the
// cell boundary, keeping the contours continuous across successive breakers.
float masteryTide(vec2 p, float cycle) {
    float swell = sin(0.34 * p.x + 0.27 * p.y + cycle);
    float chop = sin(0.77 * p.x - 0.38 * p.y + 2.0 * cycle + 0.64 * swell);
    float water = 1.18 * p.y + 0.13 * p.x + 1.08 * swell + 0.46 * chop;
    float row = floor((water + 2.4) / 4.8);
    float drift = (p.x + 5.3 * row + 0.58 * chop) / 13.0 + cycle / 6.283185;
    vec2 curl = vec2((fract(drift + 0.5) - 0.5) * 10.0, water - 4.8 * row);
    float roll = max(0.0, 1.0 - 0.21 * dot(curl, curl));
    float angle = roll * roll * (3.6 + 0.65 * swell);
    return water + dot(curl, vec2(sin(angle), cos(angle) - 1.0));
}

vec4 taczfixesCamo(vec2 p, float t, vec4 p0, vec4 p1, vec4 p2) {
    if (p.x < -1000.0) return vec4(p0.rgb, 0.0);
    int pattern = int(p2.x);
    float phase = t * p2.y;
    float pixel = max(length(dFdx(p)), length(dFdy(p)));
    float aa = clamp(pixel * 0.6, 0.012, 0.35);
    float fine = 1.0 - smoothstep(0.12, 0.55, pixel);
    float sweep = smoothstep(0.62, 1.0, cos(6.283185 * (p.x / 27.0 - phase + p.y * 0.014)));
    vec3 enamel = p0.rgb;
    vec3 inlay = p1.rgb;
    float trim = 0.0;
    float shine = 0.0;
    if (pattern == 0) {
        // Brass sight, engraved graduated rule and a single sight at the receiver.
        vec2 q = p + vec2(1.5, 0.15);
        float r = length(q);
        float rail = masteryLine(q.y, 0.048, aa) * smoothstep(1.3, 1.5, r);
        float ticks = masteryLine(fract(q.x + 0.5) - 0.5, 0.034, aa);
        float ring = masteryLine(r - 1.03, 0.085, aa);
        float crosshair = masteryLine(min(abs(q.x), abs(q.y)), 0.048, aa);
        float sight = max(ring, crosshair * masteryLine(r - 0.94, 0.46, aa));
        float ruler = max(rail, ticks * masteryLine(q.y, 0.21, aa) * step(1.5, r));
        trim = max(sight, ruler);
        enamel *= 0.78 + 0.35 * smoothstep(-0.4, 0.45, q.y);
        // A glint circles the brass ring as the graduations light up outwards.
        float cycle = 6.283185 * fract(phase);
        float turn = dot(q, vec2(cos(cycle), sin(cycle))) / max(r, 0.01);
        float glint = smoothstep(0.38, 1.0, turn);
        float scan = smoothstep(0.09, 1.0, cos(0.56 * abs(q.x) - 2.0 * cycle));
        float brass = mix(glint, scan, smoothstep(1.3, 1.5, r));
        enamel *= 0.94 + 0.15 * scan;
        enamel += vec3(0.24, 0.15, 0.048) * brass * exp(-2.9 * min(abs(r - 1.03), abs(q.y)));
        inlay = mix(inlay * 0.88, vec3(1.0, 0.96, 0.72), brass);
        shine = trim * (0.16 + 0.84 * brass);
    } else if (pattern == 1) {
        // The two ridgelines stay fixed as light rolls across the sky behind them.
        float cycle = 6.283185 * fract(phase);
        float ridge = p.y + 0.32 + 0.64 * sin(0.33 * p.x) + 0.34 * sin(p.x * 0.91);
        float nearRidge = p.y - 0.46 + 0.68 * sin(p.x * 0.48 + 2.0);
        float sky = 1.0 - smoothstep(-0.64, 0.0, ridge);
        float curtain = sin(0.43 * p.x - cycle + 0.48 * sin(0.83 * p.x + cycle));
        float arc = p.y + 1.88 + 0.59 * curtain + 0.27 * sin(0.72 * p.x - 2.0 * cycle);
        float aurora = exp(-1.7 * abs(arc)) * (0.76 + 0.24 * sin(2.2 * p.x - 3.0 * cycle));
        enamel = mix(vec3(0.31, 0.70, 0.82), enamel, smoothstep(-2.8, 0.12, ridge));
        enamel = mix(enamel, vec3(0.08, 0.18, 0.45), 0.84 * sky * smoothstep(1.0, 4.8, -ridge));
        enamel += vec3(0.03, 0.48, 0.39) * sky * aurora;
        vec2 tile = vec2(p.x * 0.69, p.y * 0.87);
        float seed = masterySeed(floor(tile));
        vec2 star = fract(tile) - 0.5 + 0.62 * (vec2(seed, fract(seed * 13.4)) - 0.5);
        float twinkle = 0.57 + 0.43 * sin(cycle * 2.0 + seed * 31.0);
        float stars = masteryLine(length(star), 0.065, aa * 0.8) * step(0.43, seed) * sky * twinkle;
        float flight = mod(p.x + 23.0 * fract(phase) + 2.0, 23.0) - 2.0;
        float meteor = masteryLine(p.y + 2.2 + 0.15 * flight, 0.047, aa);
        meteor *= sky * smoothstep(-0.25, 0.0, flight) * (1.0 - smoothstep(0.0, 5.1, flight));
        enamel *= 1.0 - 0.42 * smoothstep(-aa, aa, nearRidge);
        float sun = smoothstep(-0.30, 1.0, cos(0.42 * p.x + cycle));
        enamel += vec3(0.18, 0.46, 0.52) * sun * exp(-2.4 * abs(ridge));
        float mist = exp(-1.6 * abs(nearRidge - 0.63 - 0.19 * curtain));
        enamel += vec3(0.065, 0.16, 0.19) * mist * (0.54 + 0.46 * curtain);
        float peak = masteryLine(ridge, 0.075, aa) + 0.4 * masteryLine(nearRidge, 0.043, aa);
        trim = max(peak * (0.52 + 0.48 * sun), max(stars, meteor));
        shine = max(max(stars, meteor), max(peak * sun, sky * aurora * 0.52));
    } else if (pattern == 2) {
        float d = mod(p.x + p.y * 0.77 + 6.0, 13.0) - 6.0;
        float band = masteryLine(d, 1.58, aa);
        enamel = mix(enamel, vec3(0.83, 0.36, 0.10), band);
        enamel *= 1.0 - 0.53 * masteryLine(d + 0.39, 0.22, aa);
        trim = max(masteryLine(d + 2.02, 0.10, aa), masteryLine(d - 1.33, 0.21, aa));
        // Run a hot edge down each stripe, staggered from one band to the next.
        float flash = smoothstep(0.28, 1.0, cos(0.91 * p.y - 0.15 * p.x - 12.56637 * phase));
        enamel *= 0.90 + 0.19 * sweep;
        enamel += vec3(0.26, 0.22, 0.08) * flash * band;
        inlay = mix(inlay, vec3(1.0, 0.94, 0.64), flash);
        shine = max(trim * (0.12 + 0.88 * flash), band * flash * 0.43);
    } else if (pattern == 3) {
        // Fold opposite triangles onto the same bevel, but refract light independently.
        vec2 q = vec2(0.23 * p.x - 0.18 * p.y, 0.38 * p.y + 0.045 * p.x);
        vec2 f = fract(q);
        float side = step(1.0, f.x + f.y);
        f = mix(f, 1.0 - f, side);
        float seed = masterySeed(floor(q) + side * 7.0);
        float edge = min(min(f.x, f.y), 1.0 - f.x - f.y);
        float ray = 0.43 * p.x + 0.59 * p.y - 6.283185 * fract(phase);
        float split = ray + 2.7 * seed + 1.7 * f.x - 1.2 * f.y;
        vec3 spectrum = 0.5 + 0.5 * cos(split + vec3(0.0, 2.1, 3.8));
        float reflection = smoothstep(-0.37, 1.0, cos(ray + 2.9 * seed));
        enamel = mix(enamel, vec3(0.26, 0.18, 0.60), seed);
        enamel += spectrum * (0.24 + 0.52 * reflection) * (0.52 + 0.48 * f.y);
        vec3 bands = 1.0 - smoothstep(vec3(0.0), vec3(0.23 + aa),
                abs(sin(split + vec3(-0.16, 0.0, 0.16))));
        enamel += bands * (0.13 + 0.39 * reflection) * fine;
        enamel += vec3(0.12, 0.27, 0.34) * exp(-13.0 * edge) * (1.0 - reflection);
        trim = masteryLine(edge, 0.019, aa * 0.34) * reflection * (0.35 + 0.65 * seed);
        shine = max(trim, 0.7 * reflection * max(bands.r, max(bands.g, bands.b)));
    } else if (pattern == 4) {
        // A moving heat front feeds torn flame tips and drifting embers.
        float cycle = 6.283185 * fract(phase);
        float pulse = 0.5 + 0.5 * cos(0.51 * p.x + 2.0 * cycle);
        float bend = sin(0.69 * p.x + 0.84 * p.y + 2.0 * cycle);
        float tongue = sin(1.36 * p.x + 2.45 * p.y + 3.0 * cycle + 1.62 * bend);
        float flame = p.y + 0.19 * p.x + 0.87 * bend + (0.43 + 0.39 * pulse) * tongue;
        float eddy = sin(0.93 * p.x + 4.2 * p.y + 2.0 * cycle + 1.8 * tongue);
        float heat = 0.5 + 0.5 * cos(1.49 * flame + 0.38 * eddy);
        float core = smoothstep(0.70, 1.0, heat) * (0.44 + 0.56 * pulse);
        enamel = mix(enamel, vec3(0.91, 0.045, 0.035), heat * heat);
        enamel = mix(enamel, vec3(1.0, 0.49, 0.025), core);
        float filament = heat - 0.40 + 0.23 * eddy;
        float cinder = masteryLine(filament, 0.046, clamp(0.55 * fwidth(filament), 0.012, 0.32));
        enamel += vec3(0.53, 0.068, 0.018) * cinder * (0.24 + 0.76 * pulse) * fine;
        float tip = 1.0 - smoothstep(0.018, 0.085 + 0.14 * aa, 1.0 - heat);
        vec2 sparks = vec2(p.x * 0.92 - p.y * 0.65, p.y * 1.55 + 3.0 * fract(phase));
        float seed = masterySeed(vec2(floor(sparks.x), mod(floor(sparks.y), 3.0)));
        vec2 spark = fract(sparks) - 0.5 + (vec2(seed, fract(seed * 7.9)) - 0.5) * 0.55;
        float ember = masteryLine(length(spark), 0.087, aa) * smoothstep(0.53, 0.92, seed);
        trim = max(tip * pulse * pulse, ember);
        shine = max(trim, 0.63 * core);
    } else if (pattern == 5) {
        // Split long, tilted crystals along their diagonals. The light trapped
        // beneath the surface bends with each facet and catches its bevel.
        float cycle = 6.283185 * fract(phase);
        vec2 q = vec2(0.37 * p.x + 0.16 * p.y, 0.23 * p.y - 0.055 * p.x);
        q.x += 0.42 * abs(fract(q.y * 0.67) - 0.5);
        q.y += 0.55 * abs(fract(q.x * 0.38) - 0.5);
        vec2 f = fract(q);
        float seed = masterySeed(floor(q));
        f.x = mix(f.x, 1.0 - f.x, step(0.5, seed));
        float side = step(1.0, f.x + f.y);
        f = mix(f, 1.0 - f, side);
        float edge = min(min(f.x, f.y), 1.0 - f.x - f.y);
        float ray = 0.48 * p.x + 0.32 * p.y + cycle + 2.6 * seed + 0.91 * side;
        float caustic = 0.5 + 0.5 * cos(ray + 1.85 * f.x - 2.2 * f.y);
        float facet = 0.16 + 0.34 * f.y + 0.20 * side + 0.26 * seed;
        enamel = mix(enamel, vec3(0.18, 0.72, 0.91), facet);
        enamel = mix(enamel, vec3(0.78, 0.94, 1.0), caustic * caustic * (0.47 + 0.44 * f.x));
        float shard = abs(sin(ray - 4.3 * f.x + 0.69 * f.y));
        float glint = (1.0 - smoothstep(0.0, 0.33 + 0.45 * aa, shard)) * caustic;
        float rim = masteryLine(edge, 0.023, aa * 0.37);
        enamel += vec3(0.21, 0.31, 0.37) * exp(-13.0 * edge) * caustic;
        vec2 vertex = abs(fract(q + 0.5) - 0.5) * vec2(2.7, 4.35);
        float star = length(vertex) + 3.6 * min(vertex.x, vertex.y);
        float sparkle = smoothstep(0.63, 1.0, cos(0.64 * p.x - 0.37 * p.y - cycle * 2.0));
        float flare = masteryLine(star, 0.47 * sparkle, aa * 2.0) * sparkle;
        trim = max(flare, max(rim * (0.16 + 0.84 * caustic), glint * 0.83));
        shine = max(flare, trim * caustic);
    } else if (pattern == 6) {
        // Two interlaced tracks carry pulses in opposite directions.
        float cycle = 6.283185 * fract(phase);
        float track = p.y + 0.17 * p.x + 0.45 * sin(0.39 * p.x);
        float twist = 1.02 * sin(0.56 * p.x + cycle);
        vec2 dist = abs(mod(track + vec2(twist, -twist) + 2.4, 4.8) - 2.4);
        vec2 travel = 0.51 * p.x + vec2(2.0, -2.0) * cycle + vec2(0.0, 2.1);
        vec2 head = 0.5 + 0.5 * cos(travel);
        vec2 power = 0.32 + 0.68 * head * head;
        vec2 glow = exp(-2.9 * dist) * power;
        vec2 rail = 1.0 - smoothstep(vec2(0.115 - aa), vec2(0.115 + aa), dist);
        vec2 edge = 1.0 - smoothstep(vec2(0.04 - aa), vec2(0.04 + aa), abs(dist - 0.31));
        vec2 beam = (rail + 0.48 * edge) * power;
        vec3 mint = vec3(0.01, 0.94, 0.68);
        vec3 blue = vec3(0.12, 0.45, 1.0);
        enamel += mint * (glow.x + 0.52 * beam.x * fine) + blue * (glow.y + 0.67 * beam.y * fine);
        vec2 flare = 1.0 - smoothstep(vec2(0.0), vec2(0.38 + aa), dist + 1.35 * (1.0 - head));
        trim = max(max(beam.x * power.x, beam.y * power.y), max(flare.x, flare.y));
        inlay = mix(inlay, vec3(0.82, 0.91, 1.0), step(dist.y, dist.x));
        shine = min(1.0, max(trim, beam.x + beam.y) + 0.32 * (glow.x + glow.y));
    } else if (pattern == 7 || pattern == 30) {
        // Woodland and Snow Ghost share the same digital pattern and four terrain bands.
        vec3 shadow = pattern == 7 ? vec3(0.17, 0.21, 0.16) : vec3(0.36, 0.44, 0.52);
        vec3 midtone = pattern == 7 ? vec3(0.45, 0.36, 0.25) : vec3(0.58, 0.66, 0.73);
        vec2 tile = floor(p * 2.2);
        float terrain = 0.52 * masterySeed(floor(tile / vec2(5.0, 3.0)))
                      + 0.30 * masterySeed(floor(tile / 2.0)) + 0.18 * masterySeed(tile);
        enamel = mix(shadow, enamel, step(0.34, terrain));
        enamel = mix(enamel, midtone, step(0.53, terrain));
        enamel = mix(enamel, inlay, step(0.66, terrain));
    } else if (pattern == 8) {
        // A violet pulse travels under staggered plates and catches their gilded tips.
        vec2 q = vec2(p.x / 2.15, (p.y + 0.13 * p.x) / 1.06);
        float row = floor(q.y);
        float dx = fract(q.x + 0.5 * row) - 0.5;
        float edge = fract(q.y) - 0.94 + abs(dx) * (0.72 + 0.72 * abs(dx));
        if (edge > 0.0) {
            row += 1.0;
            dx = fract(q.x + 0.5 * row) - 0.5;
            edge = fract(q.y) - 1.94 + abs(dx) * (0.72 + 0.72 * abs(dx));
        }
        float lip = -edge;
        float fire = smoothstep(-0.46, 1.0, cos(0.46 * p.x + 0.85 * row - 12.56637 * phase));
        float rim = exp(-3.9 * lip);
        enamel *= 0.62 + 0.50 * (0.5 + dx) + 0.34 * fire;
        enamel = mix(enamel, vec3(0.68, 0.24, 0.98), rim * (0.38 + 0.62 * fire));
        enamel += vec3(0.27, 0.16, 0.43) * fire * masteryLine(lip - 0.22, 0.056, aa) * fine;
        trim = masteryLine(lip - 0.065, 0.043, aa) * (1.0 - smoothstep(0.08, 0.45, abs(dx)));
        trim *= 0.36 + 0.64 * fire;
        shine = max(trim, 0.76 * rim * fire);
    } else if (pattern == 9) {
        // Crystal spines branch at sixty degrees. The frost front grows from
        // the centre of each crystal, then recedes into a dark violet ground.
        float cycle = 6.283185 * fract(phase);
        vec2 q = vec2(p.x + 0.28 * p.y, p.y - 0.28 * p.x);
        vec2 tile = floor(q / 5.4 + 0.5);
        float seed = masterySeed(tile);
        vec2 local = q - 5.4 * tile - 1.3 * (vec2(seed, fract(seed * 9.4)) - 0.5);
        float front = 0.5 + 0.5 * cos(1.8 * tile.x + 0.95 * tile.y + 2.0 * cycle + seed);
        float size = 0.39 + 0.55 * seed + 0.85 * front;
        vec2 arm = abs(local);
        if (arm.y > 0.57735 * arm.x) {
            arm = vec2(dot(arm, vec2(0.5, 0.866025)), abs(dot(arm, vec2(-0.866025, 0.5))));
        }
        float growth = 1.0 - smoothstep(size - 0.32, size, length(local));
        float branch = abs(fract((arm.x - arm.y * 0.57735) * 2.45 + 0.5) - 0.5) / 2.45;
        float vein = masteryLine(branch, 0.037, aa) * (1.0 - smoothstep(0.09, 0.43, arm.y));
        float frost = max(masteryLine(arm.y, 0.053, aa), vein) * growth;
        // Layer angular fracture lines at two scales. The narrow seams freeze
        // first and leave a wider band of blue ice as the light passes.
        vec2 crack = q * vec2(0.20, 0.29);
        crack += 0.47 * abs(fract(crack.yx + 0.39 * crack) - 0.5);
        crack += 0.18 * abs(fract(2.7 * crack.yx - crack) - 0.5);
        vec2 ridge = abs(fract(crack) - 0.5);
        float seam = min(ridge.x, ridge.y);
        float sheen = 0.5 + 0.5 * sin(0.63 * q.x - 0.74 * q.y + 2.0 * cycle + 1.8 * seam);
        float ice = exp(-10.0 * seam) * (0.21 + 0.79 * sheen);
        enamel += vec3(0.19, 0.12, 0.46) * sheen * (1.0 - 1.9 * ridge.y);
        enamel += vec3(0.21, 0.51, 0.76) * (ice + growth * (0.12 + 0.35 * front));
        float fracture = masteryLine(seam, 0.014, aa * 0.33) * sheen;
        trim = max(frost * (0.23 + 0.64 * front), fracture);
        shine = max(frost * front, fracture * sheen);
    } else if (pattern == 11) {
        float grain = p.y + 0.68 * sin(0.37 * p.x + 0.57 * p.y) + 0.24 * sin(p.x + 0.4 * p.y);
        grain += 0.35 * sin(0.53 * p.x + 1.3 * grain - phase * 6.283185);
        float contour = mod(grain + 1.8, 3.6) - 1.8;
        float silk = 0.5 + 0.5 * cos(grain * 13.9626);
        enamel *= 0.85 + 0.15 * silk * fine;
        float gleam = 0.5 + 0.5 * cos(4.5 * contour + 0.68 * p.x - phase * 12.56637);
        float gold = masteryLine(contour, 0.53 + 0.19 * gleam, aa);
        vec3 metal = mix(vec3(0.55, 0.25, 0.065), vec3(1.0, 0.70, 0.21), gleam);
        enamel = mix(enamel, metal, gold);
        trim = max(masteryLine(contour + 0.89, 0.055, aa), masteryLine(contour - 0.5, 0.095, aa));
        trim = max(trim, gold * smoothstep(0.78, 1.0, gleam));
        shine = trim * (0.25 + 0.75 * gleam);
    } else if (pattern == 12) {
        // The roots barely move. Leaf tips bend more than the nodes that hold them.
        float cycle = 6.283185 * fract(phase);
        float breeze = sin(0.44 * p.x + 0.29 * p.y - cycle);
        float sway = 0.14 * breeze + 0.055 * sin(0.72 * p.y - cycle * 2.0);
        vec2 q = vec2(mod(p.x + 0.34 * p.y + sway + 3.4, 6.8) - 3.4, p.y);
        float node = mod(q.y + 2.4, 4.8) - 2.4;
        float stem = masteryLine(q.x, 0.30, aa);
        enamel *= 0.64 + 0.33 * smoothstep(-2.0, 2.0, q.y);
        enamel = mix(enamel, vec3(0.35, 0.62, 0.35), stem);
        float flutter = 0.13 * breeze + 0.06 * sin(1.36 * p.x - 2.0 * cycle);
        float leaf = abs(node - abs(q.x) * 0.54 + 0.11 * q.x * q.x + q.x * flutter);
        float taper = max(0.0, 0.21 * sin(1.23 * abs(q.x)));
        trim = max(stem * masteryLine(node, 0.08, aa), masteryLine(leaf, taper, aa) * step(0.01, taper));
        enamel *= 0.93 + 0.13 * breeze + 0.22 * sweep;
        inlay = mix(inlay, vec3(1.0, 0.98, 0.69), sweep);
        shine = trim * (0.23 + 0.77 * sweep);
    } else if (pattern == 13) {
        // Oxide colours along a tempered steel edge.
        float edge = p.y + 0.52 * sin(0.5 * p.x) + 0.19 * sin(1.5 * p.x);
        enamel = mix(vec3(0.12, 0.60, 0.78), enamel, smoothstep(-1.8, 0.0, edge));
        enamel = mix(enamel, vec3(0.58, 0.25, 0.52), smoothstep(0.0, 1.2, edge));
        enamel = mix(enamel, vec3(0.86, 0.51, 0.18), smoothstep(1.2, 2.0, edge));
        trim = masteryLine(edge + 0.42, 0.075, aa);
        // Iridescence follows the temper line without moving the oxide bands.
        float cycle = 6.283185 * fract(phase);
        float roll = 0.42 * p.x + 0.78 * edge - cycle;
        float sheen = 0.5 + 0.5 * cos(roll + 0.52 * sin(1.75 * edge + cycle));
        float flash = smoothstep(0.69, 1.0, sheen);
        vec3 tint = mix(vec3(0.28, 0.83, 1.0), vec3(1.0, 0.60, 0.31), smoothstep(0.0, 1.8, edge));
        enamel *= 0.88 + 0.20 * sheen;
        enamel += tint * (0.17 * flash + 0.28 * sweep * exp(-1.8 * abs(edge + 0.42)));
        inlay = mix(inlay, vec3(0.93, 0.99, 1.0), flash);
        shine = max(trim * (0.24 + 0.76 * sweep), 0.42 * flash);
    } else if (pattern == 14) {
        float grain = p.y + 0.3 * sin(0.47 * p.x) + 0.27 * sin(0.86 * p.y + p.x * 0.26);
        float fibres = 0.16 * sin(12.0 * grain) + 0.07 * sin(23.0 * grain);
        enamel *= 0.91 + fine * fibres;
        float crest = abs(p.x + 1.5) + 1.26 * abs(p.y);
        float rails = masteryLine(abs(p.y) - 0.74, 0.054, aa) * smoothstep(1.6, 1.8, crest);
        trim = max(rails, max(masteryLine(crest - 1.47, 0.10, aa), masteryLine(crest, 0.52, aa)));
        // Light follows the lacquered grain. Both gold rails converge on the crest.
        float cycle = 6.283185 * fract(phase);
        float varnish = smoothstep(0.14, 1.0, cos(0.38 * p.x + 1.48 * grain + cycle));
        float gold = smoothstep(0.12, 1.0, cos(0.49 * abs(p.x + 1.5) + 2.0 * cycle));
        enamel += vec3(0.23, 0.096, 0.037) * varnish * (0.65 + 1.45 * fibres * fine);
        enamel += vec3(0.18, 0.094, 0.027) * gold * exp(-3.8 * abs(crest - 1.47));
        inlay = mix(inlay * 0.86, vec3(1.0, 0.96, 0.72), gold);
        shine = trim * (0.16 + 0.84 * gold);
    } else if (pattern == 15) {
        // Stagger the hands so that a narrow barrel still shows suit marks.
        float cycle = 6.283185 * fract(phase);
        vec2 pitch = vec2(4.36, 5.46);
        float row = floor((p.y + 0.56) / pitch.y + 0.5);
        vec2 grid = vec2(p.x + 1.76 + 2.18 * row, p.y + 0.56) / pitch;
        vec2 cell = floor(grid + 0.5);
        int cardIndex = int(mod(cell.x + 2.0 * row, 6.0));
        // Alternate the ace of hearts with spades, diamonds and clubs.
        const int suits[6] = int[6](0, 2, 0, 1, 0, 3);
        int suit = suits[cardIndex];
        float foil = 0.5 + 0.5 * cos(0.62 * p.x + 0.92 * p.y - 2.0 * cycle);
        float beat = smoothstep(0.08, 1.0, cos(2.0 * cycle - 0.71 * cell.x));
        float angle = (mod(cell.x, 2.0) - 0.5) * 0.23 + 0.067 * sin(cycle + 1.3 * cell.x);
        vec2 q = (grid - cell) * pitch;
        q = mat2(cos(angle), sin(angle), -sin(angle), cos(angle)) * q;
        vec2 corner = abs(q) - vec2(1.25, 1.78);
        float card = length(max(corner, 0.0)) + min(max(corner.x, corner.y), 0.0) - 0.23;
        float face = 1.0 - smoothstep(-aa, aa, card);
        float ivory = (cardIndex == 2 || suit == 3) ? 1.0 : 0.0;
        vec3 paper = mix(vec3(0.25, 0.037, 0.105), vec3(0.97, 0.86, 0.72), ivory);
        enamel *= 0.68 + 0.25 * foil;
        enamel = mix(enamel, paper * (0.81 + 0.19 * foil), face);
        float pip = masterySuit(q / (suit == 0 ? 0.94 + 0.17 * beat : 0.95), suit);
        float ink = 1.0 - smoothstep(-aa, aa, pip);
        vec3 color = suit < 2 ? vec3(0.87 + 0.13 * beat, 0.045, 0.15) : vec3(0.053, 0.045, 0.096);
        enamel = mix(enamel, color, ink);
        // Aces have opposing corner indices, legible from either side.
        vec2 letter = (q.y < 0.0 ? q : -q) + vec2(0.94, 1.38);
        float legs = max(abs(abs(letter.x) - 0.39 * letter.y - 0.12) - 0.052, abs(letter.y) - 0.29);
        float bar = max(abs(letter.x) - 0.14, abs(letter.y - 0.064) - 0.046);
        float ace = 1.0 - smoothstep(-aa, aa, min(legs, bar));
        enamel = mix(enamel, color, ace * ivory * fine);
        float sheen = smoothstep(0.90, 1.0, foil) * face;
        enamel += vec3(0.21, 0.12, 0.045) * sheen;
        float border = masteryLine(card + 0.073, 0.057, aa);
        float gold = max(masteryLine(pip, 0.054, aa), ace) * (1.0 - ivory);
        // A separate suit ribbon fills the gaps between rows on slender barrels.
        vec2 ribbon = (p + vec2(0.0, 0.56)) / vec2(2.18, pitch.y);
        vec2 mark = vec2(fract(ribbon.x) - 0.5, fract(ribbon.y) - 0.5) * vec2(2.18, pitch.y);
        int smallSuit = int(mod(floor(ribbon.x), 4.0));
        float symbol = masterySuit(mark / 0.43, smallSuit) * 0.43;
        float filigree = 1.0 - smoothstep(-aa, aa, symbol);
        trim = max(max(border, gold), filigree) * (0.55 + 0.45 * foil);
        inlay = mix(inlay, vec3(1.0, 0.99, 0.85), foil * foil);
        shine = max(trim * foil, max(ink * beat * 0.72, 0.45 * sheen));
    } else if (pattern == 16) {
        float seam = mod(p.x - 0.68 * abs(p.y) + 2.0, 4.0) - 2.0;
        enamel = mix(enamel, vec3(0.74, 0.69, 0.59), masteryLine(seam, 1.24, aa));
        enamel *= 1.0 - 0.29 * masteryLine(seam + 0.78, 0.08, aa);
        trim = masteryLine(seam - 1.32, 0.27, aa);
        float impact = smoothstep(-0.31, 1.0, cos(0.52 * p.x + 0.43 * abs(p.y) + 12.56637 * phase));
        float glint = impact * masteryLine(seam - 1.72 + 1.73 * impact, 0.29, aa + 0.24);
        enamel *= 0.87 + 0.18 * impact + 0.28 * glint;
        inlay = mix(inlay, vec3(1.0, 0.77, 0.39), impact * impact);
        shine = max(trim * impact, 0.47 * glint);
    } else if (pattern == 17) {
        // One machined cartridge on the receiver, framed by counter-rotating
        // brass arcs. The tracer passes under it and races towards the muzzle.
        float cycle = 6.283185 * fract(phase);
        vec2 q = p + vec2(2.0, 0.34);
        float r = length(q);
        float y = abs(q.y);
        float shoulder = smoothstep(0.74, 1.12, -q.x);
        float shell = max(abs(q.x - 0.44) - 1.79, y - 0.64 + 0.23 * shoulder);
        float tip = max(length(vec2((q.x + 1.32) * 0.37, q.y)) - 0.39, q.x + 1.40);
        float groove = masteryLine(q.x - 1.86, 0.089, aa);
        float casing = (1.0 - smoothstep(-aa, aa, shell)) * (1.0 - 0.89 * groove);
        float roundTip = 1.0 - smoothstep(-aa, aa, tip);
        float polish = 0.5 + 0.5 * cos(6.2 * q.y + 1.35 * sin(cycle) + 0.43 * q.x);
        vec2 axis = vec2(cos(cycle), sin(cycle));
        float arc = dot(q, axis);
        float counter = dot(q, vec2(axis.x, -axis.y));
        float dial = masteryLine(r - 2.91, 0.085, aa) * smoothstep(0.62, 1.34, abs(arc));
        dial = max(dial, masteryLine(r - 3.22, 0.043, aa) * smoothstep(0.65, 2.62, abs(counter)));
        // Equal angular subdivisions without a polar seam at the centre.
        vec2 ticks = abs(vec2(arc, dot(q, vec2(-axis.y, axis.x))));
        float tooth = min(min(ticks.x, ticks.y), 0.707107 * abs(ticks.x - ticks.y));
        tooth = min(tooth, abs(0.92388 * min(ticks.x, ticks.y) - 0.382683 * max(ticks.x, ticks.y)));
        dial = max(dial, masteryLine(r - 2.60, 0.135, aa) * masteryLine(tooth, 0.055, aa));
        float track = mod(q.y + 0.67 * sin(0.43 * q.x) + 1.65, 3.3) - 1.65;
        float streak = 0.5 + 0.5 * cos(0.47 * q.x + 1.7 * q.y + 2.0 * cycle);
        float outside = smoothstep(3.27, 3.72, r);
        float trail = outside * (0.29 + 0.71 * streak * streak);
        float rail = max(masteryLine(track, 0.10, aa), 0.54 * masteryLine(track - 0.39, 0.039, aa));
        float tracer = mod(q.x + 36.0 * fract(phase) + 2.0, 18.0) - 2.0;
        float path = mod(q.y + 0.13 * q.x + 1.02, 2.04) - 1.02;
        float tail = smoothstep(-0.24, 0.0, tracer) * (1.0 - smoothstep(0.0, 6.5, tracer));
        float burst = masteryLine(path, 0.13 * tail, aa) * tail * outside;
        enamel += vec3(0.94, 0.40, 0.048) * tail * outside * exp(-2.6 * abs(path));
        enamel += vec3(0.26, 0.12, 0.022) * outside * streak * streak;
        enamel += vec3(0.72, 0.32, 0.045) * trail * exp(-2.7 * abs(track));
        enamel += vec3(0.28, 0.12, 0.04) * exp(-2.5 * abs(r - 2.91));
        enamel = mix(enamel, vec3(0.72, 0.36, 0.066), casing);
        enamel = mix(enamel, vec3(0.94, 0.28, 0.065), roundTip);
        float brass = max(burst, max(dial, rail * trail));
        trim = max(brass, polish * (casing + 0.68 * roundTip));
        shine = max(brass, 0.48 * polish * casing);
    } else if (pattern == 18) {
        // Ripples spread across a pool of jade. Grazing light breaks the rings
        // into pearl arcs, with gold glints on the far side of the water.
        float cycle = 6.283185 * fract(phase);
        vec2 q = (p + vec2(1.4, 0.0)) * vec2(0.43, 1.0);
        float r = length(q);
        float reflection = sin(0.71 * p.x + 0.91 * p.y + cycle);
        float ripple = mod(r - 5.8 * fract(phase) + 1.45, 2.9) - 1.45;
        float wave = 0.5 + 0.5 * cos(2.166615 * ripple);
        float light = 0.54 + 0.46 * sin(1.9 * p.y + 0.4 * p.x + 1.8 * reflection - cycle);
        float ringAA = clamp(0.54 * fwidth(r), 0.012, 0.35);
        float crest = masteryLine(ripple, 0.079, ringAA);
        float echo = masteryLine(ripple + 0.34, 0.038, ringAA);
        enamel = mix(enamel, vec3(0.04, 0.57, 0.53), wave * wave * (0.33 + 0.67 * light));
        enamel += vec3(0.05, 0.20, 0.15) * (0.5 + 0.5 * reflection);
        vec2 pond = vec2(mod(q.x + 3.4, 6.8) - 3.4, q.y + 0.79);
        float drop = fract(phase + 0.37 * floor((q.x + 3.4) / 6.8));
        float radius = length(pond) - 2.6 * drop;
        float rings = max(masteryLine(radius, 0.055, aa), masteryLine(radius + 0.22, 0.031, aa));
        enamel += vec3(0.37, 0.72, 0.55) * rings * (1.0 - drop) * smoothstep(0.0, 0.09, drop) * fine;
        float streak = sin(1.73 * p.x + 6.2 * p.y - cycle + 1.8 * reflection);
        float gold = smoothstep(0.63, 1.0, reflection) * smoothstep(0.69, 1.0, streak) * wave;
        float pearl = masteryLine(r, 0.29 + 0.08 * cos(2.0 * cycle), ringAA);
        trim = max(max(pearl, gold), max(crest, 0.66 * echo) * (0.18 + 0.82 * light));
        inlay = mix(inlay, vec3(1.0, 0.76, 0.36), max(pearl, smoothstep(0.45, 0.93, reflection)));
        shine = trim * (0.30 + 0.70 * light);
    } else if (pattern == 19) {
        // One continuous slit through two banks of offset ceramic plates.
        float cycle = 6.283185 * fract(phase);
        float cut = p.y - 0.105 * p.x + 0.16;
        float side = step(0.0, cut);
        float run = p.x + 1.42 * cut + 4.0 * side;
        float plate = mod(run + 3.4, 6.8) - 3.4;
        float seed = masterySeed(vec2(floor((run + 3.4) / 6.8), side));
        float beam = 0.5 + 0.5 * cos(0.44 * p.x + 2.0 * cycle);
        float flash = beam * beam * beam;
        float gap = abs(cut) - 0.19 - 0.31 * seed - 0.14 * flash;
        float bevel = 1.0 - smoothstep(0.0, 0.47, abs(gap));
        enamel = mix(vec3(0.057, 0.078, 0.14), enamel, side);
        enamel *= 0.71 + 0.22 * seed + 0.14 * sweep;
        enamel *= 1.0 - 0.48 * masteryLine(plate, 0.052, aa);
        enamel = mix(vec3(0.11, 0.035, 0.095), enamel, smoothstep(-aa, aa, gap));
        enamel += vec3(0.40, 0.015, 0.044) * (bevel + exp(-2.0 * abs(cut))) * beam;
        float ray = masteryLine(cut, 0.086 + 0.082 * flash, aa);
        float blade = masteryLine(gap, 0.051, aa) * (0.28 + 0.72 * beam);
        float slash = masteryLine(plate + 0.19, 0.047, aa) * exp(-0.29 * abs(gap)) * beam;
        float shards = mod(run * 2.0 + 4.0 * fract(phase), 1.0) - 0.5;
        float spark = masteryLine(shards, 0.096, aa * 2.4) * masteryLine(gap - 1.37 * beam, 0.14, aa);
        float flare = masteryLine(cut, 0.34, aa) * smoothstep(0.82, 1.0, flash);
        trim = max(max(ray, flare), max(blade, max(slash, spark * flash)));
        inlay = mix(inlay, vec3(1.0, 0.93, 0.89), flash * ray);
        shine = max(ray * (0.52 + 0.48 * flash), trim * beam);
    } else if (pattern == 20) {
        float cycle = 6.283185 * fract(phase);
        float water = masteryTide(p, cycle);
        float edgeAA = clamp(0.52 * fwidth(water), aa, 0.42);
        float crest = mod(water + 2.4, 4.8) - 2.4;
        float glint = 0.5 + 0.5 * sin(0.88 * p.x + water + 4.0 * cycle);
        float current = sin(0.65 * p.x - 1.4 * water - cycle);
        float shallows = 0.5 + 0.5 * cos(1.308997 * (water - 0.64) + 0.43 * current);
        enamel = mix(enamel, vec3(0.02, 0.33, 0.82), shallows * shallows);
        enamel = mix(enamel, vec3(0.02, 0.86, 0.90), exp(-1.55 * abs(crest - 0.34)) * (0.68 + 0.32 * glint));

        // Two refracted currents converge into short turquoise filaments below the surface.
        float refraction = sin(1.37 * p.x + 0.83 * water + 3.0 * cycle + current);
        float caustic = abs(sin(2.48 * water + current + 1.26 * refraction) + 0.54 * refraction);
        float light = 1.0 - smoothstep(0.0, 0.23 + edgeAA, caustic);
        enamel += vec3(0.01, 0.28, 0.30) * light * (0.26 + 0.74 * glint) * fine;

        // Silver leaf on the lip and a finer, intermittent line in its wake.
        float fringe = sin(2.1 * p.x + 4.6 * water + 5.0 * cycle + current);
        float lip = masteryLine(crest + 0.065 * fringe, 0.11 + 0.09 * glint, edgeAA);
        float wake = masteryLine(crest - 0.51 - 0.19 * current, 0.055, edgeAA);
        trim = max(lip, wake * (0.42 + 0.58 * glint));
        vec2 spray = vec2(p.x * 1.6, p.y * 2.0);
        float seed = masterySeed(floor(spray));
        float bead = length(fract(spray) - 0.5 + 0.46 * (vec2(seed, fract(seed * 11.3)) - 0.5));
        float foam = (1.0 - smoothstep(0.24, 0.96, abs(crest + 0.36))) * smoothstep(0.25, 0.84, seed);
        trim = max(trim, masteryLine(bead, 0.135 * foam, aa * 1.8) * foam);
        inlay = mix(vec3(0.36, 0.75, 0.94), inlay, 0.32 + 0.68 * glint);
        shine = trim * (0.42 + 0.58 * glint);
    } else if (pattern == 21) {
        // Storm front. Lightning winds through the cloud bank while slanted rain crosses it.
        float cycle = 6.283185 * fract(phase);
        float cloud = sin(0.42 * p.x + 1.13 * p.y + cycle) + 0.55 * cos(0.74 * p.x - 1.7 * p.y + 2.0 * cycle);
        float charge = 0.5 + 0.5 * cos(0.49 * p.x - 2.0 * cycle + 0.4 * cloud);
        enamel = mix(enamel, vec3(0.28, 0.19, 0.61), smoothstep(-1.6, 1.7, cloud) * (0.42 + 0.58 * charge));
        float x = p.x + 0.3 * sin(cycle + p.x * 0.55);
        float jag = abs(fract(x * 0.44 + 0.07 * sin(3.0 * cycle)) - 0.5) - 0.25;
        jag += 0.41 * (abs(fract(x * 1.49 + 0.1 * cos(2.0 * cycle)) - 0.5) - 0.25);
        float path = p.y + 0.84 * sin(0.52 * x + cycle) + 0.38 * sin(1.37 * x) + 1.63 * jag;
        float arc = mod(path + 2.2, 4.4) - 2.2;
        float branch = mod(x + 3.4, 6.8) - 3.4;
        float fork = arc - 0.58 * branch + 0.23 * sin(4.8 * branch);
        float bolts = min(abs(arc), abs(fork) + 0.9 * max(0.0, abs(branch - 1.1) - 1.1));
        float flash = smoothstep(0.25, 0.97, charge);
        float aura = exp(-3.6 * bolts) * (0.17 + 0.83 * flash);
        enamel += vec3(0.26, 0.44, 1.0) * aura;
        vec2 rain = vec2((p.x + 0.42 * p.y) * 1.36, p.y * 0.34 - 6.0 * fract(phase));
        rain.y += masterySeed(vec2(floor(rain.x), 1.0));
        float drop = masteryLine(fract(rain.x) - 0.5, 0.032, aa) * smoothstep(0.62, 0.94, fract(rain.y))
                   * (1.0 - smoothstep(0.94, 1.0, fract(rain.y)));
        enamel += vec3(0.22, 0.32, 0.55) * drop * fine;
        trim = masteryLine(bolts, 0.048 + 0.046 * flash, aa * 1.55) * (0.20 + 0.80 * flash);
        shine = max(trim, 0.64 * aura);
    } else if (pattern == 22) {
        // Overlapping flight feathers. A traveling flex bends the tips around the gold quills.
        float cycle = 6.283185 * fract(phase);
        float wind = sin(0.49 * p.x - 2.0 * cycle + 0.36 * p.y);
        float span = p.y + 0.20 * p.x + 0.35 * wind;
        float row = floor(span / 3.2 + 0.5);
        float y = span - row * 3.2;
        float offset = p.x - 2.4 * row - 0.63 * y + 0.22 * y * y;
        float tip = fract(offset / 5.6);
        float feather = y + 0.27 * sin(3.141593 * tip) + 0.23 * tip * wind;
        float vane = abs(feather) + 1.54 * tip * tip;
        float gleam = 0.5 + 0.5 * cos(0.55 * p.x - 1.72 * y - 2.0 * cycle + row);
        vec3 plumage = mix(vec3(0.09, 0.54, 0.72), vec3(0.93, 0.99, 1.0), 0.65 * tip + 0.35 * gleam);
        float barbs = cos(18.0 * (tip * 2.7 - abs(feather) * 0.64));
        float split = smoothstep(0.63, 1.0, barbs) * smoothstep(0.44, 1.18, vane) * fine;
        plumage *= 0.89 - 0.32 * split + 0.12 * smoothstep(-aa, aa, feather);
        plumage += vec3(0.27, 0.24, 0.16) * smoothstep(0.72, 1.0, gleam);
        enamel = mix(enamel * (0.54 + 0.39 * gleam), plumage, 1.0 - smoothstep(1.18 - aa, 1.18 + aa, vane));
        float slipstream = masteryLine(abs(y - 0.05 * wind) - 1.47, 0.04, aa);
        enamel += vec3(0.19, 0.61, 0.76) * slipstream * gleam * gleam * fine;
        float quill = masteryLine(feather, 0.098 - 0.064 * tip, aa) * (1.0 - smoothstep(0.76, 0.93, tip));
        float edge = masteryLine(vane - 1.29, 0.059, aa) * smoothstep(0.1, 0.53, tip);
        trim = max(quill, edge);
        inlay = mix(vec3(0.78, 0.39, 0.09), inlay, 0.29 + 0.71 * gleam);
        shine = max(trim, 0.45 * smoothstep(0.64, 1.0, tip) * gleam) * (0.38 + 0.62 * gleam);
    } else if (pattern == 23) {
        // An eclipsed sun over a shower of falling cinders. Each track has its own phase.
        float cycle = 6.283185 * fract(phase);
        vec2 sun = p + vec2(1.7, 0.15);
        float radius = length(sun);
        float corona = radius - 1.32;
        float flares = sin(4.0 * sun.x + cycle) * cos(5.0 * sun.y - 2.0 * cycle);
        float cloud = 0.5 + 0.5 * sin(1.2 * p.y - 0.33 * p.x + cycle + sin(0.76 * p.x + cycle));
        enamel += vec3(0.46, 0.035, 0.01) * cloud * cloud;
        enamel += vec3(0.93, 0.22, 0.035) * exp(-(1.48 + 0.68 * flares) * abs(corona));
        float track = (p.x + 0.62 * p.y) / 1.66;
        float seed = masterySeed(vec2(floor(track), 4.0));
        float dx = abs(fract(track) - 0.5 + 0.46 * (seed - 0.5));
        float trail = fract(phase * (2.0 + floor(seed * 3.0)) - p.y / 8.0 + 3.7 * seed);
        float heat = (1.0 - smoothstep(0.0, 0.56, trail)) * smoothstep(0.0, 0.022, trail);
        float head = length(vec2(1.66 * dx, 8.0 * (trail - 0.027)));
        float ember = max(masteryLine(dx, 0.018 + 0.057 * heat, aa * 0.62) * heat,
                          masteryLine(head, 0.12, aa) * smoothstep(0.0, 0.012, trail));
        enamel += vec3(0.90, 0.27, 0.04) * exp(-9.0 * dx) * heat;
        enamel = mix(vec3(0.075, 0.041, 0.093), enamel, smoothstep(-0.18, 0.02, corona));
        float ring = masteryLine(corona, 0.09 + 0.046 * flares, aa);
        ring = max(ring, masteryLine(corona - 0.37, 0.04, aa) * smoothstep(-0.64, 0.35, flares));
        trim = max(ring, ember * smoothstep(0.0, 0.24, corona));
        inlay = mix(vec3(1.0, 0.34, 0.07), inlay, max(ring, heat * heat));
        shine = max(trim, 0.55 * exp(-4.0 * abs(corona)));
    } else if (pattern == 24) {
        // A moving ECG trace, with a bright leading edge and a fading phosphor trail.
        vec2 q = vec2(p.x - 0.13 * p.y, p.y + 0.075 * p.x);
        float row = floor(q.y / 3.8 + 0.5);
        float y = q.y - row * 3.8;
        float beat = fract((q.x + 3.4 * row) / 9.0 - phase + 0.5);
        float x = (beat - 0.5) * 9.0;
        float pulse = 1.39 * max(0.0, 1.0 - abs(x) * 2.35)
                    - 0.79 * max(0.0, 1.0 - abs(x - 0.56) * 3.0)
                    + 0.29 * max(0.0, 1.0 - abs(x + 1.05) * 2.3)
                    + 0.36 * max(0.0, 1.0 - abs(x - 1.58) * 1.58);
        float trace = y + pulse;
        float beam = smoothstep(-3.9, 0.6, x) * (1.0 - smoothstep(0.84, 3.2, x));
        vec2 grid = abs(fract(q / 0.95 + 0.5) - 0.5);
        float wire = masteryLine(min(grid.x, grid.y), 0.026, aa);
        enamel *= 0.52 + 0.32 * wire * fine + 0.4 * beam;
        enamel += vec3(0.0, 0.83, 0.42) * exp(-3.7 * abs(trace)) * (0.25 + 0.75 * beam);
        float edgeAA = clamp(0.54 * fwidth(trace), aa, 0.36);
        trim = masteryLine(trace, 0.074 + 0.027 * beam, edgeAA) * (0.32 + 0.68 * beam);
        vec2 cross = abs(vec2(mod(q.x + 3.8, 7.6) - 3.8, abs(y) - 1.9));
        float marker = max(min(cross.x, cross.y) - 0.069, max(cross.x, cross.y) - 0.29);
        trim = max(trim, (1.0 - smoothstep(-aa, aa, marker)) * (0.37 + 0.63 * beam));
        shine = trim * (0.24 + 0.76 * beam);
    } else if (pattern == 25) {
        // Jade Circuit. Staggered ceramic armour with a trace recessed into each chamfer.
        float cycle = 6.283185 * fract(phase);
        float span = p.y + 0.14 * p.x;
        float row = floor(span / 1.86);
        float y = mod(span, 1.86) - 0.93;
        float run = p.x - 0.45 * span + 2.74 * row;
        float x = mod(run, 6.4) - 3.2;
        float seed = masterySeed(vec2(floor(run / 6.4), row));
        float bevel = max(abs(y) - 0.91, max(abs(x) - 3.18, (abs(x) + abs(y) - 3.55) * 0.71));
        float route = y - 0.1 + clamp(abs(x) - 1.63, 0.0, 0.49);
        float end = abs(x) - 2.47;
        float socket = length(vec2(end, route));
        float travel = 0.61 * p.x + 1.81 * row - 2.0 * cycle;
        float pulse = smoothstep(-0.46, 1.0, cos(travel));
        float flare = pow(pulse, 5.0);
        float finish = 0.5 + 0.5 * cos(0.72 * x - 1.8 * y - cycle + seed * 5.1);
        float edge = masteryLine(bevel + 0.13, 0.035, aa);
        float foil = masteryLine(route - 0.32, 0.036, aa) * (1.0 - smoothstep(1.73, 2.19, abs(x)));
        float rail = masteryLine(route, 0.086, aa) * (1.0 - smoothstep(-0.24, -0.14, end));
        float collar = masteryLine(socket - 0.176, 0.046, aa);
        float contact = masteryLine(socket, 0.082, aa);
        vec3 jade = mix(vec3(0.0, 0.39, 0.34), vec3(0.10, 1.0, 0.57), pulse);
        enamel *= 0.59 + 0.77 * seed + 0.71 * finish;
        enamel += vec3(0.03, 0.24, 0.19) * (0.28 + 0.72 * finish) * (0.93 - y);
        enamel = mix(enamel, vec3(0.008, 0.043, 0.068), smoothstep(-0.085 - aa, -0.085 + aa, bevel));
        enamel += jade * (0.25 * edge * finish + (0.25 + 0.61 * pulse) * exp(-5.4 * abs(route))) * (1.0 - smoothstep(-0.43, 0.25, end));
        enamel = mix(enamel, jade, max(rail, max(foil * finish, collar)));
        trim = max(max(contact * pulse, foil * flare), rail * flare);
        shine = max(trim, (rail + 0.62 * collar) * (0.26 + 0.64 * pulse));
    } else if (pattern == 26) {
        // Polished agate. The strata stay put as a band of light crosses the suspended gold.
        float cycle = 6.283185 * fract(phase);
        float fold = p.y + 0.24 * p.x + 0.66 * sin(0.63 * p.x + 0.47 * p.y);
        fold += 0.39 * sin(1.43 * fold + 0.65 * p.x) + 0.16 * sin(3.1 * fold - 0.93 * p.x);
        float grain = 0.5 + 0.5 * cos(1.64 * fold + 0.64 * sin(0.56 * p.x));
        float polish = 0.5 + 0.5 * cos(0.49 * p.x - cycle + 1.86 * fold);
        float flash = smoothstep(0.38, 1.0, cos(0.91 * p.x - 2.0 * cycle + 0.38 * fold));
        float band = mod(fold + 2.4, 4.8) - 2.4;
        float seamAA = clamp(0.53 * fwidth(fold), 0.013, 0.46);
        float deep = smoothstep(0.12, 0.86, grain);
        enamel = mix(enamel * (0.51 + 0.48 * polish), vec3(0.73, 0.12, 0.055), deep);
        enamel = mix(enamel, vec3(1.0, 0.45, 0.085), grain * grain * (0.36 + 0.64 * polish));
        float layers = 0.5 + 0.5 * cos(9.16 * fold + 1.8 * grain);
        enamel *= 0.80 + 0.2 * layers * fine;
        float vein = masteryLine(band, 0.081 + 0.12 * polish, seamAA);
        float thread = masteryLine(band - 0.43, 0.041, seamAA);
        float split = masteryLine(band + 0.44 + 0.34 * sin(0.74 * p.x + fold), 0.057, seamAA);
        float gold = max(vein, max(thread * polish, split * deep));
        enamel += vec3(0.76, 0.31, 0.041) * exp(-2.4 * abs(band)) * (0.36 + 0.64 * flash);
        enamel = mix(enamel, vec3(1.0, 0.59, 0.13), gold);
        trim = max(gold * (0.24 + 0.76 * flash), smoothstep(0.93, 1.0, layers) * polish * flash * grain);
        shine = max(trim, vein * (0.25 + 0.44 * polish));
    } else if (pattern == 27) {
        // Refracted light on blue black enamel. Two moving wave fronts form bright caustic knots.
        float cycle = 6.283185 * fract(phase);
        vec2 q = vec2(0.82 * p.x + 0.32 * p.y, 1.23 * p.y - 0.23 * p.x);
        vec2 swell = sin(q.yx * vec2(0.81, 0.75) + vec2(cycle, -cycle) + 0.43 * sin(q));
        q += 0.73 * swell + 0.31 * cos(1.18 * q - 1.44 * swell + 2.0 * cycle);
        vec2 wave = sin(q + vec2(0.29, -0.34) * sin(cycle));
        vec2 bend = cos(q.yx + 0.56 * wave - 0.81 * swell);
        float lens = wave.x * wave.y + 0.42 * dot(wave, bend);
        float edgeAA = clamp(0.53 * fwidth(lens), 0.014, 0.38);
        float beam = 0.5 + 0.5 * cos(0.48 * p.x - 0.81 * p.y + 2.0 * cycle + bend.x);
        float line = masteryLine(lens, 0.052 + 0.053 * beam, edgeAA);
        float echo = masteryLine(lens + 0.27, 0.023, edgeAA);
        float bloom = exp(-3.98 * abs(lens));
        float focus = smoothstep(0.22, 0.96, beam) * (0.53 + 0.47 * bend.y);
        vec3 pool = mix(vec3(0.21, 0.096, 0.59), vec3(0.0, 0.53, 0.72), 0.5 + 0.5 * swell.y);
        enamel += pool * (0.28 + 0.48 * beam) * (0.43 + 0.57 * bend.x);
        enamel += vec3(0.03, 0.73, 0.79) * bloom * (0.44 + 0.65 * beam);
        enamel += vec3(0.21, 0.32, 0.82) * echo * focus * fine;
        vec2 bubbles = p / vec2(1.13, 0.92) + vec2(0.22 * swell.x, 4.0 * fract(phase));
        float seed = masterySeed(vec2(floor(bubbles.x), mod(floor(bubbles.y), 4.0)));
        vec2 fleck = fract(bubbles) - 0.5 + (vec2(seed, fract(seed * 6.7)) - 0.5) * 0.58;
        float foam = masteryLine(length(fleck), 0.078, aa) * smoothstep(0.53, 0.94, seed);
        trim = max(foam, line * (0.16 + 0.31 * beam + 0.53 * focus));
        shine = max(trim, bloom * (0.21 + 0.55 * focus));
    } else if (pattern == 28) {
        // A butterfly wing at macro scale. Light diffracts along each cell of the wing membrane.
        float cycle = 6.283185 * fract(phase);
        float span = p.y + 0.18 * p.x + 0.65 * sin(p.x * 0.49 + p.y * 0.35);
        float row = floor(span / 3.46);
        float y = fract(span / 3.46);
        float branch = p.x + 1.39 * row - 1.83 * y - 0.77 * y * y;
        float column = floor(branch / 2.38);
        float x = fract(branch / 2.38) - 0.5;
        float seed = masterySeed(vec2(column, row));
        float rim = min((0.5 - abs(x)) * 1.94, min(y, 1.0 - y) * 3.46);
        float cell = min(rim, (1.0 - 4.0 * x * x) * 0.68 + (0.71 - abs(y - 0.5)) * 1.22 - 0.39);
        float grain = 0.5 + 0.5 * cos(14.1 * x + 3.82 * y + seed);
        float angle = 0.49 * p.x + 1.64 * y + 1.81 * x * x + 0.84 * seed - cycle;
        float blue = 0.5 + 0.5 * cos(angle);
        float flash = smoothstep(0.32, 1.0, cos(1.39 * row + 0.57 * p.x + 2.2 * x - 2.0 * cycle));
        vec3 foil = mix(vec3(0.65, 0.079, 0.58), vec3(0.22, 0.24, 0.98), smoothstep(0.0, 0.69, blue));
        foil = mix(foil, vec3(0.054, 0.93, 0.95), smoothstep(0.53, 1.0, blue));
        float wing = smoothstep(0.054 - aa, 0.18 + aa, cell);
        float silk = 0.52 + 0.35 * y + 0.13 * seed;
        enamel = mix(enamel * 0.47, foil * silk * (0.75 + 0.23 * grain * fine + 0.38 * flash), wing);
        float vein = masteryLine(cell - 0.15, 0.038, aa) * (0.22 + 0.78 * flash);
        float spot = length(vec2(x * 2.38, (y - 0.76) * 3.46));
        float ring = 0.25 + 0.16 * seed;
        float eye = masteryLine(spot - ring, 0.059, aa) * step(0.62, seed);
        float pupil = step(0.62, seed) * (1.0 - smoothstep(ring - aa, ring + aa, spot));
        enamel *= 1.0 - 0.89 * pupil;
        float streak = masteryLine(x + 0.19 - 0.24 * y, 0.028, 0.48 * aa) * flash * wing;
        trim = max(max(vein, streak * 0.59) * (1.0 - pupil), eye * (0.49 + 0.51 * flash));
        shine = max(trim, wing * flash * (1.0 - pupil) * (0.18 + 0.45 * blue));
    } else if (pattern == 29) {
        // Obsidian blades. Long lacquer strokes split into bright splinters as the edge passes.
        float cycle = 6.283185 * fract(phase);
        float run = p.x - 0.52 * p.y;
        float cut = p.y + 0.49 * p.x + 0.18 * sin(0.67 * run);
        float row = floor(cut / 2.82 + 0.5);
        float y = cut - 2.82 * row;
        float seed = masterySeed(vec2(row, 9.4));
        float x = mod(run + 11.6 * seed, 12.9);
        float tip = x / 12.9;
        float slope = y + 0.43 - 0.96 * tip * tip;
        float sweepLight = 0.5 + 0.5 * cos(0.54 * run + 3.4 * seed + 2.0 * cycle);
        float taper = smoothstep(0.0, 0.13, tip) * (1.0 - smoothstep(0.59, 1.0, tip));
        float streak = 0.5 + 0.5 * sin(18.0 * slope + 1.42 * sin(5.9 * slope - 0.78 * run));
        float edge = slope + 0.084 * taper * streak;
        float bevel = 1.0 - smoothstep(0.0, 0.74 * taper + 0.01, abs(edge + 0.33 * taper));
        float black = smoothstep(-aa, aa, edge) * taper * (1.0 - smoothstep(0.52, 1.39, y));
        float heat = exp(-4.1 * abs(edge)) * taper;
        enamel *= 0.82 + 0.57 * seed + 0.34 * sweepLight;
        enamel += vec3(0.81, 0.008, 0.064) * bevel * (0.62 + 0.38 * streak * fine) * taper;
        enamel = mix(enamel, vec3(0.039, 0.027, 0.08), 0.82 * black);
        enamel += vec3(1.0, 0.048, 0.034) * heat * (0.32 + 0.96 * sweepLight);
        float blade = masteryLine(edge, 0.12 * taper, clamp(0.51 * fwidth(edge), aa, 0.32)) * taper;
        float shard = masteryLine(slope - 0.47 * taper, 0.064, aa) * taper * sweepLight;
        float split = masteryLine(slope + 0.62 * taper, 0.051, aa) * taper * sweepLight;
        enamel += vec3(0.77, 0.035, 0.066) * exp(-6.8 * abs(slope - 0.47 * taper)) * taper;
        float spark = mod(run - 2.7 * row + 24.0 * fract(phase), 6.0) - 3.0;
        float fleck = masteryLine(y - 0.88 + 0.11 * spark, 0.072, aa) * (1.0 - smoothstep(0.0, 0.78, abs(spark)));
        trim = max(fleck, max(max(shard, split), blade * (0.53 + 0.47 * sweepLight)));
        inlay = mix(vec3(1.0, 0.11, 0.14), inlay, max(fleck, pow(sweepLight, 2.0)));
        shine = max(trim, heat * sweepLight);
    } else {
        vec2 tile = floor(p / 1.4);
        float seed = masterySeed(tile);
        vec2 q = fract(p / 1.4) - 0.5 + 0.56 * (vec2(seed, masterySeed(tile + 4.0)) - 0.5);
        float d = length(q);
        float echo = cos(0.62 * length(p + vec2(1.4, 0.0)) - 6.283185 * phase);
        float pulse = smoothstep(-0.28, 1.0, echo + 0.38 * sin(seed * 6.283185 + phase * 12.56637));
        enamel *= 0.62 + 0.39 * seed;
        enamel += vec3(0.0, 0.63, 0.48) * (exp(-d * 8.0) + 0.13) * pulse;
        float star = d + 2.3 * min(abs(q.x), abs(q.y));
        float spark = masteryLine(star, 0.23 * pulse, aa * 1.3) * pulse * step(0.68, seed);
        trim = max(spark, masteryLine(d, 0.04 + 0.047 * pulse, aa / 1.4) * step(0.35, seed));
        shine = trim * (0.18 + 0.82 * pulse);
    }
    vec3 paint = mix(enamel, inlay, clamp(trim * fine, 0.0, 1.0));
    float visible = 1.0 - smoothstep(0.48, 1.65, pixel);
    return vec4(mix(p0.rgb, paint, visible), shine * fine);
}
