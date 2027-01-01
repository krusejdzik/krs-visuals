#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:fog.glsl>
#moj_import <krsvisuals:around.glsl>
#moj_import <krsvisuals:water.glsl>
#moj_import <krsvisuals:net.glsl>
#moj_import <krsvisuals:sun.glsl>
#moj_import <krsvisuals:basin.glsl>

uniform sampler2D Ripples; // slope of the rings of raindrops

in vec3 rel;
in vec2 ground;
in vec4 body; // colour of deep water and its clearness
in vec3 lit;
in vec2 pic;
in float open;
in float lift;
in float far;
flat in int kind;

out vec4 fragColor;

#define TIME Shift.w
#define WAVES Place.z
#define CLEAR Place.w

// what the water is like in this place, a river, a swamp and a warm sea are three different waters (render/Shades)
vec3 depths; // the colour that deep water sends back
vec3 lost;   // how much of each colour is lost in one block
float clear;

void waterHere() {
    depths = body.rgb;
    clear = max(CLEAR * body.a, 0.01);
    // the colour that comes back is the one that is not lost
    lost = (0.065 + 0.225 * (1.0 - depths / max(0.001, max(depths.r, max(depths.g, depths.b))))) / clear;
}

/** Slope of the small waves, from three sizes of one picture that move their own ways: xy all of them, zw only the wide ones. */
vec4 small(vec2 p) {
    vec2 a = texture(Swell, p / 32.0 + TIME * vec2(0.012, 0.008)).rg - 0.5;
    vec2 b = texture(Swell, vec2(3.0 * p.x + 4.0 * p.y, -4.0 * p.x + 3.0 * p.y) / 64.0 + TIME * vec2(-0.019, 0.012)).rg - 0.5;
    vec2 c = texture(Swell, vec2(4.0 * p.x - 3.0 * p.y, 3.0 * p.x + 4.0 * p.y) / 16.0 + TIME * vec2(0.023, 0.031)).rg - 0.5;
    // the slopes turn back together with the pictures
    b = vec2(3.0 * b.x - 4.0 * b.y, 4.0 * b.x + 3.0 * b.y) / 5.0;
    c = vec2(4.0 * c.x + 3.0 * c.y, -3.0 * c.x + 4.0 * c.y) / 5.0;
    vec2 wide = a * 0.30 + b * 0.16;
    // gusts: calm and ruffled places take turns
    float gust = 0.55 + 0.9 * texture(Swell, p / 128.0 + TIME * vec2(0.004, 0.003)).b;
    return vec4(wide + (b * 0.10 + c * 0.13 * (1.0 + 0.8 * State.y)) * gust, wide) * WAVES;
}

/** Walls between bubbles of foam, seen only from near. */
float froth(vec2 p) {
    vec2 i = floor(p), f = p - i;
    float a = 8.0, b = 8.0;
    for (int y = -1; y < 2; y++) for (int x = -1; x < 2; x++) {
        vec2 c = i + vec2(x, y), h = fract(sin(vec2(dot(c, vec2(12.7, 31.1)), dot(c, vec2(26.9, 18.3)))) * 4375.85), d = vec2(x, y) + h - f;
        float l = dot(d, d);
        if (l < a) { b = a; a = l; } else b = min(b, l);
    }
    return 1.0 - smoothstep(0.02, 0.42, sqrt(b) - sqrt(a));
}

/** Threads and holes of foam: the thicker it is, the fewer holes. */
float lace(float f) {
    float n = texture(Swell, ground / 3.1 + TIME * vec2(0.010, 0.007)).a + texture(Swell, vec2(ground.y, -ground.x) / 1.9 - TIME * 0.009).a * 0.8
            + texture(Swell, ground.yx / 0.83).a * 0.55 + texture(Swell, ground / 0.31).a * 0.40;
    float edge = mix(1.30, 0.42, sqrt(clamp(f, 0.0, 1.0)));
    // up close it is made of bubbles
    float fine = texture(Swell, ground / 0.13).b * 0.5 + texture(Swell, ground.yx / 0.21).b * 0.5;
    float near = 1.0 - smoothstep(2.0, 5.5, length(rel)), hard = smoothstep(edge, edge + 0.55, n);
    if (near > 0.0 && hard > 0.0) {
        float walls = 0.5 * froth(ground * 29.0) + 0.5 * froth(ground * 61.0 + 7.3), small = 1.0 - smoothstep(0.5, 1.3, length(rel));
        if (small > 0.0) walls = mix(walls, 0.5 * froth(ground * 61.0 + 7.3) + 0.5 * froth(ground * 140.0 + 3.1), small);
        fine = mix(fine, 0.5 * fine + 0.10 + 0.34 * walls, near);
        // at its edge only the walls are left
        hard = mix(hard, smoothstep(0.08, 0.80, hard * (0.35 + 1.0 * walls)), near);
    }
    return hard * mix(0.28, 0.74, clamp(f * 1.2, 0.0, 1.0)) * smoothstep(0.0, 0.05, f) * (0.50 + 0.80 * smoothstep(0.35, 0.65, fine));
}

