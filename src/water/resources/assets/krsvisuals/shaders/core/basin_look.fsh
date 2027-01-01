#version 330

#moj_import <krsvisuals:cells.glsl>
#moj_import <krsvisuals:basin_step.glsl>

// What the water shaders read: slope (its root, so that gentle waves keep their detail), how the light is gathered, foam.

out vec4 fragColor;

float high(ivec2 p, float own) { return solid(p) ? own : unpack(wavesAt(p).rg); }

void main() {
    ivec2 p = ivec2(gl_FragCoord.xy);
    float h = unpack(wavesAt(p).rg), r = high(p + ivec2(1, 0), h), l = high(p - ivec2(1, 0), h), u = high(p + ivec2(0, 1), h), d = high(p - ivec2(0, 1), h);
    vec2 slope = vec2(r - l, u - d) * PER_BLOCK * 0.5;
    vec2 f = floor(texelFetch(Foam, p, 0).rg * 255.0 + 0.5);
    fragColor = vec4(0.5 + 0.5 * sign(slope) * sqrt(min(abs(slope) / 0.8, 1.0)), clamp(0.5 - (r + l + u + d - 4.0 * h) * 22.0, 0.0, 1.0), dot(f, vec2(256.0, 1.0)) / 65535.0);
}
