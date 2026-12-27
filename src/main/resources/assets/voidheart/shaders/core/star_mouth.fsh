#version 330
#extension GL_ARB_separate_shader_objects : require

// A nursery's mouth, empty, over a seed or over a star. It is flat; this traces each pixel's view ray under it, so what it shows shifts with the eye as a room
// would: the lip of the hole, a dark full of small stars going down for ever, and the star hung a little under the glass.
//
// The star is a ball of whole pixels, sixteen to a block, stepped through one by one, so it has a stepped edge and pixels of its own from every side.
// Its corona, arcs, halo and ring lie on a grid of the same pixels facing the eye through its middle.
// Its heat is its colours, its weight its size, with a haze round a swollen one and the dark bent round a dense one, and its voice its surface.
// A seed is a dark bead of the same pixels, warming to a coal and cracking open from several places at once, the kindling beam falling on it.
// What it is comes unpacked from star_mouth.vsh.
//
// TORN, it is the hole a Furious Sun Mouth opens in the air instead: ragged and lit along its edge, standing any way round and seen from both sides, the
// star hung far beyond it whichever side it is looked into from, and its fire coming up from it. Which way the hole stands is worked out from how place and
// mouth space change from pixel to pixel.
//
// Mouth space, in blocks from the middle of the glass: x east, y up, z south.

#include <minecraft:globals.glsl>
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec2 mouthPos;
layout(location = 3) in vec3 viewPos;
layout(location = 4) flat in vec4 traits;
layout(location = 5) flat in vec4 stainA;
layout(location = 6) flat in vec4 stainB;
layout(location = 7) flat in vec3 body;
// Whether it is a seed, how far it is kindled, how white it burns, and whether it hangs where a seed does
layout(location = 8) flat in vec4 kindling;
// Of the beam under the glass, where it starts and ends, as shares of its way, and how many pixels wide its core is
layout(location = 9) flat in vec3 beam;

layout(location = 0) out vec4 fragColor;

const float PIXELS = 16.0;
const float TAU    = 6.2831853;
const float DAY    = 24000.0;

// How far under the glass the star's top hangs
const float GAP  = 0.7;
// How much further down the middle of a seed hangs, where a new star's will
const float HUNG = 1.0;

// The hole's lip
const float HOLE      = 2.5;
const float LIP       = 0.6;
const vec3  LIP_STONE = vec3(0.115, 0.105, 0.145);
const float LIP_DIM   = 0.35;
const float LIP_LIT   = 1.10;

// The dark, and its stars: layers of them, how deep the first and how far apart, the share of cells holding one and how fast they fade
const vec3  DEEP        = vec3(0.012, 0.008, 0.026);
const vec3  WISP        = vec3(0.050, 0.022, 0.090);
const int   STAR_LAYERS = 6;
const float STAR_FROM   = 5.0;
const float STAR_STEP   = 4.5;
const float STAR_CELL   = 1.1;
const float STAR_SHARE  = 0.16;
const float STAR_FADE   = 0.022;
const vec3  STAR_PALE   = vec3(0.780, 0.760, 1.000);

// Its colours, from its darkest to its brightest, cold, middling and hot
const vec3 COLD[4] = vec3[4](vec3(0.120, 0.012, 0.020), vec3(0.420, 0.045, 0.030), vec3(0.760, 0.160, 0.050), vec3(1.000, 0.440, 0.180));
const vec3 EVEN[4] = vec3[4](vec3(0.520, 0.150, 0.020), vec3(0.920, 0.450, 0.070), vec3(1.000, 0.780, 0.280), vec3(1.000, 0.970, 0.760));
const vec3 HOT[4]  = vec3[4](vec3(0.080, 0.180, 0.680), vec3(0.240, 0.520, 0.980), vec3(0.620, 0.860, 1.000), vec3(0.960, 0.990, 1.000));
const float SHADES = 7.0;

// How many times a day it turns and its surface churns, which must be whole so nothing jumps as the day does
const float TURNS       = 9.0;
const float CHURN_SLOW  = 7.0;
const float CHURN_FAST  = 23.0;

