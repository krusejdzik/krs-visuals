#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// Skies of the day. Drawn into a picture of half the size (render/DaySky); random values come from a picture, see render/Noise.
//   ColorModulator = first colour, strength      ModelOffset = mode, amount of clouds, brightness
//   TextureMat[0]  = second colour, time         TextureMat[2] = direction of the sun, night 0..1
//   TextureMat[3]  = colour of the vanilla sky  TextureMat[1].z = rain, .w = storm

uniform sampler2D Noise;

in vec3 skyDir;

out vec4 fragColor;

#moj_import <krsvisuals:veil.glsl>

#define COLOR_A ColorModulator.rgb
#define COLOR_B TextureMat[0].rgb
#define TIME TextureMat[0].w
#define SUN TextureMat[2].xyz
#define SKY TextureMat[3].rgb
#define AMOUNT ModelOffset.y

float layer(vec2 p, ivec2 off) {
    vec2 i = floor(p), f = p - i;
    f = f * f * (3.0 - 2.0 * f);
    vec4 v = texelFetch(Noise, (ivec2(i) + off) & 255, 0);
    return mix(mix(v.r, v.g, f.x), mix(v.b, v.a, f.x), f.y);
}

float flat2(vec2 p) { return layer(p, ivec2(0)); }

/** Noise that also changes with z. */
float krsNoise3(vec3 p) {
    float i = floor(p.z), f = p.z - i;
    f = f * f * (3.0 - 2.0 * f);
    ivec2 off = ivec2(37, 17) * int(i);
    return mix(layer(p.xy, off), layer(p.xy, off + ivec2(37, 17)), f);
}

const mat2 TURN = mat2(1.6, 1.2, -1.2, 1.6);

float fbm(vec2 p, int octaves) {
    float sum = 0.0, amp = 0.5;
    for (int i = 0; i < octaves; i++) {
        sum += amp * flat2(p);
        p = TURN * p + 7.3;
        amp *= 0.5;
    }
    return sum / (1.0 - amp * 2.0);
}

float hash(vec2 c) { return texelFetch(Noise, ivec2(c) & 255, 0).r; }

/** Where a look towards d meets a layer h high above a round earth. */
float shell(float up, float h) {
    const float R = 46.0;
    return -R * up + sqrt(R * R * up * up + 2.0 * R * h + h * h);
}

/** Light of the sun: white at noon, orange low above the horizon, gone below it. */
vec3 sunlight() {
    float h = SUN.y;
    return mix(vec3(1.0, 0.47, 0.22), vec3(1.0, 0.965, 0.90), smoothstep(-0.04, 0.36, h)) * smoothstep(-0.26, 0.04, h);
}

/** What the shaded side of a cloud shows: the sky around it. */
vec3 shade() {
    float grey = dot(SKY, vec3(0.3, 0.5, 0.2));
    return mix(SKY, vec3(grey), 0.42) * 0.86 + vec3(0.10, 0.055, 0.075) * smoothstep(0.30, 0.0, abs(SUN.y));
}

/** Haze and the shine around the sun, under everything else. */
vec4 air(vec3 d, float around) {
    vec3 sun = sunlight();
    float low = 1.0 - smoothstep(0.0, 0.42, d.y), high = smoothstep(0.25, 1.0, d.y);
    float glow = pow(max(around, 0.0), 6.0) * 0.16 + pow(max(around, 0.0), 40.0) * 0.24;
    vec3 col = sun * glow + mix(SKY, sun, 0.45) * low * 0.16;
    // the top of the sky is deeper than vanilla paints it
    vec3 deep = SKY * vec3(0.52, 0.70, 0.90);
    return vec4(col + deep * high * 0.55, clamp(glow * 0.5 + low * 0.14 + high * 0.55, 0.0, 1.0));
}

void over(inout vec4 under, vec4 top) { under = top + under * (1.0 - top.a); }

// ------------------------------------------------------------------ 0 summer clouds

/** Round lumps instead of the soft hills of plain noise. */
float billow(vec2 p, int octaves) {
    float sum = 0.0, amp = 0.5;
    for (int i = 0; i < octaves; i++) {
        float n = 2.0 * flat2(p) - 1.0;
        sum += amp * (1.0 - n * n * 1.6);
        p = TURN * p + 3.7;
        amp *= 0.5;
    }
    return sum / (1.0 - amp * 2.0);
}

