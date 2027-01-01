#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// Parameters travel in the standard transform block:
//   ColorModulator = first colour, strength      ModelOffset = mode, stars, shooting stars
//   TextureMat[0]  = second colour, time         TextureMat[1].x = daylight, .y = brightness
//   TextureMat[1].z = rain, .w = storm        TextureMat[3]  = colour of the vanilla sky, only with them
//   TextureMat[2]  = direction of the sun, night 0..1; all zero where there is no day (menus, "Always")

uniform sampler2D Noise;

in vec3 skyDir;

out vec4 fragColor;

#moj_import <krsvisuals:veil.glsl>

#define COLOR_A ColorModulator.rgb
#define COLOR_B TextureMat[0].rgb
#define TIME TextureMat[0].w

float hash1(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

vec3 hash3(vec3 p) {
    return vec3(hash1(p), hash1(p + 17.31), hash1(p + 41.73));
}

/** Smooth noise of one layer, read from a picture (render/Noise): every point there holds its three neighbours too. */
float layer(vec2 p, ivec2 off) {
    vec2 i = floor(p), f = p - i;
    f = f * f * (3.0 - 2.0 * f);
    vec4 v = texelFetch(Noise, (ivec2(i) + off) & 255, 0);
    return mix(mix(v.r, v.g, f.x), mix(v.b, v.a, f.x), f.y);
}

float noise(vec3 p) {
    float i = floor(p.z), f = p.z - i;
    f = f * f * (3.0 - 2.0 * f);
    ivec2 off = ivec2(37, 119) * int(i);
    return mix(layer(p.xy, off), layer(p.xy, off + ivec2(37, 119)), f);
}

float flat2(vec2 p) { return layer(p, ivec2(151, 67)); }

float fbm(vec3 p, int octaves) {
    float sum = 0.0, amp = 0.5;
    for (int i = 0; i < octaves; i++) {
        sum += amp * noise(p);
        p = p.yzx * 2.03 + vec3(11.7, 3.1, 7.9);
        amp *= 0.5;
    }
    return sum / (1.0 - amp * 2.0);
}

mat3 turnY(float a) {
    float c = cos(a), s = sin(a);
    return mat3(c, 0, -s, 0, 1, 0, s, 0, c);
}

/** One star per lucky cell; pixel keeps the smallest stars at least a pixel wide so they do not flicker. */
vec3 starLayer(vec3 d, float n, float chance, float size, float pixel) {
    vec3 cell = floor(d * n);
    vec3 h = hash3(cell);
    if (h.x > chance) return vec3(0);
    vec3 at = normalize(cell + 0.5 + (hash3(cell + 91.0) - 0.5) * 0.5);
    float dist = length(d - at) * n, big = h.y * h.y * h.y, px = pixel * n;
    float r = size * (0.6 + 1.4 * big), wide = max(r, px);
    float core = (1.0 - smoothstep(wide * 0.4, wide * 1.2, dist)) * min(1.0, r * r / (wide * wide) * 1.5);
    float halo = exp(-dist * 9.0) * big * 0.35 * (1.0 - smoothstep(0.25, 0.5, dist));
    float twinkle = 0.75 + 0.25 * sin(TIME * (1.0 + 3.0 * h.z) + h.y * 40.0);
    vec3 tint = mix(vec3(1.0, 0.86, 0.72), vec3(0.74, 0.85, 1.0), h.z);
    return tint * (core * (0.35 + 0.65 * h.y) + halo) * twinkle;
}

vec3 stars(vec3 d, float pixel, float extra) {
    float amount = ModelOffset.y;
    if (amount <= 0.0) return vec3(0);
    return starLayer(d, 34.0, 0.16 * amount, 0.075, pixel) * 1.2
         + starLayer(d.zxy, 85.0, (0.10 + 0.22 * extra) * amount, 0.11, pixel) * 0.75;
}

vec4 galaxy(vec3 d, float pixel) {
    vec3 s = turnY(TIME * 0.006) * d;
    // a hazy band over the whole sky
    vec3 pole = normalize(vec3(0.50, 0.42, -0.76));
    float lat = dot(s, pole);
    float cloud = fbm(s * 3.2 + 4.0, 5), fine = fbm(s * 9.0 + cloud * 2.0, 4);
    float band = exp(-lat * lat * 11.0) * smoothstep(0.22, 0.75, cloud);
    float dust = smoothstep(0.42, 0.72, fine) * exp(-lat * lat * 60.0);
    vec3 col = mix(COLOR_A, COLOR_B, smoothstep(0.3, 0.7, fbm(s * 2.1 + 20.0, 3))) * band * 0.50 * (1.0 - 0.75 * dust);

    // the spiral itself, a tilted disc that always stays above the horizon
    vec3 c = normalize(vec3(0.0, 0.78, 1.0));
    vec3 right = normalize(cross(vec3(0, 1, 0), c)), up = cross(c, right);
    float ahead = dot(s, c);
    float core = 0.0;
    if (ahead > 0.05) {
        vec2 q = vec2(dot(s, right), dot(s, up)) / ahead;
        q = mat2(0.88, -0.47, 0.47, 0.88) * q;
        q.y *= 1.9;
        float r = length(q) * 1.55;
        if (r < 2.2) {
            float spin = TIME * 0.03, a = atan(q.y, q.x);
            mat2 m = mat2(cos(spin), -sin(spin), sin(spin), cos(spin));
            vec3 np = vec3(m * q * 4.5, 2.0);
            float wisps = fbm(np, 5), grain = fbm(np * 3.1, 4);
            float arms = 0.5 + 0.5 * cos(2.0 * (a + 2.6 * log(r + 0.07) + spin) + (wisps - 0.5) * 2.4);
            float lanes = smoothstep(0.35, 0.75, grain) * smoothstep(0.08, 0.3, r);
            float body = exp(-r * 2.7);
            float arm = pow(arms, 1.8) * (0.35 + 1.1 * wisps) * smoothstep(0.02, 0.2, r);
            vec3 armCol = mix(mix(COLOR_B, vec3(1), 0.25), COLOR_A, smoothstep(0.1, 0.75, r));
            col += armCol * (arm * 2.0 + 0.25) * body * (1.0 - 0.55 * lanes);
            // young star clusters along the arms
            col += mix(COLOR_B, vec3(1), 0.5) * pow(grain * 1.25, 9.0) * arm * exp(-r * 1.6) * 2.2;
            core = exp(-r * r * 60.0) + 0.45 * exp(-r * 9.0);
            col += vec3(1.0, 0.90, 0.74) * core;
        }
    }
    col += stars(s, pixel, band) * (1.0 - 0.6 * min(core, 1.0));
    return vec4(col + COLOR_A * 0.012, 0.80);
}

/** Slow bending of the curtains; costly, so a pixel needs it only at two heights. */
vec2 bend(vec2 p, float t) {
    return 0.9 * vec2(flat2(p * 0.55 + t), flat2(p * 0.55 + 31.0 - t)) + 0.16 * vec2(flat2(p * 2.6 - t * 2.0), flat2(p * 2.6 + 9.0));
}

/** Thin bright folds of a slowly moving curtain, seen from above. */
float curtain(vec2 w, float t) {
    float fold = 1.0 - abs(2.0 * flat2(w * vec2(0.62, 1.15) + vec2(t * 0.5, t)) - 1.0);
    fold = pow(fold, 9.0);
    return fold < 0.01 ? 0.0 : fold * (0.45 + 0.75 * flat2(w * 7.0 + vec2(t * 5.0, 0.0)));
}

vec4 aurora(vec3 d, float pixel, float jitter) {
    vec3 col = stars(d, pixel, 0.0), glow = vec3(0);
    if (d.y > 0.01) {
        const int STEPS = 24;
        float t = TIME * 0.05;
        vec2 slope = d.xz / (d.y + 0.07) * 0.85, low = slope * 1.15, high = slope * 2.1;
        vec2 bendLow = bend(low, t), bendHigh = bend(high, t);
        float where = smoothstep(0.12, 0.50, flat2(slope * 0.45 + vec2(50.0 + t, 12.0)));
        for (int i = 0; i < STEPS; i++) {
            float h = (float(i) + jitter) / float(STEPS);
            float light = curtain(mix(low + bendLow, high + bendHigh, h), t);
            // sharp lower edge, long fade upwards
            float level = smoothstep(0.0, 0.07, h) * exp(-h * 3.3);
            vec3 tint = mix(COLOR_B, COLOR_A, smoothstep(0.10, 0.62, h));
            tint = mix(tint, vec3(1), 0.22 * exp(-h * 22.0));
            glow += tint * light * level;
        }
        glow *= 12.0 / float(STEPS) * smoothstep(0.01, 0.20, d.y) * where;
    }
    // soft shine behind the curtains
    vec3 haze = mix(COLOR_B, COLOR_A, smoothstep(0.1, 0.8, d.y)) * 0.05 * fbm(vec3(d * 2.0 + TIME * 0.02), 3);
    return vec4(col * (1.0 - 0.5 * min(1.0, dot(glow, vec3(0.4)))) + glow + haze, 0.35);
}

vec4 nebula(vec3 d, float pixel) {
    vec3 s = turnY(TIME * 0.005) * d;
    float t = TIME * 0.015;
    vec3 warp = vec3(fbm(s * 1.7 + t, 4), fbm(s * 1.7 + 13.0 - t, 4), fbm(s * 1.7 + 27.0, 4)) - 0.5;
    vec3 p = s * 1.9 + warp * 2.6;
    float big = fbm(p + 5.0, 5), fine = fbm(p * 2.7 + warp * 3.0, 5);
    float gas = smoothstep(0.40, 0.80, big);
    float edge = exp(-pow((big - 0.53) * 13.0, 2.0));
    vec3 col = mix(COLOR_A, COLOR_B, smoothstep(0.35, 0.65, fine + warp.x * 0.6)) * gas * (0.25 + 1.15 * fine * fine * 1.6);
    col += mix(COLOR_B, vec3(1.0, 0.85, 0.9), 0.35) * edge * fine * 0.42;
    col *= 1.0 - 0.7 * smoothstep(0.50, 0.75, fbm(p * 1.6 + 40.0, 4));
    col += stars(s, pixel, gas * 0.6);
    return vec4(col + COLOR_A * 0.015, 0.82);
}

/** Looks at the sky through a flat window around c: position in the window and how far ahead it is. */
vec3 window(vec3 d, vec3 c) {
    vec3 right = normalize(cross(vec3(0, 1, 0), c)), up = cross(c, right);
    float ahead = dot(d, c);
    return vec3(dot(d, right) / max(ahead, 0.02), dot(d, up) / max(ahead, 0.02), ahead);
}

/** Glowing gas circling a point; p is in the plane of the disc. */
float gas(vec2 p, float spin) {
    float r = length(p), a = atan(p.y, p.x) + spin;
    return 0.35 + 1.3 * fbm(vec3(cos(a) * 1.6, sin(a) * 1.6, r * 13.0), 4) * smoothstep(0.2, 0.8, fbm(vec3(cos(a) * 3.0, sin(a) * 3.0, r * 34.0), 3) + 0.25);
}

vec4 blackHole(vec3 d, float pixel) {
    vec3 c = normalize(vec3(0.0, 0.72, 1.0));
    vec3 w = window(d, c);
    vec2 q = mat2(0.96, 0.28, -0.28, 0.96) * w.xy;
    float r = length(q), hole = 0.15;
    bool near = w.z > 0.05;
    // the light of the stars behind is bent around the hole
    vec3 bent = near ? normalize(d - (d - c * w.z) / max(r, 0.01) * min(0.035 / max(r, hole), 0.22)) : d;
    float cloud = fbm(bent * 2.6 + TIME * 0.004, 5);
    vec3 col = stars(bent, pixel, 0.2) + mix(COLOR_A, COLOR_B, cloud) * smoothstep(0.45, 0.85, cloud) * 0.22;
    if (!near || r > 1.4) return vec4(col + COLOR_A * 0.01, 0.84);

    float dark = smoothstep(hole * 1.02, hole * 0.96, r);
    col *= 1.0 - dark;
    vec3 hot = mix(COLOR_B, vec3(1.0, 0.95, 0.88), 0.72);
    float spin = TIME * 0.35;
    // the far side of the disc appears as a halo over and under the hole
    float halo = smoothstep(hole * 1.02, hole * 1.16, r) * exp(-max(r - hole * 1.16, 0.0) * 17.0);
    float side = 1.0 + 0.55 * clamp(-q.x / 0.3, -1.0, 1.0);
    col += mix(COLOR_A, hot, exp(-(r - hole) * 12.0)) * halo * gas(q * 1.6, spin) * (q.y > 0.0 ? 1.15 : 0.6) * side;
    col += hot * exp(-pow((r - hole * 1.05) / (0.0035 + pixel), 2.0)) * 0.9;
    // the disc itself, seen almost from its edge
    vec2 p = vec2(q.x, q.y / 0.17);
    float rd = length(p), band = smoothstep(0.20, 0.27, rd) * (1.0 - smoothstep(0.34, 0.92, rd));
    if (band > 0.0 && (q.y < 0.0 || r > hole)) {
        float heat = exp(-(rd - 0.22) * 4.2), light = band * gas(p, spin) * side;
        vec3 disc = mix(COLOR_A, hot, heat) * light * (0.55 + 1.5 * heat);
        col = col * (1.0 - min(0.85, light * 0.8)) + disc * 1.35;
    }
    col += mix(COLOR_A, COLOR_B, 0.4) * exp(-r * 3.6) * 0.22 * (1.0 - dark);
    return vec4(col, 0.88);
}

/** A lit ball in the sky: colour and how much of the stars it hides. */
vec4 ball(vec2 q, float R, vec3 dark, vec3 light, float stripes, float spin, float pixel) {
    float r = length(q) / R;
    vec3 sun = normalize(vec3(-0.62, 0.42, 0.55));
    float lit = dot(normalize(vec3(q, 0.0) + 1e-4), vec3(sun.xy, 0.0));
    vec3 haze = mix(light, vec3(1), 0.2) * exp(-max(r - 1.0, 0.0) * 11.0) * (0.28 + 0.5 * max(lit, 0.0));
    if (r >= 1.0) return vec4(haze * 0.65, 0.0);
    vec3 n = vec3(q / R, sqrt(1.0 - r * r));
    vec3 at = turnY(spin) * n;
    float swirl = fbm(at * 2.6 + 3.0, 4);
    float tone = stripes > 0.0 ? 0.5 + 0.5 * sin(n.y * stripes + (swirl - 0.5) * 5.0) : smoothstep(0.35, 0.65, swirl);
    float fine = fbm(at * vec3(5.0, stripes > 0.0 ? 22.0 : 5.0, 5.0), 3);
    vec3 col = mix(dark, light, tone * 0.75 + fine * 0.25) * (0.65 + 0.5 * fine);
    float day = smoothstep(-0.12, 0.75, dot(n, sun));
    col = col * (0.025 + 1.05 * day) + mix(light, vec3(1), 0.35) * pow(1.0 - n.z, 3.0) * (0.08 + 0.9 * day);
    return vec4(col, 1.0 - smoothstep(1.0 - 2.5 * pixel / R, 1.0, r));
}

void put(inout vec3 col, vec4 b) { col = mix(col, b.rgb, b.a) + b.rgb * (1.0 - b.a); }

vec4 planets(vec3 d, float pixel) {
    float cloud = fbm(d * 2.4 + 8.0, 5);
    vec3 col = stars(d, pixel, 0.1) + mix(COLOR_B, COLOR_A, cloud) * smoothstep(0.42, 0.9, cloud) * 0.30;
    vec3 w = window(d, normalize(vec3(0.15, 0.62, 1.0)));
    if (w.z > 0.05 && length(w.xy) < 1.6) {
        float R = 0.27, t = TIME * 0.02;
        vec2 q = w.xy, tilt = mat2(0.93, -0.37, 0.37, 0.93) * q;
        vec2 ringAt = vec2(tilt.x, tilt.y / 0.24);
        float rr = length(ringAt) / R;
        float ring = smoothstep(1.32, 1.38, rr) * (1.0 - smoothstep(2.12, 2.22, rr)) * (0.30 + 0.75 * noise(vec3(rr * 26.0, 1.0, 4.0)));
        ring *= 1.0 - 0.9 * smoothstep(0.03, 0.0, abs(rr - 1.82));
        // the planet throws its shadow on the far side of the ring
        float shadow = 1.0 - 0.85 * smoothstep(0.1, -0.1, abs(q.y + 0.35 * q.x) - 0.22) * step(0.0, q.x) * step(0.0, tilt.y);
        vec3 ringCol = mix(COLOR_B, vec3(1.0, 0.94, 0.86), 0.45) * (0.35 + 0.4 * noise(vec3(rr * 9.0, 7.0, 2.0))) * shadow;
        // a small moon on its way around
        float a = t * 2.4 + 0.8;
        vec2 moonAt = vec2(cos(a) * 0.86, sin(a) * 0.30 + 0.06);
        vec4 moon = ball(q - moonAt, 0.052, vec3(0.30), vec3(0.78, 0.76, 0.74), 0.0, t, pixel);
        if (sin(a) > 0.0) put(col, moon);
        if (tilt.y > 0.0) col = mix(col, ringCol, ring * 0.9);
        put(col, ball(q, R, COLOR_A * 0.55, mix(COLOR_A, vec3(1.0, 0.92, 0.86), 0.55), 13.0, t, pixel));
        if (tilt.y <= 0.0) col = mix(col, ringCol, ring * 0.9);
        if (sin(a) <= 0.0) put(col, moon);
    }
    w = window(d, normalize(vec3(-1.0, 0.50, 0.12)));
    if (w.z > 0.05 && length(w.xy) < 0.5) put(col, ball(w.xy, 0.12, COLOR_B * 0.30, mix(COLOR_B, vec3(0.9, 1.0, 0.95), 0.35), 0.0, TIME * 0.03, pixel));
    w = window(d, normalize(vec3(0.9, 0.85, -0.5)));
    if (w.z > 0.05 && length(w.xy) < 0.3) put(col, ball(w.xy, 0.065, vec3(0.42, 0.16, 0.08), vec3(1.0, 0.62, 0.34), 9.0, TIME * 0.04, pixel));
    return vec4(col + COLOR_A * 0.012, 0.84);
}

vec2 anchor(vec2 cell) { return cell + 0.5 + (vec2(hash1(vec3(cell, 3.0)), hash1(vec3(cell, 8.0))) - 0.5) * 0.72; }

vec4 constellations(vec3 d, float pixel) {
    vec3 s = turnY(TIME * 0.004) * d;
    float cloud = fbm(s * 2.2 + 30.0, 5);
    vec3 col = stars(s, pixel, 0.1) * 0.8 + mix(COLOR_A, COLOR_B, cloud) * smoothstep(0.40, 0.95, cloud) * 0.26;
    // the dome unrolled onto a plane
    float squeeze = 1.0 / (max(s.y, 0.0) + 0.42);
    vec2 p = s.xz * squeeze * 3.1, home = floor(p);
    float px = pixel * squeeze * 3.1;
    vec3 lines = vec3(0), dots = vec3(0);
    for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
        vec2 cell = home + vec2(x, y), a = anchor(cell);
        float far = length(p - a), h = hash1(vec3(cell, 5.0));
        float shine = 0.75 + 0.25 * sin(TIME * 1.6 + h * 40.0);
        float core = exp(-pow(far / (0.016 + 0.014 * h + px * 0.7), 2.0));
        vec2 off = abs(p - a);
        float cross4 = exp(-off.x * 130.0 - off.y * 13.0) + exp(-off.y * 130.0 - off.x * 13.0);
        dots += mix(COLOR_B, vec3(1), 0.75) * (core * 1.5 + exp(-far * 20.0) * 0.30 + cross4 * 0.45 * step(0.45, h)) * shine;
        for (int k = 0; k < 3; k++) {
            vec2 next = cell + (k == 0 ? vec2(1, 0) : k == 1 ? vec2(0, 1) : vec2(1, 1));
            float luck = hash1(vec3(cell * 1.7 + 4.0, float(k) + 11.0));
            if (luck > (k == 2 ? 0.22 : 0.52)) continue;
            vec2 b = anchor(next), ab = b - a;
            float along = clamp(dot(p - a, ab) / dot(ab, ab), 0.0, 1.0), off2 = length(p - a - ab * along);
            // figures light up one after another, a spark runs along each line
            float turn = 0.35 + 0.65 * smoothstep(0.2, 0.9, 0.5 + 0.5 * sin(TIME * 0.35 + flat2(cell * 0.37) * 14.0));
            float spark = exp(-pow((along - fract(TIME * 0.16 + luck * 9.0)) * 9.0, 2.0));
            float gapped = smoothstep(0.05, 0.12, along * length(ab)) * smoothstep(0.05, 0.12, (1.0 - along) * length(ab));
            lines += mix(COLOR_A, COLOR_B, along) * gapped * turn * (exp(-pow(off2 / (0.006 + px * 0.6), 2.0)) * (0.65 + 1.2 * spark) + exp(-off2 * 38.0) * 0.16);
        }
    }
    return vec4(col + lines + dots, 0.84);
}

