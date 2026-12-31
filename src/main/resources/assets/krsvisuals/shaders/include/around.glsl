// What a mirrored look meets: first the picture on the screen, then the blocks around (render/Around), at last the sky (render/SkyMirror).
// Needs dynamictransforms, projection and fog.

#moj_import <krsvisuals:cells.glsl>

uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;
uniform sampler2D SmallDepth; // for the search, the exact place comes from the full one
uniform sampler2D Kinds;      // places of its pictures, colour
uniform sampler2D Blocks;
uniform sampler2D Light;
uniform sampler2D Sky;

float distanceAt(vec2 uv) {
    float ndc = textureLod(SceneDepth, uv, 0.0).r * 2.0 - 1.0;
    return ProjMat[3][2] / (ndc + ProjMat[2][2]);
}

float roughlyAt(vec2 uv) { return ProjMat[3][2] / (textureLod(SmallDepth, uv, 0.0).r * 2.0 - 1.0 + ProjMat[2][2]); }

/** The sky in a direction; close to the horizon it is the colour of the fog, as on the screen. */
vec3 skyAt(vec3 d) {
    float up = max(d.y, 0.001);
    vec2 p = d.xz / up / 3.0;
    p *= min(1.0, 0.98 / max(length(p), 0.001));
    return mix(FogColor.rgb, textureLod(Sky, p * 0.5 + 0.5, 0.0).rgb, smoothstep(0.02, 0.30, d.y));
}

/** Blocks are known only near the camera; they fade out before that end, 0 there, so that nothing appears at once while flying. from = seen from the camera. */
float reach(vec3 from, float below) { return (1.0 - smoothstep(34.0, 46.0, max(abs(from.x), abs(from.z)))) * (1.0 - smoothstep(15.0, 22.0, -below)); }

// what the last walk met, for paint()
int metAxis, metId, metLight;
ivec3 metCell;

/** The colour of that place, a = 0 where the picture of the block has a hole. */
vec4 paint(vec3 p, vec3 d, float t, float wide) {
    ivec2 k = ivec2((metId & 255) * 4, metId >> 8);
    ivec4 at = ivec4(texelFetch(Kinds, k + ivec2(metAxis != 1 ? 0 : d.y > 0.0 ? 2 : 1, 0), 0) * 255.0 + 0.5);
    vec4 look = texelFetch(Kinds, k + ivec2(3, 0), 0);
    int more = int(look.a * 255.0 + 0.5), size = 1 << (more & 15);
    vec3 f = clamp(fract(p), 0.0, 0.9999);
    vec2 on = metAxis == 1 ? f.xz : vec2(metAxis == 0 ? f.z : f.x, 1.0 - f.y);
    // far away the smaller pictures, or it would sparkle
    int level = clamp(int(log2(max(t * wide * float(size), 1.0))), 0, 4);
    vec4 col = texelFetch(Blocks, (ivec2(at.r | at.g << 8, at.b | at.a << 8) + ivec2(on * float(size))) >> level, level);
    if (col.a <= 0.4) return vec4(0.0);
    if ((more >> 4 & (metAxis != 1 ? 1 : d.y > 0.0 ? 4 : 2)) != 0) col.rgb *= look.rgb;
    // the light right before it: a leap over empty water begins in the sun and may end in the dark
    ivec3 beside = metCell;
    beside[metAxis] += d[metAxis] > 0.0 ? -1 : 1;
    ivec4 there = cellAt(beside);
    int lamp = (there.r | there.g) == 0 ? there.b : metLight;
    float shade = metAxis == 1 ? (d.y > 0.0 ? 0.55 : 1.0) : metAxis == 2 ? 0.8 : 0.62;
    return vec4(col.rgb * shade * textureLod(Light, (vec2(lamp & 15, lamp >> 4) + 0.5) / 16.0, 0.0).rgb, 1.0);
}

/**
 * Walks from block to block. rel is seen from the camera; the result is what stands there and how far away, or the sky, very far away.
 * bare: only the place is asked for; the colour of a whole block is left out, paint() gives it when it is needed after all.
 * The dearest part of the whole water: whatever is not needed in every step is worked out after the walk has met something.
 */
vec4 blocksAt(vec3 rel, vec3 d, int steps, float wide, bool bare) {
    vec3 start = Stand.xyz + rel, p = start, inv = 1.0 / (abs(d) + 1e-5) * mix(vec3(-1.0), vec3(1.0), greaterThanEqual(d, vec3(0.0)));
    ivec3 forward = ivec3(step(vec3(0.0), d)), corner = ivec3(Corner.xyz + 0.5);
    // where the known blocks end
    vec3 out1 = (mix(Low.xyz, High.xyz, vec3(forward)) - start) * inv, walls = vec3(0.0, -1.0, 0.0);
    float end = knownAt(start) ? min(out1.x, min(out1.y, out1.z)) - 0.0005 : -1.0, t = 0.0, light = 240.0, open = 1.0;
    for (int i = 0; i < steps && t < end; i++) {
        ivec3 cell = ivec3(p), b = (cell + corner) & ivec3(127, 63, 127), s = b >> 4, in1 = b & 15;
        int n = s.y * 64 + s.z * 8 + s.x, leap = 0;
        vec4 c = texelFetch(Cells, ivec2((n & 15) * 64 + (in1.y & 3) * 16 + in1.x, (n >> 4) * 64 + (in1.y >> 2) * 16 + in1.z), 0) * 255.0;
        if (c.r + c.g < 0.5) {
            light = c.b;
            if (i == 0) open = floor((c.b + 0.5) / 16.0) / 15.0;
            leap = int(c.a + 0.5);
        } else if (i > 0) {
            metAxis = walls.x < walls.y ? (walls.x < walls.z ? 0 : 2) : (walls.y < walls.z ? 1 : 2);
            metId = int(c.r + 0.5) | int(c.g + 0.5) << 8;
            metLight = int(light + 0.5);
            metCell = cell;
            // filled cells say in their last number whether the block has no holes, see Around.read
            if (bare && c.a > 0.5) {
                if (reach(p - Stand.xyz, rel.y) < 1.0) bare = false;
                else return vec4(0.0, 0.0, 0.0, t);
            }
            vec4 col = paint(p, d, t, wide);
            if (col.a > 0.4) {
                float sure = reach(p - Stand.xyz, rel.y);
                if (sure <= 0.0) break;
                if (sure < 1.0) col.rgb = mix(skyAt(d) * mix(0.12, 1.0, smoothstep(0.0, 0.4, open)), col.rgb, sure);
                return vec4(col.rgb, t);
            }
        }
        // to the wall of the empty cube this look is in, and a hair beyond
        walls = (vec3((cell >> leap) + forward << leap) - start) * inv;
        t = max(min(walls.x, min(walls.y, walls.z)), t) + 0.0007;
        p = start + d * t;
    }
    return vec4(skyAt(d) * mix(0.12, 1.0, smoothstep(0.0, 0.4, open)), 1e5);
}

