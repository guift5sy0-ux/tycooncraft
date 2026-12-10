#version 150

#moj_import <light.glsl>
#moj_import <fog.glsl>

// v0.43.76 차체 반사 셰이더 (정점): 바닐라 entity_translucent_cull + 월드 공간 위치·법선·하늘빛 세기를 넘김

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in vec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;

uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;

out float vertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
out vec3 worldPos;
out vec3 worldNormal;
out float skyLight;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    vertexDistance = fog_distance(Position, FogShape);
    vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, Normal, Color) * texelFetch(Sampler2, UV2 / 16, 0);
    texCoord0 = UV0;
    worldPos = Position;          // 카메라 기준 월드 좌표 (엔티티 렌더는 카메라 원점)
    worldNormal = Normal;         // 월드 방향 법선
    skyLight = clamp(float(UV2.y) / 240.0, 0.0, 1.0);
}
