// The moving net of light that waves throw on whatever lies below them; 1 on average.
uniform sampler2D Swell; // slope of small waves, height, light behind them

float net(vec2 p, float t, float lod) {
    float a = textureLod(Swell, p / 8.0 + t * vec2(0.021, 0.013), lod).a;
    float b = textureLod(Swell, vec2(3.0 * p.x + 4.0 * p.y, -4.0 * p.x + 3.0 * p.y) / 32.0 - t * vec2(0.017, -0.019), lod).a;
    return min(a, b) * 5.2;
}
