#version 330

// The sky seen straight up into a square picture; the same three as in include/around.glsl. See render/SkyMirror.

in vec3 Position;

out vec3 skyDir;

void main() {
    gl_Position = vec4(Position.xy, 0.0, 1.0);
    skyDir = vec3(Position.x * 3.0, 1.0, Position.y * 3.0);
}
