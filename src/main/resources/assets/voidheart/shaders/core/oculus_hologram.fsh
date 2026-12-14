#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>
#include <voidheart:oculus.glsl>

// How far each texel is from leaving the table footprint: 0 outside, 1 past the fade range
uniform sampler2D FootprintMask;

layout(location = 0) in vec3 holoPos;
layout(location = 1) in vec4 vertexColor;
layout(location = 2) flat in uint face;
layout(location = 3) in vec3 voxelPos;

layout(location = 0) out vec4 fragColor;

// Down, up, north, south, west, east
const float FACE_SHADE[6] = float[](0.45, 1.0, 0.8, 0.8, 0.65, 0.65);
const uint FLOOR_FACE = 6u;
const vec3 HOLLOW_GLOW = vec3(0.45, 0.85, 1.0);
// Share of the land dissolved when the surface and the hollows both show
const float MIXED_DISSOLVE = 0.45;
// The land is seen through a violet haze, as in a scrying pool
const vec3 HAZE = vec3(0.42, 0.24, 0.62);
const float HAZE_STRENGTH = 0.28;
const vec3 VOID_COLOR = vec3(0.035, 0.012, 0.06);
const vec3 MOTE_COLOR = vec3(0.78, 0.45, 1.0);
const vec3 STAR_COLOR = vec3(0.85, 0.7, 1.0);
// Table blocks under the window top over which the land sinks into the void
const float TOP_FADE = 0.12;
// Above one, the outer part of the fade keeps all its pixels and only darkens
const float DISSOLVE_REACH = 1.6;

// The grid view's blueprint: navy paper, the land only drawn by its edges, in lines a constant width on screen
const vec3 BP_PAPER = vec3(0.030, 0.075, 0.140);
const vec3 BP_FILL = vec3(0.045, 0.105, 0.195);
const vec3 BP_FILL_HIGH = vec3(0.070, 0.150, 0.260);
const vec3 BP_WATER = vec3(0.035, 0.120, 0.250);
const vec3 BP_UNSEEN = vec3(0.028, 0.062, 0.115);
const vec3 BP_LINE = vec3(0.60, 0.80, 0.98);
const vec3 BP_SHORE = vec3(0.35, 0.82, 1.00);
const vec3 BP_GRID = vec3(0.16, 0.32, 0.52);
// Line width in pixels, and how much of a line a concave edge, where a wall rises from the face, and land out of sight keep
const float BP_LINE_PIXELS = 1.2;
const float BP_CONCAVE = 0.4;
const float BP_UNSEEN_LINE = 0.4;
// Dashes a block along the edges of land out of sight
const float BP_DASHES = 2.0;
// Lines dimmer low in the window, so higher rims stand out
const float BP_LINE_LOW = 0.55;
// How far side faces take the land's face shading
const float BP_FACE_SHADE = 0.45;
// Grid lines every few blocks and at every chunk, faded out as they crowd together on screen
const float BP_GRID_MINOR = 4.0;
const float BP_GRID_MAJOR = 16.0;
const float BP_GRID_MINOR_STRENGTH = 0.22;
const float BP_GRID_MAJOR_STRENGTH = 0.45;
const uint BP_WATER_KIND = 1u;
const uint BP_UNSEEN_KIND = 2u;

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise(vec3 p) {
    vec3 cell = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash(cell), hash(cell + vec3(1, 0, 0)), f.x),
                   mix(hash(cell + vec3(0, 1, 0)), hash(cell + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash(cell + vec3(0, 0, 1)), hash(cell + vec3(1, 0, 1)), f.x),
                   mix(hash(cell + vec3(0, 1, 1)), hash(cell + vec3(1, 1, 1)), f.x), f.y), f.z);
}

// A face's own axes, as OculusMesher.FACES orders them for its edge bits
vec2 faceUv(uint side, vec3 p) {
    if (side == 0u) return p.xz;
    if (side == 1u) return p.zx;
    if (side == 2u) return p.yx;
    if (side == 3u) return p.xy;
    if (side == 4u) return p.zy;
    return p.yz;
}

