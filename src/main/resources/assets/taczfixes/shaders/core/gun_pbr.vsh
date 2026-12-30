#version 150
#moj_import <light.glsl>
#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat3 IViewRotMat;
uniform int FogShape;
uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;
out float vertexDistance;
out vec4 vertexColor;
out vec4 rawVertexColor;
out vec4 lightMapColor;
out vec4 overlayColor;
out vec2 texCoord0;
uniform int ChallengeCamo;
uniform vec3 FinishPlacement;
uniform int PackPass;
out vec3 finishPosition;
uniform int DecalCount;
out vec3 decalPosition;
flat out int decalFace;
out vec3 viewPosition;
out vec3 viewNormal;
out float skyExposure;
flat out int illuminatedGroup;
flat out float barrelHeat;

void main() {
    vec4 position = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * position;
    viewPosition = position.xyz;
    viewNormal = normalize(transpose(inverse(mat3(ModelViewMat))) * Normal);
    skyExposure = clamp(float(UV2.y & 240) / 240.0, 0.0, 1.0);
    // 1.20.1 的 <fog.glsl> 只有 fog_distance(mat4, vec3, int) 这一种签名
    // (1.21.1 起才加入 fog_distance(vec3, int)), 这里保留矩阵参数形式。
    vertexDistance = fog_distance(ModelViewMat, IViewRotMat * Position, FogShape);
    vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, Normal, Color);
    rawVertexColor = Color;
    // 打包光照最低位 = 发光组标记。原版路径由 MixinBedrockPartPbr 写入,
    // 加速路径由 MixinAcceleratedBufferBuilderPbr 在每次部件绘制前写入。
    illuminatedGroup = UV2.x & 1;
    int heat = ((UV2.y & 15) << 3) | ((UV2.x >> 1) & 7);
    barrelHeat = float(heat) / 127.0;
    // The pack replay binds the resolved scene in slots 1 and 2.
    lightMapColor = PackPass != 0 ? vec4(1.0) : texelFetch(Sampler2, (UV2 & 255) / 16, 0);
    // Only the low four bits address the 16 x 16 vanilla overlay texture.
    ivec2 overlay = UV1 & 15;
    finishPosition = vec3(0.0);
    decalFace = DecalCount > 0 ? (UV2.x >> 8) & 15 : 0;
    decalPosition = vec3(0.0);
    ivec2 packedUV = (UV1 >> 4) & 4095;
    if (decalFace != 0) {
        int lengthBits = ((UV2.x >> 12) & 15) | (((UV2.y >> 8) & 255) << 4);
        decalPosition = (vec3(packedUV, lengthBits) - 2048.0) / vec3(64.0, 32.0, 24.0);
        vec2 skew = FinishPlacement.z > 0.0 ? vec2(0.18, 0.15) : vec2(0.36, 0.68);
        finishPosition = vec3(decalPosition.zy + decalPosition.x * skew, 1.0);
    } else if (ChallengeCamo != 0) {
        if (packedUV.x == 0 && packedUV.y >= 1024 && packedUV.y < 1024 + 10 * 32) {
            int sprite = packedUV.y - 1024;
            finishPosition = vec3(float(sprite / 32), float(sprite % 32), 2.0);
        } else if (all(greaterThan(packedUV, ivec2(0)))) {
            finishPosition = vec3((vec2(packedUV) - 2048.0) / 24.0, 1.0);
        }
    }
    // Transform paint only. The other encodings hold sprite IDs or unprojected geometry.
    if (finishPosition.z == 1.0 && FinishPlacement.z > 0.0) {
        finishPosition.xy = (finishPosition.xy - FinishPlacement.xy) * FinishPlacement.z;
    }
    // NO_OVERLAY is neutral even if the entity pass did not bind Sampler1.
    overlayColor = PackPass != 0 || all(equal(overlay, ivec2(0, 10))) ? vec4(0.0, 0.0, 0.0, 1.0)
                                                     : texelFetch(Sampler1, overlay, 0);
    texCoord0 = UV0;
}
