#version 330

// Lays the half-size day sky over the vanilla one; a grain smaller than one step of colour hides the bands of eight bits.
uniform sampler2D Small;

in vec2 uv;

out vec4 fragColor;

void main() {
    // the steps through a cloud begin a little apart in every pixel; neighbours together give the smooth picture
    vec2 px = 0.85 / vec2(textureSize(Small, 0));
    vec4 c = 0.25 * (texture(Small, uv + px * vec2(0.4, 1.0)) + texture(Small, uv + px * vec2(-1.0, 0.4)) + texture(Small, uv + px * vec2(-0.4, -1.0)) + texture(Small, uv + px * vec2(1.0, -0.4)));
    if (c.a <= 0.002) discard;
    float grain = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5;
    fragColor = vec4(max(c.rgb + grain / 200.0, 0.0), c.a);
}
