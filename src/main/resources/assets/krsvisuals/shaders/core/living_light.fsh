#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#ifndef SHADOW_MAP
#moj_import <minecraft:fog.glsl>
#endif

// Three programs in one: without any shadows, with SHADOWS, and with SHADOW_MAP the small picture that the second one takes its answers from.
// What stops the light is looked for among the blocks of the world and never on the screen, so a shadow stays where it is when the camera turns away from the tree that throws it.
// Creatures are not blocks: MARK_BOXES writes down where they are seen, and CAST_BOXES draws the shadows of the boxes that they are really made of into a picture of their own, for the program with CREATURES.
#if defined(MARK_BOXES) || defined(CAST_BOXES)
#define BOXES
#endif

// TextureMat      = from the screen to the space around the camera
// ModelOffset     = camera position, wrapped every 128 blocks
// ColorModulator  = warmth of torches, saturation, haze, strength of shadows (0 = none are looked for)
// ModelViewMat[0] = direction of the light, how much a shadow darkens
// ModelViewMat[1] = multiplier of a face in full light, how much of the sky may be touched
// ModelViewMat[2] = multiplier of a face without light, strength of the glow around the sun
// ModelViewMat[3] = how late it is (0 by day and at night, 1 with a low sun), green and blue of the glow (its red is always 1), real height of the sun

#ifndef SHADOW_MAP
uniform sampler2D SceneColor;
#endif
uniform sampler2D SceneDepth;
#if defined(SHADOWS) && !defined(SHADOW_MAP)
uniform sampler2D ShadowMap;
#ifdef CREATURES
uniform sampler2D CastMap;
#endif
#endif

#ifndef SHADOW_MAP
flat in vec3 sunAt;
#endif
#if defined(SHADOWS) && !defined(MARK_BOXES)
flat in vec4 castWay;
#endif
#ifdef BOXES
flat in mat3 intoBox;
flat in vec3 boxAt;
flat in vec3 blockIn;
flat in vec3 creature;
#endif
#ifdef CAST_BOXES
uniform sampler2D CreatureMap;
flat in vec3 castIn;
#endif
#if defined(SHADOW_MAP) && !defined(MARK_BOXES)
#moj_import <krsvisuals:blockmap.glsl>
#endif

out vec4 fragColor;

const float SKY = 0.99999;
// the map of shadows looks at one pixel of so many
const ivec2 EVERY = ivec2(3, 2);
// shares of the way of a creature's shadow where it begins to fade and where it ends
const float FADES = 0.70;
const float ENDS = 0.85;
// the same for the shadows of blocks, in blocks along the light
const float BLOCK_FADES = 18.0;
const float BLOCK_ENDS = 24.0;
// so far from the camera every block is known, and there they fade as well
const float KNOWN_FADES = 46.0;
const float KNOWN_ENDS = 55.0;
// from a surface to where its way to the light begins
const float LIFT = 0.01;
// Places inside of one pixel of a texture that are asked about: four on each pixel of the map, others on each of any four neighbours. Seen together they are sixteen, each in a row and a column
// of its own, so the edge of a shadow moves on by a sixteenth of a pixel while the sun does. They never change with time or with the camera.
const vec2 SPOTS[16] = vec2[](
    vec2(0.03125, 0.03125), vec2(0.53125, 0.53125), vec2(0.28125, 0.78125), vec2(0.78125, 0.28125),
    vec2(0.15625, 0.34375), vec2(0.65625, 0.84375), vec2(0.40625, 0.59375), vec2(0.90625, 0.09375),
    vec2(0.09375, 0.90625), vec2(0.59375, 0.40625), vec2(0.34375, 0.15625), vec2(0.84375, 0.65625),
    vec2(0.21875, 0.71875), vec2(0.71875, 0.21875), vec2(0.46875, 0.46875), vec2(0.96875, 0.96875));
