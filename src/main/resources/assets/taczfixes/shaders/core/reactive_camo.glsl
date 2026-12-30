// Projected finishes share a single clock with their floating ornaments.
#define TACZFIXES_REACTIVE_FINISH
uniform vec3 FinishActions; // normalized time since kill, reload and inspect
uniform vec2 FinishDynamics; // charge, extra flow time in ticks
vec3 rfViewPosition = vec3(0.0);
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

// A small contraction just ahead of the crest keeps neighboring pixels distinct.
float rfStagePulse(float arrival) {
    float dt = FinishActions.x - arrival;
    float lead = smoothstep(-0.17, -0.095, dt) * (1.0 - smoothstep(-0.095, -0.03, dt));
    float crest = smoothstep(-0.08, -0.008, dt) * (1.0 - smoothstep(0.018, 0.17, dt));
    return (crest - 0.52 * lead)
         * smoothstep(0.0, 0.07, FinishActions.x) * (1.0 - smoothstep(0.93, 1.0, FinishActions.x));
}

// Positive model Z is the stock. Match the light timing in FinishOrnaments.
float rfStageWave(float x) {
    float z = x + 4.0;
    return rfStagePulse(0.5 - 0.43 * z * inversesqrt(196.0 + z * z));
}

vec4 rfStage(vec2 p, float time, vec3 fx, float aa, float fine, vec3 ink) {
    float x = mod(p.x + 16.4, 24.0) - 12.0;
    float y = mod(-1.22 - p.y + 3.6, 7.2) - 3.6;
    float beat = 0.5 + 0.5 * cos(10.0 * time);
    float set = 0.5 + 0.5 * sin(time);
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

    // Perspective dance floor below the LED wall.
    float depth = 1.0 / (1.0 + 0.66 * max(-y, 0.0));
    vec2 floorUV = vec2(x * depth * 0.89, depth * 6.0 + time / rfTau);
    vec2 rail = abs(fract(floorUV + 0.5) - 0.5);
    float grid = rfLine(min(rail.x, rail.y), 0.036, aa * 0.88) * smoothstep(0.2, 1.1, -y) * fine;
    color += accent * grid * 0.73;

    // Scale each LED around its own center. The column's phase also drives its color.
    vec2 led = vec2(p.x / 0.48, (y + 0.53) / 0.31);
    vec2 cell = floor(led);
    float bar = cell.x;
    float wave = rfStageWave((bar + 0.5) * 0.48);
    float crest = max(wave, 0.0);
    float level = 4.07 + 1.27 * sin(0.43 * bar - 4.0 * time) + 0.92 * cos(0.77 * bar + 3.0 * time)
                + 0.98 * rfHash(vec2(bar, 4.0)) + 0.62 * beat;
    level *= mix(0.36, 1.0, smoothstep(1.2, 3.7, abs(x)));
    float hue = bar / 43.0 + cell.y * 0.038 - time / rfTau + 0.27 * fx.y + 0.35 * wave;
    vec3 rgb = rfSpectrum(hue);
    rgb *= rgb;
    vec2 size = vec2(0.39, 0.36) + vec2(0.085, 0.115) * crest + 0.32 * min(wave, 0.0);
    float lamp = 1.0 - smoothstep(-aa * 2.0, aa * 2.0, rfBox(fract(led) - 0.5, size));
    lamp = mix(4.0 * size.x * size.y, lamp, fine);
    float row = max(cell.y, -cell.y * 1.82);
    float on = smoothstep(row, row + 0.88, level);
    float peak = rfLine(cell.y - level - 0.78, 0.42, 0.4) * fine;
    float panel = on * (0.08 + 0.92 * lamp) * (0.62 + 0.38 * smoothstep(-1.84, -0.68, y));
    float coverage = panel * mix(0.45, 0.98, smoothstep(0.0, 2.2, abs(x)));
    coverage = mix(coverage, lamp, crest * (1.0 - smoothstep(2.35, 3.55, abs(y))));
    color = mix(color, rgb * (1.09 + 0.24 * beat + 0.28 * crest), coverage);
    color += mix(rgb, vec3(1.0), 0.56) * peak * lamp;
    float horizon = rfLine(y + 0.56, 0.042, aa);
    color += accent * horizon * 0.84;
    color += vec3(0.38, 0.50, 0.67) * scan * (0.32 + 0.68 * lamp);
    float glow = 0.42 * sun + 0.48 * (arc + grid + light) + 0.72 * horizon;
    glow += panel * (0.45 + 0.15 * beat) + lamp * peak + 0.53 * crest * coverage + scan;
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

// Fold a single notched petal into a five-petal blossom. The cut at the tip
// stays visible on the large crest, while the small inlays lose it at distance.
float rfSakuraFlower(vec2 p, float turn, float aa) {
    float sector = rfTau / 5.0;
    float angle = mod(atan(p.y, p.x + 0.00001) + turn, sector) - 0.5 * sector;
    vec2 petal = length(p) * vec2(cos(angle), abs(sin(angle)));
    float edge = length((petal - vec2(0.53, 0.0)) * vec2(1.0, 1.43)) - 0.46;
    float notch = petal.x - 0.80 - 1.38 * petal.y;
    return 1.0 - smoothstep(-aa, aa, max(edge, notch));
}

vec4 rfSakuraMoon(vec2 p, float time, vec3 fx, float aa, float fine) {
    vec2 q = vec2(p.x + 3.8, -p.y - 1.35);
    vec2 moon = q - vec2(0.0, 0.31 + 0.26 * fx.z);
    float r = length(moon);
    float radius = 1.55 - 0.22 * fx.y + 0.13 * fx.x;
    float front = abs(q.x) + 0.44 * abs(q.y);
    float surge = fx.x * exp(-0.98 * abs(front - 26.0 * FinishActions.x));
    float glint = 0.5 + 0.5 * cos(0.88 * q.x - 2.0 * time - 0.81 * q.y);
    vec3 gold = mix(vec3(0.83, 0.38, 0.11), vec3(1.0, 0.89, 0.55), glint);
    vec3 ivory = vec3(1.0, 0.91, 0.82);
    vec3 ink = vec3(0.043, 0.035, 0.115);
    vec3 sky = mix(ink, vec3(0.55, 0.075, 0.23), exp(-0.44 * abs(q.y)));
    sky += vec3(0.33, 0.04, 0.055) * exp(-1.45 * abs(r - radius));
    float disk = 1.0 - smoothstep(radius - aa, radius + aa, r);
    vec3 scarlet = mix(vec3(0.88, 0.025, 0.14), vec3(1.0, 0.72, 0.52), smoothstep(-1.4, 1.5, moon.y));
    vec3 color = mix(sky, scarlet, disk);
    float rim = rfLine(r - radius, 0.055, aa);
    rim = max(rim, fine * rfLine(r - radius - 0.19 - 0.16 * fx.z, 0.027, aa));
    color = mix(color, ivory, rim);

    // Two ink ridges silhouette the lower edge of the moon. Gold follows the nearer crest.
    float ridge = q.y + 0.48 + 0.55 * cos(0.62 * q.x) + 0.23 * sin(1.7 * q.x);
    float distant = ridge - 0.42 + 0.42 * sin(1.12 * q.x + 0.8);
    color = mix(vec3(0.39, 0.11, 0.28), color, smoothstep(-aa, aa, distant));
    color = mix(ink + vec3(0.15, 0.016, 0.078) * exp(-1.4 * abs(ridge)), color, smoothstep(-aa, aa, ridge));
    float crest = rfLine(ridge, 0.047, aa);
    float glow = (rim * 0.75 + disk * 0.35) * smoothstep(-aa, aa, min(ridge, distant));

    // Narrow bands of gilded mist drift across the landscape.
    vec2 cloud = q + vec2(0.65 * sin(time + q.y) + 0.46 * fx.y, 0.0);
    cloud.x += floor((cloud.y + 0.9) / 2.5) * 3.3;
    cloud = mod(cloud + vec2(0.7, 0.9), vec2(8.1, 2.5)) - vec2(4.05, 1.25);
    float curl = length(vec2(max(abs(cloud.x) - 1.21, 0.0), cloud.y)) - 0.17;
    float mist = max(rfLine(curl, 0.039, aa), rfLine(rfBox(cloud + vec2(0.71, 0.17), vec2(1.95, 0.0)), 0.041, aa));
    float foil = max(crest, mist * fine);
    color = mix(color, gold, foil);
    rfAlloy = foil;
    glow += foil * (0.22 + 0.36 * glint);

    // Sprays of blossoms follow the same meandering stem on long and short guns.
    float stem = 1.03 + 0.71 * sin(q.x * 0.73) + 0.24 * cos(1.54 * q.x);
    float branch = mod(q.y - stem + 2.7, 5.4) - 2.7;
    float outside = smoothstep(1.20, 2.45, abs(q.x));
    float wood = rfLine(branch, 0.084, aa) * outside;
    color = mix(color, ink, wood);
    color = mix(color, gold, rfLine(branch - 0.08, 0.028, aa) * outside * fine);
    float bud = floor((q.x + 1.15) / 2.3);
    float x = bud * 2.3;
    float y = 1.03 + 0.71 * sin(x * 0.73) + 0.24 * cos(1.54 * x);
    vec2 flower = vec2(q.x - x, mod(q.y - y + 2.7, 5.4) - 2.7);
    if (abs(bud) > 0.5 && abs(flower.y) < 1.25 && fine > 0.0) {
        float scale = (0.54 + 0.15 * sin(4.3 * bud)) * (1.0 + 0.50 * fx.z + 0.25 * surge);
        vec2 petal = flower / scale;
        float blossom = rfSakuraFlower(petal, bud * 2.4 + 0.21 * sin(time + bud), aa / scale) * fine;
        float core = rfLine(length(petal), 0.18, aa / scale) * fine;
        vec3 silk = mix(vec3(0.91, 0.08, 0.34), vec3(1.0, 0.86, 0.89), smoothstep(0.12, 0.86, length(petal)));
        color = mix(color, silk, blossom);
        color = mix(color, ivory, core);
        glow += blossom * (0.27 + 0.50 * fx.z) + core;
    }
    color += vec3(0.90, 0.28, 0.19) * surge + vec3(0.22, 0.12, 0.04) * fx.y * disk;
    return vec4(color, glow + surge + 0.42 * fx.y * disk);
}

vec4 rfSakuraCrest(vec2 q, float time, vec3 fx, float aa) {
    float radius = 0.72 + 0.055 * fx.x - 0.09 * fx.y;
    float outer = length(q) - radius;
    float inner = length(q - vec2(0.29, 0.18)) - radius * 0.93;
    float crescent = 1.0 - smoothstep(-aa, aa, max(outer, -inner));
    float halo = rfLine(outer - 0.11, 0.017, aa) * smoothstep(-0.06, 0.12, inner);
    vec2 bud = (q - vec2(0.22, 0.12)) / (0.44 + 0.21 * fx.z + 0.07 * fx.x);
    float petals = rfSakuraFlower(bud, time + rfTau * FinishActions.y, 2.0 * aa);
    float heart = rfLine(length(bud), 0.15, 2.0 * aa);
    vec3 color = mix(vec3(1.0, 0.12, 0.21), vec3(1.0, 0.82, 0.41), smoothstep(-0.68, 0.54, q.y));
    color = mix(color, vec3(1.0, 0.56, 0.75), petals);
    color = mix(color, vec3(1.0, 0.96, 0.79), max(halo, heart));
    return vec4(color, max(max(crescent, halo), max(petals, heart)));
}

// Midnight Clocktower. Polished brass over a skeleton movement and a midnight-blue glass vaulted gallery.
vec3 rfBrass(float light) {
    vec3 bronze = mix(vec3(0.26, 0.078, 0.022), vec3(0.98, 0.61, 0.18), smoothstep(0.09, 0.67, light));
    return mix(bronze, vec3(1.0, 0.968, 0.73), smoothstep(0.60, 1.0, light));
}

vec4 rfEscapement(vec2 p, float angle, float teeth, float aa) {
    float r = length(p);
    float a = atan(p.y, p.x + 0.00001) + angle;
    float tooth = smoothstep(-0.43, 0.39, cos(a * teeth));
    float spokes = abs(sin(a * 3.0 + 0.62 * r)) * r * 0.34;
    float cut = max(0.71 - r, r - 0.86 - 0.112 * tooth);
    float d = min(cut, min(max(spokes - 0.037, r - 0.78), abs(r - 0.164) - 0.108));
    float bevel = rfLine(d + 0.019, 0.017, aa);
    float polish = 0.46 + 0.24 * sin(a * 2.0 + 1.48 * r) + 0.14 * cos(43.0 * r);
    vec3 gold = rfBrass(polish + 0.38 * bevel + 0.22 * rfLine(r - 0.78, 0.011, aa));
    return vec4(gold, 1.0 - smoothstep(-aa, aa, d));
}

float rfClockNeedle(vec2 p, float length, float width, float aa) {
    float stem = rfBox(p - vec2(0.0, 0.40 * length), vec2(width * 0.39, length * 0.60));
    float tip = abs(p.x) + 0.41 * abs(p.y - 0.72 * length) - width;
    return 1.0 - smoothstep(-aa, aa, min(stem, tip));
}

vec4 rfClockwork(vec2 p, float time, vec3 fx, float aa, float fine) {
    vec2 q = vec2(p.x + 3.8, -p.y - 1.35);
    float drive = time + rfTau * (FinishActions.x - FinishActions.y);
    float sweep = fx.x * exp(-0.94 * abs(length(q) - 19.0 * FinishActions.x));
    float x = abs(q.x);
    float glint = 0.5 + 0.5 * sin(x * 1.15 + q.y * 1.77 - 2.0 * drive);
    vec3 gold = rfBrass(0.35 + 0.55 * glint + 0.5 * sweep);
    vec3 star = vec3(0.41, 0.92, 1.0);
    vec2 vault = vec2(mod(x + 0.54, 4.2) - 2.1, q.y);
    float arch = length(vec2(abs(vault.x) + 0.93, max(0.0, vault.y + 0.86))) - 3.0;
    float panes = 0.5 + 0.5 * cos(3.0 * vault.x - 1.2 * vault.y) * sin(2.6 * vault.y + time);
    vec3 color = mix(vec3(0.011, 0.016, 0.061), vec3(0.047, 0.18, 0.42), panes);
    float stars = rfStars(q * 1.67, time * 3.0, aa * 1.67) * fine;
    color += star * stars;
    // Meshed wheels recede behind the pierced upper bridge, in two different planes.
    vec2 largeWheel = vec2(mod(x + 0.62, 7.4) - 3.7, q.y + 0.68);
    vec2 pinion = vec2(mod(x - 1.83, 7.4) - 3.7, q.y - 0.51);
    vec4 wheel = rfEscapement(largeWheel / 1.91, drive, 24.0, aa * 0.53);
    vec4 gear = rfEscapement(pinion / 1.04, -drive * 2.0, 12.0, aa);
    vec4 rear = rfEscapement(vec2(mod(x + 3.25, 7.4) - 3.7, q.y + 1.16) / 1.54, -drive, 20.0, aa * 0.65);
    color = mix(color, rear.bgr * vec3(0.22, 0.41, 0.63), rear.a);
    color = mix(color, wheel.rgb * (0.52 + 0.42 * glint), wheel.a);
    color = mix(color, gear.rgb, gear.a);
    float bridge = abs(arch + 0.105) - 0.14;
    float sliver = rfLine(bridge, 0.035, aa);
    float runner = abs(q.y + 0.29 * sin(0.86 * x)) - 1.82 - 0.38 * cos(1.49 * x);
    float fillet = max(rfLine(runner, 0.059, aa), rfLine(runner - 0.19, 0.024, aa) * fine);
    color = mix(color, vec3(0.064, 0.053, 0.105), 1.0 - smoothstep(-aa, aa, bridge));
    color = mix(color, gold, max(sliver, fillet));
    float light = rfLine(arch + 0.11, 0.021, aa) * fine;
    color += light * star * (0.61 + glint + fx.z);
    float glow = light + stars + 0.14 * (wheel.a + gear.a) + 0.27 * (sliver + fillet);
    rfAlloy = max(max(gear.a, wheel.a), max(sliver, fillet));
    // Rotating chapter ring, sunburst engraving, moon phase, minute divisions and blued hands.
    float size = 2.03 + 0.29 * fx.z - 0.23 * fx.y;
    vec2 d = q / size;
    float r = length(d);
    if (r < 1.31 + aa) {
        float pixel = aa / size;
        float a = atan(d.x, d.y + 0.00001);
        float rays = 0.5 + 0.5 * sin(a * 36.0 - r * 4.0 + 2.0 * time);
        float turn = a + 0.52 * fx.z + rfTau * FinishActions.y;
        float mask = 1.0 - smoothstep(1.026 - pixel, 1.026 + pixel, r);
        vec3 face = vec3(0.024, 0.041, 0.12) + vec3(0.062, 0.16, 0.27) * (rays * 0.61 + 0.77 * glint) * (1.0 - smoothstep(0.50, 0.69, r));
        vec2 sky = d - vec2(0, 0.29);
        float moon = max(length(sky) - 0.225, 0.198 - length(sky - vec2(0.14 + 0.079 * cos(time), 0.06)));
        float crescent = 1.0 - smoothstep(-pixel, pixel, moon);
        face += vec3(0.92, 0.81, 0.44) * crescent + star * (0.38 * exp(-10.0 * abs(moon)) + stars);
        float bezel = abs(r - 0.954) - 0.065;
        float band = max(rfLine(bezel, 0.014, pixel), rfLine(r - 0.616, 0.014, pixel));
        float trim = max(rfLine(r - 0.939, 0.042, pixel), rfLine(r - 0.565, 0.009, pixel));
        float ticks = rfLine(sin(turn * 30.0) * 0.026, 0.006, pixel) * rfLine(r - 0.848, 0.037, pixel);
        vec2 numeral = vec2(sin(turn * 6.0) * 0.125, r - 0.741);
        float hour = rfLine(abs(numeral.x) + 0.26 * abs(numeral.y), 0.026, pixel);
        hour = max(hour, rfLine(abs(numeral.y) - 0.083, 0.008, pixel) * rfLine(numeral.x, 0.058, pixel));
        float graduations = max(ticks * fine, hour);
        vec3 brass = rfBrass(0.67 + 0.32 * cos(2.0 * a - 2.0 * time) + 0.21 * sin(85.0 * r));
        face = mix(face, brass, max(trim, graduations));
        face += vec3(1.0, 0.86, 0.50) * band;
        float hands = max(rfClockNeedle(rfTurn(drive) * d, 0.78, 0.053, pixel),
                          rfClockNeedle(rfTurn(2.09 - 2.09 * fx.z + 0.18 * sin(time)) * d, 0.53, 0.067, pixel));
        float second = rfClockNeedle(rfTurn(floor(60.0 * time / rfTau) * rfTau * 0.1) * d, 0.88, 0.022, pixel);
        face = mix(face, vec3(1.0, 0.36, 0.12), second * fine);
        face = mix(face, vec3(0.78, 1.0, 1.0), hands);
        face = mix(face, brass, rfLine(r, 0.091, pixel));
        float orbit = rfLine(r - 1.14, 0.011, pixel) * smoothstep(0.1, 0.3, abs(cos(3.0 * a - time)));
        float jewel = rfLine(rfStar(rfTurn(time) * d - vec2(1.14, 0)), 0.17, pixel * 2.0);
        color = mix(color, face, mask) + star * (jewel + 0.8 * orbit);
        glow = mix(glow, hands + 0.36 * graduations + 0.49 * crescent + 0.36 * band, mask) + jewel + orbit;
        rfAlloy = mix(rfAlloy, max(max(trim, band), graduations), mask);
    }
    color += sweep * vec3(0.42, 0.81, 1.0) * (0.24 + rfAlloy);
    return vec4(color, glow + sweep);
}

// Piecewise linear ridges keep fracture edges sharp at both scales.
float rfRidge(float x, float seed) {
    return mix(rfHash(vec2(floor(x), seed)), rfHash(vec2(floor(x) + 1.0, seed)), fract(x)) - 0.5;
}

// Distances to the closest two inclusions determine the shard, its chipped edge and fracture width.
vec3 rfObsidian(vec2 p) {
    vec2 tile = floor(p);
    vec2 f = p - tile;
    float first = 5.0, second = 5.0, id = 0.0;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            vec2 cell = vec2(i, j);
            float seed = rfHash(tile + cell);
            vec2 pos = cell + 0.09 + 0.82 * vec2(seed, fract(seed * 71.73)) - f;
            float d = dot(pos, pos);
            if (d < first) {
                second = first;
                first = d;
                id = seed;
            } else second = min(d, second);
        }
    }
    return vec3(sqrt(second) - sqrt(first), id, sqrt(first));
}