/** How deep inside of a cloud a point is: flat below, domes above. */
float heap(vec2 p, float h, float cover) {
    float big = fbm(p, 2) * 0.72 + billow(p * 2.3 + 11.0, 2) * 0.28;
    return big - (0.655 - cover + 0.27 * h * h + 0.16 * smoothstep(0.12, 0.0, h));
}

vec4 heaps(vec3 d, float cover, float size, float jitter, float around) {
    if (d.y < 0.005) return vec4(0);
    const int STEPS = 16;
    float near = shell(d.y, 1.0), far = shell(d.y, 1.50);
    vec2 wind = vec2(TIME * 0.012, TIME * 0.004);
    vec3 sun = sunlight(), dark = shade();
    vec2 toSun = SUN.xz * 0.13 * size;
    float upSun = max(SUN.y, 0.10) * 0.20;
    vec4 sum = vec4(0);
    float edge = pow(max(around, 0.0), 12.0);
    for (int i = 0; i < STEPS; i++) {
        float h = (float(i) + 0.25 + 0.5 * jitter) / float(STEPS);
        vec2 p = d.xz * mix(near, far, h) * size + wind;
        float body = heap(p, h, cover);
        if (body < -0.02) continue;
        // small lumps eat into the edge
        float crumbs = billow(p * 7.3 + vec2(h * 2.7, -h * 3.1) - wind * 1.5, 3);
        float a = clamp((body - (1.0 - crumbs) * (0.10 + 0.07 * h)) * 15.0, 0.0, 1.0);
        if (a < 0.01) continue;
        float before = max(heap(p + toSun, h + upSun, cover), 0.0);
        // bright where little cloud lies before the sun, never quite dark inside: light goes round in there
        float light = 0.30 + 0.70 * exp(-before * 11.0);
        light *= 0.52 + 0.48 * smoothstep(0.0, 0.50, h);
        light *= 0.80 + 0.24 * crumbs;
        vec3 col = dark * (0.66 + 0.22 * h + 0.17 * crumbs) + sun * light * 0.80 + sun * edge * exp(-before * 26.0) * 0.45;
        a *= 0.60;
        sum += vec4(min(col, vec3(1.04)) * a, a) * (1.0 - sum.a);
        if (sum.a > 0.97) break;
    }
    // far ones melt into the haze of the horizon
    return sum * smoothstep(0.015, 0.17, d.y);
}

// ------------------------------------------------------------------ 1 feather clouds

float feathers(vec2 p, float t) {
    float bow = fbm(p * 0.33 + 40.0, 2) - 0.5;
    // threads lie along the wind and bend only a little
    float across = p.y + bow * 1.5 + 0.16 * sin(p.x * 1.3 + bow * 5.0), along = p.x + bow * 0.6;
    float patches = smoothstep(0.60 - 0.20 * AMOUNT, 0.86 - 0.14 * AMOUNT, fbm(vec2(along * 0.34, across * 0.85) + 9.0, 3));
    if (patches <= 0.0) return 0.0;
    float threads = fbm(vec2(along * 0.55 + across * 0.35, across * 3.1) + t, 4), fine = fbm(vec2(along * 1.3 + across * 1.2, across * 11.0) + 17.0, 3);
    float puff = fbm(vec2(along, across) * 2.6 + 5.0, 3);
    return patches * smoothstep(0.30, 1.02, threads * 0.62 + fine * 0.30 + puff * 0.22);
}

vec4 cirrus(vec3 d, float around) {
    if (d.y < 0.01) return vec4(0);
    float t = TIME * 0.006;
    vec2 p = mat2(0.80, 0.60, -0.60, 0.80) * d.xz * shell(d.y, 1.6) * 0.95 + vec2(t * 1.5, 0.0);
    float a = feathers(p, t);
    float thin = feathers(mat2(0.94, -0.34, 0.34, 0.94) * p * 0.6 + 23.0, t) * 0.6;
    a = clamp(a * 1.15 + thin * (1.0 - a), 0.0, 0.93) * smoothstep(0.02, 0.20, d.y);
    vec3 col = sunlight() * (0.86 + 0.22 * pow(max(around, 0.0), 8.0)) + shade() * 0.17;
    return vec4(min(col, vec3(1.05)) * a, a);
}

