#version 330
#extension GL_ARB_separate_shader_objects : require

// A player's skin standing empty: vanilla's entity cutout of their own skin, with holes that open pixel by pixel and the dark seen inside it. Where it
// opens is shed_skin_holes.png, on the skin's own layout: red how far gone it must be for a pixel to open, none never, and green how raw the edge
// left round it is. The vertex color's alpha is how far gone it is, nothing for the strips hanging off its back, whose inside is raw, not dark.

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;
uniform sampler2D DissolveMaskSampler;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexPerFaceColorBack;
layout(location = 3) in vec4 vertexPerFaceColorFront;
layout(location = 4) in vec4 lightMapColor;
layout(location = 5) in vec4 overlayColor;
layout(location = 6) in vec2 texCoord0;

layout(location = 0) out vec4 fragColor;

const ivec2 LAYOUT    = ivec2(64);
const vec3  RAW       = vec3(0.400, 0.085, 0.115);
const vec3  RAW_DARK  = vec3(0.190, 0.040, 0.065);
const vec3  HOLLOW    = vec3(0.030, 0.012, 0.022);
// How much of the skin's own shading shows through on its inner side
const float GRAIN     = 0.9;
const float EDGE      = 0.85;

float hash(ivec2 at) {
    vec3 p = fract(vec3(at.xyx) * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

vec2 hole(ivec2 at) {
    return texelFetch(DissolveMaskSampler, clamp(at, ivec2(0), LAYOUT - 1), 0).rg;
}

bool gone(vec2 at, float open) {
    return at.r > 0.0 && at.r <= open;
}

void main() {
    vec4 skin = texture(Sampler0, texCoord0);
    if (skin.a < 0.1)
        discard;

    float open = vertexPerFaceColorFront.a;
    ivec2 at = ivec2(floor(texCoord0 * vec2(LAYOUT)));
    vec2 here = hole(at);
    if (gone(here, open))
        discard;

    float speck = hash(at);
    vec3 raw = mix(RAW_DARK, RAW, speck);
    vec3 color = skin.rgb;
    if (gl_FrontFacing) {
        float edge = 0.0;
        for (int side = 0; side < 4; side++) {
            vec2 beside = hole(at + ivec2(side == 0 ? 1 : side == 1 ? -1 : 0, side == 2 ? 1 : side == 3 ? -1 : 0));
            if (gone(beside, open))
                edge = max(edge, beside.g);
        }
        color = mix(color * vertexPerFaceColorFront.rgb, raw, edge * EDGE);
    } else {
        float shade = dot(skin.rgb, vec3(0.299, 0.587, 0.114));
        color = open > 0.0 ? HOLLOW * (0.6 + 0.8 * speck) : raw * (1.0 - GRAIN * 0.5 + GRAIN * shade) * vertexPerFaceColorBack.rgb;
    }

    color = mix(overlayColor.rgb, color, overlayColor.a) * lightMapColor.rgb * ColorModulator.rgb;
    fragColor = apply_fog(vec4(color, 1.0), sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd,
            FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