const float CORONA       = 0.75;
const float CORONA_STEPS = 14.0;
// A seed: its husk, what it warms to, and the places its cracks spread from
const vec3  HUSK        = vec3(0.105, 0.088, 0.140);
const vec3  COAL        = vec3(0.400, 0.060, 0.025);
const int   CRACK_ROOTS = 5;
const vec3  WHITE       = vec3(1.000, 0.985, 0.930);

// The beam: how far it goes under the glass and how fast it runs, as NurseryFxRender has them, and its colours
const float BEAM_UNDER = 1.5;
const float BEAM_PACE  = 2.0;
const vec3  AMBER[4]   = vec3[4](vec3(0.878, 0.478, 0.118), vec3(0.965, 0.659, 0.227), vec3(1.000, 0.851, 0.502), vec3(1.000, 0.957, 0.800));
const vec3  VIOLET[2]  = vec3[2](vec3(0.549, 0.298, 0.941), vec3(0.784, 0.627, 1.000));

const float ARC_LIFE     = 200.0;
const int   ARCS         = 5;

// Torn in the air: how far beyond the hole the star's top hangs and how far it leans after the eye, the widest a hole is told of, how ragged it is, and how
// wide the fire is where it leaves the star and where it comes through
const float TORN_GAP    = 7.0;
const float TORN_LEAN   = 0.72;
const float TORN_WIDEST = 1.25;
const float TORN_LOBES  = 0.42;
const float TORN_TEETH  = 0.26;
const float TORN_SLIT   = 0.35;
const float FIRE_ROOT   = 0.55;
const float FIRE_MOUTH  = 0.62;
const float FIRE_PACE   = 0.9;

float hash(vec3 p) {
    return fract(sin(dot(p, vec3(127.1, 311.7, 74.7))) * 43758.5453);
}

float noise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x), mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x), mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

// Going round a circle however many times a day, so it comes back to where it was as the day turns over
vec3 drift(float ticks, float rounds, float reach) {
    float at = ticks / DAY * rounds * TAU;
    return vec3(cos(at), sin(at), sin(at + 1.0)) * reach;
}

vec3 shade(float value, float heat) {
    float at = clamp(value, 0.0, 1.0) * 3.0;
    int low = int(min(floor(at), 2.0));
    vec3 even = mix(EVEN[low], EVEN[low + 1], at - float(low));
    vec3 far = heat > 0.0 ? mix(HOT[low], HOT[low + 1], at - float(low)) : mix(COLD[low], COLD[low + 1], at - float(low));
    return mix(even, far, smoothstep(0.0, 1.0, abs(heat)));
}

// The first of the ball's pixels a ray meets
bool ball(vec3 from, vec3 rd, float radius, out vec3 cell) {
    float along = dot(from, rd);
    float reach = radius + 2.0 / PIXELS;
    float inside = along * along - dot(from, from) + reach * reach;
    if (inside < 0.0)
        return false;
    float near = max(-along - sqrt(inside), 0.0);
    vec3 at = (from + rd * (near + 1e-4)) * PIXELS;
    cell = floor(at);
    vec3 way = sign(rd);
    vec3 each = 1.0 / max(abs(rd), vec3(1e-5));
    vec3 next = (way * (cell - at) + way * 0.5 + 0.5) * each;
    float solid = radius * PIXELS;
    float gone = (sqrt(inside) - along - near) * PIXELS;
    for (int i = 0; i < 96; i++) {
        vec3 middle = cell + 0.5;
        if (dot(middle, middle) < solid * solid)
            return true;
        vec3 pick = step(next, min(next.yzx, next.zxy));
        if (min(next.x, min(next.y, next.z)) > gone)
            return false;
        // Two ways alike are taken one at a time
        pick = pick.x > 0.0 ? vec3(1, 0, 0) : pick.y > 0.0 ? vec3(0, 1, 0) : vec3(0, 0, 1);
        cell += pick * way;
        next += pick * each;
    }
    return false;
}

