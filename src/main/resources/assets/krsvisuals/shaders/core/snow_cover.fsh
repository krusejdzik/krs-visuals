#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// A thin layer of snow in the pixels of the blocks, growing from patches.
// ColorModulator = daylight, how much lies there 0..1, sparkles, range      TextureMat[0] = offset
// TextureMat[1].xyz = direction of the sun

uniform sampler2D Noise;
uniform sampler2D Light;
uniform sampler2D Soaked; // how long the sky has reached the ground, see render/GroundMap

in vec3 rel;
in vec3 ground;
in vec4 light;

out vec4 fragColor;

float smooth2(vec2 p) {
    vec2 i = floor(p), f = p - i;
    f = f * f * (3.0 - 2.0 * f);
    vec4 v = texelFetch(Noise, ivec2(i) & 255, 0);
    return mix(mix(v.r, v.g, f.x), mix(v.b, v.a, f.x), f.y);
}

void main() {
    float dist = length(rel);
    bool top = light.a > 0.75;
    // the grid of the block pictures
    vec3 cell = floor(ground * 16.0 + 0.002);
    vec3 at = (cell + 0.5) / 16.0;
    float grain = texelFetch(Noise, ivec2(cell.xz + cell.y * vec2(17.0, 53.0)) & 255, 0).r;
    float hills = smooth2(at.xz * 0.55) * 0.6 + smooth2(at.xz * 1.9 + 31.0) * 0.4;
    float reach = 1.0 - smoothstep(ColorModulator.a * 0.62, ColorModulator.a * 0.98, length(rel.xz));
    float full = ColorModulator.g * texture(Soaked, at.xz / 128.0).g * 1.42 * reach - hills * 0.78 - 0.14 * grain;
    if (full < 0.0) discard;
    float shade = 1.0;
    if (!top) {
        // snow hangs over the edge, ragged below
        float down = 1.0 - light.a * 2.0;
        float hem = (0.30 + 0.62 * smooth2(vec2(dot(at.xz, vec2(1.0)) * 5.0, 7.0)) + 0.22 * (grain - 0.5)) * clamp(full * 2.6, 0.0, 1.0);
        if (down > hem) discard;
        shade = 0.90;
    }
    vec3 lamp = texture(Light, clamp(light.rg * 0.9375 + 0.03125, 0.0, 1.0)).rgb;
    // soft dips and single crystals, in steps like a painted block
    float tone = clamp(0.60 + 0.62 * (hills - 0.5) + 0.26 * (floor(grain * 4.0) / 3.0 - 0.5), 0.0, 1.0);
    vec3 col = mix(vec3(0.82, 0.88, 0.975), vec3(0.985, 0.995, 1.0), tone) * shade;
    // thin at the edge of a patch: the ground shines through
    float a = top ? clamp(0.62 + full * 2.2, 0.0, 1.0) : 1.0;
    col *= mix(vec3(0.58, 0.64, 0.76), vec3(1.0), light.b);
    col *= lamp;
    if (ColorModulator.b > 0.0 && top && dist < 26.0) {
        // a crystal lights up only when it mirrors the sun into the eye, so they glitter as you walk
        vec4 h = texelFetch(Noise, ivec2(cell.zx + 91.0) & 255, 0);
        vec3 n = normalize(vec3(h.r - 0.5, 0.55, h.g - 0.5));
        vec3 between = normalize(normalize(TextureMat[1].xyz + vec3(0.0, 0.25, 0.0)) - rel / dist);
        float flash = pow(max(dot(n, between), 0.0), 90.0) * step(0.84, h.b) * (1.0 - smoothstep(12.0, 26.0, dist));
        col += (vec3(1.0) - col * 0.4) * flash * ColorModulator.b * (0.25 + 0.75 * ColorModulator.r) * light.g;
    }
    fragColor = vec4(min(col, vec3(1.0)) * a, a);
}
