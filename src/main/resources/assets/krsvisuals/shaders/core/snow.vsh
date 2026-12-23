#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// Every flake is a quad whose place follows from its seed and the time, so nothing is uploaded per frame.
// ColorModulator = colour of the snow, strength      ModelOffset = size of the flakes, wind 0..1, height of the screen in pixels
// TextureMat[0]  = camera relative to the height map's block, time
// TextureMat[1]  = camera position wrapped to the far box (whole multiple of the near one)
// TextureMat[2]  = way of the wind so far (x, z), direction of the wind (x, z)

uniform sampler2D Heights; // red = height + 128, green = it snows here, blue = light of lamps on the ground

uniform sampler2D Light;   // the light map of the game

in vec3 Position; // seed 0..1
in vec4 Color;    // corner x, corner y, random, 1 = flake, 0 = snow blown over the ground

out vec2 corner;
out vec3 tint;
out float alpha;
flat out vec4 shape; // 0 lump 1 star 2 blown snow, softness, seed, how large a pixel is

#define TIME TextureMat[0].w

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

/** Ground height relative to the camera, whether it snows there, light of lamps. */
vec3 groundAt(vec2 rel) {
    ivec2 cell = ivec2(floor(rel + TextureMat[0].xz)) + 32;
    if (cell.x < 0 || cell.y < 0 || cell.x > 63 || cell.y > 63) return vec3(0);
    vec4 t = texelFetch(Heights, cell, 0);
    return vec3(floor(t.r * 255.0 + 0.5) - 128.0 - TextureMat[0].y, t.gb);
}

void main() {
    corner = Color.rg * 2.0 - 1.0;
    alpha = 0.0;
    shape = vec4(0);
    tint = vec3(0);
    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
    float r = fract(Color.b * 57.0), q = hash(Position.xz * 311.0), wind = ModelOffset.y;
    vec2 blow = TextureMat[2].xy, way = TextureMat[2].zw;

    if (Color.a < 0.5) {
        // loose snow that a gust drives over the ground
        const float BOX = 32.0;
        vec2 at = mod(Position.xz * BOX + blow * (1.25 + 0.5 * r) - TextureMat[1].xz, BOX) - BOX * 0.5;
        at += vec2(-way.y, way.x) * 0.5 * sin(TIME * (0.7 + r) + q * 40.0);
        vec3 g = groundAt(at);
        float dist = length(vec3(at.x, g.x, at.y));
        if (g.y < 0.5 || dist > 15.5) return;
        float life = 0.5 + 0.5 * sin(TIME * (0.45 + 0.5 * q) + r * 60.0);
        float high = 0.10 + 0.26 * q, wide = 0.55 + 0.9 * r;
        vec3 p = vec3(at.x, g.x + 0.02, at.y) + vec3(way.x, 0.0, way.y) * corner.x * wide + vec3(0.0, (corner.y * 0.5 + 0.5) * high, 0.0);
        gl_Position = ProjMat * ModelViewMat * vec4(p, 1.0);
        // a sheet seen from its narrow side would show as a line
        float side = abs(dot(normalize(at), vec2(-way.y, way.x)));
        alpha = life * wind * wind * 0.34 * smoothstep(1.0, 3.0, dist) * (1.0 - smoothstep(10.0, 15.5, dist)) * smoothstep(0.10, 0.5, side) * ColorModulator.a;
        shape = vec4(2.0, 0.0, q, 0.0);
        tint = ColorModulator.rgb * textureLod(Light, vec2(g.z * 0.9375 + 0.03125, 0.96875), 0.0).rgb;
        return;
    }

    // three clouds of flakes around the eye: a dense near one, a middle one and a wide one
    float far = step(0.26, Color.b), wideBox = step(0.66, Color.b);
    vec3 box = far < 0.5 ? vec3(16.0) : wideBox < 0.5 ? vec3(32.0) : vec3(64.0, 32.0, 64.0);
    float fall = mix(0.85, 1.75, r) + 0.5 * wind;
    // the fall alone would jump when the clock begins again, so it is part of the wrapped way
    vec3 p = Position * box + vec3(blow.x, 0.0, blow.y) * (0.80 + 0.35 * q) - vec3(0.0, (mix(0.85, 1.75, r) + 0.2) * TIME, 0.0);
    // no flake falls straight
    p.xz += vec2(sin(TIME * (0.8 + r) + q * 50.0), cos(TIME * (0.65 + q) + r * 50.0)) * (0.16 + 0.22 * q)
          + vec2(sin(TIME * 2.3 + q * 90.0), cos(TIME * 2.0 + r * 70.0)) * 0.05;
    p = mod(p - TextureMat[1].xyz, box) - box * 0.5;
    p.y += box.y * 0.12;
    vec3 g = groundAt(p.xz);
    if (g.y < 0.5) return;
    float melt = 1.0;
    bool lies = p.y < g.x + 0.02;
    if (lies) { // it stays on the ground for a moment
        melt = 1.0 - (g.x + 0.02 - p.y) / (fall * 0.7);
        if (melt <= 0.0 || far > 0.5) return;
        p.y = g.x + 0.025;
    }
    float dist = length(p);
    float size = ModelOffset.x * mix(0.013, 0.030, r * r) * (1.0 + 0.3 * far + 0.4 * wideBox);
    // close ones are out of focus
    float blur = smoothstep(1.9, 0.4, dist);
    float shown = size * (1.0 + 1.3 * blur), least = dist * 2.6 / ModelOffset.z;
    float wide = max(shown, least);
    vec3 look = p / max(dist, 0.001);
    vec3 side = lies ? vec3(1, 0, 0) : normalize(cross(look, vec3(0, 1, 0))), up = lies ? vec3(0, 0, 1) : cross(side, look);
    float turn = q * 6.2832 + TIME * (r - 0.5) * 2.6, tumble = lies ? 1.0 : 0.62 + 0.38 * sin(TIME * (0.9 + 1.4 * q) + r * 30.0);
    vec2 c = corner;
    c.y *= tumble;
    c = mat2(cos(turn), sin(turn), -sin(turn), cos(turn)) * c;
    gl_Position = ProjMat * ModelViewMat * vec4(p + (side * c.x + up * c.y) * wide, 1.0);

    float edge = box.x * 0.5;
    alpha = smoothstep(0.25, 0.9, dist) * (1.0 - smoothstep(edge * 0.6, edge * 0.97, length(p.xz)));
    alpha *= mix(0.95, 0.42, blur) * mix(1.0, 0.9, far) * melt * pow(shown / wide, 0.8) * ColorModulator.a;
    // lamps below light the flakes that fall towards them
    float lamp = max(g.z - max(p.y - g.x, 0.0) / 15.0, 0.0);
    tint = min(ColorModulator.rgb * textureLod(Light, vec2(lamp * 0.9375 + 0.03125, 0.96875), 0.0).rgb * (0.94 + 0.12 * tumble) + 0.03, vec3(1.0));
    float pixel = dist * 1.4 / ModelOffset.z / wide; // of one pixel, in halves of the flake
    shape = vec4(q > 0.42 && pixel < 0.20 && blur < 0.5 ? 1.0 : 0.0, max(blur, clamp(pixel * 1.2, 0.45, 0.9)), q, pixel);
}
