#version 330
#extension GL_ARB_separate_shader_objects : require

#include <voidheart:war_table.glsl>

layout(location = 0) in vec4 mist;
layout(location = 1) in vec3 cellPos;

layout(location = 0) out vec4 fragColor;

const float DRIFT   = 0.35;
const float LEAST   = 0.45;
const float BILLOWS = 7.0;

float noise(vec2 p) {
    vec2 cell = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(vec3(cell, 5.0)), hash(vec3(cell + vec2(1, 0), 5.0)), f.x),
               mix(hash(vec3(cell + vec2(0, 1), 5.0)), hash(vec3(cell + vec2(1, 1), 5.0)), f.x), f.y);
}

// Thicker and thinner patches go by over it, a cell at a time, so it moves without its edges swimming
void main() {
    vec2 cell = floor(cellPos.xz + 0.001);
    float billow = noise(cell / BILLOWS + vec2(WarSeconds * DRIFT / BILLOWS, WarSeconds * DRIFT * 0.4 / BILLOWS));
    float alpha = mist.a * mix(LEAST, 1.25, billow);
    if (alpha < 0.01) discard;
    fragColor = vec4(mist.rgb, alpha);
}
