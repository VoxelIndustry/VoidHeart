#version 330
#extension GL_ARB_separate_shader_objects : require

// The channels cut into Chthonian and Firmament armour: the void held inside the plates, a violet dark with stars at several depths held to the
// screen, as the tide's is, so it reads as a hole rather than paint. Firmament's power lines are fine gold wire laid in them, much thinner than a
// pixel of the armour, threading from each line pixel to the next and swelling into a boss over the heart. The wire is lit by no world light: a
// bright pale crown over darker gold flanks, a sheen that moves as the eye does, a band of shine sliding across it now and then, and a pulse
// leaving the heart every few seconds and running out to the hands and feet.
//
// Sampler0 is the piece's channel map, on the armour's own layout: alpha marks a channel, green a power line in it (full at the heart's boss), red how
// far along the lines from the heart it lies, 0 at the heart and 1 at the toes, and blue where off the pixel's centre the wire runs, two bits an
// axis, 1 back half a texel and 2 on, so a line in a channel two pixels wide runs down its middle. DissolveMaskSampler is the end portal's stars.

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>

uniform sampler2D Sampler0;
uniform sampler2D DissolveMaskSampler;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 6) in vec2 texCoord0;
layout(location = 7) in vec4 screenPos;
layout(location = 8) in vec3 viewPos;
layout(location = 9) in vec3 faceNormal;

layout(location = 0) out vec4 fragColor;

const vec3  DEEP        = vec3(0.020, 0.011, 0.034);
// The nearest layer's stars and the farthest's: pale lilac near, a dim violet deep
const vec3  NEAR_STARS  = vec3(0.50, 0.38, 0.70);
const vec3  FAR_STARS   = vec3(0.12, 0.06, 0.22);
const int   LAYERS      = 6;
// How many times the nearest and farthest layers repeat up the screen
const float NEAR_SCALE  = 2.0;
const float FAR_SCALE   = 6.0;
// How far each layer drifts per day of game time, the deeper the slower, and the golden angle turning each from the last
const float DRIFT       = 1.4;
const float TURN        = 2.39996;
const float STAR_GAIN   = 2.6;

// The wire's half width and the heart's boss's radius, in pixels of the armour, and the groove ringing the boss
const float WIRE_HALF   = 0.17;
const float BOSS_RADIUS = 0.72;
const float GROOVE_AT   = 0.62;
const float GROOVE_HALF = 0.07;
// Gold across the wire, from its crown out to its flanks and the dark line where it meets the void
const vec3  GOLD_CROWN  = vec3(1.000, 0.955, 0.760);
const vec3  GOLD_BODY   = vec3(0.930, 0.720, 0.250);
const vec3  GOLD_FLANK  = vec3(0.560, 0.360, 0.090);
const vec3  GOLD_EDGE   = vec3(0.220, 0.120, 0.030);
// How bright the wire sits at rest, and the sheen: a light from above the eye's shoulder, how tight its highlight is and how much it adds
const float REST        = 0.82;
const vec3  SHEEN_FROM  = vec3(0.35, 0.85, 0.40);
const float SHEEN_TIGHT = 10.0;
const float SHEEN_GAIN  = 0.45;
// A band of shine sliding across the gold, slanted over the armour's layout: how often it passes in ticks, how far it travels in pixels of the map
// in that time, its slant, how sharp it is and how bright
const float SHINE_EVERY = 90.0;
const float SHINE_SPAN  = 90.0;
const vec2  SHINE_SLANT = vec2(0.80, 0.60);
const float SHINE_SHARP = 0.9;
const float SHINE_GAIN  = 0.8;
// The pulse: every PERIOD ticks it leaves the heart and reaches the toes TRAVEL ticks on. 24000 is a whole number of periods, so the daily wrap of
// GameTime never jumps. How far ahead of its crest it brightens and how far behind it fades, so its front is sharp and its wake long
const vec3  PULSE_HEAT  = vec3(1.000, 0.985, 0.900);
const float PERIOD      = 60.0;
const float TRAVEL      = 20.0;
const float PULSE_GAIN  = 0.55;
const float LEAD        = 0.06;
const float WAKE        = 0.22;

