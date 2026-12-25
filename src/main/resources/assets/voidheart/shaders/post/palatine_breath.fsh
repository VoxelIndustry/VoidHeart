#version 330
#extension GL_ARB_separate_shader_objects : require

#include <voidheart:palatine_breath.glsl>

// The halls' breath on the loaded land: the lines of light swell as a wave or a flare reaches them and ebb after it, each pixel finding where it lies from the depth.
// Only the halls' green light is touched, picked by its hue; the horizon past where the land is wholly fogged breathes in its own shader.

// The keepers darkening the lines near them
const int SHADES = 8;

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 DepthSize;
};

layout(std140) uniform PalatineBreath {
    // From the screen and depth back to the offset from the camera
    mat4 InverseViewProjection;
    vec4 Travel;
    // z: how much brighter the lines are at the crest, w: how far toward a pale green they whiten
    vec4 Shape;
    // x: where the land is wholly fogged spherically, y: and cylindrically, z: how much of the lines the dark at the Seat's foot puts out
    vec4 Reach;
    // The flares running out from the confluences and fallen shards, as palatine_breath.glsl takes them
    vec4 FlareShape;
    vec4 FlarePlaces[FLARES];
    vec4 FlareFronts[FLARES];
    // x: how near a keeper the lines are out, y: how far off they are whole, z: how much of them is left, w: how many keepers there are
    vec4 ShadeShape;
    // xyz: where each is from the camera, w: how much of it is out of the stone
    vec4 Shades[SHADES];
};

layout(location = 0) out vec4 fragColor;

// How much a colour is the halls' lit green rather than its stone, fogged or not
float lit(vec3 color) {
    return smoothstep(0.06, 0.20, color.g - color.r) * smoothstep(0.18, 0.34, color.g);
}

void main() {
    vec4 color = texture(InSampler, texCoord);
    float depth = texture(DepthSampler, texCoord).r;
    float amount = lit(color.rgb);
    // The far end of the depth is 0: nothing drawn there
    if (depth <= 0.0 || amount <= 0.0) {
        fragColor = vec4(color.rgb, 1.0);
        return;
    }

    vec4 point = InverseViewProjection * vec4(texCoord * 2.0 - 1.0, depth, 1.0);
    vec3 offset = point.xyz / point.w;
    if (length(offset) > Reach.x || max(length(offset.xz), abs(offset.y)) > Reach.y) {
        fragColor = vec4(color.rgb, 1.0);
        return;
    }

    float glow = breathGlow(breathPhase(offset.xz, Travel), Shape);
    for (int n = 0; n < int(FlareShape.w); n++) {
        glow = max(glow, flareGlow(offset, FlareShape, FlarePlaces[n], FlareFronts[n]));
    }
    float left = 1.0 - Reach.z;
    for (int n = 0; n < int(ShadeShape.w); n++) {
        float dark = 1.0 - smoothstep(ShadeShape.x, ShadeShape.y, distance(offset, Shades[n].xyz));
        left = min(left, 1.0 - (1.0 - ShadeShape.z) * dark * Shades[n].w);
    }
    fragColor = vec4(mix(color.rgb, breathe(color.rgb, glow * left, Shape) * left, amount), 1.0);
}
