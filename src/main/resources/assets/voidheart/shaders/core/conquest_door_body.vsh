#version 330
#extension GL_ARB_separate_shader_objects : require

// Someone of the army seen on the far side of a conquest portal, or halfway through it.
//
// TextureMat takes a place from the camera to door space. Its last row, which is free, holds half the opening's width, its height, how far behind its plane
// all of it may lie and, in steps of a 200th, how much of the day is left, with how far the portal's light has dimmed after the point.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <voidheart:conquest_doorway.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

layout(location = 0) out vec3 place;
layout(location = 1) out vec4 vertexColor;
layout(location = 2) out vec2 texCoord0;
layout(location = 3) out vec3 normal;
layout(location = 4) flat out vec3 eye;
layout(location = 5) flat out vec4 door;
layout(location = 6) flat out float hurt;

void main() {
    door = vec4(TextureMat[0][3], TextureMat[1][3], TextureMat[2][3], TextureMat[3][3]);
    mat4 toDoor = TextureMat;
    toDoor[0][3] = toDoor[1][3] = toDoor[2][3] = 0.0;
    toDoor[3][3] = 1.0;
    mat4 seen = ProjMat * ModelViewMat * inverse(toDoor);
    place = (toDoor * vec4(Position, 1.0)).xyz;
    normal = mat3(toDoor) * Normal;
    eye = eyeOf(seen);
    vertexColor = Color;
    texCoord0 = UV0;
    // As the overlay's upper rows have whoever was struck just now
    hurt = UV1.y < 8 ? 1.0 : 0.0;
    gl_Position = behind(seen, seen * vec4(place, 1.0), door.z);
}
