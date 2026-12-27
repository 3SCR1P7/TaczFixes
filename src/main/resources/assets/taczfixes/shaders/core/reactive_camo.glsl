// Projected finishes share a single clock with their floating ornaments.
#define TACZFIXES_REACTIVE_FINISH
uniform vec3 FinishActions; // normalized time since kill, reload and inspect
const float rfTau = 6.2831853;

vec3 rfEnvelope() {
    return smoothstep(vec3(0.0), vec3(0.06, 0.22, 0.28), FinishActions)
         * (1.0 - smoothstep(vec3(0.21, 0.62, 0.66), vec3(1.0), FinishActions));
}

float rfLine(float d, float w, float aa) {
    return 1.0 - smoothstep(w - aa, w + aa, abs(d));
}

float rfHash(vec2 p) {
    vec3 v = fract(p.xyx * vec3(0.1031, 0.1030, 0.0973));
    v += dot(v, v.yzx + 33.33);
    return fract((v.x + v.y) * v.z);
}

float rfMist(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f *= f * (3.0 - 2.0 * f);
    return mix(mix(rfHash(i), rfHash(i + vec2(1, 0)), f.x),
               mix(rfHash(i + vec2(0, 1)), rfHash(i + 1.0), f.x), f.y);
}

mat2 rfTurn(float angle) {
    float c = cos(angle), s = sin(angle);
    return mat2(c, s, -s, c);
}

float rfStar(vec2 p) {
    vec2 q = abs(p);
    return length(q) + 5.0 * min(q.x, q.y);
}

float rfBox(vec2 p, vec2 size) {
    vec2 d = abs(p) - size;
    return max(d.x, d.y);
}

// This mask is read only by the full gun shader, after camo dispatch.
#define TACZFIXES_CRYSTAL_INLAY
float rfAlloy = 0.0;

// Dimensional Fracture. A single nested pair of glass cells is cut into
// oblique sections. Their coordinates stay attached as the sections slide apart.
float rfOpening(float phase, vec3 fx) {
    float slide = smoothstep(0.24, 0.46, phase) * (1.0 - smoothstep(0.51, 0.83, phase));
    return max(fx.x, slide * (0.74 + 0.26 * fx.z) * (1.0 - fx.y));
}

// Reflection of a soft strip light between dark studio flags. A much thinner
// cold highlight travels across the bevel independently of the broad reflection.
vec3 rfTitanium(float h) {
    float band = 0.5 + 0.5 * cos(h);
    float light = smoothstep(0.21, 0.78, band);
    vec3 steel = mix(vec3(0.11, 0.17, 0.30), vec3(0.72, 0.84, 0.93), light);
    return steel + vec3(0.32, 0.28, 0.24) * smoothstep(0.88, 1.0, band);
}

// Each triangular facet reflects a different part of the same sky. The long
// cuts continue over the stock, mag and barrel without stamping little emblems.
vec3 rfSapphire(vec2 p, float t, float aa, float opening) {
    vec2 cut = vec2(0.133 * p.x + 0.32 * p.y, 0.076 * p.x - 0.38 * p.y);
    vec2 tile = floor(cut);
    float seed = rfHash(tile);
    vec2 local = fract(cut);
    if (seed > 0.5) local.x = 1.0 - local.x;
    float plane = step(local.x, local.y);
    float slope = max(local.x, local.y);
    float fold = abs(local.x - local.y);
    float edge = min(fold, min(min(local.x, local.y), 1.0 - slope));
    float ray = seed * rfTau + 1.35 * slope + 2.23 * plane + t;
    float angle = 0.5 + 0.5 * cos(ray);
    vec3 stone = mix(vec3(0.022, 0.040, 0.126), vec3(0.028, 0.216, 0.71), angle * angle);
    stone += mix(vec3(0.14, 0.035, 0.32), vec3(0.015, 0.32, 0.55), seed) * (1.0 - fold) * angle;
    float facet = smoothstep(0.89, 1.0, angle) * exp(-5.0 * fold);
    float hairline = rfLine(edge, 0.007, aa * 0.36);
    return stone * (0.56 + 0.6 * slope) + vec3(0.19, 0.77, 1.0) * (facet + hairline * angle * (0.23 + 0.39 * opening));
}

// Intersect the viewing ray with a cube in its own frame. The two largest
// coordinates give the distance to the nearest edge of the visible face.
vec4 rfCrystalCell(vec3 origin, vec3 direction, float t, float aa, float inner) {
    vec3 a = (-1.0 - origin) / direction;
    vec3 b = ( 1.0 - origin) / direction;
    vec3 lo = min(a, b), hi = max(a, b);
    float entry = max(max(lo.x, lo.y), lo.z);
    float exit = min(min(hi.x, hi.y), hi.z);
    float cover = smoothstep(-3.0 * aa, 3.0 * aa, exit - entry);
    if (cover <= 0.0) return vec4(0.0);
    vec3 h = origin + direction * entry;
    vec3 inset = 1.0 - abs(h);
    float edge = inset.x + inset.y + inset.z - max(max(inset.x, inset.y), inset.z);
    float face = abs(h.y) > 0.9999 ? 2.0 : (abs(h.x) > 0.9999 ? 1.0 : 0.0);
    float facing = dot(h, vec3(0.93, -0.73, 0.42)) + 1.84 * face;
    float reflection = 0.5 + 0.5 * sin(facing + t);
    float stripe = rfLine(sin(facing + 0.45 * sin(t)), 0.083, 0.06);
    float fresnel = exp(-4.35 * max(0.0, edge));
    vec3 deep = mix(vec3(0.021, 0.050, 0.22), vec3(0.011, 0.39, 0.84), reflection);
    vec3 faceColor = deep * (0.42 + 0.46 * fresnel + 0.37 * inner);
    faceColor += vec3(0.09, 0.40, 0.73) * (0.47 * stripe + 0.73 * fresnel);
    float rim = rfLine(edge, 0.022, aa * 1.34);
    float insetRim = rfLine(edge - 0.112, 0.010, aa) * (1.0 - smoothstep(0.036, 0.13, aa));
    vec3 silver = rfTitanium(2.0 * facing + 2.0 * t);
    faceColor += silver * (rim * 0.88 + insetRim * 0.36);
    return vec4(faceColor, cover);
}

// Project the four body diagonals to connect the corresponding eight corners
// of both cells. The negative half of each diagonal connects the opposite corner.
float rfStrut(vec2 q, vec2 corner, float ratio, float aa) {
    float len = max(length(corner), 0.001);
    vec2 dir = corner / len;
    float along = abs(dot(q, dir));
    float across = abs(dot(q, vec2(-dir.y, dir.x)));
    float ends = max(ratio * len - along, along - len);
    return 1.0 - smoothstep(0.011 - aa, 0.011 + aa, max(across, ends));
}