// ------------------------------------------------------------------ 2 little lambs

/** Round lumps in rows: how far inside one the point is. */
float lumps(vec2 p) {
    vec2 home = floor(p), f = p - home;
    float best = 0.0;
    for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
        vec2 c = vec2(x, y);
        vec4 h = texelFetch(Noise, ivec2(home + c) & 255, 0);
        vec2 off = c + 0.5 + (vec2(h.r, fract(h.r * 7.31 + h.g)) - 0.5) * 0.62 - f;
        float r = 0.46 + 0.26 * fract(h.b * 5.7 + h.r);
        float v = 1.0 - dot(off, off) / (r * r);
        // neighbours grow together softly
        best = max(best, v) + 0.12 * max(min(best, v), 0.0);
    }
    return best;
}

vec4 lambs(vec3 d, float around) {
    if (d.y < 0.01) return vec4(0);
    float t = TIME * 0.007;
    vec2 p = d.xz * shell(d.y, 1.3) * 0.92 + vec2(t, t * 0.4);
    float where = smoothstep(0.56 - 0.26 * AMOUNT, 0.78 - 0.22 * AMOUNT, fbm(p * 0.40 + 3.0, 3));
    if (where <= 0.0) return vec4(0);
    vec2 bend = vec2(fbm(p * 0.7, 2), fbm(p * 0.7 + 51.0, 2)) - 0.5;
    const mat2 ROWS = mat2(0.86, 0.5, -0.5, 0.86);
    vec2 q = ROWS * (p + bend * 0.8) * vec2(3.0, 4.1), s = ROWS * SUN.xz * 0.34;
    vec2 rough = vec2(fbm(q * 1.7, 3), fbm(q * 1.7 + 29.0, 3)) - 0.5;
    float crumbs = billow(q * 2.9, 2) - 0.6;
    float thick = lumps(q + rough * 0.42) + crumbs * 0.45 - (1.0 - where) * 1.0;
    float a = smoothstep(-0.12, 0.42, thick);
    if (a <= 0.0) return vec4(0);
    float other = lumps(q + rough * 0.42 + s) + crumbs * 0.36;
    float light = clamp(0.70 + 0.34 * (thick - other) + 0.22 * (1.0 - smoothstep(0.0, 0.9, thick)), 0.30, 1.1);
    vec3 col = shade() * 0.62 + sunlight() * light * (0.70 + 0.30 * pow(max(around, 0.0), 8.0));
    a *= 0.95 * smoothstep(0.02, 0.17, d.y);
    return vec4(min(col, vec3(1.05)) * a, a);
}

// ------------------------------------------------------------------ 3 rainbow

/** 0 violet .. 1 red. */
vec3 spectrum(float x) {
    vec3 c = clamp(vec3(1.5) - abs(vec3(4.6) * (x - vec3(0.86, 0.55, 0.24))), 0.0, 1.0);
    c.r += 0.45 * exp(-pow((x - 0.04) * 6.0, 2.0));
    return mix(min(c, vec3(1)), vec3(1), 0.26);
}

float strip(float x) { return smoothstep(-0.12, 0.22, x) * smoothstep(1.12, 0.80, x); }

vec4 rainbow(vec3 d) {
    // stands to the north, away from the way of the sun, and leans with it a little
    vec3 c = normalize(vec3(-0.42 * SUN.x, -0.24, -1.0));
    float deg = degrees(acos(clamp(dot(d, c), -1.0, 1.0)));
    if (deg > 58.0) return vec4(0);
    float veil = 0.62 + 0.55 * fbm(d.xz * 3.0 / (d.y + 0.35) + TIME * 0.02, 3);
    float strong = smoothstep(-0.10, 0.12, SUN.y) * smoothstep(0.0, 0.13, d.y) * veil;
    float a = (deg - 39.6) / 3.4, b = (55.4 - deg) / 5.0;
    float first = strip(a) * 0.56, second = strip(b) * 0.20;
    vec4 sum = vec4(spectrum(a), 1.0) * first + vec4(spectrum(b), 1.0) * second * (1.0 - first);
    // brighter inside, darker between the two
    float inner = smoothstep(42.0, 39.0, deg) * exp(-max(41.0 - deg, 0.0) * 0.045) * 0.15;
    float between = smoothstep(43.0, 44.5, deg) * smoothstep(52.0, 49.5, deg) * 0.07;
    // faint copies inside the first arc
    float e = (deg - 37.7) / 1.8;
    sum += vec4(spectrum(e), 1.0) * strip(e) * 0.10 * (1.0 - sum.a);
    sum.rgb += inner;
    sum.a = clamp(sum.a + inner * 0.8 + between, 0.0, 1.0);
    return vec4(sum.rgb * mix(sunlight(), vec3(1), 0.35), sum.a) * strong;
}

