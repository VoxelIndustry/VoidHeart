#ifndef VOIDHEART_OCULUS_GLSL
#define VOIDHEART_OCULUS_GLSL

// Hologram space is in table blocks: origin at the table footprint corner, y up from the table top
layout(std140) uniform OculusProjection {
    mat4 HoloModelView;
    // Footprint width and depth in table blocks, table blocks per world block, window height in table blocks
    vec4 HoloGeometry;
    // x: how much of the hologram is there, sinking into the void while the table sleeps
    // y: from 0 showing the surface of the land to 1 showing the hollows inside it, both at 0.5
    // z: 1 while the land is drawn as the grid view's blueprint
    vec4 HoloState;
};

// Relief voxels are written half transparent, every block color fully opaque
const float RELIEF_ALPHA_LIMIT = 0.75;
// The blueprint land of the grid view is written a little under opaque, its kind in red and the edges to draw in green
const float BLUEPRINT_ALPHA_LIMIT = 0.95;
// Set in the face byte on faces turned toward the open space under cover
const uint FACES_HOLLOW = 8u;

layout(std140) uniform OculusChunk {
    // Origin of the drawn chunk slice relative to the projected view center, in world blocks
    vec4 ChunkOffset;
};

#endif
