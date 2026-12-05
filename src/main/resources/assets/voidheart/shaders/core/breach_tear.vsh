#version 330
#extension GL_ARB_separate_shader_objects : require

// Vanilla's entity vertex stage, passing on what a breach's tear needs to trace the gullet behind it: the vertex's place relative to the camera,
// its place on the tear in blocks (across from its middle, up from its foot), the breach's seed carried in UV1, the tear's width and height carried
// in UV2 as 64ths of a block, and the tear's facing.

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 vertexColor;
layout(location = 6) out vec2 tearPos;
layout(location = 7) out vec2 seedBits;
layout(location = 8) out vec2 tearSize;
layout(location = 9) out vec3 viewPos;
layout(location = 10) out vec3 faceNormal;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    vertexColor = Color;
    tearPos = UV0;
    seedBits = vec2(UV1);
    tearSize = vec2(UV2) / 64.0;
    viewPos = Position;
    faceNormal = Normal;
}
