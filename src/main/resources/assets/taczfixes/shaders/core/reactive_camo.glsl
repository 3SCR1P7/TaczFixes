// Projected finishes share a single clock with their floating ornaments.
#define TACZFIXES_REACTIVE_FINISH
uniform vec3 FinishActions; // normalized time since kill, reload and inspect
uniform vec2 FinishDynamics; // charge and flow ticks, or daylight and draw phase for light-reactive finishes
vec3 rfViewPosition = vec3(0.0);
vec3 rfViewNormal = vec3(0.0, 0.0, 1.0);
float rfCandyCoat = 0.0; // Masked by paint coverage and stickers after dispatch.
bool rfNightCoat = false;
vec4 rfMoonLight = vec4(0.0);
uniform mat4 MoonFrame;
uniform mat4 ModelViewMat;
#ifndef TACZFIXES_SCENE_LIGHTS
uniform mat4 ProjMat;
#endif
const float rfTau = 6.2831853;
float rfOrnamentEmission = 1.0;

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
vec4 rfCrown(vec2 q, float time, vec3 fx, float aa, float retract) {
    vec2 p = vec2(q.x, q.y * 0.5);
    float x = abs(p.x);
    float fold = smoothstep(0.0, 0.78, retract);
    float tilt = 0.31 + 0.042 * sin(2.0 * time) + 0.17 * fx.z;
    tilt = mix(tilt, 0.065, fold);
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
    // Hinge the two banks of feathers down about their roots as the halo tips edge-on.
    vec2 vane = rfTurn(1.02 * fold) * vec2(x - 0.33 + 0.24 * fold, p.y);
    float u = vane.x / (0.37 + 0.31 * open);
    float height = vane.y - (0.10 + 0.16 * open) * u - 0.089 * u * u;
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
    float pin = rfLine(rfStar(vane - vec2(0.36, 0.0)), 0.076 + 0.062 * fx.x, aa * 2.0);
    float shape = max(max(max(wing, bevel), max(shock, pin)), max(rings, radiant));
    vec3 tint = mix(vec3(1.0, 0.46, 0.016), vec3(1.0, 0.86, 0.21), max(bevel, max(orbit, glint)));
    tint = mix(tint, vec3(1.0, 1.0, 0.86), max(max(sun, star), max(pin, rings * glint)));
    if (retract > 0.0) {
        float seam = p.y - mix(0.59, -0.59, smoothstep(0.34, 1.0, retract));
        tint += vec3(0.66, 0.54, 0.29) * rfLine(seam, 0.04, aa);
        shape *= 1.0 - smoothstep(-0.065, 0.065, seam);
    }
    return vec4(tint * (1.15 + 0.35 * fx.x), shape);
}

// Fold a single notched petal into a five-petal blossom. The cut at the tip
// stays visible on the large crest, while the small inlays lose it at distance.
float rfSakuraFlower(vec2 p, float turn, float aa, float spread) {
    float sector = rfTau / 5.0;
    float angle = mod(atan(p.y, p.x + 0.00001) + turn, sector) - 0.5 * sector;
    vec2 petal = length(p) * vec2(cos(angle), abs(sin(angle)));
    petal.x -= spread;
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
        float blossom = rfSakuraFlower(petal, bud * 2.4 + 0.21 * sin(time + bud), aa / scale, 0.0) * fine;
        float core = rfLine(length(petal), 0.18, aa / scale) * fine;
        vec3 silk = mix(vec3(0.91, 0.08, 0.34), vec3(1.0, 0.86, 0.89), smoothstep(0.12, 0.86, length(petal)));
        color = mix(color, silk, blossom);
        color = mix(color, ivory, core);
        glow += blossom * (0.27 + 0.50 * fx.z) + core;
    }
    color += vec3(0.90, 0.28, 0.19) * surge + vec3(0.22, 0.12, 0.04) * fx.y * disk;
    return vec4(color, glow + surge + 0.42 * fx.y * disk);
}

