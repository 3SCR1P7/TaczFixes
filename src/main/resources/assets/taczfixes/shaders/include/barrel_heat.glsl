vec3 barrelRadiance(float heatGlow) {
    return mix(vec3(0.8, 0.026, 0.008), vec3(1.0, 0.22, 0.035), heatGlow) * heatGlow * 0.65;
}
