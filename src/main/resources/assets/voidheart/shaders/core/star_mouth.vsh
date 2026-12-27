#version 330
#extension GL_ARB_separate_shader_objects : require

// Vanilla's entity vertex stage, unpacking the star a nursery's mouth shows from what the format has room for, the same at every corner:
// the colour its heat, weight, voice and brightness; UV0 the colours of its two sins, each a whole number; UV1 the corner's place from the mouth's
// middle in 64ths of a block; UV2 how it trembles with its sins' steps over that, and its radius in 1024ths of a block; the normal's x its
// seed, y how far it is kindled and z how white it burns. Its marks also tell a seed from a star, and one hung where a seed is; a seed's colour is the
// lance's beam instead, from where to where it runs under the glass and how many pixels wide.

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:globals.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec2 mouthPos;
layout(location = 3) out vec3 viewPos;
layout(location = 4) flat out vec4 traits;
layout(location = 5) flat out vec4 stainA;
layout(location = 6) flat out vec4 stainB;
layout(location = 7) flat out vec3 body;
layout(location = 8) flat out vec4 kindling;
layout(location = 9) flat out vec3 beam;

// How far a trembling star shivers, in blocks, and how fast
const float SHIVER      = 0.06;
const float SHIVER_RATE = 1.7;

vec3 unpacked(float whole) {
    return mod(floor(vec3(whole / 65536.0, whole / 256.0, whole)), 256.0) / 255.0;
}

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    mouthPos = vec2(UV1) / 64.0;
#ifdef STAGED
    // In a picture of a screen the eye is given, from the middle of the glass, and there is no fog
    sphericalVertexDistance = 0.0;
    cylindricalVertexDistance = 0.0;
    viewPos = vec3(mouthPos.x, 0.0, mouthPos.y) - TextureMat[3].xyz;
#else
    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    viewPos = Position;
#endif
    bool seed = ((UV2.x >> 12) & 1) == 1;
    traits = seed ? vec4(0.0, 0.0, 0.0, 1.0) : vec4(Color.rgb * 2.0 - 1.0, Color.a);
    beam = seed ? vec3(Color.rg, floor(Color.b * 255.0 + 0.5)) : vec3(0.0);
    kindling = vec4(seed ? 1.0 : 0.0, Normal.y, Normal.z, float((UV2.x >> 13) & 1));
    stainA = vec4(unpacked(UV0.x), float((UV2.x >> 8) & 3));
    stainB = vec4(unpacked(UV0.y), float((UV2.x >> 10) & 3));
    float tremble = float(UV2.x & 255) / 255.0;
    float ticks = GameTime * 24000.0;
    float shiver = sin(ticks * SHIVER_RATE) * 0.6 + sin(ticks * SHIVER_RATE * 2.3 + 1.0) * 0.4;
#ifdef TORN
    // It tells how the tear stands instead
    shiver = 0.0;
#endif
    body = vec3(float(UV2.y) / 1024.0 + tremble * shiver * SHIVER, tremble, Normal.x);
}