vec4 rfSakuraCrest(vec2 q, float time, vec3 fx, float aa, float retract) {
    float wane = smoothstep(0.0, 0.72, retract);
    float gust = smoothstep(0.18, 0.95, retract);
    float radius = 0.72 + 0.055 * fx.x - 0.09 * fx.y;
    float outer = length(q) - radius;
    float inner = length(q - vec2(0.29, 0.18) * (1.0 - wane)) - radius * (0.93 + 0.13 * wane);
    float crescent = 1.0 - smoothstep(-aa, aa, max(outer, -inner));
    float halo = rfLine(outer - 0.11, 0.017, aa) * smoothstep(-0.06, 0.12, inner) * (1.0 - wane);
    vec2 bud = (q - vec2(0.22, 0.12) * (1.0 - gust)) / mix(0.44 + 0.21 * fx.z + 0.07 * fx.x, 0.40, gust);
    float petals = rfSakuraFlower(bud, time + rfTau * FinishActions.y + 1.67 * gust, 2.0 * aa, 1.14 * gust);
    float heart = rfLine(length(bud), 0.15, 2.0 * aa) * (1.0 - gust);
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

// Legend finishes use CamoCombat for shot impulse, evolving streak and sustained fire.
const vec3 rfIce = vec3(0.29, 0.68, 1.0);

vec3 rfStages() {
    return smoothstep(vec3(0.0, 2.0, 4.0), vec3(1.0, 3.0, 5.0), vec3(CamoCombat.y));
}

// One cycle per five seconds, phase locked to the vanes in LegendOrnaments.
// x = opening, y = release, z = distance travelled by the scan front.
vec3 rfOrbitalCycle(float t) {
    float phase = fract(2.0 * t / rfTau);
    float open = smoothstep(0.08, 0.38, phase) * (1.0 - smoothstep(0.57, 0.93, phase));
    float release = smoothstep(0.34, 0.43, phase) * (1.0 - smoothstep(0.50, 0.71, phase));
    return vec3(open, release, smoothstep(0.36, 0.88, phase));
}

// A rotating night hemisphere seen through the iris. Its terminator, clouds and
// city lights drift at different rates under the stationary mechanical aperture.
vec3 rfOrbitalPlanet(vec2 p, float t, float aa, float fine, float energy) {
    float r = length(p);
    float z = sqrt(max(0.0, 1.0 - dot(p, p)));
    vec2 uv = p / (0.61 + z) + vec2(0.47 * sin(t), 0.22 * cos(t));
    float terrain = rfMist(uv * 3.2) + 0.38 * rfMist(uv * 8.0);
    float land = smoothstep(0.61, 0.78, terrain);
    float clouds = rfMist(uv * vec2(4.3, 12.0) + vec2(sin(2.0 * t), 0.0));
    vec3 sun = vec3(cos(t), sin(t), -0.18);
    float day = smoothstep(-0.38, 0.56, dot(vec3(p, z), sun));
    vec3 planet = mix(vec3(0.015, 0.14, 0.61), vec3(0.02, 0.76, 0.85), land);
    planet = mix(planet, vec3(0.75, 0.93, 1.0), smoothstep(0.51, 0.81, clouds));
    planet *= 0.35 + 0.65 * day;
    float cities = smoothstep(0.73, 0.92, rfMist(uv * 27.0)) * land * (1.0 - day) * fine;
    planet += vec3(1.0, 0.63, 0.16) * cities;
    float air = smoothstep(0.63, 1.0, r) * (0.26 + 0.74 * day);
    return planet + vec3(0.27, 0.84, 1.0) * air * energy + rfIce * rfLine(r - 0.96, 0.04, aa);
}

// The recessed projector and the feed lines share the same receiver coordinates.
vec4 rfOrbitalVerdict(vec2 p, float t, vec3 fx, float aa, float fine) {
    vec3 stage = rfStages();
    vec3 cycle = rfOrbitalCycle(t);
    float shot = CamoCombat.x;
    float heat = CamoCombat.z;
    float opening = max(cycle.x, fx.z) * (1.0 - fx.y);
    float burst = max(cycle.y, fx.x) * (1.0 - fx.y);
    float charge = (1.0 - 0.86 * fx.y) * (0.45 + 0.28 * stage.x + 0.24 * stage.z + 0.38 * heat + 0.43 * opening);
    vec2 q = vec2(p.x, abs(p.y));
    float distanceAlong = abs(p.x) + 0.43 * q.y;
    float scan = exp(-0.97 * abs(distanceAlong - 24.0 * cycle.z)) * opening;
    float lock = exp(-1.54 * abs(distanceAlong - 17.0 * (1.0 - smoothstep(0.12, 0.61, FinishActions.z)))) * fx.z;
    float surge = exp(-0.54 * abs(distanceAlong - 26.0 * FinishActions.x)) * fx.x;
    vec3 ice = mix(rfIce, vec3(0.07, 1.0, 0.94), 0.5 + 0.5 * cos(0.5 * p.x - 2.0 * t));
    vec3 gold = vec3(1.0, 0.68, 0.22);
    float rail = q.y - 0.36 - 0.57 * smoothstep(1.8, 2.38, abs(q.x));
    float ramp = clamp((q.y - 0.67) * 1.47, 0.0, 1.74);
    vec2 plate = vec2(q.x - ramp, q.y + 0.29);
    vec2 cell = mod(plate + vec2(2.6, 1.34), vec2(6.3, 2.68)) - vec2(3.15, 1.34);
    vec2 bevel = vec2(3.15, 1.34) - abs(cell);
    float edge = min(min(bevel.x, bevel.y), (bevel.x + bevel.y - 0.36) * 0.71);
    float seam = rfLine(edge, 0.058, aa);
    float lip = rfLine(edge - 0.124, 0.035, aa);
    float joint = rfLine(rail, 0.227 + 0.07 * heat, aa);
    float foil = rfLine(rail + 0.25, 0.048, aa) + rfLine(rail - 0.29, 0.021, aa);
    float gap = rfLine(abs(cell.x + 1.93) - 0.57, 0.07, aa);
    float slot = rfLine(cell.x + 1.93, 0.57, aa) * rfLine(cell.y + 0.62, 0.14, aa);
    float vents = slot * smoothstep(-0.2, 0.1, sin(27.0 * (cell.x - 0.44 * cell.y))) * fine;
    float sheen = 0.5 + 0.5 * sin(0.55 * q.x - q.y * 1.3 + t);
    vec3 ceramic = mix(vec3(0.22, 0.29, 0.39), vec3(0.80, 0.87, 0.94), 0.28 + 0.52 * sheen);
    ceramic += lip * 0.16 - 0.095 * smoothstep(0.4, 1.35, cell.y);
    vec3 trim = mix(vec3(0.26, 0.36, 0.51), vec3(0.88, 0.94, 1.0), 0.25 + 0.75 * sheen);
    vec3 dark = vec3(0.026, 0.064, 0.121);
    float armor = max(seam, max(joint, max(vents, 0.86 * smoothstep(1.75, 2.0, q.y))));
    vec3 color = mix(ceramic, dark, armor);
    float inlay = clamp(foil + lip * 0.54 + slot * gap + rfLine(q.y - 2.1, 0.06, aa), 0.0, 1.0);
    color = mix(color, trim, inlay);
    float flow = 0.5 + 0.5 * cos(1.28 * q.x + 4.0 * t);
    float wave = exp(-0.43 * abs(q.x - 10.0 + 30.0 * (1.0 - shot))) * smoothstep(0.0, 0.13, shot);
    float refill = exp(-0.54 * abs(q.x - 17.0 + 37.0 * FinishActions.y)) * fx.y;
    float front = scan + surge + lock + wave + refill;
    float strip = rfLine(rail, 0.055 + 0.062 * wave, aa);
    float glow = (strip + vents * 0.53 + 0.14 * joint) * (charge + 0.48 * flow * flow + front);
    // A star chart opens beneath the armour in the wake of the travelling scan.
    float window = 1.0 - smoothstep(0.93 - aa, 1.14 + aa, q.y - opening * 0.71);
    float hull = smoothstep(1.66, 2.27, q.y);
    float sky = (window * (0.41 + 0.50 * opening) + hull * (0.52 + 0.28 * opening))
              * (1.0 - 0.8 * max(seam, inlay));
    vec2 drift = vec2(cos(t), sin(t));
    vec2 mapUV = p * vec2(0.32, 0.78) + 0.43 * drift;
    float vapor = rfMist(mapUV) + 0.39 * rfMist(mapUV * 2.9 - drift);
    float aurora = 0.55 * sin(0.53 * p.x + 2.0 * t) + 0.33 * sin(p.x - 3.0 * t);
    float curve = mod(p.y - aurora - 0.63 * (vapor - 0.62) + 1.8, 3.6) - 1.8;
    float veil = exp(-3.7 * abs(curve)) * (0.32 + 0.68 * vapor);
    vec3 night = mix(vec3(0.013, 0.029, 0.14), vec3(0.15, 0.24, 0.83), smoothstep(0.27, 1.0, vapor));
    night += mix(vec3(0.40, 0.24, 1.0), ice, flow) * veil;
    float stars = rfStars(p * 1.05 + 0.29 * drift, 5.0 * t, aa) * fine;
    float grid = rfLine(min(abs(fract(mapUV.x + 0.5) - 0.5), abs(fract(mapUV.y + 0.5) - 0.5)), 0.018, aa * 0.43);
    // Stagger the shooting stars by row. The tails cross moving parts in bind space.
    float row = floor((p.y + p.x * 0.26) / 3.7);
    float offset = rfHash(vec2(row, 8.0));
    float along = mod(p.x + 63.0 * t / rfTau + 21.0 * offset, 21.0) - 10.5;
    float crossTrack = mod(p.y + p.x * 0.26, 3.7) - 1.12 - offset * 1.31;
    float trail = smoothstep(-0.08, 0.08, along) * exp(-0.64 * max(along, 0.0));
    float meteor = trail * rfLine(crossTrack, 0.041, aa)
                 + rfLine(rfStar(vec2(along, crossTrack)), 0.39, aa * 1.45);
    night += mix(rfIce, vec3(1.0), fine) * meteor + vec3(0.16, 0.26, 0.78) * trail * exp(-5.0 * abs(crossTrack));
    color = mix(color, night + stars + ice * grid * fine * (0.11 + 0.31 * fx.z), min(1.0, sky));
    glow += sky * (0.22 * veil + 0.64 * stars + meteor) + front * (0.36 * lip + 0.41 * seam + 0.12);
    color += ice * glow + vec3(0.83, 0.93, 1.0) * front * joint;
    color += gold * (lock + 0.51 * surge + stage.y * 0.33) * (foil + vents);

    float r = length(p);
    float angle = atan(p.y, p.x + 0.00001);
    float spin = angle - t - 0.67 * fx.y - 0.86 * opening - 0.54 * shot;
    float iris = 1.0 - smoothstep(1.23 - aa, 1.23 + aa, r);
    float teeth = smoothstep(-0.66, -0.33, cos(12.0 * spin)) * fine;
    float plateRing = rfLine(r - 1.11, 0.13, aa) * (0.28 + 0.72 * teeth);
    float radius = 0.54 + 0.22 * opening + 0.08 * fx.z - 0.27 * fx.y;
    float rim = rfLine(r - 1.28, 0.047, aa) + rfLine(r - radius - 0.07, 0.030, aa);
    float vane = smoothstep(-0.4, 0.2, cos(6.0 * (angle + 1.2 * r + 2.0 * t + opening)));
    float blades = rfLine(r - 0.91, 0.062, aa) * vane;
    float power = charge + 0.42 * fx.x + 0.41 * shot;
    float halo = rfLine(r - radius, 0.057, aa) * (0.56 + 0.44 * sin(3.0 * angle + 4.0 * t));
    vec2 sun = p - radius * drift;
    float glint = exp(-5.2 * rfStar(sun)) + 0.43 * exp(-13.0 * abs(sun.y) - 1.18 * abs(sun.x));
    float core = glint + (0.31 * burst + 0.19 * shot) * exp(-6.0 * abs(r - radius));
    float pulse = rfLine(r - 3.6 * sqrt(FinishActions.x), 0.044, aa) * fx.x;
    float reactor = (core + halo + blades * 0.72) * power;
    color = mix(color, dark + vec3(0.09, 0.26, 0.56) * exp(-r * r), iris);
    if (r < radius + aa) {
        vec3 planet = rfOrbitalPlanet(p / radius, t, aa / radius, fine, power);
        color = mix(color, planet, 1.0 - smoothstep(radius - aa, radius + aa, r));
    }
    color = mix(color, rfTitanium(2.0 * angle + t), plateRing);
    color = mix(color, trim, min(1.0, rim));
    float brackets = rfLine(r - 1.43 - 0.24 * opening, 0.069, aa) * smoothstep(0.33, 0.54, cos(4.0 * spin));
    float flare = exp(-12.0 * abs(p.y) - 0.32 * abs(p.x)) * (burst + fx.z * 0.28)
                * smoothstep(0.37 * radius, 1.2 * radius, r) * 1.4;
    color += gold * (brackets * (0.51 + opening) + glint) + ice * (reactor + pulse + flare) + vec3(0.98) * core * power;
    glow = glow * (1.0 - iris) + reactor + pulse + flare + 0.52 * brackets;
    rfAlloy = clamp(0.9 * inlay + 0.71 * plateRing + rim + 0.32 * armor, 0.0, 1.0);
    return vec4(color, glow);
}

// Cherry Soda. Each half of a lacquer facet reflects at a different angle.
vec2 rfSodaFacet(vec2 uv, vec3 reflected, float t, float aa) {
    vec2 grid = mat2(1.0, 0.32, -0.55, 1.04) * uv;
    vec2 q = fract(grid);
    float seed = rfHash(floor(grid));
    if (seed > 0.5) q.x = 1.0 - q.x;
    float cut = q.x - q.y;
    float phase = rfTau * seed + step(0.0, cut) * 2.39;
    vec2 tilt = vec2(cos(phase), sin(phase));
    float path = dot(reflected.xy, tilt) + 0.64 * reflected.z
               + 0.44 * dot(q - 0.5, tilt) + 0.11 * sin(t + phase);
    float band = 0.5 + 0.5 * cos(4.6 * path + phase);
    float bevel = rfLine(cut, 0.012, aa) * smoothstep(0.61, 0.98, band);
    float foil = smoothstep(0.66, 1.0, band);
    return vec2(band, foil * foil + 0.43 * bevel);
}

vec2 rfNacre(vec2 uv, vec3 reflected, float t, float aa) {
    vec2 grid = mat2(1.0, 0.32, -0.55, 1.04) * uv;
    vec2 cell = floor(grid);
    float seed = rfHash(cell);
    vec2 q = fract(grid) - 0.5 + 0.39 * (fract(vec2(31.7, 85.3) * seed) - 0.5);
    float phase = rfTau * seed;
    vec2 tilt = vec2(cos(phase), sin(phase));
    float path = dot(reflected.xy, tilt) + 0.64 * reflected.z + 0.11 * sin(t + phase);
    float flash = 0.5 + 0.5 * cos(4.6 * path + phase);
    float radius = 0.08 + 0.16 * fract(19.1 * seed);
    float d = abs(dot(q, tilt)) + 0.64 * abs(dot(q, vec2(-tilt.y, tilt.x)));
    float size = max(aa, radius);
    float foil = exp2(-2.0 * d * d / (size * size)) * (radius * radius / (size * size));
    return vec2(flash, foil * smoothstep(0.35, 0.94, flash));
}

#ifdef TACZFIXES_SCENE_LIGHTS
struct RfFilm {
    vec3 normal;
    vec3 view;
    vec3 along;
    vec3 across;
    vec3 axis;
    vec2 slope;
    float thickness;
};

vec4 rfFilmLight(RfFilm film, vec3 direction, vec3 radiance) {
    vec3 l = safeNormalize(direction);
    float nl = dot(film.normal, l);
    if (nl <= 0.0) return vec4(0.0);
    vec3 h = safeNormalize(film.view + l);
    // Match both components of the half-vector to the local tilt. Each light
    // catches a few soft patches that slide across the lacquer as the gun turns.
    vec2 incidence = vec2(dot(h, film.along), dot(h, film.across));
    vec2 delta = incidence - film.slope;
    float pearl = exp2(-22.0 * dot(delta, delta));
    if (pearl < 0.001) return vec4(0.0);

    // Fresnel s/p reflectances through clear lacquer (IOR 1.49), projected onto the flake.
    float ci = clamp(dot(film.view, h), 0.0, 1.0);
    float ct = sqrt(1.0 - (1.0 - ci * ci) / (1.49 * 1.49));
    float rs = (ci - 1.49 * ct) / (ci + 1.49 * ct);
    float rp = (1.49 * ci - ct) / (1.49 * ci + ct);
    vec3 s = cross(film.view, h);
    float alignment = dot(s, film.axis);
    float polarized = mix(rp * rp, rs * rs, alignment * alignment / max(dot(s, s), 1e-6));
    float flash = polarized / (polarized + 0.043);

    // Film thickness varies more slowly than tilt. A highlight keeps one main
    // hue, with the yellow and blue-white glints confined to its brightest part.
    float order = 2.0 * 1.49 * film.thickness * ct / 550.0;
    float shift = cos(rfTau * order);
    vec3 tint = mix(vec3(0.52, 0.39, 1.0), vec3(0.45, 0.88, 1.0), smoothstep(-0.18, 0.72, shift));
    tint = mix(tint, vec3(1.0, 0.38, 0.54), smoothstep(0.04, 0.80, -shift));
    float gold = smoothstep(0.59, 0.92, -shift) * smoothstep(0.28, 0.84, pearl);
    tint = mix(tint, vec3(1.0, 1.18, 0.46), gold);
    tint += vec3(0.18, 0.09, 0.0) * max(0.0, shift) * pearl;
    float power = max(radiance.r, max(radiance.g, radiance.b));
    tint *= mix(vec3(1.0), radiance / max(power, 1e-5), 0.32);
    // Weight by squared intensity so overlapping dim reflections cannot flood
    // the clear coat. A single source retains its full response after sqrt.
    float weight = power * smoothstep(0.0, 0.36, nl) * pearl * (0.38 + 2.1 * flash);
    return vec4(tint, 1.0) * (weight * weight);
}

vec3 rfPolarizedCoat(vec3 base, RfFilm film) {
    float exposure = min(skyExposure, LocalSkyExposure);
    float sunlight = exposure * exposure * CelestialVisibility * SunOcclusion;
    vec4 light = vec4(0.0);
    if (sunlight > 0.0)
        light += rfFilmLight(film, worldToView() * CelestialDirection, CelestialColor * sunlight);
    if (LocalLightStrength1 > 0.0)
        light += rfFilmLight(film, LocalLightPos1 - rfViewPosition, LocalLightColor1 * LocalLightStrength1);
    if (LocalLightStrength2 > 0.0)
        light += rfFilmLight(film, LocalLightPos2 - rfViewPosition, LocalLightColor2 * LocalLightStrength2);
    if (LocalLightStrength3 > 0.0)
        light += rfFilmLight(film, LocalLightPos3 - rfViewPosition, LocalLightColor3 * LocalLightStrength3);
    if (LocalLightStrength4 > 0.0)
        light += rfFilmLight(film, LocalLightPos4 - rfViewPosition, LocalLightColor4 * LocalLightStrength4);
    vec3 tint = light.rgb / max(light.a, 1e-8);
    float iridescence = 0.90 * (1.0 - exp2(-2.26 * sqrt(light.a)));
    return mix(base, tint, iridescence);
}
#endif

// Return the dark inner meniscus and the bright, off-centre reflection separately.
vec2 rfFizz(vec2 p, float t, float aa, float pressure) {
    float lane = floor(p.x);
    float drift = rfHash(vec2(lane, 7.3));
    float speed = 5.0 + floor(7.0 * drift);
    p.y += t * speed / rfTau + drift * 5.0;
    vec2 cell = vec2(lane, mod(floor(p.y), speed));
    float seed = rfHash(cell);
    vec2 q = fract(p) - 0.5;
    q.x += 0.16 * sin(2.0 * t + seed * rfTau) + 0.24 * (drift - 0.5);
    q.y += 0.43 * (rfHash(cell + 5.9) - 0.5);
    float radius = (0.055 + 0.105 * seed * seed) * (0.79 + 0.42 * pressure);
    float d = length(q) - radius;
    float edge = rfLine(d, 0.014, aa);
    float cap = rfLine(length(q + radius * vec2(0.35, 0.44)), 0.29 * radius, aa);
    float crescent = smoothstep(-0.03, radius, dot(q, vec2(0.57, 0.82)));
    float visibility = smoothstep(0.39 - 0.37 * pressure, 0.62 - 0.37 * pressure, seed)
                     * (1.0 - smoothstep(0.024, 0.10, aa));
    return visibility * vec2(1.0 - smoothstep(-aa, aa, d), edge * (0.27 + 0.6 * crescent) + cap);
}

vec4 rfCherrySoda(vec2 p, float t, vec3 fx, float aa, float fine) {
    rfCandyCoat = 1.0;
    vec3 stage = rfStages();
    float shot = CamoCombat.x;
    float pressure = min(1.0, 0.15 + 0.64 * CamoCombat.z + 0.23 * stage.y + 0.48 * fx.x);
    vec3 v = -rfViewPosition * inversesqrt(max(dot(rfViewPosition, rfViewPosition), 1e-10));
    vec3 n = rfViewNormal * inversesqrt(max(dot(rfViewNormal, rfViewNormal), 1e-8));
    vec3 reflected = reflect(-v, n);
    float grazing = 1.0 - clamp(abs(dot(v, n)), 0.0, 1.0);

    // Recover the gun's projected axes even on a mirrored offhand or a rotating magazine.
    vec3 dx = dFdx(rfViewPosition), dy = dFdy(rfViewPosition);
    vec2 ux = dFdx(p), uy = dFdy(p);
    vec3 along = dx * uy.y - dy * ux.y;
    vec3 down = dy * ux.x - dx * uy.x;
    vec2 lengths = vec2(dot(along, along), dot(down, down));
    vec2 axisScale = inversesqrt(max(lengths, vec2(1e-22))) * sign(ux.x * uy.y - uy.x * ux.y);
    along *= axisScale.x;
    down *= axisScale.y;
    vec2 parallax = vec2(dot(v, along), dot(v, down));
    parallax *= 0.68 * inversesqrt(0.54 + 0.46 * (1.0 - grazing) * (1.0 - grazing));

    float ripple = sin(p.x * 0.88 + t * 2.0) + 0.42 * sin(p.y * 1.34 - t * 3.0);
    vec2 syrup = p + 0.87 * parallax + vec2(0.20 * cos(t + p.y), 0.24 * ripple);
    float swirl = rfMist(syrup * vec2(0.24, 0.35)) - 0.5;
    float pink = 0.43 + 0.19 * sin(0.25 * syrup.x + 0.32 * syrup.y + 0.70 + 0.60 * reflected.x)
               + 0.78 * swirl + 0.12 * reflected.y + 0.14 * shot;
    vec3 ice = vec3(0.46, 0.88, 1.0);
    vec3 pinkGlass = mix(vec3(0.69, 0.39, 1.0), vec3(1.0, 0.39, 0.88), smoothstep(0.21, 0.72, pink));
    pinkGlass = mix(pinkGlass, vec3(1.0, 0.51, 0.73), smoothstep(0.65, 1.07, pink));
    vec3 liquid = mix(vec3(0.51, 0.43, 1.0), pinkGlass, smoothstep(-0.06, 0.31, pink));
    float spectrum = 0.5 + 0.5 * cos(2.8 * grazing + 2.5 * reflected.x - reflected.y + 2.0 * swirl);
    float deep = rfNacre(syrup * vec2(1.15, 1.45), reflected, t, aa * 1.3).y;
    vec2 skim = rfNacre(p * vec2(4.9, 5.7) + 4.32, reflected, -t, aa * 5.3);
    float density = smoothstep(0.19, 0.81, rfMist(p * 1.12 + 6.3));
    skim.y *= 0.26 + 0.96 * density;
    vec3 opal = mix(ice, vec3(1.0, 0.78, 0.95), spectrum);
    opal = mix(opal, vec3(1.0, 0.74, 0.45), stage.y * smoothstep(0.76, 1.0, spectrum));
    float aurora = 0.5 + 0.5 * sin(0.73 * syrup.x + ripple + 3.0 * t + 5.0 * grazing);
    liquid = mix(liquid, vec3(0.32, 1.0, 0.91), stage.z * 0.63 * smoothstep(0.59, 1.0, aurora));
    vec3 color = liquid * (0.94 + 0.11 * swirl + 0.08 * density);
#ifdef TACZFIXES_SCENE_LIGHTS
    vec3 across = cross(n, along);
    across *= sign(dot(across, down));
    // The two tilt fields and the dye depth are fixed in model space. Compute
    // them once for all lights so adjacent facets share the same reflection.
    vec2 coat = mat2(0.34, 0.19, -0.19, 0.34) * p;
    vec2 slope = vec2(rfMist(coat + 2.37), rfMist(mat2(0.8, -0.6, 0.6, 0.8) * coat + 8.1));
    slope = 1.65 * (slope - 0.5);
    float depth = rfMist(0.78 * coat + 13.2);
    float thickness = 781.0 + 204.0 * (depth - 0.5);
    vec3 opticalAxis = along * cos(rfTau * depth) + across * sin(rfTau * depth);
    color = rfPolarizedCoat(color, RfFilm(n, v, along, across, opticalAxis, slope, thickness));
#endif

    // The inner facets move with the liquid. The outer facets stay on the gun.
    vec2 inner = rfSodaFacet(syrup * vec2(0.42, 0.63), reflected, t, aa * 0.55);
    vec2 outer = rfSodaFacet(p * vec2(0.87, 1.22) + 4.32, reflected, -t, aa);
    float facets = (0.34 * inner.y + 0.26 * outer.y) * fine * (1.0 + 0.33 * stage.x);
    float glitter = (0.55 * deep + 0.89 * skim.y) * (fine + 0.33 * stage.x);
    float flake = mix(min(0.91, facets), 1.0, min(0.91, glitter));
    color *= mix(1.0, 0.82 + 0.17 * inner.x + 0.10 * outer.x, fine);
    color = mix(color, opal, flake);

    // The free surface drains on reload, then a foamy crest runs back up the receiver.
    float drain = smoothstep(0.02, 0.34, FinishActions.y) * (1.0 - smoothstep(0.41, 0.82, FinishActions.y));
    float level = p.y + 3.2 - 6.8 * drain + ripple * (0.16 + 0.21 * pressure) + parallax.y * 0.27;
    float full = mix(1.0, smoothstep(-0.16, 0.16, level), fx.y);
    float foam = rfLine(level, 0.067, aa + 0.055) * fx.y;
    color = mix(mix(ice, vec3(0.69, 0.50, 1.0), swirl + 0.5) * 0.79, color, full);
    vec2 fizz = rfFizz(p * 1.31 + parallax * 0.31, t, aa * 1.31, pressure);
    fizz += rfFizz(syrup * 2.37 + 7.4, t, aa * 2.37, pressure) * 0.65;
    color *= 1.0 - 0.23 * fizz.x * full;

    float fire = exp(-0.69 * abs(p.x - 2.0 + 24.0 * (1.0 - shot))) * smoothstep(0.0, 0.21, shot);
    float ring = length(p * vec2(0.58, 1.0)) - 13.0 * sqrt(FinishActions.x);
    float pop = fx.x * (exp(-1.6 * abs(ring)) + rfLine(ring + 0.86, 0.047, aa));
    float sweep = exp(-0.65 * abs(p.x + 0.52 * p.y + 21.0 - 36.0 * FinishActions.z)) * fx.z;
    float glint = skim.y * smoothstep(0.74, 1.0, skim.x) + 0.33 * deep;
    float shine = 0.20 * grazing * grazing + 0.52 * glint
                + 0.40 * fire + 0.54 * pop + 0.66 * sweep + 0.86 * foam + 0.77 * fizz.y * full;
    color += mix(opal, vec3(1.0), 0.53) * shine;
    // Coincident facets catch a white highlight above the coloured film.
    float white = 0.44 * smoothstep(0.93, 1.0, outer.x) * smoothstep(0.75, 1.0, inner.x) * fine;
    color += vec3(white);
    shine += white;
    taczfixesMetallic = 0.18 + 0.24 * flake;
    taczfixesRoughness = 0.28 - 0.09 * min(1.0, flake + shine);
    return vec4(color, 0.052 + 0.07 * pressure + 0.08 * flake + 0.48 * shine);
}

// A point only lights up when the local star formation rate admits it.
// Placement, brightness, and the admission test use independent seeds.
float rfStarDust(vec2 uv, float t, float pixel, float density) {
    vec2 tile = floor(uv);
    float birth = rfHash(tile + 8.3);
    float activeStar = smoothstep(birth, birth + 0.12, density);
    vec2 offset = vec2(rfHash(tile), rfHash(tile + 37.6)) - 0.5;
    vec2 d = fract(uv) - 0.5 + 0.76 * offset;
    float seed = rfHash(tile - 13.9);
    float giant = smoothstep(0.92, 1.0, seed);
    float radius = 0.022 + 0.033 * seed + 0.042 * giant;
    float width = max(radius, pixel);
    float light = radius / width * exp(-dot(d, d) / (width * width));
    float rays = exp(-12.0 * rfStar(d)) + 0.27 * exp(-8.2 * length(d));
    float flicker = 0.77 + 0.23 * sin(4.0 * t + rfTau * offset.y);
    return activeStar * flicker * (light * (0.52 + seed) + giant * rays);
}

vec4 rfNightSky(vec2 p, float t, vec3 fx, float aa, float fine) {
    vec3 ray = rfViewPosition * inversesqrt(max(1e-9, dot(rfViewPosition, rfViewPosition)));
#ifdef TACZFIXES_SCENE_LIGHTS
    ray = transpose(worldToView()) * ray;
#endif
    vec3 weights = ray * ray;
    weights *= weights;
    weights /= max(0.01, dot(weights, vec3(1.0)));
    vec2 sky = vec2(ray.x - 0.67 * ray.z, ray.y + 0.42 * ray.z) * vec2(4.3, 7.8);
    vec2 drift = vec2(cos(t), sin(t));
    vec2 cloud = sky + 0.14 * drift + vec2(0.4 * sin(sky.y), 0.6 * cos(sky.x + 0.18 * drift.y));
    float gas = 0.49 * rfMist(cloud) + 0.29 * rfMist(cloud * 2.41 - 0.4 * drift)
              + 0.15 * rfMist(cloud * 5.73 + drift * 0.55) + 0.07 * rfMist(cloud * 14.74);
    vec2 veil = vec2(p.x * 0.29, p.y * 0.55 + 0.54 * sin(p.x * 0.74 + t));
    float wisp = rfMist(veil + drift * 0.28) * 0.68 + rfMist(veil * 2.82 - drift * 0.4) * 0.32;
    float dustLane = rfMist(cloud * 32.0 + 1.58 * veil) - 0.5;
    float density = 0.62 * gas + 0.38 * wisp + 0.095 * dustLane;
    float mist = smoothstep(0.25, 0.78, density);
    float filament = exp(-31.0 * abs(density - 0.61));
    vec3 haze = mix(vec3(0.095, 0.32, 0.78), vec3(0.42, 0.36, 0.86), smoothstep(0.25, 0.74, gas));
    vec3 color = vec3(0.018, 0.032, 0.132) + haze * mist * (0.47 + 0.47 * mist);
    color += vec3(0.32, 0.49, 0.71) * (0.34 * filament + 0.40 * smoothstep(0.64, 0.83, wisp));

    // World-space constellations stay still as the gun moves. A denser layer
    // appears in small knots along the nearer, drifting dust lanes.
    float starDensity = 0.64 * rfMist(sky * 1.36 + 2.91) + 0.36 * rfMist(sky * 5.74);
    float chance = 0.085 + 0.91 * smoothstep(0.43, 0.72, starDensity);
    float pixel = max(0.0001, max(length(dFdx(ray)), length(dFdy(ray))));
    float stars = weights.x * rfStarDust(ray.yz * 66.0 + 9.0, t, pixel * 44.0, chance)
                + weights.y * rfStarDust(ray.zx * 66.0 - 3.4, t, pixel * 44.0, chance)
                + weights.z * rfStarDust(ray.xy * 66.0 + 0.7, t, pixel * 44.0, chance);
    float cluster = smoothstep(0.50, 0.69, 0.54 * wisp + 0.46 * starDensity);
    float sparks = rfStarDust(sky * 26.5 + 0.65 * drift, -t, pixel * 121.0, cluster);
    float embers = rfStarDust(p * 1.17 + drift * 0.16, t, aa, 0.085 + 0.62 * cluster) * fine;
    color += (vec3(0.80, 0.93, 1.0) * (1.52 * stars + 0.91 * sparks)
            + vec3(1.0, 0.69, 0.34) * embers) * (1.0 + 0.55 * fx.z);
    return vec4(color, 0.065 * mist + 0.13 * filament + stars + 0.6 * sparks + embers);
}

// Break the flow into staggered, individual strokes. Each dab has a dark
// trailing edge, a pigment ridge and finer bristles following its length.
vec3 rfImpasto(vec2 uv, float fine) {
    float row = floor(uv.y);
    uv.x += rfHash(vec2(row, 42.0));
    vec2 cell = floor(uv);
    float seed = rfHash(cell);
    vec2 f = fract(uv) - 0.5;
    f.y += (seed - 0.5) * (0.21 - 1.48 * f.x * f.x);
    float ridge = 1.0 - smoothstep(0.14, 0.55, abs(f.y) + f.x * f.x * 0.74);
    float hairs = sin(19.0 * f.y + seed * 33.0 + 1.14 * f.x);
    float relief = ridge * (0.48 + 0.52 * seed) * (1.0 + hairs * 0.29 * fine);
    return vec3((seed - 0.5) * ridge, relief, ridge * (0.19 - f.y));
}

// Stipple curved rows with short strokes of fixed physical width. The flow
// controls the direction, never the spacing, even in the centre of a curl.
vec3 rfOilDabs(vec2 p, vec2 tangent, float aa) {
    float visible = 1.0 - smoothstep(0.055, 0.19, aa);
    if (visible <= 0.0) return vec3(0.0);
    vec2 tile = floor(p + 0.5);
    vec2 local = p - tile;
    vec3 paint = vec3(0.0);
    float bristle = 1.0 - smoothstep(0.012, 0.052, aa);
    for (int y = -1; y <= 1; ++y) {
        for (int x = -1; x <= 1; ++x) {
            vec2 offset = vec2(x, y);
            float seed = rfHash(tile + offset);
            vec2 d = local - offset - 0.78 * (fract(seed * vec2(31.71, 117.53)) - 0.5);
            float along = dot(d, tangent);
            float across = dot(d, vec2(-tangent.y, tangent.x));
            along /= 0.71 + 0.37 * fract(59.2 * seed);
            across += (seed - 0.5) * 0.24 * along + 0.079 * along * along;
            across /= 0.17 + 0.16 * fract(43.12 * seed);
            float groove = sin(10.0 * across + 0.91 * along + seed * rfTau) * bristle;
            float distance2 = along * along + across * across;
            float body = 1.0 - smoothstep(0.52, 1.0, distance2 + 0.23 * groove);
            float edge = max(0.0, 1.0 - abs(across + 0.49) * 2.75);
            paint += vec3(seed - 0.50, 0.36 * groove + edge - 0.30, seed * seed) * body;
        }
    }
    return paint * visible;
}

vec2 rfWhorl(vec2 p, vec2 center, float radius, float twist) {
    vec2 delta = p - center;
    float weight = max(0.0, 1.0 - length(delta) / radius);
    return center + rfTurn(twist * weight * weight) * delta;
}

vec4 rfStarryOil(vec2 p, float t, vec3 fx, float aa, float fine) {
    // Sweep the same brush across the barrel and stock, curling it back on
    // itself at the receiver. Keep the finer pigment fixed to the weapon.
    float sway = 0.25 * sin(t) + 0.51 * fx.z - 0.29 * fx.y;
    vec2 q = rfWhorl(p, vec2(-6.23, 0.31), 4.88, 4.71 + sway);
    q = rfWhorl(q, vec2(-3.46, -0.35), 1.89, -4.62 - sway);
    q = rfWhorl(q, vec2(5.26, 0.69), 3.56, -5.16 + sway);
    q = rfWhorl(q, vec2(-0.32, 3.53), 3.48, 5.28 - sway);
    q.y -= 0.64 * sin(0.56 * q.x + 0.31 * sin(t)) + 0.28 * sin(1.06 * q.x - 0.29 * cos(t));
    q.y += 0.22 * (rfMist(q * vec2(0.61, 1.25)) - 0.5);

    // The tangent to a line of constant q.y in model space also works on a
    // mirrored gun. Orient the relief consistently across different faces.
    vec2 tangent = dFdx(p) * dFdy(q.y) - dFdy(p) * dFdx(q.y);
    tangent *= sign(dFdx(p.x) * dFdy(p.y) - dFdy(p.x) * dFdx(p.y));
    tangent = dot(tangent, tangent) < 1e-17 ? vec2(1.0, 0.0) : normalize(tangent);
    vec3 dab = rfOilDabs(p * 1.92, tangent, aa);
    float grain = fine * (1.0 - smoothstep(0.07, 0.26, fwidth(q.y)));
    float wisp = rfMist(q * vec2(0.62, 3.85) + 1.73) - 0.5;
    float wash = rfMist(q * vec2(0.23, 0.85));
    vec3 stroke = rfImpasto(q * vec2(0.54, 4.16) + vec2(wash, 0.42 * wisp), grain) * grain;
    float pigment = 0.34 * dab.x + 0.15 * dab.y + 0.18 * stroke.x + 0.36 * wisp;
    float crest = exp(-1.36 * q.y * q.y);
    float value = 0.07 + 0.41 * wash + 0.34 * crest + pigment;
    vec3 color = mix(vec3(0.029, 0.051, 0.16), vec3(0.11, 0.23, 0.55), smoothstep(0.02, 0.33, value));
    color = mix(color, vec3(0.07, 0.55, 0.79), smoothstep(0.32, 0.56, value));
    color = mix(color, vec3(0.22, 0.85, 0.93), smoothstep(0.55, 0.81, value));

    // Two separate loads of paint: a broken white edge and a wider yellow
    // stroke which opens out towards the muzzle and thins over the stock.
    float whiteY = q.y + 0.51 + 0.29 * sin(0.67 * q.x + sway);
    float yellowY = q.y - 0.31 - 0.45 * sin(0.39 * q.x - 0.41 * cos(t));
    float fleck = 0.27 * stroke.y + 0.34 * dab.z + pigment;
    float white = smoothstep(0.52, 0.84, 0.52 * exp(-5.9 * whiteY * whiteY) + fleck + 0.14 * wash);
    float gold = smoothstep(0.56, 0.82, 0.63 * exp(-8.3 * yellowY * yellowY)
               + 0.19 * cos(0.55 * q.x - 0.32 * sin(t)) + 0.94 * fleck);
    color = mix(color, vec3(0.91, 0.97, 1.0), white);
    color = mix(color, mix(vec3(0.86, 0.46, 0.04), vec3(1.0, 0.92, 0.28),
                           smoothstep(-0.19, 0.25, fleck)), gold);
    float scuff = smoothstep(0.35, 0.83, dab.z + 0.42 * dab.y) * smoothstep(0.38, 0.69, value);
    color = mix(color, mix(vec3(0.09, 0.75, 0.91), vec3(0.91, 0.96, 1.0), wash), 0.62 * scuff);
    color += vec3(0.11, 0.123, 0.14) * (dab.y + stroke.z);
    return vec4(color, 0.028 * crest + 0.092 * gold + 0.086 * white);
}

// The foreground lights are composed around the curls in receiver space.
// Pick the nearest in units of its own radius, then shade just that halo.
void rfOilStar(inout vec3 nearest, vec2 offset, float radius) {
    vec2 local = offset / radius;
    if (dot(local, local) < dot(nearest.xy, nearest.xy)) nearest = vec3(local, radius);
}

vec3 rfConstellation(vec2 p) {
    vec3 star = vec3(100.0, 100.0, 1.0);
    if (p.x < -2.0) {
        rfOilStar(star, p - vec2(-13.34, -0.04), 0.22);
        rfOilStar(star, p - vec2(-10.48, 0.32), 0.34);
        rfOilStar(star, p - vec2(-9.30, -0.56), 0.13);
        rfOilStar(star, p - vec2(-6.23, 0.31), 0.41);
        rfOilStar(star, p - vec2(-3.46, -0.35), 0.19);
    } else {
        rfOilStar(star, p - vec2(-0.32, 3.53), 0.42);
        rfOilStar(star, p - vec2(2.65, -3.07), 0.23);
        rfOilStar(star, p - vec2(5.26, 0.69), 0.29);
        rfOilStar(star, p - vec2(4.81, 4.36), 0.16);
        rfOilStar(star, p - vec2(10.71, 0.31), 0.39);
        rfOilStar(star, p - vec2(11.86, 1.41), 0.15);
    }
    return star;
}

// Sample a continuous volume on the moving lunar surface, including its far side.
float rfMoonRock(vec3 point) {
    vec2 stepUV = vec2(31.0, 17.0);
    vec2 layer = point.xy + floor(point.z) * stepUV;
    return mix(rfMist(layer), rfMist(layer + stepUV), smoothstep(0.0, 1.0, fract(point.z)));
}

vec4 rfMoonSurface(vec3 local, vec3 normal, float oil, float edge, float t) {
    float maria = rfMoonRock(local * 2.9 + 4.25) - 0.5;
    float detail = 1.0 - smoothstep(0.022, 0.094, edge);
    float grain = (rfMoonRock(local * 10.2 + maria) - 0.5) * detail;
    float relief = 0.12 * maria + 0.047 * grain;
    vec3 light = normalize(vec3(0.87, 0.23 + 0.12 * sin(t), 0.15));
    float sun = dot(normal, light) + 0.09 * local.z + relief;
    float phase = smoothstep(-0.19 - edge, 0.24 + edge, sun);
    vec3 color = mix(vec3(0.50, 0.255, 0.215), vec3(0.69, 0.385, 0.285), phase);
    color += vec3(0.115, 0.09, 0.075) * max(sun, 0.0);
    color += vec3(0.27, 0.23, 0.205) * exp(-12.0 * abs(sun)) * (0.72 - 0.28 * normal.y);
    color += relief + vec3(0.105, 0.078, 0.085) * (1.0 - normal.z);
    if (oil > 0.0) {
        vec2 sweep = rfTurn(1.51 * normal.z + 0.23 * sin(t)) * normal.xy;
        vec3 brush = rfImpasto(sweep * vec2(2.53, 6.73) + maria * 0.72, detail);
        float stroke = (0.69 * brush.x + 0.36 * brush.z + 0.16 * grain) * detail;
        float value = 0.49 - 0.45 * sun + 0.18 * normal.z + stroke;
        vec3 paint = mix(vec3(0.40, 0.095, 0.01), vec3(1.0, 0.62, 0.055), smoothstep(0.0, 0.56, value));
        paint = mix(paint, vec3(1.0, 0.96, 0.70), smoothstep(0.58, 1.13, value));
        color = mix(color, paint * (1.0 + 0.64 * stroke), oil);
    }
    return vec4(color, mix(0.065 + 0.09 * phase, 0.23 - 0.17 * sun, oil));
}

// Bevel the two broken brass arcs, with a glint that shifts as the gun turns.
vec4 rfMoonOrbit(vec2 p, float t, float aa, float fine) {
    vec2 axis = vec2(0.85 * p.x, p.y + 0.17 * p.x);
    float radius = length(axis);
    if (radius < 0.98 || radius > 1.91) return vec4(0.0);
    float angle = atan(axis.y, axis.x);
    float sweep = sin(angle * 2.0 - t);
    float path = radius - 1.32;
    float plate = rfLine(path, 0.109, aa) * smoothstep(-0.67, -0.54, sweep);
    float outer = radius - 1.58;
    float track = rfLine(outer, 0.051, aa) * smoothstep(-0.36, -0.17, cos(3.0 * angle + t));
    float view = rfViewPosition.x / max(length(rfViewPosition), 0.001);
    float light = smoothstep(-0.72, 0.87, cos(3.0 * angle + 1.67 * view + 0.6 * sin(t)));
    float bevel = rfLine(path + 0.065, 0.022, aa) + rfLine(outer + 0.023, 0.012, aa);
    float ticks = smoothstep(0.52, 0.86, cos(angle * 56.0)) * rfLine(path - 0.027, 0.039, aa);
    float polish = light * (0.46 + 0.41 * track) + 0.61 * bevel + 0.39 * ticks * fine;
    vec3 color = mix(vec3(0.19, 0.088, 0.018), vec3(1.0, 0.72, 0.13), smoothstep(0.0, 0.71, polish));
    color = mix(color, vec3(1.0, 0.97, 0.77), smoothstep(0.61, 1.22, polish));
    return vec4(color, max(plate, track) * fine);
}

// Closest point on the camera ray in units of the lunar radius. Parallel
// rays in the inventory and perspective rays in a hand need different origins.
vec3 rfMoonRay(mat4 frame, float oil, out vec3 ray) {
    vec3 center = frame[3].xyz;
    float radius = length(frame[0].xyz) * mix(0.74, 0.91, oil);
    bool perspective = abs(ProjMat[2].w) > 0.5;
    ray = vec3(0.0, 0.0, -1.0);
    if (radius < 1e-7 || (perspective && center.z >= -radius)) return vec3(4.0);
    if (perspective) ray = normalize(rfViewPosition);
    vec3 offset = (perspective ? -center : rfViewPosition - center) / radius;
    return offset - ray * dot(offset, ray);
}

// The receiver is a window into the sky. All faces use the same animated
// sphere, even when the ray enters through the top or the back of the gun.
float rfMoon(inout vec4 scene, float t, float oil, float radiance) {
    mat4 frame = ModelViewMat * MoonFrame;
    vec3 ray;
    vec3 closest = rfMoonRay(frame, oil, ray);
    float pixel = max(length(dFdx(closest)), length(dFdy(closest)));
    float edge = clamp(0.63 * pixel, 0.003, 0.55);
    float r2 = dot(closest, closest);
    if (r2 > 9.0) return 0.0;

    vec3 axis = abs(ProjMat[2].w) > 0.5 ? normalize(-frame[3].xyz) : -ray;
    vec3 right = cross(axis, normalize(frame[1].xyz));
    if (dot(right, right) < 1e-6) right = cross(axis, frame[2].xyz);
    right = normalize(right);
    mat3 toFace = transpose(mat3(right, cross(right, axis), axis));
    vec2 plane = (toFace * closest).xy;
    float r = sqrt(r2);
    float fine = 1.0 - smoothstep(0.095, 0.44, pixel);
    float scale = mix(0.72, 0.91, oil);
    vec4 orbit = rfMoonOrbit(plane * scale, t, edge * scale, fine);
    float arc = orbit.a * mix(0.68, 1.0, oil);
    scene.rgb = mix(scene.rgb, orbit.rgb, arc);
    scene.a += 0.14 * arc * orbit.g;

    float disk = 1.0 - smoothstep(1.0 - edge, 1.0 + edge, r);
    if (disk > 0.0) {
        // The near root of the unit-sphere intersection is also its outward normal.
        vec3 hit = normalize(closest - ray * sqrt(max(0.0, 1.0 - r2)));
        vec3 local = normalize(transpose(mat3(frame)) * hit);
        scene = mix(scene, rfMoonSurface(local, toFace * hit, oil, edge, t), disk);
    }
    float d = abs(r - 1.0);
    float width = 0.058 + edge;
    float rim = exp(-d * d / (width * width)) * 0.058 / width;
    float halo = (0.43 * exp(-6.2 * d) + 0.22 * exp(-1.86 * d)) * (1.0 - smoothstep(2.2, 3.0, r));
    float power = (1.0 + radiance) * (1.0 - 0.87 * oil);
    scene.rgb += vec3(1.0, 0.55, 0.40) * halo * power;
    scene.rgb = mix(scene.rgb, vec3(1.0, 0.95, 0.87), min(1.0, 1.55 * rim * power));
    scene.a += (0.66 * rim + 0.29 * halo) * power;
    rfMoonLight.a = max(disk, min(1.0, 1.45 * halo + rim)) * (1.0 - 0.70 * oil)
                  * (1.0 - smoothstep(0.55, 1.65, pixel));
    return arc;
}

vec4 rfStarryNight(vec2 p, float t, vec3 fx, float aa, float fine) {
    rfNightCoat = true;
    float daylight = FinishDynamics.x;
    float shot = CamoCombat.x;
    float radiance = 0.32 * fx.x + 0.16 * fx.z + 0.12 * CamoCombat.z + 0.035 * CamoCombat.y;
    float brush = rfMist(p * vec2(0.48, 1.55) + vec2(0.0, sin(p.x * 0.8)));
    float reveal = daylight + (brush - 0.5) * 0.36 + 0.075 * sin(p.x * 0.65 + p.y);
    float oil = smoothstep(0.26, 0.74, reveal);
    vec4 scene = vec4(0.0);
    if (daylight < 1.0) scene = rfNightSky(p, t, fx, aa, fine);
    if (daylight > 0.0) scene = mix(scene, rfStarryOil(p, t, fx, aa, fine), oil);

    vec3 star = rfConstellation(p);
    vec2 q = star.xy;
    float edge = aa / star.z;
    float r = length(q);
    float ring = 1.0 - smoothstep(0.9, 2.86, r);
    vec3 ivory = vec3(1.0, 0.965, 0.78);
    if (ring > 0.0) {
        float angle = atan(q.y, q.x + 0.00001);
        float spin = 2.0 * angle + t + 0.72 * fx.z + 48.0 * star.z;
        float turn = r + 0.043 * sin(spin + 2.31 * r) + 0.11 * (brush - 0.5);
        float depth = 10.6;
        float dash = rfMist(rfTurn(0.83 * r + 0.15 * sin(t)) * q * 2.35);
        float ridge = sin(depth * turn - spin + 2.6 * dash);
        float marks = smoothstep(0.14, 0.92, 0.32 * ridge + 0.92 * dash);
        marks = mix(marks, 0.45, smoothstep(0.64, 2.80, edge * depth));
        float halo = oil * ring * smoothstep(0.14, 0.56, marks + 0.16 * sin(spin + 3.3 * r));
        float cool = smoothstep(0.24, 0.80, fract(star.z * 9.0));
        vec3 gold = mix(vec3(0.98, 0.43, 0.025), vec3(1.0, 0.88, 0.18), marks);
        gold = mix(gold, mix(vec3(0.12, 0.55, 0.92), ivory, marks), cool);
        vec3 stroke = mix(vec3(0.055, 0.64, 0.83), gold, smoothstep(0.18, 0.62, dash - 0.15 * ridge));
        stroke = mix(stroke, ivory, smoothstep(0.63, 1.0, marks) * 0.94);
        scene.rgb = mix(scene.rgb, stroke, halo);
        float haze = ring * exp(-1.23 * r);
        scene.rgb += vec3(0.28, 0.32, 0.56) * haze * (1.0 - oil);
        float disk = 1.0 - smoothstep(1.0 - edge, 1.0 + edge, mix(r, turn, oil));
        float twinkle = 0.82 + 0.18 * sin(3.0 * t + 72.2 * star.z);
        float core = 1.0 - smoothstep(0.20, 0.91, r + 0.19 * (dash - 0.5));
        vec4 body = vec4(mix(gold, ivory, core), (0.21 + 0.62 * core) * twinkle);
        float point = 1.0 - smoothstep(0.12, 0.42 + edge, r);
        float rays = 1.0 - smoothstep(0.13, 1.26, rfStar(rfTurn(11.0 * star.z) * q));
        disk *= mix(max(point, rays * twinkle), 0.67 + 0.32 * marks, oil);
        scene = mix(scene, body, disk);
        scene.a += 0.13 * halo + (1.0 - oil) * haze * (1.0 - disk) * 0.12;
    }

    float arc = rfMoon(scene, t, smoothstep(0.26, 0.74, daylight), radiance);
    if (oil > 0.0 && abs(p.x) < 3.8 && abs(p.y) < 2.0) {
        // A broad loaded brush crosses the upper limb, then runs dry.
        float path = p.y + 0.31 - 0.19 * sin(1.48 * p.x - 0.48 * sin(t)) - 0.16 * p.x;
        float taper = 1.0 - smoothstep(0.52, 3.75, abs(p.x + 0.25));
        float bristle = rfMist(vec2(p.x * 1.67 - 0.48 * sin(t), 9.3 * path)) - 0.5;
        float width = taper * (0.108 + 0.18 * bristle - 0.018 * p.x);
        float loaded = rfLine(path + 0.045 * bristle, width, aa);
        float dry = rfLine(path + 0.19 - 0.16 * bristle, 0.048 * taper, aa);
        float skip = smoothstep(0.21, 0.43, abs(0.38 * p.x - 0.13) + 0.74 * bristle + 0.16);
        float ink = max(loaded, dry * 0.84) * skip * oil * fine * smoothstep(0.0, 0.26, taper);
        vec3 pigment = mix(vec3(0.78, 0.36, 0.035), vec3(1.0, 0.87, 0.22), 0.44 + bristle);
        scene = mix(scene, vec4(pigment, 0.085), ink);
        arc *= 1.0 - ink;
    }
    float track = length(p * vec2(0.61, 1.0) + vec2(0.0, 0.21 * p.x));
    float pulse = exp(-0.78 * abs(p.x - 2.0 + 26.0 * (1.0 - shot))) * smoothstep(0.0, 0.24, shot);
    float wave = fx.x * exp(-1.46 * abs(track - 12.0 * FinishActions.x));
    float sweep = fx.y * exp(-0.94 * abs(p.x + 0.42 * p.y + 17.0 - 26.0 * FinishActions.y));
    float shine = 0.55 * wave + 0.39 * pulse + 0.34 * sweep + 0.31 * radiance * ring;
    scene.rgb += mix(vec3(0.42, 0.81, 1.0), ivory, oil) * shine;
    scene.a += shine;
    rfMoonLight.rgb = clamp(scene.rgb, 0.0, 1.0);
    taczfixesMetallic = 0.065 + 0.81 * arc;
    taczfixesRoughness = mix(mix(0.25, 0.68 - 0.17 * brush, oil), 0.18, arc);
    return scene;
}

// Ice Age. The surface is in the gun's bind pose, even on moving parts.
vec3 rfIceNormalDelta = vec3(0.0);
float rfIceCoverage = 0.0;

// Six primary arms with pairs of shorter offshoots. Also used by airborne crystals.
float rfDendrite(vec2 q, float growth, float aa) {
    vec2 a = abs(q);
    if (a.y > a.x * 0.57735) a = abs(mat2(0.5, -0.8660254, 0.8660254, 0.5) * a);
    float stem = a.x - a.y * 0.57735;
    float joint = clamp(floor(stem * 5.0 + 0.5), 1.0, 4.0) * 0.2;
    float branch = max(abs(stem - joint), a.y - (0.34 - 0.27 * joint));
    float d = min(a.y, branch + 0.009);
    float edge = max(d - 0.024, a.x + 0.59 * a.y - growth);
    return (1.0 - smoothstep(-aa, aa, edge)) * min(1.0, 0.046 / aa);
}

// Isolated lenticular voids in a band of trapped air. Light catches the lower
// inside wall of each bubble, opposite its tiny specular reflection.
vec2 rfAirPockets(vec2 p, float aa) {
    float seed = rfHash(floor(p));
    vec2 q = fract(p) - 0.25 - 0.50 * fract(vec2(37.0, 83.0) * seed);
    q.x += 0.23 * q.y;
    q.y *= 1.27 + 0.60 * fract(seed * 41.0);
    float radius = 0.057 + 0.14 * seed * seed;
    float d = length(q);
    float coverage = smoothstep(0.33, 0.76, seed) * (1.0 - smoothstep(0.09, 0.42, aa));
    float inside = 1.0 - smoothstep(radius - aa, radius + aa, d);
    float glint = rfLine(length(q + radius * vec2(0.33, 0.42)), radius * 0.34, aa);
    float rim = rfLine(d - 0.81 * radius, radius * 0.20, aa);
    return coverage * vec2(inside, (glint + rim * (0.35 + 0.65 * smoothstep(-radius, radius, q.y)))
                                  * min(1.0, radius * 0.58 / aa));
}

// Neighbouring cells evaluate a shared site at different loop offsets. Integer
// mixing keeps both coordinates bit-identical even when the driver unrolls the loop.
vec2 rfIceSite(ivec2 cell) {
    uint bits = uint(cell.x) * 0x8da6b343u ^ uint(cell.y) * 0xd8163841u ^ 0xcb1ab31fu;
    bits = (bits ^ (bits >> 16u)) * 0x7feb352du;
    bits = (bits ^ (bits >> 15u)) * 0x846ca68bu;
    bits ^= bits >> 16u;
    return vec2(bits & 65535u, bits >> 16u) * (0.60 / 65536.0) + 0.20;
}

// The last channel is the continuous gap between the two closest sites.
vec4 rfIceFault(vec2 p) {
    ivec2 cell = ivec2(floor(p));
    vec2 q = fract(p);
    vec2 first = vec2(0.0), second = vec2(0.0);
    float best = 8.0, nextBest = 8.0;
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            ivec2 offset = ivec2(x, y);
            // At a grid boundary the two adjacent sites must be closer than an
            // omitted site: sqrt(2) * 0.80 < 1.20. Keep the 3x3 search continuous.
            vec2 delta = vec2(offset) + rfIceSite(cell + offset) - q;
            float d = dot(delta, delta);
            if (d < best) {
                second = first;
                nextBest = best;
                first = delta;
                best = d;
            } else if (d < nextBest) {
                nextBest = d;
                second = delta;
            }
        }
    }
    vec2 normal = second - first;
    float inverseSpan = inversesqrt(max(dot(normal, normal), 1e-6));
    return vec4(0.5 * (nextBest - best) * inverseSpan, normal * inverseSpan, nextBest - best);
}