vec4 rfHypercube(vec2 p, float t, float aa, float opening, float inspect) {
    vec2 q = rfTurn(-0.26 + 0.26 * sin(t) + 0.47 * inspect) * p;
    float yaw = 0.73 + 0.31 * sin(t * 2.0) + 0.18 * inspect;
    float pitch = 0.42 + 0.16 * cos(t + 0.8) + 0.13 * opening;
    float cy = cos(yaw), sy = sin(yaw), cx = cos(pitch), sx = sin(pitch);
    mat3 basis = mat3(cy, sy * sx, sy * cx, 0.0, cx, -sx, -sy, cy * sx, cy * cx);
    vec3 origin = vec3(q, 0.0) * basis;
    vec3 direction = vec3(0.0, 0.0, 1.0) * basis;
    float ratio = 0.43 + 0.066 * sin(t * 2.0) + 0.096 * inspect;
    vec4 outer = rfCrystalCell(origin, direction, t, aa, 0.0);
    if (outer.a <= 0.0) return outer;
    vec4 core = rfCrystalCell(origin / ratio, direction, -t, aa / ratio, 1.0);
    vec2 x = basis[0].xy, y = basis[1].xy, z = basis[2].xy;
    float struts = max(max(rfStrut(q, x + y + z, ratio, aa), rfStrut(q, x + y - z, ratio, aa)),
                       max(rfStrut(q, x - y + z, ratio, aa), rfStrut(q, x - y - z, ratio, aa)));
    outer.rgb += vec3(0.19, 0.60, 0.76) * struts;
    outer.rgb = mix(outer.rgb, core.rgb + vec3(0.025, 0.09, 0.21), core.a * 0.90);
    return outer;
}

float rfStars(vec2 p, float phase, float aa) {
    vec2 tile = floor(p);
    float seed = rfHash(tile);
    vec2 pos = fract(p) - 0.5 + 0.57 * (vec2(seed, fract(seed * 87.12)) - 0.5);
    float twinkle = 0.68 + 0.32 * sin(phase + rfTau * seed);
    float core = rfLine(length(pos), 0.021 + 0.04 * seed, aa);
    float spark = rfLine(rfStar(pos), 0.22 * twinkle, aa * 1.5) * smoothstep(0.79, 0.96, seed);
    return max(core, spark) * twinkle;
}

vec4 rfGalaxy(vec2 p, float time, vec3 fx, float aa, float fine, vec3 ink) {
    vec2 q = p * vec2(0.18, 0.35);
    float swirl = sin(q.x * 1.8 + time) + 0.51 * sin(q.x * 4.3 + q.y - time);
    q.y += 0.65 * swirl + 0.43 * cos(q.x + time) + 0.52 * fx.z;
    q.x += 0.18 * sin(q.y * 2.4 - time) + 0.75 * fx.y;
    vec2 drift = vec2(cos(time), sin(time));
    float nebula = rfMist(q + 0.36 * drift) * 0.56 + rfMist(q * 2.71 - drift * 0.45) * 0.29
                 + rfMist(q * 6.8 + drift) * 0.15;
    float cloud = smoothstep(0.29, 0.76, nebula);
    float veil = exp(-12.0 * abs(nebula - 0.63));
    float hue = 0.5 + 0.5 * sin(1.39 * q.x - 1.1 * q.y + time);
    vec3 dust = mix(vec3(0.025, 0.46, 0.98), vec3(0.74, 0.12, 0.88), hue);
    dust = mix(dust, vec3(1.0, 0.48, 0.27), smoothstep(0.59, 0.79, nebula) * hue);
    vec3 color = mix(ink, dust, cloud * 0.87) + vec3(0.11, 0.27, 0.36) * veil;
    color += vec3(0.0, 0.52, 0.46) * (1.0 - hue) * veil;
    float stars = rfStars(p * 0.91, time * 4.0, aa) + 0.68 * rfStars(p * 2.24 + 17.4, -time * 7.0, aa * 2.24);
    float cometTime = fract(3.0 * time / rfTau + 0.1);
    vec2 comet = vec2(mod(p.x + 34.0 * cometTime, 24.0) - 12.0, p.y + 0.34 * p.x);
    comet.y = mod(comet.y + 2.85, 5.7) - 2.85;
    float passing = smoothstep(0.0, 0.08, cometTime) * (1.0 - smoothstep(0.57, 0.67, cometTime));
    float trail = exp(-0.40 * abs(comet.x)) * smoothstep(-0.2, 0.0, comet.x) * passing;
    float meteor = max(trail * rfLine(comet.y, 0.072, aa), rfLine(rfStar(comet), 0.55, aa) * passing);
    color += vec3(0.22, 0.36, 0.90) * trail * exp(-5.0 * abs(comet.y));
    float nova = exp(-2.0 * abs(length((p + vec2(2, 0)) * vec2(0.6, 1)) - 13.0 * FinishActions.x)) * fx.x;
    color += vec3(0.56, 0.28, 0.95) * nova + vec3(0.26, 0.13, 0.41) * fx.z * cloud;
    color += vec3(0.18, 0.08, 0.34) * fx.y * exp(-0.4 * abs(p.x + 30.0 * FinishActions.y - 8.0));
    color += vec3(0.86, 0.94, 1.0) * (stars * fine * (1.0 + fx.z + fx.x) + meteor * 1.45);
    return vec4(color, stars * fine + meteor + nova + 0.18 * cloud);
}

// Silver armour is cut from the same panel on both ends. A dark gasket,
// a bright bevel and an inset hairline keep the edge legible as the light moves.
vec3 rfInlay(vec3 glass, vec2 p, float edge, float t, float aa, float fine) {
    if (edge < -0.24 - aa) return glass;
    float reflection = dot(p, vec2(0.39, 1.72)) + t;
    float plane = step(0.0, sin(p.x * 0.73 - p.y * 1.8));
    vec3 silver = rfTitanium(reflection + plane * 0.59);
    silver = mix(vec3(0.36, 0.47, 0.62), silver, 0.67) + vec3(0.13, 0.15, 0.17);
    silver += vec3(0.22, 0.23, 0.23) * rfLine(edge - 0.052, 0.062, aa);
    silver *= 1.0 - 0.53 * rfLine(edge - 0.22, 0.022, aa) * fine;
    float gasket = smoothstep(-0.24 - aa, -0.24 + aa, edge);
    vec3 plate = mix(glass, vec3(0.012, 0.026, 0.069), gasket);
    return mix(plate, silver, smoothstep(-aa, aa, edge));
}

