#version 330
#extension GL_ARB_separate_shader_objects : require

// What grows at the Seat's foot, lit by no light but its own since it is fought in the dark. Its body is a hole in the world: stars at several depths held to
// the screen, told from the dark behind it by a pale rim along its edges, and while a limb is soft by veins beating in it. Its crystal is near-black glass in
// facets that catch a cold sheen as the eye moves, its edges brighter.
//
// Colour: r how soft it is, g how strongly its edges show, b how far it is whitened, a how much of it is there.
// Sampler0 tiles every 8 blocks: r its veins, g the order it dissolves in, b the crystal's facets. DissolveMaskSampler is the end portal's stars.

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>

uniform sampler2D Sampler0;
uniform sampler2D DissolveMaskSampler;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 6) in vec2 facePos;
layout(location = 7) in vec4 screenPos;
layout(location = 8) in vec3 viewPos;
layout(location = 9) in vec3 faceNormal;
layout(location = 10) in vec2 faceSize;
layout(location = 11) in float crystal;
layout(location = 12) in vec4 outline;

layout(location = 0) out vec4 fragColor;

const vec3  DEEP        = vec3(0.010, 0.007, 0.022);
const vec3  NEAR_STARS  = vec3(0.62, 0.58, 0.90);
const vec3  FAR_STARS   = vec3(0.10, 0.08, 0.24);
const int   LAYERS      = 5;
const float NEAR_SCALE  = 1.6;
const float FAR_SCALE   = 4.5;
const float DRIFT       = 1.0;
const float TURN        = 2.39996;
const float STAR_GAIN   = 2.4;

const float SPAN        = 8.0;
// The rim: how wide in blocks, never thinner on screen than a pixel, and how much of an edge inside the outline shows, and its colours on the body, on a soft limb
// and on crystal
const float RIM         = 0.0625;
const float INNER_BODY    = 0.10;
const float INNER_CRYSTAL = 0.38;
const vec3  RIM_BODY    = vec3(0.50, 0.44, 0.84);
const vec3  RIM_SOFT    = vec3(0.96, 0.80, 1.00);
const vec3  RIM_CRYSTAL = vec3(0.40, 0.42, 0.62);
// The veins: their colour, how often they beat in ticks, a whole number of times a day so the wrap of GameTime never jumps, and how much of the colour a
// soft limb is flushed with
const vec3  VEINS       = vec3(0.86, 0.62, 1.00);
const float BEAT        = 32.0;
const float FLUSH       = 0.09;
// The crystal's facets, darkest and palest, and the cold sheen they catch
const vec3  GLASS_DARK  = vec3(0.014, 0.012, 0.032);
const vec3  GLASS_PALE  = vec3(0.150, 0.130, 0.250);
const vec3  SHEEN       = vec3(0.46, 0.52, 0.80);
const vec3  SHEEN_FROM  = vec3(0.30, 0.90, 0.30);
const vec3  WHITE       = vec3(0.93, 0.88, 1.00);

vec3 stars() {
    vec2 screen = screenPos.xy / screenPos.w;
    screen.x *= ScreenSize.x / max(ScreenSize.y, 1.0);
    vec3 color = DEEP;
    for (int i = 0; i < LAYERS; i++) {
        float depth = float(i) / float(LAYERS - 1);
        float angle = float(i) * TURN;
        mat2 turn = mat2(cos(angle), -sin(angle), sin(angle), cos(angle));
        vec2 shift = vec2(float(i) * 0.371, float(i) * 0.713 + GameTime * DRIFT * (1.0 - 0.7 * depth));
        color += texture(DissolveMaskSampler, turn * (screen * mix(NEAR_SCALE, FAR_SCALE, depth)) + shift).rgb * mix(NEAR_STARS, FAR_STARS, depth) * STAR_GAIN / float(LAYERS);
    }
    return color;
}

void main() {
    // Taken before anything is discarded
    vec2 pixel = fwidth(facePos);
    vec2 grid = (floor(facePos * 16.0) + 0.5) / 16.0;
    vec4 cells = texture(Sampler0, grid / SPAN);
    vec2 wide = max(vec2(RIM), pixel);
    vec2 low = 1.0 - smoothstep(wide, wide + pixel, facePos);
    vec2 high = 1.0 - smoothstep(wide, wide + pixel, faceSize - facePos);
    // Its outline in full, the edges inside it only hinted at
    float inner = mix(INNER_BODY, INNER_CRYSTAL, crystal);
    vec4 edges = vec4(low.x, high.x, low.y, high.y) * mix(vec4(inner, inner, inner * 0.6, inner * 0.6), vec4(1.0), outline);
    float rim = max(max(edges.x, edges.y), max(edges.z, edges.w)) * vertexColor.g;

    if (vertexColor.a < 0.999 && cells.g >= vertexColor.a) {
        discard;
    }
    float soft = vertexColor.r;
    float ticks = GameTime * 24000.0;
    float beat = fract(ticks / BEAT);
    float pulse = 0.45 + 0.55 * max(exp(-beat * 9.0), 0.7 * exp(-abs(beat - 0.28) * 12.0));

    vec3 color;
    if (crystal > 0.5) {
        vec3 eye = normalize(-viewPos);
        vec3 normal = normalize(faceNormal);
        normal = dot(normal, eye) < 0.0 ? -normal : normal;
        float facing = 0.45 + 0.55 * clamp(normal.y * 0.5 + 0.5 + normal.x * 0.18, 0.0, 1.0);
        float sheen = pow(max(dot(reflect(-eye, normalize(normal + (cells.b - 0.5) * 0.35)), normalize(SHEEN_FROM)), 0.0), 7.0);
        color = mix(GLASS_DARK, GLASS_PALE, cells.b * facing) + SHEEN * sheen * (0.16 + 0.34 * cells.b);
        color += stars() * 0.22;
        color = mix(color, RIM_CRYSTAL * (0.55 + 0.6 * facing), rim);
    } else {
        color = stars();
        color += VEINS * (FLUSH * soft * pulse);
        color = mix(color, VEINS, cells.r * soft * (0.35 + 0.65 * pulse));
        color = mix(color, mix(RIM_BODY, RIM_SOFT, soft * pulse), rim);
    }
    // Where it is coming apart its edge burns pale
    if (vertexColor.a < 0.999) {
        color = mix(color, WHITE, 0.7 * (1.0 - smoothstep(0.0, 0.10, vertexColor.a - cells.g)));
    }
    color = mix(color, WHITE, vertexColor.b);
    fragColor = apply_fog(vec4(color, 1.0), sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd,
                          FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
