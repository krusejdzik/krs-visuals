#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:fog.glsl>

uniform sampler2D Light;

in vec3 Position;
in vec2 UV0;
in vec4 Color; // kind, seed, -, strength
in ivec2 UV2;

out vec2 corner;
out vec3 lit;
out vec2 far;
flat out vec3 what; // kind, seed, strength

void main() {
    corner = UV0;
    what = vec3(floor(Color.r * 255.0 / 100.0 + 0.5), Color.g, Color.a);
    lit = textureLod(Light, clamp(vec2(UV2) / 256.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0)), 0.0).rgb;
    far = vec2(fog_spherical_distance(Position), fog_cylindrical_distance(Position));
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
