#ifndef VOIDHEART_ADRIFT_GLSL
#define VOIDHEART_ADRIFT_GLSL

// One world adrift, in blocks from the middle of its globe along the world's axes; its land is in cells, turning
layout(std140) uniform Adrift {
    mat4 BallModelView;
    float BallRadius;
    float BallDay;
    float BallThere;
    float BallSkyPixel;
    float BallTurnCos;
    float BallTurnSin;
    float BallCellBlocks;
    float BallCloudTurn;
    vec3 BallMiddleCell;
    float BallSeconds;
    vec4 BallEye;
    vec4 BallHorizon;
    vec4 BallZenith;
};

vec3 turned(vec3 landAxes) {
    return vec3(landAxes.x * BallTurnCos + landAxes.z * BallTurnSin, landAxes.y, landAxes.z * BallTurnCos - landAxes.x * BallTurnSin);
}

#endif