float stain(vec3 dir, vec4 sin_, float which) {
    float dark = 0.0;
    for (int i = 0; i < int(sin_.w) * 2; i++) {
        vec3 key = vec3(float(i) * 3.7, which * 11.0, body.z * 50.0);
        vec3 at = normalize(vec3(hash(key), hash(key + 5.0), hash(key + 9.0)) * 2.0 - 1.0);
        float wide = 0.20 + 0.16 * hash(key + 2.0) + 0.09 * (noise(dir * 9.0 + key) - 0.5);
        dark = max(dark, 1.0 - smoothstep(wide * 0.72, wide, distance(dir, at)));
    }
    return dark;
}

vec3 surface(vec3 cell, vec3 rd, float ticks) {
    vec3 out_ = normalize(cell + 0.5);
    float turn = ticks / DAY * TURNS * TAU;
    // About an axis leaning a little south of up
    vec3 dir = vec3(out_.x, out_.y * 0.94 + out_.z * 0.34, out_.z * 0.94 - out_.y * 0.34);
    dir.xz = mat2(cos(turn), -sin(turn), sin(turn), cos(turn)) * dir.xz;

    float rage = max(traits.z, 0.0);
    float calm = max(-traits.z, 0.0);
    vec3 at = dir + body.z * 17.0;
    float warp = noise(at * 2.2 + drift(ticks, CHURN_SLOW, 2.0));
    float grain = noise(at * 6.0 + drift(ticks, CHURN_FAST, 2.0) + warp * 2.0);
    float fine = hash(floor(dir * 19.0) + floor(ticks / 9.0) * 0.37);
    float plain = 0.30 + 0.32 * warp + 0.46 * grain + 0.10 * (fine - 0.5);

    // Raging it is torn by rents, bright along their lips
    float torn = abs(noise(at * 2.9 + drift(ticks, CHURN_FAST, 3.0) + grain * 0.7) - 0.5);
    float raging = mix(0.02, plain * 1.15 + 0.25 * (1.0 - smoothstep(0.07, 0.17, torn)), smoothstep(0.025, 0.075, torn));
    // Serene it lies in slow bands
    float serene = 0.66 + 0.24 * sin(dir.y * 13.0 + 1.6 * noise(at * 1.4 + drift(ticks, CHURN_SLOW, 1.0))) + 0.05 * (warp - 0.5);
    float value = mix(mix(plain, raging, rage), serene, calm);

    float facing = clamp(dot(out_, -rd), 0.0, 1.0);
    // Darker toward its edge, but for a swollen one's, which has to run into its haze
    value = value * 0.86 + mix(0.34 * facing - 0.14, 0.10, max(-traits.y, 0.0) * 0.8);
    // Spent it is a dark crust, embers showing in its cracks
    float bright = traits.w;
    float ember = 0.10 + 0.14 * grain + 0.62 * (1.0 - smoothstep(0.02, 0.07, torn));
    value = mix(ember, value, smoothstep(0.0, 0.75, bright));
    value = (floor(clamp(value, 0.0, 0.999) * SHADES) + 0.5) / SHADES;
    vec3 color = shade(value, traits.x) * mix(0.75, 1.0, bright);

    float a = stain(dir, stainA, 1.0);
    float b = stain(dir, stainB, 2.0);
    color = mix(color, stainA.rgb * (0.35 + 0.5 * value), step(0.35, a) * (a > 0.8 ? 0.95 : 0.6));
    color = mix(color, stainB.rgb * (0.35 + 0.5 * value), step(0.35, b) * (b > 0.8 ? 0.95 : 0.6));
    return color;
}