vec4 storm(vec3 d, float pixel) {
    float t = TIME * 0.02;
    vec3 warp = vec3(fbm(d * 1.5 + t, 4), fbm(d * 1.5 + 19.0 - t, 4), fbm(d * 1.5 + 37.0, 3)) - 0.5;
    vec3 p = d * 2.1 + warp * 2.2 + vec3(t * 2.0, 0.0, t);
    float big = fbm(p, 5), fine = fbm(p * 3.0 + warp * 2.0, 4);
    float body = smoothstep(0.28, 0.72, big);
    vec3 col = mix(COLOR_A * 0.10, mix(COLOR_A, COLOR_B, fine) * 0.46, body * fine * 1.5);
    col += COLOR_B * exp(-pow((big - 0.50) * 16.0, 2.0)) * fine * 0.20;
    col += stars(d, pixel, 0.0) * (1.0 - smoothstep(0.25, 0.45, big));
    for (int k = 0; k < 3; k++) {
        // slow, soft flashes: the light swells up and dies away inside the clouds
        float len = 3.6 + 1.3 * float(k), clock = TIME / len + float(k) * 0.41, life = fract(clock);
        vec3 h = hash3(vec3(floor(clock), float(k) * 5.0, 9.0));
        float yaw = h.x * 6.2832, lift = 0.35 + 0.6 * h.y;
        vec3 at = vec3(cos(yaw) * cos(lift), sin(lift), sin(yaw) * cos(lift));
        float swell = smoothstep(0.0, 0.07, life) * exp(-life * 7.0);
        if (swell < 0.01) continue;
        float far = length(d - at);
        col += mix(COLOR_B, vec3(1), 0.55) * swell * exp(-far * 3.4) * (0.25 + 1.9 * fine * body) * 1.5;
        vec3 w = window(d, at);
        if (w.z < 0.3) continue;
        vec2 q = w.xy;
        float way = (noise(vec3(q.y * 9.0, h.z * 50.0, 1.0)) - 0.5) * 0.26 + (noise(vec3(q.y * 34.0, h.z * 50.0, 5.0)) - 0.5) * 0.07;
        float off = abs(q.x - way), inside = smoothstep(0.34, 0.22, abs(q.y));
        float fork = abs(q.x - way * 0.4 - (q.y + 0.12) * (h.z > 0.5 ? 0.8 : -0.8)), forkIn = smoothstep(-0.12, -0.16, q.y) * smoothstep(-0.36, -0.24, q.y);
        float bolt = (exp(-off / (0.0022 + pixel)) + 0.22 * exp(-off * 32.0)) * inside + (0.6 * exp(-fork / (0.0016 + pixel)) + 0.10 * exp(-fork * 38.0)) * forkIn;
        col += mix(COLOR_B, vec3(1), 0.75) * bolt * swell * 2.0;
    }
    return vec4(col, 0.90);
}

