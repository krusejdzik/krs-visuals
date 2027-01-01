// Where the sun reaches through the water around the camera, see render/SunMap. place = middle of the picture and the surface, seen from the camera; 1 when there is one.
uniform sampler2D SunMap;

const float SUN_WIDE = 96.0;

/** How far the light moves sideways per block of depth: water bends it towards the vertical. */
vec2 leanOf(vec3 sun) {
    float s = length(sun.xz), r = s / 1.333;
    return s < 1e-4 ? vec2(0.0) : sun.xz / s * r / sqrt(1.0 - r * r);
}

float sunTexel(ivec2 at, float down) {
    vec2 m = texelFetch(SunMap, at, 0).rg;
    return down < m.r * 32.0 + 0.22 ? m.g : 0.0;
}

/** 1 where sunlight comes to a place in or on the water. */
float sunAt(vec4 place, vec2 lean, vec3 rel, bool soft) {
    float down = place.z - rel.y;
    if (place.w < 0.5 || down < -0.7 || down > 31.0) return 1.0;
    // Blend out the pool's shadow above a cascade instead of cutting a line across it.
    float above = smoothstep(0.0, 0.7, -down);
    down = max(down, 0.0);
    vec2 uv = (rel.xz + lean * down - place.xy) / SUN_WIDE + 0.5, size = vec2(textureSize(SunMap, 0)), p = uv * size;
    if (any(lessThan(p, vec2(1.0))) || any(greaterThan(p, size - 2.0))) return 1.0;
    // at the end of the picture and from high above everything is in the sun
    vec2 off = abs(uv - 0.5) * SUN_WIDE;
    float gone = max(smoothstep(32.0, 44.0, max(off.x, off.y)), smoothstep(15.0, 22.0, -place.z));
    gone = max(gone, above);
    if (gone >= 1.0) return 1.0;
    if (!soft) return max(sunTexel(ivec2(p), down), gone);
    // edges of shadows in water are never sharp
    float sum = 0.0;
    p -= 0.5;
    vec2 f = fract(p);
    ivec2 i = ivec2(floor(p));
    for (int y = -1; y < 3; y++) for (int x = -1; x < 3; x++) {
        vec2 w = max(1.0 - abs(vec2(x, y) - f) / 2.0, 0.0);
        sum += w.x * w.y * sunTexel(i + ivec2(x, y), down);
    }
    return mix(sum / 4.0, 1.0, gone);
}
