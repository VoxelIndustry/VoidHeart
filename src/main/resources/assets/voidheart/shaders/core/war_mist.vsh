#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:projection.glsl>
#include <voidheart:war_table.glsl>

layout(location = 0) in uvec4 Position;
layout(location = 1) in vec4 Color;

layout(location = 0) out vec4 mist;
layout(location = 1) out vec3 cellPos;

// How much of the scouting it takes for one patch to go once its turn has come, and how far it sinks as it does
const float CLEARING = 0.4;
const float SINK     = 1.6;
const vec3  LOW      = vec3(0.68, 0.71, 0.80);
const vec3  HIGH     = vec3(0.90, 0.91, 0.96);
// It parts a little over a territory somebody points at
const vec3  LIT      = vec3(1.00, 0.95, 0.80);
const float LIT_THIN = 0.45;

void main() {
    int owner = int(Color.r * 255.0 + 0.5);
    vec4 field = WarFields[owner];
    float lit = litAt(owner);
    float cleared = clamp((max(field.y, field.z) - Color.g * (1.0 - CLEARING)) / CLEARING, 0.0, 1.0);
    vec3 cells = vec3(Position.xyz);
    float parted = 1.0 - WarMorning.w * smoothstep(WarMorning.z + 3.0, WarMorning.z - 3.0, distance(cells.xz, WarMorning.xy));
    float there = risen(cells.xz);
    vec3 table = vec3(WarLandCorner.x, 0.0, WarLandCorner.y) + (cells - vec3(0.0, SINK * cleared, 0.0)) * WarCellBlocks;
    gl_Position = ProjMat * WarModelView * vec4(table, 1.0);
    vec3 lightness = mix(LOW, HIGH, clamp((Color.b - 0.75) * 4.0, 0.0, 1.0));
    mist = vec4(mix(lightness, LIT, lit * 0.5), Color.a * (1.0 - cleared) * (1.0 - LIT_THIN * lit) * parted * smoothstep(0.8, 1.0, there));
    cellPos = cells;
}
