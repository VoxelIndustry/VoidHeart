#version 330
#extension GL_ARB_separate_shader_objects : require

// The land a war is fought over, in small and under its own sun, with the void eating into it. Drawn once built and never again changed: all that goes
// on over it is worked out here from what each territory has come to.

#include <voidheart:war_table.glsl>

// By cell. Cells has the owner and one more in red, 0 past the land, in green the share of its territory steeped before it is and in blue how far into the
// rent its ground would tear along it lies. Chain has in green whether the chain runs there, and in red and blue the low and high byte of how far along
uniform sampler2D Cells;
uniform sampler2D Chain;

layout(location = 0) in vec3 cellPos;
layout(location = 1) in vec4 vertexColor;
layout(location = 2) flat in uint kind;
layout(location = 3) in vec3 tablePos;
layout(location = 4) in float there;

layout(location = 0) out vec4 fragColor;

const uint WATER  = 1u;
const uint LAVA   = 2u;
const uint LEAF   = 3u;
const uint BUILT  = 4u;
const uint WINDOW = 5u;
const uint STONE  = 6u;
const uint PORTAL = 7u;

// Down, up, north, south, west, east
const vec3 NORMALS[6] = vec3[](vec3(0, -1, 0), vec3(0, 1, 0), vec3(0, 0, -1), vec3(0, 0, 1), vec3(-1, 0, 0), vec3(1, 0, 0));

const float DAYLIGHT    = 1.12;
// Land nobody scouted: how far it greys and what it greys toward
const float UNSEEN_GREY = 0.5;
const vec3  UNSEEN      = vec3(0.56, 0.60, 0.68);
// Land held but not yet steeped, and what steeping leaves
const vec3  HELD        = vec3(0.34, 0.24, 0.46);
const float HELD_TINT   = 0.24;
const vec3  STEEPED_LOW = vec3(0.105, 0.062, 0.165);
const vec3  STEEPED_TOP = vec3(0.225, 0.140, 0.330);
const vec3  STARS       = vec3(0.80, 0.66, 1.00);
const float STAR_GRID   = 3.0;
const float STAR_ODDS   = 0.985;
// The edge steeping has just passed, in shares of a territory
const float CREEP       = 0.05;
const vec3  CREEP_GLOW  = vec3(0.42, 0.18, 0.72);
const vec3  FRONT       = vec3(0.72, 0.42, 1.00);
const vec3  CHAIN       = vec3(0.45, 0.24, 0.80);
const vec3  CHAIN_PULSE = vec3(0.86, 0.66, 1.00);
const float CHAIN_EVERY = 14.0;
const float CHAIN_SPEED = 5.0;
const float BORDER      = 0.86;
// The landing's edge while what comes for it could take it
const vec3  ALARM       = vec3(1.00, 0.36, 0.56);
const vec3  ALARM_LOW   = vec3(0.74, 0.10, 0.30);
const int   ALARM_WIDE  = 3;
const float LIT_GAIN    = 0.30;
const vec3  LIT_GLOW    = vec3(0.085, 0.075, 0.060);

const int   FIERY       = 1;
const int   STILLNESS   = 2;
const int   SUFFERING   = 3;
const int   OFFERING    = 4;
const int   SHROUD      = 5;
const int   CONTRAVOID  = 6;
// How wide the edge of a rite is as it spreads, in shares of a territory
const float POURED_EDGE = 0.07;
const vec3  RITES[6]    = vec3[](vec3(1.00, 0.63, 0.30), vec3(0.75, 0.90, 1.00), vec3(0.75, 0.10, 0.18), vec3(1.00, 0.84, 0.50), vec3(0.48, 0.31, 0.88),
                                 vec3(0.95, 0.91, 1.00));
// As Rent has them
const float RENT_RANGE  = 16.0;
const float RENT_DEPTH  = 3.6;
const float LIP         = 1.1;

