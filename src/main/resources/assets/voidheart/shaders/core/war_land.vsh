#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:projection.glsl>
#include <voidheart:war_table.glsl>

layout(location = 0) in uvec4 Position;
layout(location = 1) in vec4 Color;

layout(location = 0) out vec3 cellPos;
layout(location = 1) out vec4 vertexColor;
layout(location = 2) flat out uint kind;
layout(location = 3) out vec3 tablePos;
layout(location = 4) out float there;

const vec3  NORMALS[6] = vec3[](vec3(0, -1, 0), vec3(0, 1, 0), vec3(0, 0, -1), vec3(0, 0, 1), vec3(-1, 0, 0), vec3(1, 0, 0));
// As Voxels lights each way of facing, and its sun
const float SHADES[6]  = float[](0.45, 1.0, 0.66, 0.88, 0.80, 0.60);
const vec3  SUN        = vec3(-0.58, 0.65, 0.48);
// How tall the box of voxels is that hangs under the land
const float ROOTS_TALL = 12.0;
// How dark it is inside the ball
const float INSIDE     = 0.45;

void main() {
    vec3 cells = vec3(Position.xyz);
    vertexColor = Color;
#ifdef VOID_FLOOR
    vec3 table = cells;
    there = 1.0;
#else
#ifdef ROOTS
    cells.y -= ROOTS_TALL;
#endif
    int face = int(Position.w & 7u);
    vec3 normal = NORMALS[face];
    vec3 lies = hauled(cells, normal);
    float turned = smoothstep(0.02, 0.14, WarHaul.x);
    float shade = (0.52 + 0.50 * max(0.0, dot(normal, SUN)) + 0.12 * normal.y) * (cells.y > 0.0 ? 1.0 - INSIDE * WarHaul.x : 1.0);
    vertexColor.a = mix(Color.a, Color.a / SHADES[face] * shade, turned);
    vec3 table = vec3(WarLandCorner.x, 0.0, WarLandCorner.y) + lies * WarCellBlocks;
    there = risen(cells.xz);
    table.y *= there;
#endif
    gl_Position = ProjMat * WarModelView * vec4(table, 1.0);
    cellPos = cells;
    kind = Position.w;
    tablePos = table;
}