vec4 rfFracture(vec2 p, float time, vec3 fx, float aa, float fine, vec3 ink) {
    float phase = fract(2.0 * time / rfTau + 0.03);
    float opening = rfOpening(phase, fx);
    float center = -5.85 + 2.15 * sin(time) + 0.92 * sin(2.0 * time) + 1.25 * fx.y;
    vec2 q = p - vec2(center, -0.94 + 0.26 * sin(2.0 * time));
    // Translate along and across the cut separately, so that every section
    // keeps precisely the same part of the object as the gap opens and closes.
    float skew = q.x + 0.61 * q.y;
    float span = abs(skew);
    float reach = 1.34 + 1.82 * opening;
    float section = sign(skew) * (span < reach ? 0.5 : 1.5);
    float slide = -0.51 * sin(section * 3.14159265) * opening;
    vec2 local = q - vec2(section * 1.82 * opening - 0.61 * slide, slide);
    float gap = min(abs(span - reach), span) - 0.91 * opening;
    float light = 2.0 * time + dot(local, vec2(0.71, 1.32));
    vec2 body = p + vec2(5.72, 1.24);
    float axis = body.x + 0.72 * body.y;
    float depth = abs(axis);
    float y = axis < 0.0 ? -body.y : body.y;
    float sweep = 0.5 + 0.5 * cos(0.57 * body.x + 2.0 * time + rfTau * FinishActions.y);
    float flare = pow(sweep, 7.0);
    vec3 facets = rfSapphire(p + (local - q) * 0.56, time, aa, opening);
    vec3 color = mix(ink * 0.64, facets, 0.84);
    float horizon = abs(body.y + 0.12 * body.x - 0.18);
    color += vec3(0.025, 0.22, 0.54) * exp(-1.6 * horizon) * (0.31 + flare);
    float glow = 0.0;
    float radius = 1.46 + 0.19 * fx.z;
    if (dot(local, local) < 3.4 * radius * radius) {
        vec4 cell = rfHypercube(local / radius, time, aa / radius, opening, fx.z);
        color = mix(color, cell.rgb, cell.a);
        glow += cell.a * cell.g * 0.71;
    }
    float separation = smoothstep(0.0, 0.065, opening);
    float seam = rfLine(gap, 0.052, aa) * separation;
    float rift = exp(-2.1 * abs(gap)) * separation;
    float split = (1.0 - smoothstep(-aa, aa, gap)) * separation;
    vec3 inside = vec3(0.009, 0.013, 0.060) + vec3(0.08, 0.045, 0.50) * rift;
    color = mix(color, inside, split);
    color += vec3(0.07, 0.61, 1.0) * (seam + 0.48 * rift) + vec3(0.35, 0.30, 0.42) * seam * sin(light);
    glow = glow * (1.0 - split) + seam + 0.38 * rift;

    // A second, refracted edge slides below the glass. The flash runs along the cut.
    float prism = rfLine(gap + 0.31 * opening, 0.026, aa) * opening * fine;
    float flash = 0.5 + 0.5 * cos(q.y * 1.54 - time * 12.0 + 1.8 * skew);
    flash *= flash;
    flash *= flash * (0.54 + 0.52 * fx.z + 0.72 * fx.x);
    color += vec3(0.32, 0.23, 1.0) * prism + vec3(0.84, 0.96, 1.0) * flash * (seam + 0.58 * prism);
    glow += 0.42 * prism + flash * seam;

    // On a kill the pulse escapes the core. Reload sends it back down the same facets.
    float distanceToCut = span + 0.46 * abs(q.y);
    float wave = 0.0;
    if (fx.x > 0.0 || fx.y > 0.0) {
        float outward = distanceToCut - 23.0 * FinishActions.x;
        float inward = distanceToCut - 20.0 * (1.0 - smoothstep(0.0, 0.58, FinishActions.y));
        wave = fx.x * (rfLine(outward, 0.085, aa) + 0.48 * exp(-1.62 * abs(outward + 0.44)));
        wave += fx.y * (rfLine(inward, 0.06, aa) + 0.42 * exp(-1.84 * abs(inward - 0.38)))
              * (1.0 - smoothstep(0.55, 0.63, FinishActions.y));
    }
    float lock = rfLine(phase - 0.807, 0.012, 0.040) * (1.0 - max(fx.x, fx.y));
    lock += fx.y * rfLine(FinishActions.y - 0.57, 0.022, 0.095);
    float spark = lock * exp(-0.45 * abs(q.y)) * (rfLine(skew, 0.058, aa) + 0.58 * exp(-3.4 * span));
    color += vec3(0.23, 0.74, 1.0) * wave + vec3(0.86, 0.96, 1.0) * spark;
    glow += wave + spark;

    // Two swept blades frame the mechanism. The second edge turns back
    // underneath the first, forming a narrow channel for the moving blue light.
    float ledge = y + 0.066 * depth;
    float nose = 0.43 * (depth - 5.4) + 0.12 * opening;
    float longEdge = min(ledge - 0.19, min(1.35 - ledge, nose + 0.96 * ledge));
    float shortEdge = min(-ledge - 0.88, min(2.66 + ledge, 0.35 * (depth - 9.4) - 0.68 * ledge));
    // Chamfer the ends toward the core, with the far part of the stock in shadow.
    float border = min(max(longEdge, shortEdge), depth - 3.72);
    float wing = ledge + 0.09 * (depth - 8.0);
    float spine = min(0.27 - abs(wing + 1.32), min(depth - 4.35 + 0.84 * wing, 11.7 - depth - wing));
    border = max(border, spine);
    float keyway = abs(depth + 0.81 * y - 11.38) - 0.12;
    border = min(border, keyway);
    float window = smoothstep(3.0, 4.7, depth);
    float lip = rfLine(ledge + 0.13, 0.054, aa) * window;
    float channel = rfLine(ledge + 0.46, 0.28, aa) * window;
    color = mix(color, vec3(0.017, 0.051, 0.15), channel * 0.79);
    color = rfInlay(color, vec2(depth, y), border, 2.0 * time, aa, fine);
    float ticks = rfLine(fract((depth + 1.31 * y) * 2.6) - 0.5, 0.13, aa * 2.6);
    ticks *= fine * rfLine(ledge + 0.46, 0.13, aa)
           * smoothstep(6.3, 6.6, depth) * (1.0 - smoothstep(8.7, 9.0, depth));
    color += vec3(0.08, 0.83, 1.0) * lip * (0.59 + flare) + vec3(0.64, 0.83, 1.0) * ticks;
    float glint = rfLine(spine + 0.37, 0.059, aa) * (0.28 + 0.72 * flare);
    color += vec3(0.20, 0.78, 1.0) * glint;

    // Stagger the two channels so the leading points never reset together.
    float travel = fract(3.0 * time / rfTau + (axis < 0.0 ? 0.0 : 0.37));
    float head = depth - mix(2.5, 21.0, travel);
    float tail = smoothstep(-4.9, 0.0, head) * (1.0 - smoothstep(0.0, 0.22, head));
    float runner = tail * rfLine(ledge + 0.46, 0.047, aa) * 0.82;
    runner += exp(-3.6 * abs(head) - 8.0 * abs(ledge + 0.46));
    runner *= window * smoothstep(0.0, 0.08, travel) * (1.0 - smoothstep(0.82, 1.0, travel)) * (1.0 - fx.y);
    color += vec3(0.46, 0.89, 1.0) * runner;
    glow += runner;

    // The magazine carries the folded lower edge of the same inlay.
    float fold = body.y - 4.21 + 0.45 * body.x;
    float inset = min(fold, 1.18 - fold) - 0.27 * max(0.0, abs(body.x) - 1.5);
    inset = min(inset, min(4.6 - abs(body.x), body.y - 2.48));
    color = rfInlay(color, body, inset, -time, aa, fine);
    float line = rfLine(inset + 0.36, 0.052, aa);
    color += vec3(0.15, 0.73, 1.0) * line;
    float lens = exp(-abs(local.y + 0.09 * local.x) * 10.0 - 0.47 * abs(local.x));
    color += vec3(0.28, 0.74, 1.0) * lens * (0.43 + 1.68 * fx.x);
    rfAlloy = smoothstep(-aa, aa, max(inset, border)) * fine;
    glow *= 1.0 - smoothstep(-0.22, 0.0, max(inset, border));
    glow += lip * (0.50 + flare) + 0.45 * line + lens * (0.52 + fx.x);
    return vec4(color, glow + glint + 0.20 * color.b * (1.0 - rfAlloy));
}

