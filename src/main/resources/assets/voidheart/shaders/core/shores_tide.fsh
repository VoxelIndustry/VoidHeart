#version 330
#extension GL_ARB_separate_shader_objects : require

// The tide of nothing: the void itself seen through the tide's surface, a violet dark with stars drifting at several depths behind one another, held
// to the screen so it reads as a hole rather than a skin. Sampler0 is the end's sky, a faint grain under it all; Sampler1 the end portal's stars.

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

layout(location = 0) in vec4 screenPos;
layout(location = 1) in float sphericalVertexDistance;
layout(location = 2) in float cylindricalVertexDistance;

layout(location = 0) out vec4 fragColor;

const vec3  DEEP        = vec3(0.020, 0.011, 0.034);
const float GRAIN       = 1.6;
// The nearest layer's stars and the farthest's: pale lilac near, a dim violet deep
const vec3  NEAR_STARS  = vec3(0.50, 0.38, 0.70);
const vec3  FAR_STARS   = vec3(0.12, 0.06, 0.22);
const int   LAYERS      = 8;
// How many times the nearest and farthest layers repeat across the screen
const float NEAR_SCALE  = 1.1;
const float FAR_SCALE   = 4.6;
// How far each layer drifts per day of game time, the deeper the slower, and the golden angle turning each from the last
const float DRIFT       = 1.4;
const float TURN        = 2.39996;
const float STAR_GAIN   = 2.6;

void main() {
    vec2 screen = screenPos.xy / screenPos.w;
    vec3 color = DEEP + texture(Sampler0, screen * 1.7).rgb * DEEP * GRAIN;
    for (int i = 0; i < LAYERS; i++) {
        float depth = float(i) / float(LAYERS - 1);
        float angle = float(i) * TURN;
        mat2 turn = mat2(cos(angle), -sin(angle), sin(angle), cos(angle));
        vec2 shift = vec2(float(i) * 0.371, float(i) * 0.713 + GameTime * DRIFT * (1.0 - 0.7 * depth));
        vec2 uv = turn * (screen * mix(NEAR_SCALE, FAR_SCALE, depth)) + shift;
        color += texture(Sampler1, uv).rgb * mix(NEAR_STARS, FAR_STARS, depth) * STAR_GAIN / float(LAYERS);
    }
    fragColor = apply_fog(vec4(color, 1.0), sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd,
                          FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
