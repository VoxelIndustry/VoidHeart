#version 330
#extension GL_ARB_separate_shader_objects : require

// A breach's sky tentacle: vanilla's entity vertex stage, but its light is worked out by its renderer into its vertex colour, so it carries no lightmap,
// and it is drawn without fog, being seen from far past where the world's fog closes.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;

layout(location = 0) out vec4 vertexColor;
layout(location = 1) out vec2 texCoord0;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color;
    texCoord0 = UV0;
}
