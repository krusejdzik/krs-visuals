#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color; // light of lamps, light of the sky, shade of the corner, 1 = top, 0.5..0 = edge from above

out vec3 rel;    // from the camera, world axes
out vec3 ground; // world place, repeats after 256 blocks
out vec4 light;

void main() {
    rel = Position + ModelOffset;
    // a little towards the eye, so it never fights with the block below
    rel *= 1.0 - min(0.0012 + 0.00012 * length(rel), 0.006);
    ground = Position + TextureMat[0].xyz;
    light = Color;
    gl_Position = ProjMat * ModelViewMat * vec4(rel, 1.0);
}
