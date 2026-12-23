#version 330

#moj_import <minecraft:dynamictransforms.glsl>

// ColorModulator  = flash, inverted frame (0 or 1), how far red and blue come apart, blur towards the middle
// ModelOffset     = middle of the dancer, seen from the camera
// TextureMat      = from the screen to the space around the camera
// ModelViewMat[0] = film bars (part of the height), saturation, contrast, time
// ModelViewMat[1] = colour of the light, its amount
// ModelViewMat[2] = sideways blur (x, y), torn lines, vignette

uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;

in vec2 uv;

out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }

vec3 look(vec2 at, vec2 split) {
    return vec3(textureLod(SceneColor, clamp(at + split, 0.001, 0.999), 0.0).r,
                textureLod(SceneColor, clamp(at, 0.001, 0.999), 0.0).g,
                textureLod(SceneColor, clamp(at - split, 0.001, 0.999), 0.0).b);
}

void main() {
    float bar = ModelViewMat[0].x, time = ModelViewMat[0].w;
    if (uv.y < bar || uv.y > 1.0 - bar) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }
    vec2 at = uv, off = uv - 0.5;
    float torn = ModelViewMat[2].z;
    if (torn > 0.02) {
        float line = floor(uv.y * 46.0), frame = floor(time * 24.0);
        at.x += (hash(vec2(line, frame)) - 0.5) * 0.05 * torn * smoothstep(0.80, 0.92, hash(vec2(floor(line / 3.0), frame + 7.0)));
    }
    vec2 split = off * ColorModulator.b * 2.0 + vec2(ColorModulator.b * 0.25, 0.0);
    vec2 pull = -off * ColorModulator.a, slide = ModelViewMat[2].xy;
    vec3 col;
    if (length(pull) + length(slide) < 0.002) {
        col = look(at, split);
    } else {
        col = vec3(0.0);
        float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
        for (int i = 0; i < 10; i++) {
            float k = (float(i) + jitter) / 10.0;
            col += look(at + pull * k + slide * (k - 0.5), split);
        }
        col /= 10.0;
    }
    float luma = dot(col, vec3(0.2126, 0.7152, 0.0722));
    col = mix(vec3(luma), col, ModelViewMat[0].y);
    col = (col - 0.5) * ModelViewMat[0].z + 0.5;
    col += ModelViewMat[1].rgb * ModelViewMat[1].a * (0.25 + luma) * (0.4 + 1.2 * dot(off, off));
    col *= 1.0 - ModelViewMat[2].w * smoothstep(0.25, 0.85, length(off * vec2(1.0, 0.85)));
    col += (hash(gl_FragCoord.xy + fract(time) * 61.0) - 0.5) * 0.022;
    if (ColorModulator.g > 0.5) {
        // only the black shape of the dancer on white, with lines running to the middle
        vec4 p = TextureMat * vec4(uv * 2.0 - 1.0, textureLod(SceneDepth, uv, 0.0).r * 2.0 - 1.0, 1.0);
        vec3 d = (p.xyz / p.w - ModelOffset) / vec3(0.95, 1.12, 0.95);
        float shape = 1.0 - smoothstep(0.97, 1.0, length(d)), far = length(off);
        float ray = hash(vec2(floor(atan(off.y, off.x) * 38.0), floor(time * 24.0)));
        float lines = step(0.72, ray) * smoothstep(0.22, 0.50, far + ray * 0.12);
        col = mix(vec3(0.97), ModelViewMat[1].rgb * 0.10, max(shape, lines));
    }
    col = mix(col, vec3(1.0), clamp(ColorModulator.r, 0.0, 0.85));
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