vec3 seedSurface(vec3 cell, vec3 rd, float ticks) {
    vec3 out_ = normalize(cell + 0.5);
    float turn = ticks / DAY * TURNS * 3.0 * TAU;
    vec3 dir = vec3(out_.x, out_.y * 0.94 + out_.z * 0.34, out_.z * 0.94 - out_.y * 0.34);
    dir.xz = mat2(cos(turn), -sin(turn), sin(turn), cos(turn)) * dir.xz;
    vec3 at = dir + body.z * 17.0;
    float kindled = kindling.y;
    float facing = clamp(dot(out_, -rd), 0.0, 1.0);

    float grain = hash(floor(dir * 5.0) + 3.0);
    vec3 color = HUSK * (0.45 + 0.35 * grain + 0.55 * facing);
    float stir = noise(at * 3.0 + drift(ticks, CHURN_FAST, 2.0));
    float warm = floor(smoothstep(0.02, 0.5, kindled) * (0.55 + 0.9 * stir) * 5.0 + 0.5) / 5.0;
    color = mix(color, COAL * (0.6 + 0.6 * facing), clamp(warm, 0.0, 1.0));

    // Cracks open from several places, each front uneven, until they have met all round
    float from = 9.0;
    for (int i = 0; i < CRACK_ROOTS; i++) {
        vec3 key = vec3(float(i) * 5.3, 2.0, body.z * 60.0);
        from = min(from, distance(dir, normalize(vec3(hash(key), hash(key + 4.0), hash(key + 8.0)) * 2.0 - 1.0)));
    }
    from += 0.35 * (noise(at * 4.0) - 0.5);
    float reach = smoothstep(0.18, 0.95, kindled) * 1.7 - 0.15;
    float torn = abs(noise(at * 2.7) - 0.5);
    float wide = mix(0.035, 0.11, kindled);
    if (from < reach && torn < wide) {
        float hot = 0.35 + 0.45 * kindled + 0.25 * step(torn, wide * 0.45) + 0.2 * (1.0 - smoothstep(0.0, 0.25, reach - from));
        color = shade((floor(clamp(hot, 0.0, 0.999) * SHADES) + 0.5) / SHADES, 0.0);
    }
    return color;
}

// What of the beam a ray meets before a distance: its amber core, or the violet wound round it, as the sheet over the glass has them
bool beamAt(vec3 ro, vec3 rd, float ticks, float before, out vec3 color) {
    if (beam.z < 1.0)
        return false;
    vec2 heights = -beam.yx * BEAM_UNDER;
    float slide = ticks * BEAM_PACE;
    // The nearest of both, as a far strand of the violet lies behind the core
    float nearest = before;
    bool met = false;
    for (int layer = 0; layer < 2; layer++) {
        float wide = (beam.z + (layer == 0 ? 4.0 : 0.0));
        float reach = wide / 2.0 / PIXELS;
        vec2 safe = vec2(abs(rd.x) < 1e-5 ? 1e-5 : rd.x, abs(rd.z) < 1e-5 ? 1e-5 : rd.z);
        vec2 a = (-reach - ro.xz) / safe, b = (reach - ro.xz) / safe;
        float near = max(min(a.x, b.x), min(a.y, b.y)), far = min(max(a.x, b.x), max(a.y, b.y));
        if (near > far)
            continue;
        for (int side = 0; side < 2; side++) {
            float t = side == 0 ? near : far;
            vec3 at = ro + rd * t;
            if (t < 0.0 || t > nearest || at.y < heights.x || at.y > heights.y)
                continue;
            vec2 px = at.xz * PIXELS;
            float row = floor(mod(-at.y * PIXELS + 9.0 - slide, 16.0));
            float half_ = wide / 2.0;
            float round = abs(px.y) > abs(px.x) ? (px.y < 0.0 ? px.x + half_ : 4.0 * half_ + half_ - px.x) : (px.x > 0.0 ? 2.0 * half_ + px.y + half_ : 6.0 * half_ + half_ - px.y);
            round = floor(clamp(round, 0.0, wide * 4.0 - 0.01));
            if (layer == 0) {
                float strand = mod(row + floor(round * 4.0 / wide), 8.0);
                if (strand >= 2.0)
                    continue;
                color = VIOLET[strand < 1.0 ? 1 : 0];
            } else {
                float n = hash(vec3(round, floor(row / 4.0), 7.0)) * 0.6 + hash(vec3(round, row, 8.0)) * 0.4;
                color = AMBER[n < 0.18 ? 0 : n < 0.45 ? 1 : n < 0.75 ? 2 : 3];
            }
            nearest = t;
            met = true;
            break;
        }
    }
    return met;
}

