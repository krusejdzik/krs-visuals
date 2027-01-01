#version 330

// The blocks around the camera, whether they are on the screen or not, for light that is on its way to a place that is. Written by render/BlockMap.java.
// BlockMap: one pixel for each block of a cube of 128. red, green = its shape (0 = none, 1 = a whole block, LEAFY added for leaves), blue = how far a plant is moved, or the side of the empty cube
// around an empty place, alpha = 128 + light of the sky, 0 where nothing is known. BlockShapes: 16 x 16 x 16 bits for each shape, 4 x 2 x 4 of them in a pixel.
uniform sampler2D BlockMap;
uniform sampler2D BlockShapes;

const float NEVER = 1e3;
// blocks or empty cubes on the longest way, and pixels inside of one block
const int WALK = 56;
const int PIXELS = 44;
const int LEAFY = 16384;
// a way that only cuts off the edge of a pixel does not count: a blade of grass is much thinner than that, and its shadow would be too wide
const float THICK = 0.5 / 16.0;

vec4 knownAt(ivec3 p) {
    p &= 127;
    ivec3 section = p >> 4, at = p & 15;
    int i = (section.y * 8 + section.z) * 8 + section.x;
    return texelFetch(BlockMap, ivec2((i & 31) * 64 + (at.y & 3) * 16 + at.x, (i >> 5) * 64 + (at.y >> 2) * 16 + at.z), 0);
}

int shapeOf(vec4 block) { return int(block.r * 255.0 + 0.5) + int(block.g * 255.0 + 0.5) * 256; }

/** The side that a way leaves by, always one: exactly through an edge it goes into one neighbour first and then into the other, never between them. */
vec3 sideAlong(vec3 leaves, float at) { return leaves.x == at ? vec3(1.0, 0.0, 0.0) : leaves.y == at ? vec3(0.0, 1.0, 0.0) : vec3(0.0, 0.0, 1.0); }

/** The next place on a way that leaves this one, or this cube, at a time: along the side that it leaves by there is no doubt, whatever the rounding says. */
ivec3 nextAt(vec3 from, vec3 way, ivec3 low, ivec3 size, vec3 side, float at) {
    ivec3 inside = clamp(ivec3(floor(from + way * at)), low, low + size - 1);
    return ivec3(mix(vec3(inside), mix(vec3(low - 1), vec3(low + size), greaterThan(way, vec3(0.0))), side));
}

/** Places of a shape next to each other, 4 x 2 x 4 of them, one bit for each. */
ivec4 bitsOf(int shape, ivec3 brick) { return ivec4(texelFetch(BlockShapes, ivec2((shape & 31) * 16 + brick.z * 4 + brick.x, (shape >> 5) * 8 + brick.y), 0) * 255.0 + 0.5); }

bool filledAt(ivec4 bits, ivec3 p) {
    int bit = (p.y & 1) * 16 + (p.z & 3) * 4 + (p.x & 3);
    return ((bits[bit >> 3] >> (bit & 7)) & 1) == 1;
}

/** Where a way goes through the pixels of a shape, in blocks from its beginning. All places are in pixels, from the corner of the shape. */
float pixelAt(int shape, vec3 from, vec3 way, vec3 per, float at, float until) {
    vec3 ahead = step(0.0, way), enters = ((1.0 - ahead) * 16.0 - from) * per, leaves = (ahead * 16.0 - from) * per;
    at = max(at, max(enters.x, max(enters.y, enters.z)));
    until = min(until, min(leaves.x, min(leaves.y, leaves.z)));
    if (at >= until) return NEVER;
    ivec3 p = clamp(ivec3(floor(from + way * at)), 0, 15), known = ivec3(-1);
    ivec4 bits = ivec4(0);
    float since = NEVER;
    for (int i = 0; i < PIXELS; i++) {
        ivec3 brick = p >> ivec3(2, 1, 2), low = p, size = ivec3(1);
        if (brick != known) {
            bits = bitsOf(shape, brick);
            known = brick;
        }
        if (bits == ivec4(0)) {
            size = ivec3(4, 2, 4);
            low = brick * size;
        }
        since = bits != ivec4(0) && filledAt(bits, p) ? min(since, at) : NEVER;
        leaves = (vec3(low) + ahead * vec3(size) - from) * per;
        at = min(leaves.x, min(leaves.y, leaves.z));
        if (at - since >= THICK) return since;
        if (at >= until) return NEVER;
        p = nextAt(from, way, low, size, sideAlong(leaves, at), at);
        if (any(lessThan(p, ivec3(0))) || any(greaterThan(p, ivec3(15)))) return NEVER;
    }
    return NEVER;
}

/** Where a way is stopped inside of a block that is neither empty nor whole. */
float insideAt(int shape, vec4 block, ivec3 p, vec3 from, vec3 way, vec3 per, float at, float until) {
    if (shape >= LEAFY) {
        ivec3 in16 = clamp(ivec3(floor((from + way * at - vec3(p)) * 16.0)), 0, 15);
        return filledAt(bitsOf(shape - LEAFY, in16 >> ivec3(2, 1, 2)), in16) ? at : NEVER;
    }
    int moved = int(block.b * 255.0 + 0.5);
    vec3 corner = vec3(p) + vec3((moved & 7) - 4, -(moved >> 6), (moved >> 3 & 7) - 4) / 16.0;
    return pixelAt(shape, (from - corner) * 16.0, way * 16.0, per / 16.0, at, until);
}

/** Side of the cube that may be crossed at once. */
int sideOf(vec4 block, int shape) { return shape > 0 ? 1 : block.a > 0.0 ? max(int(block.b * 255.0 + 0.5), 1) : 16; }

