#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// ColorModulator = sky colour for reflections that leave the screen, wetness
// TextureMat[0]  = ground offset x z, time, rain strength
// TextureMat[2]  = the same offset wrapped to small numbers
// TextureMat[1]  = puddle size, reflections, ripples, range

uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;
uniform sampler2D SmallDepth; // for the search, the exact place comes from the full one
uniform sampler2D Noise;
uniform sampler2D Soaked; // how long the sky has reached the ground, see render/GroundMap
uniform sampler2D Ripples; // slope of the drop rings

in vec3 rel;
in vec2 ground;
in vec2 fine;
in float shore;

out vec4 fragColor;

#define TIME TextureMat[0].z
#define RAIN TextureMat[0].w

/** The four corners come with one read, see render/Noise. */
float noise(vec2 p) {
    vec2 i = floor(p), f = p - i;
    f = f * f * (3.0 - 2.0 * f);
    vec4 c = texelFetch(Noise, ivec2(i) & 255, 0);
    return mix(mix(c.r, c.g, f.x), mix(c.b, c.a, f.x), f.y);
}

float distanceAt(vec2 uv) {
    float ndc = textureLod(SceneDepth, uv, 0.0).r * 2.0 - 1.0;
    return ProjMat[3][2] / (ndc + ProjMat[2][2]);
}

float roughlyAt(vec2 uv) { return ProjMat[3][2] / (textureLod(SmallDepth, uv, 0.0).r * 2.0 - 1.0 + ProjMat[2][2]); }

/** Follows the mirrored ray across the screen; the result is what it meets, or the sky. Merely damp ground gets by with fewer, longer steps. */
vec3 reflection(vec3 at, vec3 dir, float jitter, bool water) {
    // the first step is about as long as it looks from here; nothing further than most is searched for
    float grow = water ? 1.24 : 1.52, step = water ? max(0.22, -at.z * 0.035) : max(0.40, -at.z * 0.06), most = water ? 110.0 : 60.0, t = step * (0.4 + 0.6 * jitter), before = 0.0, last = -1.0;
    vec3 sky = ColorModulator.rgb;
    // the way of the ray on the screen is a straight line
    vec4 from = ProjMat * vec4(at, 1.0), by = ProjMat * vec4(dir, 0.0);
    for (int i = 0; i < 28 && t < most; i++) {
        vec4 clip = from + by * t;
        if (clip.w <= 0.05) break;
        vec2 uv = clip.xy / clip.w * 0.5 + 0.5;
        if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) break;
        float behind = -(at.z + dir.z * t) - roughlyAt(uv);
        if (behind > 0.0 && last <= 0.0) { // just went behind something: find the exact place
            float lo = before, hi = t;
            for (int k = 0; k < 6; k++) {
                float mid = 0.5 * (lo + hi);
                vec4 c = from + by * mid;
                if (-(at.z + dir.z * mid) > distanceAt(c.xy / c.w * 0.5 + 0.5)) hi = mid; else lo = mid;
            }
            // a large gap means the ray passed far behind the thing, not into it
            vec4 c = from + by * hi;
            uv = c.xy / c.w * 0.5 + 0.5;
            if (abs(-(at.z + dir.z * hi) - distanceAt(uv)) < 0.25 + 0.02 * hi) {
                vec2 edge = smoothstep(vec2(0.0), vec2(0.08), uv) * smoothstep(vec2(0.0), vec2(0.08), 1.0 - uv);
                return mix(sky, textureLod(SceneColor, uv, 0.0).rgb, edge.x * edge.y);
            }
        }
        last = behind;
        before = t;
        step *= grow;
        t += step;
    }
    // nothing in the way: the open sky, if this part of it is on the screen
    vec4 far = from + by * 400.0;
    if (far.w > 0.05) {
        vec2 uv = far.xy / far.w * 0.5 + 0.5;
        vec2 edge = smoothstep(vec2(0.0), vec2(0.10), uv) * smoothstep(vec2(0.0), vec2(0.10), 1.0 - uv);
        if (edge.x * edge.y > 0.0 && textureLod(SceneDepth, uv, 0.0).r > 0.99999)
            return mix(sky, textureLod(SceneColor, uv, 0.0).rgb, edge.x * edge.y);
    }
    return sky;
}