struct RfDew {
    vec2 slope;
    float bead;
    float wet;
    float frost;
};

// Positive model Y points down the gun. Each staggered cell contains the entire
// path of a bead, including its rim, so no neighbour search is needed.
RfDew rfCondensation(vec2 p, float seconds, float aa, float heat, float chill) {
    RfDew dew = RfDew(vec2(0.0), 0.0, 0.0, 0.0);
    float detail = 1.0 - smoothstep(0.038, 0.125, aa);
    if (detail <= 0.0) return dew;
    vec2 span = vec2(1.46, 2.84);
    vec2 grid = p / span;
    grid.y += fract(floor(grid.x) * 0.618034);
    vec2 seed = (rfIceSite(ivec2(floor(grid))) - 0.20) / 0.60;
    vec2 local = fract(grid) * span;
    vec2 start = vec2(0.43 + 0.60 * seed.x, 0.44 + 0.51 * seed.y);
    // Use the unwrapped clock so the slowest beads can cross the 10 s shimmer loop.
    float cycle = fract(seconds / 20.0);
    float phase = fract(cycle * (1.0 + floor(3.0 * seed.y)) + seed.x + 0.53 * seed.y);
    float growth = smoothstep(0.01, 0.34, phase);
    float fade = 1.0 - smoothstep(0.80, 1.0, phase);
    float size = fract(17.0 * seed.x + 3.0 * seed.y);
    float radius = (0.049 + 0.063 * size) * (1.0 + 0.24 * heat) * growth;
    // The contact line catches briefly before the heavier drop starts to run.
    float travel = 0.24 * smoothstep(0.29, 0.48, phase) + 0.76 * smoothstep(0.51, 0.77, phase);
    float fall = travel * (0.45 + 0.94 * size);
    float speed = 4.0 * travel * (1.0 - travel);
    float y = local.y - start.y;
    float bend = (0.17 * seed.y - 0.085) * sin(4.2 * clamp(y, 0.0, fall));
    float x = local.x - start.x - bend;
    vec2 q = vec2(x, (y - fall) / (1.0 + 0.34 * speed));
    q.x *= 1.0 + 0.22 * speed * clamp(-q.y / max(radius, 0.01), 0.0, 1.0);
    // Small stationary beads gather beside the main run.
    vec2 satellite = local - (start + vec2(seed.x < 0.5 ? 0.44 : -0.44, 0.26 + 0.72 * seed.x));
    float small = 0.44 * (1.0 - 0.48 * travel);
    if (dot(satellite, satellite) < dot(q, q) * small * small) {
        q = satellite;
        radius *= small;
    }
    float coverage = detail * fade * smoothstep(0.30 * aa, 1.8 * aa, radius);
    dew.bead = coverage * (1.0 - smoothstep(radius - aa, radius + aa, length(q)));
    dew.slope = q / max(radius, aa);
    float width = 0.011 + 0.012 * size;
    float trace = rfLine(x, width, aa) * min(1.0, width / aa) * detail * fade
                * smoothstep(0.0, 0.16, y) * smoothstep(0.0, 0.13, fall - y);
    // The oldest end of the track refreezes first. A reload advances the frost front.
    float solid = smoothstep(0.46, 0.88, phase + 0.38 * chill - 0.26 * heat - 0.20 * y);
    dew.frost = trace * solid;
    dew.wet = max(dew.bead, trace * (1.0 - solid));
    return dew;
}