/** How many blocks away the first thing on a way is, NEVER when there is none; from a block that it comes into at a time. */
float blockAt(vec3 from, vec3 way, vec3 per, ivec3 p, float at, float until) {
    vec3 ahead = step(0.0, way);
    for (int i = 0; i < WALK && at < until; i++) {
        vec4 block = knownAt(p);
        int shape = shapeOf(block), side = sideOf(block, shape);
        if (shape == 1) return at;
        // to the corner of the cube, also below zero
        ivec3 low = p & ivec3(-side);
        vec3 leaves = (vec3(low) + ahead * float(side) - from) * per;
        float next = min(leaves.x, min(leaves.y, leaves.z));
        if (shape > 0) {
            float found = insideAt(shape, block, p, from, way, per, at, next);
            if (found < NEVER) return found;
        }
        p = nextAt(from, way, low, ivec3(side), sideAlong(leaves, next), next);
        at = next;
    }
    return NEVER;
}

/**
 * The same for four ways at once, next to each other in the same direction. They nearly always go through the same blocks, and as long as that is certain only the one in the middle is walked;
 * once an edge comes between them, each goes on alone. The answers are those of four walks, for little more than the price of one.
 * The way is one block long, the places are those of the world, any multiple of 128 away. off = from the middle to each of the four, which begin in the same block, reach = the farthest of them.
 * passed = with passes, a block that does not count, for places that are somewhere inside of it.
 */
vec4 blocksAt(vec3 middle, vec3 off[4], vec3 reach, vec3 way, float until, bool passes, ivec3 passed) {
    way = mix(way, vec3(1e-6), lessThan(abs(way), vec3(1e-6)));
    vec3 per = 1.0 / way, ahead = step(0.0, way), apart = reach * abs(per);
    ivec3 p = ivec3(floor(middle)), low = p, size = ivec3(1);
    vec3 leaves = vec3(0.0), side = vec3(0.0);
    vec4 hits = vec4(NEVER);
    float at = 0.0;
    for (int i = 0; i < WALK && at < until; i++) {
        vec4 block = knownAt(p);
        int shape = shapeOf(block);
        ivec3 wide = ivec3(sideOf(block, shape)), corner = p & -wide;
        if (i > 0) {
            // where they come in, all of them have to be in front of the cube that they leave and of this one; a large one may lie before several small ones, and the other way round
            vec3 in3 = middle + way * at, around = reach + abs(way) * dot(apart, side) + 1e-4;
            bvec3 before = lessThan(in3 - around, vec3(max(low, corner))), behind = greaterThan(in3 + around, vec3(min(low + size, corner + wide)));
            if (any(bvec3((vec3(before) + vec3(behind)) * (1.0 - side)))) {
                for (int k = 0; k < 4; k++) {
                    if (hits[k] < NEVER) continue;
                    vec3 l = leaves - off[k] * per;
                    float own = min(l.x, min(l.y, l.z));
                    hits[k] = blockAt(middle + off[k], way, per, nextAt(middle + off[k], way, low, size, sideAlong(l, own), own), own, until);
                }
                return hits;
            }
        }
        bool counts = shape > 0 && !(passes && p == passed);
        if (counts && shape == 1) {
            for (int k = 0; k < 4; k++) hits[k] = min(hits[k], max(at - dot(off[k] * per, side), 0.0));
            return hits;
        }
        low = corner;
        size = wide;
        leaves = (vec3(low) + ahead * vec3(size) - middle) * per;
        float next = min(leaves.x, min(leaves.y, leaves.z));
        if (counts) {
            vec3 enters = (vec3(low) + (1.0 - ahead) * vec3(size) - middle) * per;
            for (int k = 0; k < 4; k++) {
                if (hits[k] < NEVER) continue;
                vec3 by = off[k] * per, e = enters - by, l = leaves - by;
                hits[k] = insideAt(shape, block, p, middle + off[k], way, per, max(max(e.x, 0.0), max(e.y, e.z)), min(l.x, min(l.y, l.z)));
            }
            if (all(lessThan(hits, vec4(NEVER)))) return hits;
        }
        side = sideAlong(leaves, next);
        p = nextAt(middle, way, low, size, side, next);
        at = next;
    }
    return hits;
}

/** Light of the sky at a place in front of a surface, 0 to 15, as softly as the game spreads it over its sides. Without any knowledge it is open. */
float skyAt(vec3 at, vec3 n) {
    vec4 own = knownAt(ivec3(floor(at)));
    float level = own.a > 0.0 ? own.a * 255.0 - 128.0 : 15.0;
    // the next ones are darker by one at most, or they are walls
    if (level > 12.5 && shapeOf(own) != 1) return level;
    vec3 a = abs(n), one = a.x > max(a.y, a.z) ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0), other = a.z > max(a.x, a.y) ? vec3(0.0, 1.0, 0.0) : vec3(0.0, 0.0, 1.0);
    vec3 low = at - (one + other) * 0.5, part = fract(low);
    float all = 0.0, sum = 0.0;
    for (int i = 0; i < 4; i++) {
        float u = float(i & 1), v = float(i >> 1);
        vec4 block = knownAt(ivec3(floor(low + one * u + other * v)));
        if (block.a == 0.0 || shapeOf(block) == 1) continue;
        float share = mix(1.0 - dot(part, one), dot(part, one), u) * mix(1.0 - dot(part, other), dot(part, other), v);
        all += share;
        sum += share * (block.a * 255.0 - 128.0);
    }
    return all > 1e-3 ? sum / all : level;
}