float lineCover(float distance, float pixel) {
    return 1.0 - smoothstep(BP_LINE_PIXELS * 0.5, BP_LINE_PIXELS * 0.5 + 1.0, distance / max(pixel, 1e-5));
}

float gridLines(vec2 p, float spacing) {
    vec2 pixel = max(fwidth(p), vec2(1e-5));
    vec2 distance = abs(fract(p / spacing + 0.5) - 0.5) * spacing;
    vec2 cover = 1.0 - smoothstep(0.5, 1.5, distance / pixel);
    float crowd = smoothstep(5.0, 12.0, spacing / max(pixel.x, pixel.y));
    return max(cover.x, cover.y) * crowd;
}

float grid(vec2 p) {
    return max(gridLines(p, BP_GRID_MINOR) * BP_GRID_MINOR_STRENGTH, gridLines(p, BP_GRID_MAJOR) * BP_GRID_MAJOR_STRENGTH);
}

vec3 blueprint(uint side, float rim) {
    uint kind = uint(vertexColor.r * 255.0 + 0.5);
    uint edges = uint(vertexColor.g * 255.0 + 0.5);
    float height = clamp(holoPos.y / HoloGeometry.w, 0.0, 1.0);
    vec3 color = kind == BP_WATER_KIND ? BP_WATER : kind == BP_UNSEEN_KIND ? BP_UNSEEN : mix(BP_FILL, BP_FILL_HIGH, height);
    color *= mix(1.0, FACE_SHADE[side], BP_FACE_SHADE);
    if (side == 1u && kind != BP_UNSEEN_KIND) {
        color += BP_GRID * grid(voxelPos.xz);
    }

    vec2 uv = faceUv(side, voxelPos);
    vec2 inside = fract(uv);
    vec2 pixel = fwidth(uv);
    // Where a block is only a few pixels across, its every step would hatch the land, so the lines fade
    float crowd = smoothstep(2.0, 7.0, 1.0 / max(max(pixel.x, pixel.y), 1e-5));
    float line = 0.0;
    for (int edge = 0; edge < 4; edge++) {
        if ((edges & (1u << edge)) == 0u) {
            continue;
        }
        float distance = edge == 0 ? inside.x : edge == 1 ? 1.0 - inside.x : edge == 2 ? inside.y : 1.0 - inside.y;
        float cover = lineCover(distance, edge < 2 ? pixel.x : pixel.y);
        if ((edges & (1u << (edge + 4))) != 0u) {
            cover *= BP_CONCAVE;
        }
        if (kind == BP_UNSEEN_KIND) {
            cover *= BP_UNSEEN_LINE * step(0.5, fract((edge < 2 ? uv.y : uv.x) * BP_DASHES));
        }
        line = max(line, cover);
    }
    vec3 lineColor = (kind == BP_WATER_KIND ? BP_SHORE : BP_LINE) * mix(BP_LINE_LOW, 1.0, height);
    color = mix(color, lineColor, line * crowd);
    return mix(color, BP_PAPER * 0.6, rim * 0.85);
}