vec3 rfSpectrum(float hue) {
    return 0.54 + 0.46 * cos(rfTau * (hue + vec3(0, 0.667, 0.333)));
}

// Positive model Z is the stock. Compress the ends so even long barrels see the crest.
// The little lights above the gun use the same arrival time in FinishOrnaments.
float rfStageWave(float x) {
    float z = x + 4.0;
    float arrival = 0.5 - 0.43 * z * inversesqrt(196.0 + z * z);
    float dt = FinishActions.x - arrival;
    return smoothstep(-0.12, -0.012, dt) * (1.0 - smoothstep(0.012, 0.19, dt))
         * smoothstep(0.0, 0.07, FinishActions.x) * (1.0 - smoothstep(0.93, 1.0, FinishActions.x));
}

vec4 rfStage(vec2 p, float time, vec3 fx, float aa, float fine, vec3 ink) {
    float x = mod(p.x + 16.4, 24.0) - 12.0;
    float y = mod(-1.22 - p.y + 3.6, 7.2) - 3.6;
    float beat = 0.5 + 0.5 * cos(10.0 * time);
    float set = 0.5 + 0.5 * sin(time);
    float wave = rfStageWave((floor(p.x / 0.48) + 0.5) * 0.48);
    float scan = fx.y * exp(-0.95 * abs(p.x + 44.0 * FinishActions.y - 14.0));
    vec3 pink = vec3(1.0, 0.055, 0.52);
    vec3 cyan = vec3(0.02, 0.83, 1.0);
    vec3 accent = mix(cyan, pink, 0.5 + 0.5 * sin(0.42 * x + time));
    vec3 color = ink * 0.54 + vec3(0.11, 0.045, 0.28) * exp(-0.56 * abs(y));

    // A striped sunset behind the LED wall, with a pair of sweeping spotlights.
    float radius = 1.47 + 0.10 * beat + 0.25 * fx.z;
    float disc = length(vec2(x, y - 0.71)) - radius;
    float stripe = rfLine(mod(y + 0.18, 0.36) - 0.18, 0.105 + 0.026 * y, aa);
    float sun = (1.0 - smoothstep(-aa, aa, disc)) * smoothstep(-0.15, 0.12, y)
              * mix(0.78, stripe, fine * (1.0 - smoothstep(0.95, 1.8, y)));
    vec3 sunset = mix(pink, vec3(1.0, 0.78, 0.14), smoothstep(0.15, 2.5, y));
    color += sunset * 0.31 * exp(-1.7 * abs(disc));
    color = mix(color, sunset, sun);
    float arc = rfLine(disc - 0.36 - 0.34 * fx.z, 0.044, aa) * smoothstep(0.0, 0.5, y);
    color += mix(pink, cyan, set) * arc * (0.42 + 0.58 * fx.z);
    float beam = abs(abs(x) - 4.8 + y * (0.38 + 1.05 * sin(time * 2.0)));
    float light = (rfLine(beam, 0.048, aa) + 0.38 * exp(-2.5 * beam))
                * smoothstep(-0.1, 0.8, y) * (0.52 + 0.46 * fx.z);
    color += accent * light;

    // Perspective dance floor. The horizontal rails pass under the audience.
    float depth = 1.0 / (1.0 + 0.66 * max(-y, 0.0));
    vec2 floorUV = vec2(x * depth * 0.89, depth * 6.0 + time / rfTau);
    vec2 rail = abs(fract(floorUV + 0.5) - 0.5);
    float grid = rfLine(min(rail.x, rail.y), 0.036, aa * 0.88) * smoothstep(0.2, 1.1, -y) * fine;
    color += accent * grid * 0.73;

    // Each bank of pixels rises in sequence. A raised pair of light sticks follows its crest.
    vec2 led = vec2(p.x / 0.48, (y + 0.53) / 0.31);
    vec2 cell = floor(led);
    float bar = cell.x;
    float level = 4.07 + 1.27 * sin(0.43 * bar - 4.0 * time) + 0.92 * cos(0.77 * bar + 3.0 * time)
                + 0.98 * rfHash(vec2(bar, 4.0)) + 0.62 * beat;
    level *= mix(0.36, 1.0, smoothstep(1.2, 3.7, abs(x)));
    level = mix(level, 9.4, wave);
    float hue = bar / 43.0 + cell.y * 0.038 - time / rfTau + 0.27 * fx.y + 0.19 * wave;
    vec3 rgb = rfSpectrum(hue);
    rgb *= rgb;
    float lamp = 1.0 - smoothstep(-aa * 2.0, aa * 2.0, rfBox(fract(led) - 0.5, vec2(0.411, 0.375)));
    lamp = mix(0.65, lamp, fine);
    float row = max(cell.y, -cell.y * 1.82);
    float on = smoothstep(row, row + 0.88, level);
    float peak = rfLine(cell.y - level - 0.78, 0.42, 0.4) * fine;
    float panel = on * (0.16 + 0.84 * lamp) * (0.62 + 0.38 * smoothstep(-1.84, -0.68, y));
    color = mix(color, rgb * (1.09 + 0.24 * beat), panel * mix(0.45, 0.98, smoothstep(0.0, 2.2, abs(x))));
    color += mix(rgb, vec3(1.0), 0.56) * peak * lamp;
    float horizon = rfLine(y + 0.56, 0.042, aa);
    color += accent * horizon * 0.84;
    color += vec3(0.38, 0.50, 0.67) * (scan + wave * 0.59) * (0.32 + 0.68 * lamp);

    float crowd = 0.0;
    if (FinishActions.x > 0.0 && FinishActions.x < 1.0 && fine > 0.0) {
        float audience = smoothstep(0.0, 0.11, FinishActions.x) * (1.0 - smoothstep(0.81, 1.0, FinishActions.x)) * fine;
        float seat = floor(p.x / 1.44);
        float lift = rfStageWave((seat + 0.5) * 1.44);
        vec2 person = vec2(abs(fract(p.x / 1.44) - 0.5) * 1.44, y + 0.51 - 1.03 * lift);
        float head = rfBox(person, vec2(0.176, 0.18));
        float reach = person.y + 0.52 * (1.0 - lift);
        float arms = rfBox(vec2(person.x - 0.36 - reach * 0.32, reach), vec2(0.082, 0.34));
        float body = rfBox(person + vec2(0.0, 0.52), vec2(0.248, 0.34));
        float silhouette = 1.0 - smoothstep(-aa, aa, min(min(head, arms), body));
        float sticks = rfBox(vec2(person.x - 0.49 - 0.16 * (reach - 0.3), reach - 0.51), vec2(0.077, 0.23));
        crowd = (1.0 - smoothstep(-aa, aa, sticks)) * (0.36 + 0.64 * lift) * audience;
        color = mix(color, ink * 0.24, silhouette * audience);
        color += mix(accent, vec3(1.0), 0.90 * lift) * crowd;
    }
    float glow = 0.42 * sun + 0.48 * (arc + grid + light) + 0.72 * horizon;
    glow += panel * (0.45 + 0.15 * beat) + lamp * peak + 0.46 * wave + scan + crowd;
    return vec4(color, glow);
}