// The light a champion brings back, its edge the first of it
const vec3  MORNING     = vec3(1.26, 1.15, 0.82);
const vec3  MORNING_LOW = vec3(0.050, 0.040, 0.005);
const vec3  MORNING_RIM = vec3(1.00, 0.93, 0.64);

// What shows between the territories as the land is folded up
const vec3  SEAM[3]     = vec3[](vec3(1.00, 0.95, 0.76), vec3(1.00, 0.86, 0.52), vec3(0.98, 0.70, 0.42));
const float SEAMS_SHOW  = 1.5;

const vec3  VOID_COLOR  = vec3(0.016, 0.008, 0.032);
const vec3  VOID_HAZE   = vec3(0.050, 0.020, 0.090);
const int   VOID_LAYERS = 4;
const float CALL_GLOW   = 0.34;

const float GOLD_PIXEL  = 0.0042;
const vec3  GOLD_LOW    = vec3(0.86, 0.52, 0.12);
const vec3  GOLD_TOP    = vec3(1.00, 0.93, 0.66);

float noise(vec2 p) {
    vec2 cell = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(vec3(cell, 1.0)), hash(vec3(cell + vec2(1, 0), 1.0)), f.x),
               mix(hash(vec3(cell + vec2(0, 1), 1.0)), hash(vec3(cell + vec2(1, 1), 1.0)), f.x), f.y);
}

// How far a place on the floor has gone dark, its rim first
float darkAt(vec3 at) {
    vec2 pixel = (floor(at.xz * 32.0) + 0.5) / 32.0;
    float inward = 1.0 - min(1.0, distance(pixel, WarLandingCell) / length(WarLandingCell));
    return smoothstep(0.0, 0.25, WarStorm * 1.35 - inward - hash(vec3(pixel * 32.0, 5.0)) * 0.10);
}

// A point of gold far under the table, a few pixels across however far it is
// For the table's floor WarLandingCell is its middle, WarStorm how dark it has gone and WarMorning the gold under it, as TableDark.gold has it
vec3 goldUnder(vec3 at) {
    float bright = WarMorning.w;
    if (bright <= 0.0) return vec3(0.0);
    vec3 ray = normalize(at - WarEye), ahead = normalize(vec3(WarMorning.x, 0.0, WarMorning.z) - WarEye);
    vec3 aside = normalize(cross(ahead, abs(ahead.y) > 0.98 ? vec3(0.0, 0.0, 1.0) : vec3(0.0, 1.0, 0.0))), above = cross(aside, ahead);
    vec2 off = floor(vec2(dot(ray, aside), dot(ray, above)) / max(0.01, dot(ray, ahead)) / (GOLD_PIXEL * clamp(7.0 / WarMorning.y, 0.45, 1.3)) + 0.5);
    float far = length(off), arm = abs(off.x) + abs(off.y);
    float beat = 0.86 + 0.14 * sin(WarSeconds * 0.9);
    float point = far < 0.5 ? 1.0 : arm < 1.5 ? 0.72 : min(abs(off.x), abs(off.y)) < 0.5 && far < 1.5 + 2.5 * bright * beat ? 0.40 : 0.0;
    float halo = floor(7.0 * 0.5 * bright * bright / (1.0 + far * far * 0.05)) / 7.0;
    return mix(GOLD_LOW, GOLD_TOP, point * point * (0.5 + 0.5 * bright)) * (point * bright * beat + halo * 0.55);
}

