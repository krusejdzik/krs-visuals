#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// parameters: see living_light.fsh

#if defined(MARK_BOXES) || defined(CAST_BOXES)
#define BOXES
#endif

in vec3 Position;

#ifdef BOXES
/** For each box of a creature: its middle and the number of the creature, then half of each of its edges with the first box of the same creature, how many it has, and the height of its feet. */
layout(std140) uniform Creatures { vec4 Boxes[1024]; };
uniform sampler2D SceneDepth;
/** From the space around the camera to the inside of the box, where its sides are at 1 and -1. */
flat out mat3 intoBox;
flat out vec3 boxAt;
/** One block along each of its edges, inside of the box. */
flat out vec3 blockIn;
/** Number of the creature, height of its feet, and how well it can be seen. */
flat out vec3 creature;
#endif
#ifdef CAST_BOXES
uniform sampler2D CreatureMap;
flat out vec3 castIn;
#endif

#ifndef SHADOW_MAP
/** Where the sun really is; the light itself never comes in that low. */
flat out vec3 sunAt;
#endif
#if defined(SHADOWS) && !defined(MARK_BOXES)
/** The whole way from a place to the farthest thing that may shade it, and its length in blocks. */
flat out vec4 castWay;
#endif
// By day the sun goes from east to west exactly over every fence that runs the same way, and would lay its rails and the light between them on one line.
// So shadows lean to the north by this many blocks for each block of height, wherever the player looks. A low sun keeps its own direction better.
const float LEAN = 1.375;
const float LOW_LEAN = 0.55;
// faces are never painted by a light as low as the one that shadows are thrown by
const float LOWEST = 0.25;
// height that the shadow of a creature is looked for from, in blocks; blocks have a longer way of their own
const float REACH = 5.3;
#ifdef BOXES
// the same as in living_light.fsh
const ivec2 EVERY = ivec2(3, 2);
const float ENDS = 0.85;
// more boxes than this are only looked for here and there
const int LOOKS = 16;

/** How much of a creature is not hidden behind anything nor beyond the screen. A third of it is enough for its whole shadow, and without any of it there is none. */
float seenAt(int first, int count, float number, mat4 toScreen) {
#ifdef CAST_BOXES
    int looks = min(count, LOOKS), seen = 0;
    vec2 size = vec2(textureSize(SceneDepth, 0));
    for (int i = 0; i < looks; i++) {
        vec4 q = toScreen * vec4(Boxes[(first + i * count / looks) * 4].xyz, 1.0);
        if (q.w < 0.06 || any(greaterThanEqual(abs(q.xy), vec2(q.w)))) continue;
        if (int(texelFetch(CreatureMap, ivec2((q.xy / q.w * 0.5 + 0.5) * size) / EVERY, 0).r * 255.0 + 0.5) == int(number)) seen++;
    }
    return min(3.0 * float(seen) / float(looks), 1.0);
#else
    return 1.0;
#endif
}
#endif

void main() {
#ifndef BOXES
    gl_Position = vec4(Position.xy, 0.0, 1.0);
#endif
#ifndef SHADOW_MAP
    float high = ModelViewMat[3].w;
    vec2 side = ModelViewMat[0].xz / max(length(ModelViewMat[0].xz), 1e-4) * sqrt(max(1.0 - high * high, 0.0));
    sunAt = vec3(side.x, high, side.y);
#endif
#ifdef SHADOWS
    float up = clamp(abs(ModelViewMat[3].w), LOWEST, 1.0), steep = smoothstep(0.35, 0.70, up);
    vec2 level = ModelViewMat[0].xz / max(length(ModelViewMat[0].xz), 1e-4) * sqrt(1.0 - up * up);
    vec3 way = vec3(level.x, up, level.y + up * mix(LOW_LEAN, LEAN, steep)) * REACH / up;
#ifndef MARK_BOXES
    castWay = vec4(way, length(way));
#endif
#endif
#ifdef BOXES
    mat4 toScreen = inverse(TextureMat);
    // share of the height of the screen that one block takes up, one block away
    float zoom = length(vec3(toScreen[0][1], toScreen[1][1], toScreen[2][1])) * 0.5;
#endif
#ifdef BOXES
    int box = gl_InstanceID * 4;
    boxAt = Boxes[box].xyz;
    mat3 edges = mat3(Boxes[box + 1].xyz, Boxes[box + 2].xyz, Boxes[box + 3].xyz);
    intoBox = inverse(edges);
    vec3 sizes = vec3(length(edges[0]), length(edges[1]), length(edges[2]));
    blockIn = 1.0 / sizes;
    creature = vec3(Boxes[box].w, Boxes[box + 3].w, seenAt(int(Boxes[box + 1].w), int(Boxes[box + 2].w), Boxes[box].w, toScreen));

    // where its shadow may fall; around the box itself it is as wide as one pixel of the map, and a pixel of a texture more
    vec3 away = vec3(0.0);
    float wide = 0.06 + 3.0 * length(boxAt) / (zoom * float(textureSize(SceneDepth, 0).y));
#ifdef CAST_BOXES
    castIn = intoBox * way;
    away = -way * ENDS;
    wide += 0.06;
#endif
    edges = mat3(edges[0] * (1.0 + wide * blockIn.x), edges[1] * (1.0 + wide * blockIn.y), edges[2] * (1.0 + wide * blockIn.z));
    // the mesh is made for a way that looks ahead along all three edges, and for edges that turn to the right
    vec3 ahead = mix(vec3(-1.0), vec3(1.0), greaterThanEqual(intoBox * away, vec3(0.0)));
    edges = mat3(edges[0] * ahead.x, edges[1] * ahead.y, edges[2] * ahead.z);
    if (determinant(edges) < 0.0) edges = mat3(edges[1], edges[0], edges[2]);
    vec4 at = toScreen * vec4(boxAt + edges * sign(Position) + away * step(1.5, abs(Position.x)), 1.0);
    // neither too near nor too far for the camera
    gl_Position = creature.z > 0.0 ? vec4(at.xy, 0.0, at.w) : vec4(2.0, 2.0, 2.0, 1.0);
#endif
}
