#version 330

#moj_import <minecraft:projection.glsl>

// Lays puddles drawn in half of the size over the picture. Of the four nearest points only those at the same distance count, so nothing spills over the edges of blocks.

uniform sampler2D Small;
uniform sampler2D SmallDepth;
uniform sampler2D SceneDepth;

out vec4 fragColor;

float far(float depth) { return ProjMat[3][2] / (depth * 2.0 - 1.0 + ProjMat[2][2]); }

void main() {
    ivec2 here = ivec2(gl_FragCoord.xy), size = textureSize(Small, 0) - 1;
    float z = texelFetch(SceneDepth, here, 0).r;
    if (z > 0.99999) discard;
    z = far(z);
    // the small picture took the point 1,1 of every two by two
    vec2 at = (gl_FragCoord.xy - 1.5) * 0.5, base = floor(at), part = at - base;
    vec4 sum = vec4(0.0);
    float all = 0.0001;
    for (int y = 0; y < 2; y++) for (int x = 0; x < 2; x++) {
        ivec2 p = clamp(ivec2(base) + ivec2(x, y), ivec2(0), size);
        float w = (x == 0 ? 1.0 - part.x : part.x) * (y == 0 ? 1.0 - part.y : part.y) + 0.002;
        w *= max(0.0, 1.0 - abs(far(texelFetch(SmallDepth, p, 0).r) - z) / (0.06 * z + 0.05));
        sum += texelFetch(Small, p, 0) * w;
        all += w;
    }
    sum /= all;
    if (sum.a < 0.002) discard;
    fragColor = sum;
}