/** How near the bank is, 0 at half a block. */
float bank(vec3 at) {
    vec3 p = Stand.xyz + at;
    if (!knownAt(p - 1.0) || !knownAt(p + 1.0)) return 0.0;
    ivec3 c = ivec3(p);
    vec2 f = fract(p.xz), side = mix(f, 1.0 - f, step(0.5, f));
    ivec2 to = ivec2(f.x < 0.5 ? -1 : 1, f.y < 0.5 ? -1 : 1);
    ivec4 a = cellAt(c + ivec3(to.x, 0, 0)), b = cellAt(c + ivec3(0, 0, to.y)), d = cellAt(c + ivec3(to.x, 0, to.y));
    float near = 0.5;
    if ((a.r | a.g) != 0) near = min(near, side.x);
    if ((b.r | b.g) != 0) near = min(near, side.y);
    if ((d.r | d.g) != 0) near = min(near, length(side));
    return 1.0 - near * 2.0;
}

// A waterfall is a single aerated sheet. All faces, including the sloped lips, share a
// world-space pattern. A turn in the rock must not restart a strand or reverse its motion.
vec3 cascade(vec2 screen, float dist, float ahead, float sun) {
    float height = rel.y - Shift.y;
    // Whole periods across the 512-block origin wrap. Positive time on world Y runs downhill.
    vec2 p = vec2(dot(ground, vec2(102, -77)), dot(ground, vec2(67, 92))) / 512.0;
    vec4 a = texture(Swell, vec2(p.x, height * 0.046 + TIME * 0.175));
    vec4 b = texture(Swell, vec2(p.y, height * 0.062 + TIME * 0.29));
    vec4 detail = texture(Swell, vec2(p.x + p.y, height * 0.12 + TIME * 0.625) + (a.rg - 0.5) * 0.05);
    float air = smoothstep(0.34, 0.72, a.b * 0.46 + b.b * 0.34 + detail.b * 0.20);
    float strands = smoothstep(0.44, 0.77, detail.g * 0.6 + a.g * 0.4);

    // Refraction through a thin curtain, with a depth test to keep the foreground sharp.
    float behind = max(distanceAt(screen) / ahead - dist, 0.0);
    float thickness = min(behind, 1.6);
    vec3 ripple = vec3(a.r - 0.5, (detail.r - 0.5) * 0.45, b.r - 0.5);
    vec2 shift = (mat3(ModelViewMat) * ripple).xy * vec2(ProjMat[0][0], ProjMat[1][1]);
    vec2 to = clamp(screen + shift * (0.32 * Look.x * thickness / (dist + thickness)), 0.001, 0.999);
    if (distanceAt(to) < (dist + 0.02) * ahead) to = screen;
    vec3 rock = textureLod(SceneColor, to, 0.0).rgb;
    float density = 1.0 - exp(-(1.28 + 0.30 * thickness + air * 0.9) / max(clear, 0.1));
    vec3 colour = mix(rock, depths * lit * (1.42 + 0.56 * sun), density);
    vec3 light = lit * vec3(0.87, 0.95, 0.99);
    float foam = 0.03 + 0.29 * air + 0.21 * strands + 0.11 * detail.a;
    float contact = movedAt(BasinPlace, rel).w * (1.0 - smoothstep(0.06, 0.55, abs(rel.y - BasinPlace.z)));
    foam += contact * (0.14 + detail.b * 0.34);
    float shine = State.z * (0.02 + 0.08 * sun) * (0.25 + 0.75 * strands);
    return mix(colour, light, min(foam + shine, 1.0));
}