// ------------------------------------------------------------------ 4 halo

float line(float x, float w) { return exp(-pow(x / w, 2.0)); }

/** A ring that begins sharply with red inside and fades out bluish. */
vec3 ring(float off, float wide) {
    vec3 x = vec3(off, off - wide * 0.22, off - wide * 0.46);
    vec3 c = smoothstep(vec3(-wide * 0.20), vec3(wide * 0.14), x) * exp(-max(x, 0.0) / wide * vec3(1.8, 1.55, 1.3));
    return mix(c, vec3(dot(c, vec3(0.34))), 0.30);
}

vec4 halo(vec3 d, float around, float pixel) {
    vec3 sun = sunlight();
    float t = TIME * 0.006;
    vec2 p = d.xz * shell(max(d.y, 0.0), 2.0) * 0.5 + vec2(t, 0.0);
    // a thin veil of ice crystals
    float veil = 0.42 + 0.75 * fbm(p + fbm(p * 0.7, 3) * 1.4, 4) * (0.6 + 0.5 * fbm(p * vec2(1.0, 6.0), 3));
    float white = clamp(0.30 * AMOUNT * veil + 0.24 * pow(max(around, 0.0), 5.0), 0.0, 0.75) * smoothstep(-0.02, 0.18, d.y);
    vec4 sum = vec4((sun * 0.86 + shade() * 0.14) * white, white);

    float deg = degrees(acos(clamp(around, -1.0, 1.0)));
    vec3 light = ring(deg - 21.7, 4.6) * 0.27 + ring(deg - 45.6, 6.0) * 0.075;
    // the ring darkens the sky inside of it
    float inside = smoothstep(21.8, 20.6, deg) * smoothstep(6.0, 17.0, deg);

    float high = degrees(asin(clamp(d.y, -1.0, 1.0))), sunHigh = degrees(asin(clamp(SUN.y, -1.0, 1.0)));
    float flatSun = max(length(SUN.xz), 0.05), off = high - sunHigh;
    float turn = degrees(acos(clamp(dot(normalize(d.xz + 1e-5), SUN.xz / flatSun), -1.0, 1.0)));
    float round = smoothstep(62.0, 40.0, sunHigh); // these need a sun that is not overhead
    // two false suns with tails, on a pale circle at the height of the sun
    float dog = turn * flatSun - 22.6;
    vec3 false2 = vec3(line(dog + 0.5, 1.0), line(dog - 0.2, 1.1), line(dog - 1.0, 1.5)) * line(off, 1.3)
            + vec3(0.42) * smoothstep(-0.2, 1.6, dog) * exp(-max(dog, 0.0) * 0.16) * line(off, 0.8);
    light += false2 * 0.85 * round;
    light += vec3(0.085) * line(off, 0.55) * smoothstep(3.0, 9.0, turn) * round;
    // the arc that touches the ring above, and a pillar of light
    float side = turn * flatSun, up = off - 21.9 - side * side * 0.0085;
    light += ring(up, 3.6) * 0.42 * smoothstep(22.0, 2.0, side) * step(turn, 90.0) * round;
    light += vec3(0.20) * line(turn * cos(radians(high)), 0.9) * exp(-abs(off) * 0.10) * round * step(turn, 90.0);
    // crystals that flash for a moment
    vec2 q = vec2(atan(d.z, d.x) * 38.0, high * 0.75), cell = floor(q);
    vec4 h = texelFetch(Noise, ivec2(cell) & 255, 0);
    float beat = pow(max(sin(TIME * (0.6 + h.g) + h.r * 40.0), 0.0), 24.0);
    float spark = smoothstep(0.16, 0.0, length(q - cell - 0.5 - (vec2(h.g, h.b) - 0.5) * 0.6)) * beat * step(0.70, h.r);
    light += vec3(0.55, 0.60, 0.66) * spark * exp(-abs(deg - 24.0) * 0.07);

    light *= sun * smoothstep(-0.02, 0.10, d.y) * (0.72 + 0.4 * veil);
    sum.rgb *= 1.0 - 0.18 * inside;
    sum.rgb += light;
    sum.a = clamp(sum.a + dot(light, vec3(0.16)) + inside * 0.05, 0.0, 1.0);
    return sum;
}

