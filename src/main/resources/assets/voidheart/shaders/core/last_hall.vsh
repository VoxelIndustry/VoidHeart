#version 330
#extension GL_ARB_separate_shader_objects : require

#include <voidheart:last_hall.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Light;
layout(location = 2) in uvec4 Marks;

layout(location = 0) out vec3 place;
layout(location = 1) out vec4 light;
layout(location = 2) out vec2 onBlock;
layout(location = 3) out float open;
layout(location = 4) flat out uvec2 marks;

void main() {
    place = Position;
    light = Light * Light;
    onBlock = vec2(float(Marks.z & 15u), float(Marks.z >> 4)) * 0.5;
    open = float(Marks.w) / 255.0;
    marks = Marks.xy;
    gl_Position = HallView * vec4(Position, 1.0);
}