vec4 rfMoltenCore(vec2 p, float time, vec3 fx, float aa, float fine) {
    vec2 q = vec2(p.x + 3.8, -p.y - 1.35);
    // The crust stays in bind pose. The reservoir behind it shifts with the actual animated view ray.
    vec2 sway = rfViewPosition.xy / max(0.32, length(rfViewPosition));
    float speed = time + rfTau * (FinishDynamics.y / 200.0);
    float reload = FinishActions.y;
    float drain = smoothstep(0.02, 0.29, reload) * (1.0 - smoothstep(0.36, 0.70, reload));
    float surge = smoothstep(0.44, 0.71, reload) * (1.0 - smoothstep(0.73, 1.0, reload));
    float wake = smoothstep(0.05, 0.46, FinishActions.z - 0.012 * abs(q.x)) * (1.0 - smoothstep(0.63, 1.0, FinishActions.z));
    float heat = max(FinishDynamics.x, fx.x) + 0.79 * wake + 1.12 * surge;
    float x = q.x;
    float path = rfRidge(x * 0.46, 11.0) * 1.37 + rfRidge(x * 1.45, 37.0) * 0.62
               + rfRidge(x * 4.3, 18.0) * 0.27 + rfRidge(x * 12.6, 22.0) * 0.11;
    vec2 grain = vec2(rfMist(q * 2.6), rfMist(q * 2.6 + 8.5)) - 0.5;
    vec2 rock = q + 0.23 * grain + 0.066 * vec2(rfMist(q * 9.0), rfMist(q * 9.0 - 73.0));
    vec3 shard = rfObsidian(rock * vec2(0.57, 0.79) + vec2(q.y * 0.19, 0.0));
    float distanceToVein = abs(rock.y - path);
    float width = 0.29 + 0.22 * rfRidge(x * 0.94, 31.0) + 0.14 * rfRidge(x * 2.45, 3.0);
    float trunk = distanceToVein - width;
    float soot = rfMist(q * 0.91 + 2.3);
    float splits = 0.84 * shard.x - (0.018 + 0.079 * soot * soot + 0.043 * exp(-distanceToVein));
    float crack = min(trunk, splits);
    float rim = rfLine(crack - 0.032, 0.019, aa);
    float wall = exp(-7.4 * abs(crack));
    float facet = shard.y * 6.28 + 0.75 * rock.x - 0.83 * rock.y + dot(sway, vec2(1.5, 2.3));
    float gloss = smoothstep(0.26, 1.0, cos(facet + shard.z * 1.1));
    float flake = smoothstep(0.83, 1.0, sin(2.0 * facet + 3.8 * shard.z + grain.x * 0.83));
    vec3 glass = mix(vec3(0.011, 0.008, 0.022), vec3(0.102, 0.077, 0.154), shard.z * 0.67 + 0.37 * soot);
    glass += vec3(0.09, 0.095, 0.17) * (gloss + flake * (0.3 + shard.z)) * (0.5 + 0.46 * shard.y);
    glass += vec3(0.41, 0.40, 0.57) * gloss * (0.31 * wall + 0.64 * rim) * fine;
    // Domain-warped convection: different layers fold over one another under a rigid fracture mask.
    vec2 liquid = q + sway * vec2(3.3, 2.62);
    liquid.y += 0.67 * drain - 0.26 * surge - 0.16 * sin(liquid.x * 1.4 + speed * 2.0 + sway.x * 4.0);
    vec2 eddy = vec2(cos(speed), sin(speed));
    vec2 flow = liquid * vec2(0.82, 1.58);
    vec2 curl = vec2(rfMist(flow + eddy), rfMist(flow * 1.36 - eddy.yx + 7.0));
    vec2 fold = flow + 1.52 * curl + vec2(0.66 * cos(speed * 2.0), 0.96 * sin(speed * 2.0));
    float churn = 0.62 * rfMist(fold) + 0.26 * rfMist(2.39 * fold + eddy) + 0.12 * rfMist(5.7 * flow - eddy);
    float hot = smoothstep(0.31, 0.77, churn + 0.055 * heat);
    float foam = exp(-31.0 * abs(churn - 0.57));
    float ripple = sin(3.9 * liquid.x + 2.9 * liquid.y + 7.7 * churn - 2.0 * speed);
    float wave = 0.057 * ripple + 0.043 * sin(1.7 * liquid.x - 2.0 * speed + sway.y * 5.0);
    float surface = crack + 0.033 - 0.053 * heat + drain * (0.42 + 0.15 * sin(x * 0.61));
    float level = 1.0 - smoothstep(-aa, aa, surface + wave * exp(-2.2 * distanceToVein));
    float molten = level * (1.0 - drain * 0.95);
    float core = smoothstep(0.0, 0.25, -trunk);
    float light = 0.26 + 0.47 * hot + 0.17 * core + 0.18 * foam + 0.23 * heat + 0.081 * ripple;
    vec3 lava = mix(vec3(0.49, 0.008, 0.002), vec3(1.0, 0.19, 0.004), smoothstep(0.10, 0.61, light));
    lava = mix(lava, vec3(1.0, 0.78, 0.045), smoothstep(0.48, 0.89, light));
    lava = mix(lava, vec3(1.0, 0.99, 0.66), smoothstep(0.88, 1.23, light));
    float leakage = (0.36 + 0.46 * hot + 0.47 * heat) * (1.0 - 0.96 * drain);
    vec3 color = glass * (1.0 - 0.81 * smoothstep(0.0, 0.08, -crack));
    color += vec3(1.0, 0.125, 0.006) * leakage * (0.63 * wall + 0.30 * exp(-2.0 * distanceToVein));
    color += vec3(1.0, 0.41, 0.077) * rim * leakage * fine;
    color = mix(color, lava, molten);
    rfAlloy = (0.26 + 0.59 * gloss) * (1.0 - molten);
    return vec4(color, molten * light + leakage * (0.36 * wall + 0.29 * rim));
}

