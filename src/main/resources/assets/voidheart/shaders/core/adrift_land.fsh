#version 330
#extension GL_ARB_separate_shader_objects : require

// The land of a world adrift, lit by its own sun, which is baked into it, whatever light the room has

#include <voidheart:adrift.glsl>

layout(location = 0) in vec3 cellPos;
layout(location = 1) in vec4 vertexColor;
layout(location = 2) flat in uint kind;
layout(location = 3) in vec3 ballPos;

layout(location = 0) out vec4 fragColor;

const uint WATER  = 1u;
const uint LAVA   = 2u;
const uint WINDOW = 5u;

const vec3 NORMALS[6] = vec3[](vec3(0, -1, 0), vec3(0, 1, 0), vec3(0, 0, -1), vec3(0, 0, 1), vec3(-1, 0, 0), vec3(1, 0, 0));

const float DIM_DAY    = 0.78;
const float BRIGHT_DAY = 1.16;
// The air between: how much of the horizon's colour the land's far side takes
const float AIR        = 0.22;
// How many cells across the patches are that a war has steeped, as many of them as it has of the land
const float PATCH      = 2.0;

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}

void main() {
    uint stuff = kind >> 3;
    vec3 cell = floor(cellPos - NORMALS[kind & 7u] * 0.5);
    vec3 color = vertexColor.rgb;
    float day = mix(DIM_DAY, BRIGHT_DAY, BallDay);
    if (stuff == WATER)
        color *= 0.92 + 0.2 * hash(vec3(cell.xz, floor(BallSeconds * 0.7 + hash(cell))));
    if (stuff == LAVA)
        color = mix(vec3(0.62, 0.15, 0.05), vec3(1.0, 0.62, 0.20), hash(vec3(cell.xz, floor(BallSeconds * 0.4 + hash(cell)))));
    if (stuff == LAVA || stuff == WINDOW)
        day = 1.15;
    if (hash(vec3(floor(cell.xz / PATCH), 7.0)) < BallEye.w) {
        float speck = hash(cell);
        color = mix(vec3(dot(color, vec3(0.3, 0.55, 0.15)) * 0.35), speck < 0.5 ? vec3(0.23, 0.04, 0.07) : vec3(0.39, 0.06, 0.13), 0.75);
    }
    color *= vertexColor.a * day;
    float far = clamp(0.5 - 0.5 * dot(ballPos, normalize(BallEye.xyz)) / BallRadius, 0.0, 1.0);
    if (stuff != LAVA && stuff != WINDOW)
        color = mix(color, BallHorizon.rgb * day * 0.8, AIR * far);
    fragColor = vec4(color * BallThere, 1.0);
}
