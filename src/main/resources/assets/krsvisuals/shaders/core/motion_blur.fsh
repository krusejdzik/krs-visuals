#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// ModelViewMat   = from this frame's screen to the screen a moment ago
// TextureMat     = from the screen to the space around the camera
// ColorModulator = amount, longest blur, 1 in third person, sample cap
// ModelOffset    = middle of the player's body, seen from the camera

uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;

in vec2 uv;
flat in vec4 body;

out vec4 fragColor;

/** In third person the camera follows the player, so the character itself stays sharp. */
float isPlayer(vec2 at) {
    vec4 p = TextureMat * vec4(at * 2.0 - 1.0, textureLod(SceneDepth, at, 0.0).r * 2.0 - 1.0, 1.0);
    vec3 d = (p.xyz / p.w - ModelOffset) / vec3(0.75, 1.25, 0.75);
    return 1.0 - smoothstep(0.85, 1.1, length(d));
}

void main() {
    float depth = textureLod(SceneDepth, uv, 0.0).r;
    vec4 before = ModelViewMat * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec3 sharp = textureLod(SceneColor, uv, 0.0).rgb;
    fragColor = vec4(sharp, 1.0);
    if (before.w <= 0.0) return;
    vec2 size = vec2(textureSize(SceneColor, 0));
    vec2 move = (uv - (before.xy / before.w * 0.5 + 0.5)) * ColorModulator.r;
    float aspect = size.x / size.y, len = length(move * vec2(aspect, 1.0));
    if (len > ColorModulator.g) move *= ColorModulator.g / len;
    float pixels = length(move * size);
    if (pixels < 0.7) return;
    bool third = ColorModulator.b > 0.5;
    if (third) {
        // when nothing on the way of this pixel can be the player, the answer is known
        vec2 reach = abs(move) * 0.5;
        third = all(greaterThan(uv + reach, body.xy)) && all(lessThan(uv - reach, body.zw));
    }
    if (third) {
        float own = isPlayer(uv);
        if (own > 0.99) return;
        move *= 1.0 - own;
    }

    int count = int(clamp(pixels * 0.5, 4.0, ColorModulator.a));
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    vec3 sum = sharp;
    float weight = 1.0;
    vec2 span = abs(move) * 0.5;
    if (!third && all(greaterThanEqual(uv - span, vec2(0.0))) && all(lessThanEqual(uv + span, vec2(1.0)))) {
        // nearly every pixel: the whole way is on the screen and nothing on it has to be left out
        vec2 step = move / float(count), at = uv + step * jitter - move * 0.5;
        for (int i = 0; i < count; i++, at += step) sum += textureLod(SceneColor, at, 0.0).rgb;
        fragColor = vec4(sum / float(count + 1), 1.0);
        return;
    }
    for (int i = 0; i < count; i++) {
        vec2 at = uv + move * ((float(i) + jitter) / float(count) - 0.5);
        if (at.x < 0.0 || at.y < 0.0 || at.x > 1.0 || at.y > 1.0) continue;
        float w = third ? 1.0 - isPlayer(at) : 1.0;
        sum += textureLod(SceneColor, at, 0.0).rgb * w;
        weight += w;
    }
    fragColor = vec4(sum / weight, 1.0);
}
