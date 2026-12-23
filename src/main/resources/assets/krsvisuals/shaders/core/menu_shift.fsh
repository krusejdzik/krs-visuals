#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// The menu that is being left, over the new one. ColorModulator = how much of it is still there, its size, length of the blur; ModelOffset.xy = the point it grows from

uniform sampler2D Scene;

in vec2 uv;

out vec4 fragColor;

void main() {
    vec2 focus = ModelOffset.xy, p = focus + (uv - focus) / ColorModulator.y, way = (p - focus) * ColorModulator.z;
    float grain = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453);
    vec3 c = vec3(0.0);
    for (int i = 0; i < 10; i++) c += texture(Scene, p - way * (float(i) + grain) / 10.0).rgb;
    // while it shrinks, its edges melt into the new picture
    vec2 in4 = smoothstep(vec2(0.0), vec2(0.10), p) * smoothstep(vec2(0.0), vec2(0.10), 1.0 - p);
    float edge = ColorModulator.y < 1.0 ? in4.x * in4.y : 1.0;
    fragColor = vec4(c / 10.0, ColorModulator.x * edge);
}
