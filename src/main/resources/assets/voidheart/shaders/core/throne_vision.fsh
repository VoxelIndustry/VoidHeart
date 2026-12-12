#version 330
#extension GL_ARB_separate_shader_objects : require

// The vision over the Shores' sea, drawn far past the land with no fog thinning it. Its sheets are shown texel by texel as the haze parts, the mask's
// alpha saying how soon each comes out and the vertex alpha how far the haze has parted; at the parting's front the body is still haze and its light not
// yet there, and the body always keeps a little of the haze between. The haze's own banks (NO_MASK) are faded by their vertex alpha.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:oit.glsl>

uniform sampler2D Sampler0;
#ifndef NO_MASK
uniform sampler2D DissolveMaskSampler;
#endif

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 6) in vec2 texCoord0;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

// How deep the parting's front is, as a share of the mask's range, the haze still clinging there, and how much of it always lies over the body
const float FRONT      = 0.12;
const vec3  HAZE       = vec3(0.30, 0.22, 0.26);
const float HAZE_ALPHA = 0.55;
const float DEPTH_HAZE = 0.26;

void main() {
    vec4 color = texture(Sampler0, texCoord0);
    if (color.a <= 0.0) {
        discard;
    }
    #ifdef NO_MASK
    color *= vertexColor;
    #else
    float when = texture(DissolveMaskSampler, texCoord0).a;
    float front = vertexColor.a * (1.0 + FRONT);
    if (when >= front) {
        discard;
    }
    float fringe = clamp((when - (front - FRONT)) / FRONT, 0.0, 1.0);
    color.rgb *= vertexColor.rgb;
    #ifdef HAZE_FRINGE
    color.rgb = mix(color.rgb, HAZE, DEPTH_HAZE);
    color = mix(color, vec4(HAZE, color.a * HAZE_ALPHA), fringe);
    #else
    color.a *= 1.0 - fringe;
    #endif
    #endif

    #ifdef OIT_ADDITIVE
    color.a = min(0.99, color.a);
    #endif
    color *= ColorModulator;

    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    #endif
    fragColor = color;
    #endif
}
