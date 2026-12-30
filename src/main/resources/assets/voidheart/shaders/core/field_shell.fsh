#version 330
#extension GL_ARB_separate_shader_objects : require

// A void energy field's shell: a sphere barely there where it is looked through, gathering light at its rim, with thin currents drifting round it in
// whole pixels. Blended rather than added, so it keeps its hue by day.

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:oit.glsl>

layout(location = 0) in vec4 tint;
layout(location = 1) in vec2 angles;
layout(location = 2) in vec3 fromEye;
layout(location = 3) flat in vec2 sphere;
layout(location = 4) in float sphericalVertexDistance;
layout(location = 5) in float cylindricalVertexDistance;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

const float TAU           = 6.2831853;
// Pixels of the currents to a block
const float PIXELS        = 8.0;
const float BODY          = 0.07;
const float RIM           = 0.50;
const float RIM_POWER     = 3.5;
const float CURRENT       = 0.42;
// How many blocks a swirl of the currents spans, and how much flatter than wide it is
const float SWIRL         = 4.5;
const float FLATTEN       = 2.2;
const float WARP          = 1.3;
// How near its middle a current's noise must come to show: the higher, the thinner the threads
const float THIN          = 0.87;
const float STEPS         = 3.0;
// How tightly the currents and body gather at the sphere's horizon, leaving the sky over it clear
const float GATHER        = 1.2;
const float PALE          = 0.30;
// Blocks from the eye over which the shell clears, so walking through it never fills the view
const float NEAR          = 0.5;
const float CLEAR         = 3.0;

float hash(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

float noise(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x), mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x), mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

vec3 direction(float longitude, float latitude) {
    return vec3(cos(longitude) * cos(latitude), sin(latitude), sin(longitude) * cos(latitude));
}

void main() {
    float radius = sphere.x;

    // The middle of the pixel this lies in: rows of one height, each cut into as many as go round it
    float row = 1.0 / (PIXELS * radius);
    float latitude = (floor(angles.y / row) + 0.5) * row;
    float around = max(1.0, floor(TAU * cos(latitude) * radius * PIXELS));
    float longitude = (floor(angles.x / TAU * around) + 0.5) / around * TAU;

    // Two noises turning opposite ways, one bending the other, so the currents reshape as they drift. Both come round whole
    float turn = sphere.y * TAU;
    vec3 scale = vec3(1.0, FLATTEN, 1.0) * radius / SWIRL;
    vec3 along = direction(longitude + turn, latitude) * scale + 40.0;
    vec3 against = direction(longitude - turn, latitude) * scale + 80.0;
    along += WARP * (vec3(noise(against), noise(against + 17.0), noise(against + 31.0)) - 0.5);
    float ridge = 1.0 - abs(2.0 * noise(along) - 1.0);
    float current = floor(smoothstep(THIN, 1.0, ridge) * STEPS + 0.5) / STEPS;

    float distance = length(fromEye);
    float facing = abs(dot(direction(angles.x, angles.y), fromEye / max(distance, 0.001)));
    float rim = pow(1.0 - clamp(facing, 0.0, 1.0), RIM_POWER);
    float gather = pow(max(cos(angles.y), 0.0), GATHER);

    float alpha = gather * (BODY + CURRENT * current) + RIM * rim;
    alpha *= tint.a;
    #ifndef STAGED
    alpha *= smoothstep(NEAR, CLEAR, distance);
    alpha *= 1.0 - total_fog_value(sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart,
                                   FogRenderDistanceEnd);
    #endif
    vec4 color = vec4(mix(tint.rgb, vec3(1.0), PALE * max(current, rim * rim)), clamp(alpha, 0.0, 0.95)) * ColorModulator;

    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    #endif
    fragColor = color;
    #endif
}
