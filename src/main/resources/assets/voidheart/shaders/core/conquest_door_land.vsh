#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:projection.glsl>
#include <voidheart:conquest_door.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Tint;
layout(location = 2) in uvec4 Marks;
layout(location = 3) in float Own;
layout(location = 4) in vec4 Sprite;

layout(location = 0) out vec3 place;
layout(location = 1) out vec4 tint;
layout(location = 2) out float own;
layout(location = 3) flat out uvec4 marks;
layout(location = 4) flat out vec4 sprite;
layout(location = 5) flat out vec3 eye;
layout(location = 6) out vec3 lies;

const uint CAMP = 6u;
const uint PUFF = 7u;
// The camp's, which burn only once it stands
const uint FLAME = 1u;
const uint WISP = 2u;

// Smoke climbs and leans off with the wind, swelling as it goes; a flame leaps and shrinks
vec3 puffed(vec3 from, vec3 corner, float size, uint moves, float phase) {
    float along = fract(phase + DoorNow.y * (moves == FLAME ? 1.1 : moves == WISP ? 0.22 : 0.07));
    float beat = grain(vec2(phase * 91.0, floor(DoorNow.y * 6.0)));
    vec3 at = from;
    float grown;
    if (moves == FLAME) {
        at += vec3((beat - 0.5) * 0.18, along * 0.95, 0.0);
        grown = size * (1.0 - along) * 0.55 * DoorLand.w;
    } else if (moves == WISP) {
        at += vec3(along * along * 1.1 + sin(phase * 40.0 + DoorNow.y * 0.8) * 0.12, along * 2.6, 0.0);
        grown = size * (0.7 + along * 0.6) * (1.0 - smoothstep(0.5, 1.0, along)) * DoorLand.w;
    } else {
        at += vec3(along * along * 5.0 + sin(phase * 40.0 + DoorNow.y * 0.4) * 0.3, along * 11.0, 0.0);
        grown = size * (0.6 + along * 1.5) * (1.0 - smoothstep(0.7, 1.0, along));
    }
    return at + (corner - 0.5) * grown;
}

void main() {
    place = Position;
    tint = Tint;
    own = Own;
    marks = Marks;
    sprite = Sprite;
    if (Marks.x == PUFF) {
        place = puffed(Position, Tint.rgb, Tint.a, Marks.z, Own);
    } else if (Marks.x == CAMP) {
        float risen = smoothstep(0.0, 1.0, clamp((DoorLand.w * 6.0 - Own) / 1.5, 0.0, 1.0));
        place.y -= (1.0 - risen) * 5.0;
    }
    mat4 seen = ProjMat * DoorView;
    eye = eyeOf(seen);
    lies = folded(place);
    gl_Position = behind(seen, seen * vec4(lies, 1.0), DoorNow.z);
}
