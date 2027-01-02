#ifndef VOIDHEART_CONQUEST_DOOR_GLSL
#define VOIDHEART_CONQUEST_DOOR_GLSL

#include <voidheart:conquest_doorway.glsl>

layout(std140) uniform ConquestDoor {
    mat4 DoorView;
    vec4 DoorOpening;
    // How far from its core it has opened, the seconds, how far behind its plane all of it may lie, and how many rings run over it
    vec4 DoorNow;
    // How far the land is steeped in blocks, how much of the day is left, how much of its light it is short of, how far the camp has come
    vec4 DoorLand;
    vec4 DoorHaze;
    vec4 DoorZenith;
    // How far the land is folded up, how much of its cracks is lit and how much of it has given in, with nothing left there from 1
    vec4 DoorHaul;
    vec4 DoorRings[4];
};

const vec3 NIGHT_HAZE = vec3(0.055, 0.03, 0.11);
const vec3 NIGHT_ZENITH = vec3(0.012, 0.008, 0.03);

const float FOLDS_OVER = 62.0;
const float FOLDS_ROUND = -3.0;

// Where a place of the flat land lies as it is hauled, by the rule of FarFold
vec3 folded(vec3 at) {
    if (DoorHaul.x <= 0.0) return at;
    vec2 off = vec2(at.x, at.z - FOLDS_ROUND);
    float away = length(off), ball = FOLDS_OVER / (3.14159265 * DoorHaul.x), turned = min(3.1, away / ball);
    float over = at.y * (1.0 - 0.55 * DoorHaul.x), half_ = sin(turned * 0.5);
    vec2 out_ = away < 0.001 ? vec2(0.0) : off * ((ball - over) * sin(turned) / away);
    // Sunk as much as it rises by its sill, where the opening would show under it
    return mix(vec3(out_.x, 2.0 * ball * half_ * half_ - FOLDS_ROUND * FOLDS_ROUND / (2.0 * ball) + over * cos(turned), FOLDS_ROUND + out_.y), vec3(0.0, ball, FOLDS_ROUND), DoorHaul.z * DoorHaul.z);
}

vec3 haze() {
    return mix(NIGHT_HAZE, DoorHaze.rgb, DoorLand.y);
}

bool shut(vec2 at) {
    if (outside(at, DoorOpening.xy)) return true;
    vec2 pixel = (floor(at * 16.0) + 0.5) / 16.0;
    vec2 off = pixel - DoorOpening.zw;
    if (length(off) * 1.35 <= DoorNow.x) return false;
    float lobes = noise(vec2(atan(off.y, off.x) * 3.0, DoorNow.y * 0.7)) * 0.35;
    return length(off) * (1.0 + lobes) > DoorNow.x;
}

vec3 surfaced(vec3 colour, vec2 at) {
    colour = framed(colour * (1.0 - DoorLand.z), at, DoorOpening.xy, alarmed(DoorLand.z));
    vec2 pixel = (floor(at * 16.0) + 0.5) / 16.0;
    for (int ring = 0; ring < int(DoorNow.w); ring++) {
        vec4 touched = DoorRings[ring];
        vec2 off = (pixel - touched.xy) / vec2(0.55, 1.0);
        float around = length(off) + (noise(vec2(atan(off.y, off.x) * 2.5 + 9.0, float(ring) * 7.0)) - 0.5) * 0.16;
        float reach = mix(0.25, 1.25, touched.z);
        if (around > reach && around < reach + 0.09 && grain(pixel * 16.0 + float(ring)) > 0.3 * touched.z) colour = mix(colour, colour * 0.7 + vec3(0.3, 0.22, 0.45), touched.w * 0.7);
    }
    return colour;
}

#endif
