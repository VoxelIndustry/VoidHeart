#ifndef VOIDHEART_CONQUEST_DOORWAY_GLSL
#define VOIDHEART_CONQUEST_DOORWAY_GLSL

// What is seen through a conquest portal is drawn where it truly lies but at the depth of its opening's plane, just behind it, so that whatever stands
// before the portal hides it and whatever stands behind it doesn't, while of itself the nearest is still seen. Door space is in blocks from the middle of
// the opening's sill, x to the right as one looks in, y up and z out toward whoever looks.

// The depth of the plane at a place on screen is a sum of its clip coordinates, and so is the one over the distance to it
vec4 behind(mat4 seen, vec4 clip, float slack) {
    mat3 plane = transpose(mat3(seen[0].xyw, seen[1].xyw, seen[3].xyw));
    mat3 solved = inverse(plane);
    vec3 depth = solved * vec3(seen[0].z, seen[1].z, seen[3].z);
    vec3 nearness = solved * vec3(0.0, 0.0, 1.0);
    clip.z = dot(depth, clip.xyw) + slack * (1.0 - dot(nearness, clip.xyw));
    return clip;
}

vec3 eyeOf(mat4 seen) {
    vec4 eye = inverse(seen) * vec4(0.0, 0.0, 1.0, 0.0);
    return eye.xyz / eye.w;
}

vec2 through(vec3 eye, vec3 place) {
    return eye.xy + (place.xy - eye.xy) * (eye.z / (eye.z - place.z));
}

float grain(vec2 cell) {
    vec3 p = fract(vec3(cell.xyx) * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise(vec2 at) {
    vec2 cell = floor(at), into = fract(at);
    into = into * into * (3.0 - 2.0 * into);
    return mix(mix(grain(cell), grain(cell + vec2(1.0, 0.0)), into.x), mix(grain(cell + vec2(0.0, 1.0)), grain(cell + vec2(1.0, 1.0)), into.x), into.y);
}

// The ragged dark of the edge a pixel lies in, and past it a broken line of violet: 0 for none, below it dark, above it lit
float edgeAt(vec2 at, vec2 opening) {
    vec2 pixel = (floor(at * 16.0) + 0.5) / 16.0;
    float left = pixel.x + opening.x, right = opening.x - pixel.x, up = opening.y - pixel.y;
    float inside = min(min(left, right), min(pixel.y, up));
    if (inside > 5.2 / 16.0) return -2.0;
    float width = (0.8 + 3.4 * noise(vec2((pixel.x + 3.0) * 2.1 + 5.0, pixel.y * 2.1))) / 16.0;
    if (inside == pixel.y) width *= 0.3;
    if (inside < width) return -1.0;
    if (inside < width + 1.0 / 16.0) return floor(noise(vec2(pixel.x * 2.3 + 11.0, pixel.y * 2.3)) * 4.0) / 4.0;
    return -2.0;
}

vec3 framed(vec3 colour, vec2 at, vec2 opening, float alarm) {
    float edge = edgeAt(at, opening);
    if (edge < -1.5) return colour;
    vec3 lit = mix(vec3(0.05 + 0.34 * edge, 0.02 + 0.16 * edge, 0.09 + 0.6 * edge), vec3(0.12 + 0.88 * edge, 0.02 + 0.30 * edge, 0.06 + 0.50 * edge), alarm);
    return edge < 0.0 ? vec3(0.012, 0.007, 0.02) : mix(colour, lit, 0.35 + 0.65 * edge);
}

float alarmed(float dims) {
    return smoothstep(0.0, 0.1, dims);
}

bool outside(vec2 at, vec2 opening) {
    return abs(at.x) > opening.x || at.y < 0.0 || at.y > opening.y;
}

#endif
