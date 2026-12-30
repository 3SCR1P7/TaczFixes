// The coordinates are model pixels. Repeat along the bore so short and long receivers both get a dial.
vec4 taczfixesCamo(vec2 p, float time, vec4 p0, vec4 p1, vec4 p2) {
    float killPulse = taczfixesEvents.kill;
    float shot = taczfixesEvents.fire;
    float reload = taczfixesEvents.reload;
    float inspect = taczfixesEvents.inspect;
    float charge = min(taczfixesEvents.streak / 5.0, 1.0);
    float aa = clamp(length(fwidth(p)) * 0.45, 0.012, 0.24);
    vec2 q = vec2(mod(p.x + 11.0, 16.0) - 8.0, p.y);
    float r = length(q);
    float theta = atan(q.y, q.x + 0.00001);
    float turn = 0.20 * time + 6.2831853 * (1.0 - inspect);
    float ticks = smoothstep(0.55, 0.9, cos(24.0 * (theta - turn)));
    float dial = abs(r - 2.35) - 0.055 - 0.17 * ticks;
    float rail = max(abs(abs(q.y) - 0.42) - 0.045, 2.48 - abs(q.x));
    float inlay = 1.0 - smoothstep(-aa, aa, min(dial, rail));

    // Firing lights the center. Each kill sends out a ring and adds a light to the inner orbit.
    float core = 1.0 - smoothstep(0.22, 0.60 + 0.90 * shot, r);
    float ripple = killPulse * (1.0 - smoothstep(0.04, 0.10 + aa, abs(r - 7.0 * (1.0 - killPulse))));
    float angle = mod(theta - turn, 6.2831853);
    float lights = step(floor(angle * 5.0 / 6.2831853) + 1.0, charge * 5.0);
    float gems = lights * smoothstep(0.76, 0.98, -cos(5.0 * angle))
            * (1.0 - smoothstep(0.07, 0.14 + aa, abs(r - 1.52)));
    float sweep = exp(-0.45 * abs(p.x - mix(-48.0, 32.0, reload))) * sin(3.14159265 * reload);
    float glint = pow(max(0.0, cos(theta - turn)), 16.0) * sin(3.14159265 * inspect);
    vec3 enamel = mix(vec3(0.034, 0.060, 0.135), vec3(0.08, 0.25, 0.38), charge);
    vec3 gold = vec3(0.96, 0.64, 0.23) * (0.82 + glint + shot);
    vec3 color = mix(enamel, gold, inlay);
    color += vec3(0.49, 0.90, 1.0) * (core * (0.5 + shot) + gems + sweep);
    color += vec3(1.0, 0.76, 0.34) * ripple;
    taczfixesMetallic = mix(taczfixesMetallic, 0.96, inlay);
    taczfixesRoughness = mix(taczfixesRoughness, 0.13, inlay);
    return vec4(color, 1.0);
}