vec3 deep(vec3 ro, vec3 rd, float ticks) {
    vec3 color = DEEP;
    float down = max(-rd.y, 0.02);
    vec2 far = floor((ro.xz + rd.xz * (14.0 / down)) * 2.0) / 2.0;
    color += WISP * floor(smoothstep(0.45, 0.85, noise(vec3(far * 0.16, body.z * 9.0))) * 4.0) / 4.0 * exp(-0.5 / down * 0.4);
    for (int i = 0; i < STAR_LAYERS; i++) {
        float depth = STAR_FROM + STAR_STEP * float(i);
        float t = depth / down;
        vec2 at = ro.xz + rd.xz * t;
        float cell = STAR_CELL * (1.0 + float(i) * 0.35);
        vec2 home = floor(at / cell);
        vec3 key = vec3(home, float(i) * 17.0);
        if (hash(key) > STAR_SHARE)
            continue;
        vec2 middle = (home + 0.2 + 0.6 * vec2(hash(key + 3.1), hash(key + 7.7))) * cell;
        vec2 off = abs(at - middle);
        float size = (0.5 + 0.5 * floor(hash(key + 5.9) * 2.4)) / PIXELS * (1.0 + float(i) * 0.45);
        if (max(off.x, off.y) < size)
            color += STAR_PALE * (0.35 + 0.65 * hash(key + 9.0)) * (0.8 + 0.2 * sin(ticks * 0.05 + hash(key + 1.0) * TAU)) * exp(-t * STAR_FADE);
    }
    return color;
}