// A field of tapered prisms. The tip, ridge and bevel belong to the same
// moving cell so their highlights remain attached as the ice grows forward.
vec4 rfCrystal(vec2 p, float aa, float sweep) {
    float row = floor(p.y);
    float cell = floor(p.x + 0.43 * row);
    float seed = rfHash(vec2(mod(cell, 4.0), row));
    float x = fract(p.x + 0.43 * row);
    float y = fract(p.y) - 0.5;
    float taper = min(1.0, min(5.0 * x, (1.0 - x) * (1.54 + seed)));
    float edge = taper * 0.45 - abs(y);
    float ridge = y - (seed - 0.5) * taper * 0.47;
    float tip = x + abs(y) * 1.1;
    float bevel = rfLine(edge - 0.036, 0.023, aa);
    float shine = rfLine(ridge, 0.018, aa);
    float face = smoothstep(-aa, aa, -ridge);
    vec3 glass = mix(vec3(0.038, 0.12, 0.45), vec3(0.05, 0.55, 0.87), face);
    glass *= 0.54 + 0.69 * x + 0.37 * seed;
    glass += vec3(0.19, 0.49, 0.65) * smoothstep(0.67, 0.71, tip - 0.18 * seed);
    glass += vec3(0.70, 1.0, 1.0) * (0.73 * bevel + 0.55 * shine) * (0.48 + sweep);
    return vec4(glass, smoothstep(-aa, aa, edge));
}

vec3 rfGlacier(vec2 p, float t, float aa, float fine) {
    float sweep = 0.5 + 0.5 * sin(1.26 * p.x - 5.0 * t + 0.42 * p.y);
    float travel = 4.0 * t / rfTau;
    vec2 deep = vec2(p.x * 0.136 - travel, (p.y - 0.27 * p.x) * 0.51);
    vec2 ridges = vec2(p.x * 0.181 - travel, (p.y + 0.34 * p.x) * 0.72 + 0.17 * sin(t));
    vec4 under = rfCrystal(deep, aa * 0.56, 1.0 - sweep);
    vec4 blade = rfCrystal(ridges, aa * 0.77, sweep);
    vec3 color = vec3(0.014, 0.054, 0.22) + under.rgb * under.a * 0.52;
    color = mix(color, blade.rgb, 0.74 * blade.a);
    float veil = abs(sin(1.34 * p.y + 0.64 * sin(0.62 * p.x - 2.0 * t) + 0.18 * p.x));
    color += vec3(0.02, 0.30, 0.54) * exp(-3.8 * veil) * (0.48 + sweep);
    float glint = rfStars(vec2(0.65 * p.x, 0.81 * p.y), t * 5.0, aa);
    return color + vec3(0.77, 0.97, 1.0) * glint * fine;
}

// Noise travels on a cylinder to keep the flame advection continuous at the loop seam.
float rfFireFlow(vec2 p, float t) {
    float x = 0.23 * p.x + t;
    vec2 flow = vec2(1.8 * sin(x), 1.8 * cos(x) + 0.86 * p.y);
    float curl = rfMist(flow) - 0.5;
    flow += vec2(0.8, 1.3) * curl;
    return 0.53 * curl + 0.31 * (rfMist(flow * 2.31) - 0.5) + 0.16 * (rfMist(flow * 4.67) - 0.5);
}

vec3 rfInferno(vec2 p, float t, float flow, float aa, float fine) {
    float x = p.x;
    float y = p.y + 1.84 * flow + 0.52 * sin(0.68 * x + 3.0 * t + 0.51 * p.y);
    float curl = sin(2.35 * y + 0.3 * x + 1.47 * sin(0.52 * x + 2.0 * t - 0.46 * y));
    float flame = 0.49 + 0.30 * curl + 0.16 * sin(4.1 * y - 0.43 * x - 2.0 * t) + 0.82 * flow;
    float streak = abs(sin(3.2 * y + curl + 0.42 * x + 2.0 * t));
    vec3 fire = mix(vec3(0.18, 0.006, 0.051), vec3(0.93, 0.049, 0.007), smoothstep(0.04, 0.46, flame));
    fire = mix(fire, vec3(1.0, 0.31, 0.01), smoothstep(0.49, 0.74, flame));
    fire = mix(fire, vec3(1.0, 0.94, 0.43), smoothstep(0.72, 1.02, flame));
    fire += vec3(0.67, 0.27, 0.04) * exp(-4.5 * streak) * (0.54 + smoothstep(0.15, 0.66, flame));
    float rim = rfLine(flame - 0.61, 0.021, aa * 0.79);
    fire += vec3(0.75, 0.33, 0.07) * rim * fine;
    return fire;
}

float rfDebris(vec2 p, float time, float aa) {
    vec2 lane = vec2(p.x * 0.48 - 12.0 * time / rfTau, p.y * 1.52);
    float seed = rfHash(vec2(mod(floor(lane.x), 6.0), floor(lane.y)));
    vec2 q = fract(lane) - 0.5;
    q.y += 0.49 * (seed - 0.5) + q.x * (seed - 0.5);
    return rfLine(abs(q.x) * 0.53 + abs(q.y), 0.035 + 0.109 * seed, aa) * step(0.43, seed);
}

