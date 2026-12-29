#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;

out vec3 skyDir;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    // as far as anything can be: whatever stands in the world hides the sky, also when a mod draws the sky after the blocks
    gl_Position.z = gl_Position.w;
    skyDir = Position;
}