#ifdef TACZFIXES_SCENE_LIGHTS
// Transfer the view-space ray into the bind pose. Using both triangles' screen
// derivatives keeps the frame handedness correct for mirrored and animated guns.
vec3 rfIceRay(vec3 through, vec3 sx, vec3 sy, vec3 vx, vec3 vy) {
    vec3 viewPlane = cross(vx, vy);
    vec3 modelPlane = cross(sx, sy);
    viewPlane *= inversesqrt(max(dot(viewPlane, viewPlane), 1e-30));
    modelPlane *= inversesqrt(max(dot(modelPlane, modelPlane), 1e-24));
    vec3 viewAxis = vx * inversesqrt(max(dot(vx, vx), 1e-18));
    vec3 modelAxis = sx * inversesqrt(max(dot(sx, sx), 1e-14));
    // A mirror reverses the plane winding. Preserve its tangent mapping, but
    // orient the depth component with the authored face so both hands look into ice.
    vec3 outward = modelPlane;
    if (decalFace > 0) {
        int axis = ((decalFace - 1) % 6) / 2;
        float signOfFace = (decalFace & 1) == 1 ? 1.0 : -1.0;
        if (outward[axis] * signOfFace < 0.0) outward = -outward;
    }
    return modelAxis * dot(viewAxis, through)
         + cross(modelPlane, modelAxis) * dot(cross(viewPlane, viewAxis), through)
         - outward * abs(dot(viewPlane, through));
}

// Accumulate diffuse transmission, forward scattering and surface reflection in view space.
void rfIceLight(inout vec3 light, vec3 n, vec3 through, vec3 reflected, vec3 ray, vec3 radiance) {
    vec3 l = safeNormalize(ray);
    float power = dot(radiance, vec3(0.29, 0.52, 0.19));
    float nl = dot(n, l);
    float transmitted = power * (0.36 + 0.64 * max(nl, 0.0) + 0.42 * max(-nl, 0.0));
    light.x += transmitted;
    light.y += transmitted * smoothstep(-0.35, 0.95, dot(through, l));
    float spec = max(dot(l, reflected), 0.0);
    light.z += power * max(nl, 0.0) * (0.22 * pow(spec, 8.0) + 0.63 * pow(spec, 68.0));
}
#endif

