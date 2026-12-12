#version 330
#extension GL_ARB_separate_shader_objects : require

// A breach's tear: a ragged lens hanging over the ground, drawn in the world's sixteen pixels a block. Its outer band is the dark starry void of the
// mod's portals, thinning toward the middle, where a gullet shows through: a throat of flesh falling away from the viewer, rings of crooked teeth
// along it, and at its end an eye that stares at whoever looks in. As the breach grows, lips of flesh with teeth of their own creep over the void
// rim. Nothing of the gullet is in the world: each pixel traces its view ray into it, so it shifts with the eye as a throat would.
//
// Tear space, in blocks: x across the tear from its middle, y up from its foot, z into the tear away from the viewer, whichever side they look from.
// Vertex color: red how far the tear has opened, green how hard it twitches from a gorger just fed to it, blue how grown the breach is.
// Sampler0 is a flesh tile, wrapped round the gullet's walls.

#include <minecraft:globals.glsl>
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 6) in vec2 tearPos;
layout(location = 7) in vec2 seedBits;
layout(location = 8) in vec2 tearSize;
layout(location = 9) in vec3 viewPos;
layout(location = 10) in vec3 faceNormal;

layout(location = 0) out vec4 fragColor;

const float PI = 3.14159265;
const float PX = 16.0;

// The lens: how pointed its ends are, how ragged its edge in blocks, and how it breathes, in its width's share and radians a tick
const float LENS_POWER   = 0.72;
const float RAGGED       = 0.16;
const float BREATH       = 0.025;
const float BREATH_SPEED = 0.045;

// The void band, as a share of the tear's half width, and its look
const float VOID_BAND    = 0.42;
const vec3  VOID         = vec3(0.040, 0.022, 0.062);
const vec3  VOID_SHEEN   = vec3(0.105, 0.050, 0.160);
const vec3  VOID_EDGE    = vec3(0.330, 0.140, 0.480);
const vec3  STAR         = vec3(0.780, 0.640, 1.000);
const vec3  STAR_DIM     = vec3(0.400, 0.300, 0.620);
const float STAR_CHANCE  = 0.035;

// The lips: at most this wide once grown, and the teeth along them, one cell of this many pixels each
const float LIP_GROWN    = 0.42;
const float LIP_TOOTH_CELL = 4.0;
const float LIP_TOOTH_LEN  = 3.5;

// The gullet: how far it runs, how narrow it ends, its rings of teeth and the march that finds its walls
const float GULLET_LEN   = 11.0;
const float TAPER_END    = 0.42;
const float RING_START   = 1.2;
const float RING_GAP     = 2.4;
const float RING_DEPTH   = 0.7;
const float TEETH        = 14.0;
const float TOOTH_LEN    = 0.32;
const float WALL_REPEAT  = 6.0;
const float DEPTH_FALL   = 0.16;
// Waves of the throat swallowing, running inward: their spacing in blocks, speed in blocks a tick and how much they darken
const float SWALLOW_GAP  = 3.2;
const float SWALLOW_SPEED = 0.025;
const float SWALLOW_DARK = 0.55;
const int   STEPS        = 110;
// Halvings that settle a hit between the last two steps, so the walls and teeth stand where they are rather than on the march's steps
const int   REFINE       = 6;

// The eye at its end, in the end's own unit circle
const float EYE_R        = 0.78;
const float IRIS_R       = 0.40;
const float PUPIL_W      = 0.09;
const float IRIS_SHIFT   = 0.35;
const float BLINK_EVERY  = 260.0;
const float BLINK_TICKS  = 10.0;
const float EYE_GLOW     = 0.9;

const vec3 FLESH       = vec3(0.369, 0.165, 0.200);
const vec3 FLESH_LIT   = vec3(0.478, 0.243, 0.275);
const vec3 FLESH_DARK  = vec3(0.165, 0.071, 0.094);
const vec3 LIP_WET     = vec3(0.643, 0.384, 0.416);
const vec3 BONE        = vec3(0.643, 0.604, 0.533);
const vec3 BONE_SHADE  = vec3(0.494, 0.463, 0.416);
const vec3 GULLET_RIM  = vec3(0.227, 0.086, 0.118);
const vec3 GULLET_DEEP = vec3(0.039, 0.016, 0.031);
const vec3 EYE_RIM     = vec3(0.165, 0.039, 0.031);
const vec3 EYE_WHITE   = vec3(0.847, 0.800, 0.541);
const vec3 EYE_VEIN    = vec3(0.604, 0.110, 0.110);
const vec3 EYE_IRIS    = vec3(0.784, 0.816, 0.251);
const vec3 EYE_IRIS_DARK = vec3(0.541, 0.580, 0.125);
const vec3 EYE_PUPIL   = vec3(0.039, 0.039, 0.016);

float hash(vec2 p) {
    return fract(sin(dot(p + seedBits * 0.013, vec2(127.1, 311.7))) * 43758.5453);
}

