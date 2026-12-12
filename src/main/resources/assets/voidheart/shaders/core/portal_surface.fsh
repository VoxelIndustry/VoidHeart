#version 330
#extension GL_ARB_separate_shader_objects : require

// A player's portal: a doorway torn into the void, drawn in the world's sixteen pixels a block. Near black inside with dark teal ink drifting at
// several depths, a green rim hugging the frame, and down at the far end, dim and fogged, the place it leads to: the blocks in front of the partner
// portal, traced as voxels so they shift with the eye as a room seen through a window would. Nothing of it is in the world.
//
// Plane space, in blocks: x rightward across the opening from its left edge, y up from its foot, z into it away from whoever looks in from the front.
// Vertex color: red how far the rim has traced round from the core, green how far the void has spread from the core's eye, blue how much of the far
// side shows, alpha how far a torn surface has fallen apart.
// Sampler0 is the far side, as PortalSight lays it out: DEPTH layers of the grid side by side, so its own size gives the grid's, each cell its block's
// colour, its alpha the light
// in front of it plus one over sixteen, clear where nothing is.

#include <minecraft:globals.glsl>
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 6) in vec2 planePos;
layout(location = 8) in vec2 corePos;
layout(location = 9) in vec2 openSize;
layout(location = 10) in vec3 viewPos;
layout(location = 11) in vec3 faceNormal;

layout(location = 0) out vec4 fragColor;

const float PI = 3.14159265;
const float PX = 16.0;

// Matches PortalSight.DEPTH
const int   DEPTH        = 10;

const vec3  VOID         = vec3(0.010, 0.030, 0.030);
const vec3  VOID_DEEP    = vec3(0.004, 0.014, 0.016);
const vec3  INK          = vec3(0.030, 0.105, 0.095);
const vec3  INK_LIGHT    = vec3(0.055, 0.185, 0.160);
const vec3  MOTE         = vec3(0.330, 0.700, 0.560);
// A door has no dark frame round its doorway to set the rim off, so its rim is a dimmer, tealer green
#ifdef DOOR
const vec3  RIM          = vec3(0.290, 0.560, 0.380);
#else
const vec3  RIM          = vec3(0.506, 0.859, 0.369);
#endif
const vec3  RIM_DEEP     = vec3(0.059, 0.357, 0.306);
const vec3  CRACK        = vec3(0.240, 0.560, 0.380);

// The rim: its width in pixels, how much it wanders, and the glow it throws inward, in blocks. A door's doorway is far smaller than a portal's
// opening, so its rim is a single pixel, now and then two, and its glow fainter
#ifdef DOOR
const float RIM_PX       = 1.2;
const float RIM_WANDER   = 0.3;
const float INNER_GLOW   = 0.2;
#else
const float RIM_PX       = 2.5;
const float RIM_WANDER   = 0.55;
const float INNER_GLOW   = 0.45;
#endif
const float RIM_SPEED    = 0.03;
const float INNER_FALL   = 3.5;

// The spreading void's ragged front: how many lobes round the core, how far they reach ahead or lag, in blocks
const float LOBES        = 9.0;
const float RAGGED       = 0.7;

// Ink layers: depth behind the surface in blocks, size of their blots, drift in blocks a tick, and how thick
const vec3  INK_DEPTH    = vec3(0.35, 0.95, 1.9);
const vec3  INK_SCALE    = vec3(1.6, 1.1, 0.75);
const vec3  INK_DRIFT    = vec3(0.006, -0.004, 0.0025);
const vec3  INK_ALPHA    = vec3(0.55, 0.45, 0.35);
const float MOTE_CHANCE  = 0.003;

// The far side: how dim it is beside the rim, how fast fog swallows it, and the teal it takes on
const float SIGHT_DIM    = 0.62;
const float SIGHT_FOG    = 0.085;
const vec3  SIGHT_TINT   = vec3(0.62, 1.0, 0.9);
const float SIGHT_TINTED = 0.4;
const float SPECKLE      = 0.07;
// Speckle cells across each far block's face: coarse, since the far side is seen small through the surface's own pixels
const float SPECKLE_CELLS = 4.0;

