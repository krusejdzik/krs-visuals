// Clouds of rain and storm drawn over a sky of ours, which shows through them as through a mist. Needs the picture Noise (render/Noise).

float veilLayer(vec2 p) {
    vec2 i = floor(p), f = p - i;
    f = f * f * (3.0 - 2.0 * f);
    vec4 v = texelFetch(Noise, ivec2(i) & 255, 0);
    return mix(mix(v.r, v.g, f.x), mix(v.b, v.a, f.x), f.y);
}

/** Covers a premultiplied sky. rain and storm go from 0 to 1, base is the colour the game gives the sky now. */
vec4 veiled(vec4 sky, vec3 d, float fade, float rain, float storm, vec3 base, float time) {
    if (rain < 0.004) return sky;
    float up = max(d.y, 0.0);
    // a low ceiling: large and slow above the head, crowded towards the horizon
    vec2 p = d.xz / (up + 0.30) * 1.5 + vec2(time * (0.030 + 0.045 * storm), time * 0.011);
    vec2 bent = p + 0.9 * vec2(veilLayer(p * 0.8 + 31.0), veilLayer(p * 0.8 + 77.0));
    float big = veilLayer(bent), n = big * 0.50 + veilLayer(bent * 2.1 + 9.0 - time * 0.02) * 0.28 + veilLayer(bent * 4.3 + 50.0) * 0.14 + veilLayer(bent * 8.9 + 90.0) * 0.08;
    float thick = mix(0.30, 0.46, storm) + mix(0.62, 0.60, storm) * smoothstep(0.28, 0.72, n);
    // at night less is enough, or nothing would be left of the stars
    float dark = 1.0 - smoothstep(0.02, 0.22, dot(base, vec3(0.333)));
    // gaps stay open there and the clouds between them are seen by their own faint light
    thick = mix(thick, 0.10 + 0.78 * smoothstep(0.34, 0.66, n), dark);
    thick = clamp(thick + 0.35 * pow(1.0 - up, 6.0), 0.0, 0.97) * rain;
    // thin places let light through, heavy ones are dark underneath
    vec3 grey = mix(base, vec3(dot(base, vec3(0.30, 0.45, 0.25))), 0.55) + mix(vec3(0.030, 0.034, 0.042), vec3(0.160, 0.175, 0.215), dark);
    grey *= mix(1.30, mix(0.72, mix(0.46, 0.62, dark), storm), smoothstep(0.30, 0.75, n));
    float cover = thick * 0.80 * fade;
    return vec4(sky.rgb * (1.0 - thick) * (1.0 + 0.5 * dark) + grey * cover, sky.a * (1.0 - thick) + cover);
}
