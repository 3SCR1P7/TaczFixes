#version 150
#ifdef GL_ARB_explicit_attrib_location
#extension GL_ARB_explicit_attrib_location : enable
#define TARGET(index) layout(location = index)
#else
#define TARGET(index)
#endif
#moj_import <taczfixes:barrel_heat.glsl>

uniform sampler2D Sampler0;
uniform sampler2D SceneDepth;
uniform int CosmeticId;
uniform float EmissionStrength;
in vec2 texCoord;
in vec4 tint;
flat in int illuminated;
flat in float barrelHeat;
TARGET(0) out vec4 emission;
TARGET(1) out vec4 outlineDepth;

void main() {
    vec4 base = texture(Sampler0, texCoord) * tint;
    float scene = texelFetch(SceneDepth, ivec2(gl_FragCoord.xy), 0).r;
    // Allow a subpixel projection jitter on slanted surfaces in temporal shader packs.
    float tolerance = min(0.0001, 0.000001 + fwidth(gl_FragCoord.z));
    if (base.a < 0.1 || gl_FragCoord.z > scene + tolerance) discard;
    float depth = min(scene, gl_FragCoord.z) * 255.0;
    float high = floor(depth);
    float middle = fract(depth) * 255.0;
    float low = floor(fract(middle) * 255.0);
    outlineDepth = vec4(high, floor(middle), low, float(CosmeticId)) / 255.0;
    // RGB feeds bloom. Alpha carries only the visible barrel heat for the sharp overlay.
    float heatGlow = barrelHeat * barrelHeat * base.a;
    vec3 glow = base.rgb * float(illuminated) * EmissionStrength + barrelRadiance(heatGlow);
    emission = vec4(glow, heatGlow);
}