// Tearing, from where the frame broke: shard size in blocks, the share of the tear over which shards fall, the share of that set by distance from the
// break rather than chance, and the cracks' width in pixels
const float SHARD        = 0.6;
const float SHARD_SPREAD = 0.75;
const float SHARD_ORDER  = 0.8;
const float CRACK_PX     = 1.0;
const float CRACK_AHEAD  = 0.12;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float hash3(vec3 p) {
    return fract(sin(dot(p, vec3(127.1, 311.7, 74.7))) * 43758.5453);
}

float vnoise(vec2 x) {
    vec2 i = floor(x);
    vec2 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

// Where a point lies along the opening's edge, counted round from its bottom left corner
float perimeter(vec2 q, vec2 s) {
    vec2 c = clamp(q, vec2(0.0), s);
    float dl = q.x, dr = s.x - q.x, db = q.y, dt = s.y - q.y;
    float m = min(min(dl, dr), min(db, dt));
    if (m == db)
        return c.x;
    if (m == dr)
        return s.x + c.y;
    if (m == dt)
        return s.x + s.y + (s.x - c.x);
    return 2.0 * s.x + s.y + (s.y - c.y);
}

// The far side behind a pixel: marches its ray through the grid. Returns the colour and, in alpha, 1 when something was hit
vec4 sight(vec2 p, vec3 rd) {
    if (rd.z < 0.05)
        return vec4(0.0);
    ivec2 sheet = textureSize(Sampler0, 0);
    int w = sheet.x / DEPTH;
    int h = sheet.y;
    if (w <= 0 || h <= 0)
        return vec4(0.0);
    // Enough steps to cross the whole grid on any ray
    int steps = w + h + DEPTH + 2;
    // Grid space: cells are whole blocks, layer 0 starting half a block past the surface
    vec3 ro = vec3(p.x - openSize.x * 0.5 + float(w) * 0.5, p.y - openSize.y * 0.5 + float(h) * 0.5, -0.5);
    float t = 0.5 / rd.z;
    vec3 pos = ro + rd * t;
    // Exactly on layer 0's face, whatever the rounding, so the first cell is never taken for one before the grid
    pos.z = 0.0;
    ivec3 cell = ivec3(floor(pos));
    vec3 stepDir = sign(rd);
    vec3 inv = 1.0 / max(abs(rd), vec3(1e-4));
    vec3 tMax = vec3(
            rd.x > 0.0 ? (float(cell.x) + 1.0 - pos.x) * inv.x : rd.x < 0.0 ? (pos.x - float(cell.x)) * inv.x : 1e9,
            rd.y > 0.0 ? (float(cell.y) + 1.0 - pos.y) * inv.y : rd.y < 0.0 ? (pos.y - float(cell.y)) * inv.y : 1e9,
            (float(cell.z) + 1.0 - pos.z) * inv.z);
    float travelled = 0.0;
    int axis = 2;
    for (int i = 0; i < steps; i++) {
        if (cell.x < 0 || cell.y < 0 || cell.x >= w || cell.y >= h || cell.z < 0 || cell.z >= DEPTH)
            return vec4(0.0);
        vec4 voxel = texelFetch(Sampler0, ivec2(cell.z * w + cell.x, cell.y), 0);
        if (voxel.a > 0.0) {
            vec3 hit = pos + rd * travelled;
            vec2 face = axis == 0 ? hit.yz : axis == 1 ? hit.xz : hit.xy;
            float speckle = (hash3(vec3(floor(fract(face) * SPECKLE_CELLS), float(cell.x + cell.y * 64 + cell.z * 4096))) - 0.5) * 2.0 * SPECKLE;
            float shade = axis == 0 ? 0.75 : axis == 1 ? (stepDir.y < 0.0 ? 1.0 : 0.5) : 0.88;
            float light = clamp((voxel.a * 255.0 - 1.0) / 16.0 / 15.0, 0.0, 1.0);
            vec3 color = voxel.rgb * shade * (0.25 + 0.75 * light) * (1.0 + speckle);
            color = mix(color, color * SIGHT_TINT, SIGHT_TINTED) * SIGHT_DIM;
            float away = t + travelled;
            return vec4(mix(VOID_DEEP, color, exp(-away * SIGHT_FOG)), 1.0);
        }
        if (tMax.x < tMax.y && tMax.x < tMax.z) {
            travelled = tMax.x;
            tMax.x += inv.x;
            cell.x += int(stepDir.x);
            axis = 0;
        } else if (tMax.y < tMax.z) {
            travelled = tMax.y;
            tMax.y += inv.y;
            cell.y += int(stepDir.y);
            axis = 1;
        } else {
            travelled = tMax.z;
            tMax.z += inv.z;
            cell.z += 1;
            axis = 2;
        }
    }
    return vec4(0.0);
}

// The drifting ink over whatever lies behind, from the deepest layer to the nearest
vec3 ink(vec3 color, vec2 p, vec3 rd, float ticks) {
    for (int layer = 2; layer >= 0; layer--) {
        vec2 q = p + rd.xy * (INK_DEPTH[layer] / max(rd.z, 0.2));
        q = (floor(q * PX) + 0.5) / PX;
        vec2 drift = vec2(INK_DRIFT[layer], INK_DRIFT[layer] * 0.6) * ticks;
        float n = vnoise(q * INK_SCALE[layer] + drift + float(layer) * 13.1);
        // Flat steps of thickness rather than a smooth ramp, as the world's own textures shade
        float thick = n > 0.72 ? 1.0 : n > 0.6 ? 0.6 : n > 0.5 ? 0.3 : 0.0;
        color = mix(color, layer == 0 ? INK_LIGHT : INK, thick * INK_ALPHA[layer]);
        if (layer == 1) {
            float mote = hash(floor(q * PX) + 91.0);
            if (mote < MOTE_CHANCE) {
                float twinkle = 0.5 + 0.5 * sin(ticks * 0.09 + mote * 4000.0);
                color = mix(color, MOTE, twinkle * 0.8);
            }
        }
    }
    return color;
}

void main() {
    float ticks = GameTime * 24000.0;
    float rimShown = vertexColor.r;
    float spread = vertexColor.g;
    float sightShown = vertexColor.b;
    float tear = vertexColor.a;
    vec2 size = openSize;

    vec2 texel = floor(planePos * PX);
    vec2 p = (texel + 0.5) / PX;
    if (p.x < 0.0 || p.y < 0.0 || p.x > size.x || p.y > size.y)
        discard;

    // The rim, traced round both ways from the core and wandering in width and brightness as it goes
    float edge = min(min(p.x, size.x - p.x), min(p.y, size.y - p.y));
    float loop = 2.0 * (size.x + size.y);
    float along = perimeter(p, size);
    float fromCore = abs(along - perimeter(corePos, size));
    fromCore = min(fromCore, loop - fromCore);
    float wander = vnoise(vec2(floor(along * PX / 3.0) * 0.35, ticks * RIM_SPEED));
    float rimWidth = RIM_PX / PX * (1.0 + (wander - 0.5) * 2.0 * RIM_WANDER);
    bool traced = fromCore <= rimShown * loop * 0.5 + 0.02;
    bool inRim = traced && edge < rimWidth && rimShown > 0.0;

    // The void, spreading from the core's eye with a ragged front
    vec2 fromEye = p - corePos;
    float reach = length(fromEye);
    float farthest = max(max(length(corePos), length(corePos - vec2(size.x, 0.0))), max(length(corePos - size), length(corePos - vec2(0.0, size.y))));
    float lobe = hash(vec2(floor((atan(fromEye.y, fromEye.x) / (2.0 * PI) + 0.5) * LOBES), 3.0)) - 0.5;
    float front = spread * (farthest + RAGGED) + lobe * RAGGED * 2.0 * spread * (1.0 - spread);
    bool covered = spread >= 1.0 || reach < front;
    if (!covered && !inRim)
        discard;

    // Torn apart: shards fall away one by one along glowing cracks
    float crack = 0.0;
    float loosening = 0.0;
    if (tear > 0.0) {
        // Voronoi shards: the nearest seed, then the distance to the nearest border between it and its neighbours
        vec2 cellPos = p / SHARD;
        vec2 home = floor(cellPos);
        float nearest = 8.0;
        vec2 shard = vec2(0.0);
        vec2 toSeed = vec2(0.0);
        for (int y = -1; y <= 1; y++)
            for (int x = -1; x <= 1; x++) {
                vec2 c = home + vec2(float(x), float(y));
                vec2 r = c + vec2(hash(c), hash(c + 17.3)) - cellPos;
                float d = dot(r, r);
                if (d < nearest) {
                    nearest = d;
                    shard = c;
                    toSeed = r;
                }
            }
        float toBorder = 8.0;
        for (int y = -2; y <= 2; y++)
            for (int x = -2; x <= 2; x++) {
                vec2 c = shard + vec2(float(x), float(y));
                vec2 r = c + vec2(hash(c), hash(c + 17.3)) - cellPos;
                vec2 between = r - toSeed;
                if (dot(between, between) > 1e-5)
                    toBorder = min(toBorder, dot(0.5 * (toSeed + r), normalize(between)));
            }
        float away = clamp(length((shard + 0.5) * SHARD - corePos) / max(farthest, 1e-3), 0.0, 1.0);
        float falls = (away * SHARD_ORDER + hash(shard + 5.1) * (1.0 - SHARD_ORDER)) * SHARD_SPREAD;
        if (tear > falls + (1.0 - SHARD_SPREAD) * 0.5)
            discard;
        float border = toBorder * SHARD;
        // A shard's cracks only open just before it falls, so they never net the whole surface
        crack = border < CRACK_PX / PX && tear > falls - CRACK_AHEAD ? 1.0 : 0.0;
        // Shards about to fall go dark first
        loosening = clamp((tear - falls) / ((1.0 - SHARD_SPREAD) * 0.5), 0.0, 1.0);
    }

    vec3 color;
    if (inRim) {
        float into = edge / max(rimWidth, 1e-4);
        color = into < 0.45 ? RIM : mix(RIM, RIM_DEEP, 0.6);
        color *= 0.8 + 0.4 * wander;
        color *= 1.0 - tear;
    } else {
        vec3 n = normalize(faceNormal);
        vec3 view = normalize(viewPos);
        float inward = dot(view, -n);
        vec3 up = abs(n.y) > 0.5 ? vec3(0.0, 0.0, 1.0) : vec3(0.0, 1.0, 0.0);
        vec3 right = cross(-n, up);
        vec3 rd = normalize(vec3(dot(view, right), dot(view, up), abs(inward) + 1e-3));

        // Darker toward the middle, as a hole goes deeper
        color = mix(VOID, VOID_DEEP, clamp(edge * 0.6, 0.0, 1.0));
        if (inward > 0.0 && sightShown > 0.0) {
            vec4 beyond = sight(p, rd);
            color = mix(color, beyond.rgb, beyond.a * sightShown);
        }
        color = ink(color, p, rd, ticks);
        color += RIM_DEEP * INNER_GLOW * exp(-edge * INNER_FALL) * rimShown;
        // The front of the spreading void glows as it moves
        if (spread < 1.0 && reach > front - 1.5 / PX)
            color = mix(color, RIM, 0.75);
    }
    color *= 1.0 - loosening * 0.6;
    if (crack > 0.0)
        color = CRACK;

    fragColor = apply_fog(vec4(color, 1.0), sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd,
            FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