// Stormbreaker. Each fork shares the parent channel at its root. Coarse and fine leaders move at different rates.
float rfLeader(float x, float time) {
    return 0.99 * rfRidge(x * 0.77, 8.0) + 0.41 * rfRidge(x * 2.4, 3.0)
         + 0.29 * rfRidge(x * 5.6 + 0.61 * sin(4.0 * time), 16.0)
         + 0.17 * rfRidge(x * 13.0 + 1.36 * cos(time * 7.0), 1.0)
         + 0.39 * sin(1.06 * x + 2.0 * time);
}

vec4 rfStorm(vec2 p, float time, vec3 fx, float aa, float fine) {
    vec2 q = vec2(p.x + 3.8, -p.y - 1.35);
    float span = abs(q.x);
    float r = length(q);
    float pulse = fx.x * exp(-0.91 * abs(span - 18.0 * FinishActions.x));
    float draw = fx.y * exp(-0.74 * abs(span - 16.0 * (1.0 - FinishActions.y)));
    float flicker = pow(max(0.0, cos(4.0 * time + 0.48 * sin(13.0 * time))), 14.0);
    float strike = 0.18 + 0.47 * flicker + pulse + 0.68 * draw;
    // Curl the anvil cloud into a cyclone over the receiver. Ripples light the underside of the cloud.
    vec2 wind = vec2(cos(time), sin(time));
    vec2 sky = rfTurn((2.75 + 0.42 * sin(time * 2.0) + fx.z) / (1.0 + 0.34 * r * r)) * q;
    vec2 cloud = sky * vec2(0.32, 0.68) + 0.41 * wind;
    float rolls = rfMist(cloud + 0.43 * wind.yx);
    vec2 warp = cloud + vec2(rolls, rfMist(cloud.yx * 1.36 - wind)) * 0.83;
    float vapor = 0.49 * rolls + 0.31 * rfMist(warp * 2.36) + 0.14 * rfMist(warp * 5.49 + wind) + 0.06 * rfMist(warp * 12.4);
    float silver = exp(-17.0 * abs(vapor - 0.49));
    float horizon = 0.5 + 0.5 * sin(0.57 * q.x + q.y * 1.7 + time);
    vec3 blue = vec3(0.024, 0.46, 1.0), violet = vec3(0.41, 0.12, 0.96);
    vec3 skyColor = mix(blue, violet, 0.82 * horizon);
    vec3 color = vec3(0.011, 0.024, 0.086) + skyColor * (0.11 + 0.72 * smoothstep(0.35, 0.74, vapor));
    color += vec3(0.12, 0.44, 0.64) * silver * (0.35 + strike);
    // Two ranges with cold rim light, falling rain and electrical reflections in the valley.
    float ridge = -1.38 + 1.32 * rfRidge(q.x * 0.53, 24.0) + 0.66 * rfRidge(q.x * 1.44, 5.0) + 0.32 * rfRidge(q.x * 4.3, 9.0);
    float mountain = ridge - q.y;
    float back = mountain + 0.34 + 1.2 * rfRidge(q.x * 0.85, 21.0);
    color = mix(color, vec3(0.027, 0.095, 0.24), smoothstep(-aa, aa, back) * 0.78);
    color = mix(color, vec3(0.009, 0.016, 0.065), smoothstep(-aa, aa, mountain));
    float snow = max(rfLine(mountain, 0.024, aa), 0.49 * rfLine(back, 0.027, aa));
    float rain = rfMist(vec2(16.1 * (q.x - q.y * 0.43), q.y * 1.6 + sin(time * 3.0)));
    rain = smoothstep(0.76, 0.98, rain) * (0.44 + 0.43 * sin(q.y * 6.0 + time * 23.0)) * fine;
    color += vec3(0.29, 0.75, 1.0) * (snow * (0.32 + strike) + rain * 0.66);
    float channel = rfLeader(q.x, time);
    float d = abs(q.y - channel);
    float fork = 0.0, corona = 0.0;
    for (int i = 0; i < 2; i++) {
        float dir = i == 0 ? 1.0 : -1.0;
        float u = mod(q.x * dir + 1.72, 3.6);
        float k = q.x - u * dir;
        float split = dir * u * (0.58 + 0.31 * rfRidge(k, 6.0)) + min(1.0, u * 3.0) * (0.62 * rfRidge(u * 2.3, floor(k * 2.0)) + 0.24 * rfRidge(u * 7.8, 41.0));
        float b = abs(q.y - mix(channel, rfLeader(k, time), smoothstep(0.0, 0.81, u)) - split);
        float fade = 1.0 - smoothstep(0.41, 3.48, u);
        fork += rfLine(b, 0.027 * fade, aa) * fade;
        corona += exp(-6.0 * b) * fade;
    }
    float arc = rfLine(d, 0.033 + 0.052 * strike, aa) + 0.87 * fork * fine;
    float aura = exp(-3.71 * d) * (0.76 + strike) + 0.48 * corona;
    // A rotating, three-armed eye of plasma. The center opens during inspection and compresses on reload.
    vec2 core = q / (1.08 + 0.38 * fx.z - 0.35 * fx.y + 0.18 * fx.x);
    float len = length(core);
    float phase = atan(core.y, core.x + 0.00001) * 3.0 + time * 4.0 + len * 5.7 + vapor * 3.0;
    float field = exp(-1.67 * abs(len - 1.02)) * (0.19 + 0.81 * smoothstep(0.16, 1.0, cos(phase)));
    float eye = length(core * vec2(0.67, 1.38));
    float flare = exp(-3.9 * eye) + exp(-6.6 * abs(core.y) - 0.83 * abs(core.x)) * 0.55;
    vec3 ion = mix(vec3(0.026, 0.48, 1.0), vec3(0.17, 0.95, 1.0), 0.51 + 0.49 * sin(span - 3.0 * time));
    color += ion * aura + vec3(0.034, 0.62, 1.0) * (field + flare) * (1.2 + strike);
    color += vec3(0.82, 0.98, 1.0) * (arc * (0.84 + strike) + flare + 0.37 * field * field);
    rfAlloy = snow * 0.68;
    return vec4(color, arc + aura * 0.47 + 0.19 * snow + field * 0.66 + flare + 0.23 * strike * silver);
}