void main() {
    // ground that has just come out from under a tree gets wet in spots that grow together
    float reached = texture(Soaked, fine / 128.0).r;
    reached = smoothstep(0.0, 1.0, clamp(reached * 1.5 - 0.5 * noise(ground * 2.7 + 19.0), 0.0, 1.0));
    float dist = length(rel), wet = ColorModulator.a * reached, footprint = length(fwidth(fine)) * 0.5;
    float fade = 1.0 - smoothstep(TextureMat[1].w * 0.45, TextureMat[1].w, dist);
    float n = noise(ground * 0.33) * 0.62 + noise(ground * 0.91 + 7.0) * 0.27 + noise(ground * 3.1 + 3.0) * 0.11;
    float level = mix(0.86, mix(0.70, 0.40, TextureMat[1].x), wet);
    float depth = n - (1.0 - shore) * 0.45 - level;
    float deep = smoothstep(0.0, 0.16, depth);
    // everything the rain reaches is wet: darker and a little shiny, more so towards the puddles
    float soaked = wet * (0.42 + 0.38 * smoothstep(-0.30, 0.04, depth) + 0.20 * (noise(ground * 1.7) - 0.5));
    if (fade * wet < 0.004) discard;

    vec2 slope = vec2(noise(fine * 2.3 + TIME * 0.5) - noise(fine * 2.3 + 40.0 + TIME * 0.4),
                      noise(fine * 2.3 + 80.0 - TIME * 0.45) - noise(fine * 2.3 + 120.0 + TIME * 0.35)) * 0.018;
    float near = exp(-dist * 0.07);
    float ring = 0.0;
    if (TextureMat[1].z > 0.5 && RAIN > 0.01) {
        // two sizes of the same picture, the smaller one turned, so nobody sees it repeat
        vec2 r = (textureLod(Ripples, fine / 6.4, 0.0).rg + 0.7 * textureLod(Ripples, (fine.yx + 1.37) / 4.0, 0.0).gr) * 2.0 - 1.7;
        // far away the rings are smaller than a pixel
        r *= 1.0 - smoothstep(0.02, 0.09, footprint);
        slope += r * 0.30 * near * mix(0.25, 1.0, deep);
        ring = (r.x * 0.7 + r.y * 0.5) * mix(0.15, 1.0, deep);
    }
    vec3 look = rel / dist, up = normalize(vec3(-slope.x, 1.0, -slope.y));
    vec3 bounce = reflect(look, up);
    bounce.y = max(bounce.y, 0.01);
    mat3 turn = mat3(ModelViewMat);
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float facing = clamp(dot(-look, up), 0.0, 1.0);
    float shine = mix(0.16, 1.0, pow(1.0 - facing, 2.6)) * TextureMat[1].y * mix(0.45 * soaked, 1.0, deep);
    // following the ray is the dear part: only where at least a hint of its result can be seen
    float seen = smoothstep(0.02, 0.05, (shine + max(ring, 0.0) * 0.75 * near) * fade);
    vec3 mirror = ColorModulator.rgb;
    if (seen > 0.0) mirror = mix(mirror, reflection((ModelViewMat * vec4(rel, 1.0)).xyz, normalize(turn * bounce), jitter, deep > 0.04), seen);

    vec3 col = mirror * shine + mirror * max(ring, 0.0) * 0.75 * near;
    float cover = shine + (1.0 - shine) * mix(0.34 * soaked, 0.40, deep);
    fragColor = vec4(col, cover) * fade;
}
