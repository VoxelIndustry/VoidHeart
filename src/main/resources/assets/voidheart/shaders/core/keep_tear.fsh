#version 330
#extension GL_ARB_separate_shader_objects : require

// A keep's tear: a tall, narrow slit hanging in its top chamber, cut cold and clean where the flesh's is torn, drawn in the world's sixteen pixels a
// block. A thin pale rim, then violet-black depth with cold stars hanging at three depths behind it, each layer shifting with the eye. As the suture
// is paid, Contravoid stitches cross it a pair at a time from its ends inward, each drawn across from one side, the newest bright while it pours, and
// the slit narrows under them.
//
// Slit space, in blocks: x across the slit from its middle, y up from its foot.
// Vertex color: red how open it still is (1 until it draws shut), green the share of its suture paid, blue whether it pours now.
// Sampler0 is the iron of the bands holding it, faintly in its rim.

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

// The slit: how pointed its ends, how jagged its edge in pixels, how much it narrows once all stitched, and its slow breath
const float LENS_POWER   = 0.55;
const float JAG          = 1.0;
const float NARROWED     = 0.45;
const float BREATH       = 0.03;
const float BREATH_SPEED = 0.03;

const vec3 RIM        = vec3(0.400, 0.360, 0.560);
const vec3 RIM_INNER  = vec3(0.120, 0.085, 0.200);
const vec3 DEEP       = vec3(0.018, 0.012, 0.040);
const vec3 DEEP_SHEEN = vec3(0.060, 0.040, 0.110);
const vec3 STAR       = vec3(0.860, 0.840, 1.000);
const vec3 STAR_DIM   = vec3(0.420, 0.380, 0.640);
// The star layers' depths behind the slit in blocks, how thick each is with stars and how big each star's cell is in pixels
const vec3 DEPTHS     = vec3(0.6, 1.8, 4.5);
const vec3 STAR_CHANCE = vec3(0.020, 0.030, 0.045);
const vec3 STAR_CELL  = vec3(1.0, 1.0, 1.0);

// The stitches: how many cross it, how steep each lies, and how many pixels each pierces past the edge
const float STITCHES     = 14.0;
const float SLANT        = 0.22;
const float STITCH_REACH = 2.0;
const vec3  STITCH       = vec3(0.760, 0.600, 0.950);
const vec3  STITCH_LIT   = vec3(0.950, 0.900, 1.000);
const vec3  STITCH_SHADE = vec3(0.470, 0.340, 0.660);
const vec3  PIERCE       = vec3(0.300, 0.250, 0.400);

float hash(vec2 p) {
    return fract(sin(dot(p + seedBits * 0.013, vec2(127.1, 311.7))) * 43758.5453);
}

// The slit's half width at a height, in blocks, before it narrows or closes
float slitHalf(float y, float W, float H, float ticks) {
    float s = clamp(y / H, 0.0, 1.0);
    float breath = sin(ticks * BREATH_SPEED + s * 2.0) * BREATH * W;
    return 0.5 * W * pow(sin(PI * s), LENS_POWER) + breath;
}

vec3 depths(vec2 p, vec3 rd, float ticks) {
    vec3 color = mix(DEEP, DEEP_SHEEN, 0.5 + 0.5 * sin(p.y * 1.3 + ticks * 0.01) * 0.6);
    for (int layer = 2; layer >= 0; layer--) {
        float depth = DEPTHS[layer];
        vec2 at = p + rd.xy / max(rd.z, 0.15) * depth;
        vec2 cell = floor(at * PX / STAR_CELL[layer]);
        float star = hash(cell + float(layer) * 57.0);
        if (star < STAR_CHANCE[layer]) {
            float twinkle = 0.55 + 0.45 * sin(ticks * 0.07 + star * 700.0);
            float far = 1.0 - float(layer) * 0.28;
            color = mix(color, (twinkle > 0.75 ? STAR : STAR_DIM) * far, twinkle * far);
        }
    }
    return color;
}

void main() {
    float ticks = GameTime * 24000.0;
    float open = vertexColor.r;
    float sutured = vertexColor.g;
    float pouring = vertexColor.b;
    float W = tearSize.x;
    float H = tearSize.y;
    if (open <= 0.0)
        discard;

    vec2 texel = floor(tearPos * PX);
    vec2 p = (texel + 0.5) / PX;
    if (p.y <= 0.0 || p.y >= H)
        discard;
    float jag = floor(hash(vec2(texel.y, p.x < 0.0 ? 1.0 : 2.0)) * (JAG + 1.0)) / PX;
    float full = slitHalf(p.y, W, H, ticks);
    float halfW = max(0.0, (full - jag) * (1.0 - NARROWED * sutured) * open);
    float edge = halfW - abs(p.x);

    // The stitches, a pair at a time from the ends inward
    float pairs = STITCHES * 0.5;
    float laid = sutured * pairs;
    float row = (p.y / H) * STITCHES;
    float k = floor(row);
    bool stitched = false;
    vec3 stitchColor = vec3(0.0);
    for (float near = -1.0; near <= 1.0; near += 1.0) {
        float kk = k + near;
        if (kk < 0.0 || kk >= STITCHES)
            continue;
        float yk = (kk + 0.5) / STITCHES * H;
        float slope = mod(kk, 2.0) < 1.0 ? SLANT : -SLANT;
        float rowAt = yk + slope * p.x;
        if (abs(p.y - rowAt) >= 0.5 / PX)
            continue;
        float fromMiddle = abs(kk + 0.5 - pairs);
        float rank = pairs - 0.5 - fromMiddle;
        if (rank >= laid)
            continue;
        float reach = max(0.0, (slitHalf(yk, W, H, ticks) * (1.0 - NARROWED * sutured) * open)) + STITCH_REACH / PX;
        if (abs(p.x) > reach)
            continue;
        // The stitch being drawn now crosses from one side, the upper ones from the left, the lower from the right
        float drawn = clamp(laid - rank, 0.0, 1.0);
        float along = (kk + 0.5 < pairs ? reach - p.x : reach + p.x) / (2.0 * reach);
        if (along > drawn)
            continue;
        stitched = true;
        bool newest = drawn < 1.0;
        bool past = abs(p.x) > reach - STITCH_REACH / PX + 0.5 / PX;
        if (past)
            stitchColor = PIERCE;
        else if (newest && pouring > 0.0)
            stitchColor = mix(STITCH, STITCH_LIT, 0.6 + 0.4 * sin(ticks * 0.6));
        else
            stitchColor = hash(texel + 3.0) > 0.7 ? STITCH_SHADE : STITCH;
        break;
    }

    vec3 color;
    if (stitched) {
        color = stitchColor;
    } else {
        if (edge <= 0.0)
            discard;
        if (edge < 1.0 / PX) {
            color = mix(RIM, texture(Sampler0, fract(p)).rgb, 0.25);
        } else if (edge < 2.0 / PX) {
            color = RIM_INNER;
        } else {
            vec3 n = normalize(faceNormal);
            vec3 right = vec3(n.z, 0.0, -n.x);
            vec3 view = normalize(viewPos - right * (tearPos.x - p.x) - vec3(0.0, tearPos.y - p.y, 0.0));
            float facing = dot(view, n);
            vec3 rd = normalize(vec3(dot(view, right), view.y, abs(facing) + 1e-3));
            color = depths(p, rd, ticks);
        }
    }

    fragColor = apply_fog(vec4(color, 1.0), sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd,
            FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
