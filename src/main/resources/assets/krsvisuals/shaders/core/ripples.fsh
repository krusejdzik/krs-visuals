#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// Slope of the rings that drops leave, one drop per cell at a time, in a picture that repeats after CELLS cells.
// ColorModulator = time, rain strength

uniform sampler2D Noise;

in vec2 uv;

out vec4 fragColor;

const int CELLS = 12;

void main() {
    float time = ColorModulator.x, rain = ColorModulator.y;
    vec2 sum = vec2(0.0), q = uv * float(CELLS), base = floor(q);
    for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) {
        vec2 cell = base + vec2(x, y);
        ivec2 home = (ivec2(cell) + CELLS) % CELLS;
        float clock = time * 1.35 + texelFetch(Noise, home * 3 + 61, 0).r * 17.0, n = floor(clock), life = clock - n;
        vec4 luck = texelFetch(Noise, (home * 5 + ivec2(int(n) * 67, int(n) * 41 + 13)) & 255, 0);
        if (luck.r > 0.75 * rain) continue;
        vec2 to = q - cell - 0.15 - 0.7 * luck.ga;
        float d = length(to), at = d - life * 0.95;
        if (abs(at) > 0.22) continue;
        sum += to / max(d, 0.001) * sin(at * 38.0) * exp(-at * at * 160.0) * (1.0 - life) * (1.0 - life);
    }
    fragColor = vec4(clamp(sum * 0.5 + 0.5, 0.0, 1.0), 0.0, 1.0);
}
