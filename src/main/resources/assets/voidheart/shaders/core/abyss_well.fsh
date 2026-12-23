#version 330
#extension GL_ARB_separate_shader_objects : require

// An Abyss Well's mirror. It is flat; this traces each pixel's view ray behind it, so what it shows shifts with the eye as a room would: a shaft of
// dark stone running down out of sight, its courses lit by faint filaments, motes of light rising out of it toward the glass, all of it drowned in the
// halls' green-black murk. Over that, a little way in, lies the picture the well draws: its maze, its astras and the lines between them, its shards.
// Once its portal opens, a hole grows from the middle, and through it lies the threshold it leads to, dais, hall, mouth, road and Seat.
//
// Well space, in blocks from the mirror's middle: x rightward as someone facing it sees it, y up, z into it.
// Sampler0 is the threshold as seen from its dais at the mirror's middle, VIEW_REACH the tangent of half its angle; what it shows is laid back on the
// hall's own planes, so near things move against far ones. DissolveMaskSampler is the picture, its alpha what it hides of the abyss.
// The vertex colour: red how far the portal has opened, green how much of the abyss shows, blue how brightly the hole's rim glows. What its alpha
// lacks of whole is how many blocks taller than wide, each way from the middle, the shaft is, for a gate taller than a mirror.

#include <minecraft:globals.glsl>
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;
uniform sampler2D DissolveMaskSampler;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 6) in vec2 texCoord0;
layout(location = 7) in vec2 doorPos;
layout(location = 8) in vec3 viewPos;
layout(location = 9) in vec3 faceNormal;

layout(location = 0) out vec4 fragColor;

// How deep behind the glass the picture lies, in shares of the mirror's side for each block across a block in
const float PICTURE_DEPTH = 0.035;
const float PIXEL         = 1.0 / 16.0;

// The shaft: half its side, the depth of a course and how many are counted, how thick a filament is, and how fast the murk takes it
const float SHAFT      = 3.5;
const float COURSE     = 6.0;
const float FILAMENT   = 0.05;
const float MURK_FALL  = 0.045;
const vec3  MURK       = vec3(0.004, 0.016, 0.014);
const vec3  STONE      = vec3(0.020, 0.040, 0.040);
const vec3  LINE       = vec3(0.110, 0.420, 0.300);

// Motes: layers of them, the depth they come from, how fast they rise, in blocks a tick, and how many cells in a hundred hold one
const int   MOTE_LAYERS = 9;
const float MOTE_FROM   = 27.0;
const float MOTE_RISE   = 0.022;
const float MOTE_SHARE  = 0.10;
const float MOTE_CELL   = 0.9;
const vec3  MOTE        = vec3(0.420, 0.900, 0.720);

// The hole: how far from the middle it reaches fully open, past the mirror's corners, how uneven its edge is and how wide its rim
const float HOLE_REACH = 2.05;
const float LOBES      = 0.09;
const float RIM        = 0.13;
const vec3  RIM_GLOW   = vec3(0.760, 0.690, 1.000);

// The threshold round the mirror's middle, as the dais and hall stand
const float VIEW_REACH = 1.4281;
const float DAIS_TOP   = -1.62;
const float DAIS_EDGE  = 3.0;
const float HALL_FLOOR = -25.62;
const float HALL_TOP   = 130.0;
const float HALL_SIDE  = 56.0;
const float HALL_END   = 87.0;
const float MOUTH_SIDE = 32.0;
const float VIEW_GAIN  = 1.0;
// The part of the dais the view holds whole, whose paving is laid on over the rest of it, and how dark the unseen parts are
const vec2  PAVED_X    = vec2(-1.6, 1.6);
const vec2  PAVED_Z    = vec2(1.25, 2.45);
const float UNSEEN     = 0.55;

float hash(vec3 p) {
    return fract(sin(dot(p, vec3(127.1, 311.7, 74.7))) * 43758.5453);
}

