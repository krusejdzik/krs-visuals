#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:fog.glsl>
#moj_import <krsvisuals:around.glsl>

// ColorModulator = 1, 1, 1, wetness
// TextureMat[0]  = ground offset x z, time, rain strength
// TextureMat[2]  = the same offset wrapped to small numbers
// TextureMat[1]  = puddle size, reflections, ripples, range

uniform sampler2D Noise;
uniform sampler2D Soaked; // how long the sky has reached the ground, see render/GroundMap
uniform sampler2D Ripples; // slope of the drop rings

in vec3 rel;
in vec2 ground;
in vec2 fine;
in float shore;
in float thirst; // how quickly this ground drinks the water: stone 0, sand 1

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

void main() {
    // ground that has just come out from under a tree gets wet in spots that grow together
    float reached = texture(Soaked, fine / 128.0).r;
    reached = smoothstep(0.0, 1.0, clamp(reached * 1.5 - 0.5 * noise(ground * 2.7 + 19.0), 0.0, 1.0));
    float dist = length(rel), wet = ColorModulator.a * reached, footprint = length(fwidth(fine)) * 0.5;
    float fade = 1.0 - smoothstep(TextureMat[1].w * 0.45, TextureMat[1].w, dist);
    if (fade * wet < 0.004) discard;
    // hollows with ragged edges: about one twelfth of the ground at the usual setting
    vec2 bent = ground + 1.4 * (vec2(noise(ground * 0.35 + 90.0), noise(ground * 0.35 + 60.0)) - 0.5);
    float n = noise(bent * 0.27) * 0.60 + noise(bent * 0.71 + 7.0) * 0.28 + noise(bent * 2.3 + 3.0) * 0.12;
    float level = mix(0.80, 0.635, TextureMat[1].x) + thirst * 0.13 + (1.0 - wet) * 0.16;
    float depth = n - (1.0 - shore) * 0.45 - level;
    float edge = clamp(footprint * 0.12, 0.004, 0.03), deep = smoothstep(-edge, 0.018 + edge, depth);
    // everything the rain reaches is a little darker, the rim of a puddle a little more
    float soaked = wet * (0.10 + 0.05 * (noise(ground * 1.7) - 0.5) + 0.12 * smoothstep(-0.075, 0.0, depth));

    vec2 slope = vec2(noise(fine * 2.3 + TIME * 0.5) - noise(fine * 2.3 + 40.0 + TIME * 0.4),
                      noise(fine * 2.3 + 80.0 - TIME * 0.45) - noise(fine * 2.3 + 120.0 + TIME * 0.35)) * 0.012;
    float near = exp(-dist * 0.07);
    float ring = 0.0;
    if (TextureMat[1].z > 0.5 && RAIN > 0.01 && deep > 0.01) {
        // two sizes of the same picture, the smaller one turned, so nobody sees it repeat
        vec2 r = (textureLod(Ripples, fine / 6.4, 0.0).rg + 0.7 * textureLod(Ripples, (fine.yx + 1.37) / 4.0, 0.0).gr) * 2.0 - 1.7;
        // far away the rings are smaller than a pixel
        r *= (1.0 - smoothstep(0.02, 0.09, footprint)) * deep;
        slope += r * 0.24 * near;
        ring = r.x * 0.7 + r.y * 0.5;
    }
    vec3 look = rel / dist, up = normalize(vec3(-slope.x, 1.0, -slope.y));
    vec3 bounce = reflect(look, up);
    bounce.y = max(bounce.y, 0.01);
    bounce = normalize(bounce);
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float facing = clamp(dot(-look, up), 0.0, 1.0), flat1 = 1.0 - facing;
    // still water shows more of the sky the flatter one looks at it; damp ground only a gleam of it
    float shine = mix(0.42 * wet * max(1.0 - 2.8 * thirst, 0.0) * pow(flat1, 5.0), mix(0.13, 1.0, pow(flat1, 3.0)), deep) * TextureMat[1].y;
    // following the look is the dear part: only where at least a hint of its result can be seen
    float seen = smoothstep(0.015, 0.04, shine * fade);
    vec3 mirror = skyAt(bounce);
    if (seen > 0.0) {
        vec3 at = (ModelViewMat * vec4(rel, 1.0)).xyz, way = mat3(ModelViewMat) * bounce;
        bool water = deep > 0.04;
        mirror = mix(mirror, (water ? mirrored(at, way, rel, bounce, jitter, 1.24, max(0.22, -at.z * 0.035), 110.0, 56, 0.0015)
                                   : mirrored(at, way, rel, bounce, jitter, 1.52, max(0.40, -at.z * 0.06), 60.0, 24, 0.0015)).rgb, seen);
    }
    vec3 col = mirror * (shine + max(ring, 0.0) * 0.55 * near);
    // a shallow layer of clear water: the ground below stays visible
    float cover = shine + (1.0 - shine) * mix(soaked, 0.17 + 0.12 * smoothstep(0.0, 0.10, depth), deep);
    fragColor = vec4(col, cover) * fade;
}
