#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// Puts the sky on the screen. ColorModulator = darkness of the left side, of the corners, of everything; brightness while it appears.
// TextureMat[0] = speed of the flight while joining a game (0-1), its way so far, width to height, radius of the opening (0 = none); TextureMat[1] = colour of the theme

uniform sampler2D Scene;

in vec2 uv;

out vec4 fragColor;

float hash(float n) { return fract(sin(n * 127.1) * 43758.5453); }

// stars drawn out into lines that run from the middle to the edges
vec3 flight(vec2 p, float r, float way, float speed, vec3 accent) {
    float turn = atan(p.y, p.x) / 6.2831853 + 0.5;
    vec3 sum = vec3(0.0);
    for (int i = 0; i < 3; i++) {
        float many = 90.0 + 70.0 * float(i), cell = floor(turn * many), h = hash(cell + float(i) * 391.0);
        if (h < 0.45) continue;
        float across = abs(fract(turn * many) - 0.5), deep = log(r + 0.03) * 0.55 - way * (0.55 + 0.6 * hash(cell * 3.1 + float(i))) + h * 17.0;
        float f = fract(deep), length = 0.10 + 0.55 * speed;
        float line = smoothstep(1.0 - length, 1.0, f) * smoothstep(1.0, 0.985, f);
        float thin = smoothstep(0.34, 0.0, across) * smoothstep(0.05, 0.30, r);
        sum += mix(vec3(0.86, 0.92, 1.0), accent * 1.25, step(0.80, h)) * line * thin * (0.35 + 0.65 * h);
    }
    return sum * speed * 0.95;
}

void main() {
    float speed = TextureMat[0].x, open = TextureMat[0].w;
    vec3 accent = TextureMat[1].rgb;
    vec2 p = (uv - 0.5) * vec2(TextureMat[0].z, 1.0);
    float r = length(p), grain = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453);
    vec3 c;
    if (speed > 0.004) {
        // the sky itself is drawn out towards the edges
        float len = 0.34 * speed * smoothstep(0.0, 0.55, r), all = 0.0;
        c = vec3(0.0);
        for (int i = 0; i < 16; i++) {
            float k = (float(i) + grain) / 16.0, w = 1.0 - 0.6 * k;
            c += texture(Scene, 0.5 + (uv - 0.5) * (1.0 - len * k)).rgb * w;
            all += w;
        }
        c = c / all * (1.0 + 0.45 * speed) + flight(p, r, TextureMat[0].y, speed, accent);
    } else c = texture(Scene, uv).rgb;
    // the sky ends in darkness at the horizon; a breath of colour keeps it from being black
    c += ModelOffset * (0.35 + 0.65 * pow(1.0 - uv.y, 2.0));
    vec2 d = uv - 0.5;
    c *= 1.0 - ColorModulator.y * smoothstep(0.18, 0.80, dot(d, d) * 1.9);
    c *= 1.0 - ColorModulator.x * (1.0 - smoothstep(0.0, 0.46, uv.x));
    c = mix(c, vec3(0.055, 0.058, 0.075), ColorModulator.z) * ColorModulator.w;
    float alpha = 1.0;
    if (open > 0.0) {
        // the world shows in a growing circle with a bright edge
        float edge = exp(-pow((r - open) / (0.018 + 0.05 * open), 2.0)) * (1.0 - smoothstep(0.55, 1.15, open));
        alpha = smoothstep(open - 0.015, open + 0.05 + 0.10 * open, r);
        c = mix(accent * 1.3 + 0.35, c, alpha * (1.0 - 0.6 * edge));
        alpha = max(alpha, 0.85 * edge);
    }
    // hides the steps between dark shades
    c += (grain - 0.5) / 255.0;
    fragColor = vec4(c, alpha);
}