ivec2 mapSize;
// The 5x5 cells round the fragment's own: every wire segment that can reach it runs from a line pixel in the 3x3 round it to a neighbour of that one
vec4 near[25];

vec4 cell(ivec2 at) {
    if (at.x < 0 || at.y < 0 || at.x >= mapSize.x || at.y >= mapSize.y) {
        return vec4(0.0);
    }
    return texelFetch(Sampler0, at, 0);
}

vec4 nearCell(ivec2 d) {
    return near[(d.y + 2) * 5 + d.x + 2];
}

bool isLine(ivec2 d) {
    vec4 c = nearCell(d);
    return c.a > 0.5 && c.g > 0.0;
}

bool isBoss(ivec2 d) {
    vec4 c = nearCell(d);
    return c.a > 0.5 && c.g > 0.99;
}

// Where the wire runs through the line pixel d cells from the fragment's own, from the centre of the fragment's pixel
vec2 centreOf(ivec2 d) {
    int b = int(nearCell(d).b * 255.0 + 0.5);
    int x = b & 3;
    int y = (b >> 2) & 3;
    return vec2(d) + vec2(x == 1 ? -0.5 : (x == 2 ? 0.5 : 0.0), y == 1 ? -0.5 : (y == 2 ? 0.5 : 0.0));
}

// Whether the line pixel s joins its neighbour s + step: a corner neighbour only where no side neighbour already turns the corner, and the boss's
// pixels not to one another
bool joins(ivec2 s, ivec2 step) {
    ivec2 n = s + step;
    if (!isLine(n) || (isBoss(s) && isBoss(n))) {
        return false;
    }
    return step.x == 0 || step.y == 0 || !(isLine(s + ivec2(step.x, 0)) || isLine(s + ivec2(0, step.y)));
}

// Distance from p to the segment from a to b, and in t how far along it the nearest point lies
float segment(vec2 p, vec2 a, vec2 b, out float t) {
    vec2 ab = b - a;
    t = clamp(dot(p - a, ab) / max(dot(ab, ab), 1e-6), 0.0, 1.0);
    return length(p - a - ab * t);
}

vec3 voidAt() {
    vec2 screen = screenPos.xy / screenPos.w;
    screen.x *= ScreenSize.x / max(ScreenSize.y, 1.0);
    vec3 color = DEEP;
    for (int i = 0; i < LAYERS; i++) {
        float depth = float(i) / float(LAYERS - 1);
        float angle = float(i) * TURN;
        mat2 turn = mat2(cos(angle), -sin(angle), sin(angle), cos(angle));
        vec2 shift = vec2(float(i) * 0.371, float(i) * 0.713 + GameTime * DRIFT * (1.0 - 0.7 * depth));
        vec2 uv = turn * (screen * mix(NEAR_SCALE, FAR_SCALE, depth)) + shift;
        color += texture(DissolveMaskSampler, uv).rgb * mix(NEAR_STARS, FAR_STARS, depth) * STAR_GAIN / float(LAYERS);
    }
    return color;
}

// Gold across the wire, its crown at 0 and its edge at 1
vec3 goldAcross(float across) {
    vec3 gold = mix(GOLD_CROWN, GOLD_BODY, smoothstep(0.0, 0.45, across));
    gold = mix(gold, GOLD_FLANK, smoothstep(0.45, 0.85, across));
    return mix(gold, GOLD_EDGE, smoothstep(0.85, 1.0, across));
}