// ------------------------------------------------------------------ 5 pearl clouds

vec4 pearl(vec3 d, float around) {
    if (d.y < 0.01) return vec4(0);
    float t = TIME * 0.010;
    vec2 p = mat2(0.92, -0.38, 0.38, 0.92) * d.xz * shell(d.y, 1.5) * 0.80 + vec2(t * 0.6, -t * 0.2);
    float bow = fbm(p * 0.45 + t * 0.3, 2) - 0.5;
    vec2 q = vec2(p.x + bow * 0.8, p.y + bow * 1.6);
    // smooth lenses lying across the wind
    float lens = krsNoise3(vec3(q * vec2(0.55, 1.5), t * 1.3)) * 0.66 + krsNoise3(vec3(q * vec2(1.2, 3.4) + 19.0, t * 2.0)) * 0.34;
    float thick = lens - (0.62 - 0.17 * AMOUNT);
    float a = smoothstep(0.0, 0.26, thick);
    if (a <= 0.003) return vec4(0);
    float waves = 0.5 + 0.5 * sin(q.y * 15.0 + q.x * 2.0 + bow * 16.0 + flat2(q * vec2(1.5, 3.0)) * 4.0);
    // the colour follows the thickness and the way to the sun, like oil on water
    float phase = thick * 2.3 + bow * 0.9 + (1.0 - around) * 0.9 + waves * 0.07;
    vec3 sheen = 0.5 + 0.5 * cos(6.2832 * (phase + vec3(0.02, 0.36, 0.68)));
    vec3 own = mix(COLOR_A, COLOR_B, 0.5 + 0.5 * cos(6.2832 * phase));
    sheen = mix(sheen, own, 0.30);
    float edge = 1.0 - smoothstep(0.05, 0.36, thick);
    vec3 col = mix(vec3(1.0), sheen * 0.62 + 0.52, 0.42 + 0.38 * edge);
    col *= (0.86 + 0.14 * waves) * (mix(sunlight(), vec3(dot(sunlight(), vec3(0.4, 0.4, 0.2))), 0.45) * 0.80 + shade() * 0.27);
    col += sheen * sunlight() * pow(max(around, 0.0), 8.0) * 0.14;
    a *= (0.72 + 0.22 * waves) * smoothstep(0.02, 0.22, d.y);
    return vec4(min(col, vec3(1.05)) * a, a);
}

// ------------------------------------------------------------------ 6 planets by day

vec3 window(vec3 d, vec3 c, out vec3 sun) {
    vec3 right = normalize(cross(vec3(0, 1, 0), c)), up = cross(c, right);
    sun = vec3(dot(SUN, right), dot(SUN, up), -dot(SUN, c));
    float ahead = dot(d, c);
    return vec3(dot(d, right) / max(ahead, 0.02), dot(d, up) / max(ahead, 0.02), ahead);
}

/** Like the moon at noon: only the lit side stands out of the blue. */
vec4 ball(vec2 q, float R, vec3 sun, vec3 dark, vec3 light, float stripes, float spin, float pixel) {
    float r = length(q) / R;
    if (r >= 1.0) return vec4(0);
    vec3 n = vec3(q / R, sqrt(1.0 - r * r));
    // a point on the turning ball
    vec2 at = vec2(atan(n.x, n.z) * 1.6 + spin, n.y * 2.2);
    float swirl = fbm(at * vec2(1.6, 2.4) + 5.0, 4);
    float tone = stripes > 0.0 ? 0.5 + 0.5 * sin(n.y * stripes + (swirl - 0.5) * 4.6) : smoothstep(0.32, 0.68, swirl);
    float fine = fbm(at * vec2(4.0, stripes > 0.0 ? 15.0 : 6.0), 3);
    vec3 col = mix(dark, light, clamp(tone * 0.72 + fine * 0.40 - 0.05, 0.0, 1.0));
    float lit = smoothstep(-0.10, 0.62, dot(n, normalize(sun + vec3(0.0, 0.0, 0.32))));
    float rim = pow(1.0 - n.z, 2.6);
    float a = (0.16 + 0.78 * lit + 0.12 * rim) * (1.0 - smoothstep(1.0 - 2.0 * pixel / R, 1.0, r));
    col = mix(SKY * 0.92, col * (0.55 + 0.55 * lit) + vec3(0.10, 0.12, 0.16) * rim, 0.22 + 0.70 * lit);
    return vec4(col * a, a);
}

