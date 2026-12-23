#version 330

in vec2 corner;
in vec3 tint;
in float alpha;
flat in vec4 shape;

out vec4 fragColor;

/** A six-armed star folded onto half of one arm. */
float star(vec2 p, float seed, float pixel) {
    float r = length(p), a = atan(p.y, p.x);
    a = abs(mod(a, 1.0472) - 0.5236);
    vec2 q = r * vec2(cos(a), sin(a));
    float w = 0.055 + pixel * 0.6, soft = 0.03 + pixel;
    float d = max(q.y, q.x - 0.92);
    // side branches, longest in the middle
    for (int i = 0; i < 3; i++) {
        float at = 0.30 + 0.21 * float(i), len = (0.30 - 0.07 * abs(float(i) - 0.6 - seed)) * (0.7 + 0.5 * seed);
        vec2 b = q - vec2(at, 0.0);
        float along = clamp(dot(b, vec2(0.5, 0.866)), 0.0, len);
        d = min(d, length(b - vec2(0.5, 0.866) * along));
    }
    // a small plate in the middle
    d = min(d, max(q.x - 0.16 - 0.10 * seed, 0.0));
    return 1.0 - smoothstep(w * 0.5, w * 0.5 + soft, d);
}

void main() {
    float a, r = length(corner);
    if (shape.x > 1.5) {
        // blown snow: thin above, torn at the ends
        float y = corner.y * 0.5 + 0.5;
        float torn = 0.55 + 0.45 * sin(corner.x * 7.0 + shape.z * 40.0 + 2.0 * sin(y * 5.0 + shape.z * 9.0));
        a = (1.0 - corner.x * corner.x) * smoothstep(0.0, 0.10, y) * pow(1.0 - y, 2.2) * mix(1.0, torn, y);
    } else if (shape.x > 0.5) {
        a = r > 1.0 ? 0.0 : max(star(corner, shape.z, shape.w), (1.0 - smoothstep(0.2, 1.0, r)) * 0.22);
    } else {
        // a few crystals caught in each other
        float angle = atan(corner.y, corner.x), lump = 0.86 + 0.09 * sin(angle * 3.0 + shape.z * 30.0) + 0.05 * sin(angle * 5.0 - shape.z * 50.0);
        a = 1.0 - smoothstep(lump * (1.0 - shape.y), lump, r);
    }
    a *= alpha;
    if (a < 0.004) discard;
    fragColor = vec4(tint * a, a);
}