void main() {
    // The pixel is found once and fetched, so what it holds and where in it the fragment lies always agree, even on its edges. How far a screen
    // pixel spans of the map is taken before anything is discarded, since derivatives after a discard are undefined and once gave the wire's crown
    // across whole rows of the screen
    mapSize = textureSize(Sampler0, 0);
    vec2 at = texCoord0 * vec2(mapSize);
    float blur = clamp(length(fwidth(at)) * 0.7, 0.02, 0.5);
    ivec2 here = ivec2(floor(at));
    vec4 data = cell(here);
    if (data.a < 0.5) {
        discard;
    }

    vec3 color = voidAt();
    vec2 p = fract(at) - 0.5;
    float wire = 10.0;
    float phase = 0.0;
    float bossR = 10.0;

    bool lined = false;
    for (int dy = -1; dy <= 1; dy++) {
        for (int dx = -1; dx <= 1; dx++) {
            near[(dy + 2) * 5 + dx + 2] = cell(here + ivec2(dx, dy));
            lined = lined || isLine(ivec2(dx, dy));
        }
    }
    if (lined) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                if (abs(dx) == 2 || abs(dy) == 2) {
                    near[(dy + 2) * 5 + dx + 2] = cell(here + ivec2(dx, dy));
                }
            }
        }
        // Each line pixel round this one threads its wire to the line pixels it joins; one joined once runs on through its own pixel's far
        // edge, so a line meets its face's edge rather than stopping short of it, and one joined to none is a dot
        for (int sy = -1; sy <= 1; sy++) {
            for (int sx = -1; sx <= 1; sx++) {
                ivec2 s = ivec2(sx, sy);
                if (!isLine(s)) {
                    continue;
                }
                vec2 from = centreOf(s);
                float fromPhase = nearCell(s).r;
                bool boss = isBoss(s);
                if (boss) {
                    bossR = min(bossR, length(p - from));
                }
                int count = 0;
                vec2 only = vec2(0.0);
                for (int ny = -1; ny <= 1; ny++) {
                    for (int nx = -1; nx <= 1; nx++) {
                        ivec2 step = ivec2(nx, ny);
                        if ((nx == 0 && ny == 0) || !joins(s, step)) {
                            continue;
                        }
                        vec2 to = centreOf(s + step);
                        float t;
                        float w = segment(p, from, to, t);
                        if (w < wire) {
                            wire = w;
                            phase = mix(fromPhase, nearCell(s + step).r, t);
                        }
                        count++;
                        only = to;
                    }
                }
                if (!boss && count <= 1) {
                    float t;
                    float w = count == 1 ? segment(p, from - (only - from) * 0.5, from, t) : length(p - from);
                    if (w < wire) {
                        wire = w;
                        phase = fromPhase;
                    }
                }
            }
        }
    }
    float halfWidth = max(WIRE_HALF, blur * 0.75);
    float across = wire / halfWidth;
    float cover = 1.0 - smoothstep(halfWidth - blur, halfWidth + blur, wire);

    // Over the heart, a domed boss centred where its four pixels meet, ringed by a groove
    if (bossR < 10.0) {
        float dome = bossR / BOSS_RADIUS;
        float bossCover = 1.0 - smoothstep(BOSS_RADIUS - blur, BOSS_RADIUS + blur, bossR);
        if (bossCover > cover || dome < across) {
            across = dome;
            cover = max(cover, bossCover);
            phase = 0.0;
        }
        float groove = 1.0 - smoothstep(GROOVE_HALF - blur, GROOVE_HALF + blur, abs(dome - GROOVE_AT));
        across = mix(across, 0.95, groove * step(dome, 1.0));
    }

    if (cover > 0.0) {
        vec3 gold = goldAcross(clamp(across, 0.0, 1.0));

        vec3 eye = normalize(-viewPos);
        vec3 mirror = reflect(-eye, normalize(faceNormal));
        float sheen = pow(max(dot(mirror, normalize(SHEEN_FROM)), 0.0), SHEEN_TIGHT);

        float ticks = GameTime * 24000.0;
        float along = dot(at, SHINE_SLANT) - fract(ticks / SHINE_EVERY) * SHINE_SPAN;
        float glint = exp(-(along * along) / (SHINE_SHARP * SHINE_SHARP));
        float front = fract(ticks / PERIOD) * PERIOD / TRAVEL;
        float d = phase - front;
        float width = d < 0.0 ? WAKE : LEAD;
        float pulse = exp(-(d * d) / (width * width));

        float crown = 1.0 - smoothstep(0.0, 0.6, across);
        gold *= REST + SHEEN_GAIN * sheen;
        gold += GOLD_CROWN * crown * (sheen * SHEEN_GAIN + glint * SHINE_GAIN);
        gold = mix(gold, PULSE_HEAT, pulse * PULSE_GAIN * (0.4 + 0.6 * crown));
        color = mix(color, gold, cover);
    }
    fragColor = apply_fog(vec4(color, 1.0), sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd,
                          FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
