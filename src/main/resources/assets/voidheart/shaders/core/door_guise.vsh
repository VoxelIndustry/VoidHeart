#version 330
#extension GL_ARB_separate_shader_objects : require

// A linked door turning into a void door: vanilla's entity vertex stage, passing on what the front needs. The vertex colour carries the vertex's place
// in the door, its RGB the place over one block across, two up and one deep from the lower half's corner, nudged a hair inward so a face's pixels
// belong to its own block, its alpha how far the front has run. UV1 carries where the key touched, in pixels from the same corner: x and z in its first
// short, five bits each, y and whether the void door is coming or going in its second.

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

uniform sampler2D Sampler2;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 lightMapColor;
layout(location = 3) out vec2 texCoord0;
layout(location = 4) out vec3 doorPos;
layout(location = 5) out float front;
layout(location = 6) flat out vec3 touch;
layout(location = 7) flat out float leaving;
layout(location = 8) out float shade;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    lightMapColor = sample_lightmap(Sampler2, UV2);
    texCoord0 = UV0;
    doorPos = Color.rgb * vec3(1.0, 2.0, 1.0);
    front = Color.a;
    touch = vec3(float(UV1.x & 31), float(UV1.y & 63), float((UV1.x >> 5) & 31)) / 16.0;
    leaving = float((UV1.y >> 6) & 1);
    // The world's own face shading, as the chunk draws the door once it has turned
    vec3 n = normalize(Normal);
    shade = n.y > 0.5 ? 1.0 : n.y < -0.5 ? 0.5 : abs(n.z) > 0.5 ? 0.8 : 0.6;
}
