#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// ColorModulator = colour, strength
// TextureMat[0]  = camera x z (wrapped), camera height above the ground, time
// TextureMat[1].x = height of the mist

uniform sampler2D SceneDepth;
uniform sampler2D Noise;

in vec3 ray;

out vec4 fragColor;

/** Smooth random values from a small picture: G holds the next layer of R, so one read gives all eight corners. */
float noise(vec2 across, float up) {
    float layer = floor(up), f = up - layer;
    vec2 cell = floor(across), part = across - cell;
    part = part * part * (3.0 - 2.0 * part);
    vec2 two = textureLod(Noise, (cell + part + 0.5 + vec2(37.0, 239.0) * layer) / 256.0, 0.0).rg;
    return mix(two.x, two.y, f * f * (3.0 - 2.0 * f));
}

void main() {
    vec3 d = normalize(ray);
    float depth = texelFetch(SceneDepth, ivec2(gl_FragCoord.xy), 0).r;
    float forward = -(mat3(ModelViewMat) * d).z;
    float hit = depth > 0.99999 ? 1e4 : ProjMat[3][2] / (depth * 2.0 - 1.0 + ProjMat[2][2]) / max(forward, 0.01);

    // the part of the view ray that runs through the layer
    float eye = TextureMat[0].z, top = TextureMat[1].x, bottom = -2.5;
    float from = 0.0, to = min(hit, 72.0);
    if (abs(d.y) < 1e-4) d.y = 1e-4;
    float a = (top - eye) / d.y, b = (bottom - eye) / d.y;
    from = max(from, min(a, b));
    to = min(to, max(a, b));
    if (to <= from) discard;

    const int STEPS = 12;
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float part = (to - from) / float(STEPS), sum = 0.0, time = TextureMat[0].w;
    for (int i = 0; i < STEPS; i++) {
        float t = from + part * (float(i) + jitter);
        vec3 p = vec3(TextureMat[0].x, eye, TextureMat[0].y) + d * t;
        float height = clamp(1.0 - p.y / top, 0.0, 1.0);
        float far = 1.0 - smoothstep(40.0, 72.0, t);
        float weight = height * height * far * smoothstep(0.0, 2.5, t);
        if (weight < 0.002) continue;
        float n = noise(p.xz * 0.16 + vec2(time * 0.10, time * 0.04), p.y * 0.35 - time * 0.03) * 0.65
                + noise(p.xz * 0.47 - vec2(time * 0.13, 0.0), p.y * 0.8 + time * 0.05) * 0.35;
        sum += weight * smoothstep(0.30, 0.78, n);
    }
    float alpha = (1.0 - exp(-sum * part * 0.22)) * ColorModulator.a;
    if (alpha < 0.003) discard;
    alpha += (jitter - 0.5) / 255.0;
    fragColor = vec4(ColorModulator.rgb * alpha, alpha);
}
