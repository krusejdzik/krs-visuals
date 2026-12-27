#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// parameters: see motion_blur.fsh

in vec3 Position;

out vec2 uv;
/** The part of the screen the player's body can be in, in third person; the pixels around it need not ask. */
flat out vec4 body;

void main() {
    uv = Position.xy * 0.5 + 0.5;
    gl_Position = vec4(Position.xy, 0.0, 1.0);
    body = vec4(0.0, 0.0, 1.0, 1.0);
    if (ColorModulator.b < 0.5) return;
    mat4 toScreen = inverse(TextureMat);
    vec4 found = vec4(2.0, 2.0, -1.0, -1.0);
    for (int i = 0; i < 8; i++) {
        // a little more than the ellipsoid of isPlayer, which ends at 1.1
        vec3 at = ModelOffset + vec3(0.75, 1.25, 0.75) * 1.15 * vec3((i & 1) * 2 - 1, (i & 2) - 1, (i & 4) / 2 - 1);
        vec4 p = toScreen * vec4(at, 1.0);
        if (p.w <= 0.05) return; // partly behind the eye: ask everywhere
        vec2 q = p.xy / p.w * 0.5 + 0.5;
        found = vec4(min(found.xy, q), max(found.zw, q));
    }
    body = found;
}
