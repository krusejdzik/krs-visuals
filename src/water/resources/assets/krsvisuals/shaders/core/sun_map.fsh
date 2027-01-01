#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:fog.glsl>
#moj_import <krsvisuals:around.glsl>
#moj_import <krsvisuals:sun.glsl>

// For each spot of the surface: is it in the sun, and how deep does the light get from there before it meets a block.
// ColorModulator = the sun      TextureMat[0] = middle of the picture and the surface, seen from the camera

in vec2 uv;

out vec4 fragColor;

void main() {
    vec3 at = vec3(TextureMat[0].xy + (uv - 0.5) * SUN_WIDE, TextureMat[0].z - 0.06).xzy, sun = normalize(ColorModulator.xyz);
    vec3 p = Stand.xyz + at;
    float lit = 1.0, deep = 1.0;
    if (knownAt(p)) {
        ivec4 c = cellAt(ivec3(p));
        if ((c.r | c.g) != 0) { lit = 0.0; deep = 0.0; }
        else {
            lit = blocksAt(at, sun, 80, 0.03).w > 1e4 ? 1.0 : 0.0;
            vec2 lean = leanOf(sun);
            vec3 way = normalize(vec3(-lean.x, -1.0, -lean.y));
            deep = min(blocksAt(at, way, 60, 0.03).w * -way.y / 32.0, 1.0);
        }
    }
    fragColor = vec4(deep, lit, 0.0, 1.0);
}
