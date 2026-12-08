#version 330
#extension GL_ARB_separate_shader_objects : require

// The view swimming near a singing crystal: the frame smeared along a slow circle and faintly doubled, stronger toward the edges of the screen,
// so the middle stays readable enough to fight in.

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform SingingBlur {
    // x: how strongly the song takes the player, 0 to 1, y: time in seconds
    vec4 Levels;
};

layout(location = 0) out vec4 fragColor;

const int TAPS = 8;
const float MAX_SMEAR = 0.012;
const float MAX_DOUBLE = 0.008;
const float DOUBLE_SHARE = 0.3;
const vec3 TINT = vec3(0.96, 0.92, 1.04);

void main() {
    float strength = clamp(Levels.x, 0.0, 1.0);
    float time = Levels.y;
    vec2 fromCenter = texCoord - 0.5;
    float edge = 0.35 + 0.65 * smoothstep(0.0, 0.5, length(fromCenter));
    vec2 aspect = vec2(OutSize.y / OutSize.x, 1.0);

    float angle = time * 1.7;
    vec2 smear = vec2(cos(angle), sin(angle)) * aspect * MAX_SMEAR * strength * edge;
    vec3 sum = vec3(0.0);
    for (int i = 0; i < TAPS; i++) {
        float t = float(i) / float(TAPS - 1) - 0.5;
        sum += texture(InSampler, texCoord + smear * t).rgb;
    }
    vec3 blurred = sum / float(TAPS);

    vec2 drift = vec2(sin(time * 0.9), cos(time * 1.3)) * aspect * MAX_DOUBLE * strength;
    vec3 ghost = texture(InSampler, texCoord + drift).rgb;
    vec3 result = mix(blurred, ghost, DOUBLE_SHARE * strength);
    result = mix(result, result * TINT, strength * 0.5);
    fragColor = vec4(result, 1.0);
}
