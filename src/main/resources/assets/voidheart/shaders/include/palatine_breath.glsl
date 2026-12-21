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