// Stars at several depths under the table, seen past its top as through a window
vec3 voidUnder(vec3 at) {
    vec3 ray = normalize(at - WarEye);
    vec2 slide = ray.xz / max(0.12, -ray.y);
    vec2 deep = at.xz + slide * 0.6;
    vec3 color = VOID_COLOR + VOID_HAZE * pow(noise(deep * 1.3 + 7.0), 2.0);
    // What is poured to draw a world near gathers under the stars, from wisps to a slow swell
    float drift = noise(deep * 2.1 + vec2(WarSeconds * 0.05, 3.0)) * 0.6 + noise(deep * 4.7 - vec2(WarSeconds * 0.08, 0.0)) * 0.4;
    color += WarCallColour * smoothstep(0.80 - 0.62 * WarCallPoured, 1.05, drift) * min(1.0, WarCallPoured * 6.0) * CALL_GLOW;
    for (int layer = 0; layer < VOID_LAYERS; layer++) {
        float depth = 0.12 + 0.35 * float(layer);
        float grid = 84.0 + 22.0 * float(layer);
        vec2 spot = (at.xz + slide * depth) * grid;
        float star = hash(vec3(floor(spot), 3.0 + float(layer)));
        float seen = 1.0 - smoothstep(0.7, 2.0, max(fwidth(spot.x), fwidth(spot.y)));
        float twinkle = 0.7 + 0.3 * sin(WarSeconds * (0.6 + star * 60.0 - 59.0) + star * 900.0);
        color += STARS * step(0.992, star) * twinkle * seen * (0.75 - 0.16 * float(layer));
    }
    return color;
}

ivec2 clampedTo(ivec2 cell) {
    return clamp(cell, ivec2(0), textureSize(Cells, 0) - 1);
}

int ownerAt(ivec2 cell) {
    return int(texelFetch(Cells, clampedTo(cell), 0).r * 255.0 + 0.5) - 1;
}

float heldAt(ivec2 cell, float past) {
    int owner = ownerAt(cell);
    return owner < 0 ? past : WarFields[owner].y;
}

vec3 hex(int rgb) {
    return vec3(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255) / 255.0;
}

// How far past the ragged edge of the morning a cell lies, in cells, below 0 where none falls on it
float dawnAt(vec2 cell) {
    float ragged = (noise(cell / 3.4 + 17.0) - 0.5) * 6.5 + (hash(vec3(cell, 9.0)) - 0.5) * 1.8;
    return WarMorning.z - distance(cell + 0.5, WarMorning.xy) + ragged;
}

// How warned a cell on the landing's edge or just inside it is, thinning raggedly inward
float alarmAt(ivec2 cell, int owner, float speck) {
    int landing = ownerAt(ivec2(WarLandingCell));
    int nearest = ALARM_WIDE + 1;
    for (int side = 0; side < 4; side++)
        for (int off = 1; off <= (owner == landing ? ALARM_WIDE : 1); off++) {
            int other = ownerAt(cell + off * (side == 0 ? ivec2(1, 0) : side == 1 ? ivec2(-1, 0) : side == 2 ? ivec2(0, 1) : ivec2(0, -1)));
            if ((other == landing) != (owner == landing)) nearest = min(nearest, off);
        }
    if (owner != landing) return nearest == 1 ? step(0.55, speck) : 0.0;
    return nearest == 1 ? 1.0 : nearest == 2 ? step(0.30, speck) : nearest == 3 ? step(0.78, speck) : 0.0;
}

// Whether a cell lies along the crack between two territories and has opened
bool cracked(ivec2 cell, int owner) {
    if (hash(vec3(vec2(cell), 7.0)) >= WarHaul.z * SEAMS_SHOW) return false;
    int east = ownerAt(cell + ivec2(1, 0));
    int south = ownerAt(cell + ivec2(0, 1));
    return east >= 0 && east != owner || south >= 0 && south != owner;
}

vec3 seamAt(vec3 inside) {
    float which = hash(floor(inside) + 90.0);
    return (which < 0.4 ? SEAM[0] : which < 0.8 ? SEAM[1] : SEAM[2]) * (0.90 + 0.10 * sin(WarSeconds * 1.7 + which * 40.0));
}

float rentAt(vec4 own) {
    return (own.b - 0.5) * RENT_RANGE;
}