vec4 planets(vec3 d, float pixel) {
    vec4 sum = vec4(0);
    vec3 sun, w = window(d, normalize(vec3(0.15, 0.62, 1.0)), sun);
    vec3 day = mix(vec3(1.0, 0.62, 0.44), vec3(1.0), smoothstep(-0.05, 0.30, SUN.y)) * smoothstep(-0.45, 0.10, SUN.y);
    float t = TIME * 0.02;
    if (w.z > 0.05 && length(w.xy) < 1.2) {
        float R = 0.27;
        vec2 q = w.xy, tilt = mat2(0.93, -0.37, 0.37, 0.93) * q, ringAt = vec2(tilt.x, tilt.y / 0.24);
        float rr = length(ringAt) / R;
        float bands = flat2(vec2(rr * 26.0, 4.5)), wide = flat2(vec2(rr * 9.0, 11.5));
        float ringA = smoothstep(1.32, 1.38, rr) * (1.0 - smoothstep(2.12, 2.22, rr)) * (0.30 + 0.62 * bands);
        ringA *= 1.0 - 0.9 * smoothstep(0.03, 0.0, abs(rr - 1.82));
        // the shadow of the planet lies on the far side of the ring
        vec2 from = normalize(sun.xy + 1e-4);
        float behind = dot(q, -from), aside = abs(dot(q, vec2(-from.y, from.x)));
        ringA *= 1.0 - 0.7 * smoothstep(0.0, 0.10, behind) * step(0.0, tilt.y) * smoothstep(R * 1.02, R * 0.92, aside);
        vec3 ringCol = mix(COLOR_B, vec3(1.0, 0.96, 0.90), 0.62) * (0.74 + 0.36 * wide) * day;
        vec4 ring4 = vec4(ringCol, 1.0) * ringA * 0.74;
        float a = t * 2.4 + 0.8;
        vec4 moon = ball(q - vec2(cos(a) * 0.86, sin(a) * 0.30 + 0.06), 0.052, sun, vec3(0.62), vec3(0.98, 0.97, 0.95), 0.0, t, pixel);
        moon.rgb *= day;
        if (sin(a) > 0.0) over(sum, moon);
        if (tilt.y > 0.0) over(sum, ring4);
        vec4 big = ball(q, R, sun, mix(COLOR_A, vec3(0.80, 0.78, 0.86), 0.45), mix(COLOR_A, vec3(1.0, 0.97, 0.93), 0.78), 13.0, t, pixel);
        big.rgb *= day;
        over(sum, big);
        if (tilt.y <= 0.0) over(sum, ring4);
        if (sin(a) <= 0.0) over(sum, moon);
    }
    w = window(d, normalize(vec3(-1.0, 0.50, 0.12)), sun);
    if (w.z > 0.05 && length(w.xy) < 0.3) { vec4 b = ball(w.xy, 0.12, sun, mix(COLOR_B, vec3(0.55, 0.62, 0.70), 0.4), mix(COLOR_B, vec3(0.96, 1.0, 0.98), 0.75), 0.0, TIME * 0.03, pixel); b.rgb *= day; over(sum, b); }
    w = window(d, normalize(vec3(0.9, 0.85, -0.5)), sun);
    if (w.z > 0.05 && length(w.xy) < 0.3) { vec4 b = ball(w.xy, 0.065, sun, vec3(0.74, 0.50, 0.42), vec3(1.0, 0.84, 0.70), 9.0, TIME * 0.04, pixel); b.rgb *= day; over(sum, b); }
    return sum * smoothstep(0.0, 0.14, d.y);
}