vec3 abyss(vec3 ro, vec3 rd, float ticks, float taller) {
    vec2 shaft = vec2(SHAFT, SHAFT + taller);
    float tx = (rd.x > 0.0 ? shaft.x - ro.x : -shaft.x - ro.x) / (abs(rd.x) < 1e-5 ? 1e-5 : rd.x);
    float ty = (rd.y > 0.0 ? shaft.y - ro.y : -shaft.y - ro.y) / (abs(rd.y) < 1e-5 ? 1e-5 : rd.y);
    float t = min(tx, ty);
    vec3 p = ro + rd * t;
    float side = tx < ty ? p.y : p.x;
    // Pixels of the shaft's own stone, a course of blocks to a grain
    vec2 cell = floor(vec2(side, p.z) / PIXEL);
    float grain = 0.75 + 0.5 * hash(vec3(floor(cell / 4.0), tx < ty ? 1.0 : 2.0));
    float seam = step(mod(cell.y, 16.0), 0.5) * 0.4;
    vec3 color = STONE * grain * (1.0 - seam);
    float line = mod(p.z, COURSE);
    float wide = max(FILAMENT, fwidth(p.z) * 0.75);
    color += LINE * step(line, wide) * min(1.0, FILAMENT / wide * 1.6);
    float corner = (tx < ty ? shaft.y : shaft.x) - abs(side);
    color += LINE * 0.5 * step(corner, FILAMENT * 1.5);
    color = mix(MURK, color, exp(-p.z * MURK_FALL * 1.6));

    for (int i = 0; i < MOTE_LAYERS; i++) {
        float run = float(i) / float(MOTE_LAYERS) * MOTE_FROM - ticks * MOTE_RISE;
        float round = floor(run / MOTE_FROM);
        float depth = run - round * MOTE_FROM;
        vec3 at = ro + rd * (depth / rd.z);
        if (abs(at.x) > shaft.x || abs(at.y) > shaft.y)
            continue;
        vec2 home = floor(at.xy / MOTE_CELL);
        vec3 key = vec3(home, float(i) * 17.0 + round * 5.0);
        if (hash(key) > MOTE_SHARE)
            continue;
        vec2 middle = (home + 0.2 + 0.6 * vec2(hash(key + 3.1), hash(key + 7.7))) * MOTE_CELL;
        middle.x += sin(ticks * 0.02 + hash(key + 1.3) * 6.28) * 0.08;
        vec2 off = abs(at.xy - middle);
        float size = PIXEL * (0.5 + hash(key + 5.9));
        if (max(off.x, off.y) < size)
            color += MOTE * exp(-depth * MURK_FALL * 2.0) * smoothstep(0.0, 1.5, depth) * (0.5 + 0.5 * hash(key + 9.0));
    }
    return color;
}

// Folds a length back and forth into a span
float fold(float v, vec2 span) {
    float wide = span.y - span.x;
    return span.x + abs(mod(v - span.x + wide, 2.0 * wide) - wide);
}

vec3 beyond(vec3 ro, vec3 rd) {
    float t = 1e9;
    bool onDais = false;
    if (rd.y < 0.0) {
        float dais = (DAIS_TOP - ro.y) / rd.y;
        onDais = ro.z + rd.z * dais < DAIS_EDGE;
        t = onDais ? dais : (HALL_FLOOR - ro.y) / rd.y;
    } else if (rd.y > 0.0) {
        t = (HALL_TOP - ro.y) / rd.y;
    }
    if (abs(rd.x) > 1e-5) {
        float side = ((rd.x > 0.0 ? HALL_SIDE : -HALL_SIDE) - ro.x) / rd.x;
        if (ro.z + rd.z * side < HALL_END)
            t = min(t, side);
    }
    float end = (HALL_END - ro.z) / rd.z;
    vec3 atEnd = ro + rd * end;
    // Past the hall's end only the mouth lets the eye on, to the road and the Seat, too far to shift
    if (abs(atEnd.x) > MOUTH_SIDE)
        t = min(t, end);
    vec3 p = ro + rd * min(t, 4000.0);
    vec2 uv = p.xy / max(p.z, 1e-3) / VIEW_REACH;
    // Past what was seen from the dais, its own paving goes on underfoot and the walls into the hall's dark
    float past = max(abs(uv.x), abs(uv.y));
    float seen = mix(1.0, UNSEEN, smoothstep(0.9, 1.6, past));
    if (onDais && past > 0.97)
        uv = vec2(fold(p.x, PAVED_X), p.y) / fold(p.z, PAVED_Z) / VIEW_REACH;
    uv = clamp(uv, -0.998, 0.998);
    return texture(Sampler0, vec2(0.5 + uv.x * 0.5, 0.5 - uv.y * 0.5)).rgb * VIEW_GAIN * seen;
}

void main() {
    float open = vertexColor.r;
    float shown = vertexColor.g;
    float glow = vertexColor.b;
    float ticks = GameTime * 24000.0;

    vec3 n = normalize(faceNormal);
    vec3 right = vec3(n.z, 0.0, -n.x);
    vec3 view = normalize(viewPos);
    vec3 rd = vec3(dot(view, right), view.y, -dot(view, n));
    rd.z = max(rd.z, 1e-3);
    vec3 ro = vec3(doorPos, 0.0);

    vec3 dark = abyss(ro, rd, ticks, (1.0 - vertexColor.a) * 255.0) * shown;
    vec2 uv = texCoord0 + vec2(rd.x, -rd.y) / rd.z * PICTURE_DEPTH;
    vec4 picture = max(abs(uv.x - 0.5), abs(uv.y - 0.5)) < 0.5 ? texture(DissolveMaskSampler, uv) : vec4(0.0);
    vec3 color = mix(dark, picture.rgb, picture.a);

    if (open > 0.0) {
        vec2 at = (floor(doorPos / PIXEL) + 0.5) * PIXEL;
        float angle = atan(at.y, at.x);
        float uneven = 1.0 + LOBES * (sin(angle * 3.0 + ticks * 0.11) * 0.6 + sin(angle * 7.0 - ticks * 0.07) * 0.4);
        float edge = open * HOLE_REACH * uneven - length(at);
        if (edge > 0.0) {
            color = beyond(ro, rd);
            color = mix(RIM_GLOW * glow, color, step(RIM * 0.5, edge) * (0.55 + 0.45 * step(RIM, edge)));
        }
    }

    fragColor = apply_fog(vec4(color, 1.0), sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd,
            FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
