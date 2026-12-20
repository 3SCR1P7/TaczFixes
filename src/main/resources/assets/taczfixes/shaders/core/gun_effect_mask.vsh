#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec2 texCoord;
out vec4 tint;
flat out int illuminated;
flat out float barrelHeat;

void main() {
    gl_Position = ProjMat * (ModelViewMat * vec4(Position, 1.0));
    texCoord = UV0;
    tint = Color;
    illuminated = UV2.x & 1;
    int heat = ((UV2.y & 15) << 3) | ((UV2.x >> 1) & 7);
    barrelHeat = float(heat) / 127.0;
}