vec4 silk(vec3 d, float pixel) {
    vec2 round = normalize(d.xz + 1e-5);
    float t = TIME * 0.07, height = asin(clamp(d.y, -1.0, 1.0));
    vec3 col = stars(d, pixel, 0.0) * 0.8;
    for (int i = 0; i < 7; i++) {
        float f = float(i), n = f / 6.0;
        vec2 at = round * (1.25 + 0.22 * f);
        float middle = 0.16 + 0.17 * f + 0.34 * (flat2(at + vec2(t + f * 3.7, f * 5.1)) - 0.5) + 0.10 * sin(dot(round, vec2(2.0, 1.4)) * 2.0 + t * 3.0 + f);
        float wide = 0.10 + 0.17 * flat2(at * 1.3 + vec2(40.0 - t, f * 2.3));
        float x = (height - middle) / wide;
        // folded cloth: a sharp bright hem below and a sheen that fades upwards
        float sheet = smoothstep(-0.02, 0.03, x) * exp(-max(x, 0.0) * 2.3);
        float folds = 0.55 + 0.45 * sin(flat2(at * 2.4 + vec2(t * 1.6, f)) * 18.0 + x * 2.5);
        float hem = exp(-pow(x * wide / (0.004 + pixel), 2.0));
        vec3 tint = mix(COLOR_A, COLOR_B, smoothstep(0.0, 1.0, n + 0.35 * sin(t * 2.0 + f + x)));
        col = col * (1.0 - 0.55 * sheet) + tint * sheet * (0.20 + 0.60 * folds) + mix(tint, vec3(1), 0.45) * hem * 0.55;
    }
    return vec4(col * smoothstep(1.57, 1.15, height) + stars(d, pixel, 0.0) * smoothstep(1.15, 1.57, height) + COLOR_A * 0.02, 0.80);
}

