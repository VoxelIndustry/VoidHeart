#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:projection.glsl>
#include <voidheart:palatine_horizon.glsl>
#include <voidheart:palatine_breath.glsl>

layout(location = 0) in vec3 viewPos;
layout(location = 1) in vec3 worldPos;
layout(location = 2) flat in int face;
layout(location = 3) in float light;

layout(location = 0) out vec4 fragColor;

// Undersides catch the abyss' glow, and sides take some of it the deeper they hang
const vec3 UNDERLIT = vec3(0.022, 0.090, 0.064);
const float SIDE_UNDERLIT = 0.4;
const float ABYSS_TOP = -256.0;
const float ABYSS_DEPTH = 2048.0;
// The halls' lines as their filaments and grooves glow, low and mossy rather than bright
const vec3 LINE = vec3(0.20, 0.62, 0.42);
const float LINE_STRENGTH = 0.85;
// The Seat's stone holds a faint light of its own, its face toward the halls the most, and its lines burn brighter
const vec3 SEAT_STONE = vec3(0.016, 0.068, 0.048);
const vec3 SEAT_FACE = vec3(0.024, 0.095, 0.068);
const float SEAT_LINES = 2.6;
// The abyss below glows faintly, a little already at the horizon so what stands there shows against it; above is only black
const vec3 ABYSS_GLOW = vec3(0.030, 0.150, 0.100);
const float ABYSS_AT_HORIZON = 0.3;
const float HORIZON_EDGE = 0.15;
// Past the world's top and bottom the frame's lines fade over this many blocks as it runs out of sight
const float WORLD_TOP = 384.0;
const float WORLD_BOTTOM = -384.0;
const float FRAME_FADE = 4096.0;

// Sunk into the abyss, its murk swallows the glow and whatever stands in it alike, as it fogs the land
vec3 backdrop(vec3 dir) {
    float down = -dir.y;
    vec3 glow = ABYSS_GLOW * smoothstep(-0.02, HORIZON_EDGE, down) * mix(ABYSS_AT_HORIZON, 1.0, clamp(down, 0.0, 1.0));
    return mix(glow, HorizonFog.rgb, HorizonFog.a);
}

float depthAt(float distance) {
    vec4 clip = ProjMat * vec4(0.0, 0.0, -distance, 1.0);
    return clip.z / clip.w;
}

void main() {
    int kind = int(DrawTurn.z + 0.5);
    vec3 dir = normalize(worldPos);
    if (kind == KIND_BACKDROP) {
        fragColor = vec4(backdrop(dir), 1.0);
        gl_FragDepth = 0.0;
        return;
    }

    float ahead = -viewPos.z;
    float spherical = length(worldPos);
    float cylindrical = max(length(worldPos.xz), abs(worldPos.y));
    // How far past where the loaded land is wholly fogged: nearer, the land itself is drawn
    float beyond = max(spherical - HorizonReach.y, cylindrical - HorizonReach.z);
    if (ahead <= 0.0 || beyond < 0.0) {
        discard;
    }

    float worldY = worldPos.y + HorizonHaze.w;
    vec3 color = HorizonFog.rgb;
    float lines = LINE_STRENGTH;
    if (kind == KIND_SEAT) {
        // Its front is its local north, turned toward whoever looks
        color = face == 2 ? SEAT_FACE : face == 0 ? UNDERLIT : SEAT_STONE;
        lines *= SEAT_LINES;
    } else if (face == 0) {
        color = UNDERLIT;
    } else if (face >= 2) {
        color = mix(color, UNDERLIT, SIDE_UNDERLIT * smoothstep(ABYSS_TOP, ABYSS_TOP - ABYSS_DEPTH, worldY));
    }

    float comeIn = clamp(beyond / HorizonHaze.z, 0.0, 1.0);
    float past = max(worldY - WORLD_TOP, WORLD_BOTTOM - worldY);
    float runOut = kind == KIND_SEAT ? 1.0 : 1.0 - smoothstep(0.0, FRAME_FADE, past);
    // The breath swells the lines as a wave passes, as it does the land's
    float glow = breathGlow(breathPhase(worldPos.xz, HorizonBreath), HorizonBreathShape);
    color += breathe(LINE * (lines * light * comeIn * runOut), glow, HorizonBreathShape);

    float most = DrawTurn.w > 0.0 ? DrawTurn.w : HorizonHaze.y;
    float haze = min(most, 1.0 - exp(-beyond / HorizonHaze.x));
    fragColor = vec4(mix(mix(color, backdrop(dir), haze), HorizonFog.rgb, HorizonFog.a), 1.0);

    // The terrain's own depth out to the cut, then spread thinner with distance, still falling and never reaching the far end
    float cut = HorizonReach.w;
    gl_FragDepth = ahead <= cut ? depthAt(ahead) : depthAt(cut) * cut / ahead;
}