void main() {
    // Meshes still shown from a previous window may reach past the current one
    if (holoPos.y < 0.0 || holoPos.y > HoloGeometry.w) {
        discard;
    }

    vec2 footprintUv = holoPos.xz / HoloGeometry.xy;
    if (any(lessThan(footprintUv, vec2(0.0))) || any(greaterThan(footprintUv, vec2(1.0)))) {
        discard;
    }

    float seconds = GameTime * 1200.0;

    // Toward the table edges and the window top, the land frays away along drifting noise: still opaque, no sorting
    float fade = min(texture(FootprintMask, footprintUv).r, clamp((HoloGeometry.w - holoPos.y) / TOP_FADE, 0.0, 1.0)) * HoloState.x;
    float drift = noise(holoPos * 24.0 + vec3(0.0, seconds * 0.35, 0.0));
    if (fade * DISSOLVE_REACH < drift) {
        discard;
    }
    float rim = 1.0 - smoothstep(0.0, 1.0, fade);

    // Turning from the surface to the hollows, the land crumbles away in drifting specks, laying bare the caves and
    // rooms as a cutaway: the floors, far walls, pillars and contents facing the viewer from inside the open space
    // stay, while the ceilings and near walls between go. Halfway, both show: the hollows through the thinned land
    uint side = face & 7u;
    bool towardHollow = (face & FACES_HOLLOW) != 0u;
    float caving = HoloState.y;
    float revealed = clamp(caving * 2.0, 0.0, 1.0);
    if (side != FLOOR_FACE && !(towardHollow && gl_FrontFacing)) {
        float speck = noise(holoPos * 14.0 + vec3(seconds * 0.05, seconds * 0.12, 0.0));
        float dissolved = towardHollow ? revealed
                : caving <= 0.5 ? caving * 2.0 * MIXED_DISSOLVE : mix(MIXED_DISSOLVE, 1.0, caving * 2.0 - 1.0);
        if (dissolved >= 1.0 || speck < dissolved * 1.2 - 0.1) {
            discard;
        }
    }

    // Back faces are only seen through the cut sides of the land, and the floor lies where the window bottom is empty:
    // both are windows into the void, its stars fixed to the screen
    if (!gl_FrontFacing || side == FLOOR_FACE) {
        if (HoloState.z > 0.5) {
            // The blueprint's paper, ruled where the window bottom is empty, plain on the cut sides of the land
            vec3 paper = gl_FrontFacing ? BP_PAPER + BP_GRID * grid(voxelPos.xz) : BP_PAPER * 0.7;
            fragColor = vec4(mix(paper, BP_PAPER * 0.6, rim * 0.85), 1.0);
            return;
        }
        vec2 cell = floor(gl_FragCoord.xy / 2.0);
        float star = step(0.994, hash(vec3(cell, 7.0)));
        float twinkle = 0.5 + 0.5 * sin(seconds * 2.0 + hash(vec3(cell, 3.0)) * 40.0);
        fragColor = vec4(VOID_COLOR + STAR_COLOR * star * twinkle * 0.8, 1.0);
        return;
    }

    if (vertexColor.a >= RELIEF_ALPHA_LIMIT && vertexColor.a < BLUEPRINT_ALPHA_LIMIT) {
        fragColor = vec4(blueprint(side, rim), 1.0);
        return;
    }

    vec3 color = vertexColor.rgb * FACE_SHADE[side];
    if (vertexColor.a < RELIEF_ALPHA_LIMIT) {
        // Land no beholder sees is only known by its generated relief: bare strata, stirring faintly
        color *= 0.82 + 0.22 * noise(holoPos * 30.0 + vec3(0.0, seconds * 0.6, 0.0));
    } else {
        color = mix(color, color * HAZE * 1.6, HAZE_STRENGTH);

        // Slow ripples spread from the middle of the table across the land, like a disturbed pool: warped by drifting
        // noise so they never form clean rings, and fading in and out unevenly along their fronts
        vec2 flow = holoPos.xz * 1.6;
        float warp = noise(vec3(flow, seconds * 0.12)) * 1.1 + noise(vec3(flow * 2.7, seconds * 0.21 + 5.0)) * 0.35;
        float distance = length(holoPos.xz - HoloGeometry.xy * 0.5) + warp;
        float strength = smoothstep(0.25, 0.8, noise(vec3(flow * 0.9, seconds * 0.08 + 11.0)));
        float ripple = (sin(distance * 9.0 - seconds * 1.4) * 0.5 + 0.5) * strength;
        color *= 0.94 + 0.09 * ripple;
        color += HAZE * pow(ripple, 6.0) * 0.07;
    }
    if (towardHollow) {
        // The inside of the hollows catches a faint cold light once laid bare
        color += HOLLOW_GLOW * 0.07 * revealed;
    }

    // Near the edges the land sinks into darkness, lit by sparse violet motes
    color = mix(color, VOID_COLOR, rim * 0.85);
    float mote = step(0.93, noise(holoPos * 60.0 + vec3(seconds * 0.2, seconds * 0.5, 0.0)));
    color += MOTE_COLOR * mote * rim * 0.9;

    fragColor = vec4(color, 1.0);
}