vec4 rfClash(vec2 p, float time, vec3 fx, float aa, float fine) {
    float cycle = fract(3.0 * time / rfTau);
    float pulse = smoothstep(0.0, 0.08, cycle) * (1.0 - smoothstep(0.08, 0.48, cycle));
    float impact = max(pulse, fx.x);
    vec2 q = p + vec2(5.45 - 2.35 * sin(2.0 * time) - 2.9 * fx.y, 1.43 + 0.28 * cos(3.0 * time));
    float d = length(q * vec2(0.74, 1.0));
    float flow = rfFireFlow(p, time);
    float bow = 1.12 * sin(q.y * 1.55 + 2.0 * time) + 0.64 * sin(2.6 * q.y - 3.0 * time);
    float lance = abs(fract(q.y * 0.58 + 0.071 * q.x + 0.15 * sin(time * 3.0)) - 0.5);
    float tip = max(0.0, 1.0 - 4.8 * lance) * (2.0 + 1.4 * impact);
    float front = q.x + 0.43 * q.y + (bow * (0.87 + 0.65 * fx.z) + 2.98 * flow + 0.54 - tip)
                * mix(1.0, smoothstep(0.0, 1.37, d), impact * 0.8);
    float fissure = front + 0.64 * (rfMist(q * 3.2 + vec2(sin(time * 6.0), cos(time * 6.0))) - 0.5);
    float side = smoothstep(-0.23, 0.23, front);
    vec3 ice = vec3(0);
    vec3 fire = vec3(0);
    if (side < 1.0) ice = rfGlacier(p, time, aa, fine);
    if (side > 0.0) fire = rfInferno(p, time, flow, aa, fine);
    vec3 color = mix(ice, fire, side);
    vec3 energy = mix(vec3(0.025, 0.59, 1.0), vec3(1.0, 0.30, 0.014), side);
    float corona = exp(-2.4 * abs(front)) * (0.58 + 0.46 * impact);
    float arc = rfLine(fissure, 0.083 + 0.12 * impact, 2.1 * aa);
    float blast = exp(-2.1 * d) * (0.23 + 1.25 * impact);
    float wave = rfLine(d - 10.5 * cycle, 0.048, aa + 0.051) * (1.0 - smoothstep(0.1, 0.68, cycle));
    float nova = rfLine(d - 10.0 * FinishActions.x, 0.13, aa + 0.08) * fx.x;
    float spray = rfDebris(vec2(abs(q.x), q.y / (0.63 + 0.13 * abs(q.x))), time, aa) * fine;
    vec2 ray = abs(q);
    float jet = min(abs(ray.y - 0.18 * ray.x), abs(ray.x - 0.63 * ray.y));
    float rays = rfLine(jet, 0.03, aa) * exp(-0.45 * d) * impact;
    float fork = rfLine(abs(fissure) - 0.29 - 0.76 * abs(flow), 0.046, aa * 1.8);
    color += energy * fork * (0.28 + 0.65 * impact) * fine;
    color += energy * (corona + wave + nova) + vec3(1.0, 0.96, 0.88) * (arc + blast + rays);
    color += mix(vec3(1.0, 0.71, 0.22), vec3(0.48, 0.91, 1.0), side) * spray * (1.0 + impact);
    float glow = mix(0.37 * ice.g, 0.74 * fire.g, side) + arc + corona + blast + wave + nova + spray + rays;
    return vec4(color, glow);
}

// World Vanquisher. Keep the sun above the magazine and mirror the inlaid wings
// about the receiver. Only the highlights travel across the armour plates.
vec4 rfRegalia(vec2 p, float time, vec3 fx, float aa, float fine) {
    vec2 q = vec2(p.x + 4.15, -p.y - 1.26);
    float span = abs(q.x);
    float y = mod(q.y + 3.55, 7.1) - 3.55;
    float height = abs(y);
    float travel = span + 1.4 * height;
    float release = 27.0 * FinishActions.x;
    float pulse = fx.x * exp(-0.79 * abs(travel - release));
    float charge = fx.y * exp(-0.67 * abs(travel + 27.0 * FinishActions.y - 21.0));
    float sweep = 0.5 + 0.5 * cos(0.69 * span - 2.0 * time + 1.85 * height);
    float flash = smoothstep(0.77, 1.0, sweep) + pulse + charge;
    vec3 black = vec3(0.028, 0.037, 0.068);
    vec3 ivory = mix(vec3(0.50, 0.54, 0.64), vec3(1.0, 0.99, 0.90), 0.62 + 0.32 * sweep);
    vec3 ember = vec3(0.58, 0.245, 0.018);
    vec3 gold = vec3(1.0, 0.72, 0.105);
    vec3 whiteGold = vec3(1.0, 0.957, 0.62);

    // Oblique, warm-edged ceramic plates above and below the black channel.
    float plate = mod(span + 1.33 * height, 4.65);
    float cut = smoothstep(0.04, 0.17, plate) * (1.0 - smoothstep(4.32, 4.63, plate));
    vec3 color = mix(black, ivory, cut);
    float trim = max(rfLine(plate - 0.41, 0.19, aa), rfLine(plate - 0.87, 0.047, aa) * fine);
    color = mix(color, mix(ember, whiteGold, sweep), trim);
    float arch = 0.97 + 0.34 * cos(span * 0.67 - 0.4) + 0.32 * fx.z;
    float channel = height - arch;
    color = mix(color, black + 0.072 * gold * sweep, 1.0 - smoothstep(-aa, aa, channel));
    float rail = max(rfLine(channel, 0.105, aa), rfLine(channel - 0.29, 0.042, aa) * fine);
    color = mix(color, mix(gold, whiteGold, sweep), rail);

    // The paired lance-shaped feathers have a dark cut, gold bevel and pearl spine.
    float bend = span - 1.55 * height - 0.16 * sin(0.68 * span) - 0.52 * fx.z;
    float blade = mod(bend + 0.1, 1.95) - 0.975;
    float wing = smoothstep(1.28, 2.06, span);
    float tip = height / (arch + 0.36);
    float edge = abs(blade) - 0.76 * (1.0 - tip * tip);
    float feather = (1.0 - smoothstep(-aa, aa, edge)) * wing;
    float facet = 0.31 + 0.39 * step(0.0, blade) + 0.3 * cos(3.9 * blade - 1.4 * height);
    vec3 metal = mix(ember, gold, facet);
    metal = mix(metal, whiteGold, min(1.0, 0.78 * flash + 0.21 * fx.z));
    color = mix(color, metal, feather);
    float edgeLight = max(rfLine(edge, 0.063, aa), rfLine(blade, 0.043, aa) * feather) * wing * fine;
    color = mix(color, whiteGold, edgeLight);
    float spine = rfLine(y, 0.14, aa);
    float streak = rfLine(y, 0.038 + 0.058 * flash, aa);
    color = mix(color, black, spine);
    color += mix(gold, whiteGold, sweep) * streak * (0.57 + flash);
    float glow = (0.19 + 0.54 * flash) * (rail + edgeLight + 0.53 * feather + 0.27 * trim) + streak * 0.74;

    // A compass rose in a rotating dial. The second dial unfolds during inspection.
    vec2 dial = vec2(q.x, y);
    float r = length(dial);
    float seal = 1.49 + 0.17 * fx.z - 0.21 * fx.y;
    float face = 1.0 - smoothstep(seal - aa, seal + aa, r);
    color = mix(color, black + vec3(0.22, 0.084, 0.014) * exp(-1.64 * r), face);
    glow *= 1.0 - face;
    float ring = rfLine(r - seal, 0.104, aa);
    float rim = rfLine(r - seal - 0.24 - 0.31 * fx.z, 0.046, aa) * fine;
    float spokes = 0.0;
    if (r < 2.55 && fine > 0.0) {
        float angle = atan(dial.y, abs(dial.x) + 0.0001);
        float teeth = smoothstep(0.25, 0.83, cos(24.0 * angle - 4.0 * time));
        spokes = teeth * rfLine(r - seal + 0.23, 0.10, aa) * fine;
    }
    float star = rfLine(rfStar(dial * vec2(0.88, 0.75)), 1.17 + 0.21 * fx.x, aa * 1.5);
    float rays = rfLine(rfStar(rfTurn(0.785398) * dial), 0.85, aa * 1.4);
    float insignia = max(max(star, rays), max(ring, max(spokes, rim)));
    color = mix(color, mix(gold, whiteGold, max(star, sweep)), insignia);
    float nova = pulse + charge + fx.x * exp(-1.45 * abs(y)) + fx.y * exp(-1.15 * r);
    color += vec3(1.0, 0.56, 0.064) * nova * 0.83;
    return vec4(color, glow + insignia * 0.87 + 0.83 * nova);
}

