#version 330
#extension GL_ARB_separate_shader_objects : require

// Vanilla's lightning glow, added to what is behind it, thinned only by a place's own fog and far slower than the land, never by the render distance's:
// the Shores' thrones' light, seen sweeping from a spire far past the land that is drawn.

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:oit.glsl>

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

// How many times further than other things it is seen through a place's fog
const float REACH = 12.0;

vec4 calculateFinalColor(vec4 color) {
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    #endif
    return color;
}

void main() {
    float fog = linear_fog_value(sphericalVertexDistance / REACH, FogEnvironmentalStart, FogEnvironmentalEnd);
    vec4 color = vertexColor * ColorModulator * (1.0f - fog);
    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    fragColor = calculateFinalColor(color);
    #endif
}