vec3 burnt(vec3 color, uint stuff, vec3 at, float speck, float live, float scar, inout float lit) {
    if (stuff == WATER || stuff == LAVA)
        return color;
    float flicker = hash(vec3(floor(at.xz), floor(at.y) + floor(WarSeconds * 6.0 + speck * 7.0) * 17.0));
    if (stuff == LEAF) {
        vec3 fire = flicker < 0.4 ? hex(0xFF8A2A) : flicker < 0.62 ? hex(0xFFC95A) : hex(0xD8481C);
        float burns = step(speck, live * 0.9);
        lit = burns;
        return mix(mix(color, hex(0x1E1512), scar), fire, burns);
    }
    if (stuff == BUILT || stuff == WINDOW) {
        color = mix(color, hex(0x2A1E1A), (0.5 + 0.35 * speck) * scar);
        lit = step(0.84, speck) * live * step(0.25, flicker);
        return mix(color, hex(0xE8602A), lit);
    }
    color = mix(color, hex(0x241814), (0.62 + 0.25 * speck) * scar);
    lit = step(0.93, speck) * live * (0.45 + 0.55 * flicker);
    return mix(color, speck > 0.975 ? hex(0xFFB347) : hex(0xD2521E), lit);
}

vec3 frozen(vec3 color, uint stuff, float speck) {
    if (stuff == WATER) return mix(hex(0x9CCBEE), hex(0xC4E0F5), speck * 0.6);
    if (stuff == LEAF) return mix(hex(0xC2DDF4), hex(0xEFF8FF), speck * 0.7);
    vec3 rime = mix(hex(0x9FC8EC), hex(0xEAF6FF), speck);
    return mix(color, rime, stuff == BUILT || stuff == WINDOW ? 0.55 : 0.86);
}

vec3 bled(vec3 color, uint stuff, vec2 cell, float speck, float live, float scar) {
    if (stuff == WATER) return mix(color, hex(0x5A0F1C) * (0.8 + 0.4 * speck), max(live, 0.35 * scar));
    if (stuff == WINDOW) return mix(color, hex(0x1C1014), live);
    float grey = dot(color, vec3(0.3, 0.55, 0.15));
    color = mix(color, mix(vec3(grey), hex(0x4A3034), 0.42), live);
    float pooled = noise(cell / 2.6 + 41.0) * 0.7 + noise(cell / 1.1 + 9.0) * 0.3;
    float stained = smoothstep(0.52, 0.56, pooled) * max(live, 0.45 * scar) * (stuff == LEAF || stuff == BUILT ? 0.45 : 0.85);
    return mix(color, speck < 0.4 ? hex(0x3A0912) : speck < 0.85 ? hex(0x641020) : hex(0xA01A2C), stained);
}

