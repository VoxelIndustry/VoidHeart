#ifndef VOIDHEART_WAR_TABLE_GLSL
#define VOIDHEART_WAR_TABLE_GLSL

// Table space is in blocks from the corner of the table's footprint, y up from just over its border; a land is in cells
layout(std140) uniform WarTable {
    mat4 WarModelView;
    vec2 WarLandCorner;
    float WarCellBlocks;
    float WarLandSpan;
    float WarPresence;
    float WarSeconds;
    vec2 WarLandingCell;
    vec3 WarEye;
    float WarStorm;
    vec3 WarCallColour;
    float WarCallPoured;
    // The territory lit for whoever leans over the table and how much, then the one lit before it, -1 for none
    float WarLit;
    float WarLitLight;
    float WarWasLit;
    float WarWasLitLight;
    vec4 WarEdge;
    // The daylight round the world's champion: its middle and its reach in cells, then how bright it is
    vec4 WarMorning;
    // By territory, 0 to 1: its steeping, held, scouted, fought over. Then its rite: which, from 1 in Aid's order, its spread, how far it still works, its scar
    vec4 WarFields[64];
    vec4 WarRites[64];
    // The land as chains haul it in, flat while the first is 0: how far bent, how high it hangs, how much its cracks show, how much of it has given
    vec4 WarHaul;
    // What it folds round, x and z, how far its edge lies from there, mean and then way by way
    vec4 WarHaulMiddle;
    vec4 WarReach[16];
};

const float RISE_SPREAD = 1.6;
const float PI = 3.14159265;

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}

float litAt(int owner) {
    if (owner < 0) return 0.0;
    return owner == int(WarLit) ? WarLitLight : owner == int(WarWasLit) ? WarWasLitLight : 0.0;
}

float risen(vec2 cell) {
    float away = distance(cell, WarLandingCell) / WarLandSpan;
    return smoothstep(0.0, 1.0, clamp(WarPresence * (1.0 + RISE_SPREAD) - away * RISE_SPREAD, 0.0, 1.0));
}

float reachAt(float way) {
    float at = way / (2.0 * PI) * 64.0;
    int from = int(floor(at));
    int one = (from + 64) % 64;
    int other = (from + 65) % 64;
    return mix(WarReach[one / 4][one % 4], WarReach[other / 4][other % 4], at - floor(at));
}

// As HaulBend has it, turning whatever way the surface faces along with it
vec3 hauled(vec3 cells, inout vec3 normal) {
    float bent = WarHaul.x;
    if (bent <= 0.0005) return cells;
    vec2 aside = cells.xz - WarHaulMiddle.xy;
    float away = length(aside);
    vec2 outward = away < 0.001 ? vec2(1.0, 0.0) : aside / away;
    float way = away < 0.001 ? 0.0 : atan(aside.y, aside.x);
    float here = bent * (1.0 + 0.16 * 4.0 * bent * (1.0 - bent) * sin(3.0 * way + 1.3));
    float ball = WarHaulMiddle.z / (PI * bent);
    float turned = PI * here * min(1.03, away / reachAt(way));
    float inward = ball - (cells.y > 0.0 ? cells.y * (1.0 - 0.55 * bent) : cells.y);
    float flat_ = bent < 0.25 ? (1.0 - bent / 0.25) * (1.0 - bent / 0.25) : 0.0;
    float reached = sin(turned) * inward * (1.0 - flat_) + away * flat_;
    vec3 at = vec3(WarHaulMiddle.x + outward.x * reached, WarHaul.y + ball - cos(turned) * inward, WarHaulMiddle.y + outward.y * reached);
    vec3 heart = vec3(WarHaulMiddle.x, WarHaul.y + WarHaulMiddle.z / (PI * max(0.05, bent)), WarHaulMiddle.y);
    float out_ = dot(normal.xz, outward);
    vec2 across = normal.xz - out_ * outward;
    float leans = turned * (1.0 - flat_);
    vec2 stood = vec2(cos(leans) * out_ - sin(leans) * normal.y, sin(leans) * out_ + cos(leans) * normal.y);
    normal = vec3(outward.x * stood.x + across.x, stood.y, outward.y * stood.x + across.y);
    return mix(at, heart, WarHaul.w * WarHaul.w);
}

#endif