// ------------------------------------------------------------------ 7 silk ribbons

vec4 ribbons(vec3 d, float around, float pixel) {
    vec2 round = normalize(d.xz + 1e-5);
    float t = TIME * 0.05, height = asin(clamp(d.y, -1.0, 1.0));
    vec4 sum = vec4(0);
    vec3 day = mix(sunlight(), vec3(dot(sunlight(), vec3(0.4, 0.4, 0.2))), 0.45) * 0.86 + shade() * 0.24;
    for (int i = 0; i < 6; i++) {
        float f = float(i), n = f / 5.0;
        vec2 at = round * (1.25 + 0.22 * f);
        float middle = 0.20 + 0.19 * f + 0.42 * (flat2(at + vec2(t + f * 3.7, f * 5.1)) - 0.5) + 0.11 * sin(dot(round, vec2(2.0, 1.4)) * 2.0 + t * 3.0 + f);
        float wide = 0.13 + 0.24 * flat2(at * 1.3 + vec2(40.0 - t, f * 2.3));
        float x = (height - middle) / wide;
        if (x < -0.3 || x > 2.6) continue;
        float sheet = smoothstep(-0.03, 0.05, x) * smoothstep(2.6, 0.2, x);
        float fold = flat2(at * 2.1 + vec2(t * 1.6, f)) * 21.0 + x * 1.9 + flat2(at * 5.0 + f) * 3.0;
        float folds = 0.5 + 0.5 * sin(fold), gloss = pow(folds, 6.0);
        float hem = exp(-pow((x - 0.03) * wide / (0.006 + pixel), 2.0));
        vec3 tint = mix(COLOR_A, COLOR_B, smoothstep(0.0, 1.0, n + 0.35 * sin(t * 2.0 + f + x)));
        vec3 pale = mix(tint, vec3(1), 0.52);
        float a = clamp(sheet * (0.40 + 0.30 * folds) * (0.5 + 0.5 * AMOUNT) + hem * 0.22, 0.0, 0.92);
        vec3 col = mix(pale * (0.80 + 0.26 * folds), vec3(1), gloss * 0.42 + hem * 0.25) * day;
        over(sum, vec4(col * a, a));
    }
    return sum * smoothstep(1.57, 1.15, height) * smoothstep(0.0, 0.16, d.y);
}

/** 0 day, 1 night. The side away from the sun gets dark first and light last; the same words stand in living_sky. */
float nightAt(vec3 d, vec3 sun, float n) {
    float lag = 0.25 - 0.25 * clamp(-d.x * sun.x * 0.85 + d.y * 0.30, -1.0, 1.0);
    return smoothstep(lag, lag + 0.5, n);
}

void main() {
    vec3 d = normalize(skyDir);
    float strength = smoothstep(-0.05, 0.10, d.y) * ColorModulator.a * (1.0 - nightAt(d, SUN, TextureMat[2].w));
    if (strength <= 0.0) { fragColor = vec4(0); return; }
    float pixel = length(fwidth(d));
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float around = dot(d, SUN);
    vec4 sky = air(d, around);
    float mode = ModelOffset.x;
    if (mode < 0.5) {
        vec4 high = cirrus(d, around) * 0.30;
        over(sky, high);
        over(sky, heaps(d, 0.150 * AMOUNT, 1.05, jitter, around));
    } else if (mode < 1.5) over(sky, cirrus(d, around));
    else if (mode < 2.5) over(sky, lambs(d, around));
    else if (mode < 3.5) {
        over(sky, heaps(d, 0.090 * AMOUNT, 0.95, jitter, around));
        vec4 bow = rainbow(d);
        over(sky, bow);
    } else if (mode < 4.5) over(sky, halo(d, around, pixel));
    else if (mode < 5.5) over(sky, pearl(d, around));
    else if (mode < 6.5) {
        over(sky, planets(d, pixel));
        over(sky, cirrus(d, around) * 0.42);
    } else over(sky, ribbons(d, around, pixel));
    fragColor = veiled(vec4(clamp(sky.rgb * ModelOffset.z, 0.0, 1.0), clamp(sky.a, 0.0, 1.0)) * strength, d, strength, TextureMat[1].z, TextureMat[1].w, SKY, TIME);
}
