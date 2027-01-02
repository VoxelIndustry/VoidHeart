#version 330
#extension GL_ARB_separate_shader_objects : require

// The sky of a world adrift, seen through its near side on its far one: daylight overhead that thins to nothing under the land. Over the
// land comes the near side, only the air along its rim and the light it sheds round it. All in whole pixels of one grid

#include <voidheart:adrift.glsl>

layout(location = 0) in vec2 sheet;
layout(location = 1) flat in vec3 across;
layout(location = 2) flat in vec3 upward;
layout(location = 3) flat in vec3 toEye;

layout(location = 0) out vec4 fragColor;

const float BANDS     = 9.0;
// Where the sky has thinned to nothing, as a share of the radius under the middle, and where it is whole
const float DARK_FROM = -0.52;
const float WHOLE_AT  = 0.22;
// How much of the rim is left under the land
const float RIM_BELOW = 0.12;
// How many radii along the sheet the light shed round it reaches, short of the sheet's edge
const float SHED_TO   = 1.65;

float banded(float share) {
    return floor(clamp(share, 0.0, 1.0) * BANDS + 0.5) / BANDS;
}

void main() {
    float radius = BallRadius;
    float pixel = BallSkyPixel;
    float bright = BallDay;
    vec2 spot = (floor(sheet / pixel) + 0.5) * pixel;
    float away = length(BallEye.xyz);
    float slant = length(vec3(spot, away));
    float closest = length(spot) * away / slant;

#ifdef NEAR_SIDE
    float level = clamp(0.5 + 0.5 * spot.y / radius, 0.0, 1.0);
    vec3 air = mix(BallHorizon.rgb, BallZenith.rgb, banded(level)) * (0.7 + 0.45 * bright);
    float within = (radius - closest) / pixel;
    float alpha = within < 0.0 ? (0.14 + 0.22 * bright) * exp(within * pixel / radius * 8.0)
            : within < 1.0 ? 0.62 : within < 2.0 ? 0.30 : within < 4.0 ? 0.12 : 0.0;
    float rim = away / sqrt(max(away * away - radius * radius, 1e-4));
    alpha *= 1.0 - smoothstep(rim, max(SHED_TO, rim + 0.1), length(spot) / radius);
    alpha *= mix(RIM_BELOW, 1.0, smoothstep(0.15, 0.7, level)) * BallThere;
    if (alpha < 0.012) discard;
    fragColor = vec4(min(air * 1.08, vec3(1.0)), alpha);
#else
    if (closest >= radius) discard;
    vec3 ray = vec3(spot, -away) / slant;
    float middle = away * away / slant;
    vec3 far = vec3(0.0, 0.0, away) + ray * (middle + sqrt(radius * radius - closest * closest));
    vec3 at = (across * far.x + upward * far.y + toEye * far.z) / radius;

    float day = banded(smoothstep(DARK_FROM, WHOLE_AT, at.y));
    vec3 color = mix(BallHorizon.rgb, BallZenith.rgb, banded(at.y * 1.5 + 0.15)) * mix(0.62, 1.02, bright);
    float alpha = day * mix(0.72, 0.97, bright);

    if (alpha < 0.01) discard;
    fragColor = vec4(color * BallThere, alpha * BallThere);
#endif
}
