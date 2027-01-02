#version 330
#extension GL_ARB_separate_shader_objects : require

#include <voidheart:conquest_doorway.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec3 place;
layout(location = 1) in vec4 vertexColor;
layout(location = 2) in vec2 texCoord0;
layout(location = 3) in vec3 normal;
layout(location = 4) flat in vec3 eye;
layout(location = 5) flat in vec4 door;
layout(location = 6) flat in float hurt;

layout(location = 0) out vec4 fragColor;

const vec3 SUN = vec3(-0.47, 0.71, 0.52);
const vec3 HURT = vec3(0.86, 0.12, 0.10);
const vec3 NIGHT_LIGHT = vec3(0.42, 0.36, 0.6);

void main() {
    vec4 texel = texture(Sampler0, texCoord0);
    vec2 at = through(eye, place);
    if (texel.a < 0.1 || outside(at, door.xy)) discard;
    vec3 out_ = normalize(gl_FrontFacing ? normal : -normal);
    float light = 0.52 + 0.48 * max(dot(out_, SUN), 0.0);
    vec3 colour = texel.rgb * vertexColor.rgb * light * mix(NIGHT_LIGHT, vec3(1.0), floor(door.w) / 200.0);
    float dims = fract(door.w);
    colour = mix(colour, HURT, hurt * 0.3) * (1.0 - dims);
    fragColor = vec4(framed(colour, at, door.xy, alarmed(dims)), 1.0);
}