void main() {
    waterHere();
    float dist = max(length(rel), 0.0001);
    vec3 look = rel / dist;
    float ahead = max(abs((ModelViewMat * vec4(look, 0.0)).z), 0.05); // from depth on the screen to length of the look
    vec2 screen = gl_FragCoord.xy / vec2(textureSize(SceneDepth, 0));
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));

    vec2 lean = leanOf(Sun.xyz);
    float sun = Sun.w * smoothstep(0.55, 0.95, open);
    if (sun > 0.01) sun *= sunAt(SunPlace, lean, rel, true);
    if (kind == 3) {
        vec3 fall = cascade(screen, dist, ahead, sun);
        fragColor = apply_fog(vec4(fall, 1.0), dist, far, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
        fragColor.a = 1.0;
        return;
    }
    // ---- the shape
    vec3 flat1 = normalize(cross(dFdx(rel), dFdy(rel)));
    if (dot(flat1, look) > 0.0) flat1 = -flat1;
    bool under = kind != 2 && rel.y > 0.0 && flat1.y < 0.0;
    // waves that rush past blur into calmer water, as they do for the eye
    vec4 waves = small(ground) * (1.0 - 0.45 * More.y);
    vec2 slope = waves.xy, wide = waves.zw;
    vec3 up;
    float foam = 0.0, aeration = 0.0;
    if (kind == 2) {
        // Exposed edges of quiet water do not produce waterfall foam.
        up = normalize(flat1 + vec3(slope.x, slope.y * 0.3, -slope.x));
    } else {
        if (kind == 1) {
            vec4 here = texture(Blocks, pic), even = textureLod(Blocks, pic, 4.0);
            foam = smoothstep(-0.01, 0.18, here.g - even.g) * 0.16;
            vec3 n = under ? -flat1 : flat1;
            vec2 down = -n.xz / max(n.y, 0.2);
            slope += down;
            wide += down;
        } else {
            vec2 s = swell(ground, TIME).yz * 0.075 * lift * (1.0 - 0.3 * More.y);
            slope += s;
            wide += s;
        }
        // what really moves here: waves of whoever swims, falls in or splashes, and the foam they left
        vec4 moved = movedAt(BasinPlace, rel);
        slope += moved.xy;
        wide += moved.xy;
        float white = moved.w;
        // Turbulent water scatters light even in the gaps between bubbles.
        aeration = white * white;
        if (dist < 40.0 && !under && kind == 0 && WAVES > 0.6) {
            // waves break on the bank, one after another
            float near = bank(rel - vec3(0.0, 0.4, 0.0)), wash = 0.5 + 0.5 * sin(TIME * 1.1 + dot(ground, vec2(0.23, 0.31)) + (moved.z + waves.x) * 4.0);
            white = max(white, smoothstep(0.62 - 0.40 * wash, 1.15, near) * min(WAVES - 0.6, 0.8) * (0.35 + 0.45 * wash) * (1.0 - smoothstep(26.0, 40.0, dist)));
        }
        if (white > 0.004) foam = max(foam, lace(white));
        if (State.w > 0.5 && State.x > 0.01 && open > 0.5) {
            float footprint = length(fwidth(ground)) * 0.5;
            vec2 r = (textureLod(Ripples, ground / 6.4, 0.0).rg + 0.7 * textureLod(Ripples, (ground.yx + 1.37) / 4.0, 0.0).gr) * 2.0 - 1.7;
            slope += r * 0.50 * (1.0 - smoothstep(0.02, 0.09, footprint)) * smoothstep(0.5, 0.9, open);
        }
        up = normalize(vec3(-slope.x, 1.0, -slope.y));
    }

    vec3 col;
    vec3 deep = depths * mix(lit, vec3(dot(lit, vec3(0.333))), 0.3);
    if (under) {
        // ---- from below: the world above in a circle, all around it the water mirrored
        vec3 n = -up, out1 = refract(look, n, 1.333);
        vec3 back = reflect(look, n);
        back.y = min(back.y, -0.02);
        vec3 mirror = deep * 1.6, above = mirror;
        float through = 0.0;
        if (dot(out1, out1) > 0.1) {
            out1.y = max(out1.y, 0.03);
            out1 = normalize(out1);
            float c = clamp(dot(out1, up), 0.0, 1.0);
            through = 1.0 - (0.02 + 0.98 * pow(1.0 - c, 5.0));
            // a block lying on the water is met at once
            vec4 known = blocksAt(rel + vec3(0.0, 0.02, 0.0), out1, Look.w > 0.5 ? 28 : 56, 0.0015);
            above = known.rgb;
            // creatures and boats on the water are only on the screen
            vec2 to = clamp(screen + slope * 0.05, 0.002, 0.998);
            float gap = distanceAt(to) / ahead - dist;
            if (gap > 0.0 && gap < min(known.w - 0.6, 7.0)) above = mix(textureLod(SceneColor, to, 0.0).rgb, above, smoothstep(5.0, 7.0, gap));
            float to1 = max(dot(out1, Sun.xyz), 0.0);
            above += vec3(1.0, 0.95, 0.82) * (pow(to1, 260.0) * 1.6 + 0.16 * pow(to1, 14.0)) * Sun.w * step(1e4, known.w);
        }
        if (through < 0.96) {
            vec4 known = blocksAt(rel - vec3(0.0, 0.02, 0.0), back, Look.w > 0.5 ? 16 : 32, 0.006);
            mirror = mix(mirror, known.rgb, exp(-min(known.w, 200.0) * 0.16 / clear));
        }
        col = mix(mirror * (0.55 + 0.45 * State.z), above, through);
        col = mix(col, deep * 1.5 + lit * 0.2, aeration * 0.65);
    } else {
        // ---- from above
        float facing = clamp(dot(-look, up), 0.0, 1.0);
        float behind = distanceAt(screen) / ahead - dist, there = max(behind, 0.0), down;
        vec2 to = screen;
        vec4 own = vec4(0.0);
        vec3 at = rel + look * there;
        if (kind == 2) {
            vec3 seenUp = mat3(ModelViewMat) * vec3((up - flat1).x, 0.0, (up - flat1).z);
            to = clamp(screen + seenUp.xy * vec2(ProjMat[0][0], ProjMat[1][1]) * 0.24 * clamp(behind, 0.0, 3.0) / (dist + clamp(behind, 0.0, 3.0)), 0.002, 0.998);
            there = distanceAt(to) / ahead - dist;
            if (there < 0.03) { to = screen; there = behind; }
            there = down = clamp(there, 0.0, 1.0);
        } else {
            // light turns towards the vertical in water: the bottom seems higher than it is and moves with every wave
            down = there * max(-look.y, 0.0);
            // the bent look ends lower on the screen; near its bottom that would be below the picture, where plants and fish are not drawn,
            // so there it bends less and less. The waves bend it as everywhere. Never decide this from the depth of the pixel: it jumps at every leaf
            vec3 calm = refract(look, vec3(0.0, 1.0, 0.0), 1.0 / 1.333);
            vec4 lowest = ProjMat * vec4(mat3(ModelViewMat) * calm, 0.0);
            float drop = lowest.w > 0.05 ? screen.y - (lowest.y / lowest.w * 0.5 + 0.5) : 1.0, room = max(screen.y - 0.012, 0.0) / (1.5 * max(drop, 0.0) + 0.16);
            room = mix(1.0, room / pow(1.0 + room * room * room, 1.0 / 3.0), smoothstep(0.0, 0.025, drop));
            vec3 way = normalize(mix(look, mix(look, calm, room) + refract(look, normalize(vec3(-wide.x, 1.0, -wide.y)), 1.0 / 1.333) - calm, Look.x));
            float near = (1.0 - smoothstep(26.0, 44.0, dist)) * (1.0 - smoothstep(14.0, 21.0, -rel.y));
            // A steep lip can bend the ray above the horizon. Keep the screen depth in that case.
            if (near > 0.0 && down > 0.02 && way.y < -0.05) {
                // the blocks around say where the bent look ends; the picture of the screen has the real light, plants and fish in that place
                vec4 known = blocksAt(rel - vec3(0.0, 0.03, 0.0), way, 48, 0.002, true);
                if (known.w < 1e4) {
                    vec3 p = rel - vec3(0.0, 0.03, 0.0) + way * known.w;
                    vec4 clip = ProjMat * ModelViewMat * vec4(p, 1.0);
                    vec2 uv = clip.xy / clip.w * 0.5 + 0.5;
                    vec2 edge = smoothstep(vec2(0.0), vec2(0.03, 0.008), uv) * smoothstep(vec2(0.0), vec2(0.03), 1.0 - uv);
                    float sure = clip.w > 0.05 ? edge.x * edge.y : 0.0;
                    if (sure > 0.0) {
                        // the colour is mixed from neighbours, so the nearest of them counts, or upright edges leave a thin line
                        float px = 1.0 / float(textureSize(SceneDepth, 0).x);
                        vec3 q = p * (min(distanceAt(uv), min(distanceAt(uv - vec2(px, 0.0)), distanceAt(uv + vec2(px, 0.0)))) / clip.w);
                        // a bank, a boat or another block between the eye and that place must not be drawn into the water
                        sure *= smoothstep(0.0, 0.06, rel.y - q.y);
                        // it is the same face when both lie in one plane
                        vec3 hit = Stand.xyz + p, wall = abs(fract(hit + 0.5) - 0.5), gap = abs(q - p);
                        // A distant or empty screen sample cannot supply the colour of the nearby bed.
                        sure *= 1.0 - smoothstep(3.0, 9.0, length(gap));
                        float apart1 = wall.y <= min(wall.x, wall.z) ? gap.y : wall.x < wall.z ? gap.x : gap.z;
                        if (apart1 > 0.02 + 0.003 * length(p)) {
                            // deep enough against rough numbers, shallow enough for the edges, and a little to both sides for upright corners
                            vec3 beside = vec3(-q.z, 0.0, q.x) / max(length(q.xz), 0.01) * (0.03 + 0.002 * length(q));
                            for (int k = 0; k < 6; k++) {
                                vec3 inside = Stand.xyz + q + normalize(q) * (k == 1 ? 0.012 : k > 3 ? 0.0 : 0.07) + (k < 2 ? vec3(0.0) : (k & 1) == 0 ? beside : -beside);
                                if (!knownAt(inside)) break;
                                ivec3 b = ivec3(inside);
                                ivec4 c = cellAt(b);
                                if ((c.r | c.g) != 0 && b != ivec3(hit + way * 0.03)) { sure = 0.0; break; }
                            }
                        }
                    }
                    to = mix(screen, uv, near);
                    // The unrefracted colour belongs to the original screen ray. Shortening that
                    // path by the angle of a different ray exposes distant reefs at the horizon.
                    there = mix(there, known.w, near);
                    down = mix(down, known.w * -way.y, near);
                    at = mix(at, p, near);
                    if (sure < 1.0 && known.r + known.g + known.b == 0.0) known.rgb = paint(Stand.xyz + rel - vec3(0.0, 0.03, 0.0) + way * known.w, way, known.w, 0.002).rgb;
                    own = vec4(known.rgb, near * (1.0 - sure));
                }
            }
        }
        vec3 below = textureLod(SceneColor, to, 0.0).rgb;
        // the colours of light are not bent alike
        vec2 apart = (to - screen) * 0.022 * Look.x, px = 1.0 / vec2(textureSize(SceneColor, 0));
        apart *= min(1.0, 2.5 / max(length(apart / px), 0.01));
        if (kind != 2 && length(apart / px) > 0.3) {
            // but never with the colour of something that stands before the place
            float limit = distanceAt(to) - 0.5;
            if (distanceAt(to - apart) > limit) below.r = textureLod(SceneColor, to - apart, 0.0).r;
            if (distanceAt(to + apart) > limit) below.b = textureLod(SceneColor, to + apart, 0.0).b;
        }
        below = mix(below, own.rgb, own.a);

        if (Look.y > 0.5 && kind != 2 && dist < 64.0 && Sun.w * open > 0.02) {
            // only on ground that lies flat: walls would show it as stripes
            float high = at.y - Shift.y, floor1 = 1.0 - smoothstep(0.03, 0.10, abs(high - floor(high + 0.5)));
            float amount = Sun.w * smoothstep(0.55, 0.95, open) * smoothstep(0.10, 0.80, down) * exp(-down * 0.20) * (1.0 - smoothstep(36.0, 64.0, dist)) * floor1;
            if (amount > 0.01) {
                vec4 lens = movedAt(BasinPlace, vec3(at.x + lean.x * down, rel.y, at.z + lean.y * down));
                float c = lens.z * 1.6 * smoothstep(0.1, 0.6, down) + net(ground + (at.xz - rel.xz) + lean * down, TIME, clamp(log2(dist * 0.11) + 0.4 + down * 0.15, 0.0, 6.0));
                float shade = sunAt(SunPlace, lean, at, true);
                below *= 1.0 + ((clamp(c, 0.45, 2.6) - 0.95) * 0.20 * shade * min(0.4 + 0.6 * WAVES, 1.3) - 0.10 * (1.0 - shade)) * amount;
            }
        }
        // what is lost on the way comes back as the colour of the water
        vec3 stays = exp(-lost * (there + 0.45 * down));
        float murk = 1.0 - exp(-there * (0.16 / clear + 0.004));
        // Beyond the local block map the screen can show sky behind the water. Fade the
        // remaining contrast into the biome's deep colour before the end of the map.
        float distant = smoothstep(16.0, 42.0, there);
        below = below * stays * (1.0 - distant) + deep * mix(murk, 1.0, distant) * (0.80 + 0.35 * sun);
        // light shining through the backs of the waves
        below += depths * lit * max(dot(waves.zw, -look.xz), 0.0) * 1.1 * sun * smoothstep(0.3, 2.0, there);

        float fresnel = 0.02 + 0.98 * pow(1.0 - facing, 5.0);
        // from far away one sees the sides of waves turned to the eye, never a perfect mirror
        float rough = smoothstep(6.0, 60.0, dist) * min(WAVES, 1.0);
        fresnel = mix(fresnel, min(fresnel * 0.92, 0.66), rough);
        float shine = fresnel * State.z * (kind == 2 ? 0.55 : 1.0);
        vec3 bounce = reflect(look, up);
        bounce.y = kind == 2 ? bounce.y : max(abs(bounce.y), 0.02) + 0.05 * rough;
        bounce = normalize(bounce);
        vec4 mirror = vec4(skyAt(bounce) * smoothstep(-0.05, 0.4, open), 1.0);
        // looking steeply down the mirror has two parts in a hundred: the sky alone is enough there
        float seen = smoothstep(0.024, 0.050, shine);
        if (seen > 0.0 && State.z > 0.01) {
            vec3 at = (ModelViewMat * vec4(rel, 1.0)).xyz, way = mat3(ModelViewMat) * bounce;
            vec4 real = mirror;
            if (Look.w < 0.99) real = mirrored(at, way, rel, bounce, jitter, 1.24, max(0.22, dist * 0.035), shine < 0.06 ? 0.0 : 160.0, dist < 40.0 ? 60 : 40, 0.012);
            if (Look.w > 0.01) {
                vec4 less = blocksAt(rel, bounce, 30, 0.012);
                less.w = step(1e4, less.w);
                real = Look.w < 0.99 ? mix(real, less, Look.w) : less;
            }
            mirror = mix(mirror, real, seen);
        }
        col = mix(below, mirror.rgb, shine);

        // the sun on the waves; small far waves make it a wide path
        vec3 half1 = normalize(Sun.xyz - look);
        float sharp = mix(7000.0, 190.0, smoothstep(0.0, 1.0, sqrt(clamp(dist / 50.0, 0.0, 1.0))));
        // in a fast flight every glint lasts one frame only: the eye sees a soft shine there, not flashes
        sharp = mix(sharp, min(sharp, 420.0), More.y);
        float spark = pow(max(dot(up, half1), 0.0), sharp) * (sharp / 7000.0 * 0.9 + 0.30) * (1.0 - 0.45 * More.y);
        col += vec3(1.0, 0.93, 0.78) * spark * sun * mirror.w * State.z * 1.5;

        col = mix(col, deep * 1.35 + lit * vec3(0.28, 0.30, 0.31), aeration);
        col = mix(col, lit * vec3(0.90, 0.95, 0.97), foam);
        // no hard line where water ends
        if (kind != 2) col = mix(textureLod(SceneColor, screen, 0.0).rgb, col, smoothstep(0.0, 0.10, behind));
    }
    fragColor = apply_fog(vec4(col, 1.0), dist, far, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
    fragColor.a = 1.0;
}