// Chaos Gate. A staggered triangular lattice gives regular hexagons, including across seams.
vec2 rfHoneycomb(vec2 p) {
    const vec2 spacing = vec2(1.0, 1.7320508);
    vec2 a = mod(p, spacing) - 0.5 * spacing;
    vec2 b = mod(p + spacing * 0.5, spacing) - 0.5 * spacing;
    vec2 cell = dot(a, a) < dot(b, b) ? a : b;
    vec2 h = abs(cell);
    return vec2(0.5 - max(h.x, dot(h, vec2(0.5, 0.8660254))), rfHash(floor(2.0 * (p - cell) + 0.5)));
}

// A distant body is lit on the side facing the disk and stretched into a tidal tail as it falls.
vec4 rfInfall(vec2 p, float phase, float seed, float aa) {
    float u = fract(phase + seed);
    float radius = 1.02 + 10.4 * (1.0 - u * u);
    float angle = 8.2 * seed + u * (2.7 + 4.6 * u);
    vec2 orbit = vec2(cos(angle), sin(angle));
    vec2 center = orbit * radius * vec2(1.0, 0.31);
    vec2 tangent = normalize(vec2(-orbit.y, orbit.x * 0.31) - 0.32 * orbit);
    vec2 delta = p - center;
    float size = (0.14 + 0.27 * seed) * (1.0 - 0.67 * u * u);
    float tail = max(0.0, -dot(delta, tangent));
    float d = length(delta);
    float wake = exp(-1.67 * tail - 12.0 * abs(dot(delta, vec2(-tangent.y, tangent.x)))) * step(0.0, -dot(delta, tangent));
    vec2 uv = delta / size;
    float z = sqrt(max(0.0, 1.0 - dot(uv, uv)));
    float lit = clamp(0.27 * z - dot(uv, normalize(center)), 0.0, 1.0);
    float rim = 1.0 - smoothstep(0.04, 0.58, z);
    float surface = 0.76 + 0.24 * sin(uv.y * 14.0 + uv.x * 4.0 + seed);
    vec3 tint = mix(vec3(0.19, 0.83, 1.0), vec3(1.0, 0.25, 0.73), seed);
    vec3 planet = vec3(0.027, 0.012, 0.085) + tint * (surface * lit + 0.56 * rim) + 0.8 * lit * rim;
    float body = 1.0 - smoothstep(size - aa, size + aa, d);
    float fade = smoothstep(0.0, 0.11, u) * (1.0 - smoothstep(0.93, 1.0, u));
    return vec4(mix(tint, planet, body), max(body, wake * (0.39 + u * 0.5)) * fade);
}

