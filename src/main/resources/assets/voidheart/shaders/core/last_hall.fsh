#version 330
#extension GL_ARB_separate_shader_objects : require

// The last scene's hall, in the game's own blocks, lit by the light worked out for each corner as it was built.

#include <voidheart:last_hall.glsl>

uniform sampler2D Blocks;

layout(location = 0) in vec3 place;
layout(location = 1) in vec4 light;
layout(location = 2) in vec2 onBlock;
layout(location = 3) in float open;
layout(location = 4) flat in uvec2 marks;

layout(location = 0) out vec4 fragColor;

const uint PALE = 0u;
const uint CARVED = 2u;
const uint GOLD = 5u;
const uint VELVET = 6u;
const uint GLOBE = 7u;

// West, east, down, up, north, south, as the game shades them
const float SHADES[6] = float[](0.6, 0.6, 0.5, 1.0, 0.8, 0.8);
const float TEXELS = 16.0;
// Gold darkens toward red, or it turns green in the dark
const vec3 IN_SHADE = vec3(0.36, 0.20, 0.10), IN_LIGHT = vec3(1.06, 0.98, 0.90);

vec3 picture(uint stuff, vec2 at) {
    vec4 sprite = HallSprites[stuff * 2u + (marks.y / 2u == 1u ? 1u : 0u)];
    vec2 wide = sprite.zw - sprite.xy;
    return textureGrad(Blocks, sprite.xy + clamp(at, 0.01, 0.99) * wide, dFdx(onBlock) * wide, dFdy(onBlock) * wide).rgb;
}

vec3 picture(uint stuff) {
    return picture(stuff, onBlock);
}

// Four looks a pixel, or what is cut in the stone swirls as the view goes by
vec3 evened(uint stuff) {
    vec2 across = dFdx(onBlock), up = dFdy(onBlock);
    return 0.25 * (picture(stuff, onBlock + 0.125 * across + 0.375 * up) + picture(stuff, onBlock - 0.125 * across - 0.375 * up)
            + picture(stuff, onBlock + 0.375 * across - 0.125 * up) + picture(stuff, onBlock - 0.375 * across + 0.125 * up));
}

// The game's quartz is all but one shade, so what is cut in it would be lost in a hall this dark
vec3 stone() {
    vec3 seen = evened(marks.x);
    vec2 texels = fwidth(onBlock) * TEXELS;
    float off = (dot(seen, vec3(0.30, 0.59, 0.11)) - 0.905) * (1.0 - smoothstep(0.9, 2.2, max(texels.x, texels.y)));
    return marks.x > CARVED ? seen : clamp(vec3(0.90, 0.88, 0.90) + off * (marks.x == PALE ? 2.6 : 5.5) * vec3(1.0, 1.05, 0.85), 0.25, 1.0);
}

vec3 lit(float shade) {
    vec3 air = mix(vec3(0.440, 0.405, 0.530), vec3(0.380, 0.348, 0.470), smoothstep(20.0, 120.0, place.z)) * (0.25 + 0.75 * dot(HallLit, vec4(0.5, 0.25, 0.25, 0.0)));
    // What the floor throws back up, so that no wall or column is one shade from foot to top
    air *= 0.72 + 0.50 * exp(-max(place.y, 0.0) / 9.0);
    return air * open * shade + light.x * HallLit.x * MIDDLE_HUE + light.y * HallLit.y * LOW_HUE + light.z * HallLit.z * HIGH_HUE + light.w * HallLit.w * FALLING_HUE;
}

// A spark on one of its pixels now and then, lighting the four beside it
float glint(vec2 texel) {
    float one = grain(texel + float(marks.y) * 17.0);
    if (one < 0.9985) return 0.0;
    float beat = fract(HallNow.x * (0.10 + 0.14 * grain(texel + 5.0)) + grain(texel + 11.0));
    return step(beat, 0.10);
}

vec3 gold(float shade) {
    vec2 across = marks.y < 2u ? place.zy : marks.y < 4u ? place.xz : place.xy;
    vec2 texel = floor(across * TEXELS * 0.5);
    float sweep = fract((texel.x * 0.55 + texel.y) * 0.0056 - HallNow.x * 0.055);
    float shines = (sweep < 0.05 ? 0.16 : 0.0) * open;
    float spark = glint(texel);
    spark = max(spark, 0.5 * max(max(glint(texel + vec2(1, 0)), glint(texel - vec2(1, 0))), max(glint(texel + vec2(0, 1)), glint(texel - vec2(0, 1)))));
    float falls = light.w * HallLit.w * 0.45 + dot(light.xyz * HallLit.xyz, vec3(0.8, 0.5, 0.5));
    float value = min(1.0, (0.20 + 0.75 * open) * shade + falls);
    return mix(picture(GOLD) * (mix(IN_SHADE, IN_LIGHT, value) + shines), vec3(1.0, 0.98, 0.85), spark);
}

vec3 globe(uint number, float shade) {
    vec2 at = floor((marks.y < 2u ? place.zy : marks.y < 4u ? place.xz : place.xy) * 4.0);
    float land = noise(at * 0.42 + float(number) * 9.0 + float(marks.y) * 31.0);
    float cloud = step(0.70, noise(vec2(at.x * 0.3 - floor(HallNow.x * 1.5) * 0.3, at.y * 1.1) + float(number) * 5.0));
    vec3 hue = HallHues[number].rgb * (land > 0.5 ? 1.0 : 0.62);
    return mix(hue, vec3(0.93, 0.92, 0.97), cloud * 0.8) * min(1.0, (0.35 + 0.65 * open) * shade + 0.4 * light.w * HallLit.w);
}

void main() {
    float shade = SHADES[marks.y];
    vec3 colour = marks.x >= GLOBE ? globe(marks.x - GLOBE, shade) * HallNow.z
            : marks.x == GOLD ? gold(shade) * HallNow.z
            : marks.x == VELVET ? picture(VELVET) * (lit(shade) * 1.3 + 0.35 * open) * HallNow.z
            : stone() * lit(shade) * HallNow.y;
    fragColor = vec4(aired(colour, HallEye.xyz, place, 1.0), 1.0);
}