vec4 rfIceAge(vec2 p, float seconds, vec3 fx, float aa) {
    vec3 surface = vec3(0.0, p.y, p.x);
    vec2 shellSlope = vec2(0.62, -0.43);
    vec2 veinSlope = vec2(-0.51, 0.78);
    vec2 airSlope = vec2(-0.56, -0.84);
    vec3 ray = vec3(-1.0, 0.0, 0.0);
    float facing = 1.0;
    vec3 light = vec3(0.0);
    float skyReturn = 0.0;
#ifdef TACZFIXES_SCENE_LIGHTS
    surface = finishPosition;
    // Trace refraction in 3D, then unfold the entry point and both ray samples
    // in the same plane. Keep side-facing bevels on the same chart as the side plate.
    bool sideSurface = decalFace <= 2 || decalFace == 7 || decalFace == 8;
    if (!sideSurface) {
        shellSlope = finishSlope(modelSurfaceNormal());
        veinSlope = shellSlope;
        airSlope = shellSlope;
    }
    vec3 sx = dFdx(surface), sy = dFdy(surface);
    vec3 vx = dFdx(rfViewPosition), vy = dFdy(rfViewPosition);
    aa = clamp(0.54 * max(length(sx), length(sy)), 0.005, 0.4);
    vec3 v = abs(ProjMat[2].w) > 0.5 ? safeNormalize(-rfViewPosition) : vec3(0.0, 0.0, 1.0);
    vec3 n = safeNormalize(rfViewNormal);
    if (dot(n, v) < 0.0) n = -n;
#endif
    float charge = CamoCombat.z;
    RfDew dew = rfCondensation(p, seconds, aa, charge, fx.y);
    vec2 lens = dew.slope * dew.bead;
    vec2 outer = surface.zy + surface.x * shellSlope;
    vec2 warp = vec2(rfMist(outer * 0.86), rfMist(outer * 0.71 + 9.6)) - 0.5;
    vec2 warped = outer + 0.29 * warp;
    float grit = rfMist(outer * 8.3);
    float fine = 1.0 - smoothstep(0.045, 0.22, aa);
    warped += (grit - 0.5) * vec2(0.046, -0.063);
    mat2 slant = mat2(0.84, -0.54, 0.54, 0.84);
    vec4 fault = rfIceFault(slant * warped * vec2(0.22, 0.32) + 3.82);
    float cut = fault.x * 3.6;
    float fragile = rfMist(warped * 1.38 + 2.13);
    float taper = smoothstep(0.20, 0.67, fragile + 0.15 * (grit - 0.5));
    float bevel = exp(-12.0 * cut) * taper;
#ifdef TACZFIXES_SCENE_LIGHTS
    // A shallow depression on each lip breaks up the reflection. Derive the normal
    // from anchored heights, never from the view-dependent inclusions below.
    float height = 0.067 * warp.x + 0.017 * fragile - 0.021 * bevel + 0.0026 * grit;
    vec3 dx = cross(vy, n), dy = cross(n, vx);
    float area = dot(dx, vx);
    float unit = sqrt(abs(area) / max(length(cross(sx, sy)), 1e-12));
    float scale = unit * sign(area) / max(abs(area), 1e-14);
    vec3 slope = (dFdx(height) * dx + dFdy(height) * dy) * scale;
    rfIceNormalDelta = -slope * min(1.0, 0.18 * inversesqrt(max(1e-8, dot(slope, slope)))) * fine;
    // Bend the ray before sampling the buried cracks. The PBR pass uses the same
    // water normal, including on mirrored guns and moving magazine faces.
    vec3 dome = (dot(lens, dFdx(p)) * dx + dot(lens, dFdy(p)) * dy) * scale;
    dome *= min(0.76, 0.69 * inversesqrt(max(1e-8, dot(dome, dome))));
    rfIceNormalDelta += dome;
    vec3 through = refract(-v, safeNormalize(n + dome), 1.0 / 1.31);
    ray = rfIceRay(through, sx, sy, vx, vy);
    vec3 polished = safeNormalize(n + rfIceNormalDelta);
    facing = clamp(dot(polished, v), 0.0, 1.0);
    vec3 reflected = reflect(-v, polished);
    float sky = min(skyExposure, LocalSkyExposure);
    float elevation = (transpose(worldToView()) * reflected).y;
    skyReturn = sky * (0.15 + 0.63 * smoothstep(-0.18, 0.24, elevation)
                     + 0.36 * exp(-12.0 * abs(elevation - 0.13)));
    float sun = sky * sky * CelestialVisibility * SunOcclusion;
    if (sun > 0.0)
        rfIceLight(light, n, through, reflected, worldToView() * CelestialDirection, CelestialColor * sun);
    if (LocalLightStrength1 > 0.0)
        rfIceLight(light, n, through, reflected, LocalLightPos1 - rfViewPosition, LocalLightColor1 * LocalLightStrength1);
    if (LocalLightStrength2 > 0.0)
        rfIceLight(light, n, through, reflected, LocalLightPos2 - rfViewPosition, LocalLightColor2 * LocalLightStrength2);
    if (LocalLightStrength3 > 0.0)
        rfIceLight(light, n, through, reflected, LocalLightPos3 - rfViewPosition, LocalLightColor3 * LocalLightStrength3);
    if (LocalLightStrength4 > 0.0)
        rfIceLight(light, n, through, reflected, LocalLightPos4 - rfViewPosition, LocalLightColor4 * LocalLightStrength4);
#endif
    float energy = light.x / (0.55 + light.x);
    float transmitted = light.y / (0.55 + light.x);
    float ambient = FinishDynamics.x;
    float edge = 1.0 - facing;
    float fresnel = 0.018 + 0.982 * edge * edge * edge * edge * edge;
    vec3 stages = rfStages();

    // Trace a shallow air layer and a deeper plane of trapped fissures. Only
    // the inclusions move relative to the surface as the view crosses a facet.
    float depth = (0.41 + 0.17 * warp.y) * (1.0 + 0.46 * edge);
    vec3 core = surface + ray * depth;
    vec2 inner = core.zy + core.x * veinSlope;
    vec4 vein = rfIceFault(transpose(slant) * (inner + 0.12 * warp) * vec2(0.39, 0.54) + 13.36);
    float buried = vein.w * 1.24;
    float cloud = rfMist(inner * vec2(0.27, 0.48));
    float pool = rfMist(core.zy * vec2(0.54, 0.88) + core.x * vec2(0.38, -0.65));
    float scatter = energy * (0.34 + 0.56 * pool) + transmitted * (1.0 - cloud) * 0.46;
    float veil = smoothstep(0.21, 0.83, 0.56 * cloud + 0.44 * pool);
    float filaments = rfLine(buried, 0.018, aa + 0.024) * smoothstep(0.29, 0.68, fragile + 0.10 * cloud)
                    * min(1.0, 0.036 / aa);
    // A fissure has a bright cut edge and a translucent wall on its far side.
    vec2 axis = transpose(slant) * (fault.yz * vec2(0.79, 1.15));
    float incline = dot(axis, ray.zy + ray.x * shellSlope);
    float shelf = max(0.0, incline) * (0.14 + 0.23 * fragile);
    float wall = (1.0 - smoothstep(shelf, shelf + aa + 0.042, cut)) * taper;
    float lipWidth = 0.009 + 0.018 * taper;
    float lip = rfLine(cut, lipWidth, aa) * taper * min(1.0, 2.0 * lipWidth / aa);
    float faceLight = smoothstep(-0.38, 0.85, incline + 0.24 * transmitted);
    float halo = exp(-5.8 * cut) * taper;
    float cleavage = rfLine(cut - shelf, 0.014, aa + 0.024) * taper * smoothstep(0.04, 0.28, shelf);

    // The draw freezes outwards, each shot travels to the muzzle, a reload
    // seals the surface from the magazine and a kill propagates along the cracks.
    float radius = length(p * vec2(0.76, 1.0));
    float draw = FinishDynamics.y;
    float freeze = exp(-0.94 * abs(radius - (draw * 23.0 - 2.0))) * (1.0 - smoothstep(0.75, 1.0, draw));
    float kick = CamoCombat.x * exp(-0.54 * abs(surface.z + 18.0 * (1.0 - CamoCombat.x)));
    float split = fx.x * exp(-0.67 * abs(radius + 0.66 * warp.x - 24.0 * FinishActions.x));
    float reload = fx.y * exp(-0.62 * abs(radius - surface.y * 0.66 + 5.0 - 22.0 * FinishActions.y));
    float reveal = fx.z * exp(-0.48 * abs(surface.z - 0.6 * surface.y + 32.0 * FinishActions.z - 14.0));
    float pulse = freeze + 0.84 * kick + 1.27 * split + 0.65 * reload + 0.87 * reveal;
    float focus = 0.24 * charge + dot(stages, vec3(0.07, 0.09, 0.12));

    // Exponential red absorption gives the deepest sections their glacial blue.
    // Retain a pale milky return at thin edges and in compressed air bands.
    float thickness = (0.24 + 1.43 * (1.0 - veil) + 0.28 * (1.0 - pool) + 0.14 * fault.w) * (1.0 + 0.31 * edge);
    vec3 transmission = exp(-thickness * vec3(1.78, 0.91, 0.59));
    vec3 ice = vec3(0.028, 0.12, 0.19);
    vec3 snow = vec3(0.88, 0.97, 1.0);
    vec3 color = mix(ice, vec3(0.93, 0.99, 1.0), transmission) * (0.84 + 0.05 * ambient + 0.30 * scatter);
    color += vec3(0.092, 0.17, 0.18) * (scatter + 0.35 * focus + 0.27 * pulse);
    float caustic = exp(-8.3 * buried) * (0.27 + 0.73 * pool);
    color += vec3(0.54, 0.76, 0.88) * (filaments * (0.29 + 0.52 * scatter + focus)
           + caustic * (0.11 + 0.36 * scatter + 0.24 * pulse));
    // Thin stepped planes catch light under the clear shell. The opposite wall
    // stays blue as the bright edge moves with the refracted view.
    // The two closest sites exchange places at a fault. Their squared gap stays
    // continuous even where the second site changes at a three-way junction.
    float tilt = dot(vec2(0.82, 0.57) + warp, slant * (ray.zy + ray.x * veinSlope));
    float strata = 0.5 + 0.5 * cos(15.0 * buried + 3.1 * cloud + 1.7 * warp.y);
    float facets = (0.30 + 0.70 * strata * strata) * exp(-2.4 * buried) * fine;
    color += vec3(0.41, 0.79, 0.98) * facets * (0.09 + 0.13 * (1.0 - ambient) + 0.43 * scatter + 0.19 * reveal)
           * smoothstep(-0.47, 0.64, tilt);
    color *= 1.0 - 0.47 * (1.0 - faceLight) * bevel;
    color = mix(color, vec3(0.56, 0.86, 0.98), wall * (0.18 + 0.42 * faceLight + 0.11 * scatter));
    color += snow * (0.19 * cleavage + lip * (0.39 + 0.43 * faceLight) + halo * (0.08 + 0.17 * scatter));

    // Rime is attached to the exposed surface. It spreads behind a freeze front,
    // recedes under sustained fire and diffuses the highlights beneath it.
    float bands = rfMist((outer + warp * 0.39) * vec2(0.32, 1.21) + 4.9);
    float frost = 0.51 * bands + 0.26 * fragile + 0.23 * (warp.y + 0.5) + 0.12 * halo;
    float rime = smoothstep(0.59, 0.81, frost + 0.16 * (grit - 0.5) * fine + 0.14 * reload
                         + 0.08 * freeze + 0.10 * fx.y + 0.045 * stages.y - 0.08 * charge);
    rime = mix(rime, 0.94, dew.frost) * (1.0 - 0.82 * dew.wet);
    vec3 air = surface + ray * (0.36 * depth);
    vec2 bubbles = rfAirPockets((air.zy + air.x * airSlope) * 3.8, aa * 4.8);
    bubbles *= smoothstep(0.38, 0.78, bands + 0.12 * halo);
    color = color * (1.0 - 0.32 * bubbles.x) + snow * (0.61 * bubbles.y);
    color = mix(color, snow * (0.87 + 0.13 * grit), 0.82 * rime);

    // A branched crystal grows from the receiver during inspection and after kills.
    float growth = max(max(fx.z, fx.x), 0.58 * stages.y + 0.42 * stages.z);
    float crystal = 0.0;
    if (growth > 0.0 && radius < 2.15) {
        vec2 q = slant * p / 1.53;
        crystal = rfDendrite(q, growth, aa / 1.53) * growth * (0.32 + 0.68 * max(fx.z, fx.x));
    }
    float time = rfTau * fract(seconds / 10.0);
    float frostSpark = smoothstep(0.77, 0.96, grit) * fine * (rime + bevel)
                     * smoothstep(0.77, 1.0, cos(dot(outer, vec2(2.3, 4.9)) + 4.0 * time + 8.0 * ray.z));
    float fracture = 0.56 * lip + 0.24 * halo + 0.37 * wall + 0.50 * filaments;
    float radiance = fracture * (0.18 + focus + 0.31 * fx.x + 0.92 * pulse) + 0.68 * crystal + 0.49 * frostSpark;
    color += vec3(0.77, 0.94, 1.0) * radiance + snow * pulse * (0.07 + 0.11 * rime);
    float polish = light.z + (0.08 + 0.21 * edge) * skyReturn + fresnel * (0.35 + 0.48 * skyReturn);
    color = mix(color, snow, min(0.89, polish * (1.0 - 0.73 * rime)));
    if (dew.wet > 0.0) {
        // The near rim shades the ice while the far rim focuses a crescent of light.
        float radial = length(dew.slope);
        float rim = smoothstep(0.62, 1.0, radial);
        vec2 glint = dew.slope + vec2(0.31, 0.43) + 0.25 * ray.zy;
        float spot = exp(-14.0 * dot(glint, glint));
        float lower = smoothstep(0.08, 0.68, dew.slope.y);
        float arc = rfLine(radial - 0.73, 0.11, 0.15) * lower;
        color *= 1.0 - 0.045 * dew.wet - 0.23 * dew.bead * rim * (1.0 - 0.74 * lower);
        color += snow * (0.70 + 0.18 * ambient + 0.26 * energy)
               * (dew.bead * (0.88 * spot + 0.48 * arc + 0.09 * lower) + 0.12 * dew.wet * skyReturn);
    }
    taczfixesMetallic = 0.0;
    taczfixesRoughness = mix(0.105 + 0.45 * rime + 0.10 * bevel + 0.045 * fragile, 0.052, dew.wet);
    float innerGlow = 0.07 * transmission.b * (1.0 - 0.82 * rime);
    return vec4(color, 0.012 + innerGlow + 0.83 * radiance + 0.22 * lip + 0.14 * caustic * scatter + 0.08 * pulse);
}

// The receiver and the two Bedrock models share one chart, with the barrel towards -Z.
uniform vec4 LegendMount; // Fleet scale/offset, or armor nose, longitudinal scale, height and magazine center.
bool rfModelCoat = false;

vec3 rfModelPoint(vec2 chart) {
#ifdef TACZFIXES_SCENE_LIGHTS
    vec3 point = finishPosition;
#else
    vec3 point = vec3(0, chart.y, chart.x);
#endif
    point.y -= LegendMount.w;
    return point / max(LegendMount.xyz, vec3(0.01));
}

float rfDeploy() {
    return smoothstep(0.05, 0.95, FinishDynamics.x) * (1.0 - smoothstep(0.0, 1.0, FinishDynamics.y));
}

vec3 rfCoreTint(float charge) {
    return mix(vec3(1.0, 0.81, 0.064), vec3(1.0, 0.125, 0.024), smoothstep(0.0, 1.0, charge));
}

// Approximate the spill of the luminous bus by integrating along its finite length.
// The cheek pieces and the outer wing tips are much farther from the bus than the sockets.
float rfBusLight(vec2 p, float depth) {
    float r = sqrt(0.44 + p.y * p.y + depth * depth);
    return (atan((27.7 - p.x) / r) - atan((19.5 - p.x) / r)) * (0.25 / r);
}

// A panel is milled in two passes: stepped joints, then smaller recessed trays
// and traces. Keep the line spacing in model units when a wing changes angle.
vec3 rfGunmetal(vec2 p, vec3 n, vec3 eye, float aa, float depth, out float trace) {
    vec2 grid = vec2(p.x + 0.87 * p.y, p.y - 0.11 * p.x) * vec2(0.36, 0.76);
    grid.x += floor(grid.y) * 0.41;
    vec2 tile = floor(grid);
    float seed = rfHash(tile);
    vec2 local = (fract(grid) - 0.5) * vec2(2.56, 1.22);
    float joint = min(1.28 - abs(local.x), 0.61 - abs(local.y));
    vec2 q = p;
    if (seed < 0.38) q = vec2(-p.y, p.x);
    else if (seed > 0.77) q = rfTurn(0.77) * p;
    q += vec2(seed, seed * 9.0);
    float row = floor(q.y * 3.65);
    float key = rfHash(vec2(row, tile.x));
    float pitch = 0.45 + 1.41 * key;
    vec2 bounds = vec2(pitch * 0.5, 0.137);
    vec2 cell = mod(q + vec2(3.0 * key, 0.0), 2.0 * bounds) - bounds;
    vec2 margin = bounds - abs(cell);
    float tray = min(margin.x, margin.y);
    float groove = rfLine(tray - 0.037, 0.012, aa);
    float bevel = rfLine(tray - 0.065, 0.012, aa);
    float slot = rfLine(abs(cell.y) - 0.054, 0.013, aa) * step(0.11, margin.x);
    float pin = rfLine(length(cell - bounds + 0.11), 0.026, aa);
    float fine = 1.0 - smoothstep(0.036, 0.112, aa);
    float scribe = rfLine(fract(q.x * 7.3) - 0.5, 0.12, aa * 7.3) * step(0.55, seed) * step(0.25, key);
    float relief = ((0.067 * bevel - 0.057 * groove) * (0.3 + key)
            + 0.075 * pin + slot * (key > 0.6 ? 0.055 : -0.032) + 0.046 * scribe) * fine;
    relief += 0.080 * rfLine(joint - 0.046, 0.014, aa) - 0.072 * rfLine(joint, 0.019, aa);
    trace = step(0.8, seed) * (slot * step(0.48, key) + 0.6 * pin) * fine;

    vec3 r = reflect(-eye, n);
    float sky = 0.5 + 0.5 * cos(0.41 * p.x + 0.94 * p.y + 3.2 * r.x - 2.5 * r.y + depth);
    float sheen = smoothstep(0.55, 1.0, sky) * 0.096;
    float rim = pow(1.0 - clamp(abs(dot(eye, n)), 0.0, 1.0), 3.0);
    float value = 0.105 + 0.045 * seed + 0.034 * key + sheen + 0.10 * n.y
                + 0.07 * rim + 0.075 * (1.0 - smoothstep(-1.6, 1.1, p.y)) + relief;
    return vec3(0.91, 0.94, 1.05) * max(0.036, value)
         + vec3(0.16, 0.18, 0.22) * pow(max(0.0, sky), 24.0) * (0.22 + 0.78 * seed);
}

vec4 rfObsidianStarsPaint(vec2 chart, float t, vec3 fx, float aa, float fine) {
    rfModelCoat = true;
#ifdef TACZFIXES_SCENE_LIGHTS
    vec3 s = finishPosition;
#else
    vec3 s = vec3(0.0, chart.y, chart.x);
#endif
    vec2 p = vec2((s.z - LegendMount.x) * LegendMount.y, s.y / max(0.3, LegendMount.z));
    vec3 eye = -rfViewPosition * inversesqrt(max(dot(rfViewPosition, rfViewPosition), 1e-8));
    vec3 n = rfViewNormal * inversesqrt(max(dot(rfViewNormal, rfViewNormal), 1e-8));
    float charge = clamp(CamoCombat.y * 0.2, 0.0, 1.0);
    vec3 light = rfCoreTint(charge);
    float trace;
    vec3 color = rfGunmetal(chart + vec2(1.5, 0.0), n, eye, aa, 0.0, trace);
    float brightness = trace * (0.16 + 0.27 * charge);
    // This part stays on the animated gun, including the magazine during reload.
    float y = s.y - 2.0;
    float z = (s.z - LegendMount.w - FinishDynamics.y * (s.y - 2.65)) * 4.12 / max(FinishDynamics.x, 0.2);
    float cut = max(abs(z) - 1.22, max(y - 3.3 - 0.52 * z, 0.65 * z - y + 0.36));
    if (FinishDynamics.x < 0.2) cut = 100.0;
    float window = 1.0 - smoothstep(-aa, aa, cut);
    float lip = rfLine(cut - 0.14, 0.042, aa);
    float latch = max(abs(z - 0.4) - 0.72, abs(y - 3.41 - 0.38 * z) - 0.86);
    float band = rfLine(latch, 0.19, aa) * step(0.2, FinishDynamics.x);
    float under = smoothstep(1.6, 2.5, p.y);
    float ribs = rfLine(fract((z + 0.25 * y) * 2.45) - 0.5, 0.095, aa * 2.45);
    color *= 0.72 + 0.37 * under + 0.18 * step(0.0, z - y * 0.9);
    color += vec3(0.36, 0.38, 0.42) * (lip + band * (0.36 + 0.54 * ribs)) * fine;
    color = mix(color, vec3(0.04, 0.05, 0.07), rfLine(cut - 0.26, 0.05, aa));
    float clampPlate = rfLine(z - y * 0.63 + 1.95, 0.17, aa) * step(2.1, y)
                     * rfLine(y - 3.78, 1.74, aa) * step(0.2, FinishDynamics.x);
    float lower = rfLine(y + 0.54 * z - 5.34, 0.11, aa) * rfLine(z, 1.65, aa) * step(0.2, FinishDynamics.x);
    color += vec3(0.26, 0.27, 0.28) * (clampPlate + lower) * (0.35 + ribs);
    color *= 1.0 - window * 0.72;
    brightness += window * (1.0 - band) * (0.72 + 0.22 * cos(0.63 * y) + 0.16 * fx.x);
    color += light * (brightness + 0.14 * exp(-2.2 * abs(cut)) * under);
    color += light * (0.53 + 0.61 * charge) * rfBusLight(p, 0.62);
    taczfixesMetallic = 0.82;
    taczfixesRoughness = 0.27;
    return vec4(color, brightness * (0.42 + 0.40 * charge));
}

// Same curved orbit, terminator, moving cloud layers and sun in the viewing port and gun.
vec4 rfOrbitDawn(vec2 p, float t, float aa, float fine) {
    vec3 stage = rfStages();
    vec3 fx = rfEnvelope();
    float day = dot(stage, vec3(0.14, 0.28, 0.58));
    vec2 parallax = rfViewPosition.xy / max(length(rfViewPosition), 0.001);
    p += parallax * vec2(0.46, -0.36);
    float altitude = 0.15 + 0.048 * p.x * p.x - p.y;
    vec2 starMap = (p + vec2(sin(t), cos(t)) * 0.075 + parallax * 0.65) * vec2(2.2, 3.0);
    float seed = rfHash(floor(starMap));
    float star = rfLine(length(fract(starMap) - 0.5), 0.023 + 0.049 * seed, aa * 2.0)
            * smoothstep(0.62, 0.91, seed) * (0.67 + 0.33 * sin(3.0 * t + 40.0 * seed));
    float mist = rfMist(p * 0.65 + parallax);
    vec3 sky = mix(vec3(0.013, 0.026, 0.090), vec3(0.072, 0.17, 0.34), mist * mist);
    sky += vec3(0.65, 0.87, 1.0) * star * fine;
    vec2 sun = p - vec2(0.86, 0.86 - day * 1.65 - 0.12 * fx.x);
    float r = length(sun);
    float dawn = exp(-abs(altitude) * 1.37 - 0.25 * abs(sun.x)) * (0.12 + 1.18 * day);
    sky += vec3(1, 0.32, 0.052) * dawn;
    vec2 world = vec2(p.x, p.y + altitude * 0.48) + vec2(0.17 * sin(t), 0.07 * cos(t));
    float land = rfMist(world * 2.25) + 0.51 * rfMist(world * 6.4) + 0.24 * rfMist(world * 17.0);
    vec2 wind = vec2(sin(t), cos(t)) * 0.38;
    float cloud = 0.66 * rfMist(3.0 * world + wind) + 0.34 * rfMist(8.2 * world + wind * 2.0);
    float weather = smoothstep(0.51, 0.83, cloud + 0.08 * sin(world.y * 14.0 + land));
    float coast = smoothstep(0.75, 0.95, land);
    float lights = rfLine(land - 0.88, 0.083, aa * 0.8) * smoothstep(0.72, 1.0, rfHash(floor(world * 19.0)));
    float morning = day * exp(-0.16 * abs(sun.x) + 0.33 * min(0.0, altitude));
    vec3 sea = mix(vec3(0.018, 0.062, 0.17), vec3(0.03, 0.16, 0.23), coast);
    sea += vec3(0.09, 0.39, 0.56) * morning;
    sea += vec3(1.0, 0.53, 0.19) * lights * fine * (1.0 - morning);
    sea = mix(sea, mix(vec3(0.19, 0.28, 0.42), vec3(1.0, 0.74, 0.51), morning), weather);
    float shade = exp(-0.62 * abs(p.y - 0.94 - 0.12 * sin(t * 2.0)) - 0.17 * abs(p.x + 2.8));
    sea *= 1.0 - 0.51 * shade * rfDeploy();
    float air = exp(-abs(altitude) / (0.094 + aa));
    float flare = (0.38 + fx.x * 0.24) * exp(-r * 1.13) + exp(-r * 3.5)
                + 0.56 * exp(-14.0 * abs(sun.y) - 0.65 * abs(sun.x));
    float corona = flare * smoothstep(0.05, 0.54, day)
                 + 1.0 - smoothstep(0.25 - aa, 0.26 + aa, r);
    sky += vec3(1, 0.74, 0.40) * corona;
    float horizon = smoothstep(-aa, aa, altitude);
    vec3 color = mix(sea, sky, horizon);
    color += mix(vec3(0.21, 0.74, 1.0), vec3(1, 0.69, 0.33), day) * (air + dawn * 0.15);
    float volley = stage.z * fx.x * rfLine(sun.y + 0.39 + 0.29 * p.x, 0.022, aa)
                 * exp(-1.6 * abs(sun.x + 8.0 - 24.0 * FinishActions.x));
    color += vec3(0.84, 0.96, 1.0) * volley;
    return vec4(color, 0.13 * star + 0.46 * air + 0.83 * horizon * corona + volley
            + 0.38 * lights * fine * (1.0 - morning) * (1.0 - horizon));
}

