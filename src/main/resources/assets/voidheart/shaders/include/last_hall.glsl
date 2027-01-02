layout(std140) uniform LastHall {
    mat4 HallView;
    vec4 HallEye;
    // How bright the middle window, those on either side and the light through the ceiling are
    vec4 HallLit;
    vec4 HallPanes;
    // Seconds, how much of the hall round the seat is to be seen, how bright the seat is
    vec4 HallNow;
    vec4 HallHole;
    // Each stuff's picture on its sides, then on its ends
    vec4 HallSprites[16];
    vec4 HallHues[9];
};

const vec3 MIDDLE_HUE = vec3(1.00, 0.84, 0.95);
const vec3 LOW_HUE = vec3(0.98, 0.46, 0.84);
const vec3 HIGH_HUE = vec3(0.36, 0.84, 0.96);
const vec3 FALLING_HUE = vec3(1.00, 0.95, 0.86);

const float ROOM_TOP = 56.0;
const float OPENING_Z = 106.0;
const float OPENING_R = 6.0;
const float LEANS = 0.34;
const float LANDS = 4.0;

float grain(vec2 at) {
    return fract(sin(dot(at, vec2(127.1, 311.7))) * 43758.5453);
}

float noise(vec2 at) {
    vec2 cell = floor(at), part = fract(at);
    part = part * part * (3.0 - 2.0 * part);
    return mix(mix(grain(cell), grain(cell + vec2(1.0, 0.0)), part.x), mix(grain(cell + vec2(0.0, 1.0)), grain(cell + vec2(1.0, 1.0)), part.x), part.y);
}

// How much of the light falling through the square in the ceiling lies between the eye and a place
float shaft(vec3 eye, vec3 place) {
    vec3 way = place - eye;
    vec3 from = vec3(eye.x, eye.y - (ROOM_TOP + LANDS) * 0.5, eye.z - OPENING_Z - (ROOM_TOP - eye.y) * LEANS);
    vec3 by = vec3(way.xy, way.z + way.y * LEANS);
    by = mix(by, vec3(1e-4), lessThan(abs(by), vec3(1e-4)));
    vec3 reach = vec3(OPENING_R, (ROOM_TOP - LANDS) * 0.5, OPENING_R);
    vec3 one = (-reach - from) / by, other = (reach - from) / by, in_ = min(one, other), out_ = max(one, other);
    float enters = max(max(in_.x, in_.y), max(in_.z, 0.0)), leaves = min(min(out_.x, out_.y), min(out_.z, 1.0));
    return max(0.0, leaves - enters) * length(way);
}

vec3 aired(vec3 colour, vec3 eye, vec3 place, float air) {
    vec3 way = place - eye;
    float far = length(way), thick = 1.0 - exp(-far * 0.0045 * air);
    vec3 haze = vec3(0.030, 0.024, 0.050) + HallLit.x * vec3(0.060, 0.044, 0.080);
    return mix(colour, haze, thick * HallNow.y) + FALLING_HUE * shaft(eye, place) * 0.0055 * HallLit.w * air * HallNow.y;
}