float bayer(vec2 texel) {
    ivec2 i = ivec2(mod(texel, 4.0));
    int index = i.x + i.y * 4;
    const float m[16] = float[](0.0, 8.0, 2.0, 10.0, 12.0, 4.0, 14.0, 6.0, 3.0, 11.0, 1.0, 9.0, 15.0, 7.0, 13.0, 5.0);
    return (m[index] + 0.5) / 16.0;
}

vec3 voidAt(vec2 texel, float ticks) {
    vec2 blot = floor(texel / 2.0);
    float sheen = hash(blot) * (0.6 + 0.4 * sin(ticks * 0.02 + hash(blot) * 6.28));
    vec3 color = mix(VOID, VOID_SHEEN, sheen * 0.45);
    float star = hash(texel + 31.0);
    if (star < STAR_CHANCE) {
        float twinkle = 0.5 + 0.5 * sin(ticks * 0.11 + star * 900.0);
        color = mix(color, twinkle > 0.6 ? STAR : STAR_DIM, twinkle);
    }
    return color;
}

// How far a point in the gullet stands out past its wall, positive once through it, and what it met there: 1 the wall, 2 a tooth
float probe(vec3 q, float a0, float b0, float H, float fed, out vec2 rel, out float ang, out float toothSide, out int kind) {
    float taper = mix(1.0, TAPER_END, smoothstep(0.0, GULLET_LEN, q.z));
    rel = vec2(q.x / (a0 * taper), (q.y - 0.5 * H) / (b0 * taper));
    float rho = length(rel);
    ang = atan(rel.y, rel.x);
    toothSide = 0.0;
    float wall = 1.0;
    float ringZ = q.z - RING_START;
    if (ringZ > 0.0) {
        float ring = floor(ringZ / RING_GAP);
        float inRing = ringZ - ring * RING_GAP;
        if (inRing < RING_DEPTH) {
            float cell = (ang / (2.0 * PI) + 0.5) * TEETH + ring * 0.37;
            float tooth = floor(cell);
            float across = fract(cell) - 0.5;
            float crook = (hash(vec2(tooth, ring + 40.0)) - 0.5) * 0.35;
            float toothLength = TOOTH_LEN * (0.55 + 0.9 * hash(vec2(tooth, ring + 80.0))) * (1.0 + fed * 0.5);
            float profile = max(0.0, 1.0 - abs(across - crook) * 2.4) * (1.0 - inRing / RING_DEPTH * 0.6);
            wall = 1.0 - toothLength * profile;
            toothSide = across - crook;
        }
    }
    kind = wall < 0.999 && rho < 1.0 ? 2 : 1;
    return rho - wall;
}

// The gullet's look behind a pixel, tracing its ray from the tear inward
vec3 gullet(vec3 ro, vec3 rd, float W, float H, float open, float fed, float ticks) {
    float a0 = 0.5 * W * open * 0.95;
    float b0 = 0.5 * H * open * 0.95;
    float t = 0.0;
    float before = 0.0;
    int hit = 0;
    int kind = 0;
    vec3 q = ro;
    float ang = 0.0;
    float toothSide = 0.0;
    vec2 rel = vec2(0.0);
    for (int i = 0; i < STEPS; i++) {
        before = t;
        t += 0.04 + t * 0.03;
        q = ro + rd * t;
        if (q.z >= GULLET_LEN) {
            hit = 3;
            break;
        }
        if (probe(q, a0, b0, H, fed, rel, ang, toothSide, kind) >= 0.0) {
            hit = 1;
            break;
        }
    }

    if (hit == 1) {
        // Narrowed down to where the ray first passes the wall, kept on the side that is through it
        float lo = before, hi = t;
        for (int i = 0; i < REFINE; i++) {
            float mid = 0.5 * (lo + hi);
            vec2 midRel;
            float midAng, midSide;
            int midKind;
            if (probe(ro + rd * mid, a0, b0, H, fed, midRel, midAng, midSide, midKind) >= 0.0)
                hi = mid;
            else
                lo = mid;
        }
        q = ro + rd * hi;
        probe(q, a0, b0, H, fed, rel, ang, toothSide, kind);
        hit = kind;
    }
    if (hit == 3) {
        q = ro + rd * ((GULLET_LEN - ro.z) / rd.z);
        rel = vec2(q.x / (a0 * TAPER_END), (q.y - 0.5 * H) / (b0 * TAPER_END));
    }

    float fall = exp(-q.z * DEPTH_FALL);
    if (hit == 1) {
        vec2 uv = vec2((ang / (2.0 * PI) + 0.5) * WALL_REPEAT, q.z);
        vec3 flesh = texture(Sampler0, fract(uv)).rgb;
        flesh = mix(flesh, GULLET_RIM, 0.35);
        float swallow = fract((q.z + ticks * SWALLOW_SPEED) / SWALLOW_GAP);
        if (swallow < 0.18)
            flesh *= SWALLOW_DARK;
        return mix(GULLET_DEEP, flesh, fall);
    }
    if (hit == 2) {
        vec3 tooth = toothSide > 0.0 ? BONE : BONE_SHADE;
        return mix(GULLET_DEEP, tooth, fall * 1.1);
    }
    if (hit == 3) {
        vec2 e = rel / EYE_R;
        float r = length(e);
        if (r < 1.0) {
            // Lids close over it now and then, from above and below at once
            float blink = mod(ticks + hash(vec2(3.0, 7.0)) * BLINK_EVERY, BLINK_EVERY);
            float shut = blink < BLINK_TICKS ? sin(blink / BLINK_TICKS * PI) : 0.0;
            if (abs(e.y) > (1.0 - shut) * sqrt(max(0.0, 1.0 - e.x * e.x)))
                return mix(GULLET_DEEP, FLESH_DARK, 0.8);
            if (r > 0.88)
                return EYE_RIM;
            // It looks back along the ray, at whoever looks in
            vec2 look = clamp(-rd.xy / max(0.2, rd.z), vec2(-1.0), vec2(1.0)) * IRIS_SHIFT;
            vec2 iris = e - look;
            float ir = length(iris) / IRIS_R;
            vec3 color;
            if (ir < 1.0) {
                if (abs(iris.x) < PUPIL_W * (1.0 + fed) && abs(iris.y) < IRIS_R * 0.8)
                    color = EYE_PUPIL;
                else
                    color = ir > 0.75 ? EYE_IRIS_DARK : EYE_IRIS;
            } else {
                float vein = hash(vec2(floor((atan(e.y, e.x) / (2.0 * PI) + 0.5) * 22.0), 5.0));
                color = vein > 0.72 && r > 0.55 ? EYE_VEIN : EYE_WHITE;
            }
            return color * EYE_GLOW;
        }
        return GULLET_DEEP;
    }
    return GULLET_DEEP;
}

