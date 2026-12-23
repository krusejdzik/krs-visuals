#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// Every drop is a quad whose place follows from its seed and the time, so nothing is uploaded per frame.
// ColorModulator = colour, strength
// TextureMat[0]  = camera relative to the height map's block, time
// TextureMat[1]  = camera position wrapped to the far box (whole multiple of the near one)

uniform sampler2D Heights; // red = height + 128, green = it rains here

in vec3 Position; // seed 0..1
in vec4 Color;    // corner x, corner y, random, 1 = drop, 0 = splash

out vec2 corner;
out float alpha;
flat out float splash;

#define TIME TextureMat[0].w

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

/** Ground height relative to the camera; y is 0 where no rain falls. */
vec2 groundAt(vec2 rel) {
    ivec2 cell = ivec2(floor(rel + TextureMat[0].xz)) + 32;
    if (cell.x < 0 || cell.y < 0 || cell.x > 63 || cell.y > 63) return vec2(0);
    vec4 t = texelFetch(Heights, cell, 0);
    return vec2(floor(t.r * 255.0 + 0.5) - 128.0 - TextureMat[0].y, t.g);
}

void main() {
    corner = Color.rg * 2.0 - 1.0;
    splash = 1.0 - Color.a;
    alpha = 0.0;
    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);

    if (splash > 0.5) {
        float clock = TIME * 3.2 + Color.b * 31.0, n = floor(clock), life = fract(clock);
        vec2 at = mod(vec2(hash(Position.xy * 91.0 + n), hash(Position.yz * 73.0 + n + 4.0)) * 15.0 - TextureMat[1].xz, 15.0) - 7.5;
        vec2 g = groundAt(at);
        vec3 p = vec3(at.x, g.x, at.y);
        float dist = length(p);
        if (g.y < 0.5 || dist > 7.5) return;
        vec3 side = normalize(cross(vec3(0, 1, 0), p));
        float size = 0.022 + 0.030 * life;
        p += side * corner.x * size + vec3(0, (corner.y + 1.0) * size * 0.75, 0) - normalize(p) * 0.02;
        gl_Position = ProjMat * ModelViewMat * vec4(p, 1.0);
        alpha = (1.0 - life) * 0.42 * (1.0 - smoothstep(4.0, 7.5, dist)) * ColorModulator.a;
        corner.y = corner.y * 0.5 + 0.5;
        return;
    }

    float far = step(0.45, Color.b), r = fract(Color.b * 57.0);
    vec3 box = mix(vec3(15.0, 15.0, 15.0), vec3(60.0, 30.0, 60.0), far);
    vec3 speed = vec3(1.5, -(15.0 + 5.0 * r), 0.9);
    vec3 p = mod(Position * box + speed * TIME - TextureMat[1].xyz, box) - box * 0.5;
    p.y += box.y * 0.12;
    vec2 g = groundAt(p.xz);
    float dist = length(p);
    if (g.y < 0.5 || p.y < g.x) return;
    vec3 along = normalize(speed), side = normalize(cross(along, p));
    float len = mix(0.28, 0.75, r) * mix(1.0, 1.7, far);
    float thin = 0.0045, wide = max(thin, dist * 0.00095);
    vec3 at = p + side * corner.x * wide - along * (corner.y * 0.5 + 0.5) * len;
    gl_Position = ProjMat * ModelViewMat * vec4(at, 1.0);
    // close drops are out of focus, distant ones melt into the air
    float edge = box.x * 0.5;
    alpha = smoothstep(0.7, 2.6, dist) * (1.0 - smoothstep(edge * 0.6, edge * 0.97, length(p.xz)));
    alpha *= mix(0.52, 0.40, far) * (0.55 + 0.45 * r) * ColorModulator.a;
}
