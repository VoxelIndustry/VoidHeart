#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:projection.glsl>
#include <voidheart:adrift.glsl>

layout(location = 0) in uvec4 Position;
layout(location = 1) in vec4 Color;

layout(location = 0) out vec3 cellPos;
layout(location = 1) out vec4 vertexColor;
layout(location = 2) flat out uint kind;
layout(location = 3) out vec3 ballPos;

const uint CLOUD = 8u;

void main() {
    cellPos = vec3(Position.xyz);
    vec3 cells = cellPos - BallMiddleCell;
    if (Position.w >> 3 == CLOUD) {
        float c = cos(BallCloudTurn), s = sin(BallCloudTurn);
        cells.xz = vec2(cells.x * c - cells.z * s, cells.x * s + cells.z * c);
    }
    ballPos = turned(cells * BallCellBlocks);
    gl_Position = ProjMat * BallModelView * vec4(ballPos, 1.0);
    vertexColor = Color;
    kind = Position.w;
}
