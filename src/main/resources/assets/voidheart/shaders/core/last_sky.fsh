#version 330
#extension GL_ARB_separate_shader_objects : require

// What lies beyond the windows of the last scene's hall, in pixels as large as the sun's and a handful of flat colours: clouds of far light, and a dark body
// whose weight bends them round it, with what it has taken turning about it in a disc, the far side of which is seen over its top.

#include <voidheart:last_hall.glsl>

layout(location = 0) in vec3 place;
layout(location = 1) in vec4 light;
layout(location = 2) in vec2 onBlock;
layout(location = 3) in float open;
layout(location = 4) flat in uvec2 marks;

layout(location = 0) out vec4 fragColor;

// Pixels across a slope of one
const float PIXELS = 72.0;
const float TILT = 0.20, FLAT = 0.24;
const float DISC_IN = 1.45, DISC_OUT = 3.3;
const float HALO_IN = 1.14, HALO_OUT = 1.72;

const int SHADES = 6;
const vec3 ROSE[SHADES] = vec3[](vec3(0.022, 0.012, 0.046), vec3(0.058, 0.028, 0.120), vec3(0.120, 0.050, 0.220), vec3(0.230, 0.082, 0.330), vec3(0.420, 0.140, 0.430), vec3(0.680, 0.270, 0.540));
const vec3 TEAL[SHADES] = vec3[](vec3(0.016, 0.014, 0.046), vec3(0.036, 0.036, 0.120), vec3(0.062, 0.080, 0.220), vec3(0.090, 0.150, 0.330), vec3(0.130, 0.260, 0.440), vec3(0.240, 0.460, 0.580));
const vec3 DISC[4] = vec3[](vec3(0.330, 0.090, 0.430), vec3(0.720, 0.200, 0.520), vec3(0.960, 0.520, 0.680), vec3(1.000, 0.920, 0.930));

float clouds(vec2 at) {
    return noise(at) * 0.58 + noise(at * 2.1 + 17.3) * 0.28 + noise(at * 4.3 + 5.1) * 0.14;
}

vec3 farLight(vec2 at) {
    float drift = HallNow.x * 0.010;
    vec2 wide = at * 3.6 + 5.0;
    float mass = clouds(wide + clouds(wide * 0.8 + 3.1 + drift) * 1.8);
    int level = int(clamp((mass - 0.24) * 11.5, 0.0, float(SHADES) - 0.5));
    return at.x + (noise(wide * 0.8 + 40.0) - 0.5) * 0.8 < 0.0 ? ROSE[level] : TEAL[level];
}

vec3 star(vec2 cell) {
    float one = grain(cell);
    if (one < 0.985) return vec3(0.0);
    float bright = grain(cell + 13.0);
    return mix(vec3(0.74, 0.80, 1.0), vec3(1.0, 0.82, 0.90), grain(cell + 29.0)) * (0.25 + 0.65 * bright * bright);
}

vec3 heated(float heat, float turn) {
    return DISC[int(clamp(heat * 3.6 + (noise(vec2(turn * 1.6 + HallNow.x * 0.25, 3.0)) - 0.5) * 1.1, 0.0, 3.0))];
}

void main() {
    vec3 eye = HallEye.xyz, way = place - eye, toHole = HallHole.xyz - eye;
    float shown = place.x < -21.0 ? HallPanes.x : place.x < -13.0 ? HallPanes.y : place.x < 13.0 ? HallLit.x : place.x < 21.0 ? HallPanes.z : HallPanes.w;

    vec2 cell = floor(way.xy / way.z * PIXELS), middle = floor(toHole.xy / toHole.z * PIXELS + 0.5);
    float radius = HallHole.w / toHole.z * PIXELS;
    vec2 from = (cell + 0.5 - middle) / radius;
    float away = length(from);

    vec2 bent = from * (1.0 - min(1.0, 1.5 / (away * away)) * smoothstep(6.0, 2.0, away));
    vec3 colour = farLight((middle + bent * radius) / PIXELS);
    if (away > 2.0) colour += star(cell);
    if (away < 1.0) colour = vec3(0.0);
    else if (away < 1.0 + 1.1 / radius) colour = DISC[3];
    else if (away > HALO_IN && away < HALO_OUT - 0.25 * step(from.y, 0.0))
        colour = heated(1.0 - (away - HALO_IN) / (HALO_OUT - HALO_IN), atan(from.y, from.x));

    vec2 on = mat2(cos(TILT), sin(TILT), -sin(TILT), cos(TILT)) * from;
    float ring = length(vec2(on.x, on.y / FLAT));
    if (ring > DISC_IN && ring < DISC_OUT && (on.y < 0.0 || away > 1.0))
        colour = heated(1.0 - (ring - DISC_IN) / (DISC_OUT - DISC_IN), atan(on.y / FLAT, on.x));
    fragColor = vec4(aired(colour * shown, eye, place, 0.3), 1.0);
}
