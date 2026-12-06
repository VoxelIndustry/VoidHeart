#version 330
#extension GL_ARB_separate_shader_objects : require

// Vanilla's entity vertex stage, passing on what a portal's surface needs: the vertex's place relative to the camera, its place on the opening in
// blocks (rightward from its left edge and upward from its foot, as someone walking in sees it), the far side's grid size and the core's place on the
// opening carried in UV1, the opening's size carried in UV2 as 64ths of a block, and the portal's facing.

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
layout(location = 6) out vec2 planePos;
layout(location = 7) out vec2 gridSize;
layout(location = 8) out vec2 corePos;
layout(location = 9) out vec2 openSize;
layout(location = 10) out vec3 viewPos;
layout(location = 11) out vec3 faceNormal;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    vertexColor = Color;
    planePos = UV0;
    gridSize = vec2(float(UV1.x & 127), float((UV1.x >> 7) & 127));
    corePos = vec2(float(UV1.y & 127), float((UV1.y >> 7) & 127)) / 4.0 - 2.0;
    openSize = vec2(UV2) / 64.0;
    viewPos = Position;
    faceNormal = Normal;
}
