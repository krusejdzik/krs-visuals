#version 330

#moj_import <minecraft:dynamictransforms.glsl>

in vec2 corner;
in float alpha;
flat in float splash;

out vec4 fragColor;

void main() {
    float a;
    if (splash > 0.5) {
        // three droplets thrown up from the ground
        vec2 q = corner;
        float d = min(length(q - vec2(-0.62, 0.45)), min(length(q - vec2(0.05, 0.75)), length(q - vec2(0.60, 0.35))));
        a = 1.0 - smoothstep(0.08, 0.24, d);
    } else {
        a = 1.0 - corner.x * corner.x;
        float t = corner.y * 0.5 + 0.5; // 0 at the falling end
        a *= smoothstep(0.0, 0.10, t) * pow(1.0 - t, 0.8);
    }
    a *= alpha;
    if (a < 0.003) discard;
    fragColor = vec4(ColorModulator.rgb * a, a);
}
