#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;

out vec3 rel;      // from the camera, world axes
out vec2 ground;   // world x and z for the shape of the puddles, repeats only after 32768 blocks
out vec2 fine;     // the same in small numbers, for the sharp drop rings
out float shore;   // 1 inside a flat area, 0 at its edges
out float thirst;  // how quickly the ground drinks the water

void main() {
    rel = Position + ModelOffset;
    rel.y += 0.003 + 0.0007 * length(rel);
    ground = Position.xz + TextureMat[0].xy;
    fine = Position.xz + TextureMat[2].xy;
    shore = Color.a;
    thirst = Color.r;
    gl_Position = ProjMat * ModelViewMat * vec4(rel, 1.0);
}
