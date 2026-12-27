#version 330
#extension GL_ARB_separate_shader_objects : require

// A thread of essence under a nursery's glass, see star_thread.vsh: its own colour, a little darker or brighter from pixel to pixel.

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 facePixel;
layout(location = 4) flat in vec2 grain;

layout(location = 0) out vec4 fragColor;

const float DARKEST = 0.78;

void main() {
    vec2 pixel = floor(facePixel) + grain;
    float speck = fract(sin(dot(pixel, vec2(127.1, 311.7))) * 43758.5453);
    vec3 color = vertexColor.rgb * mix(DARKEST, 1.0, floor(speck * 3.0) / 2.0);
    fragColor = apply_fog(vec4(color, 1.0), sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd,
            FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