// A two-to-one billboard with independent inner and outer rings and six gold vanes.
vec4 rfCrown(vec2 q, float time, vec3 fx, float aa) {
    vec2 p = vec2(q.x, q.y * 0.5);
    float x = abs(p.x);
    float tilt = 0.31 + 0.042 * sin(2.0 * time) + 0.17 * fx.z;
    vec2 ring = vec2(p.x, p.y / tilt);
    float r = length(ring);
    float angle = atan(ring.y, ring.x + 0.00001);
    float phase = angle - time - rfTau * FinishActions.y;
    float radius = 0.45 + 0.07 * fx.z - 0.076 * fx.y;
    float orbit = rfLine(r - radius, 0.021, aa * 1.7);
    float outer = rfLine(r - radius - 0.087, 0.012, aa * 1.7);
    float marks = smoothstep(-0.24, 0.27, cos(32.0 * angle + 4.0 * time));
    outer *= 0.40 + 0.60 * marks;
    float inner = rfLine(r - radius * (0.63 - 0.21 * fx.y), 0.014, aa * 1.6);
    inner *= smoothstep(-0.83, -0.50, cos(6.0 * phase));
    float glint = pow(0.5 + 0.5 * cos(2.0 * phase), 6.0);
    float sun = rfLine(r, 0.145 + 0.063 * fx.y, aa * 2.0);
    float star = rfLine(rfStar(p * vec2(0.68, 0.81)), 0.29 + 0.064 * fx.x, aa * 2.2);
    float crossbeam = rfLine(p.y, 0.009, aa) * (1.0 - smoothstep(0.35, 0.98, x));
    float diamond = rfLine(x + abs(p.y) * 0.72 - 0.165 - 0.13 * fx.z, 0.009, aa) * (0.52 + 0.48 * fx.z);
    float radiant = max(max(sun, star), max(crossbeam, diamond));
    float rings = max(orbit, max(outer, inner));

    float open = 0.35 + 0.12 * cos(time * 2.0) + 0.38 * fx.x + 0.22 * fx.z - 0.24 * fx.y;
    float u = (x - 0.33) / (0.37 + 0.31 * open);
    float height = p.y - (0.10 + 0.16 * open) * u - 0.089 * u * u;
    float wing = 0.0;
    float bevel = 0.0;
    for (int i = 0; i < 3; i++) {
        float row = float(i);
        float t = u + row * 0.129;
        float d = abs(height - 0.088 + row * (0.084 + 0.052 * open) - 0.069 * (1.0 - t)) - 0.045 * (1.0 - 0.89 * t);
        d = max(d, max(-u, t - 1.0));
        wing = max(wing, 1.0 - smoothstep(-aa, aa, d));
        bevel = max(bevel, rfLine(d, 0.006, aa));
    }
    float shock = rfLine(length(p * vec2(1, 2.4)) - 0.97 * sqrt(FinishActions.x), 0.012, aa * 1.7) * fx.x;
    float pin = rfLine(rfStar(vec2(x - 0.69, p.y)), 0.076 + 0.062 * fx.x, aa * 2.0);
    float shape = max(max(max(wing, bevel), max(shock, pin)), max(rings, radiant));
    vec3 tint = mix(vec3(1.0, 0.46, 0.016), vec3(1.0, 0.86, 0.21), max(bevel, max(orbit, glint)));
    tint = mix(tint, vec3(1.0, 1.0, 0.86), max(max(sun, star), max(pin, rings * glint)));
    return vec4(tint * (1.15 + 0.35 * fx.x), shape);
}

vec4 taczfixesCamo(vec2 p, float t, vec4 p0, vec4 p1, vec4 p2) {
    if (p.x < -1000.0) return vec4(p0.rgb, 0.0);
    int style = int(p1.x);
    float pixel = max(length(dFdx(p)), length(dFdy(p)));
    float aa = clamp(pixel * 0.61, 0.012, 0.38);
    float fine = 1.0 - smoothstep(0.11, 0.52, pixel);
    float time = rfTau * fract(t / 10.0);
    vec3 fx = rfEnvelope();
    vec4 paint;
    if (style == 0) paint = rfGalaxy(p, time, fx, aa, fine, p0.rgb);
    else if (style == 1) paint = rfFracture(p, time, fx, aa, fine, p0.rgb);
    else if (style == 2) paint = rfStage(p, time, fx, aa, fine, p0.rgb);
    else if (style == 3) paint = rfClash(p, time, fx, aa, fine);
    else paint = rfRegalia(p, time, fx, aa, fine);
    float visible = 1.0 - smoothstep(0.42, 1.55, pixel);
    return mix(vec4(p0.rgb, 0.0), clamp(paint, 0.0, 1.0), visible);
}

