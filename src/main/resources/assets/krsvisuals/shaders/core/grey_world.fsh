#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// TextureMat      = from the screen to the space around the camera
// ModelOffset     = the player, seen from the camera
// ColorModulator  = edge colour, edge strength
// ModelViewMat[0] = radius, softness, greyness, 1 when the sky turns grey too
// ModelViewMat[1] = camera position (wrapped), time
// ModelViewMat[2] = how much darker the grey part of the land is

uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;

in vec2 uv;

out vec4 fragColor;

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x), mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x), mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

void main() {
    float depth = textureLod(SceneDepth, uv, 0.0).r;
    vec3 col = textureLod(SceneColor, uv, 0.0).rgb;
    float radius = ModelViewMat[0].x, soft = ModelViewMat[0].y, grey, edge = 0.0;
    if (depth > 0.99999) {
        grey = ModelViewMat[0].w;
    } else {
        vec4 p = TextureMat * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
        vec3 rel = p.xyz / p.w, world = rel + ModelViewMat[1].xyz;
        float time = ModelViewMat[1].w;
        // the border wanders a little, like ink in water
        float wander = noise(world * 0.45 + vec3(0.0, time * 0.25, 0.0)) * 0.65 + noise(world * 1.3 - vec3(time * 0.2, 0.0, 0.0)) * 0.35 - 0.5;
        float d = length((rel - ModelOffset) * vec3(1.0, 0.8, 1.0)) + wander * (0.6 + soft * 0.55);
        grey = smoothstep(radius - soft * 0.5, radius + soft * 0.5, d);
        float off = (d - radius) / (0.10 + 0.012 * length(rel) + soft * 0.06);
        edge = exp(-off * off) * ColorModulator.a;
    }
    float luma = dot(col, vec3(0.2126, 0.7152, 0.0722));
    // a touch of contrast keeps the grey part from looking flat
    float toned = mix(luma, smoothstep(0.0, 1.0, luma), 0.35);
    col = mix(col, vec3(toned) * vec3(0.98, 0.99, 1.02), grey * ModelViewMat[0].z);
    if (depth <= 0.99999) col *= 1.0 - grey * ModelViewMat[2].x;
    col += ColorModulator.rgb * edge * (0.25 + 0.75 * luma);
    fragColor = vec4(col, 1.0);
}