vec3 meteors(vec3 d) {
    vec3 sum = vec3(0);
    for (int k = 0; k < 3; k++) {
        float clock = TIME / (5.0 + 1.7 * float(k)) + float(k) * 0.37, n = floor(clock), life = fract(clock) * (5.0 + 1.7 * float(k)) / 1.1;
        if (life > 1.0) continue;
        vec3 h = hash3(vec3(n, float(k) * 7.0, 3.0));
        float yaw = h.x * 6.2832, lift = 0.45 + 0.55 * h.y;
        vec3 a = vec3(cos(yaw) * cos(lift), sin(lift), sin(yaw) * cos(lift));
        vec3 side = normalize(cross(a, vec3(0, 1, 0)));
        vec3 along = normalize(side * (h.z > 0.5 ? 1.0 : -1.0) - cross(side, a) * (0.35 + 0.5 * h.y));
        if (dot(d, a) < 0.2) continue;
        float x = dot(d, along) - (life * 0.75 - 0.2), y = dot(d, cross(a, along));
        float tail = x < 0.0 ? exp(x * 9.0) : exp(-x * 400.0);
        float width = mix(0.0006, 0.0022, tail);
        float light = tail * exp(-y * y / (width * width)) + 0.25 * exp(-(x * x + y * y) * 9000.0);
        sum += mix(COLOR_B, vec3(1), 0.35 + 0.65 * tail) * light * sin(life * 3.1416) * 1.4;
    }
    return sum;
}