// Fracture uses four face IDs per shard. Other finishes reserve ID zero for the main ornament.
vec4 reactiveOrnament(vec2 q, ivec2 sprite, float t) {
    int style = sprite.x;
    bool mainGlyph = sprite.y == 0;
    float seed = float(sprite.y) * 2.39996;
    float time = rfTau * fract(t / 10.0);
    vec3 fx = rfEnvelope();
    float aa = clamp(0.54 * fwidth(q.x), 0.012, 0.23);
    float r = length(q);
    float shape;
    vec3 tint;
    if (style == 0) {
        vec2 star = rfTurn(time + seed) * q;
        shape = rfLine(rfStar(star), 0.74, aa * 1.65);
        tint = mix(vec3(0.39, 0.72, 1.0), vec3(1.0, 0.58, 0.89), 0.5 + 0.5 * sin(seed + time));
        if (mainGlyph) {
            vec2 orbit = rfTurn(-time * 2.0 - rfTau * FinishActions.y) * q;
            float ring = length(orbit * vec2(1, 2.45));
            shape = max(shape, rfLine(ring - 0.80, 0.034, aa * 1.5));
            shape = max(shape, rfLine(length(orbit - vec2(0.8, 0)), 0.11, aa));
            float second = length(orbit * vec2(2.45, 1.0));
            shape = max(shape, rfLine(second - 0.80, 0.036, aa * 1.5) * fx.z);
            shape = max(shape, rfLine(r - 0.94 * sqrt(FinishActions.x), 0.053, aa) * fx.x);
        }
        tint = mix(tint, vec3(1), 1.0 - smoothstep(0.02, 0.32, r));
    } else if (style == 1) {
        // U = 4..5 for flecks, 2..3 for the short trail swept by a moving shard.
        if (q.x > 3.5) {
            vec2 point = vec2(2.0 * (q.x - 4.5), q.y);
            float core = 1.0 - smoothstep(0.05, 0.36, length(point));
            float rays = 1.0 - smoothstep(0.0, 1.0, rfStar(point));
            vec3 hue = mix(vec3(0.16, 0.56, 1.0), vec3(0.79, 0.99, 1.0), core);
            return vec4(hue * (0.66 + 0.64 * rays), max(core, rays));
        }
        if (q.x > 1.5) {
            float along = clamp(q.x - 2.0, 0.0, 1.0);
            float thread = 1.0 - smoothstep(0.0, 0.22 + 0.78 * along, abs(q.y));
            float light = thread * smoothstep(0.0, 0.68, along);
            vec3 hue = mix(vec3(0.19, 0.14, 0.82), vec3(0.41, 0.96, 1.0), light);
            return vec4(hue * (0.42 + 0.78 * light), light);
        }
        // The four sides of a physical shard share a ridge at u = -0.35.
        float face = float(sprite.y % 4);
        float phase = float(sprite.y / 4) * 2.4 + face * rfTau * 0.25 + time * 2.0;
        float slope = min((q.x + 1.0) / 0.65, (1.0 - q.x) / 1.35);
        float edge = 0.5 * slope - abs(q.y - 0.5);
        float shine = 0.5 + 0.5 * cos(phase + 1.47 * q.x);
        float bright = rfLine(edge, 0.035, aa * 1.6) * (0.35 + 0.65 * shine);
        tint = mix(vec3(0.018, 0.051, 0.22), vec3(0.045, 0.51, 1.0), shine * shine);
        tint += vec3(0.20, 0.72, 1.0) * bright;
        tint = mix(tint, rfTitanium(phase), rfLine(q.x + 0.35, 0.048, aa) * 0.67);
        shape = 1.0;
    } else if (style == 2) {
        if (mainGlyph) {
            // Pixel heart and two banks of meter lights, all on a single marquee.
            vec2 uv = q * 9.5 + 0.5;
            vec2 cell = floor(uv);
            float column = abs(cell.x);
            float crest = rfStageWave(cell.x * 1.35 - 4.0);
            float sweep = rfLine(cell.x + 24.0 * FinishActions.y - 12.0, 1.25, 1.1) * fx.y;
            float h = 1.55 + 1.09 * sin(cell.x * 1.41 + 4.0 * time) + 2.1 * crest + 1.6 * sweep;
            float meters = step(5.0, column) * step(column, 8.0) * step(abs(cell.y), h);
            float cap = column == 0.0 ? 1.0 : (column == 3.0 ? 1.0 : 2.0);
            float heart = step(column, 3.0) * step(column - 3.0, cell.y) * step(cell.y, cap);
            float led = 1.0 - smoothstep(-aa * 4.0, aa * 4.0, rfBox(fract(uv) - 0.5, vec2(0.44)));
            shape = max(heart, meters * led);
            tint = mix(rfSpectrum(0.57 + 0.043 * cell.x - time / rfTau), vec3(1, 0.08, 0.48), heart);
            float glint = heart * rfLine(cell.x + cell.y - 3.0 * sin(time * 2.0), 0.55, 0.5);
            tint = mix(tint, vec3(1.0), max(max(0.70 * crest, sweep), glint * (0.28 + 0.64 * fx.z)));
        } else {
            tint = rfSpectrum(0.50 + 0.048 * float(sprite.y) + 0.045 * sin(time + seed));
            shape = rfLine(abs(q.x) + abs(q.y), 0.64, aa);
        }
    } else if (style == 3) {
        vec2 spin = rfTurn(2.0 * time + seed + rfTau * FinishActions.y + fx.z) * q;
        if (mainGlyph) {
            // Two opposing arcs accelerate into a white-hot core, then recoil.
            float phase = fract(3.0 * time / rfTau);
            float recoil = sin(phase * rfTau * 0.5) * (1.0 - fx.x);
            float angle = atan(spin.y, spin.x + 0.00001);
            float trail = fract(angle * 2.0 / rfTau);
            float head = 0.09 + 0.46 * recoil;
            float plume = r - mix(head, 0.91, trail);
            bool ice = angle < 0.0;
            float curl = ice ? 0.04 * abs(fract(4.0 * trail) - 0.5)
                             : 0.048 * sin(22.0 * trail - 6.0 * time);
            float tail = rfLine(plume + curl, 0.18 * (1.0 - trail), aa);
            float filament = rfLine(plume + 0.23 + curl, 0.048, aa) * (1.0 - trail);
            float core = rfLine(length(vec2(abs(spin.x) - head, spin.y)), 0.15, aa);
            float flash = rfLine(rfStar(q), 0.26 + 0.66 * (1.0 - recoil), aa);
            shape = max(max(core, flash), max(tail, filament));
            tint = ice ? vec3(0.038, 0.66, 1.0) : vec3(1.0, 0.19, 0.014);
            tint = mix(tint, ice ? vec3(0.84, 1, 1) : vec3(1, 0.83, 0.26), tail * (1.0 - trail));
            tint = mix(tint, vec3(1), max(core, flash));
        } else {
            bool ice = sprite.y % 2 == 1;
            float shard = abs(spin.x) * (ice ? 2.1 : 3.7) + abs(spin.y);
            shape = rfLine(shard, 0.84, aa);
            tint = ice ? mix(vec3(0.03, 0.57, 1), vec3(0.85, 1, 1), step(0.0, spin.x))
                       : mix(vec3(1, 0.24, 0.01), vec3(1, 0.95, 0.32), 1.0 - shard);
        }
    } else {
        if (mainGlyph) return rfCrown(q, time, fx, aa);
        float phase = 2.0 * time - 0.85 * floor(float(sprite.y - 1) * 0.5);
        vec2 spark = q * vec2(1.0, 0.67);
        float spike = rfLine(rfStar(spark), 0.56, aa * 1.8);
        float diamond = rfLine(abs(spark.x) + abs(spark.y) - 0.5, 0.065, aa);
        shape = max(spike, diamond * max(fx.x, fx.z));
        tint = mix(vec3(1.0, 0.58, 0.035), vec3(1.0, 1.0, 0.77), 0.5 + 0.5 * sin(phase));
    }
    return vec4(tint * (1.11 + 0.54 * fx.x + 0.21 * fx.z), shape);
}