void main() {
    float ticks = GameTime * DAY;
    float radius = body.x;
    vec3 view = viewPos;
    float trembles = body.y;
#ifdef TORN
    // Place changes evenly with mouth space all over the sheet, so two pixels' differences give both its ways
    vec3 px = dFdx(viewPos), py = dFdy(viewPos);
    vec2 mx = dFdx(mouthPos), my = dFdy(mouthPos);
    float turned = mx.x * my.y - mx.y * my.x;
    vec3 east = (px * my.y - py * mx.y) / turned;
    vec3 south = (py * mx.x - px * my.x) / turned;
    float size = length(east);
    view = vec3(dot(viewPos, east) / (size * size), -abs(dot(viewPos, normalize(cross(east, south)))) / size, dot(viewPos, south) / (size * size));

    int stands = int(body.y * 255.0 + 0.5);
    float fire = float(stands & 15) / 15.0;
    float opened = float(stands >> 4) / 15.0;
    float hole = kindling.y * TORN_WIDEST;
    trembles = 0.35 * fire;
    // Its edge, on its own pixels: a slit at first, and at every size a few wide lobes and many short teeth
    vec2 on = (floor(mouthPos * PIXELS) + 0.5) / PIXELS;
    vec2 even = on / vec2(mix(TORN_SLIT, 1.0, opened), 1.0);
    float from = length(even);
    vec2 way = even / max(from, 1e-4);
    float ragged = 1.0 + TORN_LOBES * (noise(vec3(way * 1.7, body.z * 40.0) + drift(ticks, 160.0, 1.0)) - 0.5)
            + TORN_TEETH * (noise(vec3(way * 6.5, body.z * 40.0 + 9.0) + drift(ticks, 420.0, 1.2)) - 0.5);
    float within = (hole * ragged - from) * PIXELS;
    if (within < -1.0 || hole * PIXELS < 0.5)
        discard;
#endif
    vec3 rd = normalize(view);
    rd.y = min(rd.y, -1e-3);
    vec3 ro = vec3(mouthPos.x, 0.0, mouthPos.y);
    vec3 eye = ro - view;
#ifdef TORN
    // It would hang out of sight from anywhere but right before the hole if it didn't lean after the eye
    float down = TORN_GAP + radius;
    vec2 leans = -eye.xz / max(eye.y, 0.6) * down * TORN_LEAN;
    vec3 middle = vec3(leans * min(1.0, down * 1.2 / max(length(leans), 1e-3)), -down).xzy;
#else
    vec3 middle = vec3(0.0, -GAP - (kindling.w > 0.5 ? HUNG : radius), 0.0);
#endif

    float bright = traits.w;
    float dense = max(traits.y, 0.0);
    float swollen = max(-traits.y, 0.0);
    float rage = max(traits.z, 0.0);
    float calm = max(-traits.z, 0.0);
    float flicker = 1.0 - trembles * 0.35 * step(0.5, hash(vec3(floor(ticks / 2.0), 1.0, 2.0)));

    bool seed = kindling.x > 0.5;
    float white = clamp(kindling.z, 0.0, 1.0);
    // How brightly it shines on what is round it: nothing does through the beat between a seed and its star
    float gleam = (seed ? kindling.y * kindling.y * 0.55 : bright) + white * 0.7;
    gleam *= smoothstep(0.0, 0.12, radius);
    // The beam lights the lip and the dark a little too
    float lamp = seed && beam.z > 0.5 ? 0.18 * (beam.y - beam.x) : 0.0;

    vec3 cell;
    vec3 color;
    vec3 shaft;
    bool met = radius * PIXELS > 0.9 && ball(ro - middle, rd, radius, cell);
    if (beamAt(ro, rd, ticks, met ? dot((cell + 0.5) / PIXELS + middle - ro, rd) : 1e9, shaft)) {
        color = shaft;
    } else if (met) {
        color = (seed ? seedSurface(cell, rd, ticks) : surface(cell, rd, ticks)) * flicker;
        color = mix(color, WHITE, floor(white * 6.0 + 0.5) / 6.0);
    } else {
        // Where the ray passes the star, on a sheet through its middle that faces the eye, north upward
        vec3 toward = middle - eye;
        float away = length(toward);
        vec3 ahead = toward / away;
        vec3 right = normalize(cross(ahead, vec3(0.0, 0.0, -1.0)));
        vec3 up = cross(right, ahead);
        vec3 passes = eye + rd * (away / max(dot(rd, ahead), 0.05)) - middle;
        vec2 smoothAt = vec2(dot(passes, right), dot(passes, up));
        vec2 at = (floor(smoothAt * PIXELS) + 0.5) / PIXELS;
        float edge = max(radius, 0.03) / sqrt(max(1.0 - radius * radius / (away * away), 0.05));
        float off = length(at);
        float past = max(off - edge, 0.0) / edge;
        vec2 round = at / max(off, 1e-4);

        // A dense star draws the dark in round it
        vec3 inward = -(right * smoothAt.x + up * smoothAt.y) / max(length(smoothAt), 1e-4);
        vec3 bent = normalize(rd + inward * dense * 0.85 * edge * edge / max(dot(smoothAt, smoothAt), edge * edge));
        bent.y = min(bent.y, -0.02);
        color = deep(ro, bent, ticks);

#ifndef TORN
        float t = (-dot(ro.xz, rd.xz) + sqrt(max(dot(ro.xz, rd.xz) * dot(ro.xz, rd.xz) - dot(rd.xz, rd.xz) * (dot(ro.xz, ro.xz) - HOLE * HOLE), 0.0)))
                / max(dot(rd.xz, rd.xz), 1e-5);
        vec3 wall = ro + rd * t;
        if (dot(ro.xz, ro.xz) > HOLE * HOLE)
            wall.y = 0.0;
        if (wall.y > -LIP) {
            float row = floor(-wall.y * PIXELS);
            float grain = 0.8 + 0.4 * hash(vec3(floor(atan(wall.z, wall.x) * HOLE * PIXELS / 2.0), floor(row / 2.0), 3.0));
            float lit = 1.0 - row / (LIP * PIXELS);
            color = LIP_STONE * grain * lit * (LIP_DIM + shade(0.62, traits.x) * LIP_LIT * (gleam + lamp) * flicker);
        }

#endif

        // The corona, in flat steps whose edges wander
        float lobes = noise(vec3(round * 2.3, body.z * 7.0) + drift(ticks, CHURN_SLOW, 1.5)) * 0.6 + noise(vec3(round * 6.0, body.z * 3.0) + drift(ticks, CHURN_FAST, 1.5)) * 0.4;
        float reach = mix(mix(3.4, 6.5, dense), 2.3, swollen);
        float glow = exp(-past * reach * mix(1.35, 0.65, lobes)) * CORONA * mix(1.0, 0.75, calm);
        glow = floor(glow * CORONA_STEPS + 0.35) / CORONA_STEPS;
        color += shade(0.40 + 0.35 * glow + 0.25 * white, traits.x) * glow * gleam * flicker;

        // A swollen one has no clear edge
        float haze = floor(max(1.0 - past / (0.50 * swollen + 1e-3) * mix(1.25, 0.8, lobes), 0.0) * 4.0 + 0.6) / 4.0;
        color = mix(color, shade(0.45 + 0.25 * haze, traits.x) * mix(0.5, 1.0, bright), haze * 0.75 * swollen);

        // A serene one lies in a thin halo, a dense one in a ring of the light it bends
        if (abs(off - edge * 1.24) * PIXELS < 0.62)
            color += shade(0.72, traits.x) * 0.60 * calm * bright;
        float ring = abs(off - edge * 1.75) * PIXELS;
        if (ring < 1.1)
            color += STAR_PALE * dense * (ring < 0.6 ? 0.55 : 0.22) * (0.45 + 0.55 * noise(vec3(round * 3.0, 4.0)));

        // A raging one throws arcs off its edge, each for a while
        for (int i = 0; i < ARCS; i++) {
            float life = ticks / ARC_LIFE + float(i) / float(ARCS);
            vec3 key = vec3(floor(life), float(i) * 7.0, body.z * 30.0);
            float age = fract(life);
            float angle = (hash(key) + float(i) / float(ARCS)) * TAU;
            float high = edge * (0.20 + 0.26 * hash(key + 4.0)) * sin(age * 3.14159) * rage;
            float line = abs(length(at - vec2(cos(angle), sin(angle)) * edge * 0.97) - high) * PIXELS;
            if (high * PIXELS > 1.5 && line < 1.3)
                color = mix(color, shade(line < 0.6 ? 0.92 : 0.55, traits.x), 0.9 * bright * smoothstep(0.0, 0.12, age) * (1.0 - smoothstep(0.85, 1.0, age)));
        }
    }

#ifdef TORN
    // The star's fire on its way up to the hole, seen as wide as it is where the ray passes nearest its middle
    if (fire > 0.0) {
        vec3 rises = normalize(-middle);
        float far = length(middle);
        vec3 across = cross(rd, rises);
        float square = max(dot(across, across), 1e-4);
        vec3 start = ro - middle;
        float along = dot(cross(rd, start), across) / square;
        float share = clamp(along / far, 0.0, 1.0);
        vec3 nearest = middle + rises * share * far;
        float t = max(dot(nearest - ro, rd), 0.0);
        vec3 out_ = ro + rd * t - nearest;
        float side = dot(out_, normalize(cross(rises, vec3(0.31, 0.0, 0.95))));
        float wide = mix(radius * FIRE_ROOT, hole * FIRE_MOUTH, share);
        vec2 cellAt = floor(vec2(side, along - ticks * FIRE_PACE) * PIXELS * vec2(1.0, 0.25));
        float streak = noise(vec3(cellAt * vec2(0.45, 0.5), 5.0)) * 0.6 + hash(vec3(cellAt, 6.0)) * 0.4;
        float reach = length(out_) / (wide * (0.72 + 0.5 * streak));
        if (reach < 1.0 && share < fire * 1.02) {
            float hot = 1.0 - 0.55 * reach * reach + 0.25 * (streak - 0.5);
            color = shade((floor(clamp(hot, 0.0, 0.999) * SHADES) + 0.5) / SHADES, traits.x);
        } else {
            color += shade(0.55, traits.x) * 0.16 * fire * flicker;
        }
    }
    // The edge burns, unevenly, with a dark line round it that keeps it apart from a bright sky
    float burns = hash(vec3(floor(on * PIXELS), floor(ticks / 3.0)));
    if (within < 0.0)
        color = DEEP;
    else if (within < 1.0)
        color = shade(0.80 + 0.19 * burns, traits.x);
    else if (within < 2.0 + burns * 1.5)
        color = mix(color, shade(0.42 + 0.25 * burns, traits.x), 0.85);
#endif

    fragColor = apply_fog(vec4(color, 1.0), sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd,
            FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
