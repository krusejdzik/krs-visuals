#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// The picture behind the panel. ColorModulator.xy = one step in the picture, z = 0 makes it eight times smaller, 1 blurs it along the step

uniform sampler2D Scene;

in vec2 uv;

out vec4 fragColor;

void main() {
    vec2 d = ColorModulator.xy;
    vec3 c = vec3(0.0);
    if (ColorModulator.z < 0.5) {
        // each reading lies between four pixels, so these sixteen cover all sixty-four
        for (int y = 0; y < 4; y++) for (int x = 0; x < 4; x++) c += texture(Scene, uv + (vec2(x, y) * 2.0 - 3.0) * d).rgb;
        c /= 16.0;
        // a little more colour, the dark tint over it takes some away
        fragColor = vec4(mix(vec3(dot(c, vec3(0.3, 0.59, 0.11))), c, 1.25), 1.0);
        return;
    }
    float all = 0.0;
    for (int i = -7; i <= 7; i++) {
        float k = exp(-float(i * i) / 24.0);
        c += texture(Scene, uv + d * float(i)).rgb * k;
        all += k;
    }
    fragColor = vec4(c / all, 1.0);
}
