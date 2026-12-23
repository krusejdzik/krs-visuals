#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// The depth in a smaller size (ColorModulator.x times), for shaders that search it many times: the reads stay close together in memory.

uniform sampler2D SceneDepth;

void main() {
    int by = int(ColorModulator.x);
    gl_FragDepth = texelFetch(SceneDepth, ivec2(gl_FragCoord.xy) * by + by / 2, 0).r;
}
