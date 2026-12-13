#version 330
#extension GL_ARB_separate_shader_objects : require

// A breach's sky tentacle: the block atlas's rapture sprites shaded by its vertex colour, cut out where the sprite is clear, and no fog.

uniform sampler2D Sampler0;

layout(location = 0) in vec4 vertexColor;
layout(location = 1) in vec2 texCoord0;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0);
    if (color.a < 0.1)
        discard;
    fragColor = vec4(color.rgb * vertexColor.rgb, 1.0);
}