vec4 rfChaosGate(vec2 p, float time, vec3 fx, float aa, float fine) {
    vec2 q = vec2(p.x + 3.8, -p.y - 1.35);
    float growth = FinishDynamics.x;
    float radius = 0.99 + 0.77 * growth + 0.09 * fx.z;
    float power = 1.0 + 0.53 * growth + 0.65 * fx.x;
    // The sync tear displaces all layers together. Its red and blue echoes split at the edges.
    float field = floor(time * 20.0);
    float row = floor(q.y * 8.0);
    float line = rfHash(vec2(row, field));
    float tear = smoothstep(0.923 - 0.10 * fx.x, 1.0, line);
    q.x += (rfHash(vec2(row + 41.0, field)) - 0.5) * tear * (0.92 + 1.23 * fx.x);
    vec2 plane = rfTurn(-0.135 + 0.055 * sin(time) + 0.23 * fx.z - 0.11 * fx.y) * q;
    vec2 h = plane / radius;
    float r = max(0.001, length(h));
    float a = atan(h.y, h.x + 0.00001);
    float lens = 1.0 / max(0.94, r * r);
    vec2 sky = rfTurn(0.51 * lens) * q * (1.0 - 1.45 * lens);
    vec2 drift = vec2(sin(time), cos(time));
    vec2 cloudUV = sky * vec2(0.24, 0.57) + 0.42 * drift;
    float fog = rfMist(cloudUV) * 0.64 + rfMist(2.75 * cloudUV - drift) * 0.36;
    float hue = smoothstep(-0.8, 0.85, 0.52 * sky.y - 0.07 * sky.x + 0.51 * sin(0.64 * sky.x + time));
    vec3 blue = vec3(0.035, 0.51, 1.0), rose = vec3(1.0, 0.045, 0.54);
    vec3 tint = mix(blue, rose, hue);
    vec3 color = vec3(0.032, 0.009, 0.084) + tint * smoothstep(0.24, 0.86, fog) * 0.63;
    vec2 grid = sky * 0.47 + vec2(0.12, 0.29);
    vec2 cell = rfHoneycomb(grid);
    float split = 0.022 + tear * 0.073;
    float edge = rfLine(cell.x - 0.037, 0.009, aa * 0.57);
    float voltage = 0.5 + 0.5 * cos(cell.y * rfTau + time * 2.0 - 0.53 * r);
    float signal = smoothstep(0.5, 1.0, voltage) + fx.y + fx.x;
    vec3 ghosts = blue * rfLine(rfHoneycomb(grid + vec2(split, 0)).x - 0.037, 0.009, aa * 0.55)
                + rose * rfLine(rfHoneycomb(grid - vec2(split, 0)).x - 0.037, 0.009, aa * 0.55);
    color *= (0.29 + 0.7 * smoothstep(0.01, 0.075, cell.x)) * (0.51 + 0.78 * cell.y);
    color += (ghosts * 0.67 + tint * edge) * (0.23 + signal) * fine + tint * signal * exp(-13.0 * cell.x) * 0.37;
    float dust = rfStars(sky * 1.06, time * 3.0, aa) + 0.55 * rfStars(sky * 2.47, -time * 5.0, aa * 2.47);
    color += vec3(0.69, 0.79, 1.0) * dust * fine;
    float glow = (dust + 0.53 * signal * edge) * fine;
    for (int i = 0; i < 4; i++) {
        vec4 body = rfInfall(plane, time * (i < 2 ? 1.0 : 2.0) / rfTau, 0.12 + float(i) * 0.235, aa);
        color = mix(color, body.rgb, body.a);
        glow += body.a * 0.49;
    }
    // Background streamlines wind faster near the capture radius. The central shadow masks them.
    vec2 rings = vec2(r - 0.14 * sin(3.0 * a - 2.0 * time), a + 2.7 * r - 3.0 * time);
    float filaments = rfMist(vec2(9.0 * rings.x, 1.9 * sin(rings.y))) * rfMist(h * 3.1 + drift);
    float spiral = exp(-0.47 * abs(r - 1.4)) * filaments;
    float shadow = 1.0 - smoothstep(0.975 - aa, 0.98 + aa, r);
    color = mix(color + vec3(0.49, 0.08, 1.0) * spiral * power, vec3(0.007, 0.001, 0.019), shadow);
    glow *= 1.0 - shadow;
    // Far half of the disk bends into two arcs. The near half passes in front of the shadow.
    float stretch = mix(0.96, 0.74, smoothstep(-0.4, 0.7, h.y));
    float bend = length(h * vec2(1.0, stretch)) - 1.10;
    float lanes = 0.54 + 0.46 * sin(78.0 * bend + 3.0 * sin(3.0 * a - 4.0 * time));
    float arc = exp(-10.0 * abs(bend)) * (0.41 + 0.66 * lanes) * (0.59 + 0.42 * sin(a));
    float photon = rfLine(r - 0.992, 0.014, aa / radius) + 0.3 * exp(-23.0 * abs(r - 0.99));
    float x = h.x;
    float depth = 0.24 / (1.0 + x * x * 0.33);
    float y = (h.y + depth + 0.026 * sin(2.3 * x - time * 2.0)) / (0.16 + 0.023 * abs(x));
    float falloff = exp(-0.072 * x * x);
    float streak = rfMist(vec2(1.2 * x + 2.9 * cos(time * 2.0), 6.2 * y + 1.3 * sin(time * 2.0)));
    float lane = 0.5 + 0.5 * cos(y * 16.0 + 2.5 * sin(x * 1.6 - time * 4.0) + streak * 3.0);
    float disk = exp(-1.65 * abs(y)) * (0.92 + lane + streak) * falloff;
    float haze = exp(-0.53 * abs(y)) * (0.18 + 0.87 * streak) * exp(-0.24 * abs(x));
    float flare = (arc + disk + photon * 0.56) * power;
    float highlights = smoothstep(0.85, 2.2, flare) * (0.59 + 0.31 * lane);
    color += vec3(0.51, 0.045, 1.0) * power * (haze + arc + 0.38 * exp(-3.6 * abs(bend)));
    color += mix(vec3(0.83, 0.27, 1.0), vec3(0.37, 0.31, 1.0), smoothstep(-2.0, 1.0, h.x)) * flare;
    color += vec3(1.0, 0.89, 1.0) * (highlights + photon * 0.56);
    float scope = rfLine(r - 1.91 - 0.21 * fx.z, 0.008, aa) * smoothstep(0.12, 0.24, abs(sin(3.0 * a + time)));
    float bits = tear * step(0.55, rfHash(vec2(floor(q.x * 1.75), row + field)));
    vec2 stream = vec2(6.4 * sin(1.3 * log(1.0 + r) + 2.0 * time), sin(5.0 * a - r * 1.8 + time) * 7.0);
    float speck = smoothstep(0.78, 0.98, rfMist(stream)) * exp(-0.28 * r) * (1.0 - shadow);
    color += vec3(0.68, 0.47, 1.0) * speck * power * fine;
    glow += speck * fine;
    color += fine * (vec3(0.78, 0.76, 1.0) * scope * 0.71 + tint * bits * 0.83);
    color *= 1.0 - fine * 0.10 * (0.5 + 0.5 * cos(q.y * 47.0 + time * 3.0));
    rfAlloy = 0.42 * edge * (1.0 - shadow);
    return vec4(color, glow + flare + haze * 0.45 + fine * (bits + 0.3 * scope));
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
    else if (style == 4) paint = rfRegalia(p, time, fx, aa, fine);
    else if (style == 5) paint = rfSakuraMoon(p, time, fx, aa, fine);
    else if (style == 6) paint = rfClockwork(p, time, fx, aa, fine);
    else if (style == 7) paint = rfStorm(p, time, fx, aa, fine);
    else if (style == 8) paint = rfChaosGate(p, time, fx, aa, fine);
    else paint = rfMoltenCore(p, time, fx, aa, fine);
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
            float wave = rfStageWave(cell.x * 1.35 - 4.0);
            float sweep = rfLine(cell.x + 24.0 * FinishActions.y - 12.0, 1.25, 1.1) * fx.y;
            float h = 1.55 + 1.09 * sin(cell.x * 1.41 + 4.0 * time) + 1.6 * sweep;
            float meters = step(5.0, column) * step(column, 8.0) * step(abs(cell.y), h);
            float cap = column == 0.0 ? 1.0 : (column == 3.0 ? 1.0 : 2.0);
            float heart = step(column, 3.0) * step(column - 3.0, cell.y) * step(cell.y, cap);
            float size = 0.38 + 0.10 * max(wave, 0.0) + 0.30 * min(wave, 0.0);
            float led = 1.0 - smoothstep(-aa * 4.0, aa * 4.0, rfBox(fract(uv) - 0.5, vec2(size)));
            shape = max(heart, meters) * led;
            float hue = mix(0.57 + 0.043 * cell.x - time / rfTau, 0.93, heart);
            tint = rfSpectrum(hue + 0.35 * wave);
            float glint = heart * rfLine(cell.x + cell.y - 3.0 * sin(time * 2.0), 0.55, 0.5);
            tint = mix(tint, vec3(1.0), max(sweep, glint * (0.28 + 0.64 * fx.z)));
        } else {
            float arrival = float(sprite.y - 1) / 30.0;
            float wave = rfStagePulse(arrival);
            tint = rfSpectrum(1.17 - 0.78 * arrival + 0.045 * sin(time + seed) + 0.35 * wave);
            shape = rfLine(abs(q.x) + abs(q.y), 0.42 + 0.46 * wave, aa);
        }
        return vec4(tint * (1.11 + 0.21 * fx.z), shape);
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
    } else if (style == 4) {
        if (mainGlyph) return rfCrown(q, time, fx, aa);
        float phase = 2.0 * time - 0.85 * floor(float(sprite.y - 1) * 0.5);
        vec2 spark = q * vec2(1.0, 0.67);
        float spike = rfLine(rfStar(spark), 0.56, aa * 1.8);
        float diamond = rfLine(abs(spark.x) + abs(spark.y) - 0.5, 0.065, aa);
        shape = max(spike, diamond * max(fx.x, fx.z));
        tint = mix(vec3(1.0, 0.58, 0.035), vec3(1.0, 1.0, 0.77), 0.5 + 0.5 * sin(phase));
    } else if (style == 5) {
        if (mainGlyph) return rfSakuraCrest(q, time, fx, aa);
        vec2 petal = rfTurn(seed + 2.0 * time + 0.74 * sin(seed + 3.0 * time)) * q;
        petal.x *= 1.55 + 0.62 * sin(seed + 4.0 * time);
        float edge = length(vec2(petal.x, petal.y * 0.71)) - 0.54 - 0.14 * petal.y;
        float split = petal.y - 0.54 - 1.23 * abs(petal.x);
        shape = 1.0 - smoothstep(-aa, aa, max(edge, split));
        tint = mix(vec3(0.98, 0.12, 0.38), vec3(1.0, 0.91, 0.91), smoothstep(-0.64, 0.69, petal.y));
    } else if (style == 6) {
        if (mainGlyph) {
            // Armillary sphere with a sun, two independently tilted rings and a small moon.
            vec2 ring = rfTurn(time + 0.64 * fx.z) * q;
            vec2 outer = rfTurn(-time * 2.0 + rfTau * FinishActions.y) * q;
            float latitude = length(ring * vec2(1.0, 2.4 + 0.68 * sin(2.0 * time)));
            float meridian = length(outer * vec2(2.3, 1.0));
            float armillary = max(rfLine(latitude - 0.92, 0.033, 1.85 * aa), rfLine(meridian - 0.82, 0.038, 1.6 * aa));
            float sun = rfLine(r, 0.197, aa) + rfLine(rfStar(ring), 0.49, 2.0 * aa);
            float moon = rfLine(length(outer - vec2(0.0, 0.82)), 0.081, aa);
            shape = max(max(armillary, moon), max(rfLine(r - 0.64, 0.021, aa), sun));
            tint = mix(rfBrass(0.72 + 0.28 * sin(6.0 * ring.x + time)), vec3(0.61, 0.98, 1.0), max(moon, min(1.0, sun)));
        } else {
            vec2 shard = rfTurn(seed + time) * q;
            shape = rfLine(abs(shard.x) + 0.48 * abs(shard.y), 0.36, aa);
            tint = rfBrass(0.66 + 0.31 * sign(shard.x) * cos(time * 3.0 + seed));
        }
    } else if (style == 7) {
        // U carries the local discharge strength, including the weaker return stroke.
        float charge = clamp(q.x, 0.0, 1.0);
        float h = abs(q.y);
        float core = rfLine(h, 0.039 + 0.047 * charge, clamp(0.54 * fwidth(q.y), 0.012, 0.23));
        float halo = exp(-h * (6.6 - 2.6 * charge));
        shape = (core + halo * (0.43 + 0.40 * charge)) * smoothstep(0.0, 0.57, charge);
        tint = mix(vec3(0.046, 0.28, 0.94), vec3(0.78, 0.98, 1.0), halo * (0.24 + 0.76 * charge));
    } else if (style == 8) {
        vec2 rot = rfTurn(seed - time * 2.0) * q;
        float hex = max(abs(rot.x), dot(abs(rot), vec2(0.5, 0.8660254)));
        shape = sprite.y % 4 == 0 ? rfLine(hex - 0.67, 0.073, aa) : rfLine(rfStar(rot), 0.75, aa * 1.7);
        tint = mix(vec3(0.19, 0.78, 1.0), vec3(1.0, 0.15, 0.86), 0.5 + 0.5 * sin(3.0 * time + seed));
        tint += 0.63 * exp(-3.6 * r);
    } else {
        vec2 ember = rfTurn(0.45 * sin(2.0 * time + seed)) * q;
        float shard = max(abs(ember.x + 0.32 * ember.y), abs(ember.y) * 0.45) + 0.14 * abs(ember.y);
        shape = rfLine(shard, 0.35, aa) + 0.28 * exp(-3.0 * r);
        tint = mix(vec3(1.0, 0.12, 0.013), vec3(1.0, 0.92, 0.34), smoothstep(-0.47, 0.31, -ember.y + FinishDynamics.x * 0.3));
    }
    return vec4(tint * (1.11 + 0.54 * fx.x + 0.21 * fx.z), min(1.0, shape));
}
