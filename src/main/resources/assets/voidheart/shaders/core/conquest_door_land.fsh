#version 330
#extension GL_ARB_separate_shader_objects : require

// The land beyond a conquest portal: vanilla's own textures under a sun of its own, turning as it is steeped from the landing outward.

#include <voidheart:conquest_door.glsl>

uniform sampler2D Blocks;

layout(location = 0) in vec3 place;
layout(location = 1) in vec4 tint;
layout(location = 2) in float own;
layout(location = 3) flat in uvec4 marks;
layout(location = 4) flat in vec4 sprite;
layout(location = 5) flat in vec3 eye;
// Where it is seen, its land folded up, while all it is made of goes by its place on the flat
layout(location = 6) in vec3 lies;

layout(location = 0) out vec4 fragColor;

const uint GROUND = 0u;
const uint LEAF = 1u;
const uint WOOD = 2u;
const uint WINDOW = 4u;
const uint GLOW = 5u;
const uint CAMP = 6u;
const uint PUFF = 7u;

const vec3 NIGHT_LIGHT = vec3(0.30, 0.25, 0.46);
const vec3 DARK = vec3(0.075, 0.042, 0.125);
const vec3 PALE = vec3(0.235, 0.145, 0.355);
const vec3 VEIN = vec3(0.627, 0.42, 1.0);
const vec3 EMBER = vec3(1.0, 0.62, 0.26);
const float FRONT = 1.1;

vec2 onFace(vec3 at) {
    if (marks.y == 0u) return at.xz;
    if (marks.y == 1u) return vec2(at.z, -at.y);
    if (marks.y == 2u) return vec2(at.x, -at.y);
    return vec2(own, -at.y);
}

// A quarter of a block in from its face, so that two faces of a block turn together
vec3 within(vec3 at) {
    if (marks.y == 0u) at.y -= 0.02;
    else if (marks.y == 1u) at.x += marks.z == 1u ? 0.02 : -0.02;
    else if (marks.y == 2u) at.z -= 0.02;
    return (floor(at * 4.0) + 0.5) / 4.0;
}

float veined(vec2 at) {
    float one = abs(noise(vec2(at.x * 0.23 + 40.0, at.y * 0.16 + 7.0)) - 0.5);
    float other = abs(noise(vec2(at.x * 0.17 + 9.0, at.y * 0.21 + 70.0)) - 0.5);
    return 1.0 - step(0.028, min(one, other));
}

// The daylight left in it shows where it cracks, in lines half a block wide that come and go along their way
float border(vec2 cell) {
    return noise(cell * 0.055 + vec2(80.0, 3.0)) - 0.5;
}

float cracked(vec3 at) {
    float share = min(1.0, DoorHaul.y * 1.4);
    vec2 cell = (floor(at.xz * 2.0) + 0.5) * 0.5;
    float here = border(cell);
    if (length(cell) < 10.0 || abs(here) > 0.09) return 0.0;
    // How many blocks off it lies, however steeply the noise it follows climbs there
    float off = abs(here) / max(0.02, length(vec2(border(cell + vec2(1.0, 0.0)), border(cell + vec2(0.0, 1.0))) - here));
    // A step that it runs along would show all its height lit
    float wide = marks.y == 0u ? 0.3 + 0.45 * share : 0.12 + 0.2 * share;
    return step(off + noise(cell * 0.9) * 0.3, wide) * step(noise(cell * 0.28 + 31.0), 0.38 + 0.34 * share);
}

void main() {
    vec2 at = through(eye, lies);
    vec2 local = onFace(place);
    vec2 along = dFdx(local), over = dFdy(local);
    if (shut(at)) discard;

    float far = distance(eye, lies), lit = 0.0;
    vec3 colour;
    if (marks.x == PUFF) {
        if (marks.z == 1u) {
            float heat = clamp((place.y - floor(place.y)) * 1.2, 0.0, 1.0);
            colour = mix(vec3(1.0, 0.72, 0.36), vec3(0.95, 0.40, 0.11), heat);
        } else {
            colour = mix(vec3(0.16, 0.12, 0.24), vec3(0.62, 0.61, 0.63), DoorLand.y) * (marks.y == 0u ? 1.0 : marks.y == 2u ? 0.88 : 0.74);
        }
    } else {
        vec2 size = sprite.zw - sprite.xy;
        vec4 texel = textureGrad(Blocks, sprite.xy + clamp(fract(local), 0.005, 0.995) * size, along * size, over * size);
        if (texel.a < 0.5) discard;

        vec3 block = within(place);
        float from = length(block.xz * vec2(0.8, 1.0)), past = DoorLand.x - from;
        // Its raggedness only tells near the front, and is dear to work out for every pixel
        if (abs(past) < 6.0) past -= (noise(block.xz * 0.3) - 0.5) * 9.0;
        bool steeped = past > 0.0 && marks.x != CAMP;
        if (steeped && marks.x == LEAF) discard;

        float light = tint.a;
        if (marks.x == CAMP) {
            colour = texel.rgb * tint.rgb * light * mix(NIGHT_LIGHT * 1.5, vec3(1.0), DoorLand.y);
        } else if (!steeped) {
            colour = texel.rgb * tint.rgb * light * mix(NIGHT_LIGHT, vec3(1.0), DoorLand.y);
            if (marks.x == GLOW) colour = texel.rgb * 1.15;
            if (marks.x == WINDOW) {
                float burns = (1.0 - smoothstep(0.35, 0.75, DoorLand.y)) * step(0.35, grain(floor(block.xz) + floor(block.y) * 13.0));
                colour = mix(colour * 0.5, vec3(1.0, 0.76, 0.40), burns);
            }
        } else {
            float bright = dot(texel.rgb, vec3(0.34));
            colour = mix(DARK, PALE, clamp(bright * 1.25, 0.0, 1.0)) * (0.55 + 0.6 * light);
            if (marks.x == WOOD) colour *= 0.6;
            if (marks.x == GROUND) {
                float beat = 0.8 + 0.2 * sin(DoorNow.y * 0.9 - from * 0.35);
                colour = mix(colour, VEIN * mix(0.75, 1.0, grain(block.xz * 4.0)) * beat, veined(block.xz));
            }
        }
        // Where it is spreading the edge of it is alight
        if (marks.x != CAMP && past > -0.3 && past < FRONT && DoorLand.x > 0.5) colour = mix(colour, VEIN * 1.1, 0.75 * grain(floor(block.xz * 4.0) + 3.0));
        // The fires of the camp, as they reach the ground round them
        float fires = DoorLand.w <= 0.0 ? 0.0 : 1.0 / (1.0 + 0.35 * dot(place - vec3(-4.6, 1.2, -8.0), place - vec3(-4.6, 1.2, -8.0)))
                    + 1.0 / (1.0 + 0.35 * dot(place - vec3(4.4, 1.2, -8.0), place - vec3(4.4, 1.2, -8.0)));
        colour += texel.rgb * EMBER * fires * DoorLand.w * mix(0.75, 0.15, DoorLand.y);
    }
    if (marks.x == GROUND && DoorHaul.y > 0.0) {
        lit = cracked(place);
        colour = mix(colour, mix(vec3(1.0, 0.72, 0.36), vec3(1.0, 0.93, 0.70), grain(floor(place.xz * 2.0) + 3.0)), lit);
    }
    float fog = 1.0 - exp(-max(0.0, far - 12.0) * mix(0.016, 0.0085, DoorLand.y));
    colour = mix(colour, haze(), fog * (1.0 - 0.6 * lit));
    fragColor = vec4(surfaced(colour, at), 1.0);
}