vec4 rfFleetPaint(vec2 chart, float t, vec3 fx, float aa, float fine) {
    rfModelCoat = true;
    vec3 s = rfModelPoint(chart);
    vec2 p = s.zy + 0.084 * s.x;
    vec3 stage = rfStages();
    vec4 planet = rfOrbitDawn(p, t, aa, fine);
    float flight = rfDeploy();
    // Sloped white armour with orange rescue stripes and twin accelerator rails.
    float seam = abs(p.y - 0.22) - 1.86 + 0.4 * abs(sin(0.39 * p.x));
    float front = -p.x - 5.6 + 0.65 * p.y;
    float armor = max(smoothstep(-aa, aa, front), smoothstep(-aa, aa, seam) * (1.0 - smoothstep(0.65, 1.65, seam)));
    vec2 cell = vec2(p.x + 0.49 * p.y, p.y) / vec2(3.36, 1.24);
    vec2 edge = abs(fract(cell) - 0.5);
    float plate = 1.0 - smoothstep(0.443 - aa * 0.26, 0.466 + aa * 0.26, max(edge.x, edge.y));
    float ceramic = step(0.26, rfHash(floor(cell))) * plate;
    vec3 panels = mix(vec3(0.041, 0.093, 0.185), vec3(0.37, 0.53, 0.68), plate);
    panels = mix(panels, vec3(0.86, 0.92, 0.96), ceramic);
    float chevron = smoothstep(0.54, 0.62, fract((p.x - abs(p.y) * 0.64) * 2.25));
    chevron *= rfLine(p.x + 7.65, 1.04, aa) * rfLine(p.y, 0.67, aa) * fine;
    float blaze = max(chevron, rfLine(front - 0.29, 0.11, aa));
    panels = mix(panels, vec3(1.0, 0.36, 0.046), blaze);
    vec3 color = mix(planet.rgb, panels, armor);
    float track = abs(p.y) - 0.48 - 0.055 * max(-p.x - 10.0, 0.0);
    float rail = rfLine(track, 0.049, aa) * smoothstep(3.8, 7.2, -p.x);
    float conduit = p.y - 0.72 + 0.76 * smoothstep(4.4, 5.6, p.x) - 0.27 * smoothstep(9.0, 9.5, p.x);
    float route = smoothstep(2.9, 4.2, p.x) * (rfLine(conduit, 0.046, aa) + 0.51 * rfLine(conduit - 0.23, 0.016, aa));
    float edgeLight = rfLine(seam, 0.045, aa) * (1.0 - armor);
    float charge = CamoCombat.z;
    float pulse = 0.5 + 0.5 * sin(p.x * 1.78 - t * 8.0);
    float fire = exp(-0.74 * abs(p.x + 21.0 * (1.0 - CamoCombat.x))) * smoothstep(0.0, 0.18, CamoCombat.x);
    float ring = exp(-0.95 * abs(p.x - 12.2)) * (1.0 - flight + 0.46 * fx.x);
    float refill = exp(-0.57 * abs(p.x - 14.0 + 30.0 * FinishActions.y)) * fx.y;
    float ion = 0.34 * edgeLight + rail * (0.55 + 1.23 * fire + 0.54 * charge)
              + route * (0.28 + 0.57 * pulse + 0.9 * fx.x) + 0.33 * ring + refill * 0.31;
    // The projected wave reverses with the carrier as it passes through the second gate.
    if (flight > 0.0 && flight < 1.0) {
        float wave = abs(p.x + 0.46 * p.y - mix(8.0, -13.0, flight));
        ion += 4.0 * flight * (1.0 - flight) * (0.27 * exp(-wave) + 0.71 * rfLine(wave, 0.065, aa));
    }
    // Engine bounce on the buffer tube, lit from the same end as the carrier.
    vec3 engine = vec3(3.18, -4.59, 9.31);
    vec3 delta = vec3(abs(s.x), s.yz) - engine;
    float light = (0.26 + 0.39 * charge + 0.28 * stage.z) * flight / (1.0 + dot(delta, delta) * 0.14);
    color = mix(color, vec3(0.08, 0.89, 1.0), clamp(ion, 0.0, 1.0));
    color += vec3(0.10, 0.6, 1.0) * (light + 0.42 * fire + ion * 0.27);
    // With the fleet withdrawn the ground track remains visible as a blue wireframe.
    vec2 map = vec2(p.x * 0.52, p.y);
    float hull = max(abs(map.y) - 0.60, abs(map.x) - 2.31 + 0.56 * abs(map.y));
    float outline = rfLine(hull, 0.036, aa) + rfLine(map.y, 0.02, aa) * step(abs(map.x), 2.24);
    outline *= (1.0 - flight) * (0.58 + 0.30 * sin(16.0 * map.y - 6.0 * t));
    color += vec3(0.16, 0.83, 1.0) * outline;
    // Five recessed lamps above the chart follow the same streak as the squadron.
    float slot = (3.5 - p.x + 0.45 * p.y) / 0.56;
    float lamps = rfLine((fract(slot) - 0.5) * 0.56, 0.17, aa) * rfLine(p.y + 1.04, 0.10, aa)
                * step(0.0, slot) * (1.0 - step(5.0, slot)) * fine;
    float lit = smoothstep(0.0, 1.0, CamoCombat.y - floor(slot));
    vec3 lamp = mix(vec3(0.07, 0.23, 0.32), vec3(0.27, 0.95, 1.0), lit);
    color = mix(color, lamp, lamps);
    float signal = lamps * lit;
    if (fx.y > 0.0) {
        // Two luminous paths cross the receiver in time with the jets overhead.
        float offset = 0.78 * sin(0.58 * p.x + rfTau * (1.2 * FinishActions.y + 0.15));
        vec2 d = abs(p.y + vec2(offset, -offset));
        vec2 paths = 1.0 - smoothstep(vec2(0.048 - aa), vec2(0.048 + aa), d);
        paths += 0.36 * exp(-8.0 * d);
        paths *= fx.y * (0.53 + 0.47 * refill) * (1.0 - smoothstep(5.5, 13.0, abs(p.x))) * fine;
        color += vec3(0.13, 0.86, 1.0) * paths.x + vec3(1.0, 0.42, 0.07) * paths.y;
        signal += paths.x + paths.y;
    }
    taczfixesMetallic = 0.08 + 0.53 * armor;
    taczfixesRoughness = mix(0.22, 0.38, armor);
    return vec4(color, planet.a * (1.0 - armor) + 0.69 * ion + 0.37 * light + 0.46 * outline + 0.84 * signal);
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
    else if (style == 9) paint = rfMoltenCore(p, time, fx, aa, fine);
    else if (style == 10) paint = rfOrbitalVerdict(p, time, fx, aa, fine);
    else if (style == 11) paint = rfCherrySoda(p, time, fx, aa, fine);
    else if (style == 12) paint = rfStarryNight(p, time, fx, aa, fine);
    else if (style == 13) paint = rfIceAge(p, t, fx, aa);
    else if (style == 14) paint = rfObsidianStarsPaint(p, time, fx, aa, fine);
    else if (style == 15) paint = rfFleetPaint(p, time, fx, aa, fine);
    else return vec4(p0.rgb, 0.0);
    float visible = max(rfMoonLight.a, 1.0 - smoothstep(0.42, 1.55, pixel));
    return mix(vec4(p0.rgb, 0.0), clamp(paint, 0.0, 1.0), visible);
}

// Solid hulls share the weapon's depth buffer. Move highlights along their UVs
// without clipping away the silhouette or exposing the back of the shell.
vec4 rfOrbitalPart(vec2 q, int part, float t, vec3 fx) {
    vec3 stage = rfStages();
    vec3 cycle = rfOrbitalCycle(t);
    float shot = CamoCombat.x;
    float energy = 0.48 + dot(stage, vec3(0.07, 0.09, 0.12)) + 0.16 * CamoCombat.z
                 + 0.28 * fx.x + 0.15 * fx.z - 0.16 * fx.y + 0.29 * cycle.x;
    vec3 white = vec3(0.86, 0.95, 1.0);
    vec3 gold = vec3(1.0, 0.62, 0.16);
    float u = q.x;
    if (part == 6) {
        float glint = pow(0.5 + 0.5 * cos(3.7 * q.y + 4.6 * u - 7.0 * t), 4.0);
        vec3 facet = mix(vec3(0.15, 0.38, 0.96), gold, 0.40 + 0.40 * cos(3.1 * u + 3.0 * t));
        rfOrnamentEmission = 0.26 + energy * (0.41 + glint);
        return vec4(mix(facet, white, min(1.0, glint + 0.27 * cycle.y + 0.21 * fx.x)), 1.0);
    }
    float run = pow(0.5 + 0.5 * cos(rfTau * u + 3.0 * t), 7.0);
    float fire = exp(-9.0 * abs(u - shot)) * smoothstep(0.0, 0.16, shot);
    float refill = exp(-8.0 * abs(u + FinishActions.y - 1.0)) * fx.y;
    float scan = exp(-11.0 * abs(u + cycle.z - 1.0)) * cycle.x;
    float light = min(1.0, 0.32 * run + 0.87 * fire + 0.61 * refill + 0.21 * fx.x + 0.58 * scan);
    if (part == 4 || part == 5) {
        float progress = part == 4 ? u : 1.0 - u;
        float phase = fract(1.7 * progress + 5.0 * t / rfTau);
        float head = pow(0.5 + 0.5 * cos(rfTau * phase), 16.0);
        float tail = smoothstep(0.0, 0.06, phase) * exp(-3.8 * phase) * (1.0 - smoothstep(0.73, 1.0, phase));
        vec3 stream = part == 4 ? vec3(0.035, 0.79, 1.0) : vec3(0.25, 0.34, 1.0);
        stream = mix(stream, gold, min(1.0, scan + fx.x * 0.61 + stage.z * 0.18));
        rfOrnamentEmission = 0.27 + energy * (0.34 + head + tail) + 0.36 * light;
        return vec4(mix(stream, white, min(1.0, head + 0.44 * tail + 0.45 * light)), 1.0);
    }
    if (part == 2) {
        rfOrnamentEmission = 0.32 + 0.56 * energy + 0.54 * light;
        return vec4(mix(rfIce, white, min(1.0, 0.47 * energy + light)), 1.0);
    }
    if (part == 1) {
        rfOrnamentEmission = 0.055 + 0.16 * light;
        return vec4(mix(vec3(0.14, 0.23, 0.36), vec3(0.66, 0.81, 0.98),
                        0.38 + 0.27 * cos(u * 4.5 + t) + 0.30 * light), 1.0);
    }
    float v = q.y;
    float aa = clamp(fwidth(v) * 0.55, 0.018, 0.36);
    if (part == 3) {
        float ridge = 0.57 * v + 0.47 * u;
        float prism = 0.5 + 0.5 * cos(ridge * 4.3 + 2.0 * t + u * 2.1);
        float seam = rfLine(abs(ridge - 0.28) - 0.29, 0.037, aa * 0.56);
        float channel = rfLine(v + 0.23 + 0.35 * smoothstep(0.19, 0.42, u), 0.08, aa);
        vec3 alloy = mix(vec3(0.035, 0.08, 0.21), vec3(0.35, 0.52, 0.87), prism);
        alloy = mix(alloy, white, 0.62 * smoothstep(0.49 - aa, 0.49 + aa, ridge));
        float tip = smoothstep(0.62, 0.95, u) * (0.31 + 0.69 * cycle.x);
        float flux = channel * (0.52 + light) + seam * 0.39 + 0.54 * tip;
        rfOrnamentEmission = 0.07 + flux * energy + light * 0.18;
        return vec4(alloy + rfIce * flux + gold * tip * (0.51 + fx.z + fx.x), 1.0);
    }
    float facet = smoothstep(-aa, aa, v - 0.21 + 0.30 * smoothstep(0.53, 0.64, u));
    float sheen = 0.5 + 0.5 * cos(3.5 * u + 1.7 * v + t);
    float bevel = smoothstep(0.82 - aa, 0.95 + aa, abs(v));
    float trace = rfLine(v + 0.60 - 0.35 * smoothstep(0.14, 0.20, u), 0.047, aa);
    float tabs = rfLine(v - 0.52, 0.15, aa) * smoothstep(0.22, 0.43, cos(112.0 * u - 1.7 * v))
               * rfLine(u - 0.82, 0.081, 0.008) * (1.0 - smoothstep(0.006, 0.024, fwidth(u)));
    vec3 glass = mix(vec3(0.045, 0.12, 0.25), vec3(0.30, 0.57, 0.83), 0.22 + 0.51 * sheen + 0.21 * facet);
    glass += vec3(0.18, 0.24, 0.32) * pow(sheen, 9.0) + rfIce * light * 0.43;
    float glow = (0.27 * bevel + trace * 0.74 + tabs * 0.49) * (energy + light);
    rfOrnamentEmission = 0.045 + glow * 0.62 + light * 0.14;
    return vec4(mix(glass, white, clamp(glow + 0.33 * bevel, 0.0, 1.0)), 1.0);
}

vec4 rfSodaPart(vec2 q, int part, float t, vec3 fx, float aa) {
    float r = length(q);
    float power = 0.18 * CamoCombat.z + 0.22 * fx.x + 0.14 * fx.z;
    if (part == 0) {
        vec2 leaf = rfTurn(-0.43) * (q - vec2(0.34, 0.32));
        float edge = abs(leaf.y) + 0.64 * leaf.x * leaf.x - 0.20;
        float vein = rfLine(leaf.y, 0.024, aa);
        vec3 mint = mix(vec3(0.045, 0.52, 0.52), vec3(0.64, 1.0, 0.85),
                        clamp(0.64 + leaf.y * 2.8 + 0.48 * vein, 0.0, 1.0));
        float ring = rfLine(r - 0.29, 0.091, aa);
        vec3 clasp = mix(vec3(0.90, 0.43, 0.19), vec3(1.0, 0.96, 0.75), smoothstep(-0.2, 0.22, q.y));
        rfOrnamentEmission = 0.13 + power;
        return vec4(mix(mint, clasp, ring), max(ring, 1.0 - smoothstep(-aa, aa, edge)));
    }
    if (part == 1) {
        rfOrnamentEmission = 0.12;
        return vec4(mix(vec3(0.78, 0.31, 0.19), vec3(1.0, 0.96, 0.64),
                        1.0 - smoothstep(0.15, 0.85, abs(q.y))), 1.0);
    }
    if (part <= 3) {
        float light = sin(2.0 * t + float(part)) * 0.13 + 0.19 * fx.z;
        vec2 fruit = q * vec2(1.02, 1.08);
        fruit.y += 0.15 * exp(-16.0 * q.x * q.x) * smoothstep(0.0, 0.65, q.y);
        float d = length(fruit);
        float z = sqrt(max(0.0, 0.86 - d * d));
        float rim = rfLine(d - 0.83, 0.026, aa + 0.04);
        float transmitted = exp(-3.8 * length(q - vec2(0.31 - light, -0.43)));
        float streak = rfLine(length(q + vec2(0.10, -0.02)) - 0.57, 0.058, aa)
                     * smoothstep(0.18, 0.54, q.y - q.x + light);
        float spot = rfLine(length(q - vec2(-0.26 + light, 0.36)), 0.103, aa);
        vec3 ruby = mix(vec3(0.41, 0.014, 0.19), vec3(1.0, 0.03, 0.22), 0.39 * z + 0.61 * d);
        ruby += vec3(0.94, 0.49, 0.12) * transmitted + vec3(0.58, 0.23, 0.72) * rim;
        ruby += vec3(1.0, 0.88, 0.98) * (spot + 0.77 * streak);
        rfOrnamentEmission = 0.16 + power + 0.46 * transmitted + 0.43 * (spot + streak);
        return vec4(ruby, 1.0 - smoothstep(0.91 - aa, 0.91 + aa, d));
    }
    float seed = float(part) * 2.39996;
    float age = part >= 24 ? FinishActions.x : fract(fract(float(part - 4) * 0.618034 + 0.23)
            + t * float(4 + (part - 4) % 4) / rfTau);
    float pop = smoothstep(0.64, 0.84, age);
    float rim = rfLine(r - (0.68 + 0.15 * pop), 0.066, aa);
    vec3 film = mix(vec3(1.0, 0.32, 0.68), vec3(0.38, 0.95, 1.0), 0.5 + 0.5 * sin(seed + t + 3.6 * q.y));
    float shine = rfLine(length(q - vec2(-0.29, 0.31)), 0.135, aa)
                + rim * smoothstep(0.31, 0.84, q.x - q.y);
    float flash = rfLine(rfStar(rfTurn(seed + t) * q), 0.81, aa * 1.65) * pop;
    float alpha = (0.24 * rfLine(r, 0.67, aa) + 0.78 * rim + shine) * (1.0 - pop);
    rfOrnamentEmission = 0.32 + power + 0.55 * (shine + flash);
    return vec4(mix(film, vec3(1.0), min(1.0, shine + flash)), min(1.0, alpha + flash));
}

