#version 330

#moj_import <krsvisuals:cells.glsl>
#moj_import <krsvisuals:basin_step.glsl>

uniform sampler2D Swell;

out vec4 fragColor;

float foamAt(ivec2 p) {
    if (any(lessThan(p, ivec2(0))) || any(greaterThanEqual(p, ivec2(N)))) return 0.0;
    return dot(floor(texelFetch(Foam, p, 0).rg * 255.0 + 0.5), vec2(256.0, 1.0)) / 65535.0;
}

void main() {
    ivec2 p = ivec2(gl_FragCoord.xy), old = p + ivec2(Move.xy);
    vec2 at = spot(p);
    float dt = Move.z;
    // it drifts slowly, every patch its own way: whole points in turns, on average the exact way
    vec2 way = textureLod(Swell, (World.xy + at) / 16.0 + Here.w * 0.006, 1.0).rg - 0.5;
    vec2 from = way * dt * PER_BLOCK * 1.1 + (fract(Here.w * vec2(61.7, 37.3)) - 0.5) * 0.98;
    ivec2 o = old - ivec2(floor(from + 0.5));
    float f = foamAt(o) * 0.92 + 0.02 * (foamAt(o + ivec2(1, 0)) + foamAt(o - ivec2(1, 0)) + foamAt(o + ivec2(0, 1)) + foamAt(o - ivec2(0, 1)));
    // thick foam falls apart soon, its last threads stay for a good while
    f = max(f - dt * (0.34 * f * f + 0.085 * f + 0.006), 0.0);
    int n = int(Move.w);
    for (int i = 0; i < n; i++) {
        if (White[i].y <= 0.0) continue;
        float d = length(at - Touch[i].xy) / White[i].x;
        if (d > 1.45) continue;
        float ragged = textureLod(Swell, (World.xy + at) / 2.3, 0.0).b - 0.5;
        f = max(f, White[i].y * (1.0 - smoothstep(0.45, 1.0, d + ragged * 0.9)));
    }
    if (solid(p)) f = 0.0;
    float v = clamp(floor(f * 65535.0 + 0.5), 0.0, 65535.0), hi = floor(v / 256.0);
    fragColor = vec4(vec2(hi, v - hi * 256.0) / 255.0, 0.0, 1.0);
}
