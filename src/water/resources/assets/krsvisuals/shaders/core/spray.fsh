#version 330

#moj_import <minecraft:fog.glsl>

uniform sampler2D SceneColor;

in vec2 corner;
in vec3 lit;
in vec2 far;
flat in vec3 what;

out vec4 fragColor;

void main() {
    float r = length(corner), soft = fwidth(r), body = 1.0 - smoothstep(1.0 - 1.5 * soft, 1.0, r);
    if (body <= 0.0) discard;
    vec3 col;
    float a;
    if (what.x < 0.5) {
        // a drop is a lens: the world behind it stands on its head, its rim is dark, the sun a small spot
        vec2 size = vec2(textureSize(SceneColor, 0)), uv = gl_FragCoord.xy / size;
        float edge = r * r;
        vec2 turned = clamp(uv - corner * (0.05 + 0.13 * edge) * vec2(size.y / size.x, 1.0), 0.002, 0.998);
        vec3 seen = textureLod(SceneColor, turned, 0.0).rgb, plain = textureLod(SceneColor, uv, 0.0).rgb;
        float glow = 1.0 - smoothstep(0.08, 0.26, length(corner - vec2(-0.30, 0.40)));
        col = mix(seen, plain, 0.25) * (1.0 - 0.34 * smoothstep(0.62, 1.0, r)) + lit * (0.05 + 0.10 * max(corner.y, 0.0) * edge);
        col = mix(col, lit, glow * 0.85);
        a = 0.92;
    } else {
        // a bubble: light cannot get in at a flat angle, so its rim is a silver mirror, brighter above
        float rim = smoothstep(0.55, 0.97, r), spot = 1.0 - smoothstep(0.06, 0.20, length(corner - vec2(-0.30, 0.42)));
        float up = 0.5 + 0.5 * corner.y;
        a = 0.05 + (0.22 + 0.55 * up) * rim + 0.16 * smoothstep(0.35, 0.05, length(corner - vec2(0.22, -0.50)));
        a = max(a, spot * 0.9);
        col = max(lit, vec3(0.22)) * mix(vec3(0.42, 0.60, 0.66), vec3(0.88, 0.98, 1.0), up);
        col = mix(col, vec3(1.0) * max(lit, vec3(0.3)), spot);
    }
    a *= body * what.z;
    col = apply_fog(vec4(col, 1.0), far.x, far.y, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor).rgb;
    fragColor = vec4(col * a, a);
}
