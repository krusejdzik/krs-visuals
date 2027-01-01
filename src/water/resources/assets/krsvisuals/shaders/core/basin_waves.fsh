#version 330

#moj_import <krsvisuals:cells.glsl>
#moj_import <krsvisuals:basin_step.glsl>

out vec4 fragColor;

float next(ivec2 p, ivec2 by, ivec2 old, float own) { return solid(p + by) ? own : unpack(wavesAt(old + by).rg); }

void main() {
    ivec2 p = ivec2(gl_FragCoord.xy), old = p + ivec2(Move.xy);
    if (solid(p)) { fragColor = vec4(128.0, 0.0, 128.0, 0.0) / 255.0; return; }
    vec4 v = wavesAt(old);
    float h = unpack(v.rg), before = unpack(v.ba);
    // a bank gives the wave back
    float around = next(p, ivec2(1, 0), old, h) + next(p, ivec2(-1, 0), old, h) + next(p, ivec2(0, 1), old, h) + next(p, ivec2(0, -1), old, h);
    float to = h + (h - before) * 0.990 + 0.22 * (around - 4.0 * h);
    vec2 at = spot(p);
    int n = int(Move.w);
    for (int i = 0; i < n; i++) {
        vec2 d = at - Touch[i].xy;
        float q = dot(d, d) / (Touch[i].z * Touch[i].z);
        // what is pushed down in the middle comes up around it
        if (q < 9.0) to += Touch[i].w * (1.0 - q) * exp(-q);
    }
    // dies before the edge of the picture
    vec2 edge = smoothstep(vec2(0.0), vec2(40.0), vec2(min(p, N - 1 - p)));
    to = clamp(to * 0.9992, -0.22, 0.22) * mix(0.94, 1.0, edge.x * edge.y);
    fragColor = vec4(pack(to), pack(h));
}
