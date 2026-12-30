#version 330
#extension GL_ARB_separate_shader_objects : require

// A breach's sky tentacle: its texture's tiles repeated along it, sixteen pixels to a block whatever its size, lit by its vertices and glowing red where a
// swallow passes. No fog. From afar, where many of its pixels fall in one of the screen's, it takes the mean of a few across it, or they would crawl.

uniform sampler2D Sampler0;

layout(location = 0) in vec2 lit;
layout(location = 1) in vec2 blocks;
layout(location = 2) flat in ivec2 tile;

layout(location = 0) out vec4 fragColor;

const int   TILE = 64;
const vec3  GLOW = vec3(0.86, 0.13, 0.07);
const int   TAPS = 4;

vec3 texel(vec2 at) {
    ivec2 p = ivec2(mod(floor(at), float(TILE)));
    return texelFetch(Sampler0, tile * TILE + p, 0).rgb;
}

void main() {
    vec2 at = blocks * 16.0;
    vec2 dx = dFdx(at), dy = dFdy(at);
    vec3 color;
    if (max(dot(dx, dx), dot(dy, dy)) <= 1.0)
        color = texel(at);
    else {
        color = vec3(0.0);
        for (int i = 0; i < TAPS; i++)
            for (int j = 0; j < TAPS; j++)
                color += texel(at + dx * ((float(i) + 0.5) / float(TAPS) - 0.5) + dy * ((float(j) + 0.5) / float(TAPS) - 0.5));
        color /= float(TAPS * TAPS);
    }
    // What glows keeps its pixels: the paler ones burn brighter
    float bright = 0.55 + 1.5 * color.r;
    fragColor = vec4(mix(color * lit.r, GLOW * bright, lit.g), 1.0);
}
