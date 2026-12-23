#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// The living sky filling a flat picture instead of the box around a player. ModelViewMat columns = right, up, forward; right and up carry the width of the view

in vec3 Position;

out vec3 skyDir;

void main() {
    gl_Position = vec4(Position.xy, 0.0, 1.0);
    skyDir = ModelViewMat[0].xyz * Position.x + ModelViewMat[1].xyz * Position.y + ModelViewMat[2].xyz;
}
