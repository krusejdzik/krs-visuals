// Shared by the three steps of the moving water, see render/Basin.

layout(std140) uniform Basin {
    vec4 Here;  // middle of the picture and the surface seen from the camera, time
    vec4 Move;  // how far the picture has moved since the last step, seconds, number of touches
    vec4 World; // the middle in the world (repeats after 512 blocks), size of the waves
    vec4 Touch[64]; // place seen from the middle, radius, push
    vec4 White[64]; // radius and amount of foam
};

uniform sampler2D Waves; // height now and before, two numbers each
uniform sampler2D Foam;

const int N = 512;
const float PER_BLOCK = 16.0;

float unpack(vec2 v) { return (dot(floor(v * 255.0 + 0.5), vec2(256.0, 1.0)) - 32768.0) / 65535.0; }

vec2 pack(float h) {
    float v = clamp(floor(h * 65535.0 + 32768.5), 0.0, 65535.0), hi = floor(v / 256.0);
    return vec2(hi, v - hi * 256.0) / 255.0;
}

/** The place of a point of the picture, seen from its middle. */
vec2 spot(ivec2 p) { return (vec2(p) + 0.5 - float(N / 2)) / PER_BLOCK; }

/** Banks and whatever stands in the water. */
bool solid(ivec2 p) {
    vec2 s = spot(p);
    vec3 at = Stand.xyz + vec3(Here.x + s.x, Here.z - 0.35, Here.y + s.y);
    if (!knownAt(at)) return false;
    ivec4 c = cellAt(ivec3(at));
    return (c.r | c.g) != 0;
}

vec4 wavesAt(ivec2 p) { return any(lessThan(p, ivec2(0))) || any(greaterThanEqual(p, ivec2(N))) ? vec4(128.0, 0.0, 128.0, 0.0) / 255.0 : texelFetch(Waves, p, 0); }
