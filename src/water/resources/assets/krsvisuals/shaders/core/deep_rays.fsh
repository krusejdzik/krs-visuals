#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <krsvisuals:net.glsl>
#moj_import <krsvisuals:sun.glsl>

// ModelViewMat   = from the screen to the space around the camera
// ColorModulator = the sun: direction, strength        ModelOffset = colour of the water here, 1 at most
// TextureMat[0]  = camera x z in the world (repeats after 512 blocks), time, height of the surface over the camera
// TextureMat[1]  = rays, light on things, silt, fractional camera height
// TextureMat[2]  = place of the picture of sunlight   TextureMat[3] = place of the moving water

uniform sampler2D SceneDepth;

in vec2 uv;

out vec4 fragColor;

const int STEPS = 14;

void main() {
    vec4 p = ModelViewMat * vec4(uv * 2.0 - 1.0, textureLod(SceneDepth, uv, 0.0).r * 2.0 - 1.0, 1.0);
    vec3 end = p.xyz / p.w, d = normalize(end);
    float top = TextureMat[0].w, most = min(length(end), 22.0);
    if (d.y > 0.0) most = min(most, max(top - 0.05, 0.0) / d.y);
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))), sum = 0.0;
    vec2 lean = leanOf(ColorModulator.xyz);
    for (int i = 0; i < STEPS; i++) {
        float t = (float(i) + jitter) / float(STEPS);
        t *= t; // more of them close to the eye
        vec3 at = d * t * most;
        float down = max(top - at.y, 0.0);
        // blocks above and in the water keep the light away
        if (sunAt(TextureMat[2], lean, at, false) < 0.5) continue;
        // where this piece of light came through the surface: wide, soft beams that move with the waves
        vec2 from = TextureMat[0].xy + at.xz + lean * down;
        float beam = textureLod(Swell, from / 32.0 + TextureMat[0].z * vec2(0.006, 0.004), 2.0).a + textureLod(Swell, from.yx / 16.0 - TextureMat[0].z * vec2(0.009, -0.007), 2.0).a;
        sum += smoothstep(0.42, 1.05, beam) * exp(-down * 0.10 - t * most * (0.055 + TextureMat[1].z * 0.27)) * (2.0 * sqrt((float(i) + jitter) / float(STEPS)));
    }
    float toSun = max(dot(d, normalize(vec3(lean.x, 1.0, lean.y))), 0.0);
    fragColor = vec4(vec3(sum / float(STEPS) * most * 0.055 * (0.55 + 1.3 * pow(toSun, 5.0))), 1.0);
}
