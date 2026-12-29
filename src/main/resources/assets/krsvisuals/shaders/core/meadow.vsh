#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:fog.glsl>

// see render/Meadow
layout(std140) uniform Meadow {
    vec4 Shift;    // from the camera to where positions count from, phase of the small movements
    vec4 Wind;     // direction, strength, how much of it comes in gusts
    vec4 Blown;    // how far the gusts have gone, where positions count from
    vec4 State;    // rain, wetness, snow, how low flowers hang
    vec4 Sun;      // direction, daylight
    vec4 Range;    // plants, blades, height of blades, number of feet
    vec4 Feet[12]; // seen from the camera, strength
};

uniform sampler2D Noise;
uniform sampler2D Light;
uniform sampler2D Soaked; // see render/GroundMap

in vec3 Position;
in vec4 Color;  // colour, rank of a blade or phase of a plant
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal; // height above the root / 2, how easily it bends, 0 = plant, -1 and 1 = ends of a blade

out vec2 uv;
out vec3 tone;
out vec3 glow;
out vec2 away;

float noise(vec2 p) {
    vec2 i = floor(p), f = p - i;
    f = f * f * (3.0 - 2.0 * f);
    vec4 c = texelFetch(Noise, ivec2(i) & 255, 0);
    return mix(mix(c.r, c.g, f.x), mix(c.b, c.a, f.x), f.y);
}

void main() {
    vec3 rel = Position + Shift.xyz;
    vec2 ground = Position.xz + Blown.zw;
    float h = max(Normal.x, 0.0) * 2.0, bend = Normal.y, rank = Color.a, along = length(rel.xz), phase = Shift.w;
    bool blade = abs(Normal.z) > 0.5;
    float tip = blade ? max(Normal.z, 0.0) : clamp(h, 0.0, 1.0);
    // at the edge of the range everything stands still, exactly as the game draws it
    float alive = 1.0 - smoothstep(0.70, 0.94, max(along / Range.x, abs(rel.y) / 31.0));
    vec2 soaked = texture(Soaked, ground / 128.0).rg;
    float snow = State.z * soaked.g * alive, wet = State.y * soaked.r * alive;

    if (blade) {
        // every blade has its own distance at which it sinks into the ground
        float tall = (1.0 - smoothstep(0.80, 1.0, along / Range.y / (0.3 + 0.7 * rank))) * Range.z * (1.0 - 0.30 * snow);
        // most of them disappear under the snow
        tall *= 1.0 - smoothstep(0.0, 0.8, snow) * (1.0 - smoothstep(0.62, 0.75, fract(rank * 7.3)));
        rel.y -= h * (1.0 - tall);
        h *= tall;
        alive = 1.0;
    }
    float root = rel.y - h;

    // gusts travel over the field; between them there is only a breath of air
    float gust = noise(ground / 8.0 - Blown.xy) * 0.68 + noise(ground / 2.0 - Blown.xy * 3.0) * 0.32;
    gust = smoothstep(0.30, 0.78, gust);
    float push = Wind.z * (0.16 + 1.05 * gust * Wind.w), tremble = (0.035 + 0.12 * gust) * sqrt(Wind.z);
    vec2 dir = Wind.xy, side = vec2(-dir.y, dir.x);
    float own = rank * 6.2832 + dot(mod(ground, 256.0), vec2(0.9, 0.7));
    // short things lean from the root, tall ones bend more and more towards the top
    float way = blade ? h * 1.7 : pow(h, 1.45) * 0.62 * bend;
    vec2 move = (dir * (push + tremble * sin(phase * 5.0 + own)) + side * tremble * sin(phase * 8.0 + own * 1.7)) * way;

    float down = 0.0;
    if (State.x > 0.01) {
        // drops hit one plant after another
        float beat = fract(phase * 0.35 + rank * 7.0), hit = exp(-beat * 9.0) * sin(beat * 34.0) * State.x;
        down += hit * 0.10 * h * bend;
        move += side * hit * 0.20 * way * (rank - 0.5);
    }
    // wet flowers and grass laden with snow hang their heads
    move += vec2(cos(own), sin(own)) * max(State.w * wet, snow * 0.9) * way * 0.42;

    for (int i = 0; i < int(Range.w + 0.5); i++) {
        vec2 d = rel.xz - Feet[i].xz;
        float l = length(d), near = (1.0 - smoothstep(0.25, 1.05, l)) * (1.0 - smoothstep(0.7, 1.4, abs(root - Feet[i].y))) * Feet[i].w;
        move += d / max(l, 0.05) * near * way * (blade ? 0.95 : 1.25);
        down += near * h * 0.25;
    }
    move *= alive;
    // a stem keeps its length
    float far = length(move), most = h * 0.93;
    if (far > most) { move *= most / max(far, 0.0001); far = most; }
    rel.xz += move;
    rel.y += sqrt(max(h * h - far * far, 0.0)) - h - max(down * alive, -h * 0.1);

    gl_Position = ProjMat * ModelViewMat * vec4(rel, 1.0);
    uv = UV0;
    away = vec2(fog_spherical_distance(rel), fog_cylindrical_distance(rel));

    vec3 lamp = texture(Light, clamp(vec2(UV2) / 256.0 + 0.03125, 0.03125, 0.96875)).rgb, col = Color.rgb;
    float open = float(UV2.y) / 240.0 * Sun.w * (1.0 - 0.7 * State.x);
    if (blade) col *= mix(0.70, 1.13, tip);
    // a gust shows the paler side, and against the sun the tips light up
    float sheen = (gust - 0.35) * min(Wind.z, 1.3) * tip * (blade ? 0.26 : 0.14 * alive);
    float through = pow(max(dot(rel / max(length(rel), 0.01), Sun.xyz), 0.0), 5.0) * open * tip * alive;
    tone = col * lamp * (1.0 + sheen + through * 0.45) * (1.0 - 0.20 * wet);
    // on top of the picture: snow on the tips and the shine of wet leaves
    glow = vec3(snow * smoothstep(0.35, 1.0, tip) * (blade ? 0.75 : 0.45), wet * open * tip * max(gust - 0.4, 0.0) * 0.10, dot(lamp, vec3(0.333)));
}
