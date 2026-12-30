#version 330
#extension GL_ARB_separate_shader_objects : require

// A void energy field's shell: hands the fragments where they lie on its sphere, as longitude and latitude, and from the eye. The overlay's coordinates
// name the sphere's radius in sixteenths of a block and how far round its currents have drifted, in 32768ths of a turn.
// STAGED draws it in a research scene's picture, where no place is given from an eye: the normal is the way to the viewer.

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
#ifdef STAGED
layout(location = 5) in vec3 Normal;
#endif

layout(location = 0) out vec4 tint;
layout(location = 1) out vec2 angles;
layout(location = 2) out vec3 fromEye;
layout(location = 3) flat out vec2 sphere;
layout(location = 4) out float sphericalVertexDistance;
layout(location = 5) out float cylindricalVertexDistance;

const float RADIUS_PARTS = 16.0;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    tint = Color;
    angles = UV0;
    #ifdef STAGED
    fromEye = Normal;
    #else
    fromEye = Position;
    #endif
    sphere = vec2(float(UV1.x) / RADIUS_PARTS, float(UV1.y) / 32768.0);
    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
}
