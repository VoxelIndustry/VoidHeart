#version 330
#extension GL_ARB_separate_shader_objects : require

// Vanilla's lightning glow, added to what is behind it, but thinned by a place's own fog only a third as fast: a light that carries through a deep
// fog further than the shapes around it, as the Still Depths' Colony does. The fog of the render distance still ends it where the world ends.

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
const float REACH = 3.0;

vec4 calculateFinalColor(vec4 color) {
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    #endif
    return color;
}

void main() {
    float fog = total_fog_value(sphericalVertexDistance / REACH, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    vec4 color = vertexColor * ColorModulator * (1.0f - fog);
    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    fragColor = calculateFinalColor(color);
    #endif
}
