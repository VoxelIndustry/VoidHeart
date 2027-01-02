#version 330
#extension GL_ARB_separate_shader_objects : require

// A sheet facing the eye across the middle of a world's globe, or for its near side as far before it as the globe reaches, which covers as much of the view

#include <minecraft:projection.glsl>
#include <voidheart:adrift.glsl>

layout(location = 0) in uvec4 Position;
layout(location = 1) in vec4 Color;

layout(location = 0) out vec2 sheet;
layout(location = 1) flat out vec3 across;
layout(location = 2) flat out vec3 upward;
layout(location = 3) flat out vec3 toEye;

const float REACH = 1.7;

void main() {
    float away = length(BallEye.xyz);
    toEye = BallEye.xyz / away;
    vec3 side = cross(vec3(0.0, 1.0, 0.0), toEye);
    across = dot(side, side) < 1e-4 ? vec3(1.0, 0.0, 0.0) : normalize(side);
    upward = cross(toEye, across);
    sheet = (vec2(Position.xy) * 2.0 - 1.0) * BallRadius * REACH;
    vec3 at = across * sheet.x + upward * sheet.y;
#ifdef NEAR_SIDE
    at = mix(at, BallEye.xyz, BallRadius * 1.02 / away);
#endif
    gl_Position = ProjMat * BallModelView * vec4(at, 1.0);
}