// Strands of light turn into brush marks along the same projected ribbon.
vec4 rfStarryStroke(vec2 q, int part, float t, vec3 fx) {
    float oil = smoothstep(0.18, 0.82, FinishDynamics.x);
    float power = 0.22 * fx.z + 0.30 * fx.x + 0.14 * CamoCombat.z;
    vec3 gold = vec3(1.0, 0.81, 0.21);
    vec3 pearl = vec3(0.91, 0.97, 1.0);
    if (part != 0) {
        float seed = float(part) * 2.39996;
        float pulse = 0.5 + 0.5 * sin(t * 5.0 + seed);
        float r = length(q);
        vec2 local = rfTurn(0.45 * sin(t + seed) + oil * (0.68 * sin(t) + 3.1 * r)) * q;
        float pin = 1.0 - smoothstep(0.33, 0.95, rfStar(local));
        float paint = rfMist(local * vec2(3.8, 1.94) + seed);
        float spiral = sin(r * 15.0 - 2.0 * atan(q.y, q.x + 0.00001) - t + seed + paint * 1.7);
        float curl = smoothstep(-0.22, 0.63, spiral + 1.24 * paint - 0.58);
        float alpha = mix(max(pin, 0.5 * exp(-3.4 * r)), max(curl, 1.0 - smoothstep(0.1, 0.47, r))
                        * (1.0 - smoothstep(0.67, 0.98, r)), oil);
        vec3 ink = part % 3 == 0 ? vec3(0.06, 0.29, 0.64) : gold;
        ink *= 0.58 + 0.52 * paint + 0.13 * spiral;
        rfOrnamentEmission = (0.53 + 0.25 * pulse + power) * (1.0 - 0.74 * oil);
        return vec4(mix(mix(gold, pearl, pin * pulse), ink, oil), alpha);
    }
    float u = q.x;
    float v = q.y;
    float taper = smoothstep(0.0, 0.21, u) * (1.0 - smoothstep(0.67, 1.0, u));
    float head = pow(0.5 + 0.5 * cos(8.4 * u - 3.0 * t), 8.0);
    float center = v - 0.21 * sin(16.0 * u - t * 2.0);
    float line = exp(-5.4 * abs(center));
    float echo = exp(-9.0 * abs(v + 0.54 * sin(12.0 * u + t)));
    vec3 glow = mix(vec3(0.17, 0.40, 0.96), vec3(0.43, 0.95, 1.0), line + echo * 0.44);
    float drag = 0.31 * sin(t - 8.6 * u);
    float paint = rfMist(vec2(9.0 * u + drag, 3.1 * center));
    float bristles = rfMist(vec2(26.0 * u + drag, 7.6 * center + 0.77 * paint));
    float gap = sin(23.0 * u - t + 2.5 * paint) + 0.44 * cos(42.0 * u + t + 1.8 * v);
    float width = 0.19 + 0.62 * paint + 0.66 * (bristles - 0.5);
    float ink = 1.0 - smoothstep(width - 0.14, width + 0.07, abs(center));
    float split = rfLine(center + 0.63 - 0.14 * sin(u * 22.0 + t), 0.089, 0.064);
    ink *= smoothstep(-0.68, -0.11, gap + 0.79 * (bristles - 0.5));
    ink = max(ink, split * smoothstep(0.27, 0.65, bristles));
    vec3 pigment = mix(vec3(0.03, 0.46, 0.88), pearl, smoothstep(0.27, 0.51, paint + 0.14 * center));
    pigment = mix(pigment, mix(vec3(0.72, 0.34, 0.025), gold, bristles),
                  smoothstep(0.02, 0.23, sin(u * 9.74 - 0.42 * sin(t)) + 0.96 * center));
    vec3 color = mix(glow, pigment, oil);
    float opacity = mix(0.18 + 0.88 * line + 0.53 * echo, ink, oil);
    rfOrnamentEmission = (0.29 + 0.40 * line + 0.44 * head + power) * (1.0 - 0.54 * oil);
    float alpha = min(1.0, opacity + 0.32 * head * (1.0 - oil)) * taper;
    return vec4(mix(color, pearl, head * 0.42), alpha * (1.0 - smoothstep(0.71, 1.0, abs(v))));
}

vec4 rfIceDebris(vec2 q, int part, float t, float aa) {
    float seed = float(part) * 2.399963;
    float light = 0.83 + 0.17 * FinishDynamics.x;
    if (part >= 30) {
        // The hanging cap narrows toward its attachment. A free drop rounds off.
        bool hanging = part == 30;
        vec2 bead = q;
        if (hanging) {
            bead.y += 0.15;
            bead.x *= 1.08 + 0.53 * bead.y;
        } else {
            bead.y *= 0.82;
        }
        float d = length(bead);
        float lobe = 1.0 - smoothstep(0.66 - aa, 0.66 + aa, d);
        if (hanging) {
            float neck = rfLine(q.x, 0.15 + 0.16 * q.y * q.y, aa) * smoothstep(0.12, 0.51, q.y);
            lobe = max(lobe, neck);
        }
        float rim = rfLine(d - 0.55, 0.07, aa + 0.04);
        float glint = rfLine(length(bead - vec2(-0.21, 0.25)), 0.14, aa);
        float caustic = rim * smoothstep(0.12, 0.54, -bead.y);
        vec3 water = mix(vec3(0.055, 0.22, 0.32), vec3(0.61, 0.88, 0.97), 0.48 + 0.39 * bead.y);
        water += vec3(0.74, 0.94, 1.0) * (0.24 * rim + 0.68 * caustic + 0.88 * glint);
        rfOrnamentEmission = 0.025 + 0.14 * glint;
        return vec4(water * light, lobe * min(1.0, 0.54 + 0.34 * rim + glint));
    }
    if (part >= 24) {
        // The six long faces and their bevels share a highlight near the tip.
        vec3 normal = cross(dFdx(rfViewPosition), dFdy(rfViewPosition));
        normal *= inversesqrt(max(dot(normal, normal), 1e-30));
        vec3 view = -rfViewPosition * inversesqrt(max(dot(rfViewPosition, rfViewPosition), 1e-14));
        float edge = 1.0 - abs(dot(view, normal));
        float rim = smoothstep(0.84, 1.0, abs(q.y)) + 0.48 * rfLine(q.x - 0.74, 0.018, aa);
        float facet = 0.5 + 0.5 * dot(normal, vec3(0.38, 0.77, 0.51));
        float gleam = pow(0.5 + 0.5 * cos(5.8 * q.x - 3.0 * t + 0.44 * seed), 10.0);
        float pulse = rfEnvelope().x + 0.52 * CamoCombat.x;
        vec3 crystal = mix(vec3(0.028, 0.19, 0.32), vec3(0.60, 0.91, 1.0), 0.81 * facet * facet + 0.16 * q.x);
        crystal += vec3(0.68, 0.91, 1.0) * (0.22 * rim + 0.13 * edge + 0.17 * gleam + 0.09 * pulse);
        rfOrnamentEmission = 0.08 + rim * 0.12 + gleam * 0.17 + pulse * 0.24;
        return vec4(crystal * light, 1.0);
    }
    if (part >= 16) {
        vec2 flake = rfTurn(seed + t * float(2 + part % 4)) * q;
        float snow = rfDendrite(flake, 0.85, aa);
        float center = rfLine(length(q), 0.15, aa);
        rfOrnamentEmission = 0.24 + 0.22 * center;
        return vec4(vec3(0.76, 0.93, 1.0) * light, min(1.0, snow + center));
    }
    vec2 shard = rfTurn(seed + float(9 + part % 8) * t) * q;
    float spin = sin(seed + float(11 + part % 6) * t);
    float width = 0.20 + 0.26 * abs(spin);
    shard.x += 0.21 * shard.y;
    float d = abs(shard.x) + width * abs(shard.y) - width * (0.79 + 0.12 * shard.y);
    float plane = smoothstep(-aa, aa, shard.x + 0.19 * shard.y);
    float flash = pow(abs(spin), 10.0);
    vec3 crystal = mix(vec3(0.13, 0.47, 0.73), vec3(0.74, 0.94, 1.0), plane);
    crystal += vec3(0.67, 0.83, 0.90) * (0.62 * rfLine(d, 0.051, aa) + flash);
    rfOrnamentEmission = 0.12 + 0.33 * flash;
    return vec4(crystal * light, 1.0 - smoothstep(-aa, aa, d));
}

#ifdef TACZFIXES_SCENE_LIGHTS
vec4 rfTransitGate(vec2 uv, float t, float visibility) {
    // The rim sits at radius one. The outer annulus only lights up as the hull crosses.
    vec2 p = uv * 1.75;
    float r = length(p);
    float aa = clamp(fwidth(r), 0.006, 0.09);
    float tick = FinishActions.z * 70.0;
    bool leaving = tick > 42.0;
    float progress = clamp(leaving ? (tick - 55.0) / 11.0 : (tick - 17.0) / 13.0, 0.0, 1.0);
    float pulse = 4.0 * progress * (1.0 - progress);
    if (r > 1.71 || (r > 1.0 && pulse <= 0.0)) return vec4(0.0);

    float angle = atan(p.y, p.x + 0.00001) / rfTau + 0.5;
    float sector = angle * 64.0;
    float seed = rfHash(vec2(floor(sector), 32.0));
    float spoke = rfLine(fract(sector) - 0.5, 0.12, 0.08);
    float flow = (leaving ? -1.0 : 1.0) * progress;
    float stream = fract(1.6 * r - 2.0 * flow + seed);
    float streak = spoke * smoothstep(0.60, 1.0, stream) * smoothstep(0.12, 0.68, r);
    float ripple = 0.5 + 0.5 * cos(33.0 * r - 9.0 * t + 0.7 * sin(6.0 * rfTau * angle + 2.0 * t));
    float edge = smoothstep(0.27, 0.98, r);
    float disc = (0.23 + 0.49 * edge + 0.18 * ripple * ripple) * (1.0 - smoothstep(0.95, 1.0, r));
    float wave = r - (0.97 + 0.68 * progress);
    float shock = rfLine(wave, 0.012, aa) + 0.37 * rfLine(wave + 0.07, 0.006, aa);
    float arcs = smoothstep(-0.68, 0.1, cos(8.0 * rfTau * angle - 3.0 * t));
    float crest = pulse * (shock * arcs + 0.5 * exp(-26.0 * abs(wave)));
    float sparks = pulse * streak * (1.0 - smoothstep(1.06, 1.62, r));
    float rim = rfLine(r - 0.94, 0.015, aa);
    float bright = crest + sparks + rim;
    rfOrnamentEmission = 0.29 + 0.42 * edge + 0.86 * bright;
    vec3 color = vec3(0.035, 0.24, 0.68) + vec3(0.08, 0.44, 0.32) * (edge + 0.32 * ripple)
               + vec3(0.55, 0.46, 0.26) * bright;
    return vec4(color, min(1.0, disc * visibility + bright));
}

vec4 rfLandingLights(vec2 uv, float visibility) {
    float distanceToBay = uv.x * 0.5 + 0.5;
    float side = abs(uv.y);
    float tick = FinishActions.z * 70.0;
    float aa = clamp(fwidth(side), 0.035, 0.21);
    float dash = fract(5.0 * distanceToBay + tick / 3.0);
    float rail = rfLine(side - 0.83, 0.09, aa) * (1.0 - smoothstep(0.53, 0.83, dash));
    float lane = fract(2.0 * distanceToBay - 0.42 * side + tick / 6.0);
    float arrow = rfLine(lane - 0.5, 0.105, aa) * (1.0 - smoothstep(0.37, 0.57, side));
    float threshold = exp(-6.0 * distanceToBay) * 0.62;
    float light = (0.91 * rail + 0.62 * arrow + threshold) * (1.0 - smoothstep(0.6, 1.0, distanceToBay));
    rfOrnamentEmission = 0.75 + 0.52 * light;
    vec3 color = mix(vec3(0.02, 0.48, 1.0), vec3(0.68, 1.0, 1.0), rail + threshold * (1.0 - rail));
    return vec4(color, min(1.0, light) * visibility);
}

// The board is inset behind both wings. Solder pads, contacts and the two
// polished buses remain visible between the blades as they open.
vec4 rfCoreBoard(vec2 p, float aa, vec3 light, float power, float t) {
    vec2 q = vec2(p.x - 22.38, p.y - 0.08);
    float x = abs(q.x);
    float y = abs(q.y);
    float led = rfLine(q.y, 0.070, aa) * (1.0 - smoothstep(5.76, 6.3, x));
    float edge = rfLine(y - 0.29, 0.037, aa) * smoothstep(2.1, 2.8, x);
    float track = rfLine(y - 0.49 - clamp(3.8 - x, 0.0, 0.24), 0.025, aa);
    float die = rfBox(q, vec2(1.61, 0.73));
    float socketEdge = rfBox(q, vec2(2.18, 0.89));
    float contacts = rfLine(fract(4.5 * q.x) - 0.5, 0.126, aa * 4.5)
                   * rfLine(y - 0.98, 0.22, aa) * step(x, 2.17);
    contacts += rfLine(fract(4.3 * q.y) - 0.5, 0.16, aa * 4.3)
              * rfLine(x - 2.24, 0.32, aa) * step(y, 0.83);
    float socket = rfLine(socketEdge, 0.061, aa) + rfLine(die, 0.035, aa);
    float bridge = max(0.0, 1.0 - smoothstep(0.0, 0.26, abs(die)));
    vec2 waferUV = q * vec2(2.6, 4.4);
    float tiles = rfHash(floor(waferUV));
    vec2 gap = abs(fract(waferUV) - 0.5);
    float etched = smoothstep(0.37 - aa, 0.5 + aa, max(gap.x, gap.y));
    float wafer = (1.0 - smoothstep(-aa, aa, die)) * (0.23 + 0.56 * tiles) * (1.0 - 0.55 * etched);
    float wave = 0.5 + 0.5 * cos(2.5 * x - 6.0 * t);
    float flare = exp(-0.74 * x - 1.3 * y);
    float halo = exp(-4.3 * y) * (0.26 + 0.30 * wave) + 0.53 * flare;
    float path = edge + track * 0.57 + contacts * 0.62 + socket * 0.50;
    vec3 metal = vec3(0.066, 0.057, 0.065) * (0.82 + 0.50 * tiles);
    vec3 color = metal + light * (0.64 * halo + 0.87 * wafer + 0.23 * bridge + path) * power;
    color += vec3(1.0, 0.77, 0.40) * (led + 0.26 * flare + 0.28 * contacts);
    rfOrnamentEmission = power * (0.34 + 0.62 * wafer + 0.6 * path + 1.04 * led + 0.78 * halo);
    return vec4(color, 1.0);
}

vec4 rfObsidianStarsPart(vec2 p, int part, float t, vec3 fx) {
    float charge = clamp(CamoCombat.y * 0.2, 0.0, 1.0);
    vec3 light = rfCoreTint(charge);
    float power = 0.82 + 0.60 * charge + 0.37 * fx.x + 0.16 * CamoCombat.x
                + 0.12 * CamoCombat.z + 0.06 * sin(5.0 * t);
    float aa = clamp(0.57 * max(length(dFdx(p)), length(dFdy(p))), 0.005, 0.20);
    if (part == 17) return rfCoreBoard(p, aa, light, power, t);
    if (part == 18) {
        float pulse = 0.5 + 0.5 * cos(1.26 * p.x - 4.0 * t);
        float hot = 0.48 + 0.21 * pulse + 0.21 * cos(p.y * 2.35 + p.x * 0.41);
        float spine = rfLine(p.y + 0.099 * p.x - 0.21, 0.048, aa) * step(p.x, 15.0);
        rfOrnamentEmission = power * (0.12 + 0.32 * hot + 0.36 * spine);
        return vec4(light * (hot + 0.11 * charge + 0.18 * fx.x + 0.38 * spine)
                  + vec3(0.08, 0.068, 0.01) * spine, 1.0);
    }
    if (part == 24) {
        // Resolve only the individual emitters. Fragments in the gaps leave depth untouched.
        vec2 cell = p * vec2(6.25, 8.1);
        cell.x += floor(cell.y) * 0.5 + rawVertexColor.b * 2.7;
        float radius = length(fract(cell) - 0.5);
        float beam = 1.0 - smoothstep(0.45, 1.0, length((p - vec2(23.7, 0.0)) * vec2(0.18, 0.73)));
        float drift = 0.72 + 0.28 * cos(p.x * 1.38 - 5.0 * t + rawVertexColor.b * 9.0);
        float dots = rfLine(radius, 0.145, aa * 5.6) * beam * drift * smoothstep(0.05, 0.8, charge);
        dots *= 1.0 - smoothstep(0.03, 0.052, aa);
        rfOrnamentEmission = power * 0.94;
        return vec4(mix(light, vec3(1.0, 0.90, 0.59), 0.42), dots);
    }
    vec3 n = safeNormalize(rfViewNormal);
    vec3 eye = safeNormalize(-rfViewPosition);
    vec3 r = reflect(-eye, n);
    float gleam = pow(max(0.0, dot(r, vec3(-0.41, 0.82, 0.39))), 15.0);
    float top = clamp(0.52 + 0.47 * n.y - 0.22 * n.x, 0.0, 1.0);
    float shine = 0.5 + 0.5 * sin(0.89 * p.x - 1.1 * p.y + 4.6 * r.x - 3.3 * r.y);
    float offset = rawVertexColor.b * 6.25 - 1.44;
    if (part == 26 || part == 22) offset += (p.x - 16.0) * (0.11 + 0.36 * charge);
    float bounce = rfBusLight(p, offset) * power;
    vec3 spill = light * bounce * (0.23 + 0.24 * charge);
    rfOrnamentEmission = 0.0;
    if (part == 21) {
        float highlight = 0.11 + top * (0.19 + 0.57 * shine) + 0.28 * gleam;
        return vec4(vec3(0.92, 0.94, 1.0) * highlight + spill * 1.45, 1.0);
    }
    if (part == 23 || part == 25) {
        float metal = 0.29 + 0.36 * top + 0.23 * shine;
        if (part == 25) {
            float groove = fract((p.x - 4.6) * 3.81);
            float bank = rfLine(abs(p.x - 7.1) - 1.55, 0.88, aa);
            metal *= bank * (0.11 + 0.85 * rfLine(groove - 0.48, 0.19, aa * 3.81)
                   + 0.64 * rfLine(groove - 0.36, 0.059, aa * 3.81)) * (0.88 + 0.31 * sin(8.7 * p.y));
        }
        return vec4(vec3(0.046, 0.04, 0.047) + vec3(1.0, 0.71, 0.21) * metal
                  + vec3(0.70, 0.61, 0.46) * (gleam + 0.6 * smoothstep(0.76, 0.95, metal)) + spill, 1.0);
    }
    if (part == 20) {
        float rail = smoothstep(0.55, 1.0, shine) * top;
        vec3 carbon = vec3(0.052, 0.055, 0.073) + vec3(0.11, 0.12, 0.16) * (rail + 0.56 * top);
        float trim = rfLine(fract(p.y * 1.33 - 0.16 * p.x) - 0.5, 0.018, aa * 1.33);
        float brush = rfHash(floor(p * vec2(3.1, 23.0))) * (1.0 - smoothstep(0.014, 0.054, aa));
        return vec4(carbon + 0.030 * brush + 0.048 * trim + 0.22 * gleam + spill * 0.74, 1.0);
    }
    if (part == 27) {
        // The narrow end faces use transverse depth instead of a collapsed side UV.
        float x = rawVertexColor.b * 6.25;
        vec2 uv = vec2(p.x + p.y * 0.45, x);
        float width = clamp(0.56 * max(length(dFdx(uv)), length(dFdy(uv))), 0.006, 0.18);
        float trace;
        vec3 wall = rfGunmetal(uv, n, eye, width, 1.7, trace);
        float groove = rfLine(x - 0.76, 0.037, width);
        float bevel = rfLine(x - 0.84, 0.018, width);
        float knurl = rfLine(fract(uv.x * 3.91) - 0.5, 0.10, width * 3.91) * step(0.88, x);
        float detail = bevel * 0.095 + knurl * 0.044 - groove * 0.047;
        vec3 steel = wall * (0.28 + 0.31 * top) + vec3(0.90, 0.92, 1.0) * (detail + 0.32 * gleam);
        if (p.y < -3.1 && p.x > 16.0 && p.x < 23.0) {
            float ridge = rfLine(fract((p.x - 17.0) / 0.53) - 0.16, 0.041, width * 1.9);
            steel = vec3(0.070, 0.078, 0.113) * (0.70 + top + 0.45 * shine) + 0.19 * ridge + 0.12 * bevel;
        }
        return vec4(steel + spill * 0.49 + 0.12 * trace * light, 1.0);
    }
    if (part == 28 || part == 29) {
        float x = part == 28 ? p.x - 0.36 * p.y : p.x;
        float ribs = rfLine(fract(x * 7.55) - 0.5, 0.11, aa * 7.55);
        vec3 shade = vec3(0.078, 0.075, 0.085) * (0.56 + 0.75 * ribs + 0.45 * top);
        if (part == 29) shade += vec3(0.14, 0.11, 0.079) * ribs + light * 0.22 * power;
        return vec4(shade + 0.13 * gleam + spill * 0.49, 1.0);
    }
    if (part == 22) {
        float z = p.x - 16.0;
        float y = p.y + 0.90;
        float bus = 0.15 + clamp(10.2 - z, 0.0, 0.23) + clamp(6.6 - z, 0.0, 0.37);
        float path = rfLine(y - bus, 0.059, aa);
        path += rfLine(y - 0.19 - clamp(4.5 - z, 0.0, 0.5), 0.039, aa) * step(z, 8.33);
        path += rfLine(y - 0.51 - clamp(8.9 - z, 0.0, 0.52), 0.043, aa);
        path += rfLine(y - 0.87 - clamp(7.5 - z, 0.0, 0.54), 0.032, aa) * step(z, 8.24);
        path += rfLine(y - 1.85 + clamp(z - 4.2, 0.0, 0.63), 0.054, aa);
        path += rfLine(length(vec2(z - 8.36, y - 0.19)), 0.084, aa);
        float current = 0.80 + 0.20 * cos(z * 0.74 - 5.0 * t);
        rfOrnamentEmission = power * (0.12 + path * current * 0.56);
        return vec4(vec3(0.074, 0.061, 0.046) + light * (path * current + 0.36 * bounce)
                + vec3(0.24, 0.30, 0.06) * path * charge, 1.0);
    }
    float trace;
    vec3 plate = rfGunmetal(p, n, eye, aa, rawVertexColor.b * 4.0, trace);
    if (part == 26) {
        float y = p.y + 0.19 * (p.x - 20.0);
        float stripe = rfLine(y + 0.37 - clamp(p.x - 18.0, 0.0, 0.44), 0.026, aa);
        trace += stripe * 0.49;
        plate *= 1.09;
    }
    float current = trace * (0.28 + 0.24 * charge + 0.19 * sin(p.x - 4.0 * t));
    rfOrnamentEmission = current * power;
    return vec4(plate + light * current + 0.26 * gleam + spill, 1.0);
}

