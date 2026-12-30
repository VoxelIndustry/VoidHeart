#version 330
#extension GL_ARB_separate_shader_objects : require

// A breach's sky tentacle: vanilla's entity vertex stage, but its light is worked out by its renderer, so it carries no lightmap, and it is drawn without
// fog, being seen from far past where the world's fog closes. Its colour holds that light in red and how much it glows in green, its texture coordinates
// are blocks along and across it, and the overlay's coordinates name the texture's tile.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;

layout(location = 0) out vec2 lit;
layout(location = 1) out vec2 blocks;
layout(location = 2) flat out ivec2 tile;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    lit = Color.rg;
    blocks = UV0;
    tile = UV1;
}
