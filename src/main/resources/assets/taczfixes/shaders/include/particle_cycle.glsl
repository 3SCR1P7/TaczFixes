float particleHash(vec2 cell) {
    vec3 p = fract(cell.xyx * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

// Each of the two probes in a cell has its own staggered one-second clock.
// Use the same integer phase in the update and draw stages, including at time wrap.
float particlePhase(int index) {
    uint h = uint(index) * 2654435761u;
    return float(h >> 16u) / 65536.0;
}

vec2 particleSeed(int index, float cycle) {
    return vec2(index % 256, index / 256) + vec2(mod(floor(cycle), 60.0) * 73.0, 71.0);
}
