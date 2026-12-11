#version 330
#extension GL_ARB_separate_shader_objects : require

// A linked door turning into a void door, drawn over it in the void door's own texture. A ragged front runs out from where the key touched: block pixel
// by block pixel, by distance from the touch and a little chance, the void door shows behind it, a thin glowing teal line along it. Leaving, the same
// front runs out from the door's middle and the void door goes where it passes, the door's own texture beneath showing again.

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 lightMapColor;
layout(location = 3) in vec2 texCoord0;
layout(location = 4) in vec3 doorPos;
layout(location = 5) in float front;
layout(location = 6) flat in vec3 touch;
layout(location = 7) flat in float leaving;
layout(location = 8) in float shade;

layout(location = 0) out vec4 fragColor;

const float PX          = 16.0;
// Matches DoorGuise.RIM: how far the front runs past either end, so it starts and ends off the door
const float RIM         = 0.08;
const float DIST_SHARE  = 0.7;
const float NOISE_SHARE = 0.3;
// The glowing line along the front, as a share of the whole run: its hot core, then its cooler edge
const float LINE        = 0.05;
const float HOT         = 0.018;
const vec3  LINE_HOT    = vec3(0.420, 0.859, 0.753);
const vec3  LINE_COOL   = vec3(0.078, 0.314, 0.216);

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x),
                   mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x),
                   mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

void main() {
    // Whole block pixels, so the front steps as the world's textures do
    vec3 cell = floor(doorPos * PX);
    vec3 middle = (cell + 0.5) / PX;
    float ragged = noise(middle * 3.0) * 0.6 + hash(cell + 7.0) * 0.4;
    // Measured against the door's farthest corner from the touch, so the front takes as long wherever the key touched
    float farthest = length(max(touch, vec3(1.0, 2.0, 1.0) - touch));
    float at = clamp(length(middle - touch) / farthest, 0.0, 1.0) * DIST_SHARE + ragged * NOISE_SHARE;
    float run = front * (1.0 + 2.0 * RIM) - RIM;

    float ahead = leaving > 0.5 ? at - run : run - at;
    if (ahead < 0.0)
        discard;

    vec4 color = texture(Sampler0, texCoord0);
    if (color.a < 0.1)
        discard;
    color.rgb *= shade;
    color *= lightMapColor * ColorModulator;

    if (ahead < LINE && run > -RIM * 0.5 && run < 1.0 + RIM * 0.5)
        color.rgb = mix(LINE_HOT, LINE_COOL, smoothstep(HOT, LINE, ahead));

    fragColor = apply_fog(vec4(color.rgb, 1.0), sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd,
            FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