void main() {
#ifdef VOID_FLOOR
    if (hash(floor(tablePos * 64.0)) > WarPresence * 4.0) discard;
    fragColor = vec4(voidUnder(tablePos) * (1.0 - darkAt(tablePos)) + goldUnder(tablePos), 1.0);
    return;
#endif
    if (there < 0.02) discard;
    uint face = kind & 7u;
    uint stuff = kind >> 3;
    vec3 inside = cellPos - NORMALS[face] * 0.5;
    ivec2 cell = ivec2(floor(inside.xz));
    vec3 color = vertexColor.rgb;
    float light = vertexColor.a;

    if (stuff == PORTAL) {
        float band = noise(vec2(inside.x + inside.z, inside.y * 1.4 - WarSeconds * 1.6));
        fragColor = vec4(mix(color * 0.72, vec3(0.80, 1.0, 0.95), pow(band, 2.0) * 0.8), 1.0);
        return;
    }

    vec4 own = texelFetch(Cells, clampedTo(cell), 0);
    int owner = max(0, int(own.r * 255.0 + 0.5) - 1);
    vec4 field = WarFields[owner];
    float held = field.y;
    float speck = hash(floor(inside));
    if (WarHaul.z > 0.0 && stuff <= WATER && cracked(cell, owner)) {
        fragColor = vec4(seamAt(inside), 1.0);
        return;
    }
#ifdef ROOTS
    fragColor = vec4(color * light * DAYLIGHT, 1.0);
    return;
#endif
    vec4 rite = WarRites[owner];
    int poured = int(rite.x + 0.5);
    float covers = poured == FIERY ? rite.y : rite.y * rite.z;
    float under = poured > 0 && own.g < covers ? 1.0 : 0.0;
    // Once it has drawn back, only its scar is there
    float scar = rite.w * (poured > 0 && own.g < rite.y ? 1.0 : 0.0);

    if (stuff == STONE) {
        if (poured == SHROUD)
            color = mix(color, hex(0x0E081A), 0.92 * under);
        else if (poured == STILLNESS)
            color = mix(color, hex(0x9FC8EC), 0.4 * under);
        fragColor = vec4(color * light * DAYLIGHT, 1.0);
        return;
    }

    float lies = WarMorning.w > 0.0 ? dawnAt(vec2(cell)) : -1.0;
    float dawn = smoothstep(0.0, 1.4, lies) * WarMorning.w;
    float past = field.x * 1.02 - own.g;
    float dark = held > 0.01 && past > 0.0 ? smoothstep(0.0, 0.25, held) * (1.0 - dawn) : 0.0;

    if (stuff == WATER && !(poured == STILLNESS && under > 0.0)) {
        float swell = hash(vec3(vec2(cell), floor(WarSeconds * 0.7 + speck)));
        color *= 0.93 + 0.17 * swell;
    }
    if (stuff == LAVA) {
        float swell = noise(vec2(cell) * 0.35 + WarSeconds * 0.12);
        color = mix(vec3(0.55, 0.12, 0.05), vec3(1.0, 0.62, 0.20), swell);
    }
    if (stuff == WINDOW && held > 0.5 && dawn < 0.5) {
        color = vec3(0.10, 0.07, 0.14);
        light = 0.8;
    }

    float grey = UNSEEN_GREY * (1.0 - max(max(held, field.z), dawn));
    color = mix(color, UNSEEN * (0.45 + 0.75 * dot(color, vec3(0.3, 0.55, 0.15))), grey);
    color = mix(color, HELD * (0.35 + dot(color, vec3(0.4))), HELD_TINT * held * (1.0 - dawn));

    bool top = face == 1u;
    float front = 0.0;
    float border = 0.0;
    float edge = 0.0;
    // Trees standing on the edge of the lit territory are lit with it, or a wood would break its outline
    if (stuff <= LAVA || stuff == LEAF) {
        for (int side = 0; side < 4; side++) {
            ivec2 beside = cell + (side == 0 ? ivec2(1, 0) : side == 1 ? ivec2(-1, 0) : side == 2 ? ivec2(0, 1) : ivec2(0, -1));
            int other = ownerAt(beside);
            edge = max(edge, float(other != owner));
            if (other >= 0 && other != owner && stuff != LEAF) {
                border = 1.0;
                front = max(front, held * (1.0 - WarFields[other].y));
            }
        }
    }
    color *= mix(1.0, BORDER, border * (1.0 - dark));

    if (dark > 0.0) {
        float body = stuff == BUILT || stuff == LEAF || stuff == WINDOW ? 0.55 : 0.0;
        vec3 steeped = mix(STEEPED_LOW, STEEPED_TOP, clamp(speck * 0.7 + body, 0.0, 1.0));
        light = mix(light, 0.45 + 0.55 * light, 0.5);
        color = mix(color, steeped, dark);
        vec3 grid = floor(cellPos * STAR_GRID + 0.01 * NORMALS[face]);
        float star = hash(grid);
        float fine = 1.0 - smoothstep(0.35, 0.9, max(length(dFdx(cellPos)), length(dFdy(cellPos))) * STAR_GRID * 0.5);
        color += STARS * step(STAR_ODDS, star) * dark * fine * (0.55 + 0.45 * sin(WarSeconds * (0.5 + star) + star * 800.0));
        color += CREEP_GLOW * dark * (1.0 - smoothstep(0.0, CREEP, past)) * (1.0 - smoothstep(0.95, 1.0, field.x));
    }

    if (dawn > 0.0) {
        light = mix(light, 0.34 + 0.72 * light, 0.6 * dawn);
        color = mix(color, color * MORNING + MORNING_LOW, dawn);
        float rim = step(0.0, lies) * (1.0 - smoothstep(0.4, 2.2, lies)) * (top ? 1.0 : 0.5);
        color = mix(color, MORNING_RIM, rim * WarMorning.w * (0.25 + 0.6 * step(0.4, speck)));
    }

    float glows = 0.0;
    if (poured == FIERY && scar > 0.0)
        color = burnt(color, stuff, inside, speck, rite.z, scar, glows);
    else if (poured == STILLNESS) {
        color = mix(color, frozen(color, stuff, speck), under);
        color = mix(color, hex(0xDCEDFA), (1.0 - under) * scar * step(0.86, speck) * 0.6);
        light = mix(light, 0.25 + 0.80 * light, under);
    }
    else if (poured == SUFFERING)
        color = bled(color, stuff, vec2(cell), speck, under, scar);
    else if (poured == OFFERING)
        color = mix(color, hex(0xC99A3E), (0.10 + 0.14 * speck) * under);
    else if (poured == SHROUD) {
        color = mix(color, hex(0x140C22), 0.85 * under);
        color = mix(color, hex(0x3A2A50), (1.0 - under) * scar * 0.34 * speck);
    }

    float gaping = poured == CONTRAVOID ? covers : 0.0;
    float depth = rentAt(own) - (1.0 - gaping) * RENT_DEPTH;
    if (poured == CONTRAVOID && scar > 0.0) {
        float seam = smoothstep(-5.0, -0.5, rentAt(own)) * (0.45 + 0.55 * speck);
        color = mix(color, hex(0x2A2036), seam * 0.75 * scar);
        if (gaping > 0.0 && depth > -LIP) {
            color = speck < 0.5 ? hex(0xF6F0FF) : hex(0xC9B4F4);
            glows = 1.0;
        }
    }

    vec3 shown = color * mix(light * DAYLIGHT, 1.0, glows);
    if (poured > 0 && rite.y < 1.0 && under > 0.0)
        shown = mix(shown, RITES[poured - 1], 0.75 * (1.0 - smoothstep(0.0, POURED_EDGE, covers - own.g)));

    vec4 thread = texelFetch(Chain, clampedTo(cell), 0);
    if (top && thread.g > 0.5 && dawn < 0.5) {
        float along = thread.r * 255.0 + thread.b * 255.0 * 256.0;
        float wave = fract((along - WarSeconds * CHAIN_SPEED) / CHAIN_EVERY);
        shown = mix(shown, CHAIN, 0.55) + CHAIN_PULSE * smoothstep(0.80, 1.0, wave) * 0.9;
    }
    front *= 1.0 - dawn;
    if (front > 0.0) {
        float beat = 0.80 + 0.20 * sin(WarSeconds * 2.2 + float(cell.x + cell.y) * 0.55);
        shown = mix(shown, FRONT * beat, front * (top ? 0.92 : 0.55));
    }
    if (WarStorm > 0.0 && stuff != LEAF) {
        float beat = 0.72 + 0.28 * sin(WarSeconds * 4.4 + float(cell.x - cell.y) * 0.18);
        shown = mix(shown, mix(ALARM_LOW, ALARM, beat), alarmAt(cell, owner, speck) * WarStorm * (top ? 0.95 : 0.7));
    }
    if (stuff == WINDOW && held <= 0.5)
        shown *= 1.0 - 0.5 * grey;
    float lit = litAt(owner);
    shown = mix(shown * (1.0 + LIT_GAIN * lit) + LIT_GLOW * lit * (1.0 + dark), WarEdge.rgb, edge * lit * (top ? 0.9 : 0.6));
    if (gaping > 0.0 && depth > 0.0 && stuff != PORTAL) discard;
    fragColor = vec4(shown, 1.0);
}