/** 0 day, 1 night. The side away from the sun gets dark first and light last; the same words stand in day_sky. */
float nightAt(vec3 d, vec3 sun, float n) {
    float lag = 0.25 - 0.25 * clamp(-d.x * sun.x * 0.85 + d.y * 0.30, -1.0, 1.0);
    return smoothstep(lag, lag + 0.5, n);
}

void main() {
    vec3 d = normalize(skyDir);
    float day = TextureMat[1].x;
    float fade = smoothstep(-0.03, mix(0.22, 0.42, day), d.y) * ColorModulator.a;
    if (TextureMat[2].w > 0.0) fade *= nightAt(d, TextureMat[2].xyz, TextureMat[2].w);
    if (fade <= 0.0) discard;
    float pixel = length(fwidth(d));
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));

    vec4 sky;
    if (ModelOffset.x < 0.5) sky = galaxy(d, pixel);
    else if (ModelOffset.x < 1.5) sky = aurora(d, pixel, jitter);
    else if (ModelOffset.x < 2.5) sky = nebula(d, pixel);
    else if (ModelOffset.x < 3.5) sky = blackHole(d, pixel);
    else if (ModelOffset.x < 4.5) sky = planets(d, pixel);
    else if (ModelOffset.x < 5.5) sky = constellations(d, pixel);
    else if (ModelOffset.x < 6.5) sky = storm(d, pixel);
    else sky = silk(d, pixel);
    if (ModelOffset.z > 0.5) sky.rgb += meteors(d);

    vec3 col = sky.rgb * TextureMat[1].y;
    // soft shoulder: bright places keep their colour instead of clipping
    col = 1.0 - exp(-col * 1.35);
    col += (jitter - 0.5) / 255.0;
    // in daylight the deep sky has to cover the blue one
    float cover = mix(sky.a, 0.93, day);
    fragColor = veiled(vec4(max(col, 0.0) * fade, cover * fade), d, fade, TextureMat[1].z, TextureMat[1].w, TextureMat[3].rgb, TIME);
}
