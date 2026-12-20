#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:projection.glsl>
#include <voidheart:palatine_horizon.glsl>

layout(location = 0) in ivec4 Position;
layout(location = 1) in vec4 Color;

layout(location = 0) out vec3 viewPos;
layout(location = 1) out vec3 worldPos;
layout(location = 2) flat out int face;
layout(location = 3) out float light;

void main() {
    vec3 local = vec3(Position.xyz) * DrawOffset.w;
    vec2 ahead = DrawTurn.xy;
    // The Seat is turned to face back along its bearing; cells keep the world's axes
    vec3 world = vec3(local.x * ahead.y + local.z * ahead.x, local.y, -local.x * ahead.x + local.z * ahead.y) + DrawOffset.xyz;
    vec4 view = HorizonView * vec4(world, 1.0);

    viewPos = view.xyz;
    worldPos = world;
    face = Position.w;
    light = Color.r;
    // Drawn nearer by one factor everywhere, so each point stays where it shows on screen and the far plane never cuts it
    gl_Position = ProjMat * vec4(view.xyz * HorizonReach.x, 1.0);
}
