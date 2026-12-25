#version 330
#extension GL_ARB_separate_shader_objects : require

// The entity vertex stage of what grows at the Seat's foot: the vertex's place on screen, so the stars in its body hold still to the eye, and its place on
// its face with the face's size, for the rim along its edges.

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
layout(location = 6) out vec2 facePos;
layout(location = 7) out vec4 screenPos;
layout(location = 8) out vec3 viewPos;
layout(location = 9) out vec3 faceNormal;
layout(location = 10) out vec2 faceSize;
layout(location = 11) out float crystal;
// Whether each of the face's edges is the piece's outline to the eye: the first and last across it, then the first and last down it
layout(location = 12) out vec4 outline;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    vertexColor = Color;
    facePos = UV0;
    faceSize = vec2(UV1) / 64.0;
    crystal = UV2.x > 0 ? 1.0 : 0.0;
    int edges = UV2.y >> 4;
    outline = vec4(float(edges & 1), float((edges >> 1) & 1), float((edges >> 2) & 1), float((edges >> 3) & 1));
    screenPos = projection_from_position(gl_Position);
    viewPos = Position;
    faceNormal = Normal;
}
