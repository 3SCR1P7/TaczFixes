#version 150
uniform sampler2D Sampler0;
out vec4 fragColor;
void main() {
    fragColor = texelFetch(Sampler0, ivec2(gl_FragCoord.xy), 0);
    if (fragColor.a == 0.0) discard;
}
