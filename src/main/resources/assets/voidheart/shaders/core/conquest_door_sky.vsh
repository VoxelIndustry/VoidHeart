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
layout(location = 1) flat out vec3 eye;

void main() {
    // The whole of the opening, whatever its size
    place = vec3(Position.x * DoorOpening.x, Position.y * DoorOpening.y, 0.0);
    mat4 seen = ProjMat * DoorView;
    eye = eyeOf(seen);
    vec4 clip = seen * vec4(place, 1.0);
    // As far behind the plane as anything seen through it can lie
    clip.z -= DoorNow.z;
    gl_Position = clip;
}
