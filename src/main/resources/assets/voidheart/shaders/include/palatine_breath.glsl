#ifndef VOIDHEART_PALATINE_BREATH_GLSL
#define VOIDHEART_PALATINE_BREATH_GLSL

// The halls' breath, as PalatineBreath works it out: waves of light running away from the Seat. A place's phase is how far behind the last front it
// lies, as a share of the period, taken from the camera's.

// travel: xy the way the waves run on x and z, z one over the wavelength, w the camera's phase
float breathPhase(vec2 offsetXZ, vec4 travel) {
    return fract(travel.w - dot(offsetXZ, travel.xy) * travel.z);
}

// shape: x the share over which the light swells before a front, y the share over which it ebbs after
float breathGlow(float phase, vec4 shape) {
    if (phase >= 1.0 - shape.x) {
        return smoothstep(1.0 - shape.x, 1.0, phase);
    }
    return 1.0 - smoothstep(0.0, shape.y, phase);
}

// Flares running out along the lines from places of their own, as PalatineFlares works them out
const int FLARES = 8;

// How bright a flare's light is so many blocks behind its front
float flareBehind(float blocks, vec4 shape) {
    return blocks < 0.0 ? smoothstep(-shape.x, 0.0, blocks) : exp(-blocks / shape.y);
}

// shape: x the blocks before a front the light swells over, y those behind it it ebbs over, z the share of its reach it runs undimmed, w how many
// flares there are; place: xyz from the camera, w how far they run; fronts: how far two have run, each with its strength after it
float flareGlow(vec3 offset, vec4 shape, vec4 place, vec4 fronts) {
    float far = distance(offset, place.xyz);
    if (far >= place.w) {
        return 0.0;
    }
    float near = 1.0 - smoothstep(shape.z, 1.0, far / place.w);
    return near * max(fronts.y * flareBehind(fronts.x - far, shape), fronts.w * flareBehind(fronts.z - far, shape));
}

// A pale green the lines whiten toward at the crest
const vec3 BREATH_CREST = vec3(0.62, 1.00, 0.78);

float brightest(vec3 color) {
    return max(color.r, max(color.g, color.b));
}

// A line of light as the breath swells it: brighter, then paler toward the crest's green, scaled back under full, or under the line's own peak where
// it is brighter still, so it keeps its hue rather than clipping to cyan, and is left as it is between waves.
// shape: z how much brighter at the crest, w how far toward the crest's green
vec3 breathe(vec3 line, float glow, vec4 shape) {
    vec3 hot = line * (1.0 + shape.z * glow);
    hot = mix(hot, BREATH_CREST * hot.g, shape.w * glow * glow);
    return hot / max(1.0, brightest(hot) / max(1.0, brightest(line)));
}

#endif
