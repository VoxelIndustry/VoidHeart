#version 330
#extension GL_ARB_separate_shader_objects : require

// The sky beyond a conquest portal: clear day with clouds of whole blocks drifting over, going out into a starred dark as the world is taken. Once that
// world is hauled away there is nothing beyond but the void, above and below.

#include <voidheart:conquest_door.glsl>

layout(location = 0) in vec3 place;
layout(location = 1) flat in vec3 eye;

layout(location = 0) out vec4 fragColor;

const float CLOUDS_AT = 44.0;
const vec3 VOID_DARK = vec3(0.016, 0.009, 0.034);
const vec3 VOID_DRIFT = vec3(0.085, 0.040, 0.165);

void main() {
    if (shut(place.xy)) discard;
    vec3 way = normalize(place - eye);
    bool emptied = DoorHaul.z >= 1.0;
    float high = emptied ? 1.0 : clamp(way.y, 0.0, 1.0);
    float day = emptied ? 0.0 : DoorLand.y;
    vec3 colour = mix(haze(), mix(NIGHT_ZENITH, DoorZenith.rgb, day), 1.0 - pow(1.0 - high, 2.6));

    float covered = 0.0;
    if (emptied) {
        float drifts = noise(way.xy * 2.6 + way.z * vec2(1.9, 3.1) + DoorNow.y * 0.004) * 0.65 + noise(way.zy * 6.5 + way.x * vec2(4.3, 2.2)) * 0.35;
        colour = VOID_DARK + mix(VOID_DRIFT, VOID_DRIFT.zyx * 0.7, noise(way.xz * 1.7 + 20.0)) * floor(smoothstep(0.42, 0.8, drifts) * 6.0) / 6.0;
    } else if (way.y > 0.03) {
        vec2 over = eye.xz + way.xz * ((CLOUDS_AT - eye.y) / way.y) + vec2(DoorNow.y * 0.9, 0.0);
        vec2 cell = floor(over / 6.0);
        covered = step(0.6, noise(cell * 0.23) * 0.75 + grain(cell) * 0.25);
        float near = exp(-length(over - eye.xz) * 0.005);
        colour = mix(colour, mix(vec3(0.10, 0.06, 0.17), vec3(1.0), day), covered * near * mix(0.5, 0.82, day));
    }
    if (day < 0.8 && covered < 0.5) {
        // Stars on the faces of a great cube round the eye, a cell for each
        vec3 whole = abs(way);
        float most = max(whole.x, max(whole.y, whole.z));
        vec2 face = most == whole.z ? way.xy / whole.z : most == whole.x ? way.zy / whole.x + 5.0 : way.xz / whole.y + 11.0;
        vec2 cell = floor(face * 130.0);
        float drawn = grain(cell);
        float twinkle = 0.75 + 0.25 * sin(DoorNow.y * 1.7 + drawn * 900.0);
        colour += step(0.991, drawn) * mix(vec3(0.75, 0.6, 1.0), vec3(1.0), grain(cell + 7.0)) * twinkle * (1.0 - smoothstep(0.1, 0.8, day)) * smoothstep(0.02, 0.2, high);
    }
    fragColor = vec4(surfaced(colour, place.xy), 1.0);
}
