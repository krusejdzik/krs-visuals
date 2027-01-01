#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <krsvisuals:net.glsl>
#moj_import <krsvisuals:sun.glsl>
#moj_import <krsvisuals:basin.glsl>

// The same numbers as in deep_rays.

uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;
uniform sampler2D Small;

in vec2 uv;

out vec4 fragColor;

void main() {
    vec3 col = textureLod(SceneColor, uv, 0.0).rgb;
    vec4 p = ModelViewMat * vec4(uv * 2.0 - 1.0, textureLod(SceneDepth, uv, 0.0).r * 2.0 - 1.0, 1.0);
    vec3 at = p.xyz / p.w;
    float dist = length(at), top = TextureMat[0].w, down = top - at.y, sun = ColorModulator.w;
    if (TextureMat[1].y > 0.5 && down > 0.12 && dist < 36.0) {
        vec2 lean = leanOf(ColorModulator.xyz), spot = TextureMat[0].xy + at.xz + lean * down;
        float high = TextureMat[1].w + at.y, flat1 = 1.0 - smoothstep(0.03, 0.10, abs(high - floor(high + 0.5)));
        float shade = sunAt(TextureMat[2], lean, at, true);
        float light = net(spot, TextureMat[0].z, clamp(log2(dist * 0.12) + down * 0.10, 0.0, 6.0));
        light += movedAt(TextureMat[3], vec3(at.xz + lean * down, top).xzy).z * 1.6 * smoothstep(0.1, 0.6, down);
        float amount = sun * shade * mix(0.12, 1.0, flat1) * exp(-down * 0.07 - dist * 0.05) * (1.0 - smoothstep(24.0, 36.0, dist));
        col *= 1.0 + (clamp(light, 0.4, 2.8) - 0.90) * 0.38 * amount;
    }
    if (TextureMat[1].x > 0.5) {
        // four neighbours of the small picture take the grain away
        vec2 px = 1.5 / vec2(textureSize(Small, 0));
        float ray = 0.25 * (textureLod(Small, uv + px * vec2(1, 0.4), 0.0).r + textureLod(Small, uv + px * vec2(-0.4, 1), 0.0).r + textureLod(Small, uv + px * vec2(-1, -0.4), 0.0).r + textureLod(Small, uv + px * vec2(0.4, -1), 0.0).r);
        col += vec3(0.62, 0.88, 0.92) * ray * sun * 1.7;
    }
    // the game paints everything here violet; water takes the red away, not the green
    col = vec3(col.r * 0.74, col.g * 0.98 + col.b * 0.13, col.b * 0.94);
    // brown in a swamp, green in a warm sea
    col *= clamp(mix(vec3(1.0), ModelOffset / vec3(0.2, 0.85, 1.0), 0.32), 0.6, 1.7);
    // Suspended sediment scatters the remaining light. Dark caves never gain light.
    float silt = TextureMat[1].z;
    if (silt > 0.0) {
        float haze = 1.0 - exp(-max(dist - 0.5, 0.0) * silt * 0.19);
        vec3 mud = ModelOffset * min(0.14, dot(col, vec3(0.2, 0.6, 0.2)));
        col = mix(col, mud, haze);
    }
    fragColor = vec4(col, 1.0);
}