const vec3 UP = vec3(0.0, 1.0, 0.0);
const vec3 LILAC = vec3(0.80, 0.70, 0.96);
const vec3 BLUSH = vec3(1.00, 0.74, 0.72);
const vec3 SNOWLIGHT = vec3(0.90, 0.98, 1.36);
const vec3 TORCH = vec3(1.24, 1.05, 0.82);

float depthAt(ivec2 p) { return texelFetch(SceneDepth, clamp(p, ivec2(0), textureSize(SceneDepth, 0) - 1), 0).r; }

vec3 placeAt(vec2 pixel, float depth) {
    vec4 p = TextureMat * vec4(pixel / vec2(textureSize(SceneDepth, 0)) * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

/** Across the surface at a pixel, of any length; rel is the place there. */
vec3 sideAt(ivec2 at, float depth, vec3 rel) {
    vec2 mid = vec2(at) + 0.5;
    // the nearer neighbour on each side lies on the same face, so edges get no outline
    float l = depthAt(at - ivec2(1, 0)), r = depthAt(at + ivec2(1, 0)), d = depthAt(at - ivec2(0, 1)), u = depthAt(at + ivec2(0, 1));
    vec3 across = abs(r - depth) < abs(l - depth) ? placeAt(mid + vec2(1.0, 0.0), r) - rel : rel - placeAt(mid - vec2(1.0, 0.0), l);
    vec3 along = abs(u - depth) < abs(d - depth) ? placeAt(mid + vec2(0.0, 1.0), u) - rel : rel - placeAt(mid - vec2(0.0, 1.0), d);
    return cross(across, along);
}

#ifdef SHADOWS
/** The pixel of a texture that a place on the side of a block belongs to; a little inside the block, or its number would change along the face. */
ivec3 cellAt(vec3 rel, vec3 n) { return ivec3(floor((rel + ModelOffset - n * 0.03) * 16.0)); }
#endif

/** Which way the surface at a pixel looks, in x, y and z, and whether it is the side of a block. unsure = 1 when nobody can tell. */
vec4 faceAt(ivec2 at, float depth, vec3 rel, vec3 look, float away, out float unsure) {
    vec3 n = sideAt(at, depth, rel);
    float size = length(n);
    n = size > 1e-12 ? n / size : UP;
    float facing = dot(n, look);
    if (facing > 0.0) n = -n;

    // blocks have six directions; plants and creatures are lit mostly like the ground they stand on
    vec3 a = abs(n);
    float most = max(a.x, max(a.y, a.z)), flatFace = smoothstep(0.86, 0.95, most);
    // a lone pixel has no face of its own, and far away the depth is too coarse to tell
    unsure = max(1.0 - smoothstep(0.02, 0.07, abs(facing)), smoothstep(128.0, 224.0, away));
    return vec4(mix(normalize(mix(n, UP, 0.6)), sign(n) * step(most - 1e-5, a), flatFace), flatFace);
}

#if defined(SHADOWS) && !defined(MARK_BOXES)
/** How strong a shadow may be on this surface. */
float shadeable(vec4 n, float unsure, float away) {
    return ColorModulator.a * smoothstep(0.05, 0.20, min(dot(n.xyz, ModelViewMat[0].xyz), dot(n.xyz, castWay.xyz) / castWay.w)) * (1.0 - smoothstep(24.0, 40.0, away)) * (1.0 - unsure);
}

/** Names a pixel of a texture among its neighbours: its place within 8 blocks each way, 7 bits, and a bit of the number of its side: 1 to 6, or 7 for what is not the side of a block. Never all 0. */
ivec3 nameOf(vec3 rel, vec4 n) {
    int side = n.w < 1.0 ? 7 : 1 + (n.x + n.y + n.z > 0.0 ? 1 : 0) + int(dot(abs(n.xyz), vec3(0.0, 2.0, 4.0)) + 0.5);
    return (cellAt(rel, n.w < 1.0 ? vec3(0.0) : n.xyz) & 127) | (ivec3(side, side >> 1, side >> 2) & 1) << 7;
}
#endif

#if defined(SHADOW_MAP) && !defined(MARK_BOXES)
/** Where the ways to the light begin: the corner of a pixel of a texture and its two sides. The same numbers from wherever it is looked at. */
struct Start {
    vec3 corner, one, other;
    bool loose;
};

Start startAt(vec3 rel, vec4 n) {
    vec3 a = abs(n.xyz), axis = a.y >= max(a.x, a.z) ? UP : a.x > a.z ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 0.0, 1.0);
    bool flatFace = n.w > 0.5;
    vec3 cell = vec3(cellAt(rel, flatFace ? n.xyz : vec3(0.0)));
    Start s;
    s.one = (axis.x > 0.5 ? UP : vec3(1.0, 0.0, 0.0)) / 16.0;
    s.other = (axis.z > 0.5 ? UP : vec3(0.0, 0.0, 1.0)) / 16.0;
    // sides of blocks lie on the grid, and what the depth says about them is only nearly true
    float high = dot(rel + ModelOffset, axis) * 16.0, whole = floor(high + 0.5);
    s.loose = !flatFace || abs(high - whole) > 0.1;
    if (flatFace && !s.loose) high = whole;
    if (!flatFace) high = dot(cell, axis) + 0.5;
    s.corner = (mix(cell, vec3(high), axis)) / 16.0 + n.xyz * LIFT - ModelOffset;
    return s;
}

/** One of the four places that this pixel of the map asks about. */
vec3 spotAt(Start s, int i) {
    vec2 spot = SPOTS[((int(gl_FragCoord.x) & 1) + (int(gl_FragCoord.y) & 1) * 2) * 4 + i];
    return s.corner + s.one * spot.x + s.other * spot.y;
}

/** Where the sky hardly reaches, the game has already made everything dark. */
float openAt(vec3 rel, vec3 n) { return smoothstep(3.0, 11.0, skyAt(rel + ModelOffset + n * 0.51, n)); }
#endif

#ifdef BOXES
/** The pixel of the screen that one of the map stands for. */
ivec2 screenAt() { return min(ivec2(gl_FragCoord.xy) * EVERY + EVERY / 2, textureSize(SceneDepth, 0) - 1); }
#endif

#ifdef MARK_BOXES
/** Whether the screen shows the creature itself at a pixel, and not the ground at its feet. */
bool shownAt(ivec2 at) {
    float depth = depthAt(at);
    if (depth > SKY) return false;
    vec3 rel = placeAt(vec2(at) + 0.5, depth);
    return rel.y > creature.y + 0.02 && all(lessThan(abs(intoBox * (rel - boxAt)), 1.0 + (0.04 + 0.001 * length(rel)) * blockIn));
}

void main() {
    ivec2 at = screenAt(), corner = ivec2(gl_FragCoord.xy) * EVERY;
    bool middle = shownAt(at), any = middle;
    for (int i = 0; i < EVERY.x * EVERY.y && !any; i++) any = shownAt(corner + ivec2(i % EVERY.x, i / EVERY.x));
    if (!any) discard;
    // green = it is the very pixel that the map is about to ask for; that is never written over by what is next to it
    fragColor = vec4(creature.x / 255.0, middle ? 1.0 : 0.0, 0.0, 1.0);
    gl_FragDepth = middle ? 0.25 : 0.75;
}
#elif defined(CAST_BOXES)
/** Where a way to the light enters the box, as a share of the whole way; 1e3 when it never does. more = by how many blocks the box is larger. */
float enterAt(vec3 rel, float more) {
    vec3 from = intoBox * (rel - boxAt), side = 1.0 + more * blockIn, by = mix(castIn, vec3(1e-6), lessThan(abs(castIn), vec3(1e-6)));
    vec3 one = (-side - from) / by, other = (side - from) / by, near = min(one, other), far = max(one, other);
    float enters = max(max(near.x, near.y), max(near.z, 0.0));
    return enters < min(far.x, min(far.y, far.z)) ? enters : 1e3;
}

// four answers in four colours, each of them for the same place in all the boxes: where two of them meet, their shadows are one
void main() {
    ivec2 at = screenAt();
    float depth = depthAt(at);
    if (depth > SKY) discard;
    vec3 rel = placeAt(vec2(at) + 0.5, depth);
    float away = length(rel), unsure;
    // most pixels are far from the shadow, and this is all they cost
    if (away > 40.0 || enterAt(rel, 0.15) > ENDS) discard;
    // an animal does not lie in its own shadow: its sides are small and always on the move
    vec2 seen = texelFetch(CreatureMap, ivec2(gl_FragCoord.xy), 0).rg;
    if (seen.g > 0.5 && int(seen.r * 255.0 + 0.5) == int(creature.x)) discard;
    vec4 n = faceAt(at, depth, rel, rel / away, away, unsure);
    if (shadeable(n, unsure, away) <= 0.01) discard;
    Start start = startAt(rel, n);
    vec4 dark;
    for (int i = 0; i < 4; i++) dark[i] = 1.0 - smoothstep(FADES, ENDS, enterAt(spotAt(start, i), 0.0));
    if (dark == vec4(0.0)) discard;
    fragColor = 1.0 - dark * creature.z * openAt(rel, n.xyz);
}
#elif defined(SHADOW_MAP)
// a shadow is the same on a whole pixel of a texture, so it is worked out on a few pixels of the screen and shared
void main() {
    // the last ones would look beyond a screen whose size is not a multiple
    ivec2 at = min(ivec2(gl_FragCoord.xy) * EVERY + EVERY / 2, textureSize(SceneDepth, 0) - 1);
    fragColor = vec4(0.0);
    float depth = depthAt(at);
    if (depth > SKY) return;
    vec3 rel = placeAt(vec2(at) + 0.5, depth);
    float away = length(rel), unsure;
    if (away > 40.0) return;
    vec4 n = faceAt(at, depth, rel, rel / away, away, unsure);
    if (shadeable(n, unsure, away) <= 0.01) return;
    fragColor.gba = vec3(nameOf(rel, n)) / 255.0;
    float open = openAt(rel, n.xyz);
    if (open <= 0.0) return;
    Start start = startAt(rel, n);
    vec3 way = castWay.xyz / castWay.w;
    vec3 middle = start.corner + (start.one + start.other) * 0.5, off[4];
    for (int i = 0; i < 4; i++) off[i] = spotAt(start, i) - middle;
    vec4 hits = blocksAt(middle + ModelOffset, off, (start.one + start.other) * 0.5, way, BLOCK_ENDS, start.loose, ivec3(floor(middle + ModelOffset)));
    float dark = 0.0;
    for (int i = 0; i < 4; i++) {
        if (hits[i] >= BLOCK_ENDS) continue;
        vec3 by = abs(middle + way * hits[i]);
        dark += (1.0 - smoothstep(BLOCK_FADES, BLOCK_ENDS, hits[i])) * (1.0 - smoothstep(KNOWN_FADES, KNOWN_ENDS, max(by.x, max(by.y, by.z))));
    }
    fragColor.r = dark * 0.25 * open;
}
#else
#ifdef SHADOWS
/**
 * The answers of the map for this very pixel of the texture, all of them together, for each asked about other places in it. When none of them fell on it, it is smaller than they are apart:
 * then those of the same side count by how near they are, softly, and around the corner only when nothing better is known.
 */
float sharedShadow(vec3 rel, vec4 n) {
    ivec3 name = nameOf(rel, n);
    vec2 place = (gl_FragCoord.xy - vec2(EVERY / 2) - 0.5) / vec2(EVERY), part = fract(place);
    ivec2 first = ivec2(floor(place)), last = textureSize(ShadowMap, 0) - 1;
    float sum = 0.0, all = 0.0;
    for (int i = 0; i < 4; i++) {
        ivec2 at = clamp(first + ivec2(i & 1, i >> 1), ivec2(0), last);
        vec4 known = texelFetch(ShadowMap, at, 0);
        ivec3 other = ivec3(known.yzw * 255.0 + 0.5);
        if (other == ivec3(0)) continue;
        float dark = known.x;
#ifdef CREATURES
        dark = 1.0 - (1.0 - dark) * dot(texelFetch(CastMap, at, 0), vec4(0.25));
#endif
        vec3 off = vec3(((other - name + 64) & 127) - 64);
        float far = dot(off, off), near = mix(1.0 - part.x, part.x, float(i & 1)) * mix(1.0 - part.y, part.y, float(i >> 1));
        float share = other == name ? 1.0 : ((other ^ name) & 128) == ivec3(0) ? 1e-3 * (near + 0.02) / (1.0 + far) : 1e-8 / (1.0 + far);
        sum += share * dark;
        all += share;
    }
    return all > 0.0 ? sum / all : 0.0;
}
#endif

/** More light, mostly in the middle tones: black stays black, dark stays nearly as dark, and white is only approached. Shade spares the dark pixels of a texture, or they would run together. */
vec3 shine(vec3 c, vec3 by, float luma) {
    vec3 more = max(by - 1.0, 0.0) * mix(0.35, 1.0, smoothstep(0.02, 0.15, luma));
    vec3 less = min(by, 1.0);
    return c * mix(vec3(1.0), less, mix(0.55, 1.0, smoothstep(0.0, 0.18, luma))) * (1.0 + more) / (1.0 + more * c * c);
}

float lumaOf(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }

/** The light in the air is as bright as the day still is. */
float daylight() { return 0.30 + 0.70 * max(FogColor.r, max(FogColor.g, FogColor.b)); }
vec3 glowColour() { return vec3(1.0, ModelViewMat[3].gb) * daylight(); }

/** 1 towards the sun, 0 away from it. */
float sunward(vec3 look) { return clamp(dot(look, sunAt), 0.0, 1.0); }

/** A lighter horizon by day; in the evening peach along it, wide on the side of the sun, and lilac above. Land that is lost in the fog gets the same, so it still meets the sky. */
vec3 skyward(vec3 c, vec3 look, float to) {
    // dense fog hides the sun together with everything else
    float share = ModelViewMat[1].w * smoothstep(96.0, 400.0, FogEnvironmentalEnd);
    if (share <= 0.0) return c;
    float luma = lumaOf(c), to2 = to * to, late = ModelViewMat[3].r, glowing = ModelViewMat[2].w;
    vec3 rich = clamp(mix(vec3(luma), c, 1.0 + 0.12 * share), 0.0, 1.0);
    // the sun itself and bright clouds keep their own pixels, and the evening only ever adds light
    float free = share * (1.0 - smoothstep(0.72, 0.95, luma)), band = exp(-abs(look.y) * mix(5.0, 3.5, late));
    // pastels have to stay lighter than the evening itself
    float pastel = mix(1.0, daylight(), 0.35), above = smoothstep(0.02, 0.35, look.y) * (1.0 - smoothstep(0.50, 1.00, look.y));
    rich = mix(rich, max(rich, LILAC * pastel), free * late * above * (0.45 + 0.25 * to));
    rich = mix(rich, max(rich, BLUSH * pastel), min(free * late * band * (0.65 + 0.35 * to), 0.9));
    return mix(rich, glowColour(), free * glowing * mix(0.75 * to2 * band + 0.35 * to2 * to2 * to2 + 0.60 * band, 0.30 * to2 * to2 * to2, late));
}

void main() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    vec4 scene = texelFetch(SceneColor, at, 0);
    float depth = depthAt(at);
    vec2 mid = vec2(at) + 0.5;
    vec3 rel = placeAt(mid, min(depth, SKY));
    float away = length(rel);
    vec3 look = rel / away;
    float to = sunward(look);
    if (depth > SKY) {
        fragColor = vec4(skyward(scene.rgb, look, to), scene.a);
        return;
    }

    float fog = total_fog_value(away, fog_cylindrical_distance(rel), FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd) * FogColor.a;
    // clouds and what flies high belong to the sky
    float keep = (1.0 - fog) * (1.0 - smoothstep(0.08, 0.35, look.y) * smoothstep(72.0, 140.0, away));
    // a share of the sky too small for a single step of a colour is not worked out
    fragColor = vec4(keep > 1.0 - 1.0 / 512.0 ? scene.rgb : skyward(scene.rgb, look, to), scene.a);
    if (keep <= 0.0) return;

    float light = smoothstep(-0.35, 0.68, ModelViewMat[0].y), dark = 0.0;
    // in a cave every face is treated alike, and far away none can be told, so nobody asks which way they look
    vec3 sides = abs(ModelViewMat[1].rgb - ModelViewMat[2].rgb);
    if (away < 224.0 && (max(sides.r, max(sides.g, sides.b)) > 0.002 || ColorModulator.a > 0.01)) {
        float unsure;
        vec4 n = faceAt(at, depth, rel, look, away, unsure);
        light = mix(smoothstep(-0.35, 0.68, dot(n.xyz, ModelViewMat[0].xyz)), light, unsure);
#ifdef SHADOWS
        float looked = shadeable(n, unsure, away);
        if (looked > 0.01) dark = looked * sharedShadow(rel, n);
#endif
    }

    vec3 by = mix(ModelViewMat[2].rgb, ModelViewMat[1].rgb, light * (1.0 - dark)) * (1.0 - ModelViewMat[0].w * dark);
    vec3 col = scene.rgb;
    float luma = lumaOf(col), top = max(col.r, max(col.g, col.b)), least = min(col.r, min(col.g, col.b));
    // snow mirrors the evening sky more than the sun: its light is as strong, but not golden, and its shade not as deep; sand is left to the sun
    float snow = ModelViewMat[3].r * smoothstep(0.30, 0.57, luma) * (1.0 - smoothstep(0.18, 0.32, (top - least) / max(top, 1e-3))) * (1.0 - smoothstep(0.16, 0.25, (col.r - col.b) / max(top, 1e-3)));
    by = mix(by, mix(lumaOf(by), lumaOf(ModelViewMat[1].rgb), 0.35) * SNOWLIGHT, snow * min(1.25 * ModelViewMat[2].w, 1.0));
    // only what is already bright and warm in the dark can be lit by a torch
    float torch = smoothstep(0.07, 0.28, luma) * smoothstep(0.08, 0.32, (col.r - col.b) / max(top, 1e-3));
    by = mix(by, TORCH, torch * ColorModulator.r);

    col = clamp(mix(vec3(luma), col, ColorModulator.g), 0.0, 1.0);
    col = shine(col, by, luma);
    // the distance takes the colour of the sky behind it, warm on the side of the sun; near walls are left alone
    if (ColorModulator.b > 0.0 && away > 12.0) {
        vec3 air = mix(FogColor.rgb, glowColour(), ModelViewMat[2].w * to * to);
        col = mix(col, air, ColorModulator.b * FogColor.a * (1.0 - exp((12.0 - away) * 0.010)));
    }
    // towards a low sun the air itself is golden, less so in the shade
    col = mix(col, glowColour(), 0.16 * ModelViewMat[2].w * ModelViewMat[3].r * to * to * (1.0 - 0.5 * dark) * (1.0 - exp(min(4.0 - away, 0.0) * 0.04)));
    fragColor.rgb = mix(fragColor.rgb, col, keep);
}
#endif