void main() {
    float ticks = GameTime * 24000.0;
    float open = vertexColor.r;
    float fed = vertexColor.g;
    float grown = vertexColor.b;
    float W = tearSize.x;
    float H = tearSize.y;
    if (open <= 0.0)
        discard;

    vec2 texel = floor(tearPos * PX);
    vec2 p = (texel + 0.5) / PX;
    if (p.y <= 0.0 || p.y >= H)
        discard;
    float s = p.y / H;
    float side = p.x < 0.0 ? 0.0 : 1.0;
    float row = floor(p.y * PX * 0.5);
    float ragged = (hash(vec2(row, side)) - 0.5) * RAGGED;
    float breath = sin(ticks * BREATH_SPEED + s * 3.0) * BREATH * W;
    float halfW = (0.5 * W * pow(sin(PI * s), LENS_POWER) + ragged + breath) * open;
    float edge = halfW - abs(p.x);
    if (edge <= 0.0)
        discard;

    vec3 color;
    float lump = hash(vec2(floor(p.y * PX / 3.0), side + 4.0));
    float lipW = grown * LIP_GROWN * (0.4 + 1.2 * lump) * (1.0 + fed * 0.5);
    float voidW = VOID_BAND * halfW;
    if (edge < lipW) {
        // A lip: dark where it meets the air, wet along its inner edge, lumpy between
        float into = edge / max(lipW, 1e-4);
        float speck = hash(texel + 17.0);
        color = into < 0.2 ? FLESH_DARK : into > 0.8 ? LIP_WET : speck > 0.6 ? FLESH_LIT : FLESH;
    } else {
        // Teeth hang from the lips' inner edge into the void
        float toothCell = floor(p.y * PX / LIP_TOOTH_CELL);
        float toothRoll = hash(vec2(toothCell, side + 7.0));
        float toothLen = LIP_TOOTH_LEN * (0.5 + toothRoll) / PX * grown;
        float down = edge - lipW;
        float across = fract(p.y * PX / LIP_TOOTH_CELL) * LIP_TOOTH_CELL - LIP_TOOTH_CELL * 0.5 + (toothRoll - 0.5) * 1.5;
        bool tooth = lipW > 1.5 / PX && toothRoll > 0.3 && down < toothLen && abs(across) < 1.6 * (1.0 - down / max(toothLen, 1e-4));
        if (tooth) {
            color = across > 0.0 ? BONE : BONE_SHADE;
        } else {
            float into = (edge - lipW) / max(voidW, 1e-4);
            if (into < 0.55 + 0.45 * bayer(texel)) {
                color = edge < 1.0 / PX && lipW < 1.0 / PX ? VOID_EDGE : voidAt(texel, ticks);
            } else {
                vec3 n = normalize(faceNormal);
                vec3 right = vec3(n.z, 0.0, -n.x);
                // One ray a texel, through its middle, as the rest of the tear is drawn: traced for each screen pixel, the throat's thin edges
                // crawl and flicker as the view moves
                vec3 view = normalize(viewPos - right * (tearPos.x - p.x) - vec3(0.0, tearPos.y - p.y, 0.0));
                float facing = dot(view, n);
                vec3 rd = normalize(vec3(dot(view, right), view.y, abs(facing) + 1e-3));
                color = gullet(vec3(p, 0.0), rd, W, H, open, fed, ticks);
            }
        }
    }

    fragColor = apply_fog(vec4(color, 1.0), sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd,
            FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
