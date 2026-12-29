#version 330

#moj_import <minecraft:fog.glsl>

uniform sampler2D Blocks;

in vec2 uv;
in vec3 tone;
in vec3 glow; // snow, shine, light
in vec2 away;

out vec4 fragColor;

void main() {
    vec4 c = texture(Blocks, uv);
    if (c.a < 0.5) discard;
    vec3 col = mix(c.rgb * tone + glow.y, vec3(0.93, 0.96, 1.0) * glow.z, glow.x);
    fragColor = apply_fog(vec4(col, 1.0), away.x, away.y, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
