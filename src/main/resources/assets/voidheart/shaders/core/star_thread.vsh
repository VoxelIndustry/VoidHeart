#version 330
#extension GL_ARB_separate_shader_objects : require

// The threads of essence running to a star under its mouth's glass. The glass is one opaque sheet, so what lies under it is drawn where it is seen but at
// the depth of the point of the glass it is seen through, which the ribs and the rim still cover.
//
// UV0's x is how far under that point's sheet this corner lies, in blocks, or 0 for one laid there already, UV1 its place on its face in pixels and UV2 a grain of its own.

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
layout(location = 3) out vec2 facePixel;
layout(location = 4) flat out vec2 grain;

void main() {
    mat4 seen = ProjMat * ModelViewMat;
    gl_Position = seen * vec4(Position, 1.0);
    if (UV0.x != 0.0) {
        vec4 glass = seen * vec4(Position * ((Position.y + UV0.x) / Position.y), 1.0);
        gl_Position.z = glass.z / glass.w * gl_Position.w;
    }

    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    vertexColor = Color;
    facePixel = vec2(UV1);
    grain = vec2(UV2);
}