vec4 blocksAt(vec3 rel, vec3 d, int steps, float wide) { return blocksAt(rel, d, steps, wide, false); }

/**
 * at and dir as the camera sees them, rel and way the same in the world. grow, first and most: how the steps across the screen grow, the first of them
 * and how far it is worth looking, blur: how soon the smaller pictures of blocks are taken. What the screen does not show comes from the blocks around, so nothing disappears when the view gets narrow.
 * The fourth number is 1 where the look ends in the open sky.
 */
vec4 mirrored(vec3 at, vec3 dir, vec3 rel, vec3 way, float jitter, float grow, float first, float most, int steps, float blur) {
    // whole blocks are known exactly; the screen adds creatures, plants and whatever is further away
    vec4 known = blocksAt(rel, way, steps, blur);
    most = min(most, known.w + 0.5);
    float step = first, t = step * (0.4 + 0.6 * jitter), before = 0.0, last = -1.0;
    // hills too far for the blocks around are only on the screen: right beside it its last column stands for them, or the sky would shine there
    bool alone = known.w > 1e4;
    float side = alone ? 0.12 : 0.0;
    // the way of the look on the screen is a straight line
    vec4 from = ProjMat * vec4(at, 1.0), by = ProjMat * vec4(dir, 0.0);
    for (int i = 0; i < 28 && t < most; i++) {
        vec4 clip = from + by * t;
        if (clip.w <= 0.05) break;
        vec2 uv = clip.xy / clip.w * 0.5 + 0.5;
        if (uv.x < -side || uv.x > 1.0 + side || uv.y < 0.0 || uv.y > 1.0) break;
        uv.x = clamp(uv.x, 0.001, 0.999);
        float behind = -(at.z + dir.z * t) - roughlyAt(uv);
        if (behind > 0.0 && last <= 0.0) { // just went behind something: find the exact place
            float lo = before, hi = t;
            for (int k = 0; k < 6; k++) {
                float mid = 0.5 * (lo + hi);
                vec4 c = from + by * mid;
                vec2 there = c.xy / c.w * 0.5 + 0.5;
                if (-(at.z + dir.z * mid) > distanceAt(vec2(clamp(there.x, 0.001, 0.999), there.y))) hi = mid; else lo = mid;
            }
            // a large gap means the look passed far behind the thing, not into it
            vec4 c = from + by * hi;
            uv = c.xy / c.w * 0.5 + 0.5;
            uv.x = clamp(uv.x, 0.001, 0.999);
            if (abs(-(at.z + dir.z * hi) - distanceAt(uv)) < 0.25 + 0.02 * hi) {
                vec2 edge = smoothstep(vec2(0.0), vec2(0.05), uv) * smoothstep(vec2(0.0), vec2(0.05), 1.0 - uv);
                float sure = alone ? edge.y : edge.x * edge.y;
                // on waves a known block is taken from its smaller pictures, the screen would only sparkle
                if (blur > 0.004 && abs(hi - known.w) < 1.0 + 0.03 * hi) sure *= mix(1.0, 0.25, reach(rel + way * known.w, rel.y));
                vec3 seen = textureLod(SceneColor, uv, 0.0).rgb;
                return vec4(mix(known.rgb, seen, sure), known.w > 1e4 ? 1.0 - sure : 0.0);
            }
        }
        last = behind;
        before = t;
        step *= grow;
        t += step;
    }
    // nothing in the way: the open sky, if this part of it is on the screen
    float sure = 0.0;
    vec3 seen = vec3(0.0);
    vec4 far = from + by * 400.0;
    if (known.w > 1e4 && far.w > 0.05 && way.y > 0.0) {
        vec2 uv = far.xy / far.w * 0.5 + 0.5;
        vec2 edge = smoothstep(vec2(0.0), vec2(0.06), uv) * smoothstep(vec2(0.0), vec2(0.06), 1.0 - uv);
        if (edge.x * edge.y > 0.0 && textureLod(SceneDepth, uv, 0.0).r > 0.99999) {
            sure = edge.x * edge.y;
            seen = textureLod(SceneColor, uv, 0.0).rgb;
        }
    }
    return vec4(mix(known.rgb, seen, sure), known.w > 1e4 ? 1.0 : 0.0);
}