// Only the fleet samples the paired color and emission atlas.
vec4 rfLegendPart(vec2 q, int part, bool obsidian, float t, vec3 fx, float retract) {
    if (obsidian) return rfObsidianStarsPart(q, part, t, fx);
    vec3 stage = rfStages();
    float heat = CamoCombat.z;
    float intensity = rawVertexColor.r;
    float along = rawVertexColor.g * 48.0 - 24.0;
    float aa = clamp(0.54 * fwidth(q.x), 0.008, 0.22);
    if (part == 9) {
        float spark = 1.0 - smoothstep(0.10, 0.96, rfStar(q));
        rfOrnamentEmission = 1.24;
        return vec4(1.0, 0.60 + 0.40 * spark, 0.19 + 0.54 * spark, spark);
    }
    if (part == 10) {
        float speed = (1.0 - q.x) * 0.5;
        float shock = 0.84 + 0.16 * cos(17.0 * q.x - 11.0 * t);
        float flame = speed * exp(-3.8 * q.y * q.y / max(0.08, speed * shock));
        rfOrnamentEmission = 0.92 + 0.48 * heat;
        return vec4(mix(vec3(0.008, 0.18, 0.94), vec3(0.49, 1.0, 1.0), flame), flame);
    }
    if (part == 11) return rfTransitGate(q, t, 1.0 - retract);
    if (part == 13) {
        // Interrupted construction arcs close around the airframe during the blueprint scan.
        float r = length(q);
        float angle = atan(q.y, q.x + 0.00001);
        float gap = smoothstep(-0.18, 0.22, cos(3.0 * angle - 6.0 * t));
        float mark = smoothstep(0.64, 0.95, cos(18.0 * angle - 36.0 * t));
        float arcs = gap * rfLine(r - 0.79, 0.018, aa) + mark * rfLine(r - 0.90, 0.038, aa);
        rfOrnamentEmission = 0.83;
        return vec4(0.09 + 0.52 * mark, 0.84, 1.0, 0.78 * arcs * (1.0 - retract));
    }
    if (part == 14) {
        float d = dot(q, q);
        float core = exp(-12.0 * d);
        rfOrnamentEmission = 0.61 + 0.96 * core;
        return vec4(0.02 + 0.90 * core, 0.56 + 0.44 * core, 1.0, exp(-3.9 * d));
    }
    if (part == 15) {
        float core = exp(-3.0 * q.y * q.y);
        float brightness = core * (1.0 - smoothstep(0.0, 1.0, q.x));
        rfOrnamentEmission = 0.42 + 0.67 * brightness;
        return vec4(0.06 + 0.50 * brightness, 0.35 + 0.65 * brightness, 1.0, brightness);
    }
    if (part == 16) return rfLandingLights(q, 1.0 - retract);
    vec2 uv = vec2(q.x, 0.5 * q.y);
    vec3 pigment = texture(LaserScopeMask, uv).rgb;
    vec3 lamp = texture(LaserScopeMask, uv + vec2(0.0, 0.5)).rgb;
    float lit = max(lamp.r, max(lamp.g, lamp.b));
    // Cut the hull at the gate in model space, including triangles straddling it.
    float gateDistance = (rawVertexColor.b - 0.5) * 64.0;
    if (part != 6 && part != 12 && gateDistance > 0.0) return vec4(0.0);
    if (part == 2) {
        vec4 port = rfOrbitDawn(q * 2.38, t, aa * 2.38, 1.0);
        float glass = rfLine(length(q) - 0.81, 0.024, aa);
        rfOrnamentEmission = 0.19 + port.a + glass * 0.62;
        return vec4(port.rgb + vec3(0.31, 0.83, 1.0) * glass, 1);
    }
    vec3 N = safeNormalize(cross(dFdx(rfViewPosition), dFdy(rfViewPosition)));
    vec3 V = safeNormalize(-rfViewPosition);
    float rim = 1.0 - abs(dot(N, V));
    float key = clamp(dot(N, vec3(-0.47, 0.72, 0.51)), 0.0, 1.0);
    float glint = pow(clamp(dot(N, safeNormalize(V + vec3(-0.38, 0.64, 0.51))), 0.0, 1.0), 26.0);
    vec3 color = pigment * (0.56 + 0.41 * key + 0.12 * rim) + vec3(0.29 * glint);
    float power = 0.57 + 0.27 * fx.x + 0.22 * fx.z;
    if (part == 12) {
        // The scan travels along the fuselage, independent of the UV islands of the wings.
        vec2 plane = rawVertexColor.bg;
        float front = intensity * 1.52 - 0.04 - plane.y;
        float width = clamp(fwidth(plane.y), 0.012, 0.075);
        float solid = smoothstep(0.18, 0.48, front);
        vec2 cells = plane * vec2(8.0, 10.0);
        vec2 pixel = max(fwidth(cells), vec2(0.015));
        vec2 wire = 1.0 - smoothstep(vec2(0.0), pixel, abs(fract(cells + 0.5) - 0.5));
        float grid = max(wire.x, wire.y) / (1.0 + max(pixel.x, pixel.y));
        float scan = exp(-abs(front - 0.08) / (width + 0.022));
        vec3 blueprint = vec3(0.016, 0.18, 0.55) + vec3(0.06, 0.69, 0.92) * (grid + rim * rim)
                       + vec3(0.60, 0.95, 1.0) * scan;
        vec3 airframe = mix(color, pigment, 0.73 * lit) + lamp * (0.49 + 0.21 * heat);
        rfOrnamentEmission = mix(0.24 + 0.53 * grid + 0.96 * scan, lit * power, solid);
        float alpha = smoothstep(-width, width, front) * mix(0.36 + 0.64 * max(grid, scan), 1.0, solid);
        return vec4(mix(blueprint, airframe, solid), alpha);
    }
    float morning = dot(stage, vec3(0.12, 0.24, 0.64));
    float sweep = exp(-0.84 * abs(along + 19.0 - 32.0 * FinishActions.y)) * fx.y;
    float charging = 0.5 + 0.5 * sin(1.78 * along - 8.0 * t);
    if (part == 5) power += 0.47 * heat + 0.4 * stage.z + 0.17 * sin(6.0 * t);
    if (part == 6) power += 0.57 * (1.0 - rfDeploy()) + 0.32 * charging;
    if (part == 7) power += 0.62 * sweep + 0.29 * charging;
    float cut = exp(-4.0 * abs(gateDistance)) * (1.0 - rfDeploy());
    color += vec3(0.075, 0.64, 0.97) * (cut + 0.26 * sweep);
    color += vec3(1.0, 0.51, 0.14) * (0.13 * key + 0.25 * rim * rim + 0.04 * fx.x) * morning;
    rfOrnamentEmission = lit * power + 0.66 * cut + 0.05 * rim * morning;
    color = mix(color, pigment, lit * 0.73) + lamp * (0.23 + 0.28 * power);
    return vec4(color, 1);
}
#endif

// Fracture uses four face IDs per shard. Other finishes reserve ID zero for the main ornament.
vec4 reactiveOrnament(vec2 q, ivec2 sprite, float t, float retract) {
    int style = sprite.x;
    bool mainGlyph = sprite.y == 0;
    float seed = float(sprite.y) * 2.39996;
    float time = rfTau * fract(t / 10.0);
    vec3 fx = rfEnvelope();
    float aa = clamp(0.54 * fwidth(q.x), 0.012, 0.23);
    float r = length(q);
    float shape;
    vec3 tint;
#ifdef TACZFIXES_SCENE_LIGHTS
    if (style == 14 || style == 15) return rfLegendPart(q, sprite.y, style == 14, time, fx, retract);
#endif
    if (style == 10) return rfOrbitalPart(q, sprite.y, time, fx);
    if (style == 12) {
        vec4 stroke = rfStarryStroke(q, sprite.y, time, fx);
        float oil = smoothstep(0.26, 0.74, FinishDynamics.x);
        if (oil < 1.0) {
            vec3 ray;
            float distance = length(rfMoonRay(ModelViewMat * MoonFrame, oil, ray));
            stroke.a *= mix(smoothstep(1.05, 1.58, distance), 1.0, oil);
        }
        return stroke;
    }
    if (style == 13) return rfIceDebris(q, sprite.y, time, aa);
    if (style == 11) {
        vec4 spriteColor = rfSodaPart(q, sprite.y, time, fx, aa);
        rfOrnamentEmission *= 0.85;
        return spriteColor;
    }
    if (style == 0) {
        vec2 star = rfTurn(time + seed + 3.6 * retract) * q;
        shape = rfLine(rfStar(star), 0.74, aa * 1.65);
        tint = mix(vec3(0.39, 0.72, 1.0), vec3(1.0, 0.58, 0.89), 0.5 + 0.5 * sin(seed + time));
        if (mainGlyph) {
            vec2 orbit = rfTurn(-time * 2.0 - rfTau * FinishActions.y - 4.6 * retract) * q;
            float ring = length(orbit * vec2(1, 2.45 + 5.0 * retract));
            shape = max(shape, rfLine(ring - 0.80, 0.034, aa * 1.5));
            shape = max(shape, rfLine(length(orbit - vec2(0.8, 0)), 0.11, aa));
            float second = length(orbit * vec2(2.45, 1.0));
            shape = max(shape, rfLine(second - 0.80, 0.036, aa * 1.5) * fx.z);
            shape = max(shape, rfLine(r - 0.94 * sqrt(FinishActions.x), 0.053, aa) * fx.x);
            if (retract > 0.0) {
                // The accelerating orbit breaks into a horizontal shooting star.
                float streak = rfLine(rfStar(q * vec2(0.83, 2.8)), 0.78, aa * 1.65);
                shape = mix(shape, streak, smoothstep(0.28, 0.77, retract));
                tint += vec3(0.33, 0.52, 0.62) * streak * sin(3.14159 * retract);
            }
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
            if (retract > 0.0) {
                // A final bright column runs inward on each side. The centre LED goes dark last.
                float shutdown = column + 0.28 * abs(cell.y) - mix(9.6, -0.7, retract);
                tint = mix(tint, vec3(1.0, 0.91, 1.0), rfLine(shutdown + 0.41, 0.34, 0.51));
                shape *= 1.0 - smoothstep(-0.45, 0.45, shutdown);
            }
        } else {
            float arrival = float(sprite.y - 1) / 30.0;
            float wave = rfStagePulse(arrival);
            tint = rfSpectrum(1.17 - 0.78 * arrival + 0.045 * sin(time + seed) + 0.35 * wave);
            shape = rfLine(abs(q.x) + abs(q.y), 0.42 + 0.46 * wave, aa);
            tint = mix(tint, vec3(1.0), 0.77 * sin(3.14159 * retract));
        }
        return vec4(tint * (1.11 + 0.21 * fx.z), shape);
    } else if (style == 3) {
        vec2 spin = rfTurn(2.0 * time + seed + rfTau * FinishActions.y + fx.z + 3.4 * retract) * q;
        if (mainGlyph) {
            // Two opposing arcs accelerate into a white-hot core, then recoil.
            float phase = fract(3.0 * time / rfTau);
            float recoil = sin(phase * rfTau * 0.5) * (1.0 - fx.x) * (1.0 - smoothstep(0.0, 0.46, retract));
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
            if (retract > 0.0) {
                float split = smoothstep(0.42, 0.94, retract);
                vec2 jet = vec2(abs(q.x) - 0.82 * split, q.y + 0.50 * split * split);
                float twin = rfLine(rfStar(jet * vec2(1.15, 0.76)), 0.26, aa * 1.8);
                vec3 element = q.x < 0.0 ? vec3(0.13, 0.82, 1.0) : vec3(1.0, 0.37, 0.04);
                shape = mix(shape, twin, smoothstep(0.40, 0.64, retract));
                tint = mix(tint, element, split);
            }
        } else {
            bool ice = sprite.y % 2 == 1;
            float shard = abs(spin.x) * (ice ? 2.1 : 3.7) + abs(spin.y);
            shape = rfLine(shard, 0.84, aa);
            tint = ice ? mix(vec3(0.03, 0.57, 1), vec3(0.85, 1, 1), step(0.0, spin.x))
                       : mix(vec3(1, 0.24, 0.01), vec3(1, 0.95, 0.32), 1.0 - shard);
        }
    } else if (style == 4) {
        if (mainGlyph) return rfCrown(q, time, fx, aa, retract);
        float phase = 2.0 * time - 0.85 * floor(float(sprite.y - 1) * 0.5);
        vec2 spark = q * vec2(1.0, 0.67);
        float spike = rfLine(rfStar(spark), 0.56, aa * 1.8);
        float diamond = rfLine(abs(spark.x) + abs(spark.y) - 0.5, 0.065, aa);
        shape = max(spike, diamond * max(fx.x, fx.z));
        tint = mix(vec3(1.0, 0.58, 0.035), vec3(1.0, 1.0, 0.77), 0.5 + 0.5 * sin(phase));
    } else if (style == 5) {
        if (mainGlyph) return rfSakuraCrest(q, time, fx, aa, retract);
        vec2 petal = rfTurn(seed + 2.0 * time + 0.74 * sin(seed + 3.0 * time) + 3.5 * retract) * q;
        petal.x *= 1.55 + 0.62 * sin(seed + 4.0 * time);
        float edge = length(vec2(petal.x, petal.y * 0.71)) - 0.54 - 0.14 * petal.y;
        float split = petal.y - 0.54 - 1.23 * abs(petal.x);
        shape = 1.0 - smoothstep(-aa, aa, max(edge, split));
        tint = mix(vec3(0.98, 0.12, 0.38), vec3(1.0, 0.91, 0.91), smoothstep(-0.64, 0.69, petal.y));
    } else if (style == 6) {
        if (mainGlyph) {
            // Armillary sphere with a sun, two independently tilted rings and a small moon.
            float dial = smoothstep(0.0, 0.46, retract);
            vec2 ring = rfTurn(time + 0.64 * fx.z + 1.9 * dial) * q;
            vec2 outer = rfTurn(-time * 2.0 + rfTau * FinishActions.y - 1.9 * dial) * q;
            float latitude = length(ring * vec2(1.0, mix(2.4 + 0.68 * sin(2.0 * time), 1.0, dial)));
            float meridian = length(outer * vec2(mix(2.3, 1.0, dial), 1.0));
            float armillary = max(rfLine(latitude - 0.92, 0.033, 1.85 * aa), rfLine(meridian - 0.82, 0.038, 1.6 * aa));
            float sun = rfLine(r, 0.197, aa) + rfLine(rfStar(ring), 0.49, 2.0 * aa);
            float moon = rfLine(length(outer - vec2(0.0, 0.82)), 0.081, aa);
            shape = max(max(armillary, moon), max(rfLine(r - 0.64, 0.021, aa), sun));
            tint = mix(rfBrass(0.72 + 0.28 * sin(6.0 * ring.x + time)), vec3(0.61, 0.98, 1.0), max(moon, min(1.0, sun)));
            if (retract > 0.0) {
                // The rings lock into a clock face. The hand extinguishes each mark it passes.
                float sweep = smoothstep(0.12, 0.86, retract);
                float angle = atan(q.x, q.y + 0.00001);
                float marks = rfLine(sin(6.0 * angle), 0.13, aa * 7.0) * rfLine(r - 0.76, 0.066, aa);
                float hand = rfClockNeedle(rfTurn(rfTau * sweep) * q, 0.82, 0.087, aa);
                float unlit = smoothstep(-0.025, 0.025, sweep - fract(angle / rfTau));
                shape = max(max(shape, dial * marks) * (1.0 - dial * unlit), dial * max(hand, sun));
                tint = mix(tint, vec3(1.0, 0.91, 0.54), dial * max(hand, marks));
            }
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
