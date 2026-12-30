// Distances are in model pixels. Use one small dial on the receiver and let the trails span the gun.
float orreryLine(float distanceToLine, float width, float aa) {
    return 1.0 - smoothstep(width - aa, width + aa, abs(distanceToLine));
}

vec4 taczfixesCamo(vec2 p, float time, vec4 p0, vec4 p1, vec4 p2) {
    const float tau = 6.2831853;
    float t = tau * fract(time / 24.0);
    float kill = taczfixesEvents.kill;
    float shot = taczfixesEvents.fire;
    float reload = taczfixesEvents.reload;
    float inspect = taczfixesEvents.inspect;
    float stars = min(taczfixesEvents.streak, 5.0);
    float pixel = max(length(dFdx(p)), length(dFdy(p)));
    float aa = clamp(0.62 * pixel, 0.012, 0.24);
    float fine = 1.0 - smoothstep(0.08, 0.32, pixel);
    vec2 q = p - vec2(-1.6, -1.09);
    float r = length(q);
    float angle = atan(q.y, q.x + 0.00001);
    float turn = t + tau * (1.0 - inspect);

    // Blue enamel and two curved brass tracks. The sky continues onto the grip and magazine.
    float arc = q.y - 0.70 * sin(q.x * 0.46) - 0.18 * sin(q.x * 1.31);
    float orbit = q.y + 0.76 * sin(q.x * 0.46) - 0.17 * q.x;
    float latitude = q.y + 0.70 * sin(0.53 * q.x + 0.25 * q.y) + 0.18 * q.x;
    float ribbon = mod(latitude + 1.6, 3.2) - 1.6;
    float mist = exp(-1.8 * abs(arc)) + 0.7 * exp(-2.5 * abs(ribbon));
    vec3 enamel = mix(vec3(0.14, 0.23, 0.47), vec3(0.15, 0.62, 0.81),
            clamp(0.63 * mist + 0.055 * stars, 0.0, 1.0));
    vec2 cell = p * 1.35;
    vec2 seed = fract(sin(floor(cell) * mat2(14.3, 57.7, 31.1, 19.3)) * 4375.3);
    vec2 delta = abs(fract(cell) - (0.18 + 0.64 * seed));
    float sparkle = length(delta) + 2.8 * min(delta.x, delta.y);
    float dust = orreryLine(sparkle, 0.058 + 0.10 * seed.y, aa * 1.7)
            * smoothstep(0.38, 0.74, seed.x) * (0.76 + 0.24 * cos(3.0 * t + tau * seed.y));
    float trails = max(orreryLine(arc, 0.045, aa), orreryLine(orbit, 0.038, aa));
    trails = max(trails, 0.89 * orreryLine(ribbon, 0.035, aa));
    trails = max(trails, 0.64 * fine * orreryLine(ribbon + 0.16, 0.017, aa));
    float outside = smoothstep(0.72, 0.87, r);
    enamel += vec3(0.70, 0.81, 0.92) * (dust * fine * outside);
    // Stagger the planets on adjacent trails instead of repeating the whole dial on the stock.
    float longitude = q.x + 2.9 * floor(latitude / 3.2 + 0.5);
    vec2 orb = vec2(mod(longitude + 3.5, 7.0) - 3.5, ribbon);
    float moon = (1.0 - smoothstep(0.18 - aa, 0.18 + aa, length(orb)))
            * smoothstep(0.15 - aa, 0.15 + aa, length(orb + vec2(0.07, 0.05)));
    float halo = orreryLine(length(orb) - 0.29, 0.029, aa);
    trails *= smoothstep(0.28, 0.40, length(orb));
    trails = max(trails, max(moon, halo));

    // Separate the ticks from the rim so they survive the lighting and bloom passes.
    float rim = orreryLine(r - 0.71, 0.044, aa);
    float ticks = orreryLine(r - 0.59, 0.055, aa)
            * smoothstep(0.15, 0.82, cos(16.0 * (angle - turn))) * fine;
    float points = pow(abs(cos(2.0 * angle)), 6.0);
    float sun = 1.0 - smoothstep(-aa, aa, r - 0.135 - 0.245 * points - 0.08 * shot);
    float inlay = max(max(rim, ticks), max(sun, trails * outside));
    float gleam = pow(max(0.0, cos(angle - turn)), 8.0);
    vec3 gold = mix(vec3(1.0, 0.59, 0.18), vec3(1.0, 0.95, 0.68), gleam);
    vec3 color = mix(enamel, gold, inlay);

    // Each kill lights one of the five sockets. Firing, reloading and inspection have separate cues.
    float sector = mod((angle - turn) * 5.0 / tau + 0.5, 5.0);
    float activeGem = step(floor(sector) + 1.0, stars);
    float gem = orreryLine(length(vec2(r - 0.45, (fract(sector) - 0.5) * 0.565)), 0.060, aa);
    float pulse = kill * orreryLine(r - 0.64 - 6.0 * (1.0 - kill), 0.082, aa);
    float sweep = exp(-0.60 * abs(q.x - mix(-32.0, 24.0, reload))) * sin(0.5 * tau * reload);
    color += vec3(0.45, 0.86, 1.0) * (gem * (0.32 + activeGem) + sweep + shot * exp(-1.7 * r));
    color += vec3(1.0, 0.82, 0.42) * (pulse + 0.45 * sun + gleam * inlay * sin(0.5 * tau * inspect));
    taczfixesMetallic = mix(taczfixesMetallic, 0.96, inlay);
    taczfixesRoughness = mix(taczfixesRoughness, 0.17, inlay);
    return vec4(color, 0.80 + 0.20 * inlay);
}
