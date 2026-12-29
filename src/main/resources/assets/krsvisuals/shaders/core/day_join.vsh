#version 330

in vec3 Position;

out vec2 uv;

void main() {
    uv = Position.xy * 0.5 + 0.5;
    // the farthest depth there is, see living_sky.vsh
    gl_Position = vec4(Position.xy, 1.0, 1.0);
}
