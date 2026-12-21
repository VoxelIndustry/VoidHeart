#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:projection.glsl>
#include <voidheart:palatine_horizon.glsl>

layout(location = 0) in ivec4 Position;
layout(location = 1) in vec4 Color;

layout(location = 1) out vec3 worldPos;
layout(location = 2) flat out int face;
layout(location = 3) out float light;
layout(location = 4) out vec2 corner;

void main() {
    vec3 local = vec3(Position.xyz) * DrawOffset.w;
    vec2 ahead = DrawTurn.xy;
    // The Seat is turned to face back along its bearing; cells keep the world's axes
    vec3 world = vec3(local.x * ahead.y + local.z * ahead.x, local.y, -local.x * ahead.x + local.z * ahead.y) + DrawOffset.xyz;
    vec4 view = HorizonView * vec4(world, 1.0);

    worldPos = world;
    face = Position.w;
    light = Color.r;
    corner = Color.gb;
    // Projected where it truly lies, view bobbing and all, as the terrain is. Its depth is held to one over its distance, the terrain's own at the
    // match and falling past it toward the far end without ever reaching it, so the far plane never cuts it, terrain always stands in front and
    // the depth is the rasterizer's, leaving early depth tests to drop whatever the terrain or a nearer cell hides
    vec4 clip = ProjMat * vec4(view.xyz, 1.0);
    vec4 match = ProjMat * vec4(0.0, 0.0, -HorizonReach.x, 1.0);
    gl_Position = vec4(clip.xy, match.z / match.w * HorizonReach.x, clip.w);
}
