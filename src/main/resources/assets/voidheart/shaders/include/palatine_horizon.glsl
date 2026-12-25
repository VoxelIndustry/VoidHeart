#ifndef VOIDHEART_PALATINE_HORIZON_GLSL
#define VOIDHEART_PALATINE_HORIZON_GLSL

#include <voidheart:palatine_breath.glsl>

layout(std140) uniform HorizonFrame {
    // The camera's turn, as the terrain's model view
    mat4 HorizonView;
    // x: how far off the terrain's own depth is matched, the horizon's falling from there as one over its distance; y: where the land is wholly
    // fogged spherically, z: and cylindrically; w: unused
    vec4 HorizonReach;
    // x: blocks over which the haze thickens, y: the most of it, z: blocks over which the lines come in past the land, w: the camera's height
    vec4 HorizonHaze;
    // rgb: the fog's colour, which the land is wholly fogged to and the masses take; a: how much of the horizon the abyss's murk has swallowed
    vec4 HorizonFog;
    // The halls' breath: xy the way its waves run, z one over their wavelength, w the camera's phase
    vec4 HorizonBreath;
    // x, y: the shares over which the light swells and ebbs; z, w: how much brighter the lines grow and how much pale light they take on at the crest
    vec4 HorizonBreathShape;
    // The flares running out from the confluences and fallen shards, as palatine_breath.glsl takes them
    vec4 FlareShape;
    vec4 FlarePlaces[FLARES];
    vec4 FlareFronts[FLARES];
};

layout(std140) uniform HorizonDraw {
    // xyz: the mesh's origin from the camera, w: blocks to a unit of its positions
    vec4 DrawOffset;
    // xy: the way the mesh's +z points, on x and z; z: 0 a cell, 1 the Seat, 2 the abyss behind; w: its own most haze, or 0
    vec4 DrawTurn;
};

const int KIND_CELL = 0;
const int KIND_SEAT = 1;
const int KIND_BACKDROP = 2;

#endif
